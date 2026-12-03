// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ChartStage.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.NestedMenu
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DarkMode
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Info
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LightMode
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility

// The grounds never follow the theme: a chart looks the same whatever it is.
private val LIGHT_GROUND = Color(0xFFFFFFFF)
private val DARK_GROUND = Color(0xFF17181A)

/** The narrowest a colour of the strip gets before the strip takes another row. */
private val LEAST_WIDE = 48.dp

/** A sign on one of the colours, and what it means in words. */
internal class ChartMark(val icon: ImageVector, val text: String)

/** The [locked] places of the categories, and how to change or lock one while they are [ready]. */
internal class ChartPlaces(val locked: Set<Int>, val ready: Boolean, val onEdit: (Int) -> Unit, val onLock: (Int) -> Unit)

/**
 * [colours] as a chart that fills its room, with the buttons that change it along its top. It is
 * on a light ground or a [dark] one, or with [both] on one of each, side by side. [empty] shows
 * while there are no colours. [onCredit], when given, puts ColorBrewer's name on the chart.
 */
@Composable
internal fun ChartPicture(
    colours: List<Colour>,
    look: ChartLook,
    type: ChartType,
    dark: Boolean,
    both: Boolean,
    numbers: Boolean,
    empty: String,
    onType: (ChartType) -> Unit,
    onDark: (Boolean) -> Unit,
    onCredit: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotion.current
    val fills: List<State<Color>> = colours.mapIndexed { i, c ->
        key(i) { animateColorAsState(c.shown(), motion.glide(), label = "sample") }
    }
    val grounds = if (both) listOf(false, true) else listOf(dark)
    Row(modifier.fillMaxWidth()) {
        grounds.forEachIndexed { k, onDarkGround ->
            val ground by animateColorAsState(if (onDarkGround) DARK_GROUND else LIGHT_GROUND, motion.glide(), label = "ground")
            val ink = contentOn(ground)
            Column(Modifier.weight(1f).fillMaxHeight().background(ground)) {
                CompositionLocalProvider(LocalContentColor provides ink) {
                    // In a large font the credit and the ground's button go on to a line of their own.
                    FlowRow(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        if (k == 0) ChartTypes(type, ink, onType)
                        if (k == grounds.lastIndex) Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onCredit != null) CreditButton(ink, onCredit)
                            if (!both) IconButton(onClick = { onDark(!dark) }) {
                                Icon(if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, stringResource(if (dark) R.string.chart_show_light else R.string.chart_show_dark))
                            }
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
                    if (colours.isNotEmpty()) {
                        Crossfade(type, Modifier.fillMaxWidth().heightIn(max = 440.dp).fillMaxHeight(), motion.fadeIn(), label = "chart") { t ->
                            SampleChart(t, fills, look, onDarkGround, ink, numbers, Modifier.fillMaxSize())
                        }
                    } else if (k == 0) Text(empty, style = MaterialTheme.typography.bodyLarge, color = ink, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** The kinds of chart. The one showing has an outline round it. */
@Composable
private fun ChartTypes(type: ChartType, ink: Color, onType: (ChartType) -> Unit) {
    Row(Modifier.selectableGroup()) {
        for (t in ChartType.entries) {
            val on = t == type
            val shape = SquircleShape(12.dp)
            Box(Modifier.size(48.dp).clip(shape).selectable(on, role = Role.RadioButton) { onType(t) }, contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(40.dp).then(if (on) Modifier.background(ink.copy(alpha = 0.1f), shape).border(1.5.dp, ink, shape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { Icon(t.icon, stringResource(t.label), tint = ink) }
            }
        }
    }
}

/** Where the Library's schemes come from, as a chart names its source: tap for the full credit. */
@Composable
private fun CreditButton(ink: Color, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).clip(SquircleShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.chart_brewer_open), onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Info, null, Modifier.padding(end = 6.dp).size(18.dp), tint = ink)
        Text(stringResource(R.string.chart_brewer), style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
    }
}

/**
 * The [colours] touching, each with its place and its [marks]. They share as many rows as keep
 * each wide enough for a finger in the [room] there is. A tap opens a colour's details, or with
 * [places] a menu that can change or lock it as well.
 */
@Composable
internal fun ChartStrip(colours: List<Colour>, marks: Map<Int, List<ChartMark>>, places: ChartPlaces?, room: Dp, modifier: Modifier = Modifier) {
    if (colours.isEmpty()) {
        Box(modifier.fillMaxWidth().height(56.dp).background(LocalChromaColors.current.surround))
        return
    }
    val most = (room / LEAST_WIDE).toInt().coerceAtLeast(1)
    val rows = (colours.size + most - 1) / most
    val perRow = (colours.size + rows - 1) / rows
    // Room for a number and the signs under it, however large the text.
    val words = with(LocalDensity.current) { 20.sp.toDp() } + 20.dp
    val tall = maxOf(if (rows == 1) 56.dp else 48.dp, words)
    Column(modifier.fillMaxWidth().animateContentSize(LocalMotion.current.glide())) {
        for (row in colours.indices.chunked(perRow)) Row(Modifier.fillMaxWidth().height(tall)) {
            for (i in row) key(i) { StripColour(i, colours[i], marks[i].orEmpty(), places, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

@Composable
private fun StripColour(place: Int, colour: Colour, marks: List<ChartMark>, places: ChartPlaces?, modifier: Modifier) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val fill by animateColorAsState(colour.shown(), LocalMotion.current.glide(), label = "chart-colour")
    val ink = contentOn(fill)
    val said = stringResource(R.string.chart_place_said, place + 1, spoken(host.prefs, colour, nameOf(colour)))
    val state = marks.joinToString(". ") { it.text }
    val details = stringResource(R.string.open_details)
    val on = places != null && place in places.locked
    val change = stringResource(R.string.chart_change_place, place + 1)
    val lock = stringResource(if (on) R.string.chart_unlock_place else R.string.chart_lock_place, place + 1)
    val tap = if (places == null) details else stringResource(R.string.lab_set_options)
    val spot = rememberFlightSpot()
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            Modifier.fillMaxSize().flightSwatch(spot, 0.dp).flightPress(spot, colour).background(fill)
                .clickable(role = Role.Button, onClickLabel = tap) {
                    haptics.click()
                    if (places == null) host.openDetail(colour) else menu = true
                }
                .semantics {
                    contentDescription = said
                    if (state.isNotEmpty()) stateDescription = state
                    // What the menu offers, without opening it.
                    if (places != null && places.ready) customActions = listOf(
                        CustomAccessibilityAction(change) { places.onEdit(place); true },
                        CustomAccessibilityAction(lock) { places.onLock(place); true },
                    )
                },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${place + 1}", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = ink, maxLines = 1)
            if (marks.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (m in marks) Icon(m.icon, null, Modifier.size(16.dp), tint = ink)
            }
        }
        if (places != null) NestedMenu(menu, { menu = false }, listOf(
            MenuEntry.Item(details, Icons.Outlined.Visibility) { host.openDetail(colour) },
            MenuEntry.Item(change, Icons.Outlined.Edit, enabled = places.ready) { places.onEdit(place) },
            MenuEntry.Item(lock, if (on) Icons.Outlined.LockOpen else Icons.Outlined.Lock, enabled = places.ready) { places.onLock(place) },
        ))
    }
}
