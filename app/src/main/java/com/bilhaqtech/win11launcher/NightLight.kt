package com.bilhaqtech.win11launcher

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Night light over the whole screen, other apps and the status bar included, like Windows.
 *
 * Android gives apps no colour-temperature control, so this lays a warm, untouchable layer on top
 * of everything: through the title bar (accessibility) service when it is on, else through
 * "Display over other apps". With neither, the desktop tints only itself.
 */
object NightLight {
    private const val PREFS = "night_light"
    private const val KEY_STRENGTH = "strength"
    const val DEFAULT_STRENGTH = 0.5f

    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var on = false
    private var strength = DEFAULT_STRENGTH

    private var view: View? = null
    private var viewHost: WindowManager? = null
    private var viewType = 0

    private val _systemWide = MutableStateFlow(false)
    /** True while the layer covers other apps too; false means the desktop has to tint itself. */
    val systemWide: StateFlow<Boolean> = _systemWide

    fun savedStrength(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(KEY_STRENGTH, DEFAULT_STRENGTH)

    fun saveStrength(context: Context, value: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat(KEY_STRENGTH, value.coerceIn(0f, 1f)).apply()
    }

    /** Warm amber; stronger means more opaque. Alpha 0.10 .. 0.50. */
    fun tintAlpha(strength: Float): Float = 0.10f + 0.40f * strength.coerceIn(0f, 1f)

    fun tintColor(strength: Float): Int {
        val a = (tintAlpha(strength) * 255).toInt()
        return Color.argb(a, 0xF0, 0x8C, 0x1E)
    }

    /** Turns the layer on or off and sets how warm it is. */
    fun apply(context: Context, enabled: Boolean, strength: Float) {
        app = context.applicationContext
        on = enabled
        this.strength = strength
        main.post { refresh() }
    }

    /** The service came up (possibly in a fresh process): restore what the user left on. */
    fun onServiceConnected(context: Context) {
        app = context.applicationContext
        on = DesktopStore(context).load()?.nightLightEnabled ?: false
        strength = savedStrength(context)
        main.post { refresh() }
    }

    fun onServiceGone() {
        main.post {
            if (viewType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) remove()
            refresh()
        }
    }

    fun canDrawOverlays(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    fun requestOverlayPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val specific = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(specific.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun refresh() {
        if (!on) { remove(); return }
        val service = WinPowerService.instance
        val context = app
        val (host, hostContext, type) = when {
            service != null -> Triple(service.getSystemService(WindowManager::class.java), service as Context, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
            context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && canDrawOverlays(context) ->
                Triple(context.getSystemService(WindowManager::class.java), context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            else -> { remove(); return }
        }
        if (host == null) { remove(); return }
        if (view != null && (viewHost !== host || viewType != type)) remove()

        val params = layoutParams(hostContext, type)
        val v = view ?: View(hostContext).also { created ->
            if (runCatching { host.addView(created, params) }.isFailure) { remove(); return }
            view = created
            viewHost = host
            viewType = type
        }
        v.setBackgroundColor(colorFor(type))
        runCatching { host.updateViewLayout(v, params) }
        _systemWide.value = true
    }

    /**
     * Android 12+ only lets touches through an app's overlay when the window is at most 80% opaque
     * (accessibility overlays are exempt), so there the window alpha is 0.8 and the colour makes
     * up the rest.
     */
    private fun colorFor(type: Int): Int {
        if (type == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) return tintColor(strength)
        val a = (tintAlpha(strength) / WINDOW_ALPHA).coerceAtMost(1f)
        return Color.argb((a * 255).toInt(), 0xF0, 0x8C, 0x1E)
    }

    private const val WINDOW_ALPHA = 0.8f

    private fun layoutParams(context: Context, type: Int): WindowManager.LayoutParams {
        // Bigger than the screen both ways, so rotating never uncovers an edge or the bars
        val m = context.resources.displayMetrics
        val side = maxOf(m.widthPixels, m.heightPixels) + (200 * m.density).toInt()
        return WindowManager.LayoutParams(
            side, side, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = -(100 * m.density).toInt()
            y = -(100 * m.density).toInt()
            if (type != WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY) alpha = WINDOW_ALPHA
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun remove() {
        view?.let { v -> runCatching { viewHost?.removeView(v) } }
        view = null
        viewHost = null
        viewType = 0
        _systemWide.value = false
    }
}

/** Night light as Settings sees it: on/off and strength, owned by the desktop. */
class NightLightControl(
    val enabled: Boolean,
    val strength: Float,
    val onEnabledChange: (Boolean) -> Unit,
    val onStrengthChange: (Float) -> Unit,
)

val LocalNightLight = compositionLocalOf { NightLightControl(false, NightLight.DEFAULT_STRENGTH, {}, {}) }
