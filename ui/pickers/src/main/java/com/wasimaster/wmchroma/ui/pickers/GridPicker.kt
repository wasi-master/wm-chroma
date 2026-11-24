package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference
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
 * A grid of ready-made colours, for picking by eye in one tap. Each cell is its own button, so
 * TalkBack reads it by name; the cell matching the colour being edited is ringed.
 */
@Composable
fun GridPicker(colour: Colour, describe: (Colour) -> String, modifier: Modifier = Modifier, onPick: (Colour) -> Unit) {
    val haptics = rememberHaptics()
    val cells = remember { gridColours() }
    val chosen = remember(colour, cells) {
        val i = cells.indices.minBy { Difference.deOk(cells[it], colour) }
        i.takeIf { Difference.deOk(cells[it], colour) < 2.0 } ?: -1
    }
    val shape = SquircleShape(6.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (r in 0 until GRID_ROWS) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (c in 0 until GRID_COLS) {
                    val i = r * GRID_COLS + c
                    val cell = cells[i]
                    val label = describe(cell)
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(shape).background(cell.shown())
                            .then(if (i == chosen) Modifier.border(2.5.dp, Color.White, shape).border(1.dp, Color.Black.copy(alpha = 0.5f), shape) else Modifier)
                            .semantics { contentDescription = label; selected = i == chosen }
                            .clickable(role = Role.Button) { haptics.click(); onPick(cell) },
                    )
                }
            }
        }
    }
}
