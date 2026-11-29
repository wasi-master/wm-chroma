// Copied from ui/pickers/src/main/java/com/wasimaster/wmchroma/ui/pickers/GridPicker.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown

const val GRID_COLS = 12
const val GRID_ROWS = 10

/**
 * The grid's colours, row by row from the lightest: the first column greys, then eleven hues
 * evenly spaced in OKLCH, each a little under the most vivid chroma sRGB holds at that
 * lightness, so neighbours stay apart. Even steps of OKLCH lightness make the rows look even.
 */
fun gridColours(): List<Colour> {
    val out = ArrayList<Colour>(GRID_COLS * GRID_ROWS)
    for (r in 0 until GRID_ROWS) {
        val l = 0.96 - r * (0.96 - 0.2) / (GRID_ROWS - 1)
        for (c in 0 until GRID_COLS) {
            if (c == 0) { out += Colour(Space.OKLCH, l, 0.0, 0.0).mapped(); continue }
            val h = (25.0 + (c - 1) * 360.0 / (GRID_COLS - 1)) % 360
            out += Colour(Space.OKLCH, l, GamutEdge.maxChroma(l, h, Gamut.SRGB) * 0.94, h).mapped()
        }
    }
    return out
}

/**
 * A grid of ready-made colours, for picking by eye in one tap. A touch shows the cell under the
 * finger at once, with the colour in a bubble above it, and a drag runs across the cells; the
 * colour is kept when the finger lifts, as on the planes. The ring round the chosen cell travels
 * to a new one. Each cell is still its own choice, so TalkBack reads it by name, its row and
 * column and whether it is the one chosen, and a keyboard can press it.
 */
@Composable
fun GridPicker(
    colour: Colour,
    describe: (Colour) -> String,
    modifier: Modifier = Modifier,
    onPreview: (Colour) -> Unit = {},
    onPick: (Colour) -> Unit,
) {
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val cc = LocalChromaColors.current
    val cells = remember { gridColours() }
    val chosen = remember(colour, cells) {
        val i = cells.indices.minBy { Difference.deOk(cells[it], colour) }
        i.takeIf { Difference.deOk(cells[it], colour) < 2.0 } ?: -1
    }
    val preview by rememberUpdatedState(onPreview)
    val pick by rememberUpdatedState(onPick)
    val gap = 3.dp
    val shape = SquircleShape(6.dp)

    // Where the ring sits, in cells (column, row), so it needs no size to start from.
    fun spotOf(i: Int) = Offset((i % GRID_COLS).toFloat(), (i / GRID_COLS).toFloat())
    val spot = remember { Animatable(spotOf(chosen.coerceAtLeast(0)), Offset.VectorConverter) }
    var ringed by remember { mutableStateOf(chosen >= 0) }
    // Read here, in composition: drawing cannot read the gamut and vision locals.
    val chosenShown = if (chosen >= 0) cells[chosen].shown() else Color.Unspecified
    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val ring by animateFloatAsState(if (pressed) 1.18f else 1f, motion.release(), label = "ring")
    LaunchedEffect(chosen) {
        if (chosen < 0) { ringed = false; return@LaunchedEffect }
        val to = spotOf(chosen)
        if (!ringed || motion.still) { spot.snapTo(to); ringed = true }
        else spot.animateTo(to, if (dragging) motion.snap() else motion.glide())
    }

    Column(
        modifier
            .pointerInput(Unit) {
                val g = gap.toPx()
                fun at(p: Offset): Int {
                    val cw = (size.width - g * (GRID_COLS - 1)) / GRID_COLS
                    val ch = (size.height - g * (GRID_ROWS - 1)) / GRID_ROWS
                    val c = (p.x / (cw + g)).toInt().coerceIn(0, GRID_COLS - 1)
                    val r = (p.y / (ch + g)).toInt().coerceIn(0, GRID_ROWS - 1)
                    return r * GRID_COLS + c
                }
                awaitEachGesture {
                    // Taken before the cells see it, so they act only for TalkBack and keys.
                    val down = awaitFirstDown(pass = PointerEventPass.Initial)
                    down.consume()
                    var i = at(down.position)
                    pressed = true
                    preview(cells[i])
                    var moved = false
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) { p.consume(); break }
                        if (p.positionChange() != Offset.Zero) {
                            p.consume()
                            val j = at(p.position)
                            if (j != i) { i = j; moved = true; dragging = true; haptics.tick(); preview(cells[i]) }
                        }
                    }
                    pressed = false
                    dragging = false
                    if (!moved) haptics.click()
                    pick(cells[i])
                }
            }
            .drawWithContent {
                drawContent()
                if (!ringed) return@drawWithContent
                val g = gap.toPx()
                val cw = (size.width - g * (GRID_COLS - 1)) / GRID_COLS
                val ch = (size.height - g * (GRID_ROWS - 1)) / GRID_ROWS
                val s = spot.value
                val centre = Offset(s.x * (cw + g) + cw / 2, s.y * (ch + g) + ch / 2)
                val w = cw * ring; val h = ch * ring
                val outer = 2.dp.toPx()
                translate(centre.x - w / 2 - outer, centre.y - h / 2 - outer) {
                    drawOutline(shape.createOutline(Size(w + outer * 2, h + outer * 2), layoutDirection, this), Color.Black.copy(alpha = 0.45f), style = Stroke(1.dp.toPx()))
                }
                translate(centre.x - w / 2, centre.y - h / 2) {
                    drawOutline(shape.createOutline(Size(w, h), layoutDirection, this), Color.White, style = Stroke(3.dp.toPx()))
                }
                if (chosen >= 0) colourBubble(centre, chosenShown, ((ring - 1f) / 0.18f).coerceIn(0f, 1f), cc.checkerA)
            }
            .selectableGroup()
            .semantics { collectionInfo = CollectionInfo(GRID_ROWS, GRID_COLS) },
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (r in 0 until GRID_ROWS) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until GRID_COLS) {
                    val i = r * GRID_COLS + c
                    val cell = cells[i]
                    val isChosen = i == chosen
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(shape).background(cell.shown())
                            .semantics { contentDescription = describe(cell); collectionItemInfo = CollectionItemInfo(r, 1, c, 1) }
                            .selectable(isChosen, role = Role.RadioButton) { haptics.click(); pick(cell) },
                    )
                }
            }
        }
    }
}
