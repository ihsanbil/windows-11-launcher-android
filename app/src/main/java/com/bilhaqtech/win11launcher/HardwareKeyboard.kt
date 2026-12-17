package com.bilhaqtech.win11launcher

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Keeps the desktop clean while a physical (e.g. Bluetooth) keyboard is connected, like Windows:
 * no on-screen keyboard, no "physical keyboard" strip from the keyboard app, and no navigation bar
 * popping up under the taskbar. Typing still works because a hidden keyboard app keeps receiving
 * the physical key presses.
 */
class HardwareKeyboardGuard(private val activity: Activity) : InputManager.InputDeviceListener {
    private val inputManager = activity.getSystemService(InputManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val controller get() = WindowCompat.getInsetsController(activity.window, activity.window.decorView)

    fun attach() {
        inputManager?.registerInputDeviceListener(this, handler)
        val decor = activity.window.decorView
        // Hide the keyboard window as soon as it starts to appear (before it can resize/darken anything)
        ViewCompat.setWindowInsetsAnimationCallback(
            decor,
            object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                override fun onPrepare(animation: WindowInsetsAnimationCompat) {
                    if (connected.value && animation.typeMask and WindowInsetsCompat.Type.ime() != 0) hideKeyboard()
                }

                override fun onProgress(
                    insets: WindowInsetsCompat,
                    runningAnimations: MutableList<WindowInsetsAnimationCompat>
                ) = insets
            }
        )
        // Fallback for keyboards that appear without an animation
        ViewCompat.setOnApplyWindowInsetsListener(decor) { v, insets ->
            if (connected.value && insets.isVisible(WindowInsetsCompat.Type.ime())) handler.post { hideKeyboard() }
            ViewCompat.onApplyWindowInsets(v, insets)
        }
        refresh()
    }

    fun detach() {
        inputManager?.unregisterInputDeviceListener(this)
    }

    /** Call from Activity.onConfigurationChanged: Android reports keyboard (dis)connects there too. */
    fun refresh() {
        val now = isPhysicalKeyboardConnected(activity)
        _connected.value = now
        @Suppress("DEPRECATION")
        activity.window.setSoftInputMode(
            if (now) {
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
            } else {
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }
        )
        if (now) hideKeyboard()
    }

    private fun hideKeyboard() {
        controller.hide(WindowInsetsCompat.Type.ime())
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onInputDeviceAdded(deviceId: Int) = refresh()
    override fun onInputDeviceRemoved(deviceId: Int) = refresh()
    override fun onInputDeviceChanged(deviceId: Int) = refresh()

    companion object {
        /** The keyboard window is only Android's small strip, not a keyboard one can type on. */
        fun isKeyboardStrip(height: Int, screenHeight: Int): Boolean = height in 1..(screenHeight * 0.15f).toInt()

        private val _connected = MutableStateFlow(false)

        /** True while a physical keyboard is connected. */
        val connected: StateFlow<Boolean> = _connected

        fun isPhysicalKeyboardConnected(context: Context): Boolean {
            val config = context.resources.configuration
            if (config.keyboard == Configuration.KEYBOARD_QWERTY &&
                config.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES
            ) return true
            // Some skins don't update the configuration for Bluetooth keyboards: look at the devices too
            return InputDevice.getDeviceIds().any { id ->
                val device = InputDevice.getDevice(id) ?: return@any false
                !device.isVirtual &&
                    device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC &&
                    device.supportsSource(InputDevice.SOURCE_KEYBOARD) &&
                    (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q || device.isExternal)
            }
        }
    }
}
