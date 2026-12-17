package com.bilhaqtech.win11launcher

import android.app.Activity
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
 * Brightness needs "modify system settings" (Shizuku grants it silently); the switch tiles go through
 * [SystemSwitch], and Wi-Fi without Shizuku opens Android's floating Wi-Fi panel.
 */
class SystemControls(context: Context) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val wifi = app.getSystemService(WifiManager::class.java)
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val camera = app.getSystemService(CameraManager::class.java)

    data class State(
        val wifiEnabled: Boolean,
        val wifiConnected: Boolean,
        val brightness: Float, // 0..1
        val volume: Float, // 0..1 (media)
        val canWriteSettings: Boolean,
        val hasFlashlight: Boolean,
    )

    fun readState(): State = State(
        wifiEnabled = runCatching { wifi?.isWifiEnabled == true }.getOrDefault(false),
        wifiConnected = runCatching {
            val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }.getOrDefault(false),
        brightness = brightnessToSlider(Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)),
        volume = runCatching {
            audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() /
                audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        }.getOrDefault(0.5f),
        canWriteSettings = Settings.System.canWrite(app),
        hasFlashlight = flashCameraId() != null,
    )

    // --- Panels (Android 10+ shows a floating panel over the launcher) ---
    fun openWifi(activity: Activity?) = openPanelOrSettings(activity, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)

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
            // Same scale as Settings > Display; auto brightness stays as the person set it
            SystemWrite.putInt(app, Settings.System.SCREEN_BRIGHTNESS, sliderToBrightness(value))
            activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = -1f } }
        } else {
            activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = value * value } }
        }
    }

    fun requestWriteSettings(activity: Activity?) =
        start(activity, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${app.packageName}")))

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
