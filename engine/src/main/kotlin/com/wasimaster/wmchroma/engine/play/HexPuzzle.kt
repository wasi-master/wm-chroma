package com.wasimaster.wmchroma.engine.play

/**
 * How much the daily puzzle says about each digit of a guess. A day has one target, whichever
 * level it is played at. [id] is what a saved game holds, so it never changes.
 */
enum class HexLevel(val id: Int) {
    /** Which way to go, and whether it is near or far. */
    NEAR(0),

    /** Which way to go. */
    ARROWS(1),

    /** Only whether the digit is right. */
    RIGHT(2),
    ;

    companion object {
        fun of(id: Int): HexLevel? = entries.firstOrNull { it.id == id }
    }
}

/** What a guess's digit is told. Up means the target's digit is higher. */
enum class HexHint { RIGHT, UP, FAR_UP, DOWN, FAR_DOWN, WRONG }

/** The daily puzzle: find the day's colour, a hex value, in [TRIES] guesses. */
object HexPuzzle {
    const val TRIES = 5
    const val DIGITS = 6

    /** The most a digit can be out by and still count as near. */
    const val NEAR = 3

    /** 1 January 2026, as days since 1970: the archive starts here. */
    const val FIRST_DAY = 20_454L

    /**
     * The day's target, 0xRRGGBB. [epochDay] is the local date as days since 1 January 1970.
     *
     * The same date has to give the same colour on every phone and in every version of the app,
     * so the whole recipe is written out here and must never change. kotlin.random is no use for
     * this: its sequence may differ between Kotlin versions. This is one step of SplitMix64 (Steele,
     * Lea and Flood, 2014), in 64-bit arithmetic that wraps round, with shifts that fill with zeros:
     *
     *     z = (epochDay + 1) × 9E3779B97F4A7C15
     *     z = (z xor (z >>> 30)) × BF58476D1CE4E5B9
     *     z = (z xor (z >>> 27)) × 94D049BB133111EB
     *     z = z xor (z >>> 31)
     *     target = the lowest 24 bits of z
     *
     * The three constants do not fit a signed Long as written, so the code has them less 2^64,
     * which is the same 64 bits. HexPuzzleTest holds some days' targets, worked out apart from this code.
     */
    fun target(epochDay: Long): Int {
        var z = (epochDay + 1) * -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        z = z xor (z ushr 31)
        return (z and 0xFFFFFF).toInt()
    }

    /** The six hex digits of [rgb], each 0 to 15, first to last. */
    fun digits(rgb: Int): List<Int> = (DIGITS - 1 downTo 0).map { (rgb shr (4 * it)) and 0xF }

    /** [rgb] as six capital hex digits, with no #. */
    fun text(rgb: Int): String = rgb.toString(16).padStart(DIGITS, '0').uppercase()

    /** What each digit of [guess] is told at [level]. */
    fun hints(target: Int, guess: Int, level: HexLevel): List<HexHint> = digits(target).zip(digits(guess)) { t, g ->
        val off = t - g
        val far = level == HexLevel.NEAR && kotlin.math.abs(off) > NEAR
        when {
            off == 0 -> HexHint.RIGHT
            level == HexLevel.RIGHT -> HexHint.WRONG
            off > 0 -> if (far) HexHint.FAR_UP else HexHint.UP
            else -> if (far) HexHint.FAR_DOWN else HexHint.DOWN
        }
    }
}

/** One day's game. [live] while every guess was made on the puzzle's own day, which a streak asks for. */
data class HexGame(val day: Long, val level: HexLevel, val live: Boolean, val guesses: List<Int>) {
    val won: Boolean get() = guesses.lastOrNull() == HexPuzzle.target(day)
    val over: Boolean get() = won || guesses.size >= HexPuzzle.TRIES
}

/**
 * Every daily game played, one for each day. A log never changes: a guess makes a new one.
 *
 * The clock can be wrong, be put right, or move back over a date line, so nothing here trusts it:
 * - A game is kept under its puzzle's day, and guesses are only ever added. No date clears,
 *   replaces or shortens a game.
 * - No streak is stored. Each is counted from the games when asked for, so a clock a year out
 *   shows a wrong streak only until it is put right.
 * - A guess for a day still to come, by the clock at the time, is refused.
 *
 * Someone who sets the clock back can still fill a gap in their own streak. Guarding against that
 * would mean trusting the latest date seen, and one wrong date would then shut out real days.
 */
class HexLog private constructor(private val games: Map<Long, HexGame>) {
    constructor() : this(emptyMap())

    operator fun get(day: Long): HexGame? = games[day]

    /**
     * Adds [guess] to [day]'s game, with [today] the date on the clock now. The first guess sets
     * the level. A guess on any other day takes the game out of the streak for good. Gives back
     * this same log if the game is over, the guess was already made or is not a colour, or the
     * day is still to come.
     */
    fun guess(day: Long, level: HexLevel, guess: Int, today: Long): HexLog {
        val game = games[day] ?: HexGame(day, level, live = true, guesses = emptyList())
        if (day > today || game.over || guess !in 0..0xFFFFFF || guess in game.guesses) return this
        return HexLog(games + (day to game.copy(live = game.live && day == today, guesses = game.guesses + guess)))
    }

    /** Whether [day] adds to a streak: found, with every guess made on the day. */
    private fun counts(day: Long): Boolean = games[day].let { it != null && it.live && it.won }

    /** Days in a row found on the day, up to [today], or to yesterday while today's is still open. */
    fun streak(today: Long): Int {
        var day = if (games[today]?.over == true) today else today - 1
        var n = 0
        while (counts(day)) { n++; day-- }
        return n
    }

    /** The longest streak there has been. */
    fun best(): Int {
        var best = 0
        for (day in games.keys) {
            // Count only from the first day of each run.
            if (!counts(day) || counts(day - 1)) continue
            var n = 0
            while (counts(day + n)) n++
            best = maxOf(best, n)
        }
        return best
    }

    /** A line for each game, oldest first: the day, the level's id, 1 if live or 0 if not, then the guesses. */
    fun text(): String = games.values.sortedBy { it.day }.joinToString("\n") { g ->
        (listOf(g.day.toString(), g.level.id.toString(), if (g.live) "1" else "0") + g.guesses.map { HexPuzzle.text(it) }).joinToString(" ")
    }

    companion object {
        private val GUESS = Regex("[0-9A-F]{6}")

        /** Reads what [text] wrote. A damaged line is left out, and takes no other day with it. */
        fun parse(text: String): HexLog {
            val games = HashMap<Long, HexGame>()
            for (line in text.lineSequence()) {
                val read = readGame(line.trim().split(' ')) ?: continue
                // If a day is there twice, keep the one that got further.
                if (read.guesses.size > (games[read.day]?.guesses?.size ?: 0)) games[read.day] = read
            }
            return HexLog(games)
        }

        private fun readGame(parts: List<String>): HexGame? {
            if (parts.size !in 4..3 + HexPuzzle.TRIES) return null
            val day = parts[0].toLongOrNull() ?: return null
            val level = parts[1].toIntOrNull()?.let { HexLevel.of(it) } ?: return null
            val live = when (parts[2]) { "1" -> true; "0" -> false; else -> return null }
            val guesses = parts.drop(3).map { if (GUESS.matches(it)) it.toInt(16) else return null }
            // No game has the same guess twice, or goes on after finding the target.
            if (guesses.distinct().size != guesses.size || HexPuzzle.target(day) in guesses.dropLast(1)) return null
            return HexGame(day, level, live, guesses)
        }
    }
}
