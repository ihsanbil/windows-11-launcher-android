package com.bilhaqtech.win11launcher

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class AutomationStrings(
    val title: String,
    val hint: String,
    val noRules: String,
    val addRule: String,
    val whenLabel: String,
    val thenLabel: String,
    val addAction: String,
    val save: String,
    val cancel: String,
    val on: String,
    val off: String,
    val time: String,
    val pickApp: String,
    val link: String,
    val needsDnd: String,
    val needsOverlay: String,
    val allow: String,
    val trigger: (TriggerKind, String) -> String,
    val action: (RuleAction, String) -> String,
    val triggerName: (TriggerKind) -> String,
    val actionName: (ActionKind) -> String,
)

private val EnglishAutomation = AutomationStrings(
    title = "Automation",
    hint = "Do things for you when something happens, like Power Automate.",
    noRules = "No rules yet.",
    addRule = "Add rule",
    whenLabel = "When",
    thenLabel = "Then",
    addAction = "Add action",
    save = "Save",
    cancel = "Cancel",
    on = "On",
    off = "Off",
    time = "Time (HH:mm)",
    pickApp = "Choose an app",
    link = "Link",
    needsDnd = "Do not disturb rules need access to Do not disturb.",
    needsOverlay = "To open apps or links while you are in another app, allow \"Display over other apps\".",
    allow = "Allow",
    trigger = { kind, value ->
        when (kind) {
            TriggerKind.CHARGER_ON -> "Charger connected"
            TriggerKind.CHARGER_OFF -> "Charger disconnected"
            TriggerKind.TIME -> "Every day at $value"
            TriggerKind.BATTERY_BELOW -> "Battery below $value%"
            TriggerKind.KEYBOARD_ON -> "Keyboard connected"
            TriggerKind.KEYBOARD_OFF -> "Keyboard disconnected"
            TriggerKind.HEADPHONES_ON -> "Headphones plugged in"
            TriggerKind.HEADPHONES_OFF -> "Headphones unplugged"
        }
    },
    action = { a, label ->
        val onOff = if (a.value == "on") "on" else "off"
        when (a.kind) {
            ActionKind.NIGHT_LIGHT -> "Night light $onOff"
            ActionKind.DO_NOT_DISTURB -> "Do not disturb $onOff"
            ActionKind.VOLUME -> "Volume ${a.value}%"
            ActionKind.OPEN_APP -> "Open $label"
            ActionKind.OPEN_URL -> "Open ${a.value}"
        }
    },
    triggerName = { kind ->
        when (kind) {
            TriggerKind.CHARGER_ON -> "Charger connected"
            TriggerKind.CHARGER_OFF -> "Charger disconnected"
            TriggerKind.TIME -> "Time of day"
            TriggerKind.BATTERY_BELOW -> "Battery low"
            TriggerKind.KEYBOARD_ON -> "Keyboard connected"
            TriggerKind.KEYBOARD_OFF -> "Keyboard disconnected"
            TriggerKind.HEADPHONES_ON -> "Headphones in"
            TriggerKind.HEADPHONES_OFF -> "Headphones out"
        }
    },
    actionName = { kind ->
        when (kind) {
            ActionKind.NIGHT_LIGHT -> "Night light"
            ActionKind.DO_NOT_DISTURB -> "Do not disturb"
            ActionKind.VOLUME -> "Volume"
            ActionKind.OPEN_APP -> "Open app"
            ActionKind.OPEN_URL -> "Open link"
        }
    },
)

private val IndonesianAutomation = AutomationStrings(
    title = "Otomatisasi",
    hint = "Menjalankan sesuatu otomatis saat sesuatu terjadi, seperti Power Automate.",
    noRules = "Belum ada aturan.",
    addRule = "Tambah aturan",
    whenLabel = "Saat",
    thenLabel = "Lalu",
    addAction = "Tambah aksi",
    save = "Simpan",
    cancel = "Batal",
    on = "Nyala",
    off = "Mati",
    time = "Jam (JJ:mm)",
    pickApp = "Pilih aplikasi",
    link = "Tautan",
    needsDnd = "Aturan Jangan Ganggu butuh izin akses Jangan Ganggu.",
    needsOverlay = "Agar bisa membuka aplikasi atau tautan saat Anda di aplikasi lain, izinkan \"Tampilkan di atas aplikasi lain\".",
    allow = "Izinkan",
    trigger = { kind, value ->
        when (kind) {
            TriggerKind.CHARGER_ON -> "Charger dicolok"
            TriggerKind.CHARGER_OFF -> "Charger dicabut"
            TriggerKind.TIME -> "Setiap hari jam $value"
            TriggerKind.BATTERY_BELOW -> "Baterai di bawah $value%"
            TriggerKind.KEYBOARD_ON -> "Keyboard tersambung"
            TriggerKind.KEYBOARD_OFF -> "Keyboard terputus"
            TriggerKind.HEADPHONES_ON -> "Headphone dicolok"
            TriggerKind.HEADPHONES_OFF -> "Headphone dicabut"
        }
    },
    action = { a, label ->
        val onOff = if (a.value == "on") "nyala" else "mati"
        when (a.kind) {
            ActionKind.NIGHT_LIGHT -> "Lampu malam $onOff"
            ActionKind.DO_NOT_DISTURB -> "Jangan Ganggu $onOff"
            ActionKind.VOLUME -> "Volume ${a.value}%"
            ActionKind.OPEN_APP -> "Buka $label"
            ActionKind.OPEN_URL -> "Buka ${a.value}"
        }
    },
    triggerName = { kind ->
        when (kind) {
            TriggerKind.CHARGER_ON -> "Charger dicolok"
            TriggerKind.CHARGER_OFF -> "Charger dicabut"
            TriggerKind.TIME -> "Jam tertentu"
            TriggerKind.BATTERY_BELOW -> "Baterai lemah"
            TriggerKind.KEYBOARD_ON -> "Keyboard tersambung"
            TriggerKind.KEYBOARD_OFF -> "Keyboard terputus"
            TriggerKind.HEADPHONES_ON -> "Headphone dicolok"
            TriggerKind.HEADPHONES_OFF -> "Headphone dicabut"
        }
    },
    actionName = { kind ->
        when (kind) {
            ActionKind.NIGHT_LIGHT -> "Lampu malam"
            ActionKind.DO_NOT_DISTURB -> "Jangan Ganggu"
            ActionKind.VOLUME -> "Volume"
            ActionKind.OPEN_APP -> "Buka aplikasi"
            ActionKind.OPEN_URL -> "Buka tautan"
        }
    },
)

fun automationStringsFor(language: AppLanguage) =
    if (language == AppLanguage.INDONESIAN) IndonesianAutomation else EnglishAutomation

private val Card get() = Color(0xFF131824).tone
private val Muted get() = Color(0xFF8FA0B2).tone
private val TIME_PATTERN = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

/** Settings > Automation: the rules, each with a switch, and a way to add more. */
@Composable
fun AutomationSettings(language: AppLanguage) {
    val s = automationStringsFor(language)
    val context = LocalContext.current
    val rules by Automation.rules.collectAsState()
    val apps = rememberInstalledApps()
    val appLabel = { key: String -> apps.firstOrNull { it.key == key }?.label ?: key.substringBefore('/') }
    var editing by remember { mutableStateOf(false) }

    Text(s.title, color = Appearance.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Text(s.hint, color = Muted, fontSize = 11.sp)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Card).padding(12.dp).testTag("automation_rules"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (rules.isEmpty()) Text(s.noRules, color = Muted, fontSize = 12.sp)
        rules.forEachIndexed { i, rule ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("rule_$i")) {
                Icon(Icons.Outlined.AutoMode, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(18.dp))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("${s.whenLabel}: ${s.trigger(rule.trigger, rule.triggerValue)}", color = Color.White, fontSize = 12.sp)
                    Text(
                        "${s.thenLabel}: " + rule.actions.joinToString(", ") { s.action(it, appLabel(it.value)) },
                        color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { on -> Automation.save(context, rules.map { if (it.id == rule.id) it.copy(enabled = on) else it }) },
                    modifier = Modifier.testTag("rule_switch_$i"),
                    colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone),
                )
                IconButton(onClick = { Automation.save(context, rules - rule) }, modifier = Modifier.testTag("rule_delete_$i")) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                }
            }
        }
        val needsDnd = rules.any { r -> r.actions.any { it.kind == ActionKind.DO_NOT_DISTURB } } &&
            !context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        if (needsDnd) PermissionHint(s.needsDnd, s.allow) {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        val needsOverlay = rules.any { r -> r.actions.any { it.kind == ActionKind.OPEN_APP || it.kind == ActionKind.OPEN_URL } } &&
            !NightLight.canDrawOverlays(context)
        if (needsOverlay) PermissionHint(s.needsOverlay, s.allow) { NightLight.requestOverlayPermission(context) }
        Row(
            Modifier.clip(RoundedCornerShape(4.dp)).clickable { editing = true }.testTag("automation_add").padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(16.dp))
            Text(s.addRule, color = Appearance.accent, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
        }
    }
    if (editing) RuleEditor(s, apps, onDismiss = { editing = false }) { rule ->
        Automation.save(context, rules + rule)
        editing = false
    }
}

@Composable
private fun PermissionHint(text: String, allow: String, onAllow: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Color(0xFFFFB454), fontSize = 11.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAllow) { Text(allow, color = Appearance.accent, fontSize = 12.sp) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleEditor(
    s: AutomationStrings,
    apps: List<InstalledApp>,
    onDismiss: () -> Unit,
    onSave: (AutomationRule) -> Unit,
) {
    var trigger by remember { mutableStateOf(TriggerKind.CHARGER_ON) }
    var time by remember { mutableStateOf("22:00") }
    var battery by remember { mutableStateOf(20f) }
    val actions = remember { mutableStateListOf<RuleAction>() }
    var adding by remember { mutableStateOf<ActionKind?>(null) }
    var url by remember { mutableStateOf("") }
    var volume by remember { mutableStateOf(50f) }
    val triggerValue = when (trigger) {
        TriggerKind.TIME -> time
        TriggerKind.BATTERY_BELOW -> battery.toInt().toString()
        else -> ""
    }
    val valid = actions.isNotEmpty() && (trigger != TriggerKind.TIME || TIME_PATTERN.matches(time))
    val appLabel = { key: String -> apps.firstOrNull { it.key == key }?.label ?: key }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1F2638).tone,
        modifier = Modifier.testTag("rule_editor"),
        title = { Text(s.addRule, color = Color.White, fontSize = 16.sp) },
        confirmButton = {
            TextButton(
                onClick = { onSave(AutomationRule(trigger = trigger, triggerValue = triggerValue, actions = actions.toList())) },
                enabled = valid,
                modifier = Modifier.testTag("rule_save"),
            ) { Text(s.save, color = if (valid) Appearance.accent else Muted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel, color = Muted) } },
        text = {
            Column(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.whenLabel, color = Muted, fontSize = 11.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TriggerKind.entries.forEach { kind ->
                        Chip(s.triggerName(kind), kind == trigger, "trigger_${kind.name}") { trigger = kind }
                    }
                }
                when (trigger) {
                    TriggerKind.TIME -> OutlinedTextField(
                        value = time,
                        onValueChange = { time = it.take(5) },
                        label = { Text(s.time) },
                        singleLine = true,
                        isError = !TIME_PATTERN.matches(time),
                        colors = fieldColors(),
                        modifier = Modifier.testTag("rule_time"),
                    )
                    TriggerKind.BATTERY_BELOW -> {
                        Text(s.trigger(trigger, battery.toInt().toString()), color = Color.White, fontSize = 12.sp)
                        Slider(battery, { battery = it }, valueRange = 5f..50f, steps = 8, colors = sliderColors())
                    }
                    else -> Unit
                }

                Text(s.thenLabel, color = Muted, fontSize = 11.sp)
                actions.forEachIndexed { i, a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.action(a, appLabel(a.value)), color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { actions.removeAt(i) }) {
                            Icon(Icons.Outlined.Close, contentDescription = null, tint = Muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionKind.entries.forEach { kind ->
                        Chip(s.actionName(kind), kind == adding, "action_${kind.name}") { adding = kind }
                    }
                }
                val add = { a: RuleAction -> actions.add(a); adding = null }
                when (adding) {
                    ActionKind.NIGHT_LIGHT, ActionKind.DO_NOT_DISTURB -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val kind = adding!!
                        Chip(s.on, false, "action_on") { add(RuleAction(kind, "on")) }
                        Chip(s.off, false, "action_off") { add(RuleAction(kind, "off")) }
                    }
                    ActionKind.VOLUME -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Slider(volume, { volume = it }, valueRange = 0f..100f, steps = 9, colors = sliderColors(), modifier = Modifier.weight(1f))
                        Chip("${volume.toInt()}%", false, "action_volume_add") { add(RuleAction(ActionKind.VOLUME, volume.toInt().toString())) }
                    }
                    ActionKind.OPEN_URL -> Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text(s.link) },
                            singleLine = true,
                            colors = fieldColors(),
                            modifier = Modifier.weight(1f).testTag("action_url"),
                        )
                        TextButton(
                            onClick = {
                                val link = url.trim()
                                add(RuleAction(ActionKind.OPEN_URL, if (link.contains("://")) link else "https://$link"))
                                url = ""
                            },
                            enabled = url.isNotBlank(),
                            modifier = Modifier.testTag("action_url_add"),
                        ) { Text(s.addAction, color = Appearance.accent) }
                    }
                    ActionKind.OPEN_APP -> LazyColumn(Modifier.heightIn(max = 160.dp).testTag("action_apps")) {
                        items(apps, key = { it.key }) { app ->
                            Row(
                                Modifier.fillMaxWidth().clickable { add(RuleAction(ActionKind.OPEN_APP, app.key)) }.padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                InstalledAppIcon(app, 20.dp)
                                Text(app.label, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                    null -> Unit
                }
            }
        },
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color(0xFF0B1220).tone else Color.White,
        fontSize = 11.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (selected) Appearance.accent else Color(0x22FFFFFF))
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Appearance.accent,
    focusedLabelColor = Appearance.accent,
    unfocusedLabelColor = Muted,
)

@Composable
private fun sliderColors() = SliderDefaults.colors(thumbColor = Appearance.accent, activeTrackColor = Appearance.accent)
