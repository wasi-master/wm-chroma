package com.wasimaster.wmchroma.shell;

import android.os.ParcelFileDescriptor;

/**
 * The Shizuku user service: a process Shizuku starts as the shell user (or root, under Sui or a
 * root-started Shizuku) from this APK. See ShellUserService.
 */
interface IShellService {
    /** Shizuku's own teardown call; the transaction code is Shizuku's. */
    void destroy() = 16777114;

    /**
     * Runs one `sh -c` command. Returns the exit code on the first line, then stdout and stderr
     * together, at most 64 KiB.
     */
    String exec(String command) = 1;

    /**
     * Runs one `sh -c` command and hands back the read end of a pipe carrying its stdout,
     * uncapped: for binary output such as `screencap`. Null when it failed to start.
     */
    ParcelFileDescriptor execStream(String command) = 2;
}
