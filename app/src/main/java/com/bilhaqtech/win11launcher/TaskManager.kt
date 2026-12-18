package com.bilhaqtech.win11launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Debug
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** Windows keeps this name in every language it ships in Indonesia; so does the desktop. */
const val TASK_MANAGER_TITLE = "Task Manager"

// --- Readings: cheap reads of what Android lets an ordinary app see ---

internal data class MemoryState(val totalBytes: Long, val availableBytes: Long, val lowMemory: Boolean) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0)
    val usedFraction: Float get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes else 0f
}

internal fun readMemory(context: Context): MemoryState {
    val info = ActivityManager.MemoryInfo()
    runCatching { (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info) }
    // Some vendor builds report 0 here: /proc/meminfo is always readable
    if (info.totalMem > 0) return MemoryState(info.totalMem, info.availMem, info.lowMemory)
    val meminfo = runCatching { File("/proc/meminfo").readText() }.getOrDefault("")
    return MemoryState(meminfoKb(meminfo, "MemTotal") * 1024, meminfoKb(meminfo, "MemAvailable") * 1024, false)
}

/** A "Name:   1234 kB" value from /proc/meminfo, in kB (0 when missing). */
internal fun meminfoKb(text: String, key: String): Long =
    Regex("^$key:\\s+(\\d+)", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L

/**
 * RAM as Windows shows it: the size on the box, then what the system can use
 * ("8 GB (7.45 GB usable)"). The kernel keeps some memory, so the usable size is a bit smaller.
 */
internal fun installedRamLabel(totalBytes: Long, usableWord: String): String {
    if (totalBytes <= 0) return "-"
    val gib = totalBytes / (1024.0 * 1024 * 1024)
    val marketed = listOf(1, 2, 3, 4, 6, 8, 12, 16, 18, 24, 32, 64).firstOrNull { it >= gib } ?: kotlin.math.ceil(gib).toInt()
    return String.format(Locale.US, "%d GB (%.2f GB %s)", marketed, gib, usableWord)
}

/** One CPU core's clock: Android hides CPU usage from apps since 8.0, but the clock stays readable. */
internal data class CpuCore(val index: Int, val curKhz: Long, val maxKhz: Long)

private val maxKhzCache = mutableMapOf<Int, Long>()

internal fun readCpuSpeeds(cores: Int = Runtime.getRuntime().availableProcessors()): List<CpuCore> = (0 until cores).map { i ->
    val dir = "/sys/devices/system/cpu/cpu$i/cpufreq"
    val max = maxKhzCache.getOrPut(i) { readLong("$dir/cpuinfo_max_freq") }
    CpuCore(i, readLong("$dir/scaling_cur_freq"), max)
}

private fun readLong(path: String): Long = runCatching { File(path).readText().trim().toLong() }.getOrDefault(0L)

/** How fast the CPU runs, as a share of its top speed (offline cores count as idle). */
internal fun cpuSpeedFraction(cores: List<CpuCore>): Float {
    val max = cores.sumOf { it.maxKhz }
    if (max <= 0) return 0f
    return (cores.sumOf { it.curKhz.coerceAtMost(it.maxKhz) }.toFloat() / max).coerceIn(0f, 1f)
}

internal data class BatteryDetails(
    val percent: Int, val charging: Boolean, val temperatureC: Float, val voltageMv: Int, val health: Int, val technology: String,
)

internal fun readBatteryDetails(context: Context): BatteryDetails? = runCatching {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    if (level < 0 || scale <= 0) return null
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    BatteryDetails(
        percent = level * 100 / scale,
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
        temperatureC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
        voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0),
        health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN),
        technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty(),
    )
}.getOrNull()

/** The last [capacity] samples, oldest first: what a Task Manager graph draws. */
internal class History(val capacity: Int = 60) {
    private val data = FloatArray(capacity)
    private var start = 0
    var size = 0
        private set

    fun add(value: Float) {
        if (size < capacity) data[(start + size++) % capacity] = value
        else { data[start] = value; start = (start + 1) % capacity }
    }

    fun values(): FloatArray = FloatArray(size) { data[(start + it) % capacity] }
    fun last(): Float = if (size == 0) 0f else data[(start + size - 1) % capacity]
}

internal fun formatBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024 * 1024)
    return if (gb >= 1) String.format(Locale.US, "%.1f GB", gb)
    else String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024))
}

internal fun formatRate(bytesPerSecond: Float): String {
    val bits = bytesPerSecond * 8
    return when {
        bits >= 1_000_000 -> String.format(Locale.US, "%.1f Mbps", bits / 1_000_000)
        bits >= 1_000 -> String.format(Locale.US, "%.0f Kbps", bits / 1_000)
        else -> String.format(Locale.US, "%.0f bps", bits)
    }
}

/** Busy and total jiffies from the first ("cpu ") line of /proc/stat. */
internal data class CpuTimes(val busy: Long, val total: Long)

internal fun parseProcStat(text: String): CpuTimes? {
    val line = text.lineSequence().firstOrNull { it.startsWith("cpu ") } ?: return null
    val f = line.split(' ').filter { it.isNotBlank() }.drop(1).mapNotNull { it.toLongOrNull() }
    if (f.size < 4) return null
    val idle = f[3] + (f.getOrNull(4) ?: 0) // idle + iowait
    val total = f.take(8).sum()
    return CpuTimes(total - idle, total)
}

/** CPU usage between two /proc/stat readings, as Windows shows it. */
internal fun cpuUsage(before: CpuTimes, after: CpuTimes): Float {
    val total = after.total - before.total
    if (total <= 0) return 0f
    return ((after.busy - before.busy).toFloat() / total).coerceIn(0f, 1f)
}

/** One process's memory from dumpsys meminfo. */
internal data class ProcessMemory(val name: String, val pid: Int, val pssKb: Long) {
    /** The app it belongs to: "com.app:remote" runs for "com.app". */
    val packageName: String get() = name.substringBefore(':')
}

/** The "Total PSS by process" list of dumpsys meminfo (RSS where a device only lists that). */
internal fun parseMeminfo(text: String): List<ProcessMemory> {
    val row = Regex("""^\s*([\d,]+)K: (\S+) \(pid (\d+)""")
    fun section(title: String): List<ProcessMemory> {
        val lines = text.lines()
        val start = lines.indexOfFirst { it.trim().startsWith(title) }
        if (start < 0) return emptyList()
        return lines.drop(start + 1).takeWhile { it.isNotBlank() }.mapNotNull { line ->
            row.find(line)?.destructured?.let { (kb, name, pid) -> ProcessMemory(name, pid.toInt(), kb.replace(",", "").toLong()) }
        }
    }
    return section("Total PSS by process").ifEmpty { section("Total RSS by process") }
}

/** One second's readings plus the last minute of history, as the pages draw them. */
private data class MonitorSnapshot(
    val cores: List<CpuCore> = emptyList(),
    val mem: MemoryState = MemoryState(0, 0, false),
    val storage: StorageInfo = StorageInfo(0.0, 0.0),
    val battery: BatteryDetails? = null,
    val rx: Float = 0f,
    val tx: Float = 0f,
    val ownPssKb: Int = 0,
    /** True when the CPU graph is real usage (Shizuku), false when it is clock speed. */
    val realCpu: Boolean = false,
    val processes: List<ProcessMemory> = emptyList(),
    val cpuHistory: FloatArray = FloatArray(0),
    val memoryHistory: FloatArray = FloatArray(0),
    val networkHistory: FloatArray = FloatArray(0),
    val batteryHistory: FloatArray = FloatArray(0),
) {
    val cpu: Float get() = cpuHistory.lastOrNull() ?: 0f
}

/** Samples the device once a second while Task Manager is open, and keeps a minute of history. */
private class SystemMonitor(private val context: Context) {
    private val cpu = History(); private val memory = History(); private val network = History(); private val battery = History()
    var snapshot by mutableStateOf(MonitorSnapshot())
        private set
    private var samples = 0
    private var lastCpu: CpuTimes? = null
    private var usage = 0f
    private var lastRx = -1L
    private var lastTx = -1L
    private var lastAt = 0L

    suspend fun sample() {
        val previous = snapshot
        val next = withContext(Dispatchers.IO) {
            val cores = readCpuSpeeds()
            val mem = readMemory(context)
            val slow = samples % 10 == 0
            val storage = if (slow) readInternalStorage() else previous.storage
            val pss = if (slow) runCatching { Debug.MemoryInfo().also(Debug::getMemoryInfo).totalPss }.getOrDefault(0) else previous.ownPssKb
            val batteryDetails = readBatteryDetails(context)
            val now = SystemClock.elapsedRealtime()
            val r = TrafficStats.getTotalRxBytes()
            val t = TrafficStats.getTotalTxBytes()
            var rx = 0f
            var tx = 0f
            if (lastRx >= 0 && r >= lastRx && t >= lastTx && now > lastAt) {
                val secs = (now - lastAt) / 1000f
                rx = (r - lastRx) / secs
                tx = (t - lastTx) / secs
            }
            lastRx = r; lastTx = t; lastAt = now
            // With Shizuku: real CPU usage and every process's memory, as on Windows
            val times = ShizukuShell.run("cat /proc/stat")?.let(::parseProcStat)
            val real = times != null
            if (times != null) {
                lastCpu?.let { usage = cpuUsage(it, times) }
                lastCpu = times
            }
            val processes = if (real && samples % 5 == 0) {
                ShizukuShell.run("dumpsys meminfo")?.let(::parseMeminfo)?.sortedByDescending { it.pssKb } ?: previous.processes
            } else previous.processes
            MonitorSnapshot(cores, mem, storage, batteryDetails, rx, tx, pss, real, processes)
        }
        samples++
        cpu.add(if (next.realCpu) usage else cpuSpeedFraction(next.cores))
        memory.add(next.mem.usedFraction)
        network.add(next.rx + next.tx)
        battery.add((next.battery?.percent ?: 0) / 100f)
        snapshot = next.copy(
            cpuHistory = cpu.values(), memoryHistory = memory.values(),
            networkHistory = network.values(), batteryHistory = battery.values()
        )
    }
}

internal class TaskManagerStrings(
    val processes: String, val performance: String, val specs: String,
    val name: String, val status: String, val memory: String,
    val apps: String, val windowsProcesses: String, val running: String, val endTask: String,
    val noAppsHint: String, val utilization: String, val backgroundProcesses: String, val cpu: String, val cpuNote: String, val speed: String, val maxSpeed: String, val cores: String,
    val inUse: String, val available: String, val total: String, val lowMemory: String, val yes: String, val no: String,
    val disk: String, val used: String, val free: String, val network: String, val receive: String, val send: String,
    val battery: String, val charging: String, val onBattery: String, val temperature: String, val voltage: String,
    val health: String, val technology: String, val uptime: String, val coreLabel: (Int) -> String,
    val sixtySeconds: String, val good: String, val desktopName: String,
)

private val EnglishTaskManagerStrings = TaskManagerStrings(
    processes = "Processes", performance = "Performance", specs = "Specifications",
    name = "Name", status = "Status", memory = "Memory",
    apps = "Apps", windowsProcesses = "Windows processes", running = "Running", endTask = "End task",
    noAppsHint = "Turn on the desktop service in Settings > Accessibility to see the Android apps you opened.",
    utilization = "Utilization", backgroundProcesses = "Background processes",
    cpu = "CPU", cpuNote = "Android does not let apps read CPU usage, so this shows how fast the cores run. Turn on Shizuku in Settings > System > Shizuku for real usage.",
    speed = "Speed", maxSpeed = "Max speed", cores = "Cores",
    inUse = "In use", available = "Available", total = "Total", lowMemory = "Low memory", yes = "Yes", no = "No",
    disk = "Disk", used = "Used", free = "Free", network = "Network", receive = "Receive", send = "Send",
    battery = "Battery", charging = "Charging", onBattery = "On battery", temperature = "Temperature", voltage = "Voltage",
    health = "Health", technology = "Technology", uptime = "Up time", coreLabel = { "Core $it" },
    sixtySeconds = "60 seconds", good = "Good", desktopName = "BDeck",
)

private val IndonesianTaskManagerStrings = TaskManagerStrings(
    processes = "Proses", performance = "Kinerja", specs = "Spesifikasi",
    name = "Nama", status = "Status", memory = "Memori",
    apps = "Aplikasi", windowsProcesses = "Proses Windows", running = "Berjalan", endTask = "Akhiri tugas",
    noAppsHint = "Aktifkan layanan desktop di Pengaturan > Aksesibilitas untuk melihat aplikasi Android yang Anda buka.",
    utilization = "Pemakaian", backgroundProcesses = "Proses latar belakang",
    cpu = "CPU", cpuNote = "Android tidak mengizinkan aplikasi membaca pemakaian CPU, jadi ini menampilkan kecepatan inti. Aktifkan Shizuku di Pengaturan > Sistem > Shizuku untuk pemakaian asli.",
    speed = "Kecepatan", maxSpeed = "Kecepatan maks", cores = "Inti",
    inUse = "Terpakai", available = "Tersedia", total = "Total", lowMemory = "Memori rendah", yes = "Ya", no = "Tidak",
    disk = "Disk", used = "Terpakai", free = "Kosong", network = "Jaringan", receive = "Terima", send = "Kirim",
    battery = "Baterai", charging = "Mengisi daya", onBattery = "Memakai baterai", temperature = "Suhu", voltage = "Tegangan",
    health = "Kondisi", technology = "Teknologi", uptime = "Waktu aktif", coreLabel = { "Inti $it" },
    sixtySeconds = "60 detik", good = "Baik", desktopName = "BDeck",
)

@Composable
private fun taskManagerStrings(): TaskManagerStrings =
    if (LocalStrings.current === IndonesianStrings) IndonesianTaskManagerStrings else EnglishTaskManagerStrings

private enum class TaskPage { PROCESSES, PERFORMANCE, SPECS }
private enum class Resource { CPU, MEMORY, DISK, NETWORK, BATTERY }

private val CpuColor = Color(0xFF4CC2FF)
private val MemoryColor = Color(0xFFB48CFF)
private val DiskColor = Color(0xFF6CCB5F)
private val NetworkColor = Color(0xFFFFA25F)
private val BatteryColor = Color(0xFFF2D25C)
private val TmMuted get() = Color(0xFFA9B4C0).tone

private fun gbText(value: Double) = String.format(Locale.US, "%.1f GB", value)
private fun percent(f: Float) = "${(f * 100).toInt()}%"
private fun ghz(khz: Long) = String.format(Locale.US, "%.2f GHz", khz / 1_000_000.0)

@Composable
fun TaskManagerContent() {
    val context = LocalContext.current
    val s = taskManagerStrings()
    val monitor = remember { SystemMonitor(context.applicationContext) }
    LaunchedEffect(Unit) {
        while (true) {
            monitor.sample()
            delay(1000)
        }
    }
    var page by remember { mutableStateOf(TaskPage.PERFORMANCE) }
    BoxWithConstraints(Modifier.fillMaxSize().testTag("task_manager")) {
        val compact = maxWidth < 700.dp
        val narrow = maxWidth < 520.dp
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(if (compact) 52.dp else 180.dp).fillMaxHeight().padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(
                    Triple(TaskPage.PROCESSES, Icons.Outlined.GridView, s.processes),
                    Triple(TaskPage.PERFORMANCE, Icons.Outlined.MonitorHeart, s.performance),
                    Triple(TaskPage.SPECS, Icons.Outlined.Info, s.specs),
                ).forEach { (p, icon, label) ->
                    val active = p == page
                    Row(
                        Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(5.dp))
                            .background(if (active) Color(0x14FFFFFF) else Color.Transparent)
                            .clickable { page = p }.testTag("task_page_${p.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(3.dp).height(16.dp).clip(RoundedCornerShape(2.dp)).background(if (active) Appearance.accent else Color.Transparent))
                        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.padding(start = 12.dp).size(18.dp))
                        if (!compact) Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topStart = 8.dp)).background(Color(0x0AFFFFFF))) {
                val snap = monitor.snapshot
                when (page) {
                    TaskPage.PROCESSES -> ProcessesPage(snap, s)
                    TaskPage.PERFORMANCE -> PerformancePage(snap, s, compact, narrow)
                    TaskPage.SPECS -> SpecsPage(snap, s)
                }
            }
        }
    }
}

// --- Processes ---

@Composable
private fun ProcessesPage(monitor: MonitorSnapshot, s: TaskManagerStrings) {
    val running by AppWindows.running.collectAsState()
    val apps = rememberInstalledApps()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(s.processes, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            HeaderStat(s.cpu, percent(monitor.cpu))
            HeaderStat(s.memory, percent(monitor.mem.usedFraction))
            HeaderStat(s.disk, percent(monitor.storage.usedFraction))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
            Text(s.name, color = TmMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(s.status, color = TmMuted, fontSize = 12.sp, modifier = Modifier.width(110.dp))
            Text(s.memory, color = TmMuted, fontSize = 12.sp, modifier = Modifier.width(110.dp))
            Spacer(Modifier.width(110.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            GroupLabel("${s.apps} (${running.size})")
            if (running.isEmpty()) Text(s.noAppsHint, color = TmMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
            running.forEach { pkg ->
                val app = apps.firstOrNull { it.packageName == pkg }
                val kb = monitor.processes.filter { it.packageName == pkg }.sumOf { it.pssKb }
                ProcessRow(
                    icon = { AppIcon(app) },
                    name = app?.label ?: pkg, status = s.running, memory = if (kb > 0) formatBytes(kb * 1024) else "-",
                    action = s.endTask, tag = "end_task_$pkg"
                ) { AppWindows.close(pkg) }
            }
            // Shizuku lists every process, as Windows does under "Background processes"
            val background = monitor.processes
                .filter { p -> p.packageName !in running && p.packageName.contains('.') && p.packageName != LocalContext.current.packageName }
                .groupBy { it.packageName }.map { (pkg, list) -> pkg to list.sumOf { it.pssKb } }
                .sortedByDescending { it.second }.take(30)
            if (background.isNotEmpty()) {
                GroupLabel("${s.backgroundProcesses} (${background.size})")
                background.forEach { (pkg, kb) ->
                    val app = apps.firstOrNull { it.packageName == pkg }
                    ProcessRow(
                        icon = { AppIcon(app) },
                        name = app?.label ?: pkg, status = s.running, memory = formatBytes(kb * 1024),
                        action = s.endTask.takeIf { ShizukuShell.isReady && ShizukuShell.canForceStop(pkg) }, tag = "end_task_$pkg"
                    ) { ShizukuShell.forceStop(pkg) }
                }
            }
            GroupLabel("${s.windowsProcesses} (1)")
            ProcessRow(
                icon = { WinIconTaskManager(20.dp) },
                name = s.desktopName, status = s.running,
                memory = if (monitor.ownPssKb > 0) formatBytes(monitor.ownPssKb * 1024L) else "-",
                action = null, tag = "process_self", onAction = {}
            )
        }
    }
}

@Composable
private fun AppIcon(app: InstalledApp?) {
    app?.icon?.let { Image(it, null, Modifier.size(20.dp)) } ?: Icon(Icons.Outlined.Android, null, tint = TmMuted, modifier = Modifier.size(20.dp))
}

@Composable
private fun HeaderStat(label: String, value: String) {
    Column(Modifier.width(90.dp), horizontalAlignment = Alignment.End) {
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = TmMuted, fontSize = 11.sp)
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, color = Appearance.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp))
}

@Composable
private fun ProcessRow(icon: @Composable () -> Unit, name: String, status: String, memory: String, action: String?, tag: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x08FFFFFF)).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Text(name, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 10.dp))
        Text(status, color = TmMuted, fontSize = 12.sp, modifier = Modifier.width(110.dp))
        Text(memory, color = Color.White, fontSize = 12.sp, modifier = Modifier.width(110.dp))
        Box(Modifier.width(110.dp), contentAlignment = Alignment.CenterEnd) {
            if (action != null) {
                Text(
                    action, color = Color.White, fontSize = 12.sp,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0x1AFFFFFF))
                        .clickable(onClick = onAction).testTag(tag).padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
    Spacer(Modifier.height(2.dp))
}

// --- Performance ---

@Composable
private fun PerformancePage(monitor: MonitorSnapshot, s: TaskManagerStrings, compact: Boolean, narrow: Boolean) {
    var selected by remember { mutableStateOf(Resource.CPU) }
    val avgKhz = monitor.cores.filter { it.curKhz > 0 }.map { it.curKhz }.average().takeIf { !it.isNaN() }?.toLong() ?: 0L
    val tiles: @Composable (Modifier) -> Unit = { tile ->
            ResourceTile(Resource.CPU, selected, s.cpu, "${percent(monitor.cpu)}  ${ghz(avgKhz)}", CpuColor, monitor.cpuHistory, tile) { selected = it }
            ResourceTile(Resource.MEMORY, selected, s.memory, "${formatBytes(monitor.mem.usedBytes)} / ${formatBytes(monitor.mem.totalBytes)} (${percent(monitor.mem.usedFraction)})", MemoryColor, monitor.memoryHistory, tile) { selected = it }
            ResourceTile(Resource.DISK, selected, "${s.disk} 0 (C:)", "${percent(monitor.storage.usedFraction)} ${s.used.lowercase()}", DiskColor, null, tile) { selected = it }
            ResourceTile(Resource.NETWORK, selected, s.network, "${s.receive}: ${formatRate(monitor.rx)}", NetworkColor, monitor.networkHistory, tile) { selected = it }
            monitor.battery?.let { b ->
                ResourceTile(Resource.BATTERY, selected, s.battery, "${b.percent}%  ${if (b.charging) s.charging else s.onBattery}", BatteryColor, monitor.batteryHistory, tile) { selected = it }
            }
    }
    val detail: @Composable (Modifier) -> Unit = { box ->
        Column(
            box.verticalScroll(rememberScrollState()).padding(horizontal = if (narrow) 14.dp else 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selected) {
                Resource.CPU -> ResourceDetail(
                    s.cpu, socName(), if (monitor.realCpu) s.utilization else s.speed, CpuColor, monitor.cpuHistory, 1f, s,
                    listOf(
                        s.speed to ghz(avgKhz),
                        s.maxSpeed to (monitor.cores.maxOfOrNull { it.maxKhz }?.let(::ghz) ?: "-"),
                        s.cores to monitor.cores.size.toString(),
                        s.uptime to uptimeText(),
                    ),
                    note = if (monitor.realCpu) null else s.cpuNote
                ) { CoreGrid(monitor.cores, s) }
                Resource.MEMORY -> ResourceDetail(
                    s.memory, formatBytes(monitor.mem.totalBytes), s.inUse, MemoryColor, monitor.memoryHistory, 1f, s,
                    listOf(
                        s.inUse to formatBytes(monitor.mem.usedBytes),
                        s.available to formatBytes(monitor.mem.availableBytes),
                        s.total to formatBytes(monitor.mem.totalBytes),
                        s.lowMemory to if (monitor.mem.lowMemory) s.yes else s.no,
                    )
                ) { MemoryBar(monitor.mem) }
                Resource.DISK -> DiskDetail(monitor.storage, s)
                Resource.NETWORK -> {
                    val values = monitor.networkHistory
                    ResourceDetail(
                        s.network, networkKind(LocalContext.current), "${s.receive} + ${s.send}", NetworkColor, values,
                        (values.maxOrNull() ?: 0f).coerceAtLeast(16_000f), s,
                        listOf(s.receive to formatRate(monitor.rx), s.send to formatRate(monitor.tx))
                    )
                }
                Resource.BATTERY -> monitor.battery?.let { b ->
                    ResourceDetail(
                        s.battery, "${b.percent}%", s.battery, BatteryColor, monitor.batteryHistory, 1f, s,
                        listOf(
                            s.status to if (b.charging) s.charging else s.onBattery,
                            s.temperature to String.format(Locale.US, "%.1f °C", b.temperatureC),
                            s.voltage to String.format(Locale.US, "%.2f V", b.voltageMv / 1000f),
                            s.health to if (b.health == BatteryManager.BATTERY_HEALTH_GOOD) s.good else "-",
                            s.technology to b.technology.ifBlank { "-" },
                        )
                    )
                }
            }
        }
    }
    if (narrow) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) { tiles(Modifier.width(176.dp)) }
            detail(Modifier.weight(1f).fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(if (compact) 170.dp else 220.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) { tiles(Modifier.fillMaxWidth()) }
            detail(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

private fun uptimeText(): String {
    val total = SystemClock.elapsedRealtime() / 1000
    return String.format(Locale.US, "%d:%02d:%02d:%02d", total / 86400, total / 3600 % 24, total / 60 % 60, total % 60)
}

private fun networkKind(context: Context): String {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return "-"
    val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull() ?: return "-"
    return when {
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        else -> "-"
    }
}

@Composable
private fun ResourceTile(
    resource: Resource, selected: Resource, title: String, value: String, color: Color, history: FloatArray?, modifier: Modifier, onSelect: (Resource) -> Unit,
) {
    val active = resource == selected
    Row(
        modifier.clip(RoundedCornerShape(6.dp))
            .background(if (active) Color(0x14FFFFFF) else Color.Transparent)
            .clickable { onSelect(resource) }.testTag("task_resource_${resource.name.lowercase()}")
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(width = 56.dp, height = 38.dp).border(1.dp, color.copy(alpha = 0.7f))) {
            if (history != null) {
                val max = if (resource == Resource.NETWORK) (history.maxOrNull() ?: 0f).coerceAtLeast(16_000f) else 1f
                UsageGraph(history, max, color, Modifier.fillMaxSize(), grid = false)
            }
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp)
            Text(value, color = TmMuted, fontSize = 11.sp, maxLines = 2)
        }
    }
}

@Composable
private fun ResourceDetail(
    title: String, subtitle: String, graphLabel: String, color: Color, values: FloatArray, max: Float, s: TaskManagerStrings,
    stats: List<Pair<String, String>>, note: String? = null, extra: @Composable () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(subtitle, color = Color.White, fontSize = 14.sp)
    }
    Row {
        Text(graphLabel, color = TmMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(if (max == 1f) "100%" else formatRate(max), color = TmMuted, fontSize = 11.sp)
    }
    UsageGraph(values, max, color, Modifier.fillMaxWidth().height(190.dp).border(1.dp, color.copy(alpha = 0.6f)), grid = true)
    Row {
        Text(s.sixtySeconds, color = TmMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text("0", color = TmMuted, fontSize = 11.sp)
    }
    extra()
    StatGrid(stats)
    if (note != null) Text(note, color = TmMuted, fontSize = 11.sp)
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun StatGrid(stats: List<Pair<String, String>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.chunked(2).forEach { column ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                column.forEach { (label, value) ->
                    Column {
                        Text(label, color = TmMuted, fontSize = 11.sp)
                        Text(value, color = Color.White, fontSize = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CoreGrid(cores: List<CpuCore>, s: TaskManagerStrings) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        cores.forEach { core ->
            val fraction = if (core.maxKhz > 0) core.curKhz.toFloat() / core.maxKhz else 0f
            Column(Modifier.weight(1f)) {
                UsageBar(fraction, CpuColor)
                Text(s.coreLabel(core.index), color = TmMuted, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MemoryBar(mem: MemoryState) {
    Box(Modifier.fillMaxWidth().height(28.dp).border(1.dp, MemoryColor.copy(alpha = 0.6f))) {
        Box(Modifier.fillMaxWidth(mem.usedFraction.coerceIn(0f, 1f)).fillMaxHeight().background(MemoryColor.copy(alpha = 0.35f)))
    }
}

@Composable
private fun DiskDetail(storage: StorageInfo, s: TaskManagerStrings) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("${s.disk} 0 (C:)", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(gbText(storage.totalGb), color = Color.White, fontSize = 14.sp)
    }
    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(150.dp)) {
            val stroke = size.minDimension * 0.12f
            val inset = stroke / 2
            val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            drawArc(Color(0x22FFFFFF), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(DiskColor, -90f, 360f * storage.usedFraction, false, Offset(inset, inset), arc, style = Stroke(stroke))
        }
        Text(percent(storage.usedFraction), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
    }
    StatGrid(
        listOf(
            s.used to gbText(storage.totalGb - storage.freeGb),
            s.free to gbText(storage.freeGb),
            s.total to gbText(storage.totalGb),
        )
    )
}

/** A Task Manager graph: faint grid, the line, and a translucent fill under it. */
@Composable
private fun UsageGraph(values: FloatArray, max: Float, color: Color, modifier: Modifier, grid: Boolean) {
    Canvas(modifier) {
        if (grid) {
            val gridColor = color.copy(alpha = 0.12f)
            for (i in 1 until 10) drawLine(gridColor, Offset(0f, size.height * i / 10), Offset(size.width, size.height * i / 10))
            for (i in 1 until 20) drawLine(gridColor, Offset(size.width * i / 20, 0f), Offset(size.width * i / 20, size.height))
        }
        if (values.size < 2 || max <= 0f) return@Canvas
        val step = size.width / 59f
        val startX = size.width - step * (values.size - 1)
        val line = Path()
        values.forEachIndexed { i, v ->
            val x = startX + i * step
            val y = size.height * (1f - (v / max).coerceIn(0f, 1f))
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(startX, size.height)
            close()
        }
        drawPath(fill, color.copy(alpha = 0.18f))
        drawPath(line, color, style = Stroke(width = 1.5.dp.toPx()))
    }
}

// --- Specifications ---

@Composable
private fun SpecsPage(monitor: MonitorSnapshot, s: TaskManagerStrings) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val specs = remember { deviceSpecRows(context, strings) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(s.specs, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        SpecCard(Icons.Outlined.PhoneAndroid, deviceDisplayName(context), specs)
        SpecCard(
            Icons.Outlined.Memory, "${s.cpu}: ${socName()}",
            monitor.cores.map { s.coreLabel(it.index) to "${ghz(it.curKhz)} / ${ghz(it.maxKhz)}" }
        )
        monitor.battery?.let { b ->
            SpecCard(
                Icons.Outlined.BatteryStd, s.battery,
                listOf(
                    s.battery to "${b.percent}%",
                    s.status to if (b.charging) s.charging else s.onBattery,
                    s.temperature to String.format(Locale.US, "%.1f °C", b.temperatureC),
                    s.technology to b.technology.ifBlank { "-" },
                )
            )
        }
    }
}

@Composable
private fun SpecCard(icon: ImageVector, title: String, rows: List<Pair<String, String>>) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(SettingsCardColor)
            .border(1.dp, SettingsCardBorder, RoundedCornerShape(6.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Appearance.accent, modifier = Modifier.size(20.dp))
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
        }
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth()) {
                Text(label, color = TmMuted, fontSize = 12.sp, modifier = Modifier.width(170.dp))
                Text(value, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Task Manager's icon: a pulse line on a teal tile. */
@Composable
fun WinIconTaskManager(sizeDp: androidx.compose.ui.unit.Dp = 24.dp) {
    Canvas(Modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF2FB8A6), Color(0xFF1C7C9C))),
            topLeft = Offset(w * 0.08f, h * 0.12f),
            size = androidx.compose.ui.geometry.Size(w * 0.84f, h * 0.76f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f)
        )
        val pulse = Path().apply {
            moveTo(w * 0.18f, h * 0.55f)
            lineTo(w * 0.36f, h * 0.55f)
            lineTo(w * 0.45f, h * 0.32f)
            lineTo(w * 0.56f, h * 0.72f)
            lineTo(w * 0.65f, h * 0.48f)
            lineTo(w * 0.82f, h * 0.48f)
        }
        drawPath(pulse, Color.White, style = Stroke(width = w * 0.07f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
