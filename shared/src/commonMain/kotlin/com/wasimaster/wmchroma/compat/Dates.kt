package com.wasimaster.wmchroma.compat

import com.wasimaster.wmchroma.engine.platform.nowMillis
import com.wasimaster.wmchroma.res.Strings

// java.time as the screens use it, in English, as all of the app's text is.

/** How far local time is ahead of UTC at [millis], in minutes. */
internal expect fun utcOffsetMinutes(millis: Long): Int

private const val DAY = 86_400_000L

private fun localMillis(millis: Long): Long = millis + utcOffsetMinutes(millis) * 60_000L

private val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
private val DAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

class LocalDate private constructor(private val epochDay: Long) {
    private val year: Int
    private val month: Int
    val dayOfMonth: Int

    init {
        // Days to a date in the proleptic Gregorian calendar, counting years from 1 March.
        val z = epochDay + 719468
        val era = z.floorDiv(146097L)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        dayOfMonth = (doy - (153 * mp + 2) / 5 + 1).toInt()
        month = (if (mp < 10) mp + 3 else mp - 9).toInt()
        year = (yoe + era * 400 + if (month <= 2) 1 else 0).toInt()
    }

    private val weekday: String get() = DAYS[(epochDay + 3).mod(7)]
    private val monthName: String get() = MONTHS[month - 1]

    fun toEpochDay(): Long = epochDay

    fun format(f: DateTimeFormatter): String = when (f) {
        DateTimeFormatter.WEEKDAY -> weekday.take(3)
        DateTimeFormatter.DAY_MONTH -> "$dayOfMonth ${monthName.take(3)}"
        DateTimeFormatter.MEDIUM -> if (Strings.american) "${weekday.take(3)}, ${monthName.take(3)} $dayOfMonth" else "${weekday.take(3)} $dayOfMonth ${monthName.take(3)}"
        DateTimeFormatter.FULL -> if (Strings.american) "$weekday, $monthName $dayOfMonth, $year" else "$weekday, $dayOfMonth $monthName $year"
    }

    /** Year, month and day, as 2026-01-31. */
    override fun toString(): String = "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${dayOfMonth.toString().padStart(2, '0')}"

    companion object {
        fun now(): LocalDate = at(nowMillis())
        fun ofEpochDay(day: Long): LocalDate = LocalDate(day)

        /** The local date at [millis]. */
        fun at(millis: Long): LocalDate = LocalDate(localMillis(millis).floorDiv(DAY))
    }
}

enum class FormatStyle { FULL }

enum class DateTimeFormatter {
    WEEKDAY, DAY_MONTH, MEDIUM, FULL;

    companion object {
        fun ofPattern(pattern: String): DateTimeFormatter = when (pattern) {
            "EEE" -> WEEKDAY
            "d MMM" -> DAY_MONTH
            else -> throw IllegalArgumentException("No such pattern here: $pattern")
        }

        @Suppress("UNUSED_PARAMETER")
        fun ofLocalizedDate(style: FormatStyle): DateTimeFormatter = FULL
    }
}

/** The local time at [millis]: "14:05", or "2:05 PM" in American English. */
fun timeOfDay(millis: Long = nowMillis()): String {
    val minutes = (localMillis(millis).mod(DAY) / 60_000L).toInt()
    val h = minutes / 60
    val m = (minutes % 60).toString().padStart(2, '0')
    return if (Strings.american) "${(h + 11) % 12 + 1}:$m ${if (h < 12) "AM" else "PM"}" else "${h.toString().padStart(2, '0')}:$m"
}
