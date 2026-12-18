package com.bilhaqtech.win11launcher

import android.content.Context
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** How a share is opened; tests swap in a fake. */
val LocalShareOpener = staticCompositionLocalOf<(NetworkLocation, String) -> RemoteFolder> { SmbFolder::open }

class NetworkStrings(
    val title: String,
    val hint: String,
    val add: String,
    val address: String,
    val addressHint: String,
    val user: String,
    val userHint: String,
    val password: String,
    val remember: String,
    val connect: String,
    val cancel: String,
    val remove: String,
    val disconnect: String,
    val up: String,
    val refresh: String,
    val newFolder: String,
    val paste: String,
    val download: String,
    val delete: String,
    val empty: String,
    val badAddress: String,
    val failed: (String) -> String,
    val savedTo: (String) -> String,
    val uploaded: (Int) -> String,
    val guest: String,
)

private val EnglishNetwork = NetworkStrings(
    title = "Network locations",
    hint = "Shared folders on your PC or NAS, over SMB. On Windows: right-click a folder > Properties > Sharing.",
    add = "Add a network location",
    address = "Folder address",
    addressHint = "\\\\192.168.1.10\\Users",
    user = "User name",
    userHint = "Leave empty to sign in as guest",
    password = "Password",
    remember = "Remember my password",
    connect = "Connect",
    cancel = "Cancel",
    remove = "Remove",
    disconnect = "Disconnect",
    up = "Up",
    refresh = "Refresh",
    newFolder = "New folder",
    paste = "Paste here",
    download = "Download",
    delete = "Delete",
    empty = "This folder is empty.",
    badAddress = "Type the address as \\\\computer\\shared folder.",
    failed = { "Could not reach the folder: $it" },
    savedTo = { "Saved to $it" },
    uploaded = { if (it == 1) "1 item copied to the network folder" else "$it items copied to the network folder" },
    guest = "Guest",
)

private val IndonesianNetwork = NetworkStrings(
    title = "Lokasi jaringan",
    hint = "Folder bersama di PC atau NAS Anda, lewat SMB. Di Windows: klik kanan folder > Properties > Sharing.",
    add = "Tambah lokasi jaringan",
    address = "Alamat folder",
    addressHint = "\\\\192.168.1.10\\Users",
    user = "Nama pengguna",
    userHint = "Kosongkan untuk masuk sebagai tamu",
    password = "Kata sandi",
    remember = "Ingat kata sandi",
    connect = "Sambungkan",
    cancel = "Batal",
    remove = "Hapus",
    disconnect = "Putuskan",
    up = "Naik",
    refresh = "Segarkan",
    newFolder = "Folder baru",
    paste = "Tempel di sini",
    download = "Unduh",
    delete = "Hapus",
    empty = "Folder ini kosong.",
    badAddress = "Tulis alamat seperti \\\\komputer\\folder bersama.",
    failed = { "Folder tidak bisa dijangkau: $it" },
    savedTo = { "Disimpan di $it" },
    uploaded = { "$it item disalin ke folder jaringan" },
    guest = "Tamu",
)

@Composable
private fun networkStrings() = if (LocalStrings.current === IndonesianStrings) IndonesianNetwork else EnglishNetwork

private val Muted get() = Color(0xFF8FA0B2).tone
private val Card get() = Color(0xFF131824).tone

/** File Explorer > Network: saved shares, and browsing the one that is open. */
@Composable
fun NetworkPane() {
    val s = networkStrings()
    val context = LocalContext.current
    val opener = LocalShareOpener.current
    val scope = rememberCoroutineScope()
    val locations by NetworkLocations.all.collectAsState()
    LaunchedEffect(Unit) { NetworkLocations.load(context) }

    var folder by remember { mutableStateOf<RemoteFolder?>(null) }
    var location by remember { mutableStateOf<NetworkLocation?>(null) }
    var path by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<RemoteEntry>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var askPassword by remember { mutableStateOf<NetworkLocation?>(null) }
    var confirmDelete by remember { mutableStateOf<RemoteEntry?>(null) }
    // The connection closes with the window
    DisposableEffect(Unit) { onDispose { folder?.let { f -> CoroutineScope(Dispatchers.IO).launch { f.close() } } } }

    fun toast(text: String) = ContextCompat.getMainExecutor(context).execute { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
    fun work(block: suspend () -> Unit) = scope.launch {
        busy = true
        try { block() } catch (e: Exception) { toast(s.failed(e.message ?: e.javaClass.simpleName)) } finally { busy = false }
    }
    fun load(to: String) = work {
        val f = folder ?: return@work
        entries = withContext(Dispatchers.IO) { f.list(to) }
        path = to
    }
    fun connect(target: NetworkLocation, password: String, startPath: String = "") = work {
        val opened = withContext(Dispatchers.IO) { opener(target, password) }
        folder?.let { old -> withContext(Dispatchers.IO) { old.close() } }
        folder = opened
        location = target
        entries = withContext(Dispatchers.IO) { opened.list(startPath) }
        path = startPath
    }
    fun open(target: NetworkLocation) {
        val saved = NetworkLocations.savedPassword(context, target)
        when {
            target.user.isBlank() -> connect(target, "")
            saved != null -> connect(target, saved)
            else -> askPassword = target
        }
    }
    fun disconnect() {
        folder?.let { f -> CoroutineScope(Dispatchers.IO).launch { f.close() } }
        folder = null
        location = null
        entries = emptyList()
        path = ""
    }

    Box(Modifier.fillMaxSize().testTag("network_pane")) {
        Column(Modifier.fillMaxSize()) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Appearance.accent)
            val current = location
            val f = folder
            if (current == null || f == null) {
                LocationsPage(s, locations, onOpen = ::open, onAdd = { adding = true }, onRemove = { NetworkLocations.remove(context, it) })
            } else {
                Toolbar(
                    s, address = if (path.isEmpty()) current.address else "${current.address}\\$path",
                    canGoUp = path.isNotEmpty(),
                    canPaste = ExplorerClipboard.files.isNotEmpty(),
                    onUp = { load(NetworkAddress.parent(path)) },
                    onRefresh = { load(path) },
                    onNewFolder = {
                        work {
                            val names = entries.map { it.name.lowercase() }.toSet()
                            val name = generateSequence(1) { it + 1 }.map { if (it == 1) s.newFolder else "${s.newFolder} ($it)" }
                                .first { it.lowercase() !in names }
                            withContext(Dispatchers.IO) { f.mkdir(NetworkAddress.join(path, name)) }
                            entries = withContext(Dispatchers.IO) { f.list(path) }
                        }
                    },
                    onPaste = {
                        work {
                            val files = ExplorerClipboard.files
                            withContext(Dispatchers.IO) { files.forEach { f.upload(it, NetworkAddress.join(path, it.name)) } }
                            entries = withContext(Dispatchers.IO) { f.list(path) }
                            toast(s.uploaded(files.size))
                        }
                    },
                    onDisconnect = ::disconnect,
                )
                Listing(
                    s, entries,
                    onOpen = { entry ->
                        if (entry.isDirectory) load(entry.path) else work {
                            val copy = withContext(Dispatchers.IO) { fetch(context, f, entry, downloads = false) }
                            openFile(context, copy)
                        }
                    },
                    onDownload = { entry ->
                        work {
                            val copy = withContext(Dispatchers.IO) { fetch(context, f, entry, downloads = true) }
                            toast(s.savedTo(copy.parentFile?.name ?: copy.path))
                        }
                    },
                    onDelete = { confirmDelete = it },
                )
            }
        }

        if (adding) AddLocationDialog(s, onCancel = { adding = false }) { target, password, rememberIt, startPath ->
            adding = false
            NetworkLocations.add(context, target, password.takeIf { rememberIt })
            connect(target, password, startPath)
        }
        askPassword?.let { target ->
            PasswordDialog(s, target, onCancel = { askPassword = null }) { password, rememberIt ->
                askPassword = null
                if (rememberIt) NetworkLocations.add(context, target, password)
                connect(target, password)
            }
        }
        confirmDelete?.let { entry ->
            DialogFrame {
                Text("${s.delete} \"${entry.name}\"?", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    DialogButton(s.cancel, primary = false, tag = "network_delete_cancel") { confirmDelete = null }
                    DialogButton(s.delete, primary = true, tag = "network_delete_confirm") {
                        confirmDelete = null
                        val f = folder ?: return@DialogButton
                        work {
                            withContext(Dispatchers.IO) { f.delete(entry) }
                            entries = withContext(Dispatchers.IO) { f.list(path) }
                        }
                    }
                }
            }
        }
    }
}

/** Copies a network file to the cache (to open it) or to Downloads (to keep it). */
private fun fetch(context: Context, folder: RemoteFolder, entry: RemoteEntry, downloads: Boolean): File {
    val dir = if (downloads && StorageAccess.granted(context)) {
        File(StorageAccess.root, Environment.DIRECTORY_DOWNLOADS)
    } else File(context.cacheDir, "network")
    dir.mkdirs()
    var target = File(dir, entry.name)
    if (downloads) {
        var n = 2
        while (target.exists()) target = File(dir, "${entry.name.substringBeforeLast('.')} ($n)" +
            entry.name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }).also { n++ }
    }
    folder.download(entry.path, target)
    return target
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationsPage(
    s: NetworkStrings,
    locations: List<NetworkLocation>,
    onOpen: (NetworkLocation) -> Unit,
    onAdd: () -> Unit,
    onRemove: (NetworkLocation) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(s.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(s.hint, color = Muted, fontSize = 11.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            locations.forEachIndexed { i, loc ->
                Row(
                    Modifier.width(260.dp).clip(RoundedCornerShape(6.dp)).background(Card).clickable { onOpen(loc) }
                        .testTag("network_location_$i").padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Dns, null, tint = Appearance.accent, modifier = Modifier.size(28.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(loc.address, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(loc.user.ifBlank { s.guest }, color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                    Icon(
                        Icons.Outlined.Delete, s.remove, tint = Muted,
                        modifier = Modifier.size(18.dp).clickable { onRemove(loc) }.testTag("network_remove_$i"),
                    )
                }
            }
            Row(
                Modifier.width(260.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, Color(0x338FA0B2).tone, RoundedCornerShape(6.dp))
                    .clickable(onClick = onAdd).testTag("network_add").padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Add, null, tint = Appearance.accent, modifier = Modifier.size(28.dp))
                Text(s.add, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
}

@Composable
private fun Toolbar(
    s: NetworkStrings,
    address: String,
    canGoUp: Boolean,
    canPaste: Boolean,
    onUp: () -> Unit,
    onRefresh: () -> Unit,
    onNewFolder: () -> Unit,
    onPaste: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Tool(Icons.Outlined.ArrowUpward, s.up, canGoUp, "network_up", onUp)
        Tool(Icons.Outlined.Refresh, s.refresh, true, "network_refresh", onRefresh)
        Text(
            address, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).clip(RoundedCornerShape(4.dp)).background(Card)
                .padding(horizontal = 8.dp, vertical = 6.dp).testTag("network_address"),
        )
        Tool(Icons.Outlined.CreateNewFolder, s.newFolder, true, "network_new_folder", onNewFolder)
        Tool(Icons.Outlined.ContentPaste, s.paste, canPaste, "network_paste", onPaste)
        Tool(Icons.Outlined.LinkOff, s.disconnect, true, "network_disconnect", onDisconnect)
    }
}

@Composable
private fun Tool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(4.dp)).clickable(enabled = enabled, onClick = onClick).testTag(tag).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, label, tint = if (enabled) Appearance.accent else Color(0x558FA0B2).tone, modifier = Modifier.size(16.dp))
        Text(label, color = if (enabled) Color.White else Color(0x558FA0B2).tone, fontSize = 11.sp)
    }
}

@Composable
private fun Listing(
    s: NetworkStrings,
    entries: List<RemoteEntry>,
    onOpen: (RemoteEntry) -> Unit,
    onDownload: (RemoteEntry) -> Unit,
    onDelete: (RemoteEntry) -> Unit,
) {
    if (entries.isEmpty()) {
        Text(s.empty, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
        return
    }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    LazyColumn(Modifier.fillMaxSize().testTag("network_listing")) {
        items(entries, key = { it.path }) { entry ->
            val (icon, tint) = fileIcon(entry.name, entry.isDirectory)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(entry) }.testTag("network_entry_${entry.name}")
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                Text(entry.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 10.dp))
                Text(if (entry.modified > 0) dateFormat.format(Date(entry.modified)) else "", color = Muted, fontSize = 11.sp, modifier = Modifier.width(130.dp))
                Text(if (entry.isDirectory) "" else ExplorerFs.formatSize(entry.size), color = Muted, fontSize = 11.sp, modifier = Modifier.width(70.dp))
                if (!entry.isDirectory) Icon(
                    Icons.Outlined.FileDownload, s.download, tint = Muted,
                    modifier = Modifier.size(18.dp).clickable { onDownload(entry) }.testTag("network_download_${entry.name}"),
                ) else Box(Modifier.size(18.dp))
                Icon(
                    Icons.Outlined.Delete, s.delete, tint = Muted,
                    modifier = Modifier.padding(start = 8.dp).size(18.dp).clickable { onDelete(entry) }.testTag("network_delete_${entry.name}"),
                )
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, tag: String, hint: String = "", password: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            cursorBrush = SolidColor(Appearance.accent),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (password) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Card)
                .border(1.dp, Color(0x338FA0B2).tone, RoundedCornerShape(4.dp)).padding(8.dp).testTag(tag),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && hint.isNotEmpty()) Text(hint, color = Color(0x668FA0B2).tone, fontSize = 13.sp)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun RememberBox(s: NetworkStrings, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked, onChange, modifier = Modifier.testTag("network_remember"),
            colors = CheckboxDefaults.colors(checkedColor = Appearance.accent),
        )
        Text(s.remember, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun AddLocationDialog(
    s: NetworkStrings,
    onCancel: () -> Unit,
    onConnect: (NetworkLocation, String, Boolean, String) -> Unit,
) {
    var address by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberIt by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    DialogFrame {
        Text(s.add, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Field(s.address, address, { address = it; error = false }, "network_address_field", s.addressHint)
        if (error) Text(s.badAddress, color = Color(0xFFFF8A80), fontSize = 11.sp)
        Field(s.user, user, { user = it }, "network_user_field", s.userHint)
        if (user.isNotBlank()) {
            Field(s.password, password, { password = it }, "network_password_field", password = true)
            RememberBox(s, rememberIt) { rememberIt = it }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            DialogButton(s.cancel, primary = false, tag = "network_cancel", onClick = onCancel)
            DialogButton(s.connect, primary = true, tag = "network_connect") {
                val parsed = NetworkAddress.parse(address)
                if (parsed == null) { error = true; return@DialogButton }
                val (host, share, sub) = parsed
                // "DOMAIN\user" signs in to a domain, like Windows
                val domain = user.substringBefore('\\', "")
                val name = user.substringAfter('\\')
                onConnect(NetworkLocation(host = host, share = share, user = name.trim(), domain = domain), password, rememberIt, sub)
            }
        }
    }
}

@Composable
private fun PasswordDialog(s: NetworkStrings, location: NetworkLocation, onCancel: () -> Unit, onConnect: (String, Boolean) -> Unit) {
    var password by remember { mutableStateOf("") }
    var rememberIt by remember { mutableStateOf(true) }
    DialogFrame {
        Text(location.address, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(location.user, color = Muted, fontSize = 12.sp)
        Field(s.password, password, { password = it }, "network_password_field", password = true)
        RememberBox(s, rememberIt) { rememberIt = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            DialogButton(s.cancel, primary = false, tag = "network_cancel", onClick = onCancel)
            DialogButton(s.connect, primary = true, tag = "network_connect") { onConnect(password, rememberIt) }
        }
    }
}
