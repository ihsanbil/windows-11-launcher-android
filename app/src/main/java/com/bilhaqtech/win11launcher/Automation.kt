package com.bilhaqtech.win11launcher

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** What starts a rule. [TIME] takes "HH:mm", [BATTERY_BELOW] a percentage. */
enum class TriggerKind { CHARGER_ON, CHARGER_OFF, TIME, BATTERY_BELOW, KEYBOARD_ON, KEYBOARD_OFF, HEADPHONES_ON, HEADPHONES_OFF }

/** What a rule does. On/off actions take "on" or "off"; [VOLUME] 0-100; [OPEN_APP] "package/activity"; [OPEN_URL] a link. */
enum class ActionKind { NIGHT_LIGHT, DO_NOT_DISTURB, VOLUME, OPEN_APP, OPEN_URL }

data class RuleAction(val kind: ActionKind, val value: String)

data class AutomationRule(
    val id: String = UUID.randomUUID().toString(),
    val trigger: TriggerKind,
    val triggerValue: String = "",
    val actions: List<RuleAction>,
    val enabled: Boolean = true,
)

/**
 * Power Automate for the desktop: "when this happens, do that". Rules run while the launcher's process
 * is alive, which as the home app is nearly always. Launcher settings (night light) are handed to the
 * desktop through [nightLight]; system ones are changed here.
 */
object Automation {
    private const val PREFS = "automation"
    private const val KEY = "rules"

    private val _rules = MutableStateFlow<List<AutomationRule>>(emptyList())
    val rules: StateFlow<List<AutomationRule>> = _rules

    /**
     * Night light on/off asked by a rule, waiting for the desktop to apply it (also if it opens later).
     * The desktop calls [nightLightApplied] so a later restart does not apply it again.
     */
    private val _nightLight = MutableStateFlow<Boolean?>(null)
    val nightLight: StateFlow<Boolean?> = _nightLight

    fun nightLightApplied() {
        _nightLight.value = null
    }

    private var started = false
    private var lastBattery = -1
    private val firedToday = mutableMapOf<String, String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun load(context: Context) {
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        _rules.value = runCatching { parse(text) }.getOrDefault(emptyList())
    }

    fun save(context: Context, rules: List<AutomationRule>) {
        _rules.value = rules
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, toJson(rules)).apply()
    }

    fun toJson(rules: List<AutomationRule>): String = JSONArray().also { a ->
        rules.forEach { r ->
            a.put(
                JSONObject().put("id", r.id).put("trigger", r.trigger.name).put("value", r.triggerValue)
                    .put("enabled", r.enabled)
                    .put("actions", JSONArray().also { acts ->
                        r.actions.forEach { acts.put(JSONObject().put("kind", it.kind.name).put("value", it.value)) }
                    })
            )
        }
    }.toString()

    fun parse(text: String): List<AutomationRule> {
        val a = JSONArray(text)
        return (0 until a.length()).mapNotNull { i ->
            runCatching {
                val o = a.getJSONObject(i)
                val acts = o.getJSONArray("actions")
                AutomationRule(
                    id = o.getString("id"),
                    trigger = TriggerKind.valueOf(o.getString("trigger")),
                    triggerValue = o.optString("value"),
                    enabled = o.optBoolean("enabled", true),
                    actions = (0 until acts.length()).mapNotNull { j ->
                        runCatching {
                            val act = acts.getJSONObject(j)
                            RuleAction(ActionKind.valueOf(act.getString("kind")), act.optString("value"))
                        }.getOrNull()
                    },
                )
            }.getOrNull()
        }
    }

    /** Starts listening for triggers once per process. */
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        load(app)
        FocusAssist.load(app)
        ThemeSchedule.load(app)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_POWER_CONNECTED -> fire(app, TriggerKind.CHARGER_ON)
                    Intent.ACTION_POWER_DISCONNECTED -> fire(app, TriggerKind.CHARGER_OFF)
                    Intent.ACTION_TIME_TICK -> {
                        onMinute(app, Date())
                        ThemeSchedule.tick()
                        Store.checkIfDue(app)
                    }
                    Intent.ACTION_HEADSET_PLUG -> if (!isInitialStickyBroadcast) {
                        fire(app, if (intent.getIntExtra("state", 0) == 1) TriggerKind.HEADPHONES_ON else TriggerKind.HEADPHONES_OFF)
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                        if (level >= 0) onBattery(app, level * 100 / scale)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        scope.launch {
            HardwareKeyboardGuard.connected.drop(1).distinctUntilChanged().collect { on ->
                fire(app, if (on) TriggerKind.KEYBOARD_ON else TriggerKind.KEYBOARD_OFF)
            }
        }
    }

    /** Time rules fire once a day, at their minute. */
    fun onMinute(context: Context, now: Date) {
        val time = SimpleDateFormat("HH:mm", Locale.US).format(now)
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
        matching(TriggerKind.TIME).filter { it.triggerValue == time && firedToday[it.id] != day }.forEach {
            firedToday[it.id] = day
            run(context, it)
        }
    }

    /** "Battery below" fires when the level crosses the line going down, not again until it went above. */
    fun onBattery(context: Context, percent: Int) {
        val previous = lastBattery
        lastBattery = percent
        if (previous < 0) return
        matching(TriggerKind.BATTERY_BELOW).forEach { rule ->
            val line = rule.triggerValue.toIntOrNull() ?: return@forEach
            if (percent < line && previous >= line) run(context, rule)
        }
    }

    fun fire(context: Context, trigger: TriggerKind) = matching(trigger).forEach { run(context, it) }

    private fun matching(trigger: TriggerKind) = _rules.value.filter { it.enabled && it.trigger == trigger }

    private fun run(context: Context, rule: AutomationRule) = rule.actions.forEach { runCatching { perform(context, it) } }

    private fun perform(context: Context, action: RuleAction) {
        val on = action.value == "on"
        when (action.kind) {
            ActionKind.NIGHT_LIGHT -> _nightLight.value = on
            ActionKind.DO_NOT_DISTURB -> {
                val nm = context.getSystemService(NotificationManager::class.java)
                if (nm.isNotificationPolicyAccessGranted) {
                    nm.setInterruptionFilter(
                        if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
                    )
                }
            }
            ActionKind.VOLUME -> {
                val audio = context.getSystemService(AudioManager::class.java)
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val percent = action.value.toIntOrNull()?.coerceIn(0, 100) ?: return
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, max * percent / 100, 0)
            }
            // Starting an app while the launcher is in the background needs "Display over other apps"
            ActionKind.OPEN_APP -> ComponentName.unflattenFromString(action.value)?.let { component ->
                WindowMode.start(
                    context,
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component)
                        .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                )
            }
            ActionKind.OPEN_URL -> context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(action.value))
                    .setClass(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
