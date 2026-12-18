package com.bilhaqtech.win11launcher

import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import android.provider.Settings
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

private val Accent @Composable get() = Appearance.accent
private val Muted get() = Color(0xFFA9B4C0).tone
internal val SettingsCardColor = Color(0x0FFFFFFF)
internal val SettingsCardBorder = Color(0x14FFFFFF)

/** Polls a value the user changes in a system screen, so it is current when they come back. */
@Composable
internal fun <T> rememberPolled(intervalMs: Long = 1000, read: () -> T): T {
    var value by remember { mutableStateOf(read()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(intervalMs)
            value = read()
        }
    }
    return value
}

/** Personalization > Lock screen: the Windows lock screen and its permissions. */
@Composable
fun LockScreenSettings() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var lockEnabled by remember { mutableStateOf(LockScreenPrefs.isEnabled(context)) }
    val overlayGranted = rememberPolled { LockScreenPrefs.canShowOverOtherApps(context) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    SettingsCard {
        SwitchLine(strings.lockScreenEnable, strings.lockScreenHint, lockEnabled, "lockscreen_switch") { on ->
            lockEnabled = on
            LockScreenPrefs.setEnabled(context, on)
            if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (lockEnabled && !overlayGranted) {
            PermissionRow(strings.overlayHint, strings.allow) { LockScreenPrefs.requestOverlayPermission(context) }
        }
        PermissionRow(strings.previewLockScreen, strings.open) { LockScreenActivity.show(context) }
    }
}

/** System > Multitasking: the Windows panels that stand in for Android's shade and recents. */
@Composable
fun SystemPanelsSettings() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val powerEnabled = rememberPolled { PowerActions.isAccessibilityEnabled(context) }
    var replaceShade by remember { mutableStateOf(ShadeGuard.isEnabled(context)) }
    var replaceRecents by remember { mutableStateOf(ShadeGuard.isRecentsReplaced(context)) }
    SettingsCard {
        SwitchLine(strings.shadeEnable, strings.shadeHint, replaceShade, "shade_switch") { on ->
            replaceShade = on; ShadeGuard.setEnabled(context, on)
        }
        SwitchLine(strings.recentsEnable, strings.recentsHint, replaceRecents, "recents_switch") { on ->
            replaceRecents = on; ShadeGuard.setRecentsReplaced(context, on)
        }
        if ((replaceShade || replaceRecents) && !powerEnabled) {
            PermissionRow(strings.powerButtonEnable, strings.allow) { PermissionGuide.request(context, SystemAccess.ACCESSIBILITY) }
        }
    }
}

/** Accessibility: the service behind the power button, title bars and keyboard shortcuts. */
@Composable
fun PowerServiceSettings() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val powerEnabled = rememberPolled { PowerActions.isAccessibilityEnabled(context) }
    SettingsCard {
        Text(strings.powerButtonHint, color = Muted, fontSize = 11.sp)
        if (powerEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color(0xFF6CCB5F), modifier = Modifier.size(14.dp))
                Text(strings.enabled, color = Color(0xFF6CCB5F), fontSize = 12.sp)
            }
        } else {
            Text(strings.restrictedSettingsHint, color = Color(0xFF7F8BA3).tone, fontSize = 10.sp)
            PermissionRow(strings.powerButtonEnable, strings.allow) { PermissionGuide.request(context, SystemAccess.ACCESSIBILITY) }
        }
    }
}

/** System > Multitasking: Android apps in desktop windows, freeform and title bars. */
@Composable
fun AppWindowsSettings() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var openInWindows by remember { mutableStateOf(WindowMode.isOpenInWindowsEnabled(context)) }
    val freeform = rememberPolled(1500) { WindowMode.status(context) }
    val titleBarsEnabled = rememberPolled { PowerActions.isAccessibilityEnabled(context) }
    SettingsCard {
        SwitchLine(strings.openInWindows, strings.openInWindowsHint, openInWindows, "window_mode_switch") { on ->
            openInWindows = on
            WindowMode.setOpenInWindows(context, on)
        }
        StatusLine(strings.freeformStatus, freeform.ready, if (freeform.ready) strings.enabled else strings.notActive)
        if (!freeform.ready || !freeform.forceResizable) {
            Text(strings.freeformSteps, color = Muted, fontSize = 10.sp)
            PermissionRow(strings.freeformStatus, strings.developerOptions) { WindowMode.openDeveloperOptions(context) }
        }
        StatusLine(strings.titleBarsStatus, titleBarsEnabled, if (titleBarsEnabled) strings.enabled else strings.notActive)
        if (!titleBarsEnabled) {
            Text(strings.restrictedSettingsHint, color = Color(0xFF7F8BA3).tone, fontSize = 10.sp)
            PermissionRow(strings.titleBarsHint, strings.allow) { PermissionGuide.request(context, SystemAccess.ACCESSIBILITY) }
        }
        PermissionRow(strings.testWindow, strings.open) {
            WindowMode.start(context, Intent(Settings.ACTION_SETTINGS), forceWindow = true)
        }
    }
}

/** Settings > Personalization > Night light: on/off, strength, and where it applies. */
@Composable
fun NightLightSettings() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val control = LocalNightLight.current
    val systemWide by NightLight.systemWide.collectAsState()
    SettingsCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LightMode, contentDescription = null, tint = Color(0xFFF0A040), modifier = Modifier.size(18.dp))
            Text(strings.nightLight, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
            Switch(
                checked = control.enabled,
                onCheckedChange = control.onEnabledChange,
                modifier = Modifier.testTag("night_light_switch"),
                colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone)
            )
        }
        Text(strings.nightLightStrength, color = Color(0xFF8FA0B2).tone, fontSize = 11.sp)
        Slider(
            value = control.strength,
            onValueChange = control.onStrengthChange,
            modifier = Modifier.testTag("night_light_strength"),
            colors = SliderDefaults.colors(thumbColor = Color(0xFFF0A040), activeTrackColor = Color(0xFFF0A040))
        )
        if (control.enabled) {
            StatusLine(strings.nightLightCoverage, systemWide, if (systemWide) strings.nightLightWholeScreen else strings.nightLightDesktopOnly)
            if (!systemWide) PermissionRow(strings.nightLightHowTo, strings.allowOverlay) { NightLight.requestOverlayPermission(context) }
        }
    }
}

/** Personalization > Colors: transparency effects and the accent color. */
@Composable
fun AppearanceSettings() {
    val strings = LocalStrings.current
    val appearance = LocalAppearance.current
    SettingsCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.BlurOn, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(18.dp))
            Text(strings.transparencyEffects, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
            Switch(
                checked = appearance.transparency,
                onCheckedChange = { appearance.transparency = it },
                modifier = Modifier.testTag("transparency_switch"),
                colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220).tone)
            )
        }
        Text(strings.accentColor, color = Color(0xFF8FA0B2).tone, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Appearance.accents.forEachIndexed { i, color ->
                val selected = color == Appearance.accent
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(2.dp, if (selected) Color.White else Color.Transparent, CircleShape)
                        .clickable { appearance.accent = color }
                        .testTag("accent_$i"),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF0B1220).tone, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
internal fun SwitchLine(title: String, hint: String?, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp)
            if (hint != null) Text(hint, color = Muted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = Color(0xFF0B1220).tone),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
internal fun StatusLine(label: String, ok: Boolean, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 11.sp)
        val color = if (ok) Color(0xFF6CCB5F) else Color(0xFFFFB454)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Text(value, color = color, fontSize = 11.sp)
        }
    }
}

/** A Windows 11 settings card: a slightly lighter panel with a hairline border. */
@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(SettingsCardColor)
            .border(1.dp, SettingsCardBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
internal fun PermissionRow(text: String, button: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(
            button,
            color = Color(0xFF0B1220).tone,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Appearance.accent)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
