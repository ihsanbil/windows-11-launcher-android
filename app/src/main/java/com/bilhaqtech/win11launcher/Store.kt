package com.bilhaqtech.win11launcher

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

const val STORE_TITLE = "BDeck Store"

enum class StoreCategory { WORK, TOOLS, PRODUCTIVITY, MEDIA, INTERNET, DEVELOPER, GAMES }

/** An app in BDeck Store: from the curated catalog, or any GitHub repository found by search. */
data class StoreApp(
    val repo: String,
    val name: String,
    val packageName: String? = null,
    val category: StoreCategory = StoreCategory.TOOLS,
    val summaryEn: String = "",
    val summaryId: String = "",
    /** Path of the icon inside the repository, or a full URL; null uses the owner's avatar. */
    val icon: String? = null,
    val featured: Boolean = false,
    /** Checked by BDeck; search results are not. */
    val curated: Boolean = false,
    /** Optional SHA-256 of the signing certificate; when set, any other signer is refused. */
    val signer: String? = null,
    /** Not open source: installed and updated through Google Play, BDeck only links to it. */
    val playStore: Boolean = false,
    /** Publisher shown under the name, for apps that are not on GitHub. */
    val developer: String? = null,
) {
    val owner: String get() = developer ?: repo.substringBefore('/')
    val iconUrl: String
        get() = when {
            playStore && icon == null -> ""
            icon == null -> "https://github.com/$owner.png?size=128"
            icon.startsWith("https://") -> icon
            else -> "https://raw.githubusercontent.com/$repo/HEAD/$icon"
        }
}

data class StoreRelease(
    val tag: String,
    val notes: String,
    val apkName: String?,
    val apkUrl: String?,
    val apkSize: Long,
    val publishedAt: Long,
)

data class StoreRepoInfo(val description: String, val stars: Int, val license: String?, val homepage: String?)

/** What a Store install is doing now, per repository. */
sealed interface InstallState {
    data class Downloading(val progress: Float) : InstallState
    data object Verifying : InstallState
    data object Installing : InstallState
    data object WaitingForUser : InstallState
    data class Failed(val reason: String) : InstallState
}

/** Thrown with a message meant for the user. */
class StoreException(message: String) : Exception(message)

object StoreCatalog {
    private const val REMOTE =
        "https://raw.githubusercontent.com/ihsanbil/windows-11-launcher-android/main/app/src/main/assets/store/catalog.json"

    fun parse(text: String): List<StoreApp> {
        val apps = JSONObject(text).getJSONArray("apps")
        return (0 until apps.length()).mapNotNull { i ->
            runCatching {
                val o = apps.getJSONObject(i)
                val play = o.optString("source") == "play"
                StoreApp(
                    repo = if (play) "play:" + o.getString("package") else o.getString("repo"),
                    name = o.getString("name"),
                    packageName = o.optString("package").ifBlank { null },
                    category = runCatching { StoreCategory.valueOf(o.optString("category").uppercase(Locale.ROOT)) }
                        .getOrDefault(StoreCategory.TOOLS),
                    summaryEn = o.optString("en"),
                    summaryId = o.optString("id_ID"),
                    icon = o.optString("icon").ifBlank { null },
                    featured = o.optBoolean("featured"),
                    curated = true,
                    signer = o.optString("signer").ifBlank { null }?.lowercase(Locale.ROOT),
                    playStore = play,
                    developer = o.optString("developer").ifBlank { null },
                )
            }.getOrNull()
        }
    }

    private fun version(text: String) = runCatching { JSONObject(text).optInt("version") }.getOrDefault(0)

    /** The catalog shipped in the app, replaced by the published one when that is newer. */
    fun load(context: Context): List<StoreApp> {
        val bundled = context.assets.open("store/catalog.json").bufferedReader().use { it.readText() }
        val cached = File(context.filesDir, "store_catalog.json").takeIf { it.exists() }?.readText()
        val text = if (cached != null && version(cached) >= version(bundled)) cached else bundled
        return runCatching { parse(text) }.getOrElse { parse(bundled) }
    }

    /** Fetches the published catalog (it can list new apps without a BDeck update). */
    fun refresh(context: Context) {
        val text = runCatching { Http.get(REMOTE) }.getOrNull() ?: return
        if (runCatching { parse(text) }.getOrNull().isNullOrEmpty()) return
        File(context.filesDir, "store_catalog.json").writeText(text)
    }
}

/** Plain HTTPS with GitHub's rate limit turned into a readable message. */
/**
 * The user's own GitHub token, raising GitHub's limit from 60 to 5,000 requests an hour.
 * Sealed with the Android Keystore on this device and sent only to api.github.com.
 */
object GitHubToken {
    private const val PREFS = "store"
    private const val KEY_ALIAS = "bdeck_github_token"
    private val _value = MutableStateFlow<String?>(null)
    val value: StateFlow<String?> = _value
    @Volatile private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        _value.value = prefs(context).getString("github_token", null)?.let { Secrets.open(KEY_ALIAS, it) }
    }

    /** False when the Keystore could not seal it: then nothing is kept. */
    fun save(context: Context, token: String): Boolean {
        val sealed = Secrets.seal(KEY_ALIAS, token) ?: return false
        prefs(context).edit().putString("github_token", sealed).apply()
        loaded = true
        _value.value = token
        return true
    }

    fun clear(context: Context) {
        prefs(context).edit().remove("github_token").apply()
        loaded = true
        _value.value = null
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** What GitHub allows this token (or this device without one) per hour. */
data class RateLimit(val limit: Int, val remaining: Int)

internal object Http {
    private const val GITHUB_API = "https://api.github.com/"

    fun get(url: String, accept: String? = null, token: String? = GitHubToken.value.value): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.setRequestProperty("User-Agent", "BDeck-Store")
        accept?.let { c.setRequestProperty("Accept", it) }
        if (url.startsWith(GITHUB_API)) token?.takeIf { it.isNotBlank() }?.let { c.setRequestProperty("Authorization", "Bearer $it") }
        try {
            val code = c.responseCode
            if (code == 401) throw StoreException("token")
            if (code == 403 || code == 429) {
                val reset = c.getHeaderField("X-RateLimit-Reset")?.toLongOrNull()
                val minutes = reset?.let { ((it * 1000 - System.currentTimeMillis()) / 60_000).coerceAtLeast(1) }
                throw StoreException("rate:${minutes ?: 60}")
            }
            if (code == 404) throw StoreException("notfound")
            if (code !in 200..299) throw StoreException("http:$code")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}

object GitHubStore {
    private const val API = "https://api.github.com"
    private val releases = HashMap<String, Pair<Long, StoreRelease?>>()
    private val infos = HashMap<String, Pair<Long, StoreRepoInfo>>()
    private const val CACHE_MS = 30 * 60_000L

    /** Checks a token before it is saved: "token" when GitHub refuses it. */
    fun rateLimit(token: String?): RateLimit {
        val core = JSONObject(Http.get("$API/rate_limit", "application/vnd.github+json", token)).getJSONObject("resources").getJSONObject("core")
        return RateLimit(core.optInt("limit"), core.optInt("remaining"))
    }

    private val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    /** The APK in a release that fits this device: its CPU first, then universal, never another CPU's. */
    fun pickApk(names: List<String>, abis: List<String> = Build.SUPPORTED_ABIS.toList()): String? {
        val all = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86", "arm64", "armv7", "armeabi")
        fun abiOf(name: String) = all.firstOrNull { name.lowercase(Locale.ROOT).contains(it) }
        val apks = names.filter { it.endsWith(".apk", ignoreCase = true) }
        val usable = apks.filterNot { it.contains("debug", ignoreCase = true) }.ifEmpty { apks }
        fun score(name: String): Int {
            val abi = abiOf(name) ?: return if (name.contains("universal", ignoreCase = true)) 2 else 1
            val index = abis.indexOfFirst { a -> a == abi || (abi == "arm64" && a == "arm64-v8a") || (abi.startsWith("armv7") && a == "armeabi-v7a") }
            return if (index < 0) -1 else 10 - index
        }
        return usable.map { it to score(it) }.filter { it.second >= 0 }.maxByOrNull { it.second }?.first
    }

    fun parseRelease(text: String): StoreRelease {
        val o = JSONObject(text)
        val assets = o.optJSONArray("assets") ?: JSONArray()
        val list = (0 until assets.length()).map { assets.getJSONObject(it) }
        val chosen = pickApk(list.map { it.getString("name") })?.let { name -> list.first { it.getString("name") == name } }
        return StoreRelease(
            tag = o.optString("tag_name"),
            notes = o.optString("body").take(4000),
            apkName = chosen?.getString("name"),
            apkUrl = chosen?.getString("browser_download_url"),
            apkSize = chosen?.optLong("size") ?: 0,
            publishedAt = runCatching { iso.parse(o.optString("published_at"))!!.time }.getOrDefault(0L),
        )
    }

    fun latestRelease(repo: String, fresh: Boolean = false): StoreRelease? {
        val now = System.currentTimeMillis()
        if (!fresh) releases[repo]?.takeIf { now - it.first < CACHE_MS }?.let { return it.second }
        val release = try {
            parseRelease(Http.get("$API/repos/$repo/releases/latest", "application/vnd.github+json"))
        } catch (e: StoreException) {
            if (e.message == "notfound") null else throw e
        }
        releases[repo] = now to release
        return release
    }

    fun repoInfo(repo: String): StoreRepoInfo {
        infos[repo]?.takeIf { System.currentTimeMillis() - it.first < CACHE_MS }?.let { return it.second }
        val o = JSONObject(Http.get("$API/repos/$repo", "application/vnd.github+json"))
        val info = StoreRepoInfo(
            description = o.optString("description").takeUnless { it == "null" }.orEmpty(),
            stars = o.optInt("stargazers_count"),
            license = o.optJSONObject("license")?.optString("spdx_id")?.takeUnless { it.isBlank() || it == "NOASSERTION" },
            homepage = o.optString("homepage").takeUnless { it.isBlank() || it == "null" },
        )
        infos[repo] = System.currentTimeMillis() to info
        return info
    }

    /** Android apps on GitHub matching [query], most starred first. */
    fun search(query: String): List<StoreApp> {
        val q = URLEncoder.encode("$query android in:name,description,topics fork:false", "UTF-8")
        val items = JSONObject(Http.get("$API/search/repositories?q=$q&sort=stars&per_page=30", "application/vnd.github+json"))
            .getJSONArray("items")
        return (0 until items.length()).map { i ->
            val o = items.getJSONObject(i)
            StoreApp(
                repo = o.getString("full_name"),
                name = o.getString("name"),
                summaryEn = o.optString("description").takeUnless { it == "null" }.orEmpty(),
            )
        }
    }
}

/** Version names compared part by part ("v1.10.2" > "1.9"); null when either has no number in it. */
fun compareVersions(a: String, b: String): Int? {
    fun parts(v: String) = Regex("\\d+").findAll(v.substringBefore('-').substringBefore('+')).map { it.value.toLong() }.toList()
    val x = parts(a)
    val y = parts(b)
    if (x.isEmpty() || y.isEmpty()) return null
    for (i in 0 until maxOf(x.size, y.size)) {
        val d = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
        if (d != 0) return d
    }
    return 0
}

/**
 * Whether [release] is newer than what is installed: by version number when both read as one,
 * otherwise by date (released after the app was last installed or updated).
 */
fun isUpdate(installedVersion: String?, installedAt: Long, release: StoreRelease): Boolean {
    if (release.apkUrl == null) return false
    val byVersion = installedVersion?.let { compareVersions(release.tag, it) }
    if (byVersion != null && Regex("\\d+\\.\\d+").containsMatchIn(release.tag)) return byVersion > 0
    return release.publishedAt > installedAt + 60 * 60_000L
}

object Store {
    private const val PREFS = "store"
    private const val CHANNEL = "store_updates"
    private const val ACTION_INSTALL_RESULT = "com.bilhaqtech.win11launcher.STORE_INSTALL_RESULT"
    private const val CHECK_EVERY_MS = 6 * 60 * 60_000L
    private const val CHECK_WITH_TOKEN_MS = 60 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _states = MutableStateFlow<Map<String, InstallState>>(emptyMap())
    val states: StateFlow<Map<String, InstallState>> = _states

    /** Repositories with a newer release than the installed app, from the last check. */
    private val _updates = MutableStateFlow<Map<String, StoreRelease>>(emptyMap())
    val updates: StateFlow<Map<String, StoreRelease>> = _updates

    /** Bumped when an app was installed or removed, so pages read the package list again. */
    private val _installedVersion = MutableStateFlow(0)
    val installedVersion: StateFlow<Int> = _installedVersion

    private var receiverRegistered = false

    private fun setState(repo: String, state: InstallState?) {
        _states.value = if (state == null) _states.value - repo else _states.value + (repo to state)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Package installed from a repository by the Store (search results have no package name up front). */
    fun packageFor(context: Context, app: StoreApp): String? =
        app.packageName ?: prefs(context).getString("pkg:${app.repo}", null)

    fun installedInfo(context: Context, app: StoreApp): PackageInfo? {
        val pkg = packageFor(context, app) ?: return null
        return runCatching { context.packageManager.getPackageInfo(pkg, 0) }.getOrNull()
    }

    /** Apps the Store knows are installed: catalog apps present on the tablet and everything it installed. */
    fun installedApps(context: Context, catalog: List<StoreApp>): List<StoreApp> {
        val known = prefs(context).all.keys.filter { it.startsWith("pkg:") }.map { it.removePrefix("pkg:") }
        val extra = known.filter { repo -> catalog.none { it.repo == repo } }.map { repo ->
            StoreApp(repo = repo, name = prefs(context).getString("name:$repo", null) ?: repo.substringAfter('/'))
        }
        return (catalog + extra).filter { !it.playStore && installedInfo(context, it) != null }
    }

    fun signerSha256(info: PackageInfo): List<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }
        } else {
            @Suppress("DEPRECATION") info.signatures
        }.orEmpty()
        return signatures.map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }

    internal fun signingFlag() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES
        else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES

    /** Downloads, checks and installs the latest release of [app]. */
    fun install(context: Context, app: StoreApp) {
        val appContext = context.applicationContext
        if (_states.value[app.repo].let { it != null && it !is InstallState.Failed }) return
        setState(app.repo, InstallState.Downloading(0f))
        scope.launch {
            try {
                val release = withContext(Dispatchers.IO) { GitHubStore.latestRelease(app.repo, fresh = true) }
                    ?: throw StoreException("norelease")
                val url = release.apkUrl ?: throw StoreException("noapk")
                val file = withContext(Dispatchers.IO) { download(appContext, url, app.repo) }
                setState(app.repo, InstallState.Verifying)
                val pkg = withContext(Dispatchers.IO) { verify(appContext, app, file) }
                prefs(appContext).edit().putString("pkg:${app.repo}", pkg).putString("name:${app.repo}", app.name).apply()
                setState(app.repo, InstallState.Installing)
                if (ShizukuShell.isReady) installWithShell(appContext, app, file) else installWithSystem(appContext, app, file)
            } catch (e: StoreException) {
                setState(app.repo, InstallState.Failed(e.message ?: "error"))
            } catch (e: Exception) {
                setState(app.repo, InstallState.Failed("net"))
            }
        }
    }

    /** Key of an APK file the user opened in File Explorer, in [states]. */
    fun fileKey(file: File) = "file:" + file.absolutePath

    /** Installs an APK file from the tablet (File Explorer, Phone Link): the file itself is kept. */
    fun installFile(context: Context, file: File) {
        val appContext = context.applicationContext
        val app = StoreApp(repo = fileKey(file), name = file.nameWithoutExtension)
        if (_states.value[app.repo].let { it != null && it !is InstallState.Failed }) return
        setState(app.repo, InstallState.Installing)
        if (ShizukuShell.isReady) installWithShell(appContext, app, file) else installWithSystem(appContext, app, file)
    }

    fun clearFailure(repo: String) {
        if (_states.value[repo] is InstallState.Failed) setState(repo, null)
    }

    private fun download(context: Context, url: String, repo: String): File {
        // App-specific external storage: Shizuku's shell can read it for a silent install
        val dir = File(context.getExternalFilesDir(null) ?: context.cacheDir, "store").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, repo.replace('/', '_') + ".apk")
        var c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "BDeck-Store")
        c.instanceFollowRedirects = true
        if (c.responseCode !in 200..299) throw StoreException("http:${c.responseCode}")
        val total = c.contentLengthLong
        c.inputStream.use { input ->
            file.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                var lastReported = 0f
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    done += n
                    if (total > 0) {
                        val p = done.toFloat() / total
                        if (p - lastReported >= 0.01f) {
                            lastReported = p
                            scope.launch { setState(repo, InstallState.Downloading(p)) }
                        }
                    }
                }
            }
        }
        c.disconnect()
        return file
    }

    /**
     * The APK must be the app the catalog names, signed like the copy already installed (Android refuses
     * otherwise anyway), and like the first copy the Store installed, or by the catalog's pinned signer.
     */
    private fun verify(context: Context, app: StoreApp, file: File): String {
        val pm = context.packageManager
        val archive = pm.getPackageArchiveInfo(file.path, signingFlag()) ?: throw StoreException("badapk")
        val pkg = archive.packageName
        if (app.packageName != null && app.packageName != pkg) throw StoreException("wrongpackage")
        val signers = signerSha256(archive)
        if (signers.isEmpty()) throw StoreException("unsigned")
        app.signer?.let { pin -> if (pin !in signers) throw StoreException("signer") }
        val installed = runCatching { pm.getPackageInfo(pkg, signingFlag()) }.getOrNull()
        if (installed != null && signerSha256(installed).none { it in signers }) throw StoreException("signer")
        val remembered = prefs(context).getString("signer:$pkg", null)
        if (remembered != null && remembered !in signers) throw StoreException("signer")
        prefs(context).edit().putString("signer:$pkg", signers.first()).apply()
        return pkg
    }

    private fun installWithShell(context: Context, app: StoreApp, file: File) {
        val path = "'" + file.absolutePath.replace("'", "'\\''") + "'"
        ShizukuShell.launch("pm install -r -i ${context.packageName} $path") { out ->
            if (out?.contains("Success") == true) finished(context, app, file)
            else installWithSystem(context, app, file) // e.g. the shell cannot read the file: ask the system
        }
    }

    private fun installWithSystem(context: Context, app: StoreApp, file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            setState(app.repo, InstallState.Failed("permission"))
            return
        }
        registerReceiver(context)
        runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val intent = Intent(ACTION_INSTALL_RESULT).setPackage(context.packageName).putExtra("repo", app.repo)
                    .putExtra("file", file.path)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(context, id, intent, flags).intentSender)
            }
        }.onFailure { setState(app.repo, InstallState.Failed("install")) }
    }

    /** Opens the screen where the user allows BDeck to install apps. */
    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun registerReceiver(context: Context) {
        if (receiverRegistered) return
        receiverRegistered = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val repo = intent.getStringExtra("repo") ?: return
                when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        setState(repo, InstallState.WaitingForUser)
                        @Suppress("DEPRECATION")
                        val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                        confirm?.let { runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                    }
                    PackageInstaller.STATUS_SUCCESS -> {
                        val file = intent.getStringExtra("file")?.let(::File)
                        finished(c, StoreApp(repo = repo, name = repo), file)
                    }
                    PackageInstaller.STATUS_FAILURE_ABORTED -> setState(repo, null)
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> setState(repo, InstallState.Failed("conflict"))
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> setState(repo, InstallState.Failed("incompatible"))
                    PackageInstaller.STATUS_FAILURE_STORAGE -> setState(repo, InstallState.Failed("storage"))
                    PackageInstaller.STATUS_FAILURE_INVALID -> setState(repo, InstallState.Failed("badapk"))
                    else -> setState(repo, InstallState.Failed("install"))
                }
            }
        }
        ContextCompat.registerReceiver(context.applicationContext, receiver, IntentFilter(ACTION_INSTALL_RESULT), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun finished(context: Context, app: StoreApp, file: File?) {
        // Only the Store's own downloads are removed: an APK the user opened stays where it was
        if (!app.repo.startsWith("file:")) file?.delete()
        setState(app.repo, null)
        _updates.value = _updates.value - app.repo
        _installedVersion.value++
        // Store apps open in desktop windows: make sure Android allows it for this app too
        if (ShizukuShell.isReady && !WindowMode.status(context).forceResizable) {
            ShizukuShell.launch(
                "settings put global enable_freeform_support 1; settings put global force_resizable_activities 1; " +
                    "settings put global enable_non_resizable_multi_window 1"
            ) {}
        }
    }

    fun uninstall(context: Context, app: StoreApp) {
        val pkg = packageFor(context, app) ?: return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Opens the app's page in Google Play (the website when the Play app is missing). */
    fun openPlay(context: Context, packageName: String) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(market) }.isFailure) {
            HomeEvents.openUrl.tryEmit("https://play.google.com/store/apps/details?id=$packageName")
        }
    }

    /** Opens the app in a desktop window. */
    fun open(context: Context, app: StoreApp): Boolean {
        val pkg = packageFor(context, app) ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return WindowMode.start(context, intent, forceWindow = true)
    }

    /** How well an installed app fits in a desktop window. */
    enum class WindowFit { WINDOWED, FORCED, NEEDS_SETUP }

    fun windowFit(context: Context, app: StoreApp): WindowFit? {
        val info = installedInfo(context, app) ?: return null
        val status = WindowMode.status(context)
        if (!status.ready) return WindowFit.NEEDS_SETUP
        // Apps built for Android 7+ are resizable unless they opt out; forcing covers the rest
        val target = info.applicationInfo?.targetSdkVersion ?: 0
        return if (target >= Build.VERSION_CODES.N && !lockedOrientation(context, info.packageName)) WindowFit.WINDOWED
        else if (status.forceResizable) WindowFit.FORCED else WindowFit.NEEDS_SETUP
    }

    private fun lockedOrientation(context: Context, pkg: String): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)?.component ?: return false
        val a = runCatching { context.packageManager.getActivityInfo(launch, 0) }.getOrNull() ?: return false
        return a.screenOrientation in setOf(1, 7, 9, 12) // portrait, sensorPortrait, reversePortrait, userPortrait
    }

    /** Looks for newer releases of every installed Store app. */
    suspend fun checkUpdates(context: Context, catalog: List<StoreApp>): Map<String, StoreRelease> = withContext(Dispatchers.IO) {
        val found = mutableMapOf<String, StoreRelease>()
        installedApps(context, catalog).forEach { app ->
            val info = installedInfo(context, app) ?: return@forEach
            val release = runCatching { GitHubStore.latestRelease(app.repo, fresh = true) }.getOrNull() ?: return@forEach
            if (isUpdate(info.versionName, info.lastUpdateTime, release)) found[app.repo] = release
        }
        prefs(context).edit().putLong("lastCheck", System.currentTimeMillis()).apply()
        withContext(Dispatchers.Main) { _updates.value = found }
        found
    }

    /** From the automation clock: checks every few hours and posts a notification when something is new. */
    fun checkIfDue(context: Context) {
        val app = context.applicationContext
        GitHubToken.load(app)
        val every = if (GitHubToken.value.value != null) CHECK_WITH_TOKEN_MS else CHECK_EVERY_MS
        if (System.currentTimeMillis() - prefs(app).getLong("lastCheck", 0) < every) return
        prefs(app).edit().putLong("lastCheck", System.currentTimeMillis()).apply()
        scope.launch {
            CatalogHolder.ensure(app)
            val previous = _updates.value.keys
            val found = runCatching { checkUpdates(app, CatalogHolder.apps.value) }.getOrNull() ?: return@launch
            if (found.isNotEmpty() && found.keys != previous) notifyUpdates(app, found.size)
        }
    }

    private fun notifyUpdates(context: Context, count: Int) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val indonesian = Snipping.indonesian(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, if (indonesian) "Pembaruan aplikasi" else "App updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context, 41,
            Intent(context, MainActivity::class.java).setAction(ACTION_OPEN_STORE_UPDATES).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (indonesian) "$count aplikasi punya versi baru" else if (count == 1) "1 app has a new version" else "$count apps have a new version"
        runCatching {
            nm.notify(
                41,
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle(if (indonesian) "Pembaruan tersedia di BDeck Store" else "Updates available in BDeck Store")
                    .setContentText(text)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
            )
        }
    }

    const val ACTION_OPEN_STORE_UPDATES = "com.bilhaqtech.win11launcher.OPEN_STORE_UPDATES"
}

/** The catalog, loaded once per process and refreshed from GitHub in the background. */
object CatalogHolder {
    private val _apps = MutableStateFlow<List<StoreApp>>(emptyList())
    val apps: StateFlow<List<StoreApp>> = _apps

    suspend fun ensure(context: Context) {
        if (_apps.value.isEmpty()) _apps.value = withContext(Dispatchers.IO) { StoreCatalog.load(context) }
    }

    suspend fun refresh(context: Context) {
        withContext(Dispatchers.IO) { StoreCatalog.refresh(context) }
        _apps.value = withContext(Dispatchers.IO) { StoreCatalog.load(context) }
    }
}

/** App icons from GitHub, kept small in memory and on disk. */
object StoreIcons {
    private val memory = LruCache<String, Bitmap>(80)

    fun cached(url: String): Bitmap? = memory.get(url)

    suspend fun load(context: Context, url: String): Bitmap? = if (url.isBlank()) null else memory.get(url) ?: withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "store_icons/${url.hashCode()}.png")
        val bitmap = if (file.exists()) BitmapFactory.decodeFile(file.path) else runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("User-Agent", "BDeck-Store")
            val bytes = c.inputStream.use { it.readBytes() }
            c.disconnect()
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            Bitmap.createScaledBitmap(decoded, 96, 96, true).also { small ->
                file.parentFile?.mkdirs()
                file.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }.getOrNull()
        bitmap?.also { memory.put(url, it) }
    }
}
