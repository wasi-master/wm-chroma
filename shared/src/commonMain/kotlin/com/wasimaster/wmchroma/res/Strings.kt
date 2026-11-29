package com.wasimaster.wmchroma.res

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The phone's text off the phone. [stringResource] and [pluralStringResource] are called as
 * Compose's own are, with the ids in [com.wasimaster.wmchroma.R].
 */
object Strings {
    /** Whether to use American spellings. The app sets it from the system's language as it starts. */
    var american by mutableStateOf(false)

    private val british by lazy { britishText() }
    private val us by lazy { americanText() }
    private val britishCounts by lazy { britishPlurals() }
    private val usCounts by lazy { americanPlurals() }

    /** As Android does, text with no arguments is given as it is, so a lone % in it is safe. */
    fun get(id: Int, vararg args: Any?): String {
        val text = (if (american) us else british)[id]
        return if (args.isEmpty()) text else fill(text, args)
    }

    /** English has two forms: one for exactly 1, one for every other number. */
    fun plural(id: Int, count: Int, vararg args: Any?): String {
        val (one, other) = (if (american) usCounts else britishCounts)[id]
        val text = if (count == 1) one else other
        return if (args.isEmpty()) text else fill(text, args)
    }
}

/** Fills in `%s`, `%d`, `%1$s`, `%1$d` and `%%`, the only formats gen_strings.py lets through. */
internal fun fill(text: String, args: Array<out Any?>): String {
    val out = StringBuilder(text.length + 16)
    var next = 0
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c != '%' || i + 1 >= text.length) {
            out.append(c)
            i++
            continue
        }
        val numbered = i + 3 < text.length && text[i + 1] in '1'..'9' && text[i + 2] == '$'
        val kind = if (numbered) text[i + 3] else text[i + 1]
        when {
            !numbered && kind == '%' -> { out.append('%'); i += 2 }
            kind == 's' || kind == 'd' -> {
                val at = if (numbered) text[i + 1] - '1' else next++
                require(at < args.size) { "No argument ${at + 1} for: $text" }
                out.append(args[at])
                i += if (numbered) 4 else 2
            }
            else -> { out.append(c); i++ }
        }
    }
    return out.toString()
}

@Composable
fun stringResource(id: Int): String = Strings.get(id)

@Composable
fun stringResource(id: Int, vararg args: Any?): String = Strings.get(id, *args)

@Composable
fun pluralStringResource(id: Int, count: Int): String = Strings.plural(id, count)

@Composable
fun pluralStringResource(id: Int, count: Int, vararg args: Any?): String = Strings.plural(id, count, *args)
