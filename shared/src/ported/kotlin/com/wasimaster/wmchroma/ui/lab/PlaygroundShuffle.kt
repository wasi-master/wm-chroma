// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/PlaygroundShuffle.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.PaletteRole
import com.wasimaster.wmchroma.engine.make.RolePalette
import com.wasimaster.wmchroma.engine.make.RoleReport
import com.wasimaster.wmchroma.engine.make.Vigour
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.state.Steps
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.pick.StepLook
import com.wasimaster.wmchroma.ui.pick.UndoRedoButtons
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Shuffle
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** The same part as the palette search knows it. */
internal val Part.role: PaletteRole get() = PaletteRole.valueOf(name)

/** The parts the Neutrals choices give colours to. */
private val NEUTRAL_PARTS = setOf(Part.BACKGROUND, Part.SURFACE, Part.TEXT)

/**
 * What a shuffle was made from. The same [seed] makes the same draws at every strength, so its
 * colours can be made calmer or bolder and still come, as a rule, from the same hue.
 */
internal data class Roll(val seed: Long, val vigour: Vigour)

/**
 * What the sample screen's parts have been given, one step of the Playground's Undo. It lives
 * only on this screen. The Lab's set can be the tray or a palette from the library, where every
 * change is kept, so a shuffle must not go there.
 *
 * [chosen] is the parts given one of the colours on offer, by hex, so a part whose neutral has
 * gone falls back to the guess. [made] holds whole colours, which need not be on offer: what a
 * shuffle made, and what a part had when it was locked, so a locked colour stays the same to the
 * last digit. A part in neither has the guess. [roll] is the shuffle these colours came from,
 * while a shuffle was the last thing to change them.
 */
internal data class Board(
    val dark: Boolean = false,
    val chosen: Map<Part, String> = emptyMap(),
    val made: Map<Part, Colour> = emptyMap(),
    val locked: Set<Part> = emptySet(),
    val roll: Roll? = null,
) {
    /** True while the last thing to change the colours was a shuffle. */
    val shuffled: Boolean get() = roll != null

    /** True when no part is left for a shuffle to change. */
    val allLocked: Boolean get() = locked.size == Part.entries.size

    /** True when an unlocked part has something other than the guess. */
    val touched: Boolean get() = chosen.isNotEmpty() || made.keys.any { it !in locked }

    /** Only the locked parts keep their colours; the rest go back to the guess. */
    fun cleared() = copy(chosen = emptyMap(), made = made.filterKeys { it in locked }, roll = null)

    /** [p] given [c] by hand, which a lock does not stop: it only holds against Shuffle and Auto. */
    fun give(p: Part, c: Colour) =
        if (p in locked) copy(made = made + (p to c), roll = null)
        else copy(chosen = chosen + (p to Formats.Hex.write(c)), made = made - p, roll = null)

    /** Locks [p] at [now], the colour it shows, or unlocks it and leaves its colour as it is. */
    fun lock(p: Part, now: Colour) =
        if (p in locked) copy(locked = locked - p)
        else copy(locked = locked + p, chosen = chosen - p, made = made + (p to now))

    /** Every part as [colours] has it, except the locked ones. [roll] is what made them. */
    fun shuffledTo(colours: Map<PaletteRole, Colour>, roll: Roll) = copy(
        chosen = emptyMap(),
        made = Part.entries.associateWith { p -> made[p].takeIf { p in locked } ?: colours.getValue(p.role) },
        roll = roll,
    )

    /** For a change of neutrals: the unlocked parts a shuffle gave neutrals to go back to the guess. */
    fun freeNeutrals(): Board {
        val kept = made.filterKeys { it in locked || it !in NEUTRAL_PARTS }
        return if (kept.size == made.size) this else copy(made = kept, roll = null)
    }

    /** The locked parts and their colours, as the palette search takes them. */
    fun lockedRoles(): Map<PaletteRole, Colour> = made.filterKeys { it in locked }.mapKeys { it.key.role }

    /** What [p] shows, given the colours on offer and the guess among them. */
    fun colour(p: Part, choices: List<Colour>, guess: Map<Part, Int>): Colour = made[p]
        ?: chosen[p]?.let { hex -> choices.firstOrNull { Formats.Hex.write(it) == hex } }
        ?: choices[(guess[p] ?: 0).coerceIn(0, choices.lastIndex)]
}

/** A [Board] as one line of text and back. Colours keep every digit, as in the app's database. */
internal object BoardText {
    fun write(b: Board): String = listOf(
        if (b.dark) "1" else "0",
        b.chosen.entries.joinToString(",") { "${it.key.name}=${it.value}" },
        b.made.entries.joinToString(",") { "${it.key.name}=${ColourText.encode(it.value)}" },
        b.locked.joinToString(",") { it.name },
        b.roll?.let { "${it.seed}:${it.vigour.name}" }.orEmpty(),
    ).joinToString("|")

    /** The board [text] says, or null if it is not one [write] made. */
    fun read(text: String): Board? {
        val f = text.split('|')
        if (f.size != 5) return null
        fun part(name: String) = Part.entries.firstOrNull { it.name == name }
        fun pairs(s: String): List<Pair<Part, String>>? = s.split(',').filter { it.isNotEmpty() }.map {
            (part(it.substringBefore('=')) ?: return null) to it.substringAfter('=')
        }
        val chosen = pairs(f[1]) ?: return null
        val made = (pairs(f[2]) ?: return null).map { (p, c) -> p to (ColourText.decode(c) ?: return null) }
        val locked = f[3].split(',').filter { it.isNotEmpty() }.map { part(it) ?: return null }
        // Anything else here is from before a shuffle was kept, and counts as none.
        val roll = f[4].split(':').takeIf { it.size == 2 }?.let { (seed, name) ->
            Roll(seed.toLongOrNull() ?: return@let null, Vigour.entries.firstOrNull { it.name == name } ?: return@let null)
        }
        return Board(f[0] == "1", chosen.toMap(), made.toMap(), locked.toSet(), roll)
    }
}

private const val KEPT = 40

/** The Playground's steps, kept as the Generator's are: up to [KEPT] each way, as text. */
internal val BoardSteps: Saver<Steps<Board>, Any> = listSaver<Steps<Board>, Any>(
    save = { st ->
        val (all, at) = st.all()
        val from = (at - KEPT).coerceAtLeast(0)
        val to = (at + KEPT + 1).coerceAtMost(all.size)
        listOf<Any>(at - from) + all.subList(from, to).map { BoardText.write(it) }
    },
    restore = { saved ->
        val at = saved.firstOrNull() as? Int ?: return@listSaver null
        val all = saved.drop(1).map { BoardText.read(it as String) ?: return@listSaver null }
        if (all.isEmpty()) null else Steps.of(all, at)
    },
)

/** How the steps look on the history card, as the Generator's do. [resolve] gives a step's colours, in the order of the parts. */
internal fun boardLook(p: PrefStore, resolve: (Board) -> List<Colour>) = StepLook<Board>(
    said = { board ->
        val names = rememberNames()
        remember(names, board, resolve) { resolve(board).joinToString(", ") { c -> spoken(p, c, names?.nearest(c)?.firstOrNull()?.name) } }
    },
    frame = { board, m ->
        val colours = remember(board, resolve) { resolve(board) }
        Row(m) { for (c in colours) Box(Modifier.weight(1f).fillMaxSize().background(c.shown())) }
    },
    here = { board, step ->
        val colours = remember(board, resolve) { resolve(board) }
        Column {
            ColourStrip(colours, Modifier.fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)))
            Spacer(Modifier.height(8.dp))
            step()
        }
    },
)

private fun Vigour.label(): Int = when (this) {
    Vigour.CALM -> R.string.pg_calm
    Vigour.STANDARD -> R.string.pg_standard
    Vigour.BOLD -> R.string.pg_bold
}

/**
 * Shuffle, how strong its colours are, and Undo and Redo, with a line under them on how the
 * last one came out. A strength is used as soon as it is tapped. The line is read out when it
 * changes, with the colours it made.
 */
@Composable
internal fun ShuffleBar(
    steps: Steps<Board>,
    look: StepLook<Board>,
    outcome: ShuffleOutcome,
    vigour: Vigour,
    onVigour: (Vigour) -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allLocked = steps.here.allLocked
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ChipRow(Modifier.weight(1f)) {
                FilledTonalButton(onClick = onShuffle, enabled = !allLocked, shape = Corners.pill) {
                    Icon(Icons.Outlined.Shuffle, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.pg_shuffle), Modifier.padding(start = 8.dp))
                }
                for (v in Vigour.entries) FilterChip(vigour == v, { onVigour(v) }, enabled = !allLocked, label = { Text(stringResource(v.label())) })
            }
            UndoRedoButtons(steps, look)
            Spacer(Modifier.width(4.dp))
        }
        // Always there, so a change to it is read out.
        Box(Modifier.fillMaxWidth().readsOut(outcome)) { if (outcome.missed) LabWarning(outcome.text) else ToolNote(outcome.text) }
    }
}

/**
 * [ShuffleBar]'s buttons down the side of the small sample screen, once the bar has scrolled
 * away. There is no room for its line: a mark stands for a missed target, and the whole of it is
 * still read out.
 */
@Composable
internal fun ShuffleRail(
    steps: Steps<Board>,
    look: StepLook<Board>,
    outcome: ShuffleOutcome,
    vigour: Vigour,
    onVigour: (Vigour) -> Unit,
    onShuffle: () -> Unit,
) {
    val allLocked = steps.here.allLocked
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        SideRail(Modifier.weight(1f, fill = false)) {
            FilledTonalButton(onClick = onShuffle, Modifier.fillMaxWidth(), enabled = !allLocked, shape = Corners.pill, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Icon(Icons.Outlined.Shuffle, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                RailText(stringResource(R.string.pg_shuffle))
            }
            for (v in Vigour.entries) RailChip(stringResource(v.label()), vigour == v, enabled = !allLocked) { onVigour(v) }
            // Side by side where they fit, else one under the other.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { UndoRedoButtons(steps, look) }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).readsOut(outcome), contentAlignment = Alignment.Center) {
            if (outcome.missed) Icon(Icons.Outlined.Warning, null, Modifier.size(18.dp), tint = LocalChromaColors.current.warn)
        }
    }
}

/**
 * Choices down one side of a small result. They scroll where they do not all fit, fading where
 * there are more. Opens with the one [from] of the way down, from 0 to 1, in view.
 */
@Composable
internal fun SideRail(modifier: Modifier = Modifier, from: Float = 0f, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    // Only as it opens: after that, a choice just tapped should not move under the finger.
    LaunchedEffect(scroll) {
        val end = snapshotFlow { scroll.maxValue }.first { it != Int.MAX_VALUE }
        scroll.scrollTo((end * from).roundToInt())
    }
    Column(
        modifier.fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val f = 24.dp.toPx().coerceAtMost(size.height / 3)
                if (scroll.canScrollBackward) drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, f),
                    Offset.Zero, Size(size.width, f), blendMode = BlendMode.DstIn,
                )
                if (scroll.canScrollForward) drawRect(
                    Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - f, size.height),
                    Offset(0f, size.height - f), Size(size.width, f), blendMode = BlendMode.DstIn,
                )
            }
            .verticalScroll(scroll)
            .padding(horizontal = 4.dp),
        content = content,
    )
}

/** A [FilterChip] as wide as its rail. */
@Composable
internal fun RailChip(text: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        selected = on, onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Checkbox },
        enabled = enabled,
        shape = SquircleShape(12.dp),
        color = if (on) scheme.secondaryContainer else scheme.surface,
        contentColor = (if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant).copy(alpha = if (enabled) 1f else 0.38f),
        border = if (on) null else BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { RailText(text) }
    }
}

/** A word on one line, smaller where the rail is narrow. */
@Composable
private fun RailText(text: String) {
    val style = MaterialTheme.typography.labelLarge
    Text(
        text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}

/** How a shuffle came out, or before one, what it will do: to show, and to read out with the colours it made. */
@Immutable
internal class ShuffleOutcome(val text: String, val said: String, val missed: Boolean)

/** Reads [outcome] out when it changes, in place of what is inside. */
private fun Modifier.readsOut(outcome: ShuffleOutcome): Modifier =
    clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = outcome.said }

@Composable
internal fun rememberShuffleOutcome(board: Board, parts: Map<Part, Colour>): ShuffleOutcome {
    val allLocked = board.allLocked
    val prefs = LocalHost.current.prefs
    val names = rememberNames()
    // With the colours it is about, so the line and what is read out change together, once.
    val checked by produceState<Pair<List<Colour>, RoleReport>?>(null, board, parts) {
        value = if (!board.shuffled) null else withContext(Dispatchers.Default) {
            parts.values.toList() to RolePalette.check(parts.mapKeys { it.key.role }, board.locked.map { it.role }.toSet(), board.dark)
        }
    }
    val made = checked?.first.orEmpty()
    val outcome = checked?.second
    val missed = outcome?.missed.orEmpty().map { miss ->
        val of = stringResource(Part.valueOf(miss.goal.of.name).label)
        val on = stringResource(Part.valueOf(miss.goal.on.name).label)
        if (miss.goal.contrast) stringResource(R.string.pg_miss_contrast, of, on, Contrast.wcagText(miss.reached), Contrast.wcagText(miss.goal.min))
        else stringResource(R.string.pg_miss_apart, of, on)
    }
    val line = when {
        allLocked && missed.isEmpty() -> stringResource(R.string.pg_all_locked)
        outcome == null -> stringResource(R.string.pg_hint)
        missed.isEmpty() -> stringResource(R.string.pg_met)
        !outcome.ruledOut -> stringResource(R.string.pg_missed)
        board.dark -> stringResource(R.string.pg_ruled_out_dark)
        else -> stringResource(R.string.pg_ruled_out_light)
    }
    val text = (listOf(line) + missed).joinToString("\n")
    val palette = remember(names, made) { made.joinToString(", ") { c -> spoken(prefs, c, names?.nearest(c)?.firstOrNull()?.name) } }
    val said = if (outcome != null) stringResource(R.string.pg_said, palette, text) else text
    return remember(text, said, missed.isEmpty()) { ShuffleOutcome(text, said, missed.isNotEmpty()) }
}
