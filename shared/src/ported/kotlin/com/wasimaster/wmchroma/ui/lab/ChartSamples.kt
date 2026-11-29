// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ChartSamples.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.math.abs
import kotlin.math.exp

/** What a chart's colours stand for, which decides the sample data they are drawn on. */
internal enum class ChartLook { ORDERED, TWO_SIDED, CATEGORIES }

private enum class ChartType(val label: Int) {
    BARS(R.string.chart_bars),
    LINES(R.string.chart_lines),
    HEATMAP(R.string.chart_heatmap),
}

// The grounds never follow the theme: the same two charts are drawn whatever it is.
private val LIGHT_GROUND = Color(0xFFFFFFFF)
private val DARK_GROUND = Color(0xFF17181A)

/** How tall each category's bar is, uneven so neighbours differ in more than colour. */
private val BAR_HEIGHTS = floatArrayOf(0.72f, 0.5f, 0.9f, 0.62f, 0.8f, 0.42f, 0.68f, 0.95f, 0.55f, 0.76f, 0.47f, 0.86f)

private const val HEAT_COLUMNS = 8
private const val HEAT_ROWS = 5

/**
 * Each heatmap cell's place from the lowest value to the highest. The values dip on one side and
 * rise on the other, and ranking them gives every colour about as many cells as the next.
 */
private val HEAT_RANKS: IntArray = run {
    fun hill(c: Int, r: Int, atC: Double, atR: Double) = exp(-((c - atC) * (c - atC) + (r - atR) * (r - atR)) / 7)
    val values = DoubleArray(HEAT_COLUMNS * HEAT_ROWS) { k ->
        val c = k % HEAT_COLUMNS; val r = k / HEAT_COLUMNS
        hill(c, r, 5.6, 1.2) - hill(c, r, 1.3, 3.1)
    }
    val ranks = IntArray(values.size)
    values.indices.sortedBy { values[it] }.forEachIndexed { rank, k -> ranks[k] = rank }
    ranks
}

/**
 * [colours] as bars, lines and a heatmap of sample data, each on a light ground and beside it a
 * dark one. With [numbers], each colour's place in the list is on its bar, line and cells. The
 * lines of categories also differ in their markers and dashes.
 */
@Composable
internal fun ChartSamples(colours: List<Colour>, look: ChartLook, numbers: Boolean, modifier: Modifier = Modifier, onNumbers: (Boolean) -> Unit) {
    val motion = LocalMotion.current
    // Read only as the charts draw, so a colour on its way to its new value does not lay them out again.
    val fills: List<State<Color>> = colours.mapIndexed { i, c ->
        key(i) { animateColorAsState(c.shown(), motion.glide(), label = "sample") }
    }
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolHeading(R.string.chart_samples, Modifier.weight(1f))
            FilterChip(numbers, { onNumbers(!numbers) }, label = { Text(stringResource(R.string.chart_numbers)) })
        }
        ToolNote(stringResource(R.string.chart_samples_note))
        for (type in ChartType.entries) {
            Text(stringResource(type.label), Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartSample(type, fills, look, dark = false, numbers = numbers, modifier = Modifier.weight(1f))
                ChartSample(type, fills, look, dark = true, numbers = numbers, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** One chart on one ground. */
@Composable
private fun ChartSample(type: ChartType, fills: List<State<Color>>, look: ChartLook, dark: Boolean, numbers: Boolean, modifier: Modifier) {
    val ground = if (dark) DARK_GROUND else LIGHT_GROUND
    val said = stringResource(R.string.chart_sample_said, stringResource(type.label), stringResource(if (dark) R.string.chart_on_dark else R.string.chart_on_light), fills.size)
    val outline = MaterialTheme.colorScheme.outlineVariant
    // The numbers are marks in a picture, sized to its bars and cells, so they do not grow with
    // the text around it. The list of colours says the same at any size.
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        val measurer = rememberTextMeasurer()
        val labels = remember(measurer, fills.size) {
            List(fills.size) { measurer.measure("${it + 1}", TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold)) }
        }
        Box(
            modifier.clip(SquircleShape(14.dp)).background(ground).border(1.dp, outline, SquircleShape(14.dp)).padding(10.dp)
                .clearAndSetSemantics { contentDescription = said },
        ) {
            Canvas(Modifier.fillMaxWidth().height(112.dp)) {
                val ink = contentOn(ground)
                val colours = fills.map { it.value }
                val label: (Int, Offset, Color) -> Unit = { i, at, on ->
                    if (numbers) {
                        val text = labels[i]
                        drawText(text, color = on, topLeft = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f))
                    }
                }
                when (type) {
                    ChartType.BARS -> bars(colours, look, ink, label)
                    ChartType.LINES -> lines(colours, look, ink, label)
                    ChartType.HEATMAP -> heatmap(colours, look, label)
                }
            }
        }
    }
}

/** [x] from the edge reading starts at. */
private fun DrawScope.fromStart(x: Float): Float = if (layoutDirection == LayoutDirection.Rtl) size.width - x else x

/** A bar for each colour: rising for amounts, up and down from a line in the middle for two sides. */
private fun DrawScope.bars(colours: List<Color>, look: ChartLook, ink: Color, label: (Int, Offset, Color) -> Unit) {
    val n = colours.size
    val foot = 14.dp.toPx()
    val plot = size.height - foot
    val slot = size.width / n
    val wide = slot * 0.74f
    val zero = if (look == ChartLook.TWO_SIDED) plot / 2 else plot
    colours.forEachIndexed { i, c ->
        val centre = fromStart((i + 0.5f) * slot)
        val value = when (look) {
            ChartLook.ORDERED -> 0.25f + 0.75f * i / (n - 1)
            ChartLook.TWO_SIDED -> 2f * i / (n - 1) - 1
            ChartLook.CATEGORIES -> BAR_HEIGHTS[i % BAR_HEIGHTS.size]
        }
        // The middle bar of two sides is nothing tall, so it keeps enough height to be seen.
        val tall = maxOf(abs(value) * zero, 3.dp.toPx())
        val top = when {
            value == 0f -> zero - tall / 2
            value < 0f -> zero
            else -> zero - tall
        }
        drawRect(c, Offset(centre - wide / 2, top), Size(wide, tall))
        label(i, Offset(centre, size.height - foot / 2), ink)
    }
    drawLine(ink.copy(alpha = 0.5f), Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx())
}

/** A line for each colour. Ramps fan out, and categories cross over, so each is seen against the others. */
private fun DrawScope.lines(colours: List<Color>, look: ChartLook, ink: Color, label: (Int, Offset, Color) -> Unit) {
    val n = colours.size
    val points = 6
    val inset = 6.dp.toPx()
    val wide = size.width - 18.dp.toPx()
    val plot = size.height - inset * 2
    drawLine(ink.copy(alpha = 0.25f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    colours.forEachIndexed { i, c ->
        val end = if (n > 1) i / (n - 1f) else 0.5f
        val start = when (look) {
            ChartLook.ORDERED -> 0.1f * end
            ChartLook.TWO_SIDED -> 0.5f
            // Every other line starts from the far side, so no two start together.
            ChartLook.CATEGORIES -> (if (i % 2 == 0) i / 2 else n - 1 - i / 2) / (n - 1f)
        }
        val at = List(points) { p ->
            val x = p / (points - 1f)
            val ease = x * x * (3 - 2 * x)
            Offset(fromStart(inset + x * (wide - inset)), inset + plot * (1 - (start + (end - start) * ease)))
        }
        val path = Path()
        at.forEachIndexed { p, o -> if (p == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        // Four markers and three kinds of line tell twelve categories apart without their colours.
        val dash = when (if (look == ChartLook.CATEGORIES) i / 4 else 0) {
            0 -> null
            1 -> PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 3.dp.toPx()))
            else -> PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))
        }
        drawPath(path, c, style = Stroke(2.dp.toPx(), pathEffect = dash))
        if (look == ChartLook.CATEGORIES) for (o in at) marker(i % 4, o, c)
        label(i, Offset(fromStart(size.width - 6.dp.toPx()), at.last().y), ink)
    }
}

/** A circle, square, triangle or diamond centred on [at]. */
private fun DrawScope.marker(shape: Int, at: Offset, colour: Color) {
    val r = 3.dp.toPx()
    when (shape) {
        0 -> drawCircle(colour, r, at)
        1 -> drawRect(colour, Offset(at.x - r, at.y - r), Size(r * 2, r * 2))
        else -> {
            val path = Path()
            val tall = r * 1.4f
            path.moveTo(at.x, at.y - tall)
            path.lineTo(at.x + tall, if (shape == 2) at.y + tall else at.y)
            if (shape == 3) path.lineTo(at.x, at.y + tall)
            path.lineTo(at.x - tall, if (shape == 2) at.y + tall else at.y)
            path.close()
            drawPath(path, colour)
        }
    }
}

/** A grid of cells: low to high for ramps, and for categories a pattern that puts different ones side by side. */
private fun DrawScope.heatmap(colours: List<Color>, look: ChartLook, label: (Int, Offset, Color) -> Unit) {
    val n = colours.size
    val gap = 1.dp.toPx()
    val w = size.width / HEAT_COLUMNS
    val h = size.height / HEAT_ROWS
    for (r in 0 until HEAT_ROWS) for (c in 0 until HEAT_COLUMNS) {
        val i = if (look == ChartLook.CATEGORIES) (c + 2 * r) % n else HEAT_RANKS[r * HEAT_COLUMNS + c] * n / HEAT_RANKS.size
        val centre = Offset(fromStart((c + 0.5f) * w), (r + 0.5f) * h)
        drawRect(colours[i], Offset(centre.x - w / 2 + gap / 2, centre.y - h / 2 + gap / 2), Size(w - gap, h - gap))
        label(i, centre, contentOn(colours[i]))
    }
}
