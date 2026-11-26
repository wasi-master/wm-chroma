package com.wasimaster.wmchroma

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.wasimaster.wmchroma.bridge.PickContract
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.pick.PickForResult
import kotlinx.coroutines.launch

/**
 * The door other apps use to have a colour picked: started for a result with
 * [PickContract.ACTION_PICK_COLOR] (or the OpenIntents action), it shows WM Chroma's picker and
 * the person's saved colours, and hands back the one chosen. Nothing is sent anywhere else, and
 * the colour in Pick is left as it was. See [PickContract] for what goes in and out.
 */
class PickColourActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val request = PickContract.request(intent)
        val start = request.initial ?: Wiring.session(this).committed.let { if (request.alpha) it else it.copy(alpha = 1.0) }
        val caller = callerLabel()
        setContent {
            PickForResult(start, request.alpha, request.title, caller, onUse = { done(it, request.alpha) }, onCancel = { setResult(RESULT_CANCELED); finish() })
        }
    }

    /** The name of the app that asked, when it asked for a result; null when it cannot be told. */
    private fun callerLabel(): String? {
        val pkg = callingActivity?.packageName ?: return null
        if (pkg == packageName) return null
        return runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
    }

    private fun done(c: Colour, alpha: Boolean) {
        val prefs = Wiring.prefs(this)
        val name = when (prefs[S.names]) {
            "off" -> null
            "css" -> Wiring.cssNames.nearest(c).firstOrNull()?.name
            else -> { Wiring.loadNames(this); Wiring.names.value.nearest(c).firstOrNull()?.name }
        }
        // Picked in the picker, so it goes into history as any pick in the editor does.
        val store = Wiring.store(this)
        val coalesce = if (prefs[S.historyCoalesce]) 60_000L else 0L
        val limit = prefs[S.historyLimit]
        Wiring.io.launch { runCatching { store.addHistory(c, Source.EDITOR, "", coalesce, limit) } }
        setResult(RESULT_OK, PickContract.result(c, alpha, name))
        finish()
    }
}
