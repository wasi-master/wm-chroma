// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/TrayPut.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.wasimaster.wmchroma.res.stringResource
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.AppHost
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FindReplace
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.VerticalAlignBottom
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.VerticalAlignTop

/** Where colours go when they are sent to the tray. */
enum class TrayPlace { END, START, REPLACE }

/**
 * Puts [colours] in the tray at [place], keeping [names] where there are any, and says so.
 * Replacing offers the old tray back through Undo.
 */
fun AppHost.putInTray(colours: List<Colour>, place: TrayPlace, names: List<String> = emptyList()) {
    if (colours.isEmpty()) return
    when (place) {
        TrayPlace.END -> {
            write { store.addSwatches(store.trayId, colours, names) }
            say(context.getString(R.string.added_to_tray))
        }
        TrayPlace.START -> {
            write { colours.forEachIndexed { i, c -> store.addSwatch(store.trayId, c, names.getOrNull(i).orEmpty(), at = i) } }
            say(context.getString(R.string.added_to_tray))
        }
        TrayPlace.REPLACE -> change(context.getString(R.string.tray_replaced)) { store.replaceSwatches(store.trayId, colours) }
    }
}

/**
 * The three ways into the tray, as menu lines: after what is there, before it, or instead of
 * it. [colours] is read when a line is chosen, so it is always the current set; [after] runs
 * once they are in (recording them in history, say).
 */
@Composable
fun trayEntries(colours: () -> List<Colour>, names: () -> List<String> = { emptyList() }, after: (List<Colour>) -> Unit = {}): List<MenuEntry> {
    val host = LocalHost.current
    fun go(place: TrayPlace) {
        val cs = colours()
        host.putInTray(cs, place, names())
        after(cs)
    }
    return listOf(
        MenuEntry.Item(stringResource(R.string.tray_at_end), Icons.Outlined.VerticalAlignBottom) { go(TrayPlace.END) },
        MenuEntry.Item(stringResource(R.string.tray_at_start), Icons.Outlined.VerticalAlignTop) { go(TrayPlace.START) },
        MenuEntry.Item(stringResource(R.string.tray_replace), Icons.Outlined.FindReplace) { go(TrayPlace.REPLACE) },
    )
}

/** [trayEntries] under one menu line, for a menu that has other things in it too. */
@Composable
fun trayMenu(
    colours: () -> List<Colour>,
    names: () -> List<String> = { emptyList() },
    label: String = stringResource(R.string.add_all_to_tray),
    enabled: Boolean = true,
    after: (List<Colour>) -> Unit = {},
): MenuEntry = MenuEntry.Sub(label, Icons.Outlined.Inventory2, enabled, trayEntries(colours, names, after))

/**
 * A button that sends colours to the tray: pressing it asks where they go, the same three
 * choices every other way into the tray offers. [button] draws the button around its click.
 */
@Composable
fun TrayButton(
    colours: () -> List<Colour>,
    modifier: Modifier = Modifier,
    names: () -> List<String> = { emptyList() },
    after: (List<Colour>) -> Unit = {},
    button: @Composable (onClick: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        button { open = true }
        NestedMenu(open, { open = false }, trayEntries(colours, names, after))
    }
}
