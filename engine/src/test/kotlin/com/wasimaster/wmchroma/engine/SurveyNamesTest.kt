package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.names.SurveyName
import com.wasimaster.wmchroma.engine.names.SurveyNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SurveyNamesTest {
    @Test fun namesAndValuesWithNotesAndDamagePassedOver() {
        val text = "# a note\ndusty teal\t4c9085\r\nrobin's egg\t6dedfd\nno value\nshort\tfff\nNot lower\t000000\nextra\t123456\tmore\n\ndusty teal\t000000\nblue/green\t0f9b8e"
        assertEquals(listOf(SurveyName("dusty teal", 0x4C9085), SurveyName("robin's egg", 0x6DEDFD), SurveyName("blue/green", 0x0F9B8E)), SurveyNames.parse(text))
        assertEquals(emptyList<SurveyName>(), SurveyNames.parse(""))
        assertEquals(0xFF4C9085.toInt(), SurveyName("dusty teal", 0x4C9085).colour.toArgb())
    }

    @Test fun theWholeListInTheAppReads() {
        val text = File("../app/src/main/assets/xkcdnames.txt").readText()
        val names = SurveyNames.parse(text)
        assertEquals(912, names.size)
        assertEquals(text.lines().count { it.isNotEmpty() && !it.startsWith("#") }, names.size)
        assertEquals(0x4C9085, names.single { it.name == "dusty teal" }.rgb)
        assertTrue(text.startsWith("#") && "https://xkcd.com/color/rgb.txt" in text && "CC0" in text)
        // Filtered name by name, so a fruit stays when the word it holds goes.
        assertTrue(names.any { it.name == "blood orange" })
        assertTrue(names.none { it.name in setOf("blood", "vomit", "indian red") })
    }
}
