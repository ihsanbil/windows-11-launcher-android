package com.bilhaqtech.win11launcher

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** One copied text; pinned ones survive "Clear all" and restarts. */
data class ClipEntry(val text: String, val time: Long, val pinned: Boolean = false)

/**
 * Clipboard history (Win+V). Android lets only the app in front read the clipboard, so the history
 * records what is copied on the desktop, and what was copied in another app when the desktop comes
 * back. Clips Android marks as sensitive (passwords) are never kept. Only pinned clips are saved.
 */
object ClipboardHistory {
    const val MAX = 25
    private const val PREFS = "clipboard_history"

    private val _entries = MutableStateFlow<List<ClipEntry>>(emptyList())
    val entries: StateFlow<List<ClipEntry>> = _entries.asStateFlow()
    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _enabled.value = prefs.getBoolean("enabled", true)
        val pinned = runCatching {
            val array = JSONArray(prefs.getString("pinned", "[]"))
            (0 until array.length()).map { ClipEntry(array.getString(it), 0L, pinned = true) }
        }.getOrDefault(emptyList())
        _entries.value = pinned
    }

    private fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", _enabled.value)
            .putString("pinned", JSONArray(_entries.value.filter { it.pinned }.map { it.text }).toString())
            .apply()
    }

    /** Adds [text] at the top; copying it again moves it up. Unpinned clips beyond [MAX] drop off. */
    fun add(text: String, now: Long = System.currentTimeMillis()) {
        if (!_enabled.value || text.isBlank()) return
        val old = _entries.value
        val pinned = old.firstOrNull { it.text == text }?.pinned ?: false
        val rest = old.filter { it.text != text }
        var unpinned = 0
        val kept = rest.filter { it.pinned || unpinned++ < MAX - 1 }
        _entries.value = listOf(ClipEntry(text, now, pinned)) + kept
    }

    /** Reads what is on the clipboard now (the desktop must be in front). */
    fun capture(context: Context) {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = runCatching { cm.primaryClip }.getOrNull() ?: return
        if (isSensitive(clip.description)) return
        val text = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).text?.toString() }.joinToString("\n")
        add(text)
    }

    private fun isSensitive(description: ClipDescription?): Boolean {
        val extras = description?.extras ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE)
        else extras.getBoolean("android.content.extra.IS_SENSITIVE")
    }

    fun togglePin(context: Context, entry: ClipEntry) {
        _entries.value = _entries.value.map { if (it.text == entry.text) it.copy(pinned = !it.pinned) else it }
        save(context)
    }

    fun delete(context: Context, entry: ClipEntry) {
        _entries.value = _entries.value.filter { it.text != entry.text }
        if (entry.pinned) save(context)
    }

    /** Like Windows: everything except the pinned clips. */
    fun clear() {
        _entries.value = _entries.value.filter { it.pinned }
    }

    fun setEnabled(context: Context, on: Boolean) {
        _enabled.value = on
        if (!on) clear()
        save(context)
    }

    /** Puts [entry] back on the clipboard, ready to paste. */
    fun use(context: Context, entry: ClipEntry) {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        cm.setPrimaryClip(ClipData.newPlainText("text", entry.text))
    }
}

/** The Win+V panel: newest clip first; tap one to copy it again, pin or delete it beside it. */
@Composable
fun ClipboardPanel(maxHeight: Dp, onClose: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val entries by ClipboardHistory.entries.collectAsState()
    val enabled by ClipboardHistory.enabled.collectAsState()
    Column(
        Modifier
            .testTag("clipboard_panel")
            .width(360.dp)
            .heightIn(max = maxHeight.coerceAtMost(520.dp))
            .clip(RoundedCornerShape(10.dp))
            .acrylic(Color(0xC8202638).tone)
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ContentPaste, null, tint = Appearance.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.clipboard, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (enabled && entries.any { !it.pinned }) {
                Text(
                    strings.clearAll,
                    color = Appearance.accent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { ClipboardHistory.clear() }
                        .testTag("clipboard_clear")
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { ClipboardHistory.setEnabled(context, it) },
                modifier = Modifier.testTag("clipboard_enabled"),
                colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent)
            )
        }
        Spacer(Modifier.height(10.dp))
        when {
            !enabled -> Hint(strings.clipboardOff)
            entries.isEmpty() -> Hint(strings.clipboardEmpty)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(entries, key = { it.text }) { entry ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF2A3148).tone)
                            .clickable {
                                ClipboardHistory.use(context, entry)
                                Toast.makeText(context, strings.clipCopied, Toast.LENGTH_SHORT).show()
                                onClose()
                            }
                            .testTag("clip_${entries.indexOf(entry)}")
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            entry.text,
                            color = Color.White,
                            fontSize = 13.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                        )
                        val index = entries.indexOf(entry)
                        ClipAction(
                            if (entry.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            if (entry.pinned) strings.unpin else strings.pin,
                            "clip_pin_$index"
                        ) { ClipboardHistory.togglePin(context, entry) }
                        ClipAction(Icons.Outlined.Delete, strings.delete, "clip_delete_$index") { ClipboardHistory.delete(context, entry) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = Color(0xFFB8C0D8).tone, fontSize = 13.sp, modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp))
}

@Composable
private fun ClipAction(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = label, tint = Color(0xFFDCDCE6).tone, modifier = Modifier.size(16.dp)) }
}
