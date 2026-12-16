package com.bilhaqtech.win11launcher

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings

/** The folders This PC shows, opened in the apps the tablet already has for them. */
enum class DeviceFolder { DOCUMENTS, DOWNLOADS, PICTURES, STORAGE }

object DeviceFolders {

    /** Tries the most specific app first, then broader ones. False if nothing could open it. */
    fun open(context: Context, folder: DeviceFolder): Boolean = candidates(folder).any { intent ->
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
    }

    private fun candidates(folder: DeviceFolder): List<Intent> = when (folder) {
        DeviceFolder.DOCUMENTS -> listOf(storageFolder("Documents")) + fileManager()
        DeviceFolder.DOWNLOADS -> listOf(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS), storageFolder("Download")) + fileManager()
        DeviceFolder.PICTURES -> listOf(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY), storageFolder("Pictures"))
        DeviceFolder.STORAGE -> fileManager() + Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
    }

    /** A folder of the tablet's own storage, in the system Files app. */
    private fun storageFolder(path: String): Intent = Intent(Intent.ACTION_VIEW).setDataAndType(
        DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$path"),
        DocumentsContract.Document.MIME_TYPE_DIR
    )

    /** Whatever file manager the device has (HiOS ships its own). */
    private fun fileManager(): List<Intent> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES))
        add(Intent(Intent.ACTION_VIEW).setDataAndType(
            DocumentsContract.buildRootUri("com.android.externalstorage.documents", "primary"),
            DocumentsContract.Root.MIME_TYPE_ITEM
        ))
    }
}
