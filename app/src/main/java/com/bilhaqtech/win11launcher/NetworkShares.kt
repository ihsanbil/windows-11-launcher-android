package com.bilhaqtech.win11launcher

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.protocol.commons.EnumWithValue
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.io.File
import java.security.KeyStore
import java.util.EnumSet
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** A saved network location, like a mapped drive: \\host\share, signed in as [user] (blank = guest). */
data class NetworkLocation(
    val id: String = UUID.randomUUID().toString(),
    val host: String,
    val share: String,
    val user: String = "",
    val domain: String = "",
) {
    val address: String get() = "\\\\$host\\$share"
}

/** One file or folder on a share; [path] is relative to the share, with backslashes. */
data class RemoteEntry(val name: String, val path: String, val isDirectory: Boolean, val size: Long, val modified: Long)

/** What File Explorer needs from a connected share. Tests use a fake one. */
interface RemoteFolder : Closeable {
    fun list(path: String): List<RemoteEntry>
    fun download(path: String, to: File)
    fun upload(from: File, path: String)
    fun mkdir(path: String)
    fun delete(entry: RemoteEntry)
}

object NetworkAddress {
    /** Reads "\\host\share\folder", "//host/share" or "smb://host/share"; null without a host and share. */
    fun parse(text: String): Triple<String, String, String>? {
        val parts = text.trim().removePrefix("smb:").replace('/', '\\').trim('\\').split('\\').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        return Triple(parts[0], parts[1], parts.drop(2).joinToString("\\"))
    }

    fun join(folder: String, name: String) = if (folder.isEmpty()) name else "$folder\\$name"

    fun parent(path: String) = path.substringBeforeLast('\\', "")
}

/**
 * Saved network locations. Passwords are kept only when asked, encrypted with a key in the Android
 * Keystore that never leaves the device; where the Keystore is unavailable they are not kept at all.
 */
object NetworkLocations {
    private const val PREFS = "network_locations"
    private const val KEY_ALIAS = "w11_network_passwords"

    private val _all = MutableStateFlow<List<NetworkLocation>>(emptyList())
    val all: StateFlow<List<NetworkLocation>> = _all

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context) {
        val text = prefs(context).getString("list", null)
        _all.value = if (text == null) emptyList() else runCatching {
            val a = JSONArray(text)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                NetworkLocation(o.getString("id"), o.getString("host"), o.getString("share"), o.optString("user"), o.optString("domain"))
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, location: NetworkLocation, password: String?) {
        write(context, _all.value.filter { it.id != location.id } + location)
        val edit = prefs(context).edit()
        val sealed = password?.takeIf { it.isNotEmpty() }?.let(::encrypt)
        if (sealed != null) edit.putString("pw_${location.id}", sealed) else edit.remove("pw_${location.id}")
        edit.apply()
    }

    fun remove(context: Context, location: NetworkLocation) {
        write(context, _all.value - location)
        prefs(context).edit().remove("pw_${location.id}").apply()
    }

    fun savedPassword(context: Context, location: NetworkLocation): String? =
        prefs(context).getString("pw_${location.id}", null)?.let(::decrypt)

    private fun write(context: Context, list: List<NetworkLocation>) {
        _all.value = list
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("host", it.host).put("share", it.share).put("user", it.user).put("domain", it.domain)) }
        prefs(context).edit().putString("list", a.toString()).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }

    private fun encrypt(text: String): String? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }.getOrNull()

    private fun decrypt(sealed: String): String? = runCatching {
        val bytes = Base64.decode(sealed, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }.getOrNull()
}

/** A share opened over SMB 2/3. Every call blocks: use it off the main thread. */
class SmbFolder private constructor(
    private val client: SMBClient,
    private val connection: Connection,
    private val session: Session,
    private val share: DiskShare,
) : RemoteFolder {

    companion object {
        fun open(location: NetworkLocation, password: String): SmbFolder {
            val client = SMBClient(
                SmbConfig.builder().withTimeout(20, TimeUnit.SECONDS).withSoTimeout(30, TimeUnit.SECONDS).build()
            )
            try {
                val connection = client.connect(location.host)
                val auth = if (location.user.isBlank()) AuthenticationContext.guest()
                else AuthenticationContext(location.user, password.toCharArray(), location.domain.ifBlank { null })
                val session = connection.authenticate(auth)
                val share = session.connectShare(location.share) as? DiskShare
                    ?: throw IllegalArgumentException("${location.share} is not a folder share")
                return SmbFolder(client, connection, session, share)
            } catch (e: Exception) {
                client.close()
                throw e
            }
        }
    }

    override fun list(path: String): List<RemoteEntry> = share.list(path)
        // Hidden and system files stay hidden, as in File Explorer's default view
        .filter {
            it.fileName != "." && it.fileName != ".." &&
                !EnumWithValue.EnumUtils.isSet(it.fileAttributes, FileAttributes.FILE_ATTRIBUTE_HIDDEN)
        }
        .map {
            val dir = EnumWithValue.EnumUtils.isSet(it.fileAttributes, FileAttributes.FILE_ATTRIBUTE_DIRECTORY)
            RemoteEntry(it.fileName, NetworkAddress.join(path, it.fileName), dir, it.endOfFile, it.lastWriteTime.toEpochMillis())
        }
        .sortedWith(compareBy<RemoteEntry> { !it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    override fun download(path: String, to: File) {
        share.openFile(path, EnumSet.of(AccessMask.GENERIC_READ), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).use { remote ->
            remote.inputStream.use { input -> to.outputStream().use { input.copyTo(it) } }
        }
    }

    override fun upload(from: File, path: String) {
        if (from.isDirectory) {
            if (!share.folderExists(path)) share.mkdir(path)
            from.listFiles()?.forEach { upload(it, NetworkAddress.join(path, it.name)) }
            return
        }
        share.openFile(path, EnumSet.of(AccessMask.GENERIC_WRITE), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OVERWRITE_IF, null).use { remote ->
            remote.outputStream.use { out -> from.inputStream().use { it.copyTo(out) } }
        }
    }

    override fun mkdir(path: String) = share.mkdir(path)

    override fun delete(entry: RemoteEntry) = if (entry.isDirectory) share.rmdir(entry.path, true) else share.rm(entry.path)

    override fun close() {
        runCatching { share.close() }
        runCatching { session.close() }
        runCatching { connection.close() }
        runCatching { client.close() }
    }
}
