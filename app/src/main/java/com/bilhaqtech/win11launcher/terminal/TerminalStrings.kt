package com.bilhaqtech.win11launcher.terminal

import com.bilhaqtech.win11launcher.AppLanguage

/** Texts of the Terminal window (English / Bahasa Indonesia). */
data class TerminalStrings(
    val appName: String,
    val banner: (String) -> String,
    val helpHint: String,
    val help: String,
    val shellExited: String,
    val shellFailed: (String) -> String,
    val startUsage: String,
    val notInstalled: (String) -> String,
    val ipconfigTitle: String,
    val noNetwork: String,
    val interrupt: String,
    val agentStarted: (String) -> String,
    val agentPermission: String,
    val agentRefused: String,
    val runAgent: String,
    val agentHint: String,
    val agentAbout: (TermuxAgents.Agent) -> String,
)

val EnglishTerminalStrings = TerminalStrings(
    appName = "Terminal",
    banner = { android -> "Bilhaqtech Terminal · Android $android shell, running as this launcher (no root)" },
    helpHint = "Type 'help' for commands. CMD and PowerShell names work too.",
    help = """
        Built-in commands
          help                 Show this list
          cls, clear           Clear the screen
          history              Commands typed in this window
          ipconfig             Network addresses
          systeminfo, ver      Device and Android version
          start <link|app>     Open a link in the browser, or an app by name or package
          gemini, opencode     Start Gemini CLI or opencode in Termux (installed on first use)
          termux, winlator     Open the Linux terminal or the Windows program runner
          exit                 Close the terminal

        CMD / PowerShell names that map to Android commands
          dir, Get-ChildItem   ls -la        type, Get-Content  cat
          copy, Copy-Item      cp            move, ren          mv
          del, Remove-Item     rm            md / rd            mkdir / rmdir
          tasklist             ps -A         findstr            grep
          cd (alone)           pwd           where              which

        Any other command runs in the Android shell (sh with toybox): ls, cat, grep, find,
        ps, top -n 1, df, du, getprop, pm list packages, am start, ping...

        Keys: ↑/↓ history · Tab completes file names · Ctrl+C stops a command ·
        Ctrl+L clears · Ctrl+= / Ctrl+- text size
        Your home folder (~) is the launcher's private storage. Shared storage is /sdcard,
        readable once the launcher has file access.
    """.trimIndent(),
    shellExited = "[The shell ended. Press Enter to start a new one.]",
    shellFailed = { "Couldn't start the shell: $it" },
    startUsage = "Usage: start <https://link | app name | package.name>",
    notInstalled = { "$it is not installed. Get it in Settings > Apps > Linux and Windows apps." },
    ipconfigTitle = "Android IP Configuration",
    noNetwork = "No active network connection.",
    interrupt = "Stop (Ctrl+C)",
    agentStarted = { "$it is starting in Termux. The first run downloads what it needs (opencode also sets up Debian, about 500 MB), which takes several minutes." },
    agentPermission = """
        BDeck needs permission to run commands in Termux. Allow it in the dialog, then run the command again.
        Termux must also accept commands from other apps, once. In Termux type:
          echo allow-external-apps=true >> ~/.termux/termux.properties && termux-reload-settings
    """.trimIndent(),
    runAgent = "Run agent",
    agentHint = "Runs in Termux. Or type gemini / opencode.",
    agentAbout = { when (it) {
        TermuxAgents.Agent.GEMINI -> "Google's coding agent. Sign in with a Google account."
        TermuxAgents.Agent.OPENCODE -> "Open-source coding agent for many AI providers."
    } },
    agentRefused = """
        Termux refused the command. Update Termux from F-Droid or GitHub (the Play Store version is outdated), and in Termux type:
          echo allow-external-apps=true >> ~/.termux/termux.properties && termux-reload-settings
    """.trimIndent(),
)

val IndonesianTerminalStrings = TerminalStrings(
    appName = "Terminal",
    banner = { android -> "Bilhaqtech Terminal · shell Android $android, berjalan sebagai launcher ini (tanpa root)" },
    helpHint = "Ketik 'help' untuk daftar perintah. Nama perintah CMD dan PowerShell juga bisa.",
    help = """
        Perintah bawaan
          help                 Tampilkan daftar ini
          cls, clear           Bersihkan layar
          history              Perintah yang diketik di jendela ini
          ipconfig             Alamat jaringan
          systeminfo, ver      Perangkat dan versi Android
          start <tautan|app>   Buka tautan di browser, atau aplikasi lewat nama atau paket
          gemini, opencode     Jalankan Gemini CLI atau opencode di Termux (dipasang saat pertama dipakai)
          termux, winlator     Buka terminal Linux atau penjalan program Windows
          exit                 Tutup terminal

        Nama CMD / PowerShell yang dipetakan ke perintah Android
          dir, Get-ChildItem   ls -la        type, Get-Content  cat
          copy, Copy-Item      cp            move, ren          mv
          del, Remove-Item     rm            md / rd            mkdir / rmdir
          tasklist             ps -A         findstr            grep
          cd (saja)            pwd           where              which

        Perintah lain dijalankan di shell Android (sh dengan toybox): ls, cat, grep, find,
        ps, top -n 1, df, du, getprop, pm list packages, am start, ping...

        Tombol: ↑/↓ riwayat · Tab melengkapi nama file · Ctrl+C menghentikan perintah ·
        Ctrl+L membersihkan · Ctrl+= / Ctrl+- ukuran teks
        Folder home (~) adalah penyimpanan pribadi launcher. Penyimpanan bersama ada di
        /sdcard, bisa dibaca setelah launcher diberi akses file.
    """.trimIndent(),
    shellExited = "[Shell berhenti. Tekan Enter untuk memulai yang baru.]",
    shellFailed = { "Shell tidak bisa dijalankan: $it" },
    startUsage = "Cara pakai: start <https://tautan | nama aplikasi | nama.paket>",
    notInstalled = { "$it belum terpasang. Unduh di Pengaturan > Aplikasi > Aplikasi Linux dan Windows." },
    ipconfigTitle = "Konfigurasi IP Android",
    noNetwork = "Tidak ada koneksi jaringan aktif.",
    interrupt = "Hentikan (Ctrl+C)",
    agentStarted = { "$it dijalankan di Termux. Saat pertama, semua yang dibutuhkan diunduh dulu (opencode juga memasang Debian, sekitar 500 MB), butuh beberapa menit." },
    agentPermission = """
        BDeck perlu izin untuk menjalankan perintah di Termux. Izinkan di dialog, lalu jalankan perintahnya lagi.
        Termux juga harus menerima perintah dari aplikasi lain, cukup sekali. Di Termux ketik:
          echo allow-external-apps=true >> ~/.termux/termux.properties && termux-reload-settings
    """.trimIndent(),
    runAgent = "Jalankan agent",
    agentHint = "Berjalan di Termux. Bisa juga ketik gemini / opencode.",
    agentAbout = { when (it) {
        TermuxAgents.Agent.GEMINI -> "Agen coding dari Google. Masuk dengan akun Google."
        TermuxAgents.Agent.OPENCODE -> "Agen coding open source untuk banyak penyedia AI."
    } },
    agentRefused = """
        Termux menolak perintahnya. Perbarui Termux dari F-Droid atau GitHub (versi Play Store sudah usang), lalu di Termux ketik:
          echo allow-external-apps=true >> ~/.termux/termux.properties && termux-reload-settings
    """.trimIndent(),
)

fun terminalStringsFor(language: AppLanguage): TerminalStrings = when (language) {
    AppLanguage.INDONESIAN -> IndonesianTerminalStrings
    else -> EnglishTerminalStrings
}
