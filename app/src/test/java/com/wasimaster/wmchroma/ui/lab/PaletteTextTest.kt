package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.make.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaletteTextTest {
    @Test fun aPaletteReadsBackExactly() {
        val palette = listOf(
            Slot(Colour.oklch(0.6234567891234, 0.1234567891234, 123.45678912345), locked = true),
            Slot(Colour.oklch(0.5, 0.0, Double.NaN)),
            Slot(Colour.White),
        )
        assertEquals(palette, PaletteText.read(PaletteText.write(palette)))
    }

    @Test fun textItDidNotWriteIsNoPalette() {
        assertNull(PaletteText.read(""))
        assertNull(PaletteText.read("nowhere,1,2,3,1,0"))
        assertNull(PaletteText.read("oklch,1,2"))
    }
}
