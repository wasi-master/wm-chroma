package com.wasimaster.wmchroma.engine.parse

/**
 * Works out a short sum typed where a number goes, such as 10*2 or (255-30)/2. It knows numbers,
 * + - * / (and × ÷ −), brackets and a minus in front. A decimal comma reads as a point. A % or °
 * after a value is only its unit, so 10%+5% is 15. Anything else makes the whole text no sum.
 */
object Arithmetic {
    /** Longer than any number or sum worth typing, and short enough that brackets cannot nest far. */
    const val MAX_LENGTH = 64

    /** The value of [text], or null when it is not a sum, divides by zero or runs out of numbers. */
    fun eval(text: String): Double? {
        val t = text.trim()
        if (t.isEmpty() || t.length > MAX_LENGTH) return null
        val reader = Reader(t)
        val v = reader.sum() ?: return null
        return v.takeIf { reader.done() && it.isFinite() }
    }

    /** Reads left to right, one method for each level of what binds tighter. Null means it is no sum. */
    private class Reader(private val text: String) {
        private var at = 0

        /** The next character that is not a space, without taking it; a nul at the end. */
        private fun peek(): Char {
            while (at < text.length && text[at].isWhitespace()) at++
            return if (at < text.length) text[at] else END
        }

        fun done(): Boolean = peek() == END && at == text.length

        fun sum(): Double? {
            var left = product() ?: return null
            while (true) {
                val sign = when (peek()) {
                    '+' -> 1
                    in MINUS -> -1
                    else -> return left
                }
                at++
                left += sign * (product() ?: return null)
            }
        }

        private fun product(): Double? {
            var left = value() ?: return null
            while (true) {
                val divide = when (peek()) {
                    '*', '×' -> false
                    '/', '÷' -> true
                    else -> return left
                }
                at++
                val right = value() ?: return null
                if (divide && right == 0.0) return null
                left = if (divide) left / right else left * right
            }
        }

        /** A number or a bracketed sum, with any signs in front and its unit after. */
        private fun value(): Double? {
            val c = peek()
            if (c == '+' || c in MINUS) {
                at++
                val v = value() ?: return null
                return if (c == '+') v else -v
            }
            val v = if (c == '(') {
                at++
                val inside = sum() ?: return null
                if (peek() != ')') return null
                at++
                inside
            } else number() ?: return null
            if (peek() == '%' || peek() == '°') at++
            return v
        }

        private fun number(): Double? {
            peek()
            val digits = StringBuilder()
            var point = false
            while (at < text.length) {
                val c = text[at]
                when {
                    // Any script's digits, as a keyboard may type them.
                    c.isDigit() -> digits.append(Character.digit(c, 10))
                    c in POINTS -> {
                        if (point) return null
                        point = true
                        digits.append('.')
                    }
                    else -> break
                }
                at++
            }
            // A point on its own is no number: this says so.
            return digits.toString().toDoubleOrNull()
        }
    }

    private const val END = '\u0000'

    /** The hyphen a keyboard types, and the true minus sign. */
    private const val MINUS = "-−"

    /** A point, a comma, and the decimal sign Arabic keyboards type. */
    private const val POINTS = ".,٫"
}
