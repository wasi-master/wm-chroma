package com.wasimaster.wmchroma.bridge

import android.content.Intent
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What another app sends the picker, and what it gets back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PickContractTest {
    private fun ask() = Intent(PickContract.ACTION_PICK_COLOR)

    @Test fun nothingSentStartsFromNothing() {
        val r = PickContract.request(ask())
        assertNull(r.initial)
        assertFalse(r.alpha)
        assertNull(r.title)
    }

    @Test fun textBeatsAnIntAndAnyFormatIsRead() {
        val r = PickContract.request(ask().putExtra(PickContract.EXTRA_COLOR_TEXT, "oklch(70% 0.1 200)").putExtra(PickContract.EXTRA_COLOR, 0xFF000000.toInt()))
        assertEquals(0.70, r.initial!!.to(Space.OKLCH).c1, 1e-9)
    }

    @Test fun openIntentsColourIsRead() {
        val r = PickContract.request(Intent(PickContract.OI_ACTION_PICK_COLOR).putExtra(PickContract.OI_EXTRA_COLOR, 0xFF336699.toInt()))
        assertEquals(0xFF336699.toInt(), r.initial!!.toArgb())
    }

    @Test fun aLongIsTakenAsAColour() {
        val r = PickContract.request(ask().putExtra(PickContract.EXTRA_COLOR, 0xFF112233L))
        assertEquals(0xFF112233.toInt(), r.initial!!.toArgb())
    }

    @Test fun opacityIsDroppedUnlessAskedFor() {
        val seeThrough = 0x80FF0000.toInt()
        assertEquals(1.0, PickContract.request(ask().putExtra(PickContract.EXTRA_COLOR, seeThrough)).initial!!.alpha, 0.0)
        val kept = PickContract.request(ask().putExtra(PickContract.EXTRA_COLOR, seeThrough).putExtra(PickContract.EXTRA_ALPHA, true))
        assertTrue(kept.alpha)
        assertEquals(0x80 / 255.0, kept.initial!!.alpha, 1e-9)
    }

    @Test fun titleIsTrimmedAndBlankIsNone() {
        assertEquals("Text colour", PickContract.request(ask().putExtra(Intent.EXTRA_TITLE, "  Text colour ")).title)
        assertNull(PickContract.request(ask().putExtra(Intent.EXTRA_TITLE, "   ")).title)
    }

    @Test fun nonsenseIsIgnored() {
        assertNull(PickContract.request(ask().putExtra(PickContract.EXTRA_COLOR_TEXT, "not a colour").putExtra(PickContract.EXTRA_COLOR, "red")).initial)
    }

    @Test fun resultCarriesEveryForm() {
        val out = PickContract.result(Colour.fromArgb(0xFF2266AA.toInt()), alpha = false, name = "Sea")
        assertEquals(0xFF2266AA.toInt(), out.getIntExtra(PickContract.EXTRA_COLOR, 0))
        assertEquals(0xFF2266AA.toInt(), out.getIntExtra(PickContract.OI_EXTRA_COLOR, 0))
        assertEquals("#2266aa", out.getStringExtra(PickContract.EXTRA_HEX))
        assertTrue(out.getStringExtra(PickContract.EXTRA_OKLCH)!!.startsWith("oklch("))
        assertEquals("Sea", out.getStringExtra(PickContract.EXTRA_NAME))
    }

    @Test fun resultIsOpaqueUnlessOpacityWasAskedFor() {
        val c = Colour.fromArgb(0x80FF0000.toInt())
        assertEquals("#ff0000", PickContract.result(c, alpha = false, name = null).getStringExtra(PickContract.EXTRA_HEX))
        assertEquals(0xFF, PickContract.result(c, alpha = false, name = null).getIntExtra(PickContract.EXTRA_COLOR, 0) ushr 24)
        assertEquals("#ff000080", PickContract.result(c, alpha = true, name = null).getStringExtra(PickContract.EXTRA_HEX))
    }

    @Test fun aWideColourKeepsItsGamutInOklch() {
        val p3 = Colour(Space.DISPLAY_P3, 0.0, 1.0, 0.0)
        val out = PickContract.result(p3, alpha = false, name = null)
        assertFalse(out.hasExtra(PickContract.EXTRA_NAME))
        val back = com.wasimaster.wmchroma.engine.parse.Parse.colour(out.getStringExtra(PickContract.EXTRA_OKLCH)!!)!!
        assertFalse(back.inGamut())
    }
}
