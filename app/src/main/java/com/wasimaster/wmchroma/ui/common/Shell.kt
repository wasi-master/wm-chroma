package com.wasimaster.wmchroma.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.wasimaster.wmchroma.Pending
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.shell.ShellAccess
import com.wasimaster.wmchroma.ui.LocalHost

/** Shizuku has allowed WM Chroma, or Use root is on and `su` is there: shell commands can run. */
@Composable
fun rememberShellReady(): Boolean {
    val granted by ShellAccess.shizukuGranted.collectAsState()
    val root = LocalHost.current.prefs[S.root]
    val su = remember(root) { root && ShellAccess.suPresent }
    return granted || su
}

/** Opens the System settings page over the current screen, for a row that needs the shell. */
fun openSystemSettings() {
    Wiring.pending.value = Pending.Open("settings/system")
}
