// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/VisionAll.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.wasimaster.wmchroma.res.pluralStringResource
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Sight
import com.wasimaster.wmchroma.engine.vision.Vision
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning

/** The four kinds of colour blindness the vision tool shows. */
internal val BLINDNESS = Kind.entries.filter { it != Kind.NONE }

/** The set as one kind of vision sees it, and the pairs it mixes up. */
internal class SeenRow(val kind: Kind, val seen: List<Colour>, val clashes: List<Pair<Int, Int>>)

internal fun seenRows(colours: List<Colour>, severity: Double): List<SeenRow> = BLINDNESS.map { k ->
    val sight = Sight.of(k, severity)
    SeenRow(k, colours.map { Vision.simulate(it, sight) }, Vision.confusable(colours, k, severity = sight.severity))
}

/**
 * The set as typical vision and all four kinds of colour blindness see it, one row each, every
 * colour under itself. Colours that run together in a row carry the same mark there, so the
 * clashes can be found by shape as well as by colour. Tapping a colour calls [onEdit] with its place.
 */
@Composable
internal fun AllTypes(colours: List<Colour>, rows: List<SeenRow>, onEdit: (Int) -> Unit) {
    if (colours.isEmpty()) return
    val prefs = LocalHost.current.prefs
    val names = colours.map { spoken(prefs, it, nameOf(it)) }
    // One scroll for all five rows, so a colour stays above and below itself.
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // The rows share the width while each colour is still big enough to tap, and scroll past that.
        val cell = ((maxWidth - 32.dp) / colours.size).coerceAtLeast(48.dp)
        val band: @Composable (String, List<Colour>, List<Pair<Int, Int>>?) -> Unit = { name, shown, clashes ->
            val groups = remember(shown, clashes) { groupsOf(shown.size, clashes.orEmpty()) }
            Row(Modifier.horizontalScroll(scroll).padding(horizontal = 16.dp)) {
                Row(Modifier.clip(SquircleShape(12.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(12.dp))) {
                    shown.forEachIndexed { i, c ->
                        val others = clashes.orEmpty().mapNotNull { (a, b) -> if (a == i) b else if (b == i) a else null }
                        val said = stringResource(R.string.vis_cell, names[i], name)
                        val state = when {
                            clashes == null -> null
                            others.isEmpty() -> stringResource(R.string.vis_cell_clear)
                            else -> stringResource(R.string.vis_cell_clash, others.joinToString(", ") { names[it] })
                        }
                        Box(
                            Modifier.size(cell, 52.dp).background(c.toCompose())
                                .clickable(onClickLabel = stringResource(R.string.lab_set_change), role = Role.Button) { onEdit(i) }
                                .semantics { contentDescription = said; if (state != null) stateDescription = state },
                            contentAlignment = Alignment.Center,
                        ) { if (groups[i] >= 0) ClashMark(groups[i]) }
                    }
                }
            }
        }
        Column {
            RowTitle(visionName(Kind.NONE), null)
            band(visionName(Kind.NONE), colours, null)
            for (r in rows) {
                RowTitle(visionName(r.kind), r.clashes.size)
                band(visionName(r.kind), r.seen, r.clashes)
            }
        }
    }
}

/** A row's kind of vision and, in words and an icon, how many pairs it mixes up. */
@Composable
private fun RowTitle(name: String, clashes: Int?) {
    val cc = LocalChromaColors.current
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        if (clashes != null) {
            Icon(if (clashes > 0) Icons.Outlined.Warning else Icons.Outlined.Check, null, Modifier.padding(start = 8.dp).size(18.dp), tint = if (clashes > 0) cc.warn else cc.pass)
            Text(
                if (clashes > 0) pluralStringResource(R.plurals.vis_pairs, clashes, clashes) else stringResource(R.string.vis_no_pairs),
                Modifier.weight(1f, fill = false).padding(start = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Which group each of [n] places is in, counting from 0, or -1 for none: places joined by
 * [pairs], directly or through one another, are one group.
 */
private fun groupsOf(n: Int, pairs: List<Pair<Int, Int>>): IntArray {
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
private fun ClashMark(group: Int) {
    val ink = MaterialTheme.colorScheme.onSurface
    val plate = MaterialTheme.colorScheme.surface
    Canvas(Modifier.size(28.dp)) {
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
