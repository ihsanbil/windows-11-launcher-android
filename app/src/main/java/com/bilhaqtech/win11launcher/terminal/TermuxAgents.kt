package com.bilhaqtech.win11launcher.terminal

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Coding agents that need Node.js and a real terminal (Gemini CLI, opencode). Android's own shell
 * has neither, so they run in Termux: BDeck sends Termux the command through its RUN_COMMAND
 * service, which opens a Termux session that installs the agent on first use and starts it.
 */
object TermuxAgents {
    const val PACKAGE = "com.termux"
    const val PERMISSION = "com.termux.permission.RUN_COMMAND"
    private const val BASH = "/data/data/com.termux/files/usr/bin/bash"

    enum class Agent(val command: String, val title: String, val npmPackage: String) {
        GEMINI("gemini", "Gemini CLI", "@google/gemini-cli"),
        OPENCODE("opencode", "opencode", "opencode-ai"),
    }

    fun agent(word: String): Agent? = Agent.entries.firstOrNull { it.command == word }

    enum class Result { SENT, NOT_INSTALLED, NO_PERMISSION, REFUSED }

    fun installed(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    fun permitted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /**
     * The script Termux runs. Gemini CLI installs with Termux's own Node.js. opencode ships Linux
     * builds only (its npm installer has no Android binary), so it runs in a Debian system inside
     * Termux (proot-distro), set up on first use.
     */
    fun script(agent: Agent, args: List<String>): String {
        val call = buildString {
            append("exec ${agent.command}")
            args.forEach { append(' ').append(TerminalSession.shellQuote(it)) }
        }
        return when (agent) {
            Agent.GEMINI ->
                "command -v node >/dev/null 2>&1 || pkg install -y nodejs-lts || exit 1; " +
                    "command -v gemini >/dev/null 2>&1 || npm install -g ${agent.npmPackage} || exit 1; " +
                    call
            Agent.OPENCODE -> {
                val inside = "command -v opencode >/dev/null 2>&1 || " +
                    "{ apt-get update && apt-get install -y nodejs npm && npm install -g ${agent.npmPackage}; } || exit 1; " +
                    "cd /sdcard 2>/dev/null || cd ~; " + call
                "command -v proot-distro >/dev/null 2>&1 || pkg install -y proot-distro || exit 1; " +
                    "proot-distro login debian -- true >/dev/null 2>&1 || proot-distro install debian || exit 1; " +
                    "exec proot-distro login debian --shared-tmp -- bash -lc ${TerminalSession.shellQuote(inside)}"
            }
        }
    }

    fun run(context: Context, agent: Agent, args: List<String>): Result {
        if (!installed(context)) return Result.NOT_INSTALLED
        if (!permitted(context)) return Result.NO_PERMISSION
        val intent = Intent("com.termux.RUN_COMMAND")
            .setClassName(PACKAGE, "com.termux.app.RunCommandService")
            .putExtra("com.termux.RUN_COMMAND_PATH", BASH)
            .putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", script(agent, args)))
            .putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
            // 0: a new session, shown in Termux
            .putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent) else context.startService(intent)
            Result.SENT
        }.getOrDefault(Result.REFUSED)
    }
}
