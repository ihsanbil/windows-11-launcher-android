package com.bilhaqtech.win11launcher.terminal

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bilhaqtech.win11launcher.openCompanion
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.NetworkInterface
import java.util.concurrent.Executors

enum class LineKind { OUTPUT, COMMAND, INFO, ERROR }

class TerminalLine(val id: Long, val text: String, val kind: LineKind, val prompt: String = "")

/**
 * One shell for the Terminal window: a real, unprivileged `sh` running with the launcher's
 * user id. Each command runs through `eval`, followed by a marker line that reports the exit
 * code and the working directory, so the prompt always shows the real folder and the UI
 * knows when a command has finished. Lines typed while a command runs go to its stdin.
 *
 * CMD and PowerShell habits work too: `dir`, `cls`, `type`, `copy`, `Get-ChildItem`... are
 * translated to their Android equivalents, and a few (ipconfig, systeminfo, start) are
 * answered by the launcher itself.
 */
class TerminalSession(
    context: Context,
    var strings: TerminalStrings = EnglishTerminalStrings,
    private val shellPath: String = defaultShell(),
) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var nextId = 0L

    val lines = mutableStateListOf<TerminalLine>()
    var cwd by mutableStateOf(app.filesDir.absolutePath)
        private set
    var busy by mutableStateOf(false)
        private set
    var lastExitCode by mutableIntStateOf(0)
        private set
    /** Bumped on every change so the UI can keep the newest line in view. */
    var revision by mutableIntStateOf(0)
        private set

    val home: String = app.filesDir.absolutePath
    private val history = ArrayList<String>()
    private var historyIndex = 0

    /** Opens a link in the built-in browser or launches an app (`start`). */
    var onStart: (String) -> Unit = {}
    /** Closes the Terminal window (`exit`). */
    var onExit: () -> Unit = {}
    /** Asks Android for a permission (Termux's RUN_COMMAND for the coding agents). */
    var onRequestPermission: (String) -> Unit = {}

    private var process: Process? = null
    private var stdin: OutputStream? = null
    private var reader: Thread? = null
    @Volatile private var generation = 0
    private val partial = StringBuilder()

    fun start() {
        if (process != null) return
        info(strings.banner(Build.VERSION.RELEASE ?: "?"))
        info(strings.helpHint)
        spawn(cwd)
    }

    private fun spawn(dir: String) {
        val gen = ++generation
        val workDir = File(dir).takeIf { it.isDirectory } ?: File(home)
        val proc = try {
            ProcessBuilder(shellPath)
                .directory(workDir)
                .redirectErrorStream(true)
                .also { pb ->
                    pb.environment()["HOME"] = home
                    pb.environment()["TERM"] = "dumb"
                    pb.environment()["PS1"] = ""
                }
                .start()
        } catch (e: Exception) {
            error(strings.shellFailed(e.message ?: e.javaClass.simpleName))
            return
        }
        process = proc
        stdin = proc.outputStream
        cwd = workDir.absolutePath
        busy = false
        reader = Thread({ readLoop(proc, gen) }, "terminal-reader").apply { isDaemon = true; start() }
    }

    private fun readLoop(proc: Process, gen: Int) {
        val input = InputStreamReader(proc.inputStream, Charsets.UTF_8)
        val buf = CharArray(4096)
        try {
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                val chunk = String(buf, 0, n)
                // Flush a trailing partial line (e.g. a "Password:" prompt) once the pipe is idle.
                val idle = !input.ready()
                main.post { if (gen == generation) consume(chunk, idle) }
            }
        } catch (_: Exception) {
        }
        main.post {
            if (gen != generation) return@post
            flushPartial()
            process = null
            stdin = null
            busy = false
            info(strings.shellExited)
        }
    }

    private fun consume(chunk: String, idle: Boolean) {
        partial.append(chunk)
        while (true) {
            val nl = partial.indexOf("\n")
            if (nl < 0) break
            val line = partial.substring(0, nl).removeSuffix("\r")
            partial.delete(0, nl + 1)
            handleLine(line)
        }
        if (idle && partial.isNotEmpty() && !partial.contains(MARK)) flushPartial()
    }

    private fun flushPartial() {
        if (partial.isEmpty()) return
        handleLine(partial.toString())
        partial.setLength(0)
    }

    private fun handleLine(raw: String) {
        val at = raw.indexOf(MARK)
        if (at >= 0) {
            val before = raw.substring(0, at)
            if (before.isNotEmpty()) add(before, LineKind.OUTPUT)
            val parts = raw.substring(at + 1).split(MARK)
            lastExitCode = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 0
            parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { cwd = it }
            busy = false
            return
        }
        add(raw, LineKind.OUTPUT)
    }

    /** What the user pressed Enter on. */
    fun submit(text: String) {
        if (busy) {
            // A running program is waiting for input.
            add(text, LineKind.OUTPUT)
            write(text + "\n")
            return
        }
        add(text, LineKind.COMMAND, prompt = prompt())
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (history.lastOrNull() != trimmed) history.add(trimmed)
        if (history.size > MAX_HISTORY) history.removeAt(0)
        historyIndex = history.size
        if (runBuiltIn(trimmed)) return
        if (process == null) spawn(cwd)
        val command = translate(trimmed, cwd)
        busy = true
        write("eval ${shellQuote(command)}; __s=\$?; printf '$MARK%s$MARK%s\\n' \"\$__s\" \"\$PWD\"\n")
    }

    /**
     * Pipe writes run off the main thread, one at a time and in the order they were made: with a
     * thread per write, a line typed for a program could reach the shell before the command that
     * starts the program (`read x` then its answer), and the shell would run the answer as a command.
     */
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "terminal-writer").apply { isDaemon = true } }

    private fun write(data: String) {
        val out = stdin ?: return
        writer.execute {
            try {
                out.write(data.toByteArray(Charsets.UTF_8)); out.flush()
            } catch (_: Exception) {
            }
        }
    }

    /** Ctrl+C: a pipe can't carry SIGINT, so stop the shell and start a fresh one in the same folder. */
    fun interrupt() {
        add("^C", LineKind.INFO)
        val dir = cwd
        val old = process
        generation++
        process = null
        stdin = null
        partial.setLength(0)
        old?.destroy()
        spawn(dir)
    }

    fun clear() {
        lines.clear()
        revision++
    }

    fun historyUp(): String? {
        if (history.isEmpty()) return null
        historyIndex = (historyIndex - 1).coerceAtLeast(0)
        return history[historyIndex]
    }

    fun historyDown(): String {
        if (historyIndex >= history.size - 1) {
            historyIndex = history.size
            return ""
        }
        historyIndex++
        return history[historyIndex]
    }

    /** Completes the last word of [text] against files in the current folder. */
    fun complete(text: String): String {
        val start = text.lastIndexOf(' ') + 1
        val word = text.substring(start)
        val slash = word.lastIndexOf('/')
        val dirPart = if (slash >= 0) word.substring(0, slash + 1) else ""
        val namePart = word.substring(slash + 1)
        val base = when {
            dirPart.startsWith("/") -> File(dirPart)
            dirPart.startsWith("~/") -> File(home, dirPart.removePrefix("~/"))
            else -> File(cwd, dirPart)
        }
        val names = base.listFiles()
            ?.filter { it.name.startsWith(namePart) && (namePart.startsWith(".") || !it.name.startsWith(".")) }
            ?.map { if (it.isDirectory) it.name + "/" else it.name }
            ?.sorted()
            .orEmpty()
        if (names.isEmpty()) return text
        if (names.size > 1) info(names.joinToString("  "))
        val common = names.reduce { a, b -> a.commonPrefixWith(b) }
        return text.substring(0, start) + dirPart + common
    }

    fun prompt(): String = "PS ${displayPath(cwd)}> "

    fun displayPath(path: String): String = when {
        path == home -> "~"
        path.startsWith("$home/") -> "~" + path.removePrefix(home)
        else -> path
    }

    fun close() {
        generation++
        process?.destroy()
        process = null
        stdin = null
    }

    private fun runBuiltIn(cmd: String): Boolean {
        val word = cmd.substringBefore(' ').lowercase()
        val arg = cmd.substringAfter(' ', "").trim()
        when (word) {
            "cls", "clear", "clear-host" -> clear()
            "exit", "logout" -> onExit()
            "help", "get-help", "/?" -> strings.help.lines().forEach { info(it) }
            "history", "get-history", "doskey" ->
                history.forEachIndexed { i, h -> add("${(i + 1).toString().padStart(4)}  $h", LineKind.OUTPUT) }
            "ipconfig" -> ipconfig()
            "gemini", "opencode" -> runAgent(TermuxAgents.agent(word)!!, arg)
            "termux", "winlator" -> if (!openCompanion(app, word)) error(strings.notInstalled(word.replaceFirstChar { it.uppercase() }))
            "systeminfo", "ver", "\$psversiontable" -> systemInfo()
            "start", "open", "start-process" -> {
                if (arg.isEmpty()) error(strings.startUsage) else onStart(arg.trim('"'))
            }
            else -> return false
        }
        return true
    }

    /** Gemini CLI or opencode, in a Termux session (they need Node.js and a real terminal). */
    private fun runAgent(agent: TermuxAgents.Agent, arg: String) {
        val args = arg.split(Regex("\\s+")).filter { it.isNotEmpty() }
        when (TermuxAgents.run(app, agent, args)) {
            TermuxAgents.Result.SENT -> {
                info(strings.agentStarted(agent.title))
                openCompanion(app, "termux")
            }
            TermuxAgents.Result.NOT_INSTALLED -> error(strings.notInstalled("Termux"))
            TermuxAgents.Result.NO_PERMISSION -> {
                strings.agentPermission.lines().forEach { info(it) }
                onRequestPermission(TermuxAgents.PERMISSION)
            }
            TermuxAgents.Result.REFUSED -> strings.agentRefused.lines().forEach { error(it) }
        }
    }

    private fun ipconfig() {
        add(strings.ipconfigTitle, LineKind.OUTPUT)
        val nics = try {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val up = nics.filter { it.isUp && !it.isLoopback }
        if (up.isEmpty()) add("  ${strings.noNetwork}", LineKind.OUTPUT)
        up.forEach { nic ->
            add("", LineKind.OUTPUT)
            add("${nic.displayName}:", LineKind.OUTPUT)
            nic.interfaceAddresses.forEach { a ->
                val ip = a.address.hostAddress?.substringBefore('%') ?: return@forEach
                val label = if (ip.contains(':')) "IPv6" else "IPv4"
                add("   $label . . . . . . . . : $ip/${a.networkPrefixLength}", LineKind.OUTPUT)
            }
        }
    }

    private fun systemInfo() {
        val rows = listOf(
            "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Build" to (Build.DISPLAY ?: ""),
            "ABI" to Build.SUPPORTED_ABIS.joinToString(", "),
            "Kernel" to (System.getProperty("os.version") ?: ""),
            "Processors" to Runtime.getRuntime().availableProcessors().toString(),
            "Shell" to shellPath,
            "Home" to home,
        )
        rows.forEach { (k, v) -> add("${k.padEnd(12)}: $v", LineKind.OUTPUT) }
    }

    private fun prune() {
        val extra = lines.size - MAX_LINES
        if (extra > 0) lines.removeRange(0, extra)
    }

    private fun add(text: String, kind: LineKind, prompt: String = "") {
        lines.add(TerminalLine(nextId++, stripAnsi(text), kind, prompt))
        prune()
        revision++
    }

    private fun info(text: String) = add(text, LineKind.INFO)
    private fun error(text: String) = add(text, LineKind.ERROR)

    companion object {
        const val MARK = '\u001e'
        const val MAX_LINES = 3000
        const val MAX_HISTORY = 200

        fun defaultShell(): String = listOf("/system/bin/sh", "/bin/sh").firstOrNull { File(it).exists() } ?: "sh"

        fun shellQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

        private val ansi = Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]|\u001B[()][0-9A-B]|\u0007")
        fun stripAnsi(s: String): String = if (s.indexOf('\u001B') < 0 && s.indexOf('\u0007') < 0) s else s.replace(ansi, "")

        /** Plain CMD / PowerShell commands → their toybox equivalents (only the first word). */
        private val aliases = mapOf(
            "dir" to "ls -la",
            "gci" to "ls -la",
            "get-childitem" to "ls -la",
            "copy" to "cp",
            "cpi" to "cp",
            "copy-item" to "cp",
            "xcopy" to "cp -r",
            "move" to "mv",
            "mi" to "mv",
            "move-item" to "mv",
            "ren" to "mv",
            "rename" to "mv",
            "rename-item" to "mv",
            "del" to "rm",
            "erase" to "rm",
            "ri" to "rm -r",
            "remove-item" to "rm -r",
            "md" to "mkdir -p",
            "rd" to "rmdir",
            "gc" to "cat",
            "get-content" to "cat",
            "ni" to "touch",
            "new-item" to "touch",
            "sl" to "cd",
            "set-location" to "cd",
            "chdir" to "cd",
            "gl" to "pwd",
            "get-location" to "pwd",
            "tasklist" to "ps -A",
            "gps" to "ps -A",
            "get-process" to "ps -A",
            "taskkill" to "kill",
            "stop-process" to "kill",
            "findstr" to "grep",
            "select-string" to "grep",
            "where" to "which",
            "get-command" to "which",
            "hostname" to "getprop net.hostname",
            "write-output" to "echo",
            "write-host" to "echo",
            "tree" to "find . -maxdepth 3",
            "ping" to "ping -c 4",
        )

        /** Rewrites [cmd] for `sh`. Only the first word is touched; pipes and the rest pass through. */
        fun translate(cmd: String, cwd: String): String {
            val first = cmd.substringBefore(' ')
            val rest = cmd.substring(first.length)
            val key = first.lowercase()
            // `cd` alone prints the folder in CMD; `cd \` and `cd ..\x` use backslashes.
            if (key == "cd" || key == "chdir" || key == "sl" || key == "set-location") {
                val target = rest.trim().replace('\\', '/')
                return if (target.isEmpty()) "pwd" else "cd $target"
            }
            // `type file.txt` is CMD's cat; `type ls` stays the shell builtin.
            if (key == "type") {
                val target = rest.trim().trim('"')
                val f = if (target.startsWith("/")) File(target) else File(cwd, target)
                return if (f.isFile) "cat$rest" else cmd
            }
            if (first == "ping" && rest.contains("-c")) return cmd
            val mapped = aliases[key] ?: return cmd
            return mapped + rest
        }
    }
}
