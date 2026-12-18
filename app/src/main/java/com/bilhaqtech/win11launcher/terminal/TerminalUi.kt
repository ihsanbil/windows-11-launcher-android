package com.bilhaqtech.win11launcher.terminal

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bilhaqtech.win11launcher.HardwareKeyboardGuard

private val TermBg = Color(0xFF0C0C0C)
private val TermText = Color(0xFFCCCCCC)
private val TermBright = Color(0xFFF2F2F2)
private val TermDim = Color(0xFF7A7F87)
private val TermError = Color(0xFFF1707A)
private val TermAccent = Color(0xFF4CC2FF)
private val KeyBg = Color(0xFF1F1F1F)

/** Windows Terminal–style console: scrollback, an inline prompt and (on touch) a row of extra keys. */
@Composable
fun TerminalContent(session: TerminalSession, strings: TerminalStrings) {
    session.strings = strings
    DisposableEffect(session) {
        session.start()
        onDispose { }
    }

    var input by remember { mutableStateOf(TextFieldValue("")) }
    var fontSize by rememberSaveable { mutableFloatStateOf(13f) }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    val physicalKeyboard by HardwareKeyboardGuard.connected.collectAsState()

    // Keep the prompt in view as output arrives.
    LaunchedEffect(session.revision, session.busy) {
        list.scrollToItem(session.lines.size)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun setInput(text: String) {
        input = TextFieldValue(text, TextRange(text.length))
    }
    fun submit() {
        val text = input.text
        setInput("")
        session.submit(text)
    }

    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = fontSize.sp, lineHeight = (fontSize * 1.35f).sp, color = TermText)

    val keys: (KeyEvent) -> Boolean = { e ->
        val ctrl = e.isCtrlPressed
        when {
            e.keyCode == KeyEvent.KEYCODE_ENTER || e.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER -> { submit(); true }
            e.keyCode == KeyEvent.KEYCODE_DPAD_UP && !session.busy -> { session.historyUp()?.let(::setInput); true }
            e.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && !session.busy -> { setInput(session.historyDown()); true }
            e.keyCode == KeyEvent.KEYCODE_TAB && !session.busy -> { setInput(session.complete(input.text)); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_C && input.selection.collapsed -> { setInput(""); session.interrupt(); true }
            ctrl && e.keyCode == KeyEvent.KEYCODE_L -> { session.clear(); true }
            ctrl && (e.keyCode == KeyEvent.KEYCODE_EQUALS || e.keyCode == KeyEvent.KEYCODE_PLUS || e.keyCode == KeyEvent.KEYCODE_NUMPAD_ADD) -> {
                fontSize = (fontSize + 1f).coerceAtMost(24f); true
            }
            ctrl && (e.keyCode == KeyEvent.KEYCODE_MINUS || e.keyCode == KeyEvent.KEYCODE_NUMPAD_SUBTRACT) -> {
                fontSize = (fontSize - 1f).coerceAtLeast(9f); true
            }
            ctrl && e.keyCode == KeyEvent.KEYCODE_0 -> { fontSize = 13f; true }
            e.keyCode == KeyEvent.KEYCODE_ESCAPE && !session.busy -> { setInput(""); true }
            else -> false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TermBg)
            .imePadding()
            .testTag("terminal")
    ) {
        AgentBar(strings, enabled = !session.busy) { agent -> session.submit(agent.command) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(Unit) { detectTapGestures { runCatching { focus.requestFocus() } } }
        ) {
            SelectionContainer {
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
                ) {
                    items(session.lines, key = { it.id }) { line -> TerminalLineText(line, style) }
                    item(key = "prompt") {
                        Row(verticalAlignment = Alignment.Top) {
                            if (!session.busy) Text(session.prompt(), style = style.copy(color = TermBright))
                            BasicTextField(
                                value = input,
                                onValueChange = { v ->
                                    // A pasted block runs line by line, like a real console.
                                    if (v.text.contains('\n')) {
                                        val parts = v.text.split('\n')
                                        parts.dropLast(1).forEach { session.submit(it) }
                                        setInput(parts.last())
                                    } else input = v
                                },
                                textStyle = style.copy(color = TermBright),
                                cursorBrush = SolidColor(TermBright),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    autoCorrectEnabled = false,
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(onSend = { submit() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focus)
                                    .onPreviewKeyEvent { if (it.type == KeyEventType.KeyDown) keys(it.nativeKeyEvent) else false }
                                    .testTag("terminal_input")
                            )
                        }
                    }
                }
            }
        }
        if (!physicalKeyboard) {
            TouchKeys(
                busy = session.busy,
                onTab = { setInput(session.complete(input.text)) },
                onUp = { session.historyUp()?.let(::setInput) },
                onDown = { setInput(session.historyDown()) },
                onInterrupt = { setInput(""); session.interrupt() },
                onClear = { session.clear() },
                stopLabel = strings.interrupt,
                onAny = { runCatching { focus.requestFocus() } },
            )
        }
    }
}

@Composable
private fun TerminalLineText(line: TerminalLine, style: TextStyle) {
    when (line.kind) {
        LineKind.COMMAND -> Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = TermBright)) { append(line.prompt) }
                withStyle(SpanStyle(color = Color(0xFFF9F1A5))) { append(line.text.substringBefore(' ')) }
                if (line.text.contains(' ')) withStyle(SpanStyle(color = TermBright)) { append(" " + line.text.substringAfter(' ')) }
            },
            style = style
        )
        LineKind.INFO -> Text(line.text, style = style.copy(color = TermDim))
        LineKind.ERROR -> Text(line.text, style = style.copy(color = TermError))
        LineKind.OUTPUT -> Text(line.text.ifEmpty { " " }, style = style)
    }
}

@Composable
private fun TouchKeys(
    busy: Boolean,
    onTab: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onInterrupt: () -> Unit,
    onClear: () -> Unit,
    stopLabel: String,
    onAny: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF151515))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TouchKey("Tab", "terminal_key_tab") { onTab(); onAny() }
        TouchKey("↑", "terminal_key_up") { onUp(); onAny() }
        TouchKey("↓", "terminal_key_down") { onDown(); onAny() }
        TouchKey("cls", "terminal_key_cls") { onClear(); onAny() }
        Spacer(Modifier.weight(1f))
        TouchKey(stopLabel, "terminal_key_ctrl_c", highlight = busy) { onInterrupt(); onAny() }
    }
}

@Composable
private fun TouchKey(label: String, tag: String, highlight: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .background(if (highlight) TermAccent.copy(alpha = 0.22f) else KeyBg, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (highlight) TermAccent else TermText, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
    }
}

/** Top bar of the Terminal: Run agent, a menu of the coding agents that start in Termux. */
@Composable
private fun AgentBar(strings: TerminalStrings, enabled: Boolean, onPick: (TermuxAgents.Agent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF151515)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Row(
                Modifier.height(30.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (open) TermAccent.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable(enabled = enabled) { open = true }
                    .padding(horizontal = 10.dp)
                    .testTag("terminal_agents"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Code, null, tint = if (enabled) TermAccent else TermDim, modifier = Modifier.size(16.dp))
                Text(strings.runAgent, color = if (enabled) TermBright else TermDim, fontSize = 12.sp)
                Icon(Icons.Outlined.ExpandMore, null, tint = TermDim, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                shape = RoundedCornerShape(8.dp),
                containerColor = Color(0xFF1F1F1F),
            ) {
                TermuxAgents.Agent.entries.forEach { agent ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(agent.title, color = TermBright, fontSize = 13.sp)
                                Text(strings.agentAbout(agent), color = TermDim, fontSize = 11.sp)
                            }
                        },
                        onClick = { open = false; onPick(agent) },
                        modifier = Modifier.testTag("terminal_agent_${agent.command}"),
                    )
                }
                Text(strings.agentHint, color = TermDim, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
    }
}
