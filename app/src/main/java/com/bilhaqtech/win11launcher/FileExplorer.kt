package com.bilhaqtech.win11launcher

import androidx.compose.foundation.horizontalScroll

import androidx.compose.runtime.CompositionLocalProvider

import android.Manifest
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.content.ComponentName
import androidx.compose.foundation.layout.heightIn
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Archive
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.focusable
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bilhaqtech.win11launcher.browser.findActivity
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// File operations
// ---------------------------------------------------------------------------------------------

/** What File Explorer does to files, on plain [File] so it behaves the same on every Android version. */
object ExplorerFs {
    /** Folders first, then files, by name, like Windows. Hidden (dot) files only when asked. */
    fun list(dir: File, query: String = "", showHidden: Boolean = false): List<File> =
        dir.listFiles().orEmpty()
            .filter { showHidden || !it.name.startsWith(".") }
            .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            .sortedWith(compareBy<File> { !it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    /** "New folder", or "New folder (2)" when that exists; the extension stays last ("a (2).txt"). */
    fun uniqueName(dir: File, name: String): String {
        if (!File(dir, name).exists()) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 }
        val base = dot?.let { name.substring(0, it) } ?: name
        val ext = dot?.let { name.substring(it) } ?: ""
        var i = 2
        while (File(dir, "$base ($i)$ext").exists()) i++
        return "$base ($i)$ext"
    }

    fun createFolder(dir: File, name: String): File? = File(dir, uniqueName(dir, name)).takeIf { it.mkdir() }

    fun isValidName(name: String): Boolean =
        name.isNotBlank() && name != "." && name != ".." && name.none { it == '/' || it == '\\' || it == '\u0000' }

    /** Null when the name is invalid, already taken or the rename failed. */
    fun rename(file: File, newName: String): File? {
        val name = newName.trim()
        if (!isValidName(name)) return null
        if (name == file.name) return file
        val target = File(file.parentFile, name)
        if (target.exists()) return null
        return target.takeIf { file.renameTo(it) }
    }

    fun delete(files: List<File>): Int = files.count { it.deleteRecursively() }

    /** Copies (or moves) [sources] into [dest]; returns how many made it. A folder never goes into itself. */
    fun paste(sources: List<File>, dest: File, move: Boolean): Int = sources.count { src ->
        if (!src.exists()) return@count false
        val destPath = dest.canonicalPath
        val srcPath = src.canonicalPath
        if (destPath == srcPath || destPath.startsWith(srcPath + File.separator)) return@count false
        if (move && src.parentFile?.canonicalPath == destPath) return@count true
        val target = File(dest, uniqueName(dest, src.name))
        runCatching {
            if (move && src.renameTo(target)) return@runCatching true
            src.copyRecursively(target, overwrite = false)
            if (move) src.deleteRecursively()
            true
        }.getOrDefault(false)
    }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024L * 1024 -> String.format(Locale.US, "%d KB", (bytes + 1023) / 1024)
        bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }

    fun isZip(file: File): Boolean = file.isFile && file.extension.equals("zip", ignoreCase = true)

    /**
     * Unpacks [zip] into a new folder named after it, next to it, like Windows' Extract all.
     * Returns the folder, or null when the archive can't be read. Entries that would land outside
     * the folder (../ in their name) are skipped.
     */
    fun extract(zip: File): File? {
        val parent = zip.parentFile ?: return null
        // Names are UTF-8 in most archives; older Windows tools wrote them in the DOS code page
        fun open(charset: Charset) = ZipFile(zip, charset).also { z ->
            runCatching { z.entries().toList().forEach { it.name } }.onFailure { z.close(); throw it }
        }
        val archive = runCatching { open(Charsets.UTF_8) }.recoverCatching { open(Charset.forName("CP437")) }.getOrNull() ?: return null
        val dest = File(parent, uniqueName(parent, zip.nameWithoutExtension.ifBlank { zip.name }))
        return archive.use { z ->
            runCatching {
                val root = dest.apply { mkdirs() }.canonicalFile
                for (entry in z.entries()) {
                    val out = File(root, entry.name).canonicalFile
                    if (out.path != root.path && !out.path.startsWith(root.path + File.separator)) continue
                    if (entry.isDirectory) { out.mkdirs(); continue }
                    out.parentFile?.mkdirs()
                    z.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                }
                dest
            }.getOrElse { dest.deleteRecursively(); null }
        }
    }

    /** Files extracted into [dir], counted for the message after Extract all. */
    fun countFiles(dir: File): Int = dir.walkTopDown().count { it.isFile }

    /** Packs [files] (folders with everything in them) into a new ZIP in [dir]; null when it failed. */
    fun compress(files: List<File>, dir: File): File? {
        if (files.isEmpty()) return null
        val name = (if (files.size == 1) files[0].nameWithoutExtension.ifBlank { files[0].name } else dir.name) + ".zip"
        val zip = File(dir, uniqueName(dir, name))
        return runCatching {
            ZipOutputStream(zip.outputStream().buffered()).use { out ->
                for (src in files) {
                    val base = src.parentFile ?: continue
                    src.walkTopDown().filter { it != zip }.forEach { f ->
                        val path = f.relativeTo(base).invariantSeparatorsPath
                        if (f.isDirectory) {
                            out.putNextEntry(ZipEntry("$path/")); out.closeEntry()
                        } else {
                            out.putNextEntry(ZipEntry(path).apply { time = f.lastModified() })
                            f.inputStream().use { it.copyTo(out) }
                            out.closeEntry()
                        }
                    }
                }
            }
            zip
        }.getOrElse { zip.delete(); null }
    }

    fun mimeType(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase(Locale.ROOT)) ?: "*/*"
}

/** Cut / copy buffer, shared by every File Explorer window. */
object ExplorerClipboard {
    var files by mutableStateOf<List<File>>(emptyList())
    var cut by mutableStateOf(false)
}

/** Reading the tablet's storage: "All files access" on Android 11+, the storage permission before. */
object StorageAccess {
    fun granted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrElse { allFilesOp(context) }
        } else ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** The same switch read straight from app ops, for when the platform check itself fails. */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun allFilesOp(context: Context): Boolean = runCatching {
        @Suppress("DEPRECATION")
        context.getSystemService(AppOpsManager::class.java)
            .unsafeCheckOpNoThrow("android:manage_external_storage", Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun request(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val app = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            val all = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            listOf(app, all).firstOrNull { i ->
                runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            }
        } else {
            context.findActivity()?.requestPermissions(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 1002
            )
        }
    }

    val root: File get() = Environment.getExternalStorageDirectory()
}

// ---------------------------------------------------------------------------------------------
// Texts
// ---------------------------------------------------------------------------------------------

class ExplorerStrings(
    val home: String,
    val internalStorage: String,
    val desktop: String,
    val documents: String,
    val downloads: String,
    val pictures: String,
    val music: String,
    val videos: String,
    val camera: String,
    val back: String,
    val forward: String,
    val up: String,
    val refresh: String,
    val searchIn: (String) -> String,
    val newFolder: String,
    val newFolderName: String,
    val cut: String,
    val copy: String,
    val paste: String,
    val rename: String,
    val delete: String,
    val open: String,
    val name: String,
    val modified: String,
    val type: String,
    val size: String,
    val fileFolder: String,
    val fileOfType: (String) -> String,
    val items: (Int) -> String,
    val selected: (Int) -> String,
    val emptyFolder: String,
    val noResults: String,
    val accessTitle: String,
    val accessBody: String,
    val allowAccess: String,
    val deleteTitle: (Int) -> String,
    val deleteBody: String,
    val cancel: String,
    val renameFailed: String,
    val noAppToOpen: String,
    val pasted: (Int) -> String,
    val folders: String,
    val drives: String,
    val specs: String,
    val network: String,
    val newTab: String,
    val openInNewTab: String,
    val closeTab: String,
    val selectAll: String,
    val clearSelection: String,
    val openWith: String,
    val openWithTitle: (String) -> String,
    val extractAll: String,
    val extracting: String,
    val extracted: (Int) -> String,
    val extractFailed: String,
    val compress: String,
    val compressing: String,
    val compressed: String,
    val compressFailed: String,
)

private val EnglishExplorer = ExplorerStrings(
    home = "This PC", internalStorage = "Internal storage", desktop = "Desktop", documents = "Documents",
    downloads = "Downloads", pictures = "Pictures", music = "Music", videos = "Videos", camera = "Camera",
    back = "Back", forward = "Forward", up = "Up", refresh = "Refresh", searchIn = { "Search $it" },
    newFolder = "New folder", newFolderName = "New folder", cut = "Cut", copy = "Copy", paste = "Paste",
    rename = "Rename", delete = "Delete", open = "Open", name = "Name", modified = "Date modified",
    type = "Type", size = "Size", fileFolder = "File folder", fileOfType = { "$it File" },
    items = { if (it == 1) "1 item" else "$it items" }, selected = { if (it == 1) "1 item selected" else "$it items selected" },
    emptyFolder = "This folder is empty.", noResults = "No items match your search.",
    accessTitle = "Allow access to your files",
    accessBody = "File Explorer needs \"All files access\" to show the folders on this tablet. Turn it on for BDeck, then come back.",
    allowAccess = "Allow access",
    deleteTitle = { if (it == 1) "Delete this item permanently?" else "Delete these $it items permanently?" },
    deleteBody = "Files on the tablet's storage don't go to the Recycle Bin.",
    cancel = "Cancel", renameFailed = "That name can't be used here.", noAppToOpen = "No app on this tablet can open this file.",
    pasted = { if (it == 1) "1 item pasted" else "$it items pasted" },
    folders = "Folders", drives = "Devices and drives", specs = "Device specifications",
    network = "Network", newTab = "New tab", openInNewTab = "Open in new tab", closeTab = "Close tab",
    selectAll = "Select all", clearSelection = "Select none",
    openWith = "Open with", openWithTitle = { "Open \"$it\" with" },
    extractAll = "Extract all", extracting = "Extracting…",
    extracted = { if (it == 1) "1 file extracted" else "$it files extracted" },
    extractFailed = "This archive can't be read. It may be damaged, protected with a password, or not a ZIP file.",
    compress = "Compress to ZIP file", compressing = "Compressing…", compressed = "ZIP file created",
    compressFailed = "The ZIP file couldn't be created.",
)

private val IndonesianExplorer = ExplorerStrings(
    home = "PC Ini", internalStorage = "Penyimpanan internal", desktop = "Desktop", documents = "Dokumen",
    downloads = "Unduhan", pictures = "Gambar", music = "Musik", videos = "Video", camera = "Kamera",
    back = "Kembali", forward = "Maju", up = "Naik", refresh = "Segarkan", searchIn = { "Cari di $it" },
    newFolder = "Folder baru", newFolderName = "Folder baru", cut = "Potong", copy = "Salin", paste = "Tempel",
    rename = "Ganti nama", delete = "Hapus", open = "Buka", name = "Nama", modified = "Tanggal diubah",
    type = "Jenis", size = "Ukuran", fileFolder = "Folder file", fileOfType = { "File $it" },
    items = { "$it item" }, selected = { "$it item dipilih" },
    emptyFolder = "Folder ini kosong.", noResults = "Tidak ada item yang cocok.",
    accessTitle = "Izinkan akses ke file",
    accessBody = "File Explorer butuh \"Akses semua file\" untuk menampilkan folder di tablet ini. Aktifkan untuk BDeck, lalu kembali ke sini.",
    allowAccess = "Izinkan akses",
    deleteTitle = { if (it == 1) "Hapus item ini secara permanen?" else "Hapus $it item ini secara permanen?" },
    deleteBody = "File di penyimpanan tablet tidak masuk ke Tempat Sampah.",
    cancel = "Batal", renameFailed = "Nama itu tidak bisa dipakai di sini.", noAppToOpen = "Tidak ada aplikasi di tablet ini yang bisa membuka file ini.",
    pasted = { "$it item ditempel" },
    folders = "Folder", drives = "Perangkat dan drive", specs = "Spesifikasi perangkat",
    network = "Jaringan", newTab = "Tab baru", openInNewTab = "Buka di tab baru", closeTab = "Tutup tab",
    selectAll = "Pilih semua", clearSelection = "Batalkan pilihan",
    openWith = "Buka dengan", openWithTitle = { "Buka \"$it\" dengan" },
    extractAll = "Ekstrak semua", extracting = "Mengekstrak…",
    extracted = { "$it file diekstrak" },
    extractFailed = "Arsip ini tidak bisa dibaca. Mungkin rusak, dikunci kata sandi, atau bukan file ZIP.",
    compress = "Kompres ke file ZIP", compressing = "Mengompres…", compressed = "File ZIP dibuat",
    compressFailed = "File ZIP tidak bisa dibuat.",
)

@Composable
private fun explorerStrings(): ExplorerStrings =
    if (LocalStrings.current === IndonesianStrings) IndonesianExplorer else EnglishExplorer

/** The overview page's name: "This PC", or in the Mac style the device's own name, as a Mac's sidebar shows it. */
@Composable
private fun homeName(s: ExplorerStrings): String = if (DesktopStyle.mac) deviceDisplayName(LocalContext.current) else s.home

// ---------------------------------------------------------------------------------------------
// Navigation state
// ---------------------------------------------------------------------------------------------

/** Where a File Explorer window is: null is the "This PC" page. */
class ExplorerState(start: File? = null) {
    var location by mutableStateOf(start)
        private set
    /** Showing Network (saved shares) instead of a folder on the tablet. */
    var network by mutableStateOf(false)
        private set
    private val backStack = mutableStateListOf<File?>()
    private val forwardStack = mutableStateListOf<File?>()
    var selection by mutableStateOf<Set<File>>(emptySet())
    /** Where a Shift-click range starts: the last item clicked without Shift. */
    private var anchor: File? = null
    var query by mutableStateOf("")
    /** Bumped after every change on disk so the listing is read again. */
    var version by mutableIntStateOf(0)
        private set

    val canGoBack get() = backStack.isNotEmpty()
    val canGoForward get() = forwardStack.isNotEmpty()
    val canGoUp get() = location != null

    fun go(dir: File?) {
        if (dir == location && !network) return
        backStack.add(location)
        forwardStack.clear()
        show(dir)
    }

    // This PC is null in the stacks, so emptiness is checked, not the popped value
    fun back() {
        if (backStack.isEmpty()) return
        val target = backStack.removeAt(backStack.lastIndex)
        forwardStack.add(location)
        show(target)
    }

    fun forward() {
        if (forwardStack.isEmpty()) return
        val target = forwardStack.removeAt(forwardStack.lastIndex)
        backStack.add(location)
        show(target)
    }

    /** One folder up; from the top of the storage back to This PC. */
    fun up() {
        val here = location ?: return
        go(if (here.canonicalPath == StorageAccess.root.canonicalPath) null else here.parentFile)
    }

    fun refresh() { version++ }

    /** A click on an item, as in Windows: alone it selects just that item, Ctrl adds or removes it, Shift selects the range from the last click. */
    fun click(file: File, entries: List<File>, ctrl: Boolean, shift: Boolean) {
        val from = anchor?.let(entries::indexOf)?.takeIf { it >= 0 }
        val to = entries.indexOf(file)
        selection = when {
            shift && from != null && to >= 0 -> {
                val range = entries.subList(minOf(from, to), maxOf(from, to) + 1).toSet()
                if (ctrl) selection + range else range
            }
            ctrl -> if (file in selection) selection - file else selection + file
            else -> setOf(file)
        }
        if (!shift || from == null) anchor = file
    }

    /** The tick box in front of an item (touch): adds or removes just that item. */
    fun toggle(file: File) {
        selection = if (file in selection) selection - file else selection + file
        anchor = file
    }

    fun selectAll(entries: List<File>) { selection = entries.toSet() }

    fun showNetwork() {
        network = true
        selection = emptySet()
        query = ""
    }

    private fun show(dir: File?) {
        network = false
        location = dir
        selection = emptySet()
        anchor = null
        query = ""
        version++
    }
}

// ---------------------------------------------------------------------------------------------
// Window
// ---------------------------------------------------------------------------------------------

private val Accent @Composable get() = Appearance.accent
private val MutedText get() = Color(0xFF8FA0B2).tone
private val Pane get() = Color(0xFF0F1524).tone
private val Card get() = Color(0xFF131824).tone
private val SelectedRow @Composable get() = Appearance.accent.copy(alpha = 0.20f)
private val FolderYellow = Color(0xFFFFC83D)

private class QuickFolder(val label: String, val icon: ImageVector, val dir: File)

@Composable
private fun quickFolders(s: ExplorerStrings): List<QuickFolder> {
    val root = StorageAccess.root
    return listOf(
        QuickFolder(s.desktop, Icons.Outlined.Folder, File(root, "Desktop")),
        QuickFolder(s.documents, Icons.Outlined.Description, File(root, Environment.DIRECTORY_DOCUMENTS)),
        QuickFolder(s.downloads, Icons.Outlined.FileDownload, File(root, Environment.DIRECTORY_DOWNLOADS)),
        QuickFolder(s.pictures, Icons.Outlined.Image, File(root, Environment.DIRECTORY_PICTURES)),
        QuickFolder(s.music, Icons.Outlined.Audiotrack, File(root, Environment.DIRECTORY_MUSIC)),
        QuickFolder(s.videos, Icons.Outlined.Movie, File(root, Environment.DIRECTORY_MOVIES)),
        QuickFolder(s.camera, Icons.Outlined.PhotoCamera, File(root, Environment.DIRECTORY_DCIM)),
    ).filter { it.dir.isDirectory || it.dir.name == Environment.DIRECTORY_DOCUMENTS || it.dir.name == Environment.DIRECTORY_DOWNLOADS }
}

/** Windows 11 File Explorer: This PC, quick folders, and the tablet's real storage. */
/** The tabs of one File Explorer window; cut/copy/paste works across them through [ExplorerClipboard]. */
class ExplorerTabs(start: File? = null) {
    val tabs = mutableStateListOf(ExplorerState(start))
    var current by mutableIntStateOf(0)

    val state get() = tabs[current.coerceIn(0, tabs.lastIndex)]

    fun open(dir: File? = null) {
        tabs.add(ExplorerState(dir))
        current = tabs.lastIndex
    }

    /** The last tab is kept, like closing it in Windows closes the window instead. */
    fun close(index: Int) {
        if (tabs.size == 1 || index !in tabs.indices) return
        tabs.removeAt(index)
        if (current >= index) current = (current - 1).coerceAtLeast(0)
    }
}

/** File Explorer with Windows 11 tabs on top. */
@Composable
fun FileExplorerTabsWindow(tabs: ExplorerTabs) {
    val s = explorerStrings()
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(Pane).padding(start = 6.dp, top = 4.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            tabs.tabs.forEachIndexed { i, tab ->
                val selected = i == tabs.current
                val title = when {
                    tab.network -> s.network
                    else -> tab.location?.let { displayName(it, s) } ?: homeName(s)
                }
                Row(
                    Modifier.widthIn(max = 200.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                        .background(if (selected) Color(0xFF1A2030).tone else Color.Transparent)
                        .clickable { tabs.current = i }
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("explorer_tab_$i"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (tab.location == null && !tab.network) Icons.Outlined.Computer else Icons.Outlined.Folder, null,
                        tint = if (tab.location == null) Accent else FolderYellow, modifier = Modifier.size(14.dp)
                    )
                    Text(
                        title, color = if (selected) Color.White else MutedText, fontSize = 12.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp).weight(1f, fill = false)
                    )
                    if (tabs.tabs.size > 1) Icon(
                        Icons.Outlined.Close, s.closeTab, tint = MutedText,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { tabs.close(i) }.padding(3.dp).size(12.dp)
                            .testTag("explorer_tab_close_$i")
                    )
                }
            }
            Icon(
                Icons.Outlined.Add, s.newTab, tint = MutedText,
                modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { tabs.open() }.padding(6.dp).size(16.dp)
                    .testTag("explorer_new_tab")
            )
        }
        val state = tabs.state
        key(state) { FileExplorerWindow(state, onOpenInNewTab = tabs::open) }
    }
}

@Composable
fun FileExplorerWindow(state: ExplorerState = remember { ExplorerState() }, onOpenInNewTab: ((File) -> Unit)? = null) {
    val s = explorerStrings()
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(StorageAccess.granted(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                hasAccess = StorageAccess.granted(context)
                state.refresh()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val location = state.location
    val entries = remember(location, state.version, state.query, hasAccess) {
        if (location == null || !hasAccess) emptyList() else ExplorerFs.list(location, state.query)
    }
    // Keep the selection to what is still there after a change
    LaunchedEffect(entries) { state.selection = state.selection.filter { it in entries }.toSet() }

    var renaming by remember { mutableStateOf<File?>(null) }
    var confirmDelete by remember { mutableStateOf<List<File>?>(null) }
    var openWith by remember { mutableStateOf<File?>(null) }
    // Extract or compress running: its message, shown over the window until it is done
    var working by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun open(file: File) {
        if (file.isDirectory) state.go(file) else if (!openFile(context, file)) toast(s.noAppToOpen)
    }
    fun newFolder() {
        val dir = location ?: return
        val created = ExplorerFs.createFolder(dir, s.newFolderName) ?: return
        state.refresh()
        state.selection = setOf(created)
        renaming = created
    }
    fun copy(cut: Boolean) {
        if (state.selection.isEmpty()) return
        ExplorerClipboard.files = state.selection.toList()
        ExplorerClipboard.cut = cut
    }
    fun paste() {
        val dir = location ?: return
        if (ExplorerClipboard.files.isEmpty()) return
        val n = ExplorerFs.paste(ExplorerClipboard.files, dir, move = ExplorerClipboard.cut)
        if (ExplorerClipboard.cut) ExplorerClipboard.files = emptyList()
        state.refresh()
        toast(s.pasted(n))
    }
    val actions = ExplorerActions(
        open = ::open, newFolder = ::newFolder, cut = { copy(true) }, copy = { copy(false) }, paste = ::paste,
        rename = { state.selection.singleOrNull()?.let { renaming = it } },
        delete = { if (state.selection.isNotEmpty()) confirmDelete = state.selection.toList() },
        openInNewTab = onOpenInNewTab,
        openWith = { openWith = it },
        extract = { zip ->
            working = s.extracting
            scope.launch(Dispatchers.Main) {
                val dir = withContext(Dispatchers.IO) { ExplorerFs.extract(zip) }
                val count = dir?.let { withContext(Dispatchers.IO) { ExplorerFs.countFiles(it) } } ?: 0
                working = null
                state.refresh()
                if (dir == null) toast(s.extractFailed) else { state.selection = setOf(dir); toast(s.extracted(count)) }
            }
        },
        compress = compress@{
            val dir = location ?: return@compress
            val files = state.selection.toList().ifEmpty { return@compress }
            working = s.compressing
            scope.launch(Dispatchers.Main) {
                val zip = withContext(Dispatchers.IO) { ExplorerFs.compress(files, dir) }
                working = null
                state.refresh()
                if (zip == null) toast(s.compressFailed) else { state.selection = setOf(zip); toast(s.compressed) }
            }
        },
    )

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().testTag("file_explorer")) {
        // A phone-width window: icons without labels in the sidebar and command bar
        CompositionLocalProvider(LocalExplorerNarrow provides (maxWidth < 560.dp)) {
        Column(Modifier.fillMaxSize()) {
            NavigationBar(state, s, if (location == null) homeName(s) else displayName(location, s))
            CommandBar(state, s, actions, inFolder = location != null && hasAccess && !state.network)
            HorizontalDivider(color = Color(0x228FA0B2).tone)
            Row(Modifier.weight(1f)) {
                Sidebar(state, s)
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        state.network -> NetworkPane()
                        location == null -> ThisPcPage(state, s, hasAccess)
                        !hasAccess -> AccessNeeded(s) { StorageAccess.request(context) }
                        else -> FolderListing(state, s, entries, actions)
                    }
                }
            }
            StatusBar(s, if (location == null || state.network) null else entries.size, state.selection.size)
        }

        renaming?.let { file ->
            RenameDialog(s, file, onDone = { name ->
                val renamed = ExplorerFs.rename(file, name)
                if (renamed == null) toast(s.renameFailed)
                else { state.refresh(); state.selection = setOf(renamed) }
                renaming = null
            }, onCancel = { renaming = null })
        }
        openWith?.let { file ->
            OpenWithDialog(s, file, onDone = { opened -> openWith = null; if (opened == false) toast(s.noAppToOpen) })
        }
        working?.let { text ->
            DialogFrame {
                Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(Modifier.fillMaxWidth().testTag("explorer_working"), color = Appearance.accent, trackColor = Color(0x33FFFFFF))
            }
        }
        confirmDelete?.let { files ->
            ExplorerDialog(
                title = s.deleteTitle(files.size),
                body = s.deleteBody,
                confirm = s.delete,
                cancel = s.cancel,
                onConfirm = {
                    ExplorerFs.delete(files)
                    ExplorerClipboard.files = ExplorerClipboard.files - files.toSet()
                    state.refresh()
                    confirmDelete = null
                },
                onCancel = { confirmDelete = null },
            )
        }
    }
}
    }

private class ExplorerActions(
    val open: (File) -> Unit,
    val newFolder: () -> Unit,
    val cut: () -> Unit,
    val copy: () -> Unit,
    val paste: () -> Unit,
    val rename: () -> Unit,
    val delete: () -> Unit,
    val openInNewTab: ((File) -> Unit)?,
    val openWith: (File) -> Unit = {},
    val extract: (File) -> Unit = {},
    val compress: () -> Unit = {},
)

/** Opens a file in whatever app the tablet has for it, in a window when windows are on; APKs get BDeck's installer. */
internal fun openFile(context: Context, file: File): Boolean = if (ApkInstall.isApk(file)) {
    // Apps install right here, with BDeck's own installer (silently through Shizuku when it runs)
    ApkInstall.pending.value = file
    true
} else try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, ExplorerFs.mimeType(file))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (intent.resolveActivity(context.packageManager) == null) false else WindowMode.start(context, intent)
} catch (_: IllegalArgumentException) {
    false
} catch (_: ActivityNotFoundException) {
    false
}

private fun viewIntent(context: Context, file: File): Intent =
    Intent(Intent.ACTION_VIEW)
        .setDataAndType(FileProvider.getUriForFile(context, "${context.packageName}.files", file), ExplorerFs.mimeType(file))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

/** The apps that can open [file], by name, for Open with. */
internal fun openWithApps(context: Context, file: File): List<ResolveInfo> = runCatching {
    val pm = context.packageManager
    pm.queryIntentActivities(viewIntent(context, file), PackageManager.MATCH_DEFAULT_ONLY)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName to it.activityInfo.name }
        .sortedBy { it.loadLabel(pm).toString().lowercase(Locale.ROOT) }
}.getOrDefault(emptyList())

/** Opens [file] in the app the user picked. */
internal fun openFileWith(context: Context, file: File, app: ActivityInfo): Boolean = try {
    WindowMode.start(context, viewIntent(context, file).setComponent(ComponentName(app.packageName, app.name)))
} catch (_: IllegalArgumentException) {
    false
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

/** Open with: every app that can open the file, with its icon; picking one opens the file there. */
@Composable
private fun OpenWithDialog(s: ExplorerStrings, file: File, onDone: (Boolean?) -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    val apps = remember(file) { openWithApps(context, file) }
    LaunchedEffect(apps) { if (apps.isEmpty()) onDone(false) }
    if (apps.isEmpty()) return
    DialogFrame {
        Text(s.openWithTitle(file.name), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        LazyColumn(Modifier.heightIn(max = 320.dp).fillMaxWidth()) {
            items(apps, key = { it.activityInfo.packageName + "/" + it.activityInfo.name }) { app ->
                val label = remember(app) { app.loadLabel(pm).toString() }
                val icon = remember(app) { runCatching { app.loadIcon(pm).toBitmap(64, 64).asImageBitmap() }.getOrNull() }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                        .clickable { onDone(openFileWith(context, file, app.activityInfo)) }
                        .testTag("open_with_${app.activityInfo.packageName}")
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (icon != null) androidx.compose.foundation.Image(icon, null, Modifier.size(28.dp)) else Spacer(Modifier.size(28.dp))
                    Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DialogButton(s.cancel, primary = false, tag = "explorer_dialog_cancel") { onDone(null) }
        }
    }
}

/** Storage root and Android's standard folders read like Windows' ("Download" shows as Downloads). */
private fun displayName(dir: File, s: ExplorerStrings): String {
    val root = StorageAccess.root.canonicalFile
    val canonical = dir.canonicalFile
    if (canonical == root) return s.internalStorage
    if (canonical.parentFile != root) return dir.name
    return when (dir.name) {
        "Desktop" -> s.desktop
        Environment.DIRECTORY_DOCUMENTS -> s.documents
        Environment.DIRECTORY_DOWNLOADS -> s.downloads
        Environment.DIRECTORY_PICTURES -> s.pictures
        Environment.DIRECTORY_MUSIC -> s.music
        Environment.DIRECTORY_MOVIES -> s.videos
        Environment.DIRECTORY_DCIM -> s.camera
        else -> dir.name
    }
}

/** Folders between the storage root and [dir], root first. */
private fun crumbs(dir: File): List<File> {
    val root = StorageAccess.root.canonicalFile
    val out = ArrayList<File>()
    var f: File? = dir.canonicalFile
    while (f != null) {
        out.add(0, f)
        if (f == root) break
        f = f.parentFile
    }
    return if (out.firstOrNull() == root) out else listOf(dir)
}

@Composable
private fun NavigationBar(state: ExplorerState, s: ExplorerStrings, here: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ToolIcon(Icons.AutoMirrored.Outlined.ArrowBack, s.back, state.canGoBack, "explorer_back") { state.back() }
        ToolIcon(Icons.AutoMirrored.Outlined.ArrowForward, s.forward, state.canGoForward, "explorer_forward") { state.forward() }
        ToolIcon(Icons.Outlined.ArrowUpward, s.up, state.canGoUp, "explorer_up") { state.up() }
        ToolIcon(Icons.Outlined.Refresh, s.refresh, true, "explorer_refresh") { state.refresh() }
        // Address bar: every folder on the way is a link, like Windows' breadcrumb
        Row(
            Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(4.dp)).background(Card)
                .border(1.dp, Color(0x228FA0B2).tone, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp)
                .testTag("explorer_address"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Crumb(homeName(s)) { state.go(null) }
            if (state.network) {
                Icon(Icons.Outlined.ChevronRight, null, tint = MutedText, modifier = Modifier.size(14.dp))
                Crumb(s.network) {}
            } else state.location?.let { loc ->
                crumbs(loc).forEach { dir ->
                    Icon(Icons.Outlined.ChevronRight, null, tint = MutedText, modifier = Modifier.size(14.dp))
                    Crumb(displayName(dir, s)) { state.go(dir) }
                }
            }
        }
        // Search in the current folder
        if (!state.network) Row(
            Modifier.widthIn(max = 220.dp).width(if (LocalExplorerNarrow.current) 110.dp else 200.dp).height(30.dp).clip(RoundedCornerShape(4.dp)).background(Card)
                .border(1.dp, Color(0x228FA0B2).tone, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = state.query,
                onValueChange = { state.query = it },
                enabled = state.location != null,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                cursorBrush = SolidColor(Accent),
                modifier = Modifier.weight(1f).testTag("explorer_search"),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.query.isEmpty()) Text(s.searchIn(here), color = MutedText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                }
            )
            Icon(Icons.Outlined.Search, null, tint = MutedText, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun Crumb(label: String, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontSize = 12.sp, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun ToolIcon(icon: ImageVector, label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(4.dp)).clickable(enabled = enabled, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = if (enabled) Color.White else Color(0x558FA0B2).tone, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun CommandBar(state: ExplorerState, s: ExplorerStrings, a: ExplorerActions, inFolder: Boolean) {
    val selected = state.selection.size
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Command(Icons.Outlined.CreateNewFolder, s.newFolder, inFolder, "explorer_new_folder", a.newFolder)
        Spacer(Modifier.width(6.dp).height(20.dp).padding(horizontal = 2.dp).background(Color(0x228FA0B2).tone))
        Command(Icons.Outlined.ContentCut, s.cut, inFolder && selected > 0, "explorer_cut", a.cut)
        Command(Icons.Outlined.ContentCopy, s.copy, inFolder && selected > 0, "explorer_copy", a.copy)
        Command(Icons.Outlined.ContentPaste, s.paste, inFolder && ExplorerClipboard.files.isNotEmpty(), "explorer_paste", a.paste)
        Command(Icons.Outlined.DriveFileRenameOutline, s.rename, inFolder && selected == 1, "explorer_rename", a.rename)
        Command(Icons.Outlined.Delete, s.delete, inFolder && selected > 0, "explorer_delete", a.delete)
    }
}

@Composable
private fun Command(icon: ImageVector, label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val tint = if (enabled) Color.White else Color(0x558FA0B2).tone
    Row(
        Modifier.clip(RoundedCornerShape(4.dp)).clickable(enabled = enabled, onClick = onClick).testTag(tag)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, label, tint = if (enabled) Accent else tint, modifier = Modifier.size(16.dp))
        if (!LocalExplorerNarrow.current) Text(label, color = tint, fontSize = 12.sp)
    }
}

@Composable
private fun Sidebar(state: ExplorerState, s: ExplorerStrings) {
    val here = state.location?.canonicalPath
    Column(
        Modifier.width(if (LocalExplorerNarrow.current) 44.dp else 170.dp).fillMaxHeight().background(Pane).verticalScroll(rememberScrollState()).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        SidebarItem(Icons.Outlined.Storage, homeName(s), here == null && !state.network, "explorer_nav_home") { state.go(null) }
        HorizontalDivider(color = Color(0x228FA0B2).tone, modifier = Modifier.padding(vertical = 4.dp))
        quickFolders(s).forEach { f ->
            SidebarItem(f.icon, f.label, here == f.dir.canonicalPath, "explorer_nav_${f.dir.name.lowercase(Locale.ROOT)}") { state.go(f.dir) }
        }
        HorizontalDivider(color = Color(0x228FA0B2).tone, modifier = Modifier.padding(vertical = 4.dp))
        SidebarItem(Icons.Outlined.Storage, s.internalStorage, !state.network && here == StorageAccess.root.canonicalPath, "explorer_nav_storage") {
            state.go(StorageAccess.root)
        }
        val drives by RemovableDrives.drives.collectAsState()
        drives.forEach { d ->
            SidebarItem(Icons.Outlined.Usb, d.label, !state.network && here == d.dir.canonicalPath, "explorer_nav_drive_${d.dir.name}") { state.go(d.dir) }
        }
        SidebarItem(Icons.Outlined.Lan, s.network, state.network, "explorer_nav_network") { state.showNetwork() }
    }
}

@Composable
private fun SidebarItem(icon: ImageVector, label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
            .background(if (selected) Appearance.accent.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick).testTag(tag).padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, label, tint = if (icon == Icons.Outlined.Storage || icon == Icons.Outlined.Lan) Accent else FolderYellow, modifier = Modifier.size(16.dp))
        if (!LocalExplorerNarrow.current) Text(label, color = if (selected) Color.White else Color(0xFFD0D8E2).tone, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StatusBar(s: ExplorerStrings, count: Int?, selected: Int) {
    Row(
        Modifier.fillMaxWidth().background(Pane).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (count != null) Text(s.items(count), color = MutedText, fontSize = 11.sp, modifier = Modifier.testTag("explorer_status"))
        if (selected > 0) Text(s.selected(selected), color = MutedText, fontSize = 11.sp)
    }
}

// ---- This PC ----

@Composable
private fun ThisPcPage(state: ExplorerState, s: ExplorerStrings, hasAccess: Boolean) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasAccess) AccessBanner(s) { StorageAccess.request(context) }
        SectionTitle(s.folders)
        val folders = quickFolders(s)
        folders.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { f ->
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(Card)
                            .clickable { state.go(f.dir) }
                            .testTag("explorer_folder_${f.dir.name.lowercase(Locale.ROOT)}")
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(f.icon, null, tint = FolderYellow, modifier = Modifier.size(26.dp))
                        Text(f.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        SectionTitle(s.drives)
        val storage = remember { readInternalStorage() }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Card)
                .clickable { state.go(StorageAccess.root) }.testTag("explorer_drive").padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Storage, null, tint = Accent, modifier = Modifier.size(30.dp))
            Column(Modifier.weight(1f)) {
                Text(if (DesktopStyle.mac) macStrings().internalStorage else strings.localDisk, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { storage.usedFraction },
                    color = Accent,
                    trackColor = Color(0xFF223650).tone,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    strings.diskFree(String.format(Locale.US, "%.1f", storage.freeGb), String.format(Locale.US, "%.1f", storage.totalGb)),
                    color = MutedText, fontSize = 11.sp
                )
            }
        }

        SectionTitle(s.specs)
        DeviceSpecs()
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
}

/** The device's real specifications (Settings > System > About in Windows). */
@Composable
private fun DeviceSpecs() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val ram = remember { installedRamLabel(readMemory(context).totalBytes, if (strings === IndonesianStrings) "dapat digunakan" else "usable") }
    val uptimeMin = SystemClock.elapsedRealtime() / 60000
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Card).padding(12.dp)) {
        SpecItemRow(strings.deviceName, deviceDisplayName(context))
        SpecItemRow(strings.model, "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}")
        SpecItemRow(strings.processor, "${socName()} (${Build.SUPPORTED_ABIS.firstOrNull() ?: "?"})")
        SpecItemRow(strings.installedRam, ram)
        SpecItemRow(strings.systemType, systemTypeLabel(strings))
        SpecItemRow(strings.version, if (DesktopStyle.mac) "BDeck (Android ${Build.VERSION.RELEASE})" else "Windows 11 Home (Android ${Build.VERSION.RELEASE})")
        SpecItemRow(strings.build, strings.apiLevel(Build.VERSION.SDK_INT))
        SpecItemRow(strings.uptime, strings.uptimeValue(uptimeMin / 60, uptimeMin % 60))
    }
}

@Composable
private fun AccessBanner(s: ExplorerStrings, onAllow: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Appearance.accent.copy(alpha = 0.10f))
            .border(1.dp, Appearance.accent.copy(alpha = 0.27f), RoundedCornerShape(6.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Outlined.Lock, null, tint = Accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(s.accessTitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(s.accessBody, color = MutedText, fontSize = 11.sp)
        }
        DialogButton(s.allowAccess, primary = true, tag = "explorer_allow", onClick = onAllow)
    }
}

@Composable
private fun AccessNeeded(s: ExplorerStrings, onAllow: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        AccessBanner(s, onAllow)
    }
}

// ---- Folder contents ----

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderListing(state: ExplorerState, s: ExplorerStrings, entries: List<File>, a: ExplorerActions) {
    var menuFor by remember { mutableStateOf<File?>(null) }
    var backgroundMenu by remember { mutableStateOf(false) }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    // Ctrl and Shift as they were when the item was pressed (keyboard or mouse)
    var ctrlHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    Column(
        Modifier.fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    e.isCtrlPressed && e.key == Key.A -> { state.selectAll(entries); true }
                    e.isCtrlPressed && e.key == Key.C -> { a.copy(); true }
                    e.isCtrlPressed && e.key == Key.X -> { a.cut(); true }
                    e.isCtrlPressed && e.key == Key.V -> { a.paste(); true }
                    e.key == Key.Delete -> { a.delete(); true }
                    e.key == Key.F2 -> { a.rename(); true }
                    e.key == Key.Escape && state.selection.isNotEmpty() -> { state.selection = emptySet(); true }
                    else -> false
                }
            }
            // Right-click on empty space: New folder / Paste / Refresh
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed && menuFor == null) backgroundMenu = true
                    }
                }
            }
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            HeaderCell(s.name, Modifier.weight(0.46f))
            HeaderCell(s.modified, Modifier.weight(0.24f))
            HeaderCell(s.type, Modifier.weight(0.18f))
            HeaderCell(s.size, Modifier.weight(0.12f))
        }
        HorizontalDivider(color = Color(0x228FA0B2).tone)
        if (entries.isEmpty()) {
            Text(
                if (state.query.isBlank()) s.emptyFolder else s.noResults,
                color = MutedText, fontSize = 12.sp,
                modifier = Modifier.padding(16.dp).testTag("explorer_empty")
            )
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("explorer_list")) {
            items(entries, key = { it.path }) { file ->
                val selected = file in state.selection
                val cut = ExplorerClipboard.cut && file in ExplorerClipboard.files
                Box {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(if (selected) SelectedRow else Color.Transparent)
                            .pointerInput(file) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        if (e.type == PointerEventType.Press) {
                                            ctrlHeld = e.keyboardModifiers.isCtrlPressed
                                            shiftHeld = e.keyboardModifiers.isShiftPressed
                                        }
                                        if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                            if (file !in state.selection) state.click(file, entries, ctrl = false, shift = false)
                                            menuFor = file
                                        }
                                    }
                                }
                            }
                            .combinedClickable(
                                onClick = {
                                    state.click(file, entries, ctrlHeld, shiftHeld)
                                    runCatching { focus.requestFocus() }
                                },
                                onDoubleClick = { a.open(file) },
                                onLongClick = {
                                    if (file !in state.selection) state.click(file, entries, ctrl = false, shift = false)
                                    menuFor = file
                                },
                            )
                            .testTag("explorer_item_${file.name}")
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(Modifier.weight(0.46f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Once something is selected every item shows a tick box, so a finger can pick more
                            AnimatedVisibility(state.selection.isNotEmpty(), enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                                SelectBox(selected, Modifier.testTag("explorer_check_${file.name}")) { state.toggle(file) }
                            }
                            val (icon, tint) = fileIcon(file)
                            Icon(icon, null, tint = if (cut) tint.copy(alpha = 0.45f) else tint, modifier = Modifier.size(18.dp))
                            Text(
                                file.name, color = if (cut) Color(0x99FFFFFF) else Color.White, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(dateFormat.format(Date(file.lastModified())), color = MutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(0.24f))
                        Text(
                            if (file.isDirectory) s.fileFolder else s.fileOfType(file.extension.uppercase(Locale.ROOT).ifEmpty { "-" }),
                            color = MutedText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.18f)
                        )
                        Text(if (file.isDirectory) "" else ExplorerFs.formatSize(file.length()), color = MutedText, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(0.12f))
                    }
                    DropdownMenu(expanded = menuFor == file, onDismissRequest = { menuFor = null }) {
                        MenuEntry(s.open, Icons.Outlined.Folder) { menuFor = null; a.open(file) }
                        if (file.isDirectory) a.openInNewTab?.let { newTab ->
                            MenuEntry(s.openInNewTab, Icons.Outlined.Tab) { menuFor = null; newTab(file) }
                        }
                        if (file.isFile) MenuEntry(s.openWith, Icons.AutoMirrored.Outlined.OpenInNew, "explorer_open_with") { menuFor = null; a.openWith(file) }
                        if (ExplorerFs.isZip(file)) MenuEntry(s.extractAll, Icons.Outlined.Unarchive, "explorer_extract") { menuFor = null; a.extract(file) }
                        MenuEntry(s.compress, Icons.Outlined.Archive, "explorer_compress") { menuFor = null; a.compress() }
                        MenuEntry(s.cut, Icons.Outlined.ContentCut) { menuFor = null; a.cut() }
                        MenuEntry(s.copy, Icons.Outlined.ContentCopy) { menuFor = null; a.copy() }
                        if (state.selection.size == 1) MenuEntry(s.rename, Icons.Outlined.DriveFileRenameOutline) { menuFor = null; a.rename() }
                        MenuEntry(s.delete, Icons.Outlined.Delete) { menuFor = null; a.delete() }
                    }
                }
            }
        }
        DropdownMenu(expanded = backgroundMenu, onDismissRequest = { backgroundMenu = false }) {
            MenuEntry(s.newFolder, Icons.Outlined.CreateNewFolder) { backgroundMenu = false; a.newFolder() }
            if (ExplorerClipboard.files.isNotEmpty()) MenuEntry(s.paste, Icons.Outlined.ContentPaste) { backgroundMenu = false; a.paste() }
            if (entries.isNotEmpty()) MenuEntry(s.selectAll, Icons.Outlined.SelectAll) { backgroundMenu = false; state.selectAll(entries) }
            MenuEntry(s.refresh, Icons.Outlined.Refresh) { backgroundMenu = false; state.refresh() }
        }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(text, color = MutedText, fontSize = 11.sp, modifier = modifier)
}

@Composable
private fun MenuEntry(label: String, icon: ImageVector, tag: String? = null, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, fontSize = 13.sp) },
        leadingIcon = { Icon(icon, null, modifier = Modifier.size(16.dp)) },
        onClick = onClick,
        modifier = if (tag != null) Modifier.testTag(tag) else Modifier,
    )
}

private fun fileIcon(file: File): Pair<ImageVector, Color> = fileIcon(file.name, file.isDirectory)

/** The icon File Explorer shows for a name, also for files on a network share. */
internal fun fileIcon(name: String, isDirectory: Boolean): Pair<ImageVector, Color> {
    if (isDirectory) return Icons.Outlined.Folder to FolderYellow
    val file = File(name)
    val mime = ExplorerFs.mimeType(file)
    return when {
        mime.startsWith("image/") -> Icons.Outlined.Image to Color(0xFF6CCB5F)
        mime.startsWith("video/") -> Icons.Outlined.Movie to Color(0xFFE06C75)
        mime.startsWith("audio/") -> Icons.Outlined.Audiotrack to Color(0xFFC678DD)
        mime == "application/pdf" -> Icons.Outlined.PictureAsPdf to Color(0xFFE5534B)
        mime == "application/vnd.android.package-archive" -> Icons.Outlined.Android to Color(0xFF3DDC84)
        file.extension.lowercase(Locale.ROOT) in setOf("zip", "rar", "7z", "tar", "gz") -> Icons.Outlined.FolderZip to FolderYellow
        mime.startsWith("text/") -> Icons.Outlined.Description to Color(0xFFD0D8E2).tone
        else -> Icons.AutoMirrored.Outlined.InsertDriveFile to Color(0xFFD0D8E2).tone
    }
}

// ---- Dialogs (drawn inside the window, like Windows' own) ----

@Composable
internal fun DialogFrame(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x88000000)).clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.widthIn(max = 380.dp).padding(16.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF202020))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) { content() }
    }
}

@Composable
private fun ExplorerDialog(title: String, body: String, confirm: String, cancel: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    DialogFrame {
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(body, color = MutedText, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            DialogButton(cancel, primary = false, tag = "explorer_dialog_cancel", onClick = onCancel)
            DialogButton(confirm, primary = true, tag = "explorer_dialog_confirm", onClick = onConfirm)
        }
    }
}

@Composable
private fun RenameDialog(s: ExplorerStrings, file: File, onDone: (String) -> Unit, onCancel: () -> Unit) {
    // Like Windows, the name is selected without its extension
    val stem = if (file.isDirectory) file.name.length else file.name.lastIndexOf('.').takeIf { it > 0 } ?: file.name.length
    var value by remember(file) { mutableStateOf(TextFieldValue(file.name, TextRange(0, stem))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(file) { runCatching { focus.requestFocus() } }
    DialogFrame {
        Text(s.rename, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        BasicTextField(
            value = value,
            onValueChange = { value = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            cursorBrush = SolidColor(Accent),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Card)
                .border(1.dp, Accent, RoundedCornerShape(4.dp)).padding(8.dp)
                .focusRequester(focus).testTag("explorer_rename_field")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            DialogButton(s.cancel, primary = false, tag = "explorer_dialog_cancel", onClick = onCancel)
            DialogButton(s.rename, primary = true, tag = "explorer_dialog_confirm") { onDone(value.text) }
        }
    }
}

@Composable
internal fun DialogButton(label: String, primary: Boolean, tag: String, onClick: () -> Unit) {
    Text(
        label,
        color = if (primary) Color.Black else Color.White,
        fontSize = 12.sp,
        modifier = Modifier.clip(RoundedCornerShape(4.dp))
            .background(if (primary) Accent else Color(0xFF2D2D2D))
            .clickable(onClick = onClick).testTag(tag)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    )
}

/** True while File Explorer's window is phone-narrow. */
private val LocalExplorerNarrow = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Round-cornered tick box in front of an item, filled with the accent colour when it is selected. */
@Composable
private fun SelectBox(checked: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    val fill by animateColorAsState(if (checked) Appearance.accent else Color.Transparent, label = "select_fill")
    Box(
        modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).background(fill)
            .border(1.dp, if (checked) Appearance.accent else MutedText, RoundedCornerShape(4.dp))
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
    }
}
