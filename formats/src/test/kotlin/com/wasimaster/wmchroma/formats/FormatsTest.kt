package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.m3.M3
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FormatsTest {
    private val sample = PaletteFile(
        "Field notes",
        listOf("#c96b4a" to "Clay", "#e3c9a0" to "Sand", "#7a8b4f" to "Moss", "#2f5d50" to "", "#5b5f8f" to "Dusk").map { (h, n) -> Entry(n, Parse.colour(h)!!) },
    )
    private fun hexes(p: PaletteFile) = p.entries.map { Formats.Hex.write(it.colour) }
    private fun ok(r: ReadResult): List<PaletteFile> = (r as? ReadResult.Ok)?.palettes ?: error("not ok: $r")

    @Test fun aseRoundTrip() {
        val bytes = PaletteFiles.writeAse(listOf(sample))
        assertEquals(FileFormat.ASE, PaletteFiles.detect(bytes))
        val back = ok(PaletteFiles.read(bytes, "x.ase")).single()
        assertEquals("Field notes", back.name)
        assertEquals(hexes(sample), hexes(back))
        assertEquals("Clay", back.entries[0].name)
    }

    @Test fun acoRoundTrip() {
        val bytes = PaletteFiles.writeAco(sample)
        val back = ok(PaletteFiles.read(bytes, "field.aco")).single()
        assertEquals(hexes(sample), hexes(back))
        assertEquals("Sand", back.entries[1].name)
    }

    @Test fun acoVersion1Only() {
        val w = Writer(); w.u16(1); w.u16(1); w.u16(0); w.u16(65535); w.u16(0); w.u16(0); w.u16(0)
        val back = ok(PaletteFiles.read(w.toByteArray(), "red.aco")).single()
        assertEquals(listOf("#ff0000"), hexes(back))
    }

    @Test fun gplRoundTrip() {
        val back = ok(PaletteFiles.read(PaletteFiles.writeGpl(sample), "x.gpl")).single()
        assertEquals("Field notes", back.name)
        assertEquals(hexes(sample), hexes(back))
    }

    @Test fun procreateRoundTrip() {
        val back = ok(PaletteFiles.read(PaletteFiles.writeProcreate(sample), "x.swatches")).single()
        assertEquals(hexes(sample), hexes(back))
    }

    @Test fun cssKeepsCustomPropertyNames() {
        val css = ":root { --brand-red: #c00; --ink: rgb(20 20 20); }\n.a { color: #c00; background: oklch(70% 0.1 200); }"
        val p = ok(PaletteFiles.read(css.toByteArray(), "site.css")).single()
        assertEquals(3, p.entries.size)
        assertEquals("brand-red", p.entries[0].name)
        assertEquals("ink", p.entries[1].name)
    }

    @Test fun tokensBothShapes() {
        val dtcg = """{"brand": {"red": {"${'$'}type": "color", "${'$'}value": "#ff0000"}, "blue": {"${'$'}type": "color", "${'$'}value": {"colorSpace": "srgb", "components": [0, 0, 1]}}}}"""
        val p = ok(PaletteFiles.read(dtcg.toByteArray(), "t.json")).single()
        assertEquals("brand", p.name)
        assertEquals(listOf("#ff0000", "#0000ff"), hexes(p))
        val flat = """{"primary": "#123456", "accent": "hsl(10 50% 50%)"}"""
        assertEquals(2, ok(PaletteFiles.read(flat.toByteArray(), "f.json")).single().entries.size)
    }

    @Test fun ownTokensExportReadsBack() {
        val json = CodeExport.write(CodeFormat.TOKENS, sample)
        val back = ok(PaletteFiles.read(json.toByteArray(), "t.json")).single()
        assertEquals(hexes(sample), hexes(back))
    }

    @Test fun shareCodeRoundTripKeepsWideGamut() {
        val p3 = Colour(Space.DISPLAY_P3, 1.0, 0.1, 0.1)
        val code = ShareCode.encode("Wide & bright", sample.colours + p3)
        assertTrue(code.startsWith("https://wmchroma.pages.dev/p#1/"))
        val back = ShareCode.decode("Look at this: $code !")!!
        val old = ShareCode.decode(ShareCode.encodeCode("Wide & bright", sample.colours))!!
        assertEquals(hexes(sample), hexes(old))
        assertEquals("Wide & bright", ShareCode.decode("wmchroma.pages.dev/p/#" + code.substringAfter('#'))!!.name)
        assertTrue(ShareCode.mentions(code) && !ShareCode.mentions("pages.dev"))
        assertEquals("Wide & bright", back.name)
        assertEquals(hexes(sample), hexes(back).take(5))
        assertTrue(com.wasimaster.wmchroma.engine.deltaEOk(p3, back.colours.last()) < 1e-3)
        assertNull(ShareCode.decode("wmchroma:2/x/ffffff"))
        assertNull(ShareCode.decode("hello"))
    }

    @Test fun backupRoundTrip() {
        val d = Backup.Data(
            listOf(Backup.Pal("Field notes", "PALETTE", "a note", true, listOf("brand"), "{}", sample.entries.map { Backup.Sw(it.name, it.colour) })),
            listOf(Backup.Sw("", Colour(Space.OKLCH, 0.7, 0.1, Double.NaN))),
            listOf(Backup.Hist(1234L, sample.colours[0], "CAMERA", "")),
            listOf(Backup.Grad("Sunset", "{\"stops\":[]}")),
            mapOf("copy_format" to "hex"),
        )
        val back = Backup.read(Backup.write(d, 99L))!!
        assertEquals(d.palettes, back.palettes)
        assertEquals(d.history, back.history)
        assertEquals(d.gradients, back.gradients)
        assertTrue(back.tray.single().colour.c3.isNaN())
        assertEquals("hex", back.settings!!["copy_format"])
    }

    @Test fun codeExportNamesAreUniqueAndValid() {
        val p = PaletteFile("My brand", listOf(Entry("Red", Colour.White), Entry("red", Colour.Black), Entry("", Colour.White), Entry("1st", Colour.Black)))
        assertEquals(listOf("red", "red-2", "color-3", "color-1st"), CodeExport.names(p, CodeExport::kebab))
        val compose = CodeExport.write(CodeFormat.COMPOSE, p)
        assertTrue(compose.contains("object MyBrand"))
        assertTrue(compose.contains("val Red2 = Color(0xFF000000)"))
        for (f in CodeFormat.entries) assertTrue(f.id, CodeExport.write(f, sample).isNotBlank())
    }

    private fun named(palette: String, vararg names: String) = PaletteFile(palette, names.map { Entry(it, Parse.colour("#ff0000")!!) })

    @Test fun numberedNamesNeverMeetOneAnother() {
        val p = named("P", "New", "New", "New 2", "New 2", "new")
        for (style in listOf(CodeExport::kebab, CodeExport::snake, CodeExport::camel, CodeExport::pascal)) {
            val names = CodeExport.names(p, style)
            assertEquals("$names", names.size, names.toSet().size)
        }
    }

    @Test fun codeNamesCanBeCompiled() {
        val p = named("90s neon", "New", "Default", "Color")
        assertTrue(CodeExport.write(CodeFormat.COMPOSE, p).contains("object Palette90sNeon {"))
        assertTrue(CodeExport.write(CodeFormat.COMPOSE, p).contains("val ColorColor = Color("))
        assertTrue(CodeExport.write(CodeFormat.FLUTTER, p).contains("class Palette90sNeon {"))
        assertTrue(CodeExport.write(CodeFormat.FLUTTER, p).contains("Color newColor = "))
        assertTrue(CodeExport.write(CodeFormat.SWIFTUI, p).contains("static let defaultColor = "))
        assertTrue(CodeExport.write(CodeFormat.ANDROID_XML, p).contains("name=\"new_color\""))
        assertTrue(CodeExport.write(CodeFormat.SCSS, p).contains("\$palette-90s-neon: ("))
        assertTrue(CodeExport.write(CodeFormat.COMPOSE, named("Color", "Red")).contains("object PaletteColor {"))
    }

    @Test fun themeCodeHasEveryRole() {
        val seed = 0xFF6750A4.toInt()
        val light = M3.scheme(seed); val dark = M3.scheme(seed, dark = true)
        val kt = ThemeCode.write(ThemeFormat.COMPOSE_THEME, light, dark, "Field notes")
        assertTrue(kt.contains("fun FieldNotesTheme("))
        val json = Json.parse(ThemeCode.write(ThemeFormat.JSON, light, dark)) as Map<*, *>
        assertNotNull((json["schemes"] as Map<*, *>)["dark"])
    }

    @Test fun readersNeverThrowOnGarbage() {
        val rnd = Random(7)
        val seeds = listOf(PaletteFiles.writeAse(listOf(sample)), PaletteFiles.writeAco(sample), PaletteFiles.writeProcreate(sample), PaletteFiles.writeGpl(sample))
        repeat(400) { i ->
            val base = seeds[i % seeds.size]
            val b = when (i % 3) {
                0 -> base.copyOf(rnd.nextInt(base.size + 1))
                1 -> base.copyOf().also { repeat(8) { _ -> if (it.isNotEmpty()) it[rnd.nextInt(it.size)] = rnd.nextInt(256).toByte() } }
                else -> ByteArray(rnd.nextInt(200)) { rnd.nextInt(256).toByte() }
            }
            PaletteFiles.read(b, listOf("a.ase", "a.aco", "a.swatches", "a.gpl", "")[i % 5])
        }
        assertTrue(PaletteFiles.read(ByteArray(0)) is ReadResult.Bad)
    }

    @Test fun jsonEscapesAndNests() {
        val v = mapOf("a" to listOf(1, 2.5, null, true), "b" to "quote \" and \\ and \n")
        assertEquals(v.toString(), (Json.parse(Json.write(v)) as Map<*, *>).let { m -> mapOf("a" to (m["a"] as List<*>).map { if (it is Double && it == 1.0) 1 else it }, "b" to m["b"]) }.toString())
        var deep = "1"; repeat(100) { deep = "[$deep]" }
        assertNull(Json.parseOrNull(deep))
    }
}
