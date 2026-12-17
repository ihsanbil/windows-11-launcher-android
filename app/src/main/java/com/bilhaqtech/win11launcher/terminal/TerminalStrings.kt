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
)

fun terminalStringsFor(language: AppLanguage): TerminalStrings = when (language) {
    AppLanguage.INDONESIAN -> IndonesianTerminalStrings
    else -> EnglishTerminalStrings
}
