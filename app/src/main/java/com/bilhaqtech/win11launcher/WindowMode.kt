package com.bilhaqtech.win11launcher

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings

/**
 * Opening Android apps as Windows-style windows (Android "freeform" mode).
 *
 * Freeform has to be switched on once in Developer options ("Enable freeform windows" and
 * "Force activities to be resizable", then restart). After that the launcher can give every app it
 * starts a window size and position.
 */
object WindowMode {
    private const val PREFS = "win11_windows"
    private const val KEY_OPEN_IN_WINDOWS = "open_in_windows"
    private const val WINDOWING_MODE_FREEFORM = 5

    data class Status(
        val deviceSupports: Boolean,
        val freeformEnabled: Boolean,
        val forceResizable: Boolean,
    ) {
        /** Apps can actually be opened as windows. */
        val ready: Boolean get() = freeformEnabled || deviceSupports
    }

    fun status(context: Context): Status {
        val resolver = context.contentResolver
        return Status(
            deviceSupports = context.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT),
            freeformEnabled = Settings.Global.getInt(resolver, "enable_freeform_support", 0) != 0,
            forceResizable = Settings.Global.getInt(resolver, "force_resizable_activities", 0) != 0,
        )
    }

    fun isOpenInWindowsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_OPEN_IN_WINDOWS, true)

    fun setOpenInWindows(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_OPEN_IN_WINDOWS, enabled).apply()
    }

    fun openDeveloperOptions(context: Context) {
        val intents = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), // tap "Build number" 7x to unlock Developer options
        )
        for (intent in intents) {
            if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    private var launchCount = 0

    /**
     * Starts [intent] in a window when freeform is available and enabled by the user, otherwise
     * normally (full screen). Returns false if the activity could not be started.
     */
    fun start(context: Context, intent: Intent, forceWindow: Boolean = false): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pkg = intent.component?.packageName ?: intent.`package`
        val options = launchOptions(context, forceWindow, pkg) ?: return runCatching { context.startActivity(intent) }.isSuccess
        return runCatching { context.startActivity(intent, options) }.isSuccess ||
            runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Freeform options for the next app window (cascaded), or null when apps open full screen. */
    fun launchOptions(context: Context, forceWindow: Boolean = false, packageName: String? = null): Bundle? {
        val windowed = forceWindow || (isOpenInWindowsEnabled(context) && status(context).ready)
        if (!windowed) return null
        val metrics = context.resources.displayMetrics
        // Reopen where it was last time, like Windows; a new app cascades
        val remembered = packageName?.let { WindowBoundsStore.recall(context, it, metrics.widthPixels, metrics.heightPixels) }
        val bounds = remembered ?: cascadeBounds(
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels,
            reservedBottom = (TaskbarHeight.value * metrics.density).toInt(),
            reservedTop = (TopBarHeight.value * metrics.density).toInt(),
            index = launchCount++,
            step = (32 * metrics.density).toInt(),
        )
        return freeformOptions(bounds).toBundle()
    }

    fun freeformOptions(bounds: Rect?): ActivityOptions {
        val options = ActivityOptions.makeBasic()
        if (bounds != null) options.setLaunchBounds(bounds)
        // Not in the public SDK; without it some builds open the app full screen despite the bounds.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    .invoke(options, WINDOWING_MODE_FREEFORM)
            }
        }
        return options
    }

    /**
     * Window bounds for the [index]th app opened: about 60% x 70% of the screen, centred above the
     * taskbar, each new window shifted diagonally like Windows' cascade.
     */
    fun cascadeBounds(screenWidth: Int, screenHeight: Int, reservedBottom: Int, index: Int, step: Int, reservedTop: Int = 0): Rect {
        val usableHeight = screenHeight - reservedBottom - reservedTop
        val w = (screenWidth * 0.6f).toInt().coerceAtLeast(minOf(screenWidth, 360))
        val h = (usableHeight * 0.75f).toInt().coerceAtLeast(minOf(usableHeight, 320))
        val maxShift = maxOf(1, minOf((screenWidth - w) / 2, (usableHeight - h) / 2) / maxOf(step, 1))
        val shift = (index % (maxShift + 1)) * step
        val left = (screenWidth - w) / 2 - (maxShift * step) / 2 + shift
        val top = (usableHeight - h) / 2 - (maxShift * step) / 2 + shift
        val l = left.coerceIn(0, screenWidth - w)
        val t = top.coerceIn(0, usableHeight - h)
        return Rect(l, t + reservedTop, l + w, t + reservedTop + h)
    }
}
