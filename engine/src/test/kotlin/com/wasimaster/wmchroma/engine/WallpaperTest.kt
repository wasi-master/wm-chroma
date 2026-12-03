package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.art.Ground
import com.wasimaster.wmchroma.engine.art.Shape
import com.wasimaster.wmchroma.engine.art.Template
import com.wasimaster.wmchroma.engine.art.Wallpaper
import com.wasimaster.wmchroma.engine.art.WallpaperSpec
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wallpapers: made of the palette, the same for the same settings, filling the picture. */
class WallpaperTest {
    private val palette = listOf("#264653", "#2a9d8f", "#e9c46a", "#f4a261", "#e76f51").map { Parse.colour(it)!! }
    private val aspect = 2400.0 / 1080.0

    private fun key(s: List<Shape>) = s.joinToString("|") { sh ->
        when (sh) {
            is Shape.Poly -> sh.points.joinToString(",") { "%.5f".format(it) } + sh.colour.toArgb()
            is Shape.Disc -> "${sh.x},${sh.y},${sh.r},${sh.colour.toArgb()}"
            is Shape.Vertices -> sh.argb.sum().toString() + sh.xs.sum()
            else -> sh.colour.toArgb().toString()
        }
    }

    @Test fun everyTemplateDrawsSomething() {
        for (t in Template.entries) for (g in Ground.entries) {
            val s = Wallpaper.scene(WallpaperSpec(t, 7, ground = g), palette, aspect)
            assertTrue(t.id, s.shapes.size >= 2)
            assertEquals(aspect, s.aspect, 1e-9)
        }
    }

    @Test fun everyTemplateTakesEveryShape() {
        for (t in Template.entries) for (a in listOf(9.0 / 32, 9.0 / 16, 1.0, 32.0 / 9)) for (v in listOf(0.0, 1.0)) {
            val s = Wallpaper.scene(WallpaperSpec(t, 7, detail = v, shape = v), palette, a)
            assertTrue(t.id, s.shapes.size >= 2)
            assertEquals(a, s.aspect, 1e-9)
        }
    }

    @Test fun theSunIsWholeInAWidePicture() {
        for (a in listOf(9.0 / 32, 9.0 / 16, 1.0)) for (seed in 1L..20L) {
            val s = Wallpaper.scene(WallpaperSpec(Template.SUNSET, seed, shape = 1.0), palette, a)
            val top = s.shapes.filterIsInstance<Shape.Poly>().minOf { p -> p.points.filterIndexed { i, _ -> i % 2 == 1 }.min() }
            assertTrue("$a, $seed: $top", top > 0)
        }
    }

    @Test fun halftoneRowsReachTheBottom() {
        for (a in listOf(9.0 / 16, 1.0, aspect)) for (seed in 1L..20L) {
            val s = Wallpaper.scene(WallpaperSpec(Template.DOTS, seed, shape = 1.0), palette, a)
            // Rows start at the top whatever the seed; the last is past the bottom edge or touching it.
            val cols = Math.round((8 + Math.round(Template.DOTS.detail * 22)) / minOf(1.0, a))
            assertTrue("$a, $seed", s.shapes.filterIsInstance<Shape.Disc>().maxOf { it.y } > a - 1.0 / cols)
        }
    }

    @Test fun sameSettingsSamePicture() {
        for (t in Template.entries) {
            val a = Wallpaper.scene(WallpaperSpec(t, 42), palette, aspect)
            val b = Wallpaper.scene(WallpaperSpec(t, 42), palette, aspect)
            assertEquals(t.id, key(a.shapes), key(b.shapes))
        }
    }

    @Test fun aNewSeedMakesANewPicture() {
        for (t in Template.entries) {
            val a = Wallpaper.scene(WallpaperSpec(t, 1), palette, aspect)
            val b = Wallpaper.scene(WallpaperSpec(t, 2), palette, aspect)
            assertNotEquals(t.id, key(a.shapes), key(b.shapes))
        }
    }

    @Test fun flatShapesUseOnlyThePaletteAndItsGround() {
        val hexes = palette.map { it.toArgb() }.toSet()
        for (t in listOf(Template.STRIPES, Template.TILES, Template.ARCS)) for (g in Ground.entries) {
            val ground = Wallpaper.groundOf(g, palette.map { it.mapped() }).toArgb()
            val s = Wallpaper.scene(WallpaperSpec(t, 3, ground = g), palette, aspect)
            for (sh in s.shapes) assertTrue("${t.id}: ${Integer.toHexString(sh.colour.toArgb())}", sh.colour.toArgb() in hexes || sh.colour.toArgb() == ground)
        }
    }

    @Test fun stripesCoverThePicture() {
        // Every corner of the picture lies inside some stripe.
        val s = Wallpaper.scene(WallpaperSpec(Template.STRIPES, 9, shape = 0.3), palette, aspect)
        for ((x, y) in listOf(0.0 to 0.0, 1.0 to 0.0, 0.0 to aspect, 1.0 to aspect, 0.5 to aspect / 2)) {
            assertTrue("($x, $y)", s.shapes.filterIsInstance<Shape.Poly>().any { inside(it.points, x, y) })
        }
    }

    @Test fun tilesFillEveryCell() {
        val s = Wallpaper.scene(WallpaperSpec(Template.TILES, 5, detail = 0.0), palette, aspect)
        val cells = s.shapes.filterIsInstance<Shape.Poly>().filter { it.points.size == 8 }
        // Three columns, and rows enough to reach the bottom.
        assertTrue(cells.size >= 3 * kotlin.math.ceil(aspect * 3).toInt())
    }

    @Test fun groundIsDarkLightOrTheBoldestColour() {
        assertTrue(Wallpaper.groundOf(Ground.DARK, palette).oklch.c1 <= 0.31)
        assertTrue(Wallpaper.groundOf(Ground.LIGHT, palette).oklch.c1 >= 0.89)
        assertEquals(palette.maxBy { it.oklch.c2 }.toArgb(), Wallpaper.groundOf(Ground.COLOUR, palette).toArgb())
    }

    @Test fun anEmptyPaletteStillMakesAWallpaper() {
        for (t in Template.entries) assertTrue(Wallpaper.scene(WallpaperSpec(t, 1), emptyList(), aspect).shapes.isNotEmpty())
    }

    @Test fun meshKeepsToThePicture() {
        val v = Wallpaper.scene(WallpaperSpec(Template.MESH, 4, shape = 1.0), palette, aspect).shapes.filterIsInstance<Shape.Vertices>().single()
        assertTrue(v.xs.all { it in -0.001f..1.001f })
        assertTrue(v.ys.all { it in -0.001f..(aspect + 0.001).toFloat() })
    }

    /** Point in polygon, by crossings. */
    private fun inside(p: DoubleArray, x: Double, y: Double): Boolean {
        var c = false
        val n = p.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = p[i * 2]; val yi = p[i * 2 + 1]; val xj = p[j * 2]; val yj = p[j * 2 + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }
}
