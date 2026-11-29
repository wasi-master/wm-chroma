package com.wasimaster.wmchroma

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.formats.Entry
import com.wasimaster.wmchroma.formats.PaletteFile
import com.wasimaster.wmchroma.ui.files.pdfPages
import com.wasimaster.wmchroma.ui.files.pdfSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfTest {
    private fun palette(n: Int, name: String = "Crème (brûlée) \\ 色") = PaletteFile(name, List(n) { Entry("Name $it", Colour.fromArgb(0xFF000000.toInt() or it * 7919)) })

    @Test
    fun `every object is where the table says and as long as it says`() {
        for (n in listOf(0, 1, 16, 17, 100)) {
            val pdf = pdfSheet(palette(n)).decodeToString()
            assertTrue("ASCII only", pdf.all { it.code < 128 })
            val table = pdf.substringAfterLast("startxref\n").substringBefore("\n").toInt()
            assertTrue(pdf.startsWith("xref\n", table))
            val places = Regex("""^(\d{10}) 00000 n $""", RegexOption.MULTILINE).findAll(pdf.substring(table)).map { it.groupValues[1].toInt() }.toList()
            places.forEachIndexed { i, at -> assertTrue("object ${i + 1} of $n colours", pdf.startsWith("${i + 1} 0 obj\n", at)) }
            for (m in Regex("""<< /Length (\d+) >>\nstream\n""").findAll(pdf)) {
                assertTrue(pdf.startsWith("endstream", m.range.last + 1 + m.groupValues[1].toInt()))
            }
        }
    }

    @Test
    fun `text is escaped and kept to the font's letters`() {
        val pdf = pdfSheet(palette(1)).decodeToString()
        assertTrue(pdf, "(Cr\\350me \\(br\\373l\\351e\\) \\\\ ?) Tj" in pdf)
    }

    @Test
    fun `the preview has the pages the file has`() {
        for (n in listOf(0, 16, 17, 60)) {
            val count = Regex("""/Count (\d+)""").find(pdfSheet(palette(n)).decodeToString())!!.groupValues[1].toInt()
            assertEquals("$n colours", count, pdfPages(palette(n), width = 120).size)
        }
    }
}
