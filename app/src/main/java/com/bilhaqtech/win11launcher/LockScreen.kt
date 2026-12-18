package com.bilhaqtech.win11launcher

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// Settings
// ---------------------------------------------------------------------------------------------

object LockScreenPrefs {
    private const val PREFS = "win11_lockscreen"
    private const val KEY_ENABLED = "enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) LockScreenService.start(context) else LockScreenService.stop(context)
    }

    /** Android only lets a background service open the lock screen if "Display over other apps" is allowed. */
    fun canShowOverOtherApps(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun requestOverlayPermission(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Lock screen activity
// ---------------------------------------------------------------------------------------------

/**
 * Windows 11 style lock screen shown above Android's keyguard. "Sign in" asks Android to dismiss the
 * keyguard, so a PIN / fingerprint set on the device is still required: this never weakens security.
 */
class LockScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        DesktopStyle.load(this)
        val saved = DesktopStore(this).load()
        val strings = stringsFor(saved?.language ?: AppLanguage.fromSystem())
        val wallpaper = saved?.wallpaperTheme ?: WallpaperTheme.BLOOM_DARK
        setContent {
            CompositionLocalProvider(LocalStrings provides strings) {
                WindowsLockScreen(
                    wallpaper = wallpaper,
                    userName = UserProfile.name(this@LockScreenActivity).value ?: strings.user,
                    onSignIn = ::unlock,
                    pinSignIn = keyguardSecure() && KeyguardPin.canRelay,
                    onPin = { pin -> KeyguardPin.submit(pin); unlock() }
                )
            }
        }
    }

    private fun keyguardSecure(): Boolean =
        getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    private fun unlock() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard != null && keyguard.isKeyguardLocked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = closeLockScreen()
            })
        } else {
            closeLockScreen()
        }
    }

    private fun closeLockScreen() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    companion object {
        fun show(context: Context) {
            runCatching {
                context.startActivity(
                    Intent(context, LockScreenActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                )
            }
        }
    }
}

private enum class LockStage { CLOCK, SIGN_IN }

@Composable
fun WindowsLockScreen(
    wallpaper: WallpaperTheme,
    userName: String,
    onSignIn: () -> Unit,
    pinSignIn: Boolean = false,
    onPin: (String) -> Unit = {},
) {
    val strings = LocalStrings.current
    var stage by remember { mutableStateOf(LockStage.CLOCK) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(5_000)
        }
    }
    BackHandler { stage = LockStage.CLOCK } // back never leaves the lock screen
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(wallpaper) {
        // The lock screen has its own activity; it may open before the launcher has loaded the picture
        if (wallpaper == WallpaperTheme.SPOTLIGHT && Spotlight.image.value == null) {
            Spotlight.load(context, context.resources.displayMetrics.let { maxOf(it.widthPixels, it.heightPixels) })
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black).testTag("lock_screen")) {
        DesktopWallpaper(theme = wallpaper)
        if (DesktopStyle.mac) {
            MacLockScreen(userName, onSignIn, pinSignIn, onPin)
            return@Box
        }
        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "lockStage"
        ) { current ->
            when (current) {
                LockStage.CLOCK -> LockClock(now, onDismiss = { stage = LockStage.SIGN_IN })
                LockStage.SIGN_IN -> SignIn(userName, strings.signIn, onSignIn, pinSignIn, onPin)
            }
        }
    }
}

@Composable
private fun LockClock(now: Date, onDismiss: () -> Unit) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    val locale = if (LocalStrings.current === IndonesianStrings) Locale.Builder().setLanguage("in").setRegion("ID").build() else Locale.getDefault()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (offsetY.value < -size.height * 0.15f) onDismiss() else offsetY.animateTo(0f)
                        }
                    }
                ) { change, dy ->
                    change.consume()
                    scope.launch { offsetY.snapTo((offsetY.value + dy).coerceAtMost(0f)) }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 96.dp)
                .offset { IntOffset(0, offsetY.value.roundToInt()) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(now),
                color = Color.White,
                fontSize = 96.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                SimpleDateFormat("EEEE, d MMMM", locale).format(now),
                color = Color.White,
                fontSize = 22.sp
            )
        }
        Text(
            strings.lockHint,
            color = Color(0xCCFFFFFF),
            fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp)
        )
        val percent = rememberBatteryPercent()
        Row(
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BatteryGlyph(percent, charging = false)
            Text("$percent%", color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable
private fun SignIn(userName: String, signInLabel: String, onSignIn: () -> Unit, pinSignIn: Boolean, onPin: (String) -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0x66000000))) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(160.dp).clip(CircleShape).background(Color(0xFF3A6EA5)),
                contentAlignment = Alignment.Center
            ) {
                Text(userName.take(1).uppercase(), color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light)
            }
            Text(userName, color = Color.White, fontSize = 28.sp)
            Spacer(Modifier.height(8.dp))
            if (pinSignIn) {
                PinBox(onPin)
                val options = if (LocalStrings.current === IndonesianStrings) "Opsi masuk" else "Sign-in options"
                Text(
                    options,
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onSignIn)
                        .padding(horizontal = 10.dp, vertical = 6.dp).testTag("lock_sign_in_options")
                )
                return@Column
            }
            Text(
                signInLabel,
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier
                    .width(220.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x55FFFFFF))
                    .clickable(onClick = onSignIn)
                    .padding(vertical = 10.dp)
                    .testTag("lock_sign_in"),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** Windows' PIN box: dots, and an arrow (or Enter) to sign in. */
@Composable
internal fun PinBox(onPin: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val submit = { if (pin.isNotEmpty()) { onPin(pin); pin = "" } }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Row(
        modifier = Modifier.width(260.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x66000000))
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(4.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
            if (pin.isEmpty()) Text("PIN", color = Color(0xB3FFFFFF), fontSize = 15.sp)
            BasicTextField(
                value = pin,
                onValueChange = { pin = it.filterNot(Char::isWhitespace) },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Color.White),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("lock_pin_field")
            )
        }
        Box(
            Modifier.size(40.dp).clickable { submit() }.testTag("lock_pin_submit"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
    // A number pad on the screen: the PIN never depends on the keyboard app showing up
    PinPad(onDigit = { pin += it }, onBackspace = { pin = pin.dropLast(1) })
    }
}

@Composable
private fun PinPad(onDigit: (Char) -> Unit, onBackspace: () -> Unit) {
    val rows = listOf("123", "456", "789", "<0")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.size(72.dp, 48.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x33FFFFFF))
                            .clickable { if (key == '<') onBackspace() else onDigit(key) }
                            .testTag("lock_pin_key_$key"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (key == '<') {
                            Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text(key.toString(), color = Color.White, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun rememberBatteryPercent(): Int {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember {
        val bm = context.getSystemService(BatteryManager::class.java)
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 100
    }
}

// ---------------------------------------------------------------------------------------------
// Background service: shows the lock screen whenever the screen turns off
// ---------------------------------------------------------------------------------------------

/**
 * Keeps a small foreground notification so Android does not kill it (Tecno HiOS is aggressive),
 * and prepares the Windows lock screen when the screen turns off, so it is ready on wake-up.
 */
class LockScreenService : Service() {

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) showLockScreen()
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        ContextCompat.registerReceiver(
            this, screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!LockScreenPrefs.isEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showLockScreen() {
        if (LockScreenPrefs.canShowOverOtherApps(this)) {
            LockScreenActivity.show(this)
        } else {
            // Without overlay permission, a full-screen notification is the allowed way to open it.
            val pi = PendingIntent.getActivity(
                this, 2, Intent(this, LockScreenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(this, ensureChannel(CHANNEL_LOCK, NotificationManagerCompat.IMPORTANCE_HIGH))
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(getString(R.string.app_name))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setFullScreenIntent(pi, true)
                .setAutoCancel(true)
                .setTimeoutAfter(10_000)
                .build()
            runCatching { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_LOCK, notification) }
        }
    }

    @SuppressLint("InlinedApi")
    private fun startForegroundCompat() {
        val strings = stringsFor(DesktopStore(this).load()?.language ?: AppLanguage.fromSystem())
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, ensureChannel(CHANNEL_SERVICE, NotificationManagerCompat.IMPORTANCE_MIN))
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(strings.lockScreenServiceTitle)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_SERVICE, notification, type)
    }

    private fun ensureChannel(id: String, importance: Int): String {
        NotificationManagerCompat.from(this).createNotificationChannel(
            NotificationChannelCompat.Builder(id, importance)
                .setName(getString(R.string.app_name))
                .setShowBadge(false)
                .setSound(null, null)
                .build()
        )
        return id
    }

    companion object {
        private const val CHANNEL_SERVICE = "lockscreen_service"
        private const val CHANNEL_LOCK = "lockscreen_show"
        private const val NOTIFICATION_SERVICE = 41
        private const val NOTIFICATION_LOCK = 42

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, LockScreenService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockScreenService::class.java))
        }
    }
}

/** Restarts the lock screen service after a reboot or app update, if the user enabled it. */
class LockScreenBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (LockScreenPrefs.isEnabled(context)) LockScreenService.start(context)
    }
}

// ---------------------------------------------------------------------------------------------
// Power actions (Lock, Restart, Shut down) through an accessibility service the user enables
// ---------------------------------------------------------------------------------------------

/**
 * Android only lets an accessibility service lock the screen or open the power menu. This service
 * reads no screen content and receives no events; it exists solely for the Start menu power button.
 */
/**
 * Accessibility service behind the Windows features that need to see or act outside the launcher:
 * the Windows 11 title bar on every app window, and Start menu lock / power actions.
 */
class WinPowerService : AccessibilityService() {
    lateinit var captions: WindowCaptionController
        private set

    override fun onServiceConnected() {
        ShizukuShell.init(this)
        DesktopStyle.load(this)
        captions = WindowCaptionController(this)
        instance = this
        captions.onWindowsChanged()
        NightLight.onServiceConnected(this)
        // Earlier versions could leave the on-screen keyboard switched off for every app, and Android
        // keeps that setting: always hand the keyboard back to Android
        runCatching { softKeyboardController.showMode = SHOW_MODE_AUTO }
    }


    override fun onUnbind(intent: Intent?): Boolean {
        if (::captions.isInitialized) captions.destroy()
        instance = null
        NightLight.onServiceGone()
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        when (event?.eventType) {
            AccessibilityEvent.TYPE_WINDOWS_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (::captions.isInitialized) captions.onWindowsChanged()
                ShadeGuard.onEvent(this, event)
            }
        }
    }

    private val shortcuts = ShortcutDetector()

    /** Windows shortcuts from a hardware keyboard, wherever the user is (needs key filtering on). */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val result = shortcuts.onKey(event)
        result.shortcut?.let { Shortcuts.run(this, it) }
        return result.consume
    }

    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        var instance: WinPowerService? = null
            private set
    }
}

object PowerActions {
    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(context, WinPowerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Turns the screen off and locks the device. Returns false if the accessibility service is off. */
    fun lockDevice(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            WinPowerService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) == true

    /**
     * Screen off like the power key, through Shizuku: the fingerprint keeps working and Android asks
     * for the PIN only when its own lock timer says so. False when Shizuku is off.
     */
    fun sleep(): Boolean {
        if (!ShizukuShell.isReady) return false
        ShizukuShell.launch("input keyevent ${android.view.KeyEvent.KEYCODE_SLEEP}")
        return true
    }

    /** Restarts or shuts down at once through Shizuku, as Windows does. False when Shizuku is off. */
    fun reboot(shutDown: Boolean): Boolean {
        if (!ShizukuShell.isReady) return false
        ShizukuShell.launch(if (shutDown) "svc power shutdown" else "svc power reboot")
        return true
    }

    /** Opens Android's power menu (Power off / Restart). Returns false if the service is off. */
    fun openPowerMenu(): Boolean {
        ShadeGuard.onPowerMenuOpened()
        return WinPowerService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG) == true
    }
}
