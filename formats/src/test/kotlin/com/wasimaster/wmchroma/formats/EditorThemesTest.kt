package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.make.CodeScheme
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.xml.parsers.DocumentBuilderFactory

/** Every editor and terminal theme is well formed and says what the scheme says. */
class EditorThemesTest {
    private val palette = listOf("#264653", "#2a9d8f", "#e9c46a", "#f4a261", "#e76f51").map { Parse.colour(it)!! }
    private val schemes = listOf(CodeScheme.of(palette, dark = true), CodeScheme.of(palette, dark = false))
    private fun hex(c: Colour) = "#%06x".format(c.toArgb() and 0xFFFFFF)

    @Test fun everyFormatWritesSomethingWithTheBackgroundInIt() {
        for (s in schemes) for (f in EditorFormat.entries) {
            val text = EditorThemes.write(f, s, "Sea \"Glass\"")
            assertTrue(f.id, text.isNotBlank())
            val bg = hex(s.background)
            assertTrue("${f.id} lacks $bg", text.contains(bg, ignoreCase = true) || text.contains(bg.removePrefix("#"), ignoreCase = true) || f == EditorFormat.ITERM2)
        }
    }

    @Test fun jsonFormatsParse() {
        val json = listOf(EditorFormat.VSCODE, EditorFormat.VSCODE_SETTINGS, EditorFormat.ZED, EditorFormat.SUBLIME, EditorFormat.WINDOWS_TERMINAL)
        for (s in schemes) for (f in json) {
            val v = Json.parse(EditorThemes.write(f, s, "Sea \"Glass\""))
            assertTrue(f.id, v is Map<*, *>)
        }
    }

    @Test fun vscodeThemeHasTheRightShape() {
        val m = Json.parse(EditorThemes.write(EditorFormat.VSCODE, schemes[0], "Sea")) as Map<*, *>
        assertEquals("dark", m["type"])
        val colours = m["colors"] as Map<*, *>
        assertEquals(hex(schemes[0].background), colours["editor.background"])
        for (n in listOf("Black", "Red", "Green", "Yellow", "Blue", "Magenta", "Cyan", "White")) {
            assertTrue(colours.containsKey("terminal.ansi$n"))
            assertTrue(colours.containsKey("terminal.ansiBright$n"))
        }
        val rules = m["tokenColors"] as List<*>
        val keyword = rules.map { it as Map<*, *> }.first { it["name"] == "Keyword" }
        assertEquals(hex(schemes[0].syntax.keyword), (keyword["settings"] as Map<*, *>)["foreground"])
        assertEquals("light", (Json.parse(EditorThemes.write(EditorFormat.VSCODE, schemes[1], "Sea")) as Map<*, *>)["type"])
    }

    @Test fun zedThemeHasSixteenTerminalColours() {
        val m = Json.parse(EditorThemes.write(EditorFormat.ZED, schemes[0], "Sea")) as Map<*, *>
        val style = ((m["themes"] as List<*>)[0] as Map<*, *>)["style"] as Map<*, *>
        assertEquals(16, style.keys.count { it.toString().startsWith("terminal.ansi.") })
        assertTrue((style["syntax"] as Map<*, *>).containsKey("keyword"))
    }

    @Test fun windowsTerminalNamesEverySlot() {
        val m = Json.parse(EditorThemes.write(EditorFormat.WINDOWS_TERMINAL, schemes[0], "Sea")) as Map<*, *>
        for (k in listOf("black", "red", "green", "yellow", "blue", "purple", "cyan", "white", "brightBlack", "brightPurple", "brightWhite", "background", "foreground", "cursorColor", "selectionBackground")) {
            assertTrue(k, m.containsKey(k))
        }
    }

    @Test fun itermColoursIsAWellFormedPropertyList() {
        val text = EditorThemes.write(EditorFormat.ITERM2, schemes[0], "Sea")
        val f = DocumentBuilderFactory.newInstance()
        // The DOCTYPE names Apple's DTD; never fetch it.
        f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        val doc = f.newDocumentBuilder().parse(text.byteInputStream())
        val keys = doc.getElementsByTagName("key")
        val names = (0 until keys.length).map { keys.item(it).textContent }
        for (i in 0 until 16) assertTrue(names.contains("Ansi $i Color"))
        assertTrue(names.contains("Background Color"))
    }

    /** Every line of a TOML file here is blank, a comment, a [table] or key = value. */
    private fun looksLikeToml(text: String) = text.lines().all { l ->
        val t = l.trim()
        t.isEmpty() || t.startsWith("#") || Regex("""^\[[A-Za-z0-9_.]+]$""").matches(t) || Regex("""^("[^"]+"|[A-Za-z0-9_-]+)\s*=\s*.+$""").matches(t)
    }

    @Test fun tomlFormatsAreTomlShaped() {
        for (s in schemes) for (f in listOf(EditorFormat.HELIX, EditorFormat.ALACRITTY, EditorFormat.WEZTERM)) {
            val text = EditorThemes.write(f, s, "Sea")
            assertTrue(f.id + "\n" + text, looksLikeToml(text))
        }
    }

    @Test fun helixPaletteDefinesEveryNameItUses() {
        val text = EditorThemes.write(EditorFormat.HELIX, schemes[0], "Sea")
        val (rulesWithNotes, palette) = text.split("[palette]")
        val rules = rulesWithNotes.lines().filterNot { it.startsWith("#") }.joinToString("\n")
        val defined = palette.lines().mapNotNull { Regex("""^([a-z_]+) = """).find(it)?.groupValues?.get(1) }.toSet()
        val used = Regex("""(?:=|fg =|bg =|color =)\s*"([a-z_]+)"""").findAll(rules).map { it.groupValues[1] }.filter { it !in setOf("bold", "italic", "underlined", "curl") }.toSet()
        assertTrue("undefined: ${used - defined}", defined.containsAll(used))
    }

    @Test fun terminalsListAllSixteenColours() {
        val s = schemes[0]
        val all = (0 until 16).map { hex(s.ansi[it]) }
        for (f in listOf(EditorFormat.KITTY, EditorFormat.GHOSTTY, EditorFormat.TERMUX, EditorFormat.XRESOURCES, EditorFormat.ALACRITTY, EditorFormat.WEZTERM)) {
            val text = EditorThemes.write(f, s, "Sea")
            for (h in all) assertTrue("${f.id} lacks $h", text.contains(h))
        }
        val foot = EditorThemes.write(EditorFormat.FOOT, s, "Sea")
        for (h in all) assertTrue(foot.contains(h.removePrefix("#")))
        assertFalse(foot.lines().any { it.startsWith("regular") && it.contains('#') })
    }

    @Test fun neovimSetsItsNameAndTerminalColours() {
        val text = EditorThemes.write(EditorFormat.NEOVIM, schemes[0], "Sea Glass")
        assertTrue(text.contains("vim.g.colors_name = \"sea-glass\""))
        assertTrue(text.contains("vim.g.terminal_color_15"))
        // Every colour the groups use is in the table.
        val table = Regex("""^\s+([a-z_]+) = "#""", RegexOption.MULTILINE).findAll(text).map { it.groupValues[1] }.toSet()
        val used = Regex("""c\.([a-z_]+)""").findAll(text).map { it.groupValues[1] }.toSet()
        assertTrue("undefined: ${used - table}", table.containsAll(used))
    }

    @Test fun base16HasSixteenSlots() {
        val text = EditorThemes.write(EditorFormat.BASE16, schemes[0], "Sea")
        for (i in 0 until 16) assertTrue(text.contains("base0${"%X".format(i)}: \"#"))
        assertTrue(text.contains("variant: \"dark\""))
    }

    @Test fun fileNamesUseTheThemeName() {
        assertEquals("sea-glass.lua", EditorFormat.NEOVIM.fileFor("Sea Glass"))
        assertEquals("colors.properties", EditorFormat.TERMUX.fileFor("Sea Glass"))
        assertEquals("wm-chroma.toml", EditorFormat.HELIX.fileFor("  "))
    }
}
