package com.wasimaster.wmchroma

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.wasimaster.wmchroma.bridge.KeyboardPickLink
import com.wasimaster.wmchroma.ui.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) take(intent)
        Wiring.ready(this)
        setContent {
            AppRoot()
            KeyboardPickLink(this)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    /** A door into the app: a colour to edit, or a place to open. */
    private fun take(intent: Intent?) {
        intent ?: return
        // Any app can open this one with extras of its own making; ones that cannot be read
        // (a bad Parcelable throws up to Android 12) count as none.
        runCatching { intent.getStringExtra(EXTRA_EDIT) }.getOrNull()?.let { Wiring.pending.value = Pending.Edit(it) }
        runCatching { intent.getStringExtra(EXTRA_GO) }.getOrNull()?.let { Wiring.pending.value = Pending.Go(it) }
        runCatching { intent.removeExtra(EXTRA_EDIT) }
        runCatching { intent.removeExtra(EXTRA_GO) }
    }

    companion object {
        const val EXTRA_EDIT = "com.wasimaster.wmchroma.EDIT"
        const val EXTRA_GO = "com.wasimaster.wmchroma.GO"
    }
}
