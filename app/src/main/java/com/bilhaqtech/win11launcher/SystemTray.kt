package com.bilhaqtech.win11launcher

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the taskbar's network / sound icons show. */
data class TrayStatus(
    val wifiEnabled: Boolean = false,
    val wifiConnected: Boolean = false,
    /** 0..3 filled arcs, like Windows' signal bars. */
    val wifiLevel: Int = 0,
    val cellularConnected: Boolean = false,
    val volume: Float = 0.5f,
    val muted: Boolean = false,
)

private fun readTrayStatus(context: Context): TrayStatus {
    val app = context.applicationContext
    val connectivity = app.getSystemService(ConnectivityManager::class.java)
    val caps = runCatching { connectivity?.getNetworkCapabilities(connectivity.activeNetwork) }.getOrNull()
    val wifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val level = if (!wifiConnected) 0 else {
        val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) caps.signalStrength else Int.MIN_VALUE
        when {
            rssi == Int.MIN_VALUE -> 3 // unknown: assume good
            rssi >= -60 -> 3
            rssi >= -70 -> 2
            rssi >= -80 -> 1
            else -> 0
        }
    }
    val audio = app.getSystemService(AudioManager::class.java)
    val (volume, muted) = runCatching {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val v = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val mutedStream = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audio.isStreamMute(AudioManager.STREAM_MUSIC)
        v.toFloat() / max to (v == 0 || mutedStream)
    }.getOrDefault(0.5f to false)
    return TrayStatus(
        wifiEnabled = runCatching { app.getSystemService(WifiManager::class.java)?.isWifiEnabled == true }.getOrDefault(false),
        wifiConnected = wifiConnected,
        wifiLevel = level,
        cellularConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
        volume = volume,
        muted = muted,
    )
}

/** Live network / volume state for the tray; refreshes on system broadcasts and every few seconds. */
@Composable
fun rememberTrayStatus(): TrayStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(TrayStatus()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                status = readTrayStatus(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.RSSI_CHANGED_ACTION)
            @Suppress("DEPRECATION") addAction(ConnectivityManager.CONNECTIVITY_ACTION)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    LaunchedEffect(context) {
        while (true) {
            status = withContext(Dispatchers.IO) { readTrayStatus(context) }
            delay(5_000)
        }
    }
    return status
}

/**
 * "Show hidden icons" flyout content: apps used recently on the device.
 * Android does not let launchers see other apps' running tasks, so this uses usage access
 * (the same permission Digital Wellbeing uses), which the user grants once.
 */
object RecentAppsProvider {
    fun hasUsageAccess(context: Context): Boolean = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION") // still the documented way to read usage access
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun requestUsageAccess(context: Context) {
        val specific = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(specific) }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    /** Package names used in the last [windowMs], most recent first, excluding this launcher. */
    fun recentPackages(context: Context, windowMs: Long = 4 * 60 * 60 * 1000L): List<String> {
        if (!hasUsageAccess(context)) return emptyList()
        val usage = context.getSystemService(UsageStatsManager::class.java) ?: return emptyList()
        val now = System.currentTimeMillis()
        val stats = runCatching {
            usage.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - windowMs, now)
        }.getOrNull().orEmpty()
        return stats
            .filter { it.lastTimeUsed >= now - windowMs && it.packageName != context.packageName }
            .groupBy { it.packageName }
            .map { (pkg, list) -> pkg to list.maxOf { it.lastTimeUsed } }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}

/** Loads the hidden-icons list while [active]; re-checks so returning from the permission screen updates it. */
@Composable
fun rememberRecentApps(active: Boolean, installedApps: List<InstalledApp>): Pair<Boolean, List<InstalledApp>> {
    val context = LocalContext.current
    var result by remember { mutableStateOf(RecentAppsProvider.hasUsageAccess(context) to emptyList<InstalledApp>()) }
    LaunchedEffect(active, installedApps) {
        while (active) {
            result = withContext(Dispatchers.IO) {
                val granted = RecentAppsProvider.hasUsageAccess(context)
                val byPackage = installedApps.groupBy { it.packageName }
                val apps = RecentAppsProvider.recentPackages(context)
                    .mapNotNull { byPackage[it]?.firstOrNull() }
                    .take(16)
                granted to apps
            }
            delay(2_000)
        }
    }
    return result
}

val HiddenIconsFlyoutWidth = 232.dp

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun HiddenIconsFlyout(
    hasAccess: Boolean,
    apps: List<InstalledApp>,
    onLaunch: (InstalledApp) -> Unit,
    onAppInfo: (InstalledApp) -> Unit,
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier
            .width(HiddenIconsFlyoutWidth)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xF2242B3D).tone)
            .border(0.5.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
            .clickable(enabled = false) {}
            .padding(10.dp)
            .testTag("hidden_icons_flyout")
    ) {
        Text(strings.runningApps, color = Color(0xFFB8C2D6).tone, fontSize = 11.sp, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
        when {
            !hasAccess -> {
                Text(strings.usageAccessHint, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Appearance.accent)
                        .clickable(onClick = onGrantAccess)
                        .testTag("grant_usage_access")
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) { Text(strings.allow, color = Color(0xFF0B1220).tone, fontSize = 12.sp) }
                Spacer(Modifier.height(6.dp))
                Text(strings.restrictedSettingsHint, color = Color(0xFF8F9AB0).tone, fontSize = 10.sp, lineHeight = 13.sp)
            }
            apps.isEmpty() -> Text(strings.noRunningApps, color = Color(0xFFDCDCE6).tone, fontSize = 12.sp)
            else -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                apps.forEach { app ->
                    Column(
                        modifier = Modifier
                            .width(50.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onAppInfo(app) })
                            .semantics { contentDescription = app.label }
                            .testTag("hidden_app_${app.packageName}")
                            .padding(vertical = 6.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
                    ) {
                        InstalledAppIcon(app, 26.dp)
                        Text(
                            app.label,
                            color = Color.White,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

// ---- Drawn tray glyphs (Segoe Fluent style) ----

private val GlyphColor = Color.White
private val GlyphDim = Color(0x55FFFFFF)

/** Upward chevron of the "Show hidden icons" button. */
@Composable
fun ChevronUpGlyph(size: Dp = 14.dp, color: Color = GlyphColor, pointDown: Boolean = false) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            if (pointDown) {
                moveTo(w * 0.2f, h * 0.38f); lineTo(w * 0.5f, h * 0.66f); lineTo(w * 0.8f, h * 0.38f)
            } else {
                moveTo(w * 0.2f, h * 0.64f); lineTo(w * 0.5f, h * 0.36f); lineTo(w * 0.8f, h * 0.64f)
            }
        }
        drawPath(path, color, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Wi-Fi fan: a dot and three arcs, the filled ones showing signal strength. */
@Composable
fun WifiGlyph(status: TrayStatus, size: Dp = 16.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.5.dp.toPx()
        val center = Offset(w / 2f, h * 0.86f)
        if (!status.wifiConnected && status.cellularConnected) {
            // Mobile data: four rising bars
            val barW = w / 7f
            for (i in 0 until 4) {
                val bh = h * (0.25f + i * 0.2f)
                drawRoundRect(
                    GlyphColor,
                    topLeft = Offset(w * 0.12f + i * barW * 1.5f, h * 0.9f - bh),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(1.dp.toPx())
                )
            }
            return@Canvas
        }
        val radii = listOf(0.30f, 0.55f, 0.80f)
        radii.forEachIndexed { i, r ->
            val rr = h * r * 0.95f
            val on = status.wifiConnected && status.wifiLevel >= i + 1
            drawArc(
                color = if (on) GlyphColor else GlyphDim,
                startAngle = 225f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - rr, center.y - rr),
                size = Size(rr * 2, rr * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        drawCircle(if (status.wifiConnected) GlyphColor else GlyphDim, radius = 1.6.dp.toPx(), center = center)
        if (!status.wifiConnected) {
            // Small "x" = no internet / Wi-Fi off
            val s = w * 0.16f
            val c = Offset(w * 0.82f, h * 0.78f)
            drawLine(GlyphColor, Offset(c.x - s, c.y - s), Offset(c.x + s, c.y + s), stroke, StrokeCap.Round)
            drawLine(GlyphColor, Offset(c.x - s, c.y + s), Offset(c.x + s, c.y - s), stroke, StrokeCap.Round)
        }
    }
}

/** Speaker with 0–3 sound waves, or a cross when muted. */
@Composable
fun SpeakerGlyph(volume: Float, muted: Boolean, size: Dp = 16.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.4.dp.toPx()
        val body = Path().apply {
            moveTo(w * 0.08f, h * 0.38f)
            lineTo(w * 0.26f, h * 0.38f)
            lineTo(w * 0.48f, h * 0.18f)
            lineTo(w * 0.48f, h * 0.82f)
            lineTo(w * 0.26f, h * 0.62f)
            lineTo(w * 0.08f, h * 0.62f)
            close()
        }
        drawPath(body, GlyphColor, style = Stroke(width = stroke, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        if (muted) {
            val c = Offset(w * 0.76f, h * 0.5f)
            val s = w * 0.12f
            drawLine(GlyphColor, Offset(c.x - s, c.y - s), Offset(c.x + s, c.y + s), stroke, StrokeCap.Round)
            drawLine(GlyphColor, Offset(c.x - s, c.y + s), Offset(c.x + s, c.y - s), stroke, StrokeCap.Round)
            return@Canvas
        }
        val waves = when {
            volume <= 0f -> 0
            volume < 0.34f -> 1
            volume < 0.67f -> 2
            else -> 3
        }
        val center = Offset(w * 0.48f, h * 0.5f)
        for (i in 0 until 3) {
            val r = w * (0.16f + i * 0.14f)
            drawArc(
                color = if (i < waves) GlyphColor else Color.Transparent,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

/** Horizontal battery with fill level and a bolt while charging. */
@Composable
fun BatteryGlyph(percent: Int, charging: Boolean, size: Dp = 18.dp) {
    Canvas(Modifier.size(width = size, height = size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.2.dp.toPx()
        val bodyW = w * 0.84f
        val bodyH = h * 0.5f
        val top = (h - bodyH) / 2f
        drawRoundRect(
            GlyphColor,
            topLeft = Offset(stroke / 2, top),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(stroke)
        )
        drawRoundRect(
            GlyphColor,
            topLeft = Offset(bodyW + stroke, top + bodyH * 0.3f),
            size = Size(w * 0.08f, bodyH * 0.4f),
            cornerRadius = CornerRadius(1.dp.toPx())
        )
        val inset = stroke * 2f
        val fillMax = bodyW - inset * 2 + stroke / 2
        val fraction = (percent.coerceIn(0, 100) / 100f)
        val fillColor = when {
            charging -> Color(0xFF6CCB5F)
            percent <= 15 -> Color(0xFFFF6B6B)
            else -> GlyphColor
        }
        if (fraction > 0f) {
            drawRoundRect(
                fillColor,
                topLeft = Offset(inset, top + inset),
                size = Size(fillMax * fraction, bodyH - inset * 2),
                cornerRadius = CornerRadius(1.dp.toPx())
            )
        }
        if (charging) {
            val cx = bodyW / 2f
            val bolt = Path().apply {
                moveTo(cx + w * 0.06f, top - h * 0.02f)
                lineTo(cx - w * 0.12f, h * 0.53f)
                lineTo(cx + w * 0.01f, h * 0.53f)
                lineTo(cx - w * 0.06f, top + bodyH + h * 0.02f)
                lineTo(cx + w * 0.12f, h * 0.47f)
                lineTo(cx - w * 0.01f, h * 0.47f)
                close()
            }
            drawPath(bolt, Color(0xFF1C2233).tone, style = Stroke(stroke * 1.6f))
            drawPath(bolt, GlyphColor)
        }
    }
}
