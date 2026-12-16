package com.example

import android.app.Activity
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings

/**
 * Real device controls behind the Windows-style Quick Settings.
 *
 * Android 10+ does not let normal apps switch Wi-Fi, Bluetooth or airplane mode directly, so those
 * tiles open the matching system panel (the same thing the status-bar tiles do). Brightness, rotation
 * lock and Do Not Disturb need a one-time special permission; until granted, tapping asks for it.
 */
class SystemControls(context: Context) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val wifi = app.getSystemService(WifiManager::class.java)
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val camera = app.getSystemService(CameraManager::class.java)

    data class State(
        val wifiEnabled: Boolean,
        val wifiConnected: Boolean,
        val bluetoothEnabled: Boolean,
        val airplaneMode: Boolean,
        val doNotDisturb: Boolean,
        val rotationLocked: Boolean,
        val brightness: Float, // 0..1
        val volume: Float, // 0..1 (media)
        val canWriteSettings: Boolean,
        val hasDndAccess: Boolean,
        val hasFlashlight: Boolean,
    )

    fun readState(): State = State(
        wifiEnabled = runCatching { wifi?.isWifiEnabled == true }.getOrDefault(false),
        wifiConnected = runCatching {
            val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false),
        bluetoothEnabled = runCatching {
            app.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
        }.getOrDefault(false),
        airplaneMode = Settings.Global.getInt(app.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
        doNotDisturb = runCatching {
            notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false),
        rotationLocked = Settings.System.getInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0,
        brightness = Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f,
        volume = runCatching {
            audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() /
                audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        }.getOrDefault(0.5f),
        canWriteSettings = Settings.System.canWrite(app),
        hasDndAccess = notifications.isNotificationPolicyAccessGranted,
        hasFlashlight = flashCameraId() != null,
    )

    // --- Panels (Android 10+ shows a floating panel over the launcher) ---
    fun openWifi(activity: Activity?) = openPanelOrSettings(activity, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
    fun openInternet(activity: Activity?) =
        openPanelOrSettings(activity, Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_WIRELESS_SETTINGS)
    fun openBluetooth(activity: Activity?) = start(activity, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun openAirplane(activity: Activity?) = start(activity, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
    fun openSystemSettings(activity: Activity?) = start(activity, Intent(Settings.ACTION_SETTINGS))
    fun openBattery(activity: Activity?) = start(activity, Intent(Intent.ACTION_POWER_USAGE_SUMMARY))

    // --- Volume (no permission needed) ---
    fun setVolume(fraction: Float) {
        runCatching {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (fraction.coerceIn(0f, 1f) * max).toInt(), 0)
        }
    }

    // --- Brightness: system-wide with WRITE_SETTINGS, otherwise only while the launcher is shown ---
    fun setBrightness(activity: Activity?, fraction: Float) {
        val value = fraction.coerceIn(0.02f, 1f)
        if (Settings.System.canWrite(app)) {
            runCatching {
                Settings.System.putInt(
                    app.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(app.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (value * 255).toInt())
            }
            activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = -1f } }
        } else {
            activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = value } }
        }
    }

    fun requestWriteSettings(activity: Activity?) =
        start(activity, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${app.packageName}")))

    // --- Rotation lock (WRITE_SETTINGS) ---
    fun toggleRotationLock(activity: Activity?) {
        if (!Settings.System.canWrite(app)) return requestWriteSettings(activity)
        val locked = Settings.System.getInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0
        runCatching {
            Settings.System.putInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (locked) 1 else 0)
        }
    }

    // --- Do Not Disturb (notification policy access) ---
    fun toggleDoNotDisturb(activity: Activity?) {
        if (!notifications.isNotificationPolicyAccessGranted) {
            return start(activity, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
        runCatching {
            val on = notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            notifications.setInterruptionFilter(
                if (on) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY
            )
        }
    }

    // --- Flashlight (no permission needed for torch mode) ---
    private fun flashCameraId(): String? = runCatching {
        camera?.cameraIdList?.firstOrNull { id ->
            camera.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    fun setFlashlight(on: Boolean): Boolean = runCatching {
        val id = flashCameraId() ?: return false
        camera?.setTorchMode(id, on)
        true
    }.getOrDefault(false)

    /** Calls [onChange] whenever the torch turns on/off (also when changed from the status bar). */
    fun observeTorch(onChange: (Boolean) -> Unit): () -> Unit {
        val cm = camera ?: return {}
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) = onChange(enabled)
        }
        runCatching { cm.registerTorchCallback(callback, android.os.Handler(android.os.Looper.getMainLooper())) }
        return { runCatching { cm.unregisterTorchCallback(callback) } }
    }

    private fun openPanelOrSettings(activity: Activity?, panelAction: String, settingsAction: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) start(activity, Intent(panelAction))
        else start(activity, Intent(settingsAction))
    }

    private fun start(activity: Activity?, intent: Intent) {
        runCatching {
            if (activity != null) activity.startActivity(intent)
            else app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching { app.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
