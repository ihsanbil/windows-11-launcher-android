package com.bilhaqtech.win11launcher

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/** Why a connection failed, so the window can say it plainly. */
class RfbException(val reason: Reason, detail: String? = null) : IOException(detail ?: reason.name) {
    enum class Reason { NOT_VNC, NO_SUPPORTED_SECURITY, PASSWORD_NEEDED, AUTH_FAILED, REFUSED }
}

/**
 * A VNC (RFB 3.3 to 3.8) viewer connection. It asks the server for 32-bit true colour and understands
 * the Raw and CopyRect encodings and screen resizes. Every call blocks: use it off the main thread.
 */
class RfbClient internal constructor(
    private val input: DataInputStream,
    private val output: DataOutputStream,
    private val onClose: () -> Unit = {},
) : Closeable {
    var width = 0; private set
    var height = 0; private set
    var name = ""; private set

    /** The remote screen, ARGB, [width] x [height]. Replaced on a resize. */
    @Volatile var pixels = IntArray(0); private set

    companion object {
        const val DEFAULT_PORT = 5900
        const val BUTTON_LEFT = 1
        const val BUTTON_MIDDLE = 2
        const val BUTTON_RIGHT = 4
        const val WHEEL_UP = 8
        const val WHEEL_DOWN = 16

        private const val SECURITY_NONE = 1
        private const val SECURITY_VNC = 2
        private const val ENCODING_RAW = 0
        private const val ENCODING_COPY_RECT = 1
        private const val ENCODING_DESKTOP_SIZE = -223

        fun connect(host: String, port: Int, password: String?, timeoutMs: Int = 8000): RfbClient {
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                socket.soTimeout = timeoutMs
                socket.tcpNoDelay = true
                val client = RfbClient(
                    DataInputStream(BufferedInputStream(socket.getInputStream(), 64 * 1024)),
                    DataOutputStream(BufferedOutputStream(socket.getOutputStream())),
                ) { runCatching { socket.close() } }
                client.handshake(password)
                // Updates can be far apart when nothing changes on the remote screen
                socket.soTimeout = 0
                return client
            } catch (e: Exception) {
                runCatching { socket.close() }
                throw e
            }
        }

        /** VNC authentication: the challenge encrypted with DES, the key being the password with each byte's bits reversed. */
        fun vncResponse(challenge: ByteArray, password: String): ByteArray {
            val key = ByteArray(8)
            password.toByteArray(Charsets.ISO_8859_1).take(8).forEachIndexed { i, b -> key[i] = (Integer.reverse(b.toInt() and 0xFF) ushr 24).toByte() }
            val cipher = Cipher.getInstance("DES/ECB/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "DES"))
            return cipher.doFinal(challenge)
        }

        /** The X11 keysym VNC uses for a character. */
        fun keysym(char: Int): Int = when (char) {
            '\n'.code, '\r'.code -> 0xFF0D
            '\b'.code -> 0xFF08
            '\t'.code -> 0xFF09
            in 0x20..0xFF -> char
            else -> 0x01000000 or char
        }
    }

    internal fun handshake(password: String?) {
        val banner = ByteArray(12).also { input.readFully(it) }.toString(Charsets.US_ASCII)
        if (!banner.startsWith("RFB ")) throw RfbException(RfbException.Reason.NOT_VNC)
        val minor = banner.substring(8, 11).toIntOrNull() ?: 3
        val version = when {
            minor >= 8 -> 8
            minor == 7 -> 7
            else -> 3
        }
        write { writeBytes("RFB 003.00$version\n") }

        val type = if (version == 3) {
            input.readInt().also { if (it == 0) throw RfbException(RfbException.Reason.REFUSED, readReason()) }
        } else {
            val count = input.readUnsignedByte()
            if (count == 0) throw RfbException(RfbException.Reason.REFUSED, readReason())
            val offered = ByteArray(count).also { input.readFully(it) }.map { it.toInt() and 0xFF }
            val chosen = when {
                SECURITY_VNC in offered && !password.isNullOrEmpty() -> SECURITY_VNC
                SECURITY_NONE in offered -> SECURITY_NONE
                SECURITY_VNC in offered -> throw RfbException(RfbException.Reason.PASSWORD_NEEDED)
                else -> throw RfbException(RfbException.Reason.NO_SUPPORTED_SECURITY, offered.joinToString())
            }
            write { writeByte(chosen) }
            chosen
        }
        when (type) {
            SECURITY_NONE -> if (version == 8) checkResult(version)
            SECURITY_VNC -> {
                if (password.isNullOrEmpty()) throw RfbException(RfbException.Reason.PASSWORD_NEEDED)
                val challenge = ByteArray(16).also { input.readFully(it) }
                write { write(vncResponse(challenge, password)) }
                checkResult(version)
            }
            else -> throw RfbException(RfbException.Reason.NO_SUPPORTED_SECURITY, type.toString())
        }

        // ClientInit: share the desktop with other viewers
        write { writeByte(1) }
        width = input.readUnsignedShort()
        height = input.readUnsignedShort()
        input.skipBytes(16) // the server's pixel format; ours is set below
        name = ByteArray(input.readInt()).also { input.readFully(it) }.toString(Charsets.UTF_8)
        pixels = IntArray(width * height)

        write {
            // SetPixelFormat: 32 bpp, depth 24, little endian, true colour, 8 bits each, red at 16
            writeByte(0); write(ByteArray(3))
            writeByte(32); writeByte(24); writeByte(0); writeByte(1)
            writeShort(255); writeShort(255); writeShort(255)
            writeByte(16); writeByte(8); writeByte(0); write(ByteArray(3))
            // SetEncodings
            val encodings = intArrayOf(ENCODING_COPY_RECT, ENCODING_RAW, ENCODING_DESKTOP_SIZE)
            writeByte(2); writeByte(0); writeShort(encodings.size)
            encodings.forEach { writeInt(it) }
        }
        requestUpdate(incremental = false)
    }

    private fun checkResult(version: Int) {
        if (input.readInt() != 0) {
            val reason = if (version == 8) runCatching { readReason() }.getOrNull() else null
            throw RfbException(RfbException.Reason.AUTH_FAILED, reason)
        }
    }

    private fun readReason(): String = ByteArray(input.readInt()).also { input.readFully(it) }.toString(Charsets.UTF_8)

    private inline fun write(block: DataOutputStream.() -> Unit) = synchronized(output) {
        output.block()
        output.flush()
    }

    fun requestUpdate(incremental: Boolean) = write {
        writeByte(3); writeByte(if (incremental) 1 else 0)
        writeShort(0); writeShort(0); writeShort(width); writeShort(height)
    }

    fun pointer(x: Int, y: Int, buttons: Int) = write {
        writeByte(5); writeByte(buttons)
        writeShort(x.coerceIn(0, (width - 1).coerceAtLeast(0))); writeShort(y.coerceIn(0, (height - 1).coerceAtLeast(0)))
    }

    fun key(keysym: Int, down: Boolean) = write {
        writeByte(4); writeByte(if (down) 1 else 0); writeShort(0); writeInt(keysym)
    }

    /** Presses and releases [keysyms] like a shortcut: all down in order, then up in reverse. */
    fun chord(vararg keysyms: Int) {
        keysyms.forEach { key(it, true) }
        keysyms.reversed().forEach { key(it, false) }
    }

    fun clipboard(text: String) = write {
        val bytes = text.toByteArray(Charsets.ISO_8859_1)
        writeByte(6); write(ByteArray(3)); writeInt(bytes.size); write(bytes)
    }

    /**
     * Reads what the server sends until the connection ends. [onFrame] runs after each screen update
     * (on this thread), [onClipboard] when text is copied on the remote computer.
     */
    fun run(onFrame: () -> Unit, onClipboard: (String) -> Unit = {}) {
        while (true) {
            when (val type = input.readUnsignedByte()) {
                0 -> { readUpdate(); onFrame(); requestUpdate(incremental = true) }
                1 -> { input.skipBytes(3); val n = input.readUnsignedShort(); input.skipBytes(n * 6) }
                2 -> Unit // bell
                3 -> {
                    input.skipBytes(3)
                    val text = ByteArray(input.readInt()).also { input.readFully(it) }.toString(Charsets.ISO_8859_1)
                    onClipboard(text)
                }
                else -> throw IOException("Unknown message $type")
            }
        }
    }

    private var row = ByteArray(0)

    private fun readUpdate() {
        input.skipBytes(1)
        repeat(input.readUnsignedShort()) {
            val x = input.readUnsignedShort()
            val y = input.readUnsignedShort()
            val w = input.readUnsignedShort()
            val h = input.readUnsignedShort()
            when (val encoding = input.readInt()) {
                ENCODING_RAW -> {
                    if (row.size < w * 4) row = ByteArray(w * 4)
                    val px = pixels
                    for (r in 0 until h) {
                        input.readFully(row, 0, w * 4)
                        val line = (y + r) * width
                        if (y + r >= height) continue
                        for (c in 0 until w) {
                            if (x + c >= width) break
                            val i = c * 4
                            px[line + x + c] = (0xFF shl 24) or ((row[i + 2].toInt() and 0xFF) shl 16) or
                                ((row[i + 1].toInt() and 0xFF) shl 8) or (row[i].toInt() and 0xFF)
                        }
                    }
                }
                ENCODING_COPY_RECT -> {
                    val sx = input.readUnsignedShort()
                    val sy = input.readUnsignedShort()
                    val px = pixels
                    val copy = IntArray(w * h)
                    for (r in 0 until h) System.arraycopy(px, (sy + r) * width + sx, copy, r * w, w)
                    for (r in 0 until h) System.arraycopy(copy, r * w, px, (y + r) * width + x, w)
                }
                ENCODING_DESKTOP_SIZE -> {
                    width = w
                    height = h
                    pixels = IntArray(w * h)
                }
                else -> throw IOException("Unsupported encoding $encoding")
            }
        }
    }

    override fun close() {
        onClose()
        runCatching { input.close() }
        runCatching { output.close() }
    }
}

/** Lets tests talk to a fake server through plain streams. */
internal fun rfbOver(input: InputStream, output: OutputStream, password: String?): RfbClient =
    RfbClient(DataInputStream(input), DataOutputStream(output)).also { it.handshake(password) }

/** A computer the user connected to before. */
data class RemoteHost(val host: String, val port: Int = RfbClient.DEFAULT_PORT, val name: String = "") {
    val address: String get() = if (port == RfbClient.DEFAULT_PORT) host else "$host:$port"
}

/** Recent connections, newest first; passwords only when asked, sealed in the Keystore. */
object RemoteHosts {
    private const val PREFS = "remote_desktop"
    private const val KEY_ALIAS = "w11_remote_passwords"

    private val _all = MutableStateFlow<List<RemoteHost>>(emptyList())
    val all: StateFlow<List<RemoteHost>> = _all

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context) {
        val text = prefs(context).getString("hosts", null)
        _all.value = if (text == null) emptyList() else runCatching {
            val a = JSONArray(text)
            (0 until a.length()).map { i -> a.getJSONObject(i).let { RemoteHost(it.getString("host"), it.optInt("port", RfbClient.DEFAULT_PORT), it.optString("name")) } }
        }.getOrDefault(emptyList())
    }

    fun remember(context: Context, host: RemoteHost, password: String?) {
        val list = (listOf(host) + _all.value.filter { it.host != host.host || it.port != host.port }).take(8)
        _all.value = list
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("host", it.host).put("port", it.port).put("name", it.name)) }
        val edit = prefs(context).edit().putString("hosts", a.toString())
        val sealed = password?.takeIf { it.isNotEmpty() }?.let { Secrets.seal(KEY_ALIAS, it) }
        if (sealed != null) edit.putString("pw_${host.address}", sealed) else if (password != null) edit.remove("pw_${host.address}")
        edit.apply()
    }

    fun forget(context: Context, host: RemoteHost) {
        _all.value = _all.value - host
        val a = JSONArray()
        _all.value.forEach { a.put(JSONObject().put("host", it.host).put("port", it.port).put("name", it.name)) }
        prefs(context).edit().putString("hosts", a.toString()).remove("pw_${host.address}").apply()
    }

    fun savedPassword(context: Context, host: RemoteHost): String? =
        prefs(context).getString("pw_${host.address}", null)?.let { Secrets.open(KEY_ALIAS, it) }

    /** "pc", "pc:5901", "pc:1" (display 1, like VNC viewers) or "[::1]:5900". */
    fun parse(text: String): RemoteHost? {
        val t = text.trim().removePrefix("vnc://").trimEnd('/')
        if (t.isEmpty()) return null
        val (host, portText) = when {
            t.startsWith("[") -> t.substringAfter('[').substringBefore(']') to t.substringAfter("]:", "")
            t.count { it == ':' } == 1 -> t.substringBefore(':') to t.substringAfter(':')
            else -> t to ""
        }
        if (host.isBlank()) return null
        val n = if (portText.isEmpty()) RfbClient.DEFAULT_PORT else portText.toIntOrNull() ?: return null
        val port = if (n in 0..99) RfbClient.DEFAULT_PORT + n else n
        return if (port in 1..65535) RemoteHost(host, port) else null
    }
}

/** The screen of a connected computer as a bitmap the window can draw. */
class RemoteFrame(width: Int, height: Int) {
    var bitmap: Bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888); private set

    /** Copies the screen into the bitmap. On the main thread only: the bitmap is drawn there. */
    fun update(pixels: IntArray, w: Int, h: Int) {
        if (w <= 0 || h <= 0 || pixels.size < w * h) return
        if (bitmap.width != w || bitmap.height != h) bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }
}
