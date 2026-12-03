// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GamutScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Slice
import com.wasimaster.wmchroma.engine.image.Slices
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.Fold
import com.wasimaster.wmchroma.ui.common.FoldPanes
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.channelName
import com.wasimaster.wmchroma.ui.common.channelScale
import com.wasimaster.wmchroma.ui.common.channelText
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.pickers.ChannelSlider
import com.wasimaster.wmchroma.ui.pickers.GamutModel
import com.wasimaster.wmchroma.ui.pickers.ModelWords
import com.wasimaster.wmchroma.ui.pickers.SliceView
import com.wasimaster.wmchroma.ui.pickers.SliceWords

/**
 * The gamut seen from its three sides, in OKLCH or CIE LCH: a graph for each coordinate, cut
 * through the colour in Pick, with that coordinate's slider under it. Colour fills what the
 * screen shows; lines mark where sRGB ends, and Display P3 and Rec. 2020 when asked for. After
 * the graphs the same thing stands as a model to turn, which the graphs are cuts through. On a
 * wide screen they stand side by side.
 *
 * Every graph and slider works on Pick's colour, so what is made here is there on the way back.
 */
@Composable
fun GamutScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val session = host.session
    val p = host.prefs
    val haptics = rememberHaptics()
    var lch by rememberSaveable { mutableStateOf(false) }
    var showP3 by rememberSaveable { mutableStateOf(true) }
    var showRec by rememberSaveable { mutableStateOf(false) }
    var showModel by rememberSaveable { mutableStateOf(true) }
    val space = if (lch) Space.LCH else Space.OKLCH
    val span = Slices.span(space, showRec)
    val colour = session.colour
    val outlines = listOfNotNull(Gamut.SRGB, Gamut.DISPLAY_P3.takeIf { showP3 }, Gamut.REC2020.takeIf { showRec })
    // A grey takes the hue the editor kept for it, so its sliders and graphs have somewhere to be.
    val inSpace = colour.to(space).let { s -> if (s.c3.isNaN()) s.with(2, session.hue) else s }
    val describe: (Colour) -> String = { Describe.plain(it) }
    // The editor's kept hue is OKLCH's, whichever space the graphs are in.
    fun keepHue(c: Colour) { c.oklch.c3.takeIf { !it.isNaN() }?.let { session.hue = it } }
    val preview: (Colour) -> Unit = { keepHue(it); session.preview(it) }
    val commit: (Colour) -> Unit = { keepHue(it); session.commit(it) }
    val words = SliceWords(
        "", stringResource(R.string.plane_lighter), stringResource(R.string.plane_darker),
        stringResource(R.string.plane_more), stringResource(R.string.plane_less),
        stringResource(R.string.wheel_hue_up), stringResource(R.string.wheel_hue_down),
    )
    val chips: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp).coachTarget("gamut-shown"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(!lch, { lch = false; haptics.tick() }, SegmentedButtonDefaults.itemShape(0, 2), icon = {}) { Text(stringResource(R.string.p_oklch)) }
                SegmentedButton(lch, { lch = true; haptics.tick() }, SegmentedButtonDefaults.itemShape(1, 2), icon = {}) { Text(stringResource(R.string.p_lch)) }
            }
            FilterChip(showP3, { showP3 = !showP3; haptics.tick() }, label = { Text(stringResource(R.string.gamut_edge_p3)) })
            FilterChip(showRec, { showRec = !showRec; haptics.tick() }, label = { Text(stringResource(R.string.gamut_rec2020)) })
            FilterChip(showModel, { showModel = !showModel; haptics.tick() }, label = { Text(stringResource(R.string.gamut_model)) })
        }
    }
    val note: @Composable (Slice) -> String = { slice ->
        stringResource(
            R.string.gamut_axes, channelName(space, slice.across), channelName(space, slice.up),
            channelName(space, slice.fixed), channelText(space, slice.fixed, inSpace[slice.fixed], p[S.precision]),
        )
    }
    val graph: @Composable (Slice, Int, Modifier) -> Unit = { slice, name, sizing ->
        SliceView(
            slice = slice, space = space, colour = inSpace, fallbackHue = session.hue,
            words = words.copy(name = stringResource(name)), describe = describe,
            modifier = sizing,
            span = span, outlines = outlines, useP3 = showP3,
            onChange = preview, onCommit = commit,
        )
    }
    val slider: @Composable (Int) -> Unit = { channel ->
        val channelSaid = channelName(space, channel)
        ChannelSlider(
            inSpace, channel, space.channels[channel].id.take(1).uppercase(), channelText(space, channel, inSpace[channel], p[S.precision]),
            spokenLabel = channelSaid, editLabel = stringResource(R.string.slider_type_value, channelSaid),
            scale = channelScale(space, channel),
            onChange = preview, onCommit = commit,
        )
    }
    val model: @Composable (Modifier) -> Unit = { sizing ->
        GamutModel(
            space = space, colour = inSpace, fallbackHue = session.hue,
            words = ModelWords(
                stringResource(R.string.gamut_model_name), stringResource(R.string.gamut_turn_left), stringResource(R.string.gamut_turn_right),
                stringResource(R.string.loupe_zoom_in), stringResource(R.string.loupe_zoom_out), stringResource(R.string.gamut_whole),
            ),
            modifier = sizing,
            span = span, useP3 = showP3,
        )
    }
    LabScaffold(stringResource(R.string.tool_gamut), onBack, guide = GAMUT_GUIDE, tour = GAMUT_TOUR, base = true) {
        val room = LocalRoom.current
        val fold = room.tabletop
        // Stood like a laptop, the graphs are side by side above the fold, and their sliders are
        // below it. Half a small foldable is too narrow for that, so there the cards scroll.
        if (fold != null && room.wide) FoldPanes(fold, above = {
            Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((channel, slice, name) in SIDES) Column(Modifier.weight(1f).fillMaxHeight().semantics { isTraversalGroup = true }) {
                    Text(channelName(space, channel), Modifier.padding(bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    graph(slice, name, Modifier.weight(1f).fillMaxWidth().then(if (channel == 0) Modifier.coachTarget("gamut-graph") else Modifier))
                }
                if (showModel) Column(Modifier.weight(1f).fillMaxHeight().semantics { isTraversalGroup = true }) {
                    Text(stringResource(R.string.gamut_model), Modifier.padding(bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    model(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                chips()
                Centred(max = 720.dp) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        for ((channel, slice, _) in SIDES) {
                            Text(note(slice), Modifier.padding(top = 4.dp), style = noteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            slider(channel)
                        }
                    }
                }
            }
        } else BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding()) {
            val fontScale = LocalDensity.current.fontScale
            val count = SIDES.size + if (showModel) 1 else 0
            val book = room.book
            // A wide window has as many graphs to a row as it can, and all of them in sight if they fit.
            val plan = if (!room.wide && book == null) null else graphPlan(
                width = if (book != null) minOf(book.start, book.end) * 2 else maxWidth,
                // The chips are above the cards, and some space is under them.
                height = maxHeight - 56.dp * maxOf(1f, fontScale) - 24.dp,
                count = count,
                // A card's own space, its slider, and up to three lines of words.
                around = 96.dp + 56.dp * fontScale,
                book = book != null,
            )
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                // Held like a book, they scroll on one side of the fold.
                Box(if (book != null) Modifier.width(book.start) else Modifier) { chips() }
                GraphGrid(plan?.columns ?: 1, book) {
                    for ((channel, slice, name) in SIDES) {
                        GraphCard(channelName(space, channel), note(slice), if (channel == 0) Modifier.coachTarget("gamut-graph") else Modifier) {
                            graph(slice, name, if (plan == null) Modifier.fillMaxWidth().aspectRatio(1.9f) else Modifier.fillMaxWidth().height(plan.height))
                            slider(channel)
                        }
                    }
                    if (showModel) GraphCard(stringResource(R.string.gamut_model), stringResource(R.string.gamut_model_note)) {
                        // It has no slider, so it is taller by one.
                        model(if (plan == null) Modifier.fillMaxWidth().aspectRatio(1.2f) else Modifier.fillMaxWidth().height(plan.height + 48.dp))
                    }
                }
            }
        }
    }
}

/** Lightness, chroma and hue in turn: each has a graph that holds one of the others still. */
private val SIDES = listOf(
    Triple(0, Slice.HUE, R.string.slice_name_lc),
    Triple(1, Slice.LIGHTNESS, R.string.slice_name_hc),
    Triple(2, Slice.CHROMA, R.string.slice_name_hl),
)

/** The space at each end of a row of cards, besides the cards' own. */
private val GRID_EDGE = 10.dp

/** How many cards go side by side, and how tall their graphs are. */
internal data class GraphPlan(val columns: Int, val height: Dp)

/**
 * Lays out [count] cards in a window [width] by [height], each with [around] besides its graph:
 * the way that shows the biggest graphs with every card in sight. Where none does, it is two to a
 * row, scrolling, each card in sight whole if it can be. Held like a [book], it is always two,
 * one to a side.
 */
internal fun graphPlan(width: Dp, height: Dp, count: Int, around: Dp, book: Boolean): GraphPlan {
    val across = width - GRID_EDGE * 2
    // A card has 6dp around it and 12dp inside, on both sides.
    fun graphWidth(columns: Int) = across / columns - 36.dp
    val ways = if (book) listOf(2) else (2..4).filter { it <= count && across / it >= 280.dp }.ifEmpty { listOf(1) }
    val whole = ways.map { GraphPlan(it, minOf(height / ((count + it - 1) / it) - around, graphWidth(it))) }.filter { it.height >= 140.dp }
    // Past twice its height, more width shows no more of a graph.
    whole.maxByOrNull { minOf(graphWidth(it.columns), it.height * 2).value * it.height.value }?.let { return it }
    return GraphPlan(ways.first(), minOf(graphWidth(ways.first()) / 1.9f, height - around).coerceAtLeast(140.dp))
}

/**
 * Cards in [columns], read row by row, each row as tall as its tallest. A last card with space
 * beside it fills that too. Held like a [book], there are two columns, clear of the fold. The
 * cards keep their place in the composition however many columns there are, so none is made again.
 */
@Composable
private fun GraphGrid(columns: Int, book: Fold?, cards: @Composable () -> Unit) {
    Layout(cards, Modifier.fillMaxWidth()) { measurables, constraints ->
        val width = constraints.maxWidth
        val edge = GRID_EDGE.roundToPx()
        val inner = (width - edge * 2).coerceAtLeast(0)
        // Where each column starts and ends.
        val starts = if (book != null) listOf(edge, (book.start + book.gap).roundToPx()) else List(columns) { edge + inner * it / columns }
        val ends = if (book != null) listOf(book.start.roundToPx(), width - edge) else List(columns) { edge + inner * (it + 1) / columns }
        val rows = measurables.chunked(starts.size).map { row ->
            row.mapIndexed { i, card ->
                val last = i == row.lastIndex && book == null
                // For a moment as the window changes, the fold can still be where it was.
                starts[i] to card.measure(Constraints.fixedWidth(((if (last) ends.last() else ends[i]) - starts[i]).coerceAtLeast(0)))
            }
        }
        layout(width, rows.sumOf { row -> row.maxOf { it.second.height } }) {
            var y = 0
            for (row in rows) {
                for ((x, card) in row) card.placeRelative(x, y)
                y += row.maxOf { it.second.height }
            }
        }
    }
}

@Composable
private fun noteStyle() = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum")

/** One graph with what goes under it, on a card of its own: its name, and a line on what it shows. */
@Composable
private fun GraphCard(title: String, note: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth().padding(6.dp),
        shape = SquircleShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, Modifier.padding(horizontal = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            Text(
                note, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                style = noteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}
