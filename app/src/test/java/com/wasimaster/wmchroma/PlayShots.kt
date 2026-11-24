package com.wasimaster.wmchroma

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.AppRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The raw screens for the store slides, as in WM Pass: phones at 1440x2560 (9:16), tablets held
 * sideways. play/slides.py frames them into the Play and F-Droid listings:
 *
 *     ./gradlew :app:testDebugUnitTest --tests 'com.wasimaster.wmchroma.PlayShots'
 *     python3 play/slides.py
 *
 * Each screen is made on its own base colour, so the chrome, which wears that colour, changes
 * from slide to slide. No first-run tour or guide covers a screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xxxhdpi", sdk = [35])
class PlayShots {
    @get:Rule val rule = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    private fun colour(hex: String): Colour = Parse.colour(hex)!!

    /** The library, once: the store outlives a test, so a second seed would list everything twice. */
    private fun seed(): Long {
        val store = Wiring.store(app)
        store.palettes().firstOrNull { it.name == "Field notes" }?.let { return it.id }
        val names = listOf("Clay", "Sand", "Moss", "Pine", "Dusk", "Ink")
        val field = listOf("#c96b4a", "#e3c9a0", "#7a8b4f", "#2f5d50", "#5b5f8f", "#22252b").map(::colour)
        store.createPalette("Sea glass", listOf("#a7d3cf", "#6fb3b8", "#388087", "#badfe7", "#f6f6f2").map(::colour))
        store.createPalette("Citrus market", listOf("#f4a259", "#f9d56e", "#8cb369", "#5b8e7d", "#bc4b51").map(::colour))
        store.createPalette("Night bus", listOf("#0b132b", "#1c2541", "#3a506b", "#5bc0be", "#e0e1dd").map(::colour))
        val id = store.createPalette("Field notes", field, names = names)
        store.setTags(id, listOf("autumn", "brand"))
        store.addSwatches(store.trayId, field.take(5))
        store.addHistory(field[0], com.wasimaster.wmchroma.data.Source.CAMERA)
        store.addHistory(field[3], com.wasimaster.wmchroma.data.Source.EDITOR)
        return id
    }

    private fun shot(name: String, base: String, dark: Boolean = true, picker: String = "wheel", before: () -> Unit = {}, act: () -> Unit = {}) {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val prefs = Wiring.prefs(app)
        prefs[S.guides] = false
        prefs[S.model] = picker
        Wiring.session(app).commit(colour(base))
        before()
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        act()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/play-shots/$name.png")
    }

    private fun go(route: String) {
        Wiring.pending.value = Pending.Go(route)
    }

    // ---- phones ----

    @Test fun pick() = shot("pick", "#e2583e", before = { seed() })

    @Test fun pickLight() = shot("pick-light", "#2f7de1", dark = false, picker = "spectrum", before = { seed() })

    /**
     * A colour past sRGB, picked after a muted clay so the old-colour strip reads as a step up.
     * A still is sRGB, so the swatch's two halves look alike here; tapping the gamut tag puts the
     * app's own explanation on screen instead.
     */
    @Test fun pickOutside() {
        shot("pick-outside", "#c96b4a", picker = "spectrum", before = {
            seed()
            Wiring.session(app).commit(Colour(Space.DISPLAY_P3, 1.0, 0.25, 0.0))
        }, act = {
            rule.onNodeWithText("Display P3 only").performClick()
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(600)
        })
    }

    @Test fun capture() = shot("capture", "#3f8f6b", before = { seed(); go("capture") })

    @Test fun photo() {
        val w = 360; val h = 640
        val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        // A soft landscape of bands, so the found colours read as a photo's and not a test card.
        val sky = intArrayOf(0xFFF4A259.toInt(), 0xFFF9D56E.toInt(), 0xFFE07A5F.toInt())
        for (y in 0 until h) for (x in 0 until w) {
            val t = y.toFloat() / h
            val c = when {
                t < 0.28f -> sky[(x * 3 / w).coerceIn(0, 2)]
                t < 0.55f -> 0xFF5B8E7D.toInt()
                t < 0.78f -> 0xFF2F5D50.toInt()
                else -> if ((x / 60 + y / 60) % 2 == 0) 0xFF3D405B.toInt() else 0xFFBC4B51.toInt()
            }
            b.setPixel(x, y, c)
        }
        com.wasimaster.wmchroma.capture.Snapshots.last = b
        shot("photo", "#e07a5f", before = { seed(); go("capture/snapshot") }, act = {
            rule.onNodeWithText("Find palette").performClick()
            rule.waitForIdle()
            Thread.sleep(500)
        })
    }

    @Test fun generator() = shot("generate", "#5b8e7d", before = { go("lab/generate?daily=true") })

    @Test fun harmony() = shot("harmony", "#7b5cd6", before = { go("lab/harmony") })

    @Test fun contrast() = shot("contrast", "#c96b4a", before = { seed(); go("lab/contrast") })

    @Test fun vision() = shot("vision", "#388087", before = { seed(); go("lab/vision") })

    @Test fun export() = shot("export", "#5b5f8f", before = { val id = seed(); go("export?palette=$id") })

    @Test fun theme() = shot("theme", "#2f7de1", before = { go("lab/theme") })

    @Test fun library() = shot("library", "#bc4b51", before = { seed(); go("library") })

    @Test fun gradient() = shot("gradient", "#e2583e", before = { go("lab/gradient") })

    @Test fun mesh() = shot("mesh", "#3a86ff", before = { go("lab/mesh") })

    @Test fun playground() = shot("playground", "#8cb369", dark = false, before = { seed(); go("lab/playground") })

    @Test fun lab() = shot("lab", "#f4a259", before = { seed(); go("lab") })

    @Test fun scale() = shot("scale", "#0d9488", before = { go("lab/scale") })

    @Test fun mix() = shot("mix", "#f9d56e", before = { seed(); go("lab/mix") })

    @Test fun games() = shot("games", "#d6336c", before = { go("lab/game") })

    @Test fun share() = shot("share", "#22252b", before = { val id = seed(); go("share?palette=$id") })

    @Test fun detail() {
        shot("detail", "#c96b4a", before = { seed() }, act = {
            val session = Wiring.session(app)
            rule.runOnIdle { com.wasimaster.wmchroma.ui.lastHost?.openDetail(session.committed) }
        })
    }

    @Test fun chooser() {
        shot("chooser", "#5bc0be", before = { go("lab/scale") }, act = {
            rule.onNode(hasContentDescription("Base colour", substring = true)).performClick()
        })
    }

    // ---- tablets, held sideways ----

    @Test @Config(qualifiers = TABLET) fun tabPick() = shot("tab-pick", "#e2583e", before = { seed() })

    @Test @Config(qualifiers = TABLET) fun tabLab() = shot("tab-lab", "#f4a259", before = { seed(); go("lab") })

    @Test @Config(qualifiers = TABLET) fun tabHarmony() = shot("tab-harmony", "#7b5cd6", before = { go("lab/harmony") })

    @Test @Config(qualifiers = TABLET) fun tabContrast() = shot("tab-contrast", "#c96b4a", before = { seed(); go("lab/contrast") })

    @Test @Config(qualifiers = TABLET) fun tabTheme() = shot("tab-theme", "#2f7de1", before = { go("lab/theme") })

    @Test @Config(qualifiers = TABLET) fun tabLibrary() = shot("tab-library", "#bc4b51", before = { seed(); go("library") })

    @Test @Config(qualifiers = TABLET) fun tabGradient() = shot("tab-gradient", "#e2583e", before = { go("lab/gradient") })

    @Test @Config(qualifiers = TABLET) fun tabExport() = shot("tab-export", "#5b5f8f", before = { val id = seed(); go("export?palette=$id") })

    companion object {
        const val TABLET = "w960dp-h600dp-land-xhdpi"
    }
}
