// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ScaleScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.ui.semantics.Role
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Scale
import com.wasimaster.wmchroma.engine.make.Step
import com.wasimaster.wmchroma.engine.make.UiScale
import com.wasimaster.wmchroma.engine.make.UiUse
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.FoldPanes
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.TrayButton
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.sideGutter
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Opacity
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import kotlin.math.abs
import kotlin.math.roundToInt

/** What each of the twelve steps is for, in the order of [UiUse]. */
private val UI_USES = listOf(
    R.string.sc_ui_app, R.string.sc_ui_subtle, R.string.sc_ui_component, R.string.sc_ui_hover, R.string.sc_ui_active,
    R.string.sc_ui_border_subtle, R.string.sc_ui_border, R.string.sc_ui_border_strong,
    R.string.sc_ui_solid, R.string.sc_ui_solid_hover, R.string.sc_ui_text_low, R.string.sc_ui_text_high,
)

/** The ratio [use] is promised at least, for the steps that are promised one. */
private fun targetOf(use: UiUse): Double = when (use) {
    UiUse.HIGH_TEXT -> UiScale.HIGH_TEXT
    UiUse.LOW_TEXT -> UiScale.LOW_TEXT
    else -> UiScale.STRONG_BORDER
}

/** The sheets this screen opens, by the name the open one is kept under. */
private const val SHEET_STEP = "step"
private const val SHEET_DRIFT = "drift"
private const val SHEET_OVER = "over"

/** The slot a captured background colour comes back to. */
private const val OVER_KEY = "scale-over"

/** The least height of a step's band, so a finger can hit it. */
private val BAND = 48.dp

/**
 * Ramps built from the editor's colour, as a ladder of touching bands: a Tailwind-style 50 to
 * 950 scale that keeps the hue in OKLCH (or lets it drift), with the colour at its nearest step
 * or one chosen for it; twelve steps named by their job; tints, shades and tones; and the steps
 * that reach set contrast ratios on white or black. The ladder stays in view, and each kind
 * brings only its own options. A tap on a step opens its details. Holding one, or the menu,
 * opens the see-through colour that looks the same over a background.
 */
@Composable
fun ScaleScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val base = host.lab.base
    var kind by rememberSaveable { mutableStateOf("tailwind") }
    var n by rememberSaveable { mutableIntStateOf(6) }
    var onDark by rememberSaveable { mutableStateOf(false) }
    var pin by rememberSaveable { mutableStateOf<Int?>(null) }
    var drift by rememberSaveable { mutableFloatStateOf(0f) }
    var uiDark by rememberSaveable { mutableStateOf(false) }
    // The transparent version's options live here, so closing its sheet keeps them.
    var picked by rememberSaveable(kind) { mutableStateOf<Int?>(null) }
    var ground by rememberSaveable { mutableStateOf("white") }
    var ownText by rememberSaveable { mutableStateOf<String?>(null) }
    val own = remember(ownText) { ownText?.let { ColourText.decode(it) } }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    // Only a new whole degree makes the scale again, not every move of the slider.
    val turn by remember { derivedStateOf { wholeTurn(drift) } }
    val ui = remember(base, kind, uiDark) { if (kind == "ui") UiScale.of(base, uiDark) else null }
    val uiNames = UI_USES.mapIndexed { i, use -> stringResource(R.string.sc_ui_step, i + 1, stringResource(use)) }
    val scale: List<Step> = remember(base, kind, n, onDark, pin, turn, ui, uiNames) {
        when (kind) {
            "ui" -> ui?.steps.orEmpty().mapIndexed { i, c -> Step(uiNames[i], c, ui?.baseUsed == true && i == UiUse.SOLID.ordinal) }
            "tints" -> Scale.tints(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "shades" -> Scale.shades(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "tones" -> Scale.tones(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "contrast" -> Scale.byContrast(base, if (onDark) Colour.Black else Colour.White, listOf(1.5, 2.0, 3.0, 4.5, 7.0, 10.0, 14.0))
            else -> Scale.tailwind(base, pin = pin, drift = turn.toDouble())
        }
    }
    val check = remember(base, kind, pin, scale) { pin?.takeIf { kind == "tailwind" }?.let { PinCheck(base, it, scale) } }
    val notes: List<ScaleNote> = when (kind) {
        "ui" -> if (ui == null) emptyList() else uiNotes(ui, base)
        "contrast" -> contrastNotes(scale, onDark)
        "tailwind" -> scale.indices.map { i -> if (check != null && i == pin) pinNote(check) else NO_NOTE }
        else -> emptyList()
    }
    val saved = stringResource(R.string.scale_saved)
    val title = stringResource(R.string.scale_title, Formats.Hex.write(base))
    val kinds = listOf("tailwind" to R.string.scale_tailwind, "ui" to R.string.sc_ui, "tints" to R.string.scale_tints, "shades" to R.string.scale_shades, "tones" to R.string.scale_tones, "contrast" to R.string.sc_contrast)

    fun setGround(c: Colour) { ownText = ColourText.encode(c.copy(alpha = 1.0)); ground = "own" }

    val menu = listOf(MenuEntry.Item(stringResource(R.string.sc_over), Icons.Outlined.Opacity) { sheet = SHEET_OVER })
    LabScaffold(stringResource(R.string.tool_scale), onBack, guide = SCALE_GUIDE, tour = SCALE_TOUR, base = true, menu = menu) {
        val room = LocalRoom.current
        val fontScale = LocalDensity.current.fontScale
        // Two options share a line on a phone. Less width, or larger text, puts one under the other.
        val stacked = room.beside || room.width < 340.dp * fontScale
        // On a tablet the options have the whole side to themselves, so they need no sheets.
        val open = room.beside && room.height >= 600.dp

        val tabs: @Composable () -> Unit = {
            // Narrower tabs than Material's, so more of the kinds show at once.
            SecondaryScrollableTabRow(kinds.indexOfFirst { it.first == kind }.coerceAtLeast(0), Modifier.coachTarget("scale-kinds"), edgePadding = 12.dp, minTabWidth = 64.dp) {
                for ((id, label) in kinds) Tab(kind == id, { haptics.tick(); kind = id }, text = { Text(stringResource(label)) })
            }
        }
        // The same height for every kind on a phone, so the ladder stays put as the kind changes.
        val options: @Composable () -> Unit = {
            Centred(Modifier.heightIn(min = 56.dp), max = 720.dp) {
                when (kind) {
                    "tailwind" -> if (open) Column(Modifier.fillMaxWidth()) {
                        ToolHeading(R.string.sc_pin_which)
                        ScaleStepOptions(base, scale, pin, check) { haptics.tick(); pin = it }
                        ToolHeading(R.string.sc_drift)
                        ScaleDriftOptions(base, scale, pin, turn, { drift }, picture = true) { if (wholeTurn(it) != turn) haptics.detent(); drift = it }
                    } else {
                        val step = Scale.tailwindNames[pin ?: Scale.nearest(base)]
                        val shownStep = stringResource(if (pin == null) R.string.sc_pin_auto_now else R.string.sc_pin_step, step)
                        val stepRow: @Composable (Modifier) -> Unit = { m -> OptionRow(stringResource(R.string.sc_pin), shownStep, m) { haptics.click(); sheet = SHEET_STEP } }
                        val driftRow: @Composable (Modifier) -> Unit = { m -> OptionRow(stringResource(R.string.sc_drift), driftText(turn), m) { haptics.click(); sheet = SHEET_DRIFT } }
                        if (stacked) Column { stepRow(Modifier); driftRow(Modifier) }
                        else Row(verticalAlignment = Alignment.CenterVertically) { stepRow(Modifier.weight(1f)); driftRow(Modifier.weight(1f)) }
                    }
                    "ui" -> TwoWay(R.string.sc_screen, R.string.sc_ui_light, R.string.sc_ui_dark, uiDark) { haptics.tick(); uiDark = it }
                    "contrast" -> TwoWay(R.string.sc_ground, R.string.sc_over_white, R.string.sc_over_black, onDark) { haptics.tick(); onDark = it }
                    // The buttons say the count they change, so a screen reader hears each new one.
                    else -> CountRow(
                        stringResource(R.string.sc_count), n, 3..12, Modifier.heightIn(min = 56.dp),
                        less = stringResource(R.string.sc_fewer, n), more = stringResource(R.string.sc_more, n),
                    ) { haptics.tick(); n = it }
                }
            }
        }
        val band: @Composable (Int, Dp) -> Unit = { i, side ->
            ScaleBand(
                scale[i], i, notes.getOrElse(i) { NO_NOTE }, side,
                onAuto = { haptics.tick(); pin = null },
                onHold = { picked = i; sheet = SHEET_OVER },
            )
        }
        val foot: @Composable () -> Unit = {
            Centred(max = 720.dp) {
                BoxWithConstraints(Modifier.fillMaxWidth().coachTarget("scale-save").padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
                    // Without room for both on one line they share the width evenly, and their words wrap.
                    val even = maxWidth < 300.dp * fontScale
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = {
                            haptics.confirm()
                            host.write { host.store.createPalette(title, scale.map { it.colour }, names = scale.map { it.name }, kind = Kind.SCALE) }
                            host.say(saved)
                        }, Modifier.weight(1f), shape = Corners.pill) { Text(stringResource(R.string.save_as_palette), textAlign = TextAlign.Center) }
                        TrayButton({ scale.map { it.colour } }, if (even) Modifier.weight(1f) else Modifier, names = { scale.map { it.name } }) { click ->
                            OutlinedButton(onClick = click, if (even) Modifier.fillMaxWidth() else Modifier, shape = Corners.pill) {
                                Text(stringResource(R.string.add_all_to_tray), textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
        // Twelve steps named by their job need wider columns than numbers do.
        val narrowest = (if (kind == "ui") 280.dp else 200.dp) * fontScale
        val fold = room.tabletop
        // Kept here, so opening or folding the phone leaves the options where they were.
        val scroll = rememberScrollState()
        // Stood like a laptop, the ladder is above the fold and everything else below it.
        if (fold != null) FoldPanes(fold, above = {
            LadderPane(scale.size, narrowest, Modifier.fillMaxSize().coachTarget("scale-steps"), band)
        }) {
            tabs()
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 8.dp)) { options() }
            foot()
        } else Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            if (room.split) {
                // With room beside it, the ladder takes the full height, and everything else sits at the side.
                SidePanes(sideWidth = maxOf(360.dp, room.side), sideScroll = false, main = {
                    LadderPane(scale.size, narrowest, Modifier.fillMaxSize().coachTarget("scale-steps"), band)
                }) {
                    tabs()
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 8.dp)) { options() }
                    foot()
                }
            } else {
                tabs()
                if (roomToPin()) {
                    LadderPane(scale.size, narrowest, Modifier.weight(1f).fillMaxWidth().coachTarget("scale-steps"), band)
                    options()
                } else {
                    // Too short for both: they scroll as one, the options first, so they are not under a long ladder.
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                        options()
                        Ladder(scale.size, Modifier.fillMaxWidth().coachTarget("scale-steps")) { i -> band(i, 16.dp) }
                    }
                }
                foot()
            }
        }
    }

    when (sheet) {
        SHEET_STEP -> ScaleStepSheet(base, scale, pin, check, onDismiss = { sheet = null }) { haptics.tick(); pin = it }
        SHEET_DRIFT -> ScaleDriftSheet(base, scale, pin, turn, { drift }, onDismiss = { sheet = null }) { if (wholeTurn(it) != turn) haptics.detent(); drift = it }
        SHEET_OVER -> ScaleOverSheet(
            base, scale, picked, { picked = it }, ground, own, { ground = it },
            onChoose = {
                // One left waiting by a capture that was called off would look like a new one.
                if (host.collecting?.key == OVER_KEY) host.collecting = null
                choosing = true
            },
            onDismiss = { sheet = null },
        )
    }
    if (choosing) ColourChooser(
        stringResource(R.string.sc_over_choose), overGround(ground, own), OVER_KEY,
        onDismiss = {
            choosing = false
            // Off to another screen to capture one: the sheet would cover it, and comes back with the colour.
            if (host.collecting?.key == OVER_KEY) sheet = null
        },
    ) { setGround(it) }
    CollectedEffect(OVER_KEY) { _, c -> setGround(c); sheet = SHEET_OVER }
}

/** The slider's turn in whole degrees. It settles at none near the middle, so none is easy to find. */
private fun wholeTurn(v: Float): Int = v.roundToInt().let { if (abs(it) <= 1) 0 else it }

// ---- what the bands say ----

/**
 * What a step's band says besides its name and hex: [lines] about it, then [warnings], with Use
 * Auto beside them when that puts them right ([auto]). [ratio] is its contrast, where the scale
 * is made by contrast. [ink] is the text colour a line speaks of, so the band is written in it.
 */
private class ScaleNote(
    val lines: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val auto: Boolean = false,
    val ratio: String? = null,
    val ink: Color? = null,
)

private val NO_NOTE = ScaleNote()

/** What is odd about the scale, in a few words, on the step the colour is pinned to. */
@Composable
private fun pinNote(check: PinCheck): ScaleNote {
    val warnings = listOfNotNull(
        check.lighter?.let { stringResource(if (it) R.string.sc_pin_lighter_short else R.string.sc_pin_darker_short, check.step) },
        if (check.same) stringResource(R.string.sc_pin_same_short) else null,
    )
    return ScaleNote(warnings = warnings, auto = warnings.isNotEmpty())
}

/** The contrast each step really has. A colour that already passes a target is kept, so it can be well over. */
@Composable
private fun contrastNotes(scale: List<Step>, onDark: Boolean): List<ScaleNote> = scale.map { s ->
    val ratio = Contrast.wcagText(Contrast.wcag(s.colour, if (onDark) Colour.Black else Colour.White))
    ScaleNote(lines = listOf(stringResource(if (onDark) R.string.sc_on_black else R.string.sc_on_white, ratio)), ratio = ratio)
}

/** What each of [ui]'s steps reaches, and on the solid, the text it takes and how it differs from [base]. */
@Composable
private fun uiNotes(ui: UiScale, base: Colour): List<ScaleNote> {
    val white = ui.label == Colour.White
    val ink = if (white) Color.White else Color.Black
    return UiUse.entries.map { use ->
        when (use) {
            UiUse.SOLID -> ScaleNote(
                lines = listOfNotNull(
                    stringResource(if (white) R.string.sc_ui_label_white else R.string.sc_ui_label_black, Contrast.wcagText(ui.labelContrast)),
                    if (base.alpha < 0.9995) stringResource(R.string.sc_opaque) else null,
                ),
                warnings = if (ui.baseUsed) emptyList() else listOf(stringResource(R.string.sc_ui_not_base, Contrast.wcagText(UiScale.STRONG_BORDER))),
                ink = ink,
            )
            UiUse.SOLID_HOVER -> ScaleNote(ink = ink)
            else -> ScaleNote(lines = listOfNotNull(promise(ui, use)))
        }
    }
}

/** What [use]'s step reaches and on what, or null when nothing is promised of it. */
@Composable
private fun promise(ui: UiScale, use: UiUse): String? {
    val worst = remember(ui, use) { ui.worst(use) } ?: return null
    return stringResource(R.string.sc_ui_promise, Contrast.wcagText(worst), ui.groundsFor(use).size, Contrast.wcagText(targetOf(use)))
}

/** A line of warning under a tool's controls, marked by its icon as well as its colour. */
@Composable
internal fun LabWarning(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.Warning, null, Modifier.size(20.dp), tint = LocalChromaColors.current.warn)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

/** A choice of two, beside its name, or under it when they do not fit on one line. */
@Composable
private fun TwoWay(name: Int, first: Int, second: Int, onSecond: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.CenterStart) {
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(name), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(!onSecond, { onChange(false) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(first)) }
                SegmentedButton(onSecond, { onChange(true) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(second)) }
            }
        }
    }
}

// ---- the ladder ----

/**
 * A [Ladder] that fills this pane, and scrolls only when its bands cannot all fit. In a pane of
 * its own, one that would scroll stands in columns instead, as long as each has [narrowest] for it.
 */
@Composable
private fun LadderPane(count: Int, narrowest: Dp, modifier: Modifier, band: @Composable (Int, Dp) -> Unit) {
    val apart = LocalRoom.current.apart
    BoxWithConstraints(modifier) {
        val columns = if (apart) ladderColumns(count, (maxHeight / BAND).toInt(), (maxWidth / narrowest).toInt().coerceIn(1, 4)) else 1
        // The bands run edge to edge. On a tablet their words stop where the controls under them do.
        val side = if (columns == 1) sideGutter(maxWidth, max = 688.dp, min = 16.dp) else 16.dp
        Ladder(count, Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), columns, maxHeight) { i -> band(i, side) }
    }
}

/** The fewest columns, up to [most], that hold [count] bands with no more than [fit] in each. */
internal fun ladderColumns(count: Int, fit: Int, most: Int): Int = (1..most).firstOrNull { (count + it - 1) / it <= fit } ?: most

/**
 * Bands one under another with nothing between them, in [columns] read one after the other. They
 * share [fill] as evenly as their words allow, or go past it when those need more. As bands come
 * and go, the rest glide to their new heights.
 */
@Composable
private fun Ladder(count: Int, modifier: Modifier = Modifier, columns: Int = 1, fill: Dp = 0.dp, band: @Composable (Int) -> Unit) {
    val shown by animateFloatAsState(count.toFloat(), LocalMotion.current.glide(), label = "bands")
    Layout({ for (i in 0 until count) band(i) }, modifier.semantics { isTraversalGroup = true }) { bands, constraints ->
        val width = constraints.maxWidth
        val rows = ((bands.size + columns - 1) / columns).coerceAtLeast(1)
        // Read here, so only the layout runs again as they glide.
        val total = (fill.roundToPx() * bands.size / shown.coerceAtLeast(1f)).toInt()
        // Nine bands asked into four columns fill only three, which then share the width.
        val parts = bands.chunked(rows)
        val placed = parts.mapIndexed { c, column ->
            val x = width * c / parts.size
            val wide = width * (c + 1) / parts.size - x
            val heights = shareHeight(column.map { it.minIntrinsicHeight(wide) }, total)
            x to column.mapIndexed { i, b -> b.measure(Constraints.fixed(wide, heights[i])) }
        }
        val tall = placed.maxOfOrNull { (_, column) -> column.sumOf { it.height } } ?: 0
        layout(width, tall.coerceAtLeast(constraints.minHeight)) {
            for ((x, column) in placed) {
                var y = 0
                for (b in column) { b.placeRelative(x, y); y += b.height }
            }
        }
    }
}

/**
 * Heights that come to [total] and are as even as they can be while each is at least what it
 * [needs]. When the needs alone come to more, each gets just what it needs.
 */
internal fun shareHeight(needs: List<Int>, total: Int): List<Int> {
    var left = total
    var sharing = needs.size
    // Whatever needs more than an even share keeps its own height, and the rest share what is left.
    for (need in needs.sortedDescending()) {
        if (need * sharing <= left) break
        left -= need
        sharing--
    }
    if (sharing == 0) return needs
    val even = left / sharing
    var spare = left % sharing
    return needs.map { need -> if (need > even) need else if (spare > 0) { spare--; even + 1 } else even }
}

/**
 * One step, filling its band: its name and hex, then whatever its [note] says. A tap opens its
 * details and a hold its transparent version. [side] is the space kept clear at each end.
 */
@Composable
private fun ScaleBand(s: Step, at: Int, note: ScaleNote, side: Dp, onAuto: () -> Unit, onHold: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val fill by animateColorAsState(s.colour.shown(), LocalMotion.current.glide(), label = "step")
    // A see-through step shows the page through it, so its text is chosen for the two together.
    val ink = note.ink ?: scaleInk(fill.compositeOver(MaterialTheme.colorScheme.surface))
    val hex = Formats.Hex.write(s.colour, formatOptions(host.prefs))
    // Finding a name looks through them all, too much for every band on a drag unless names are what is read out.
    val said = spoken(host.prefs, s.colour, if (host.prefs[S.describe] == "name") nameOf(s.colour) else null)
    val more = note.lines + note.warnings
    // On the Contrast tab the ratio is the point of the row, so it is said too.
    val desc = when {
        note.ratio != null -> stringResource(R.string.scale_step_desc, s.name, said, note.ratio)
        more.isNotEmpty() -> stringResource(R.string.sc_step_said, s.name, said, more.joinToString(", "))
        else -> stringResource(R.string.scale_step_desc_plain, s.name, said)
    }
    val baseWord = stringResource(R.string.base)
    val spot = rememberFlightSpot()
    Column(
        Modifier.fillMaxWidth().heightIn(min = BAND).flightSwatch(spot, 0.dp).flightPress(spot, s.colour).background(fill)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.open_details), onLongClickLabel = stringResource(R.string.sc_over),
                onLongClick = onHold,
            ) { haptics.click(); host.openDetail(s.colour) }
            .semantics {
                contentDescription = desc
                if (s.isBase) stateDescription = baseWord
                // In two columns, the first is read to its end before the second.
                isTraversalGroup = true
                traversalIndex = at.toFloat()
            }
            .padding(horizontal = side, vertical = 4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        // The band itself says all its words; these would only repeat them.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.name, Modifier.weight(1f, fill = false), color = ink,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (s.isBase) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = "tnum"),
                )
                if (s.isBase) Text(baseWord, style = MaterialTheme.typography.labelMedium, color = ink)
            }
            Text(hex, Modifier.flightLabel(spot, hex, ink), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace), color = ink)
        }
        for (line in note.lines) Text(line, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodySmall, color = ink)
        if (note.warnings.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Warning, null, Modifier.size(16.dp), tint = ink)
            Column(Modifier.weight(1f).clearAndSetSemantics {}) {
                for (warning in note.warnings) Text(warning, style = MaterialTheme.typography.bodySmall, color = ink)
            }
            if (note.auto) OutlinedButton(
                onClick = onAuto, shape = Corners.pill, border = BorderStroke(1.dp, ink),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ink), contentPadding = PaddingValues(horizontal = 12.dp),
            ) { Text(stringResource(R.string.sc_pin_use_auto)) }
        }
    }
}
