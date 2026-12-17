package com.bilhaqtech.win11launcher

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Focus Assist: Do Not Disturb (priority only) while a game or a full-screen app (no status bar) is in front,
 * and back to normal when it leaves. It only turns DND off again if it turned it on itself.
 */
object FocusAssist {
    private const val PREFS = "focus_assist"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled

    /** True while focus is on; the desktop holds its notification banners meanwhile. */
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active

    private var turnedOnByUs = false

    fun load(context: Context) {
        _enabled.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", false)
    }

    fun setEnabled(context: Context, on: Boolean) {
        _enabled.value = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", on).apply()
        if (!on) onForeground(context, false)
    }

    fun isGame(context: Context, packageName: String): Boolean = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info.category == ApplicationInfo.CATEGORY_GAME) ||
            @Suppress("DEPRECATION") (info.flags and ApplicationInfo.FLAG_IS_GAME != 0)
    }.getOrDefault(false)

    /** Called by the window service with whether a game or full-screen app is in front. */
    fun onForeground(context: Context, immersive: Boolean) {
        val want = _enabled.value && immersive
        if (want == _active.value) return
        _active.value = want
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        if (want) {
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                turnedOnByUs = true
            }
        } else if (turnedOnByUs) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            turnedOnByUs = false
        }
    }
}

/**
 * Dark mode on a schedule: between [from] and [to] (minutes of the day, may wrap past midnight) Android's
 * dark theme is switched on through Shizuku, and the Bloom wallpaper follows (light by day, dark at night).
 */
object ThemeSchedule {
    private const val PREFS = "theme_schedule"

    data class Settings(val enabled: Boolean = false, val from: Int = 19 * 60, val to: Int = 6 * 60)

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings

    /** Whether it is the dark part of the day now; null while the schedule is off. */
    private val _dark = MutableStateFlow<Boolean?>(null)
    val dark: StateFlow<Boolean?> = _dark

    private var appliedToSystem: Boolean? = null

    fun isDark(minuteOfDay: Int, from: Int, to: Int): Boolean =
        if (from == to) false else if (from < to) minuteOfDay in from until to else minuteOfDay >= from || minuteOfDay < to

    fun format(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

    fun load(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _settings.value = Settings(p.getBoolean("enabled", false), p.getInt("from", 19 * 60), p.getInt("to", 6 * 60))
        tick()
    }

    fun update(context: Context, settings: Settings) {
        _settings.value = settings
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", settings.enabled).putInt("from", settings.from).putInt("to", settings.to).apply()
        appliedToSystem = null
        tick()
    }

    /** Every minute (from the automation clock) and after a change. */
    fun tick(now: Calendar = Calendar.getInstance()) {
        val s = _settings.value
        if (!s.enabled) {
            _dark.value = null
            return
        }
        val dark = isDark(now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE), s.from, s.to)
        _dark.value = dark
        if (appliedToSystem != dark && ShizukuShell.isReady) {
            appliedToSystem = dark
            ShizukuShell.launch("cmd uimode night ${if (dark) "yes" else "no"}") {}
        }
    }

    /** The wallpaper to show for this part of the day, when the user is on one of the Bloom pair. */
    fun wallpaperFor(current: WallpaperTheme, dark: Boolean): WallpaperTheme = when (current) {
        WallpaperTheme.BLOOM_LIGHT, WallpaperTheme.BLOOM_DARK -> if (dark) WallpaperTheme.BLOOM_DARK else WallpaperTheme.BLOOM_LIGHT
        else -> current
    }
}

/** Startup apps: opened once after the tablet starts, like Windows' Startup apps. */
object StartupApps {
    private const val PREFS = "startup_apps"

    private val _apps = MutableStateFlow<Set<String>>(emptySet())
    /** "package/activity" keys (see InstalledApp.key). */
    val apps: StateFlow<Set<String>> = _apps

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun load(context: Context) {
        _apps.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet("apps", emptySet()).orEmpty()
    }

    fun set(context: Context, key: String, on: Boolean) {
        _apps.value = if (on) _apps.value + key else _apps.value - key
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet("apps", _apps.value).apply()
    }

    /** When the tablet booted, to the minute; the same value for every launcher restart until the next boot. */
    fun bootMinute(now: Long = System.currentTimeMillis(), sinceBoot: Long = SystemClock.elapsedRealtime()): Long =
        (now - sinceBoot) / 60_000

    /** True once per boot: the first launcher start after the tablet started. */
    fun isFirstStartSinceBoot(context: Context, boot: Long = bootMinute()): Boolean {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = p.getLong("boot", Long.MIN_VALUE)
        // Clock changes move the computed boot time a little; a real reboot moves it a lot or the counter resets
        if (kotlin.math.abs(boot - last) <= 2) return false
        p.edit().putLong("boot", boot).apply()
        return true
    }

    fun runIfBooted(context: Context) {
        load(context)
        if (!isFirstStartSinceBoot(context) || _apps.value.isEmpty()) return
        val app = context.applicationContext
        scope.launch {
            delay(4000) // let the desktop settle first
            _apps.value.mapNotNull(ComponentName::unflattenFromString).forEach { component ->
                runCatching {
                    WindowMode.start(
                        app,
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component)
                            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    )
                }
                delay(1500)
            }
        }
    }
}
