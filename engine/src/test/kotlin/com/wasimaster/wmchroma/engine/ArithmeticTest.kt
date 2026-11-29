package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.parse.Arithmetic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ArithmeticTest {
    private fun same(want: Double, text: String) {
        val got = Arithmetic.eval(text)
        assertNotNull(text, got)
        assertEquals(text, want, got!!, 1e-12)
    }

    @Test fun aPlainNumberIsItself() {
        same(0.0, "0")
        same(128.0, "128")
        same(0.125, "0.125")
        same(0.125, "0,125")
        same(0.5, ".5")
        same(5.0, "5.")
        same(-12.5, "-12.5")
        same(7.0, "  7 ")
    }

    @Test fun aUnitAfterTheNumberIsLeftOut() {
        same(53.2, "53.2%")
        same(53.2, "53,2 %")
        same(264.0, "264°")
        same(15.0, "10%+5%")
        same(30.0, "(10+5)%*2")
    }

    @Test fun theBugThatStartedThis() = same(20.0, "10*2")

    @Test fun timesAndOverComeBeforePlusAndMinus() {
        same(14.0, "2+3*4")
        same(2.0, "8-12/2")
        same(3.0, "10-4-3")
        same(2.0, "16/4/2")
        same(8.0, "16/4*2")
        same(112.5, "(255-30)/2")
        same(42.0, "((2+4)*(3+4))")
    }

    @Test fun theSignsOnAKeyboardAllWork() {
        same(20.0, "10×2")
        same(5.0, "10÷2")
        same(8.0, "10−2")
        same(8.0, "10 - 2")
        same(3.0, "1,5 + 1,5")
        // Arabic-Indic digits, with their own decimal sign.
        same(12.5, "١٢٫٥")
    }

    @Test fun aMinusCanStandInFront() {
        same(-6.0, "2*-3")
        same(6.0, "-2*-3")
        same(-5.0, "-(2+3)")
        same(5.0, "2--3")
        same(5.0, "--5")
        same(5.0, "+5")
    }

    @Test fun whatIsNoSumGivesNothing() {
        for (t in listOf(
            "", "   ", "—", "abc", "12abc", "1e3", "0x10", ".", "-", "*2", "2*", "2+", "2**3", "1.2.3", "1.234,5",
            "(2+3", "2+3)", "()", "2(3)", "10%5", "5%%", "%", "%5", "1 2", "1;2", "\u0000", "1\u0000",
        )) assertNull("\"$t\"", Arithmetic.eval(t))
    }

    @Test fun dividingByZeroGivesNothing() {
        for (t in listOf("1/0", "0/0", "1÷0.0", "1/(2-2)", "1/-0", "5+1/0")) assertNull(t, Arithmetic.eval(t))
    }

    @Test fun aLongTextGivesNothingAndDeepBracketsAreSafe() {
        assertEquals(1.0, Arithmetic.eval("1".padStart(Arithmetic.MAX_LENGTH, '0'))!!, 0.0)
        assertNull(Arithmetic.eval("1".padStart(Arithmetic.MAX_LENGTH + 1, '0')))
        assertNull(Arithmetic.eval("(".repeat(100_000)))
        val deep = (Arithmetic.MAX_LENGTH - 1) / 2
        assertEquals(1.0, Arithmetic.eval("(".repeat(deep) + "1" + ")".repeat(deep))!!, 0.0)
        assertNull(Arithmetic.eval("(".repeat(Arithmetic.MAX_LENGTH)))
    }
}
