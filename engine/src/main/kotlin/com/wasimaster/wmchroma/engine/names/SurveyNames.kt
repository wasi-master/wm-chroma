package com.wasimaster.wmchroma.engine.names

import com.wasimaster.wmchroma.engine.Colour

/** An everyday colour name, and the value typical of what the xkcd survey's answers gave it. */
data class SurveyName(val name: String, val rgb: Int) {
    val colour: Colour get() = Colour.fromArgb(0xFF000000.toInt() or rgb)
}

/** Reads the list tools/gen_xkcd_names.py writes. */
object SurveyNames {
    private val LINE = Regex("([a-z][a-z0-9/' ]{0,39})\t([0-9a-f]{6})")

    /**
     * The names in [text], one a line: the name, a tab and six hex digits. Notes (#) and damaged
     * lines are passed over, and a name that comes twice keeps its first value.
     */
    fun parse(text: String): List<SurveyName> = text.lineSequence()
        .mapNotNull { LINE.matchEntire(it.trimEnd()) }
        .map { SurveyName(it.groupValues[1], it.groupValues[2].toInt(16)) }
        .distinctBy { it.name }
        .toList()
}
