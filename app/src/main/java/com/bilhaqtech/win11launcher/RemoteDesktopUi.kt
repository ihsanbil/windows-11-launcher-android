package com.bilhaqtech.win11launcher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.min

/** The Remote Desktop window's connection; it outlives the window's composition (moving screens). */
class RemoteSession {
    sealed interface State {
        data object Idle : State
        data class Connecting(val host: RemoteHost) : State
        data class Connected(val host: RemoteHost) : State
        data class Failed(val error: Throwable) : State
    }

    var state by mutableStateOf<State>(State.Idle); private set

    /** Bumped after each screen update, to redraw. */
    var frameVersion by mutableIntStateOf(0); private set
    var frame: RemoteFrame? = null; private set
    var client: RfbClient? = null; private set

    /** Tests swap the connection. */
    var connector: (RemoteHost, String?) -> RfbClient = { h, pw -> RfbClient.connect(h.host, h.port, pw) }

    suspend fun connect(host: RemoteHost, password: String?, onClipboard: (String) -> Unit): Boolean {
        disconnect()
        state = State.Connecting(host)
        val c = try {
            withContext(Dispatchers.IO) { connector(host, password) }
        } catch (e: Exception) {
            state = State.Failed(e)
            return false
        }
        client = c
        frame = RemoteFrame(c.width, c.height)
        state = State.Connected(host.copy(name = c.name))
        thread(name = "vnc-${host.address}", isDaemon = true) {
            val ended = runCatching {
                // Showing a frame must never stop the connection: it still asks for the next update
                c.run(onFrame = { runCatching { showFrame(c) } }, onClipboard = onClipboard)
            }.exceptionOrNull()
            post { if (client === c) { client = null; state = if (ended != null) State.Failed(ended) else State.Idle } }
        }
        return true
    }

    private class Snapshot(val pixels: IntArray, val width: Int, val height: Int)

    /** The newest screen the main thread has not drawn yet; frames that come faster are skipped. */
    private val latest = AtomicReference<Snapshot?>(null)

    /**
     * Called on the connection's thread after each update: the screen is copied there, and goes into
     * the bitmap on the main thread, where it is drawn. The connection thread never waits on the
     * bitmap, so it asks for the next update at once.
     */
    private fun showFrame(c: RfbClient) {
        val snapshot = Snapshot(c.pixels.copyOf(), c.width, c.height)
        if (latest.getAndSet(snapshot) != null) return // already posted, it will draw this one
        post {
            val s = latest.getAndSet(null) ?: return@post
            if (client !== c) return@post
            frame?.update(s.pixels, s.width, s.height)
            frameVersion++
        }
    }

    fun disconnect() {
        val c = client ?: return
        client = null
        thread(isDaemon = true) { c.close() }
        state = State.Idle
    }

    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    private fun post(block: () -> Unit) = main.post(block)

    /** Input goes out one message at a time, in order, off the main thread. */
    private val outbox = Executors.newSingleThreadExecutor { r -> Thread(r, "vnc-input").apply { isDaemon = true } }

    fun send(block: RfbClient.() -> Unit) {
        val c = client ?: return
        outbox.execute { runCatching { c.block() } }
    }
}

object RemoteDesktops {
    /** One Remote Desktop window, like mstsc's single connection per window. */
    val session = RemoteSession()
}

class RemoteStrings(
    val title: String,
    val hint: String,
    val computer: String,
    val computerHint: String,
    val password: String,
    val remember: String,
    val connect: String,
    val recent: String,
    val connecting: (String) -> String,
    val keyboard: String,
    val ctrlAltDel: String,
    val windowsKey: String,
    val sendClipboard: String,
    val disconnect: String,
    val badAddress: String,
    val notReachable: String,
    val notVnc: String,
    val passwordNeeded: String,
    val wrongPassword: String,
    val unsupported: String,
    val refused: String,
    val lost: String,
)

private val EnglishRemote = RemoteStrings(
    title = "Remote Desktop Connection",
    hint = "Connects to a computer running a VNC server: TightVNC or UltraVNC on Windows, Screen Sharing on a Mac (with a VNC password set), or x11vnc and the like on Linux.",
    computer = "Computer",
    computerHint = "192.168.1.10 or pc:5901",
    password = "Password",
    remember = "Remember my password",
    connect = "Connect",
    recent = "Recent",
    connecting = { "Connecting to $it..." },
    keyboard = "Keyboard",
    ctrlAltDel = "Ctrl+Alt+Del",
    windowsKey = "Start",
    sendClipboard = "Send clipboard",
    disconnect = "Disconnect",
    badAddress = "Type the computer's name or address, with :port if it is not 5900.",
    notReachable = "The computer could not be reached. Check that it is on, on the same network, and that its VNC server is running.",
    notVnc = "Something answered, but it is not a VNC server.",
    passwordNeeded = "This computer needs a password.",
    wrongPassword = "The password was not accepted.",
    unsupported = "This VNC server asks for a sign-in method that is not supported. Use a VNC password.",
    refused = "The computer refused the connection.",
    lost = "The connection was lost.",
)

private val IndonesianRemote = RemoteStrings(
    title = "Koneksi Remote Desktop",
    hint = "Menyambung ke komputer yang menjalankan server VNC: TightVNC atau UltraVNC di Windows, Screen Sharing di Mac (dengan kata sandi VNC), atau x11vnc dan sejenisnya di Linux.",
    computer = "Komputer",
    computerHint = "192.168.1.10 atau pc:5901",
    password = "Kata sandi",
    remember = "Ingat kata sandi",
    connect = "Sambungkan",
    recent = "Terakhir",
    connecting = { "Menyambung ke $it..." },
    keyboard = "Keyboard",
    ctrlAltDel = "Ctrl+Alt+Del",
    windowsKey = "Start",
    sendClipboard = "Kirim papan klip",
    disconnect = "Putuskan",
    badAddress = "Tulis nama atau alamat komputer, dengan :port jika bukan 5900.",
    notReachable = "Komputer tidak bisa dijangkau. Pastikan menyala, di jaringan yang sama, dan server VNC-nya berjalan.",
    notVnc = "Ada yang menjawab, tetapi itu bukan server VNC.",
    passwordNeeded = "Komputer ini memerlukan kata sandi.",
    wrongPassword = "Kata sandi tidak diterima.",
    unsupported = "Server VNC ini meminta cara masuk yang tidak didukung. Gunakan kata sandi VNC.",
    refused = "Komputer menolak sambungan.",
    lost = "Sambungan terputus.",
)

@Composable
private fun remoteStrings() = if (LocalStrings.current === IndonesianStrings) IndonesianRemote else EnglishRemote

private fun RemoteStrings.describe(error: Throwable): String = when (error) {
    is RfbException -> when (error.reason) {
        RfbException.Reason.NOT_VNC -> notVnc
        RfbException.Reason.PASSWORD_NEEDED -> passwordNeeded
        RfbException.Reason.AUTH_FAILED -> wrongPassword
        RfbException.Reason.NO_SUPPORTED_SECURITY -> unsupported
        RfbException.Reason.REFUSED -> refused
    }
    is ConnectException, is UnknownHostException, is SocketTimeoutException -> notReachable
    else -> lost
}

private val Panel get() = Color(0xFF131824).tone
private val Muted get() = Color(0xFF8FA0B2).tone

@Composable
fun RemoteDesktopContent(session: RemoteSession = RemoteDesktops.session) {
    when (val state = session.state) {
        is RemoteSession.State.Connected -> RemoteScreen(session, state.host)
        else -> ConnectPage(session, state)
    }
}

private fun copyToClipboard(context: Context, text: String) = ContextCompat.getMainExecutor(context).execute {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Remote Desktop", text))
}

@Composable
private fun ConnectPage(session: RemoteSession, state: RemoteSession.State) {
    val s = remoteStrings()
    val context = LocalContext.current
    val recent by RemoteHosts.all.collectAsState()
    LaunchedEffect(Unit) { RemoteHosts.load(context) }
    var address by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberIt by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Pair<RemoteHost, String?>?>(null) }
    LaunchedEffect(state) { if (state is RemoteSession.State.Failed) error = s.describe(state.error) }
    // A connection runs in the composition's scope and ends with it if the window closes mid-way
    LaunchedEffect(pending) {
        val (host, pw) = pending ?: return@LaunchedEffect
        error = null
        if (session.connect(host, pw) { copyToClipboard(context, it) }) {
            RemoteHosts.remember(context, host, if (rememberIt) pw else "")
        }
        pending = null
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp).testTag("remote_connect"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Computer, null, tint = Appearance.accent, modifier = Modifier.size(28.dp))
            Text(s.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(s.hint, color = Muted, fontSize = 12.sp)
        Field(s.computer, address, { address = it; error = null }, "remote_address", hint = s.computerHint)
        Field(s.password, password, { password = it }, "remote_password", password = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(rememberIt, { rememberIt = it }, colors = CheckboxDefaults.colors(checkedColor = Appearance.accent))
            Text(s.remember, color = Color.White, fontSize = 12.sp)
        }
        error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp, modifier = Modifier.testTag("remote_error")) }
        if (state is RemoteSession.State.Connecting) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Appearance.accent, strokeWidth = 2.dp)
                Text(s.connecting(state.host.address), color = Color.White, fontSize = 12.sp)
            }
        } else {
            Box(
                Modifier.clip(RoundedCornerShape(4.dp)).background(Appearance.accent)
                    .clickable {
                        val host = RemoteHosts.parse(address)
                        if (host == null) error = s.badAddress else pending = host to password.ifEmpty { null }
                    }
                    .testTag("remote_connect_button").padding(horizontal = 20.dp, vertical = 8.dp),
            ) { Text(s.connect, color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }
        if (recent.isNotEmpty()) {
            Text(s.recent, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            recent.forEachIndexed { i, host ->
                Row(
                    Modifier.width(360.dp).clip(RoundedCornerShape(6.dp)).background(Panel)
                        .clickable {
                            address = host.address
                            val saved = RemoteHosts.savedPassword(context, host)
                            if (saved != null) pending = host to saved else password = ""
                        }
                        .testTag("remote_recent_$i").padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Outlined.Computer, null, tint = Appearance.accent, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(host.name.ifBlank { host.address }, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (host.name.isNotBlank()) Text(host.address, color = Muted, fontSize = 11.sp)
                    }
                    Icon(
                        Icons.Outlined.Close, null, tint = Muted,
                        modifier = Modifier.size(16.dp).clickable { RemoteHosts.forget(context, host) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, tag: String, hint: String = "", password: Boolean = false) {
    Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
            cursorBrush = SolidColor(Appearance.accent),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Panel)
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

/** Keys that are not characters, as VNC keysyms. */
private fun specialKeysym(keyCode: Int): Int? = when (keyCode) {
    AndroidKeyEvent.KEYCODE_DEL -> 0xFF08
    AndroidKeyEvent.KEYCODE_TAB -> 0xFF09
    AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> 0xFF0D
    AndroidKeyEvent.KEYCODE_ESCAPE -> 0xFF1B
    AndroidKeyEvent.KEYCODE_FORWARD_DEL -> 0xFFFF
    AndroidKeyEvent.KEYCODE_MOVE_HOME -> 0xFF50
    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> 0xFF51
    AndroidKeyEvent.KEYCODE_DPAD_UP -> 0xFF52
    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> 0xFF53
    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> 0xFF54
    AndroidKeyEvent.KEYCODE_PAGE_UP -> 0xFF55
    AndroidKeyEvent.KEYCODE_PAGE_DOWN -> 0xFF56
    AndroidKeyEvent.KEYCODE_MOVE_END -> 0xFF57
    AndroidKeyEvent.KEYCODE_INSERT -> 0xFF63
    in AndroidKeyEvent.KEYCODE_F1..AndroidKeyEvent.KEYCODE_F12 -> 0xFFBE + (keyCode - AndroidKeyEvent.KEYCODE_F1)
    AndroidKeyEvent.KEYCODE_SHIFT_LEFT -> 0xFFE1
    AndroidKeyEvent.KEYCODE_SHIFT_RIGHT -> 0xFFE2
    AndroidKeyEvent.KEYCODE_CTRL_LEFT -> 0xFFE3
    AndroidKeyEvent.KEYCODE_CTRL_RIGHT -> 0xFFE4
    AndroidKeyEvent.KEYCODE_ALT_LEFT -> 0xFFE9
    AndroidKeyEvent.KEYCODE_ALT_RIGHT -> 0xFFEA
    AndroidKeyEvent.KEYCODE_META_LEFT -> 0xFFEB
    AndroidKeyEvent.KEYCODE_META_RIGHT -> 0xFFEC
    else -> null
}

private const val CTRL = 0xFFE3
private const val ALT = 0xFFE9
private const val DELETE = 0xFFFF
private const val SUPER = 0xFFEB

/** Where the remote screen sits in the view: scaled to fit, centred. */
private class Fit(view: IntSize, w: Int, h: Int) {
    val scale = if (w <= 0 || h <= 0) 1f else min(view.width / w.toFloat(), view.height / h.toFloat())
    val origin = Offset((view.width - w * scale) / 2f, (view.height - h * scale) / 2f)
    fun toRemote(p: Offset) = ((p.x - origin.x) / scale).toInt() to ((p.y - origin.y) / scale).toInt()
}

@Composable
private fun RemoteScreen(session: RemoteSession, host: RemoteHost) {
    val s = remoteStrings()
    val context = LocalContext.current
    val client = session.client ?: return
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var typing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().height(34.dp).background(Color(0xFF0F1524).tone).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Outlined.Computer, null, tint = Appearance.accent, modifier = Modifier.size(16.dp))
            Text(
                host.name.ifBlank { host.address }, color = Color.White, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
            ToolButton(Icons.Outlined.Keyboard, s.keyboard, "remote_keyboard") { typing = !typing }
            ToolButton(Icons.Outlined.Lock, s.ctrlAltDel, "remote_cad") { session.send { chord(CTRL, ALT, DELETE) } }
            ToolButton(Icons.Outlined.Computer, s.windowsKey, "remote_start") { session.send { chord(SUPER) } }
            ToolButton(Icons.Outlined.ContentPaste, s.sendClipboard, "remote_clip") {
                val text = context.getSystemService(ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                if (!text.isNullOrEmpty()) session.send { clipboard(text) }
            }
            ToolButton(Icons.Outlined.LinkOff, s.disconnect, "remote_disconnect") { session.disconnect() }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .onSizeChanged { viewSize = it }
                .focusRequester(focus)
                .focusable()
                .onPreviewKeyEvent { e ->
                    val native = e.nativeKeyEvent
                    val down = e.type == KeyEventType.KeyDown
                    if (e.type != KeyEventType.KeyDown && e.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                    val sym = specialKeysym(native.keyCode) ?: native.getUnicodeChar(native.metaState and AndroidKeyEvent.META_SHIFT_MASK)
                        .takeIf { it > 0 }?.let(RfbClient::keysym) ?: return@onPreviewKeyEvent false
                    session.send { key(sym, down) }
                    true
                }
                .pointerInput(client) { pointerControl(session) { Fit(viewSize, client.width, client.height) } }
                .testTag("remote_screen"),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                session.frameVersion // redraw on every update
                val bitmap = session.frame?.bitmap ?: return@Canvas
                val fit = Fit(IntSize(size.width.toInt(), size.height.toInt()), bitmap.width, bitmap.height)
                drawImage(
                    bitmap.asImageBitmap(),
                    dstOffset = IntOffset(fit.origin.x.toInt(), fit.origin.y.toInt()),
                    dstSize = IntSize((bitmap.width * fit.scale).toInt(), (bitmap.height * fit.scale).toInt()),
                    filterQuality = FilterQuality.Low,
                )
            }
            if (typing) SoftKeyboardInput(onKey = { sym -> session.send { chord(sym) } }, onClose = { typing = false })
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/**
 * Touch: tap clicks, press and hold right-clicks, drag drags with the left button, two fingers scroll.
 * A mouse is passed straight through, wheel included.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.pointerControl(session: RemoteSession, fit: () -> Fit) {
    fun send(p: Offset, buttons: Int) {
        val (x, y) = fit().toRemote(p)
        session.send { pointer(x, y, buttons) }
    }
    fun click(p: Offset, button: Int) { send(p, 0); send(p, button); send(p, 0) }
    awaitEachGesture {
        val first = awaitPointerEvent()
        val change = first.changes.first()
        if (change.type == PointerType.Mouse) {
            if (first.type == PointerEventType.Scroll) {
                val wheel = if (change.scrollDelta.y > 0) RfbClient.WHEEL_DOWN else RfbClient.WHEEL_UP
                send(change.position, wheel); send(change.position, 0)
            } else {
                var mask = 0
                if (first.buttons.isPrimaryPressed) mask = mask or RfbClient.BUTTON_LEFT
                if (first.buttons.isTertiaryPressed) mask = mask or RfbClient.BUTTON_MIDDLE
                if (first.buttons.isSecondaryPressed) mask = mask or RfbClient.BUTTON_RIGHT
                send(change.position, mask)
            }
            first.changes.forEach { it.consume() }
            return@awaitEachGesture
        }
        if (!change.pressed) return@awaitEachGesture
        val start = change.position
        var last = start
        var fingers = 1
        var dragging = false
        var scrolled = 0f
        while (true) {
            val event = withTimeoutOrNull(if (dragging || fingers > 1) Long.MAX_VALUE else 550L) { awaitPointerEvent() }
            if (event == null) {
                // Held still: right click, then wait for the finger to lift
                click(start, RfbClient.BUTTON_RIGHT)
                do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                return@awaitEachGesture
            }
            val pressed = event.changes.filter { it.pressed }
            event.changes.forEach { it.consume() }
            if (pressed.isEmpty()) break
            fingers = maxOf(fingers, pressed.size)
            if (pressed.size >= 2) {
                scrolled += pressed.fold(0f) { acc, c -> acc + (c.position.y - c.previousPosition.y) } / pressed.size
                while (abs(scrolled) > 40f) {
                    val wheel = if (scrolled < 0) RfbClient.WHEEL_DOWN else RfbClient.WHEEL_UP
                    send(start, wheel); send(start, 0)
                    scrolled -= if (scrolled > 0) 40f else -40f
                }
            } else if (fingers == 1) {
                last = pressed.first().position
                if (!dragging && (abs(last.x - start.x) + abs(last.y - start.y)) > viewConfiguration.touchSlop) {
                    dragging = true
                    send(start, RfbClient.BUTTON_LEFT)
                }
                if (dragging) send(last, RfbClient.BUTTON_LEFT)
            }
        }
        when {
            dragging -> send(last, 0)
            fingers == 1 -> click(start, RfbClient.BUTTON_LEFT)
        }
    }
}

/** An invisible text field that brings up the on-screen keyboard and forwards what is typed. */
@Composable
private fun SoftKeyboardInput(onKey: (Int) -> Unit, onClose: () -> Unit) {
    val sentinel = " "
    var value by remember { mutableStateOf(TextFieldValue(sentinel, TextRange(1))) }
    val focus = remember { FocusRequester() }
    Row(
        Modifier.fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xE61C2233).tone).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Keyboard, null, tint = Appearance.accent, modifier = Modifier.size(18.dp))
        BasicTextField(
            value = value,
            onValueChange = { new ->
                val text = new.text
                when {
                    text.length < sentinel.length -> onKey(0xFF08)
                    else -> text.drop(sentinel.length).forEach { onKey(RfbClient.keysym(it.code)) }
                }
                value = TextFieldValue(sentinel, TextRange(1))
            },
            textStyle = TextStyle(color = Color.Transparent),
            cursorBrush = SolidColor(Color.Transparent),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).focusRequester(focus).testTag("remote_typing"),
        )
        Icon(Icons.Outlined.Close, null, tint = Color.White, modifier = Modifier.size(18.dp).clickable(onClick = onClose))
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).testTag(tag).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(15.dp))
        Text(label, color = Color.White, fontSize = 11.sp)
    }
}
