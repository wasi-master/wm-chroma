// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/AppHost.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui

import kotlin.concurrent.Volatile
import com.wasimaster.wmchroma.compat.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.wasimaster.wmchroma.compat.LocalContext
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.data.Undo
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.state.Session
import com.wasimaster.wmchroma.ui.kit.DragState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What the colour detail sheet shows: a colour, the saved swatch it is (if any), and the key of
 * the swatch it flew from, so it can fly back.
 */
@Immutable
/** A tool slot waiting for a captured colour: [key] names the slot, [label] says where it goes. */
data class Collect(val key: String, val label: String)

data class DetailTarget(val colour: Colour, val swatchId: Long? = null, val key: String? = null)

/**
 * What every screen shares: the settings, the store, the session, the one drag in flight, the
 * one detail sheet, and the one place a message or an undo is offered. Held once at the root
 * and handed down through [LocalHost].
 */
@Stable
class AppHost(val context: Context, val prefs: PrefStore, val store: ChromaStore, val session: Session, val scope: CoroutineScope) {
    val snackbar = SnackbarHostState()
    val drag = DragState()

    var detail by mutableStateOf<DetailTarget?>(null)
        private set

    fun openDetail(colour: Colour, swatchId: Long? = null, key: String? = null) {
        detail = DetailTarget(colour, swatchId, key)
    }

    /**
     * Whether the sheet's swatch flies back to where it came from as the sheet closes. False
     * when the close moves on elsewhere (to Pick) or takes that swatch away (a delete).
     */
    var detailFliesHome = true
        private set

    fun closeDetail(flyHome: Boolean = true) {
        detailFliesHome = flyHome
        detail = null
    }

    /** Shows [label] with an Undo button; [undo] runs if it is pressed in time. */
    fun offerUndo(label: String, undo: Undo) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val seconds = prefs[S.undoSeconds]
            val result = withTimeoutOrNull(undoMillis(seconds * 1000L)) {
                snackbar.showSnackbar(label, context.getString(R.string.undo), withDismissAction = true, duration = SnackbarDuration.Indefinite)
            }
            if (result == null) snackbar.currentSnackbarData?.dismiss()
            if (result == SnackbarResult.ActionPerformed) withContext(Dispatchers.Default) { undo.run() }
        }
    }

    /**
     * How long Undo stays up: the person's setting, or longer if Android's "Time to take action"
     * asks for more. An Undo is text and a button, so both flags.
     */
    private fun undoMillis(ms: Long): Long = ms

    /** Runs a store change off the main thread and offers to take it back. */
    fun change(label: String, block: () -> Undo) {
        scope.launch {
            val undo = withContext(Dispatchers.Default) { block() }
            offerUndo(label, undo)
        }
    }

    /** Runs a store write off the main thread. */
    fun write(block: () -> Unit) {
        Wiring.io.launch { runCatching(block) }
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
    fun copy(text: String, label: String = context.getString(R.string.clip_colour)) {
        Wiring.platform.copyText(text)
        say(context.getString(R.string.copied_value, text))
    }

    /** Adds [c] to the end of the tray, or at [index]. */
    fun addToTray(c: Colour, index: Int? = null) = write { store.addSwatch(store.trayId, c, at = index) }

    /** The Lab's own colours: a base and a set, shared by every tool and kept between visits. */
    val lab by lazy { com.wasimaster.wmchroma.ui.lab.LabColours(this) }

    /**
     * A tool waiting for a colour from the camera, a photo or the screen. The capture screen
     * offers to send its colour back instead of to Pick; [deliver] hands it over.
     */
    var collecting by mutableStateOf<Collect?>(null)

    /** The colour a capture screen sent back, and which tool slot asked for it, until taken. */
    var collected by mutableStateOf<Pair<String, Colour>?>(null)

    /** Sends [c] to the tool that asked for a colour; false when none is waiting. */
    fun deliver(c: Colour): Boolean {
        val k = collecting ?: return false
        collected = k.key to c
        collecting = null
        return true
    }

    /** Records a pick in history, as the person's settings allow. */
    fun remember(c: Colour, source: Source, ref: String = "") {
        if (source != Source.EDITOR && source != Source.PASTE && !prefs[S.historyFromCapture]) return
        val coalesce = if (prefs[S.historyCoalesce]) 60_000L else 0L
        val limit = prefs[S.historyLimit]
        write { store.addHistory(c, source, ref, coalesce, limit) }
    }
}

val LocalHost = staticCompositionLocalOf<AppHost> { error("No AppHost") }

/** The host of the window opened last, for doors that arrive outside composition (tests, tiles). */
@Volatile var lastHost: AppHost? = null
    internal set

@Composable
fun rememberAppHost(scope: CoroutineScope): AppHost {
    val context = LocalContext.current
    return remember { AppHost(context, Wiring.prefs, Wiring.store, Wiring.session, scope).also { lastHost = it } }
}
