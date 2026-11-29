package com.wasimaster.wmchroma.compat

/** [text] with each accented letter split into the letter and its marks (Unicode's NFD). */
internal expect fun decomposed(text: String): String

private val MARKS = setOf(CharCategory.NON_SPACING_MARK, CharCategory.COMBINING_SPACING_MARK, CharCategory.ENCLOSING_MARK)

/** [text] without its accents: "Café" gives "Cafe". */
fun withoutMarks(text: String): String = decomposed(text).filterNot { it.category in MARKS }
