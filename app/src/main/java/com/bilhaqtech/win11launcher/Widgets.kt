package com.bilhaqtech.win11launcher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.bilhaqtech.win11launcher.browser.findActivity
import java.text.SimpleDateFormat
import java.util.Date

/**
 * The widgets on the board are real Android app widgets, hosted the way any home screen hosts them.
 * The ids the user added are kept in preferences, in board order.
 */
object WidgetBoard {
    private const val HOST_ID = 0x5711
    const val CONFIGURE_REQUEST = 0x5712
    private const val PREFS = "widget_board"
    private const val KEY = "ids"

    private var host: AppWidgetHost? = null

    fun host(context: Context): AppWidgetHost =
        host ?: AppWidgetHost(context.applicationContext, HOST_ID).also { host = it }

    fun load(context: Context): List<Int> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
            .split(',').mapNotNull { it.toIntOrNull() }

    fun save(context: Context, ids: List<Int>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, ids.joinToString(",")).apply()
    }

    /** Waiting for a widget's configuration screen; MainActivity hands the result over. */
    private var pendingConfigure: ((Boolean) -> Unit)? = null

    fun onConfigureResult(ok: Boolean) {
        pendingConfigure?.invoke(ok)
        pendingConfigure = null
    }

    /** Opens the widget's own setup screen when it has one that isn't optional; false when it doesn't. */
    fun configure(activity: Activity?, id: Int, info: AppWidgetProviderInfo, done: (Boolean) -> Unit): Boolean {
        if (info.configure == null || activity == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        ) return false
        pendingConfigure = done
        return runCatching {
            host(activity).startAppWidgetConfigureActivityForResult(activity, id, 0, CONFIGURE_REQUEST, null)
        }.onFailure { pendingConfigure = null }.isSuccess
    }
}

/** The providers the picker offers: every installed widget, grouped by app name, then by name. */
fun widgetProviders(context: Context): List<AppWidgetProviderInfo> {
    val pm = context.packageManager
    return runCatching { AppWidgetManager.getInstance(context).installedProviders }.getOrDefault(emptyList())
        .sortedWith(compareBy({ appLabel(context, it.provider.packageName).lowercase() }, { widgetLabel(it, pm).lowercase() }))
}

/** The widget's name; a provider without one shows its class name. */
private fun widgetLabel(info: AppWidgetProviderInfo, pm: android.content.pm.PackageManager): String =
    runCatching { info.loadLabel(pm) }.getOrNull() ?: info.provider.className.substringAfterLast('.')

private fun appLabel(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

private val BoardBg get() = Color(0xCC1B2133).tone
private val CardBg get() = Color(0xFF242B40).tone

/**
 * The Widgets board (Win+W), sliding in from the left like Windows 11: the date and time, then the
 * app widgets the user added. "+" lists every widget the installed apps offer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetsBoard(onClose: () -> Unit, maxHeight: Dp) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val manager = remember { AppWidgetManager.getInstance(context) }
    val host = remember { WidgetBoard.host(context) }
    val ids = remember {
        // Widgets whose app is gone are dropped
        WidgetBoard.load(context).filter { manager.getAppWidgetInfo(it) != null }.toMutableStateList()
    }
    var picking by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<Int, AppWidgetProviderInfo>?>(null) }

    fun add(id: Int) {
        ids.add(id)
        WidgetBoard.save(context, ids)
    }
    fun remove(id: Int) {
        host.deleteAppWidgetId(id)
        ids.remove(id)
        WidgetBoard.save(context, ids)
    }
    fun setUp(id: Int, info: AppWidgetProviderInfo) {
        val asked = WidgetBoard.configure(context.findActivity(), id, info) { ok -> if (ok) add(id) else host.deleteAppWidgetId(id) }
        if (!asked) add(id)
    }

    // Android asks the user once per app whether this home screen may show its widgets
    val bind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val (id, info) = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (result.resultCode == Activity.RESULT_OK) setUp(id, info) else host.deleteAppWidgetId(id)
    }

    fun pick(info: AppWidgetProviderInfo) {
        picking = false
        val id = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(id, info.provider)) setUp(id, info)
        else {
            pending = id to info
            runCatching {
                bind.launch(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                )
            }.onFailure { pending = null; host.deleteAppWidgetId(id) }
        }
    }

    BoxWithConstraints(
        Modifier
            .testTag("widgets_board")
            .width(760.dp)
            .heightIn(max = maxHeight)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .acrylic(BoardBg)
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
            .pointerInput(Unit) { detectTapGestures { } } // taps inside don't close it
    ) {
        val wide = maxWidth >= 600.dp
        val cardWidth = if (wide) (maxWidth - 48.dp) / 2 else maxWidth - 32.dp
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val now = remember { Date() }
                    Text(
                        SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now),
                        color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light
                    )
                    Text(
                        SimpleDateFormat("EEEE, d MMMM", if (strings === IndonesianStrings) java.util.Locale.forLanguageTag("id") else java.util.Locale.ENGLISH).format(now),
                        color = Color(0xFFB8C0D8).tone, fontSize = 13.sp
                    )
                }
                BoardButton(Icons.Outlined.Add, strings.addWidget, "widgets_add") { picking = true }
                BoardButton(Icons.Outlined.Close, strings.close, "widgets_close", onClose)
            }
            Spacer(Modifier.height(14.dp))
            if (ids.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Widgets, null, tint = Appearance.accent, modifier = Modifier.size(40.dp))
                    Text(strings.widgetsEmpty, color = Color(0xFFB8C0D8).tone, fontSize = 13.sp)
                    Text(
                        strings.addWidget,
                        color = Color.Black,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Appearance.accent)
                            .clickable { picking = true }
                            .testTag("widgets_add_empty")
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            } else {
                FlowRow(
                    Modifier.verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ids.toList().forEach { id ->
                        val info = manager.getAppWidgetInfo(id) ?: return@forEach
                        WidgetCard(id, info, host, cardWidth, onRemove = { remove(id) })
                    }
                }
            }
        }
        if (picking) WidgetPicker(onPick = ::pick, onDismiss = { picking = false })
    }
}

@Composable
private fun BoardButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp)) }
}

@Composable
private fun WidgetCard(id: Int, info: AppWidgetProviderInfo, host: AppWidgetHost, width: Dp, onRemove: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val density = LocalDensity.current
    // A widget asks for a minimum size in pixels; give it at least that, within reason
    val height = with(density) { info.minHeight.toDp() }.coerceIn(110.dp, 420.dp)
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .width(width)
            .clip(RoundedCornerShape(10.dp))
            .background(CardBg)
            .testTag("widget_$id")
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                widgetLabel(info, context.packageManager),
                color = Color(0xFFB8C0D8).tone,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box {
                BoardButton(Icons.Outlined.MoreHoriz, strings.moreOptions, "widget_more_$id") { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(Color(0xFF263048).tone)) {
                    MenuEntry(strings.removeWidget, { menu = false }, icon = Icons.Outlined.Close, tag = "widget_remove_$id", action = onRemove)
                }
            }
        }
        AndroidView(
            factory = { ctx ->
                host.createView(ctx, id, info).apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        updateAppWidgetSize(Bundle(), listOf(SizeF(width.value, height.value)))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(height)
        )
    }
}

/** Every widget the installed apps offer, with the app's name and the widget's icon. */
@Composable
private fun WidgetPicker(onPick: (AppWidgetProviderInfo) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val density = LocalDensity.current
    val providers = remember { widgetProviders(context) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .testTag("widget_picker")
                .width(460.dp)
                .fillMaxHeight(0.85f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF202638).tone)
                .pointerInput(Unit) { detectTapGestures { } } // taps inside don't close it
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strings.addWidget, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                BoardButton(Icons.Outlined.Close, strings.close, "widget_picker_close", onDismiss)
            }
            Spacer(Modifier.height(8.dp))
            if (providers.isEmpty()) {
                Text(strings.noWidgetsInstalled, color = Color(0xFFB8C0D8).tone, fontSize = 13.sp)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(providers, key = { it.provider.flattenToString() }) { info ->
                    val icon: ImageBitmap? = remember(info) {
                        runCatching { info.loadIcon(context, density.density.times(160).toInt())?.toBitmap()?.asImageBitmap() }.getOrNull()
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onPick(info) }
                            .testTag("widget_provider_${info.provider.className}")
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                            if (icon != null) Image(icon, null, Modifier.size(32.dp))
                            else Icon(Icons.Outlined.Widgets, null, tint = Appearance.accent)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(widgetLabel(info, context.packageManager), color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(appLabel(context, info.provider.packageName), color = Color(0xFF9AA3BC).tone, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
