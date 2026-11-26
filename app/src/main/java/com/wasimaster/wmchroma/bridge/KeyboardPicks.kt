package com.wasimaster.wmchroma.bridge

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.Collect
import com.wasimaster.wmchroma.ui.lastHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull

/**
 * A colour picked from the screen for WM Keyboard. The keyboard opens the pick with a token; the
 * colour waits here, on disk so a restarted process still has it, until the keyboard collects it
 * with the same token. Nothing waits longer than [ChromaWire.PICK_WAIT_MS].
 */
object KeyboardPicks {
    private const val FILE = "keyboard_pick"
    private const val TOKEN = "token"
    private const val SINCE = "since"
    private const val COLOUR = "colour"

    /** The slot the capture screens send to while the keyboard waits. */
    const val COLLECT_KEY = "wm_keyboard"

    private val _waiting = MutableStateFlow<String?>(null)
    /** The token of a pick the keyboard asked for and has not had yet. */
    val waiting: StateFlow<String?> = _waiting

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** The keyboard asked for a pick: whatever is picked next goes to it. */
    fun begin(context: Context, token: String) {
        prefs(context).edit().clear().putString(TOKEN, token.take(64)).putLong(SINCE, System.currentTimeMillis()).apply()
        _waiting.value = token
    }

    /** An ordinary pick: the next colour is the person's own, not the keyboard's. */
    fun cancel(context: Context) {
        // A colour already picked stays for the keyboard to collect; only an open wait ends.
        if (prefs(context).getString(COLOUR, null) == null) prefs(context).edit().clear().apply()
        _waiting.value = null
    }

    /** Whether a pick now belongs to the keyboard. */
    fun active(context: Context): Boolean = token(context) != null && prefs(context).getString(COLOUR, null) == null

    /** After a restart: a wait the keyboard started before the process died is still open. */
    fun restore(context: Context) {
        if (_waiting.value == null && active(context)) _waiting.value = token(context)
    }

    /** A test's stand-in for the process dying: the file stays, the memory goes. */
    @androidx.annotation.VisibleForTesting
    internal fun cancelInMemoryForTest() { _waiting.value = null }

    private fun token(context: Context): String? {
        val p = prefs(context)
        val t = p.getString(TOKEN, null) ?: return null
        if (System.currentTimeMillis() - p.getLong(SINCE, 0) > ChromaWire.PICK_WAIT_MS) {
            p.edit().clear().apply()
            _waiting.value = null
            return null
        }
        return t
    }

    /** The colour for the keyboard; true when it was waiting for one. */
    fun done(context: Context, c: Colour): Boolean {
        if (!active(context)) return false
        prefs(context).edit().putString(COLOUR, ColourText.encode(c)).apply()
        _waiting.value = null
        return true
    }

    sealed interface Taken {
        data class Picked(val colour: Colour) : Taken
        data object Waiting : Taken
        data object None : Taken
    }

    /** Hands the colour picked for [token] over, once. */
    fun take(context: Context, token: String): Taken {
        val mine = token(context)
        if (mine == null || mine != token) return Taken.None
        val c = prefs(context).getString(COLOUR, null)?.let(ColourText::decode) ?: return Taken.Waiting
        prefs(context).edit().clear().apply()
        return Taken.Picked(c)
    }
}

/**
 * While the keyboard waits, the capture screens offer to send their colour to it, as they do for
 * a Lab tool. Once a colour is sent, WM Chroma steps back so the app being typed in comes back
 * with the keyboard over it.
 */
@Composable
fun KeyboardPickLink(activity: Activity) {
    LaunchedEffect(Unit) { KeyboardPicks.restore(activity) }
    val waiting by KeyboardPicks.waiting.collectAsState()
    val host = lastHost ?: return
    val label = stringResource(R.string.keyboard_collect_label)
    LaunchedEffect(waiting) {
        if (waiting != null) {
            host.collecting = Collect(KeyboardPicks.COLLECT_KEY, label)
            delay(ChromaWire.PICK_WAIT_MS)
            KeyboardPicks.cancel(activity)
        } else if (host.collecting?.key == KeyboardPicks.COLLECT_KEY) {
            host.collecting = null
        }
    }
    LaunchedEffect(host) {
        snapshotFlow { host.collected }.filterNotNull().collect { (key, c) ->
            if (key != KeyboardPicks.COLLECT_KEY) return@collect
            host.collected = null
            if (KeyboardPicks.done(activity, c)) activity.moveTaskToBack(true)
        }
    }
}
