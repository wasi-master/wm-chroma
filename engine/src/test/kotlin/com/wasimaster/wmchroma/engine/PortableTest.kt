package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.platform.ByteCursor
import com.wasimaster.wmchroma.engine.platform.Heap
import com.wasimaster.wmchroma.engine.platform.fixedPortable
import com.wasimaster.wmchroma.engine.platform.hexDigits
import com.wasimaster.wmchroma.engine.platform.roundLong
import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import com.wasimaster.wmchroma.engine.platform.utf16be
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.Locale
import java.util.PriorityQueue
import kotlin.random.Random

/** What the browser uses in place of java.* gives what Java gives. */
class PortableTest {
    @Test fun numbersAreWrittenAsJavaWritesThem() {
        val r = Random(7)
        val edges = listOf(0.0, -0.0, 0.5, 1.5, 0.05, 0.15, 0.25, 1.005, 2.675, 9.995, 99.95, 0.999999, 1e-7, -1e-7, 1e15, 123456789012.5, 1e21, Double.MIN_VALUE, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)
        val random = List(20_000) { (r.nextDouble() - 0.5) * listOf(1e-6, 1.0, 360.0, 1e9)[it % 4] }
        // Halves written in decimal, where the rounding rule shows.
        val ties = List(5_000) { (r.nextInt(-200_000, 200_000) * 10 + 5) / 10_000.0 }
        for (v in edges + random + ties) for (p in 0..8) {
            assertEquals("$v to $p places", String.format(Locale.ROOT, "%.${p}f", v), fixedPortable(v, p))
        }
    }

    @Test fun hexAndAnglesAndRoundingMatch() {
        val r = Random(11)
        for (v in List(2_000) { r.nextInt() } + listOf(0, -1, 255, Int.MIN_VALUE, Int.MAX_VALUE)) {
            assertEquals("%08X".format(Locale.ROOT, v), hexDigits(v, 8, upper = true))
            assertEquals("%02x".format(Locale.ROOT, v), hexDigits(v, 2))
        }
        for (v in List(2_000) { (r.nextDouble() - 0.5) * 2000 } + listOf(0.5, -0.5, 2.5, -2.5, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertEquals(Math.toRadians(v), toRadians(v), 0.0)
            assertEquals(Math.toDegrees(v), toDegrees(v), 0.0)
            assertEquals(Math.round(v), roundLong(v))
        }
    }

    @Test fun theHeapBreaksTiesAsPriorityQueueDoes() {
        val r = Random(3)
        repeat(200) {
            val order = compareByDescending<Pair<Int, Int>> { it.first }
            val java = PriorityQueue(order)
            val ours = Heap(order)
            repeat(300) { i ->
                if (r.nextInt(3) == 0) {
                    assertEquals(java.poll(), ours.poll())
                } else {
                    val item = r.nextInt(6) to i
                    java.add(item)
                    ours += item
                }
                assertEquals(java.toList(), ours.toList())
            }
        }
    }

    @Test fun utf16ReadsAsJavaReadsIt() {
        for (s in listOf("", "Café", "日本", "A😀B")) {
            val bytes = s.toByteArray(Charsets.UTF_16BE)
            assertEquals(s, utf16be(bytes))
        }
        assertEquals("A�", utf16be(byteArrayOf(0, 65, 0)))
    }

    @Test fun theCursorStopsAtTheEnd() {
        val c = ByteCursor(byteArrayOf(0x7F, 1, 2))
        assertEquals(0x7F01, c.s16())
        assertThrows(IllegalArgumentException::class.java) { c.s32() }
        assertThrows(IllegalArgumentException::class.java) { ByteCursor(ByteArray(2)).take(3) }
        assertThrows(IllegalArgumentException::class.java) { ByteCursor(ByteArray(2)).take(-1) }
    }
}
