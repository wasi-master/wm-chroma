// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Grids.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * Two columns on a phone however narrow, and one more for every 200dp past that on wider
 * screens such as tablets.
 */
object TwoOrMore : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val n = maxOf(2, (availableSize / 200.dp.toPx()).toInt())
        val cell = (availableSize - spacing * (n - 1)) / n
        val extra = availableSize - spacing * (n - 1) - cell * n
        return List(n) { if (it < extra) cell + 1 else cell }
    }
}
