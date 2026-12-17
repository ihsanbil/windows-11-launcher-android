package com.bilhaqtech.win11launcher

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

/**
 * Runs inside the process Shizuku starts as the ADB shell user (uid 2000), never in the app.
 * Shizuku creates it by class name, so it keeps both constructors and its name (see proguard-rules).
 */
class ShellService() : IShellService.Stub() {
    @Suppress("unused") // Shizuku passes a context on versions that support it
    constructor(context: Context) : this()

    override fun destroy() {
        System.exit(0)
    }

    override fun exec(command: String): String = runCatching {
        val process = ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor()
        output
    }.getOrElse { "error: ${it.message}" }
}

/**
 * Shell (ADB) level access through Shizuku, without root: force stop, freeform setup, sleep,
 * screenshots, real CPU and per-app memory. Every caller has a fallback for when it is off.
 */
object ShizukuShell {
    enum class State { NOT_INSTALLED, NOT_RUNNING, NO_PERMISSION, READY }

    const val PACKAGE = "moe.shizuku.privileged.api"
    private const val REQUEST_CODE = 7101

    private val _state = MutableStateFlow(State.NOT_RUNNING)
    val state: StateFlow<State> = _state
    val isReady: Boolean get() = _state.value == State.READY && service != null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var app: Context
    @Volatile private var service: IShellService? = null
    private var bound = false

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(app.packageName, ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = binder?.takeIf { it.pingBinder() }?.let(IShellService.Stub::asInterface)
            refresh()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            bound = false
            refresh()
        }
    }

    /** Starts listening for Shizuku; safe to call from every entry point. */
    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        if (android.os.Build.FINGERPRINT == "robolectric") return
        runCatching {
            Shizuku.addBinderReceivedListenerSticky { refresh() }
            Shizuku.addBinderDeadListener { service = null; bound = false; refresh() }
            Shizuku.addRequestPermissionResultListener { code, _ -> if (code == REQUEST_CODE) refresh() }
        }
        refresh()
    }

    fun refresh() {
        if (!::app.isInitialized) return
        val next = when {
            !installed() -> State.NOT_INSTALLED
            !runCatching { Shizuku.pingBinder() }.getOrDefault(false) -> State.NOT_RUNNING
            runCatching { Shizuku.isPreV11() }.getOrDefault(true) -> State.NOT_RUNNING
            runCatching { Shizuku.checkSelfPermission() }.getOrDefault(-1) != PackageManager.PERMISSION_GRANTED -> State.NO_PERMISSION
            else -> State.READY
        }
        if (next == State.READY && service == null && !bound) {
            bound = runCatching { Shizuku.bindUserService(args, connection); true }.getOrDefault(false)
        }
        _state.value = next
    }

    private fun installed(): Boolean =
        runCatching { app.packageManager.getPackageInfo(PACKAGE, 0); true }.getOrDefault(false)

    /** Asks Shizuku for access (its own dialog), or opens Shizuku so the user can start it. */
    fun requestAccess(context: Context) {
        when (_state.value) {
            State.NO_PERMISSION -> runCatching { Shizuku.requestPermission(REQUEST_CODE) }
            State.NOT_RUNNING -> context.packageManager.getLaunchIntentForPackage(PACKAGE)?.let { WindowMode.start(context, it) }
            State.NOT_INSTALLED -> WindowMode.start(
                context,
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://shizuku.rikka.app/download/"))
            )
            State.READY -> Unit
        }
    }

    /** Runs [command] as the shell user; null when Shizuku is not ready or the call failed. */
    suspend fun run(command: String): String? = withContext(Dispatchers.IO) {
        if (_state.value != State.READY) return@withContext null
        val shell = service ?: withTimeoutOrNull(3000) {
            while (service == null) delay(50)
            service
        } ?: return@withContext null
        runCatching { shell.exec(command) }.getOrNull()
    }

    /** Fire and forget. */
    fun launch(command: String, then: (String?) -> Unit = {}) {
        scope.launch {
            val out = run(command)
            withContext(Dispatchers.Main) { then(out) }
        }
    }

    /** Packages a force stop must never reach: the desktop itself, Android's UI, and Shizuku. */
    fun canForceStop(packageName: String): Boolean =
        packageName.isNotBlank() && packageName != app.packageName && packageName != PACKAGE &&
            packageName != "com.android.systemui" && packageName != "android" && packageName.matches(PACKAGE_NAME)

    private val PACKAGE_NAME = Regex("[A-Za-z0-9_.]+")

    /** Wipes an app's data and cache (pm clear), like a fresh install; [done] gets whether it worked. */
    fun clearData(packageName: String, done: (Boolean) -> Unit) {
        if (!isReady || !canForceStop(packageName)) return done(false)
        launch("pm clear $packageName") { out -> done(out?.contains("Success") == true) }
    }

    /** Really ends an app, like End task on Windows. False when Shizuku is not ready. */
    fun forceStop(packageName: String): Boolean {
        if (!isReady || !canForceStop(packageName)) return false
        launch("am force-stop $packageName")
        return true
    }
}
