package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.make.ColourPath
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.engine.make.RampOrder
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Slot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RolledTextTest {
    private val palette = listOf(Slot(Colour.oklch(0.6234567891234, 0.12, 123.4), locked = true), Slot(Colour.White))

    @Test fun aStepReadsBackWithItsPath() {
        for (path in listOf(null, ColourPath.around(200.0).copy(chroma = 0.2))) {
            val step = Rolled(palette, path)
            assertEquals(step, RolledText.read(RolledText.write(step)))
        }
    }

    @Test fun aStepFromBeforePathsReadsAsItDid() {
        assertEquals(Rolled(palette), RolledText.read(PaletteText.write(palette)))
        assertEquals(PaletteText.write(palette), RolledText.write(Rolled(palette)))
    }

    @Test fun aPathThatCannotBeReadLeavesItsPalette() {
        assertEquals(Rolled(palette), RolledText.read(PaletteText.write(palette) + "|nonsense"))
        assertNull(RolledText.read("nonsense|" + ColourPath.around(0.0).text()))
    }

    @Test fun everyRuleHasANameAndKeepsLockedColours() {
        for (order in RampOrder.entries) assertEquals(order, ExtraRule.order(ExtraRule.of(order)))
        for (id in listOf(null, "nowhere", "ramp-nowhere", ExtraRule.PATH) + Rule.entries.map { it.id }) assertNull(ExtraRule.order(id))
        assertEquals(R.string.rule_any, ruleLabel(null))
        assertEquals(R.string.r_complementary, ruleLabel("nowhere"))
        val from = Rolled(palette + List(3) { Slot(Colour.White) })
        for (id in listOf(null, ExtraRule.PATH) + Rule.entries.map { it.id } + RampOrder.entries.map { ExtraRule.of(it) }) {
            val next = from.next(id, Generator(1), Random(1))
            assertEquals(5, next.slots.size)
            assertEquals(palette[0], next.slots[0])
            if (id == ExtraRule.PATH) assertNotNull(next.path) else assertNull(next.path)
        }
    }
}
