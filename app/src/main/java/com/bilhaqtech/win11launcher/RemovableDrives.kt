package com.bilhaqtech.win11launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/** A flash drive or SD card plugged into the tablet. */
data class RemovableDrive(val label: String, val dir: File)

/** Flash drives and SD cards, as Windows lists them under This PC. */
object RemovableDrives {
    private val _drives = MutableStateFlow<List<RemovableDrive>>(emptyList())
    val drives: StateFlow<List<RemovableDrive>> = _drives

    fun refresh(context: Context): List<RemovableDrive> {
        val sm = context.getSystemService(StorageManager::class.java) ?: return emptyList()
        val found = runCatching {
            sm.storageVolumes.filter { it.isRemovable && it.state == Environment.MEDIA_MOUNTED }.mapNotNull { v ->
                val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) v.directory
                else v.uuid?.let { File("/storage/$it") }
                dir?.let { RemovableDrive(v.getDescription(context) ?: it.name, it) }
            }
        }.getOrDefault(emptyList())
        _drives.value = found
        return found
    }

    /** Keeps the list current while the desktop runs, and says so when a drive is plugged in. */
    @Composable
    fun Watch() {
        val context = LocalContext.current
        val indonesian by rememberUpdatedState(LocalStrings.current === IndonesianStrings)
        DisposableEffect(Unit) {
            refresh(context)
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    val before = _drives.value.map { it.dir }.toSet()
                    val now = refresh(c)
                    now.filter { it.dir !in before }.forEach { drive ->
                        val text = if (indonesian) "${drive.label} terdeteksi. Buka di File Explorer." else "${drive.label} connected. Open it in File Explorer."
                        Toast.makeText(c, text, Toast.LENGTH_LONG).show()
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MEDIA_MOUNTED)
                addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                addAction(Intent.ACTION_MEDIA_REMOVED)
                addAction(Intent.ACTION_MEDIA_EJECT)
                addDataScheme("file")
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            onDispose { runCatching { context.unregisterReceiver(receiver) } }
        }
    }
}
