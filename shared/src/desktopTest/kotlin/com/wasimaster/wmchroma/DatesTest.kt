package com.wasimaster.wmchroma

import com.wasimaster.wmchroma.compat.DateTimeFormatter
import com.wasimaster.wmchroma.compat.LocalDate
import com.wasimaster.wmchroma.compat.timeOfDay
import com.wasimaster.wmchroma.res.Strings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

/** The dates against java.time, which the phone uses. */
class DatesTest {
    private val zone = TimeZone.getDefault()

    @After
    fun restore() {
        TimeZone.setDefault(zone)
        Strings.american = false
    }

    @Test
    fun `days become the same dates`() {
        val weekday = java.time.format.DateTimeFormatter.ofPattern("EEE", Locale.UK)
        val full = java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.UK)
        for (day in -200_000L..200_000L step 13) {
            val theirs = java.time.LocalDate.ofEpochDay(day)
            val ours = LocalDate.ofEpochDay(day)
            assertEquals(theirs.toString(), ours.toString())
            assertEquals(theirs.dayOfMonth, ours.dayOfMonth)
            assertEquals(theirs.format(weekday), ours.format(DateTimeFormatter.ofPattern("EEE")))
            assertEquals(theirs.format(full), ours.format(DateTimeFormatter.FULL))
        }
    }

    @Test
    fun `an instant falls on the same local day and time`() {
        for (id in listOf("UTC", "Asia/Dhaka", "Asia/Kathmandu", "America/New_York", "Pacific/Kiritimati", "Pacific/Pago_Pago")) {
            TimeZone.setDefault(TimeZone.getTimeZone(id))
            for (i in -500L..500L) {
                val ms = 1_770_000_000_000L + i * 7 * 3_601_000L
                val there = Instant.ofEpochMilli(ms).atZone(ZoneId.of(id))
                assertEquals("$id $ms", there.toLocalDate().toString(), LocalDate.at(ms).toString())
                assertEquals("$id $ms", "%02d:%02d".format(there.hour, there.minute), timeOfDay(ms))
            }
        }
    }

    @Test
    fun `American English has its own order and a twelve-hour clock`() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Strings.american = true
        assertEquals("Saturday, January 31, 2026", LocalDate.at(1_769_817_600_000L).format(DateTimeFormatter.FULL))
        assertEquals("12:00 AM", timeOfDay(0))
        assertEquals("12:30 PM", timeOfDay(45_000_000))
        assertEquals("1:05 PM", timeOfDay(47_100_000))
    }
}
