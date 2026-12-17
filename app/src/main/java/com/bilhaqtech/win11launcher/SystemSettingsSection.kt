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
private val Muted = Color(0xFF8FA0B2)

/** Settings window section: Windows lock screen and the Start menu power button. */
@Composable
fun SystemIntegrationSettings() {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var lockEnabled by remember { mutableStateOf(LockScreenPrefs.isEnabled(context)) }
    var overlayGranted by remember { mutableStateOf(LockScreenPrefs.canShowOverOtherApps(context)) }
    var powerEnabled by remember { mutableStateOf(PowerActions.isAccessibilityEnabled(context)) }
    // Permissions are granted in system screens: refresh when the user comes back.
    LaunchedEffect(Unit) {
        while (true) {
            overlayGranted = LockScreenPrefs.canShowOverOtherApps(context)
            powerEnabled = PowerActions.isAccessibilityEnabled(context)
            delay(1000)
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    AppWindowsSettings(powerEnabled)

    Text(strings.lockScreenTitle, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.lockScreenEnable, color = Color.White, fontSize = 12.sp)
                Text(strings.lockScreenHint, color = Muted, fontSize = 10.sp)
            }
            Switch(
                checked = lockEnabled,
                onCheckedChange = { on ->
                    lockEnabled = on
                    LockScreenPrefs.setEnabled(context, on)
                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                modifier = Modifier.testTag("lockscreen_switch")
            )
        }
        if (lockEnabled && !overlayGranted) {
            PermissionRow(strings.overlayHint, strings.allow) { LockScreenPrefs.requestOverlayPermission(context) }
        }
        PermissionRow(strings.previewLockScreen, strings.open) { LockScreenActivity.show(context) }
    }

    var replaceShade by remember { mutableStateOf(ShadeGuard.isEnabled(context)) }
    Text(strings.shadeTitle, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.shadeEnable, color = Color.White, fontSize = 12.sp)
                Text(strings.shadeHint, color = Muted, fontSize = 10.sp)
            }
            Switch(
                checked = replaceShade,
                onCheckedChange = { on -> replaceShade = on; ShadeGuard.setEnabled(context, on) },
                colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                modifier = Modifier.testTag("shade_switch")
            )
        }
        var replaceRecents by remember { mutableStateOf(ShadeGuard.isRecentsReplaced(context)) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.recentsEnable, color = Color.White, fontSize = 12.sp)
                Text(strings.recentsHint, color = Muted, fontSize = 10.sp)
            }
            Switch(
                checked = replaceRecents,
                onCheckedChange = { on -> replaceRecents = on; ShadeGuard.setRecentsReplaced(context, on) },
                colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                modifier = Modifier.testTag("recents_switch")
            )
        }
        if ((replaceShade || replaceRecents) && !powerEnabled) {
            PermissionRow(strings.powerButtonEnable, strings.allow) { PermissionGuide.request(context, SystemAccess.ACCESSIBILITY) }
        }
    }

    Text(strings.powerButtonTitle, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    SettingsCard {
        Text(strings.powerButtonHint, color = Muted, fontSize = 10.sp)
        if (powerEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color(0xFF6CCB5F), modifier = Modifier.size(14.dp))
                Text(strings.enabled, color = Color(0xFF6CCB5F), fontSize = 12.sp)
            }
        } else {
            Text(strings.restrictedSettingsHint, color = Color(0xFF7F8BA3), fontSize = 10.sp)
            PermissionRow(strings.powerButtonEnable, strings.allow) { PermissionGuide.request(context, SystemAccess.ACCESSIBILITY) }
        }
    }
}

@Composable
private fun AppWindowsSettings(titleBarsEnabled: Boolean) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var openInWindows by remember { mutableStateOf(WindowMode.isOpenInWindowsEnabled(context)) }
    var freeform by remember { mutableStateOf(WindowMode.status(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            freeform = WindowMode.status(context)
            delay(1500)
        }
    }

    Text(strings.appWindowsTitle, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.openInWindows, color = Color.White, fontSize = 12.sp)
                Text(strings.openInWindowsHint, color = Muted, fontSize = 10.sp)
            }
            Switch(
                checked = openInWindows,
                onCheckedChange = { on ->
                    openInWindows = on
                    WindowMode.setOpenInWindows(context, on)
                },
                colors = SwitchDefaults.colors(checkedTrackColor = Accent),
                modifier = Modifier.testTag("window_mode_switch")
            )
        }
        StatusLine(strings.freeformStatus, freeform.ready, if (freeform.ready) strings.enabled else strings.notActive)
        if (!freeform.ready || !freeform.forceResizable) {
            Text(strings.freeformSteps, color = Muted, fontSize = 10.sp)
            PermissionRow(strings.freeformStatus, strings.developerOptions) { WindowMode.openDeveloperOptions(context) }
        }
        StatusLine(strings.titleBarsStatus, titleBarsEnabled, if (titleBarsEnabled) strings.enabled else strings.notActive)
        if (!titleBarsEnabled) {
            Text(strings.restrictedSettingsHint, color = Color(0xFF7F8BA3), fontSize = 10.sp)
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
                colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220))
            )
        }
        Text(strings.nightLightStrength, color = Color(0xFF8FA0B2), fontSize = 11.sp)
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
                colors = SwitchDefaults.colors(checkedTrackColor = Appearance.accent, checkedThumbColor = Color(0xFF0B1220))
            )
        }
        Text(strings.accentColor, color = Color(0xFF8FA0B2), fontSize = 11.sp)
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
                    if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF0B1220), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, ok: Boolean, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 11.sp)
        val color = if (ok) Color(0xFF6CCB5F) else Color(0xFFFFB454)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Text(value, color = color, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF131824))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
private fun PermissionRow(text: String, button: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(
            button,
            color = Color(0xFF0B1220),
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
