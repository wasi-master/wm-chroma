package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.play.HexHint
import com.wasimaster.wmchroma.engine.play.HexLevel
import com.wasimaster.wmchroma.engine.play.HexLog
import com.wasimaster.wmchroma.engine.play.HexPuzzle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HexPuzzleTest {
    private val day = 20_786L
    private val near = HexLevel.NEAR

    private fun text(epochDay: Long) = HexPuzzle.text(HexPuzzle.target(epochDay))

    /** [day] found on the first try, on the day itself. */
    private fun HexLog.find(day: Long, today: Long = day) = guess(day, near, HexPuzzle.target(day), today)

    /** Five tries on [day] that all miss. */
    private fun HexLog.miss(day: Long): HexLog =
        (1..HexPuzzle.TRIES).fold(this) { log, i -> log.guess(day, near, HexPuzzle.target(day) xor i, day) }

    /** Worked out by a separate Python version, which also gave SplitMix64's published first output for seed 0. */
    @Test fun everyPhoneGetsTheseTargets() {
        // Day 0 is SplitMix64's first output for seed 0, E220A8397B1DCDAF, cut to 24 bits.
        assertEquals("1DCDAF", text(0))
        for ((date, code) in listOf(
            "2026-01-01" to "3879FA", "2026-11-29" to "6EF18F", "2026-12-01" to "FF74D1",
            "2028-02-29" to "EF9DB0", "2100-01-01" to "305DF8",
        )) assertEquals(date, code, text(LocalDate.parse(date).toEpochDay()))
        assertEquals("000000", text(-1))
        assertEquals(LocalDate.parse("2026-01-01").toEpochDay(), HexPuzzle.FIRST_DAY)
    }

    @Test fun codesKeepTheirLeadingZeros() {
        assertEquals("000A0F", HexPuzzle.text(0x000A0F))
        assertEquals(listOf(0, 0, 0, 10, 0, 15), HexPuzzle.digits(0x000A0F))
        assertEquals(listOf(15, 15, 15, 15, 15, 15), HexPuzzle.digits(0xFFFFFF))
    }

    @Test fun hintsAtEveryLevel() {
        // Digit by digit, the target is: the same, 3 up, 4 up, 3 down, 4 down, 15 up.
        val target = 0x58955F
        val guess = 0x555890
        assertEquals(
            listOf(HexHint.RIGHT, HexHint.UP, HexHint.FAR_UP, HexHint.DOWN, HexHint.FAR_DOWN, HexHint.FAR_UP),
            HexPuzzle.hints(target, guess, HexLevel.NEAR),
        )
        assertEquals(
            listOf(HexHint.RIGHT, HexHint.UP, HexHint.UP, HexHint.DOWN, HexHint.DOWN, HexHint.UP),
            HexPuzzle.hints(target, guess, HexLevel.ARROWS),
        )
        assertEquals(listOf(HexHint.RIGHT) + List(5) { HexHint.WRONG }, HexPuzzle.hints(target, guess, HexLevel.RIGHT))
        for (level in HexLevel.entries) assertEquals(List(6) { HexHint.RIGHT }, HexPuzzle.hints(target, target, level))
    }

    /** Halving what's left for each digit, all six at once, always gets there in time with arrows. */
    @Test fun arrowsAloneAreEnough() {
        for (d in HexPuzzle.FIRST_DAY until HexPuzzle.FIRST_DAY + 400) {
            val target = HexPuzzle.target(d)
            val low = IntArray(6)
            val high = IntArray(6) { 15 }
            var tries = 0
            var found = false
            while (!found) {
                val digits = IntArray(6) { (low[it] + high[it]) / 2 }
                tries++
                val hints = HexPuzzle.hints(target, digits.fold(0) { v, x -> (v shl 4) or x }, HexLevel.ARROWS)
                for ((i, h) in hints.withIndex()) when (h) {
                    HexHint.UP -> low[i] = digits[i] + 1
                    HexHint.DOWN -> high[i] = digits[i] - 1
                    else -> { low[i] = digits[i]; high[i] = digits[i] }
                }
                found = hints.all { it == HexHint.RIGHT }
            }
            assertTrue("day $d took $tries", tries <= HexPuzzle.TRIES)
        }
    }

    @Test fun aGameEndsWhenFoundOrOutOfTries() {
        val won = HexLog().find(day)
        assertTrue(won[day]!!.won)
        assertSame(won, won.guess(day, near, 0x123456, day))
        val lost = HexLog().miss(day)
        assertTrue(lost[day]!!.over)
        assertFalse(lost[day]!!.won)
        assertSame(lost, lost.find(day))
    }

    @Test fun theFirstGuessSetsTheLevelAndNoGuessCountsTwice() {
        val log = HexLog().guess(day, HexLevel.RIGHT, 0x123456, day).guess(day, HexLevel.NEAR, 0x654321, day)
        assertEquals(HexLevel.RIGHT, log[day]!!.level)
        assertEquals(listOf(0x123456, 0x654321), log[day]!!.guesses)
        assertSame(log, log.guess(day, HexLevel.RIGHT, 0x123456, day))
        assertSame(log, log.guess(day, HexLevel.RIGHT, 0x1000000, day))
        assertSame(log, log.guess(day, HexLevel.RIGHT, -1, day))
    }

    @Test fun streaksCountDaysInARow() {
        val log = HexLog().find(day - 5).find(day - 4).find(day - 3).find(day - 1)
        assertEquals(1, log.streak(day))
        assertEquals(3, log.best())
        assertEquals(2, log.find(day).streak(day))
        assertEquals(0, log.miss(day).streak(day))
        assertEquals(0, log.streak(day + 1))
        assertEquals(0, HexLog().streak(day))
        assertEquals(0, HexLog().best())
    }

    @Test fun theArchiveLeavesTheStreakAlone() {
        val log = HexLog().find(day - 3).find(day - 1).find(day)
        val filled = log.find(day - 2, today = day)
        assertTrue(filled[day - 2]!!.won)
        assertEquals(2, log.streak(day))
        assertEquals(2, filled.streak(day))
        assertEquals(2, filled.best())
        // A game begun on its day but finished later does not count either.
        val late = log.guess(day + 1, near, HexPuzzle.target(day + 1) xor 1, day + 1).find(day + 1, today = day + 2)
        assertTrue(late[day + 1]!!.won)
        assertEquals(0, late.streak(day + 2))
        assertEquals(2, late.best())
    }

    @Test fun aWrongClockLosesNothing() {
        val log = HexLog().find(day - 1).find(day)
        // A day still to come can't be played.
        assertSame(log, log.find(day + 1, today = day))
        // The clock jumps ten years ahead and a game is played, and then it is put right.
        val ahead = log.find(day + 3650)
        assertEquals(1, ahead.streak(day + 3650))
        assertEquals(2, ahead.streak(day))
        assertEquals(3, ahead.find(day + 1).streak(day + 1))
        // The clock goes back a year, past every game. Only what it shows changes, not what is kept.
        assertEquals(0, ahead.streak(day - 365))
        val back = ahead.guess(day - 365, near, 0x123456, day - 365)
        assertEquals(2, back.streak(day))
        assertEquals(ahead[day], back[day])
        assertEquals(ahead[day + 3650], back[day + 3650])
    }

    @Test fun theLogReadsBackAsItWasWritten() {
        val log = HexLog().miss(day - 2).find(day - 1).guess(day, HexLevel.ARROWS, 0x00000A, day).find(day - 9, today = day)
        val read = HexLog.parse(log.text())
        assertEquals(log.text(), read.text())
        for (d in listOf(day - 9, day - 2, day - 1, day)) assertEquals(log[d], read[d])
        assertEquals("$day 1 1 00000A", log.text().lines().last())
        assertEquals("", HexLog().text())
        assertNull(HexLog.parse("")[day])
    }

    @Test fun aDamagedLineTakesNoOtherWithIt() {
        val target = HexPuzzle.text(HexPuzzle.target(day + 6))
        val log = HexLog.parse(
            """
            $day 0 1 123456
            nonsense
            ${day + 1} 9 1 123456
            ${day + 2} 0 x 123456
            ${day + 3} 0 1 12345
            ${day + 4} 0 1
            ${day + 5} 0 1 123456 123456
            ${day + 6} 0 1 $target 123456
            ${day + 7} 0 1 000001 000002 000003 000004 000005 000006
            ${day + 8} 2 0 ABCDEF
            $day 0 1 123456 654321
            """.trimIndent(),
        )
        for (d in 1L..7L) assertNull("day + $d", log[day + d])
        assertNotNull(log[day + 8])
        // The same day twice: the one that got further is kept.
        assertEquals(listOf(0x123456, 0x654321), log[day]!!.guesses)
    }
}
