package com.wasimaster.wmchroma.tiles

import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.wasimaster.wmchroma.MainActivity
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ScreenPickActivity
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.formatOptions

/**
 * Whether the Pick tile is in Quick Settings. Android has no call that answers this, so the tile
 * says so itself: when it is added, when it is removed, and each time the shade shows it. A tile
 * added before this was kept is learned the first time the shade opens or Add tile is tapped.
 */
object PickTileState {
    private const val FILE = "tiles"
    private const val KEY = "pick_added"
    @Volatile private var state: MutableState<Boolean>? = null

    private fun state(context: Context): MutableState<Boolean> = state ?: synchronized(this) {
        state ?: mutableStateOf(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)).also { state = it }
    }

    /** Read in a composable, it redraws when the tile is added or removed. */
    fun added(context: Context): Boolean = state(context).value

    fun set(context: Context, added: Boolean) {
        val s = state(context)
        if (s.value == added) return
        s.value = added
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, added).apply()
    }
}

/** Quick Settings: pick a colour from whatever is on screen. */
class PickTileService : TileService() {
    override fun onTileAdded() = PickTileState.set(this, true)

    override fun onTileRemoved() = PickTileState.set(this, false)

    override fun onStartListening() {
        PickTileState.set(this, true)
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        val i = Intent(this, ScreenPickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(i)
        }
    }
}

/** Quick Settings: open the camera meter, ready to read a colour off whatever it points at. */
class CameraTileService : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        val i = Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_GO, "capture/camera")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 1, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(i)
        }
    }
}

/** Quick Settings: copy the colour last in the editor, in the person's copy format. */
class CopyTileService : TileService() {
    override fun onStartListening() {
        val c = Wiring.session(this).committed
        val text = copyFormat(Wiring.prefs(this)).write(c, formatOptions(Wiring.prefs(this)))
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) subtitle = text
            // The subtitle is a value to look at; read aloud it would be spelt out, so say the colour instead.
            if (Build.VERSION.SDK_INT >= 30) stateDescription = com.wasimaster.wmchroma.widget.said(this@CopyTileService, c)
            updateTile()
        }
    }

    override fun onClick() {
        val c = Wiring.session(this).committed
        val text = copyFormat(Wiring.prefs(this)).write(c, formatOptions(Wiring.prefs(this)))
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(getString(R.string.clip_colour), text))
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, getString(R.string.copied_value, text), Toast.LENGTH_SHORT).show()
    }
}
