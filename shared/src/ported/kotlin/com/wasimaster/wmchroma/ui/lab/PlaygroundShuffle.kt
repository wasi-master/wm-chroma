// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/PlaygroundShuffle.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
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
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.pick.StepLook
import com.wasimaster.wmchroma.ui.pick.UndoRedoButtons
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Shuffle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The same part as the palette search knows it. */
internal val Part.role: PaletteRole get() = PaletteRole.valueOf(name)

/** The parts the Neutrals choices give colours to. */
private val NEUTRAL_PARTS = setOf(Part.BACKGROUND, Part.SURFACE, Part.TEXT)

/**
 * What the sample screen's parts have been given, one step of the Playground's Undo. It lives
 * only on this screen. The Lab's set can be the tray or a palette from the library, where every
 * change is kept, so a shuffle must not go there.
 *
 * [chosen] is the parts given one of the colours on offer, by hex, so a part whose neutral has
 * gone falls back to the guess. [made] holds whole colours, which need not be on offer: what a
 * shuffle made, and what a part had when it was locked, so a locked colour stays the same to the
 * last digit. A part in neither has the guess. [shuffled] is true while the last thing to change
 * the colours was a shuffle.
 */
internal data class Board(
    val dark: Boolean = false,
    val chosen: Map<Part, String> = emptyMap(),
    val made: Map<Part, Colour> = emptyMap(),
    val locked: Set<Part> = emptySet(),
    val shuffled: Boolean = false,
) {
    /** True when an unlocked part has something other than the guess. */
    val touched: Boolean get() = chosen.isNotEmpty() || made.keys.any { it !in locked }

    /** Only the locked parts keep their colours; the rest go back to the guess. */
    fun cleared() = copy(chosen = emptyMap(), made = made.filterKeys { it in locked }, shuffled = false)

    /** [p] given [c] by hand, which a lock does not stop: it only holds against Shuffle and Auto. */
    fun give(p: Part, c: Colour) =
        if (p in locked) copy(made = made + (p to c), shuffled = false)
        else copy(chosen = chosen + (p to Formats.Hex.write(c)), made = made - p, shuffled = false)

    /** Locks [p] at [now], the colour it shows, or unlocks it and leaves its colour as it is. */
    fun lock(p: Part, now: Colour) =
        if (p in locked) copy(locked = locked - p)
        else copy(locked = locked + p, chosen = chosen - p, made = made + (p to now))

    /** Every part as [colours] has it, except the locked ones. */
    fun shuffledTo(colours: Map<PaletteRole, Colour>) = copy(
        chosen = emptyMap(),
        made = Part.entries.associateWith { p -> made[p].takeIf { p in locked } ?: colours.getValue(p.role) },
        shuffled = true,
    )

    /** For a change of neutrals: the unlocked parts a shuffle gave neutrals to go back to the guess. */
    fun freeNeutrals(): Board {
        val kept = made.filterKeys { it in locked || it !in NEUTRAL_PARTS }
        return if (kept.size == made.size) this else copy(made = kept, shuffled = false)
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
        if (b.shuffled) "1" else "0",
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
        return Board(f[0] == "1", chosen.toMap(), made.toMap(), locked.toSet(), f[4] == "1")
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
 * last one came out. The line is read out when it changes, with the colours it made.
 */
@Composable
internal fun ShuffleBar(
    steps: Steps<Board>,
    look: StepLook<Board>,
    parts: Map<Part, Colour>,
    vigour: Vigour,
    onVigour: (Vigour) -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val board = steps.here
    val allLocked = board.locked.size == Part.entries.size
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ChipRow(Modifier.weight(1f)) {
                FilledTonalButton(onClick = onShuffle, enabled = !allLocked, shape = Corners.pill) {
                    Icon(Icons.Outlined.Shuffle, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.pg_shuffle), Modifier.padding(start = 8.dp))
                }
                for (v in Vigour.entries) FilterChip(vigour == v, { onVigour(v); haptics.tick() }, label = { Text(stringResource(v.label())) })
            }
            UndoRedoButtons(steps, look)
            Spacer(Modifier.width(4.dp))
        }
        ShuffleOutcome(board, parts, allLocked)
    }
}

/** How a shuffle came out, or before one, what it will do. Always there, so a change to it is read out. */
@Composable
private fun ShuffleOutcome(board: Board, parts: Map<Part, Colour>, allLocked: Boolean) {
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
    Box(Modifier.fillMaxWidth().clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = said }) {
        if (missed.isEmpty()) ToolNote(text) else LabWarning(text)
    }
}
