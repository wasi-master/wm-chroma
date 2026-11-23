package com.wasimaster.wmchroma.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.state.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What every screen shares: the settings, the session, and the one place a message or an
 * undo is offered. Held once at the root and handed down through [LocalHost].
 */
@Stable
class AppHost(val context: Context, val prefs: PrefStore, val session: Session, val scope: CoroutineScope) {
    val snackbar = SnackbarHostState()

    /** Shows [label] with an Undo button; [undo] runs if it is pressed in time. */
    fun offerUndo(label: String, undo: suspend () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val seconds = prefs[S.undoSeconds]
            val result = withTimeoutOrNull(seconds * 1000L) {
                snackbar.showSnackbar(label, context.getString(R.string.undo), withDismissAction = true, duration = SnackbarDuration.Indefinite)
            }
            if (result == null) snackbar.currentSnackbarData?.dismiss()
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun say(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text, duration = SnackbarDuration.Short)
        }
    }

    /**
     * Puts [text] on the clipboard. Android 13 and later show their own confirmation, so the
     * app says nothing there; below that it says what was copied.
     */
    fun copy(text: String, label: String = "Colour") {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(label, text)
        cm.setPrimaryClip(clip)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) say(context.getString(R.string.copied_value, text))
    }
}

val LocalHost = staticCompositionLocalOf<AppHost> { error("No AppHost") }

@Composable
fun rememberAppHost(scope: CoroutineScope): AppHost {
    val context = LocalContext.current
    return remember { AppHost(context.applicationContext, Wiring.prefs(context), Wiring.session(context), scope) }
}
