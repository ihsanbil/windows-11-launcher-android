package com.bilhaqtech.win11launcher;

/** Runs shell commands as the ADB shell user, inside the process Shizuku starts for the desktop. */
interface IShellService {
    /** Shizuku calls this to stop the service; the number is the one Shizuku reserves for it. */
    void destroy() = 16777114;

    /** Runs one command with sh -c and returns its output (stdout, then stderr). */
    String exec(String command) = 1;
}
