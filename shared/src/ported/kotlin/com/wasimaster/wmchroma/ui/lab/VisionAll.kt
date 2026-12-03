// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/VisionAll.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.pluralStringResource
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Sight
import com.wasimaster.wmchroma.engine.vision.Vision
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.squirclePath
import com.wasimaster.wmchroma.ui.kit.toCompose
import kotlin.math.floor

/** The four kinds of colour blindness the vision tool shows. */
internal val BLINDNESS = Kind.entries.filter { it != Kind.NONE }

/** The set as one kind of vision sees it, and the pairs it mixes up. */
internal class SeenRow(val kind: Kind, val seen: List<Colour>, val clashes: List<Pair<Int, Int>>)

internal fun seenRows(colours: List<Colour>, severity: Double, kinds: List<Kind>): List<SeenRow> = kinds.map { k ->
    // The colours and the clashes both go by this, so they always agree.
    val sight = Sight.of(k, severity)
    SeenRow(k, colours.map { Vision.simulate(it, sight) }, Vision.confusable(colours, k, severity = sight.severity))
}

/** The least a colour is wide and high, so it can be tapped. */
private val TARGET = 48.dp

/** The widest a row's name gets before it goes onto a second line. */
private val NAME_MAX = 96.dp

private val STAGE_CORNER = 20.dp

/**
 * The set as most people see it and, touching it below, as each kind of vision in [rows] does.
 * Each colour stays in its own column. Colours that look alike in a row share a mark there, so a
 * clash shows by shape as well as by colour. Tapping a colour calls [onEdit] with its place.
 *
 * It takes the size [modifier] gives it, but is never shorter than all four kinds need, so what
 * is under it stays put as one kind or all of them are shown. Too many colours to fit scroll
 * sideways together. In a pane that is too short it scrolls up and down as well. [live] while a
 * slider is moving, so the colours keep up with it.
 */
@Composable
internal fun VisionStage(colours: List<Colour>, rows: List<SeenRow>, live: Boolean, modifier: Modifier, onEdit: (Int) -> Unit) {
    if (colours.isEmpty()) { EmptyNote(stringResource(R.string.contrast_need_two), modifier); return }
    val style = MaterialTheme.typography.labelMedium
    val edge = if (LocalRoom.current.short) 0.dp else 8.dp
    // Every kind's name counts, shown or not, so the columns stay put from one to the next.
    val kindNames = Kind.entries.map { visionShort(it) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val (nameWidth, rowMin) = remember(measurer, density, style, kindNames) {
        with(density) {
            val sizes = kindNames.map { measurer.measure(it, style, maxLines = 2, constraints = Constraints(maxWidth = NAME_MAX.roundToPx())).size }
            // A little over, so rounding never wraps a name that fits.
            sizes.maxOf { it.width }.toDp() + 1.dp to sizes.maxOf { it.height }.toDp().coerceAtLeast(TARGET)
        }
    }
    val gutter = nameWidth + 8.dp
    val prefs = LocalHost.current.prefs
    val names = colours.map { spoken(prefs, it, nameOf(it)) }
    // One scroll for every row, so a colour stays above and below itself.
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.heightIn(min = rowMin * Kind.entries.size + edge * 2).then(modifier)) {
        val count = rows.size + 1
        val rowHeight = ((maxHeight - edge * 2) / count).coerceAtLeast(rowMin)
        // Sizes are rounded to whole pixels, so a pane this close to fitting does not scroll.
        val scrolls = rowMin * count + edge * 2 > maxHeight + 1.dp
        val cell = cellWidth(maxWidth - 32.dp - gutter, colours.size)
        Box(
            Modifier.fillMaxWidth().then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 16.dp, vertical = edge),
        ) {
            val corner = Corners.of(STAGE_CORNER)
            val shape = remember(gutter, corner) { StageShape(gutter, corner) }
            Column(Modifier.clip(shape)) {
                val typical = visionShort(Kind.NONE)
                Band(typical, typical, colours, null, names, gutter, rowHeight, cell, scroll, live, Modifier.coachTarget("vision-typical"), onEdit)
                Column(Modifier.coachTarget("vision-seen")) {
                    for (r in rows) {
                        val name = visionShort(r.kind)
                        val said = stringResource(R.string.vis_cell, name, pairsText(r.clashes.size))
                        Band(name, said, r.seen, r.clashes, names, gutter, rowHeight, cell, scroll, live, Modifier, onEdit)
                    }
                }
            }
            // One outline round them all, not one to a row: a line between two colours would part them.
            Box(Modifier.matchParentSize().padding(start = gutter).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(STAGE_CORNER)))
        }
    }
}

/**
 * The rows' outline: the names' column, [gutter] wide, and the colours beside it rounded by
 * [corner] as one block. A row alone is too low to round that far.
 */
private class StageShape(private val gutter: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val names = with(density) { gutter.toPx() }.coerceAtMost(size.width)
        val wide = size.width - names
        val ltr = layoutDirection == LayoutDirection.Ltr
        return Outline.Generic(Path().apply {
            addRect(Rect(Offset(if (ltr) 0f else wide, 0f), Size(names, size.height)))
            addPath(squirclePath(Size(wide, size.height), with(density) { corner.toPx() }), Offset(if (ltr) names else 0f, 0f))
        })
    }
}

/**
 * How wide each of [n] colours is across [width], or null when they can share it. When they
 * cannot, the last one in view is cut in half, which shows there are more.
 */
private fun cellWidth(width: Dp, n: Int): Dp? =
    if (TARGET * n <= width) null else width / (floor(width / TARGET - 0.5f).coerceAtLeast(1f) + 0.5f)

/**
 * One row of the stage: its name, then the colours as that vision sees them. [clashes] is null
 * for typical vision. A screen reader hears [said] for the name, then each colour by its name in
 * [names], what it is seen as, and any it looks like.
 */
@Composable
private fun Band(
    name: String,
    said: String,
    shown: List<Colour>,
    clashes: List<Pair<Int, Int>>?,
    names: List<String>,
    gutter: Dp,
    height: Dp,
    cell: Dp?,
    scroll: ScrollState,
    live: Boolean,
    modifier: Modifier,
    onEdit: (Int) -> Unit,
) {
    val groups = remember(shown, clashes) { groupsOf(shown.size, clashes.orEmpty()) }
    val change = stringResource(R.string.lab_set_change)
    val prefs = LocalHost.current.prefs
    val named = prefs[S.describe] == "name"
    Row(modifier.fillMaxWidth().height(height).semantics { isTraversalGroup = true }, verticalAlignment = Alignment.CenterVertically) {
        Text(
            name, Modifier.width(gutter).padding(end = 8.dp).clearAndSetSemantics { heading(); contentDescription = said },
            style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.weight(1f).fillMaxHeight().then(if (cell != null) Modifier.horizontalScroll(scroll) else Modifier)) {
            shown.forEachIndexed { i, c ->
                val others = clashes.orEmpty().mapNotNull { (a, b) -> if (a == i) b else if (b == i) a else null }
                val label = stringResource(R.string.vis_cell, names[i], name)
                val state = if (clashes == null) null else {
                    val apart = if (others.isEmpty()) stringResource(R.string.vis_cell_clear) else stringResource(R.string.vis_cell_clash, others.joinToString(", ") { names[it] })
                    // Looking up a name takes time, so it is done only when names are read out, and not while a slider moves.
                    val seenName = if (named && !live) nameOf(c) else null
                    stringResource(R.string.vis_cell_seen, spoken(prefs, c, seenName), apart)
                }
                val motion = LocalMotion.current
                // Already as that vision sees it, so the preview over the whole app is left off here.
                val fill by animateColorAsState(c.toCompose(), if (live) motion.snap() else motion.glide(), label = "seen")
                // A tall row keeps its mark at the foot, clear of where the colours meet.
                val low = height >= 96.dp
                Box(
                    (if (cell != null) Modifier.width(cell) else Modifier.weight(1f)).fillMaxHeight()
                        .drawBehind { drawRect(fill) }
                        .clickable(onClickLabel = change, role = Role.Button) { onEdit(i) }
                        .semantics { contentDescription = label; if (state != null) stateDescription = state },
                    contentAlignment = if (low) Alignment.BottomCenter else Alignment.Center,
                ) { if (groups[i] >= 0) ClashMark(groups[i], if (low) Modifier.padding(bottom = 12.dp) else Modifier) }
            }
        }
    }
}

/** How many pairs look alike, in words. */
@Composable
internal fun pairsText(pairs: Int): String =
    if (pairs > 0) pluralStringResource(R.plurals.vis_pairs, pairs, pairs) else stringResource(R.string.vis_no_pairs)

/**
 * Which group each of [n] places is in, counting from 0, or -1 for none: places joined by
 * [pairs], directly or through one another, are one group.
 */
internal fun groupsOf(n: Int, pairs: List<Pair<Int, Int>>): IntArray {
    val out = IntArray(n) { -1 }
    var next = 0
    for (i in 0 until n) {
        if (out[i] >= 0 || pairs.none { it.first == i || it.second == i }) continue
        val queue = ArrayDeque(listOf(i))
        out[i] = next
        while (queue.isNotEmpty()) {
            val at = queue.removeFirst()
            for ((a, b) in pairs) {
                val other = if (a == at) b else if (b == at) a else continue
                if (out[other] < 0) { out[other] = next; queue.addLast(other) }
            }
        }
        next++
    }
    return out
}

/** The mark of clash [group]: its own shape, on a plain disc so it shows on any colour. Twelve colours make six groups at most. */
@Composable
internal fun ClashMark(group: Int, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val plate = MaterialTheme.colorScheme.surface
    Canvas(modifier.size(28.dp)) {
        drawCircle(plate)
        drawCircle(ink, radius = size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
        val r = size.minDimension * 0.26f
        val c = center
        fun shape(at: List<Offset>) = drawPath(Path().apply { at.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }, ink)
        fun bar(w: Float, h: Float) = drawRect(ink, Offset(c.x - w / 2, c.y - h / 2), Size(w, h))
        when (group % 6) {
            0 -> shape(listOf(Offset(c.x, c.y - r * 1.1f), Offset(c.x + r * 1.1f, c.y + r * 0.8f), Offset(c.x - r * 1.1f, c.y + r * 0.8f)))
            1 -> bar(r * 1.8f, r * 1.8f)
            2 -> drawCircle(ink, radius = r, style = Stroke(2.5.dp.toPx()))
            3 -> shape(listOf(Offset(c.x, c.y - r * 1.2f), Offset(c.x + r * 1.2f, c.y), Offset(c.x, c.y + r * 1.2f), Offset(c.x - r * 1.2f, c.y)))
            4 -> { bar(r * 2.2f, r * 0.7f); bar(r * 0.7f, r * 2.2f) }
            else -> bar(r * 2.2f, r * 0.7f)
        }
    }
}
