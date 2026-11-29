package com.wasimaster.wmchroma

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.wasimaster.wmchroma.ui.AppRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Stills of the app, drawn on this computer, for checking a screen when the phone cannot show
 * it. Written to app/build/outputs/roborazzi, light and dark.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi", sdk = [35])
class Shots {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, before: () -> Unit = {}, settle: Long = 0, content: @Composable () -> Unit) {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        // Wiring is a singleton, so settings outlive a test; start each still from the default picker.
        picker("wheel")
        // No first-run tour or tool guides over the stills, except where a still is of them.
        Wiring.prefs(RuntimeEnvironment.getApplication())[com.wasimaster.wmchroma.settings.S.guides] = false
        before()
        rule.setContent { content() }
        rule.waitForIdle()
        if (settle > 0) {
            // Let delayed effects (the tour waits for the screen to lay out) run, then the animations end.
            rule.mainClock.advanceTimeBy(settle)
            Thread.sleep(300)
            rule.mainClock.advanceTimeBy(1000)
            rule.waitForIdle()
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val detailHost: com.wasimaster.wmchroma.ui.AppHost? get() = com.wasimaster.wmchroma.ui.lastHost

    private fun go(route: String) {
        Wiring.pending.value = Pending.Go(route)
    }

    @Test fun pick() = shot("pick") { AppRoot() }

    @Test fun pickDark() = shot("pick-dark", dark = true) { AppRoot() }

    private fun picker(id: String) { Wiring.prefs(RuntimeEnvironment.getApplication())[com.wasimaster.wmchroma.settings.S.model] = id }

    @Test fun pickWheel() = shot("pick-wheel", before = { picker("wheel") }) { AppRoot() }

    @Test fun pickSpectrum() = shot("pick-spectrum", before = { picker("spectrum") }) { AppRoot() }

    @Test fun pickGrid() = shot("pick-grid", before = { picker("grid") }) { AppRoot() }

    @Test fun pickRgb() = shot("pick-rgb", before = { picker("rgb") }) { AppRoot() }

    /**
     * The plane must not move when the colour crosses the sRGB edge: anything in the header that
     * changes height then shifts the plane under the finger, and a held drag flickers back and forth.
     */
    @Test fun planeHoldsStillAcrossTheGamutEdge() {
        picker("hsv")
        val session = Wiring.session(RuntimeEnvironment.getApplication())
        session.commit(com.wasimaster.wmchroma.engine.parse.Parse.colour("#cb6440")!!)
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        val plane = rule.onNodeWithContentDescription("Colour plane")
        val inside = plane.getBoundsInRoot().top
        rule.runOnIdle { session.preview(com.wasimaster.wmchroma.engine.Colour(com.wasimaster.wmchroma.engine.Space.DISPLAY_P3, 1.0, 0.25, 0.0)) }
        rule.waitForIdle()
        val outside = plane.getBoundsInRoot().top
        org.junit.Assert.assertEquals(inside, outside)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/pick-outside.png")
    }

    @Test fun settings() = shot("settings", before = { go("settings") }) { AppRoot() }

    @Test fun settingsLook() = shot("settings-look", before = { go("settings/look") }) { AppRoot() }

    private fun seed(): Long {
        val store = Wiring.store(RuntimeEnvironment.getApplication())
        val names = listOf("Clay", "Sand", "Moss", "Pine", "Dusk", "Ink")
        val colours = listOf("#c96b4a", "#e3c9a0", "#7a8b4f", "#2f5d50", "#5b5f8f", "#22252b").map { com.wasimaster.wmchroma.engine.parse.Parse.colour(it)!! }
        val id = store.createPalette("Field notes", colours, names = names)
        store.setTags(id, listOf("autumn", "brand"))
        store.createPalette("Sea glass", listOf("#a7d3cf", "#6fb3b8", "#388087", "#badfe7", "#f6f6f2").map { com.wasimaster.wmchroma.engine.parse.Parse.colour(it)!! })
        store.addSwatches(store.trayId, colours.take(4))
        store.addHistory(colours[0], com.wasimaster.wmchroma.data.Source.CAMERA)
        store.addHistory(colours[3], com.wasimaster.wmchroma.data.Source.EDITOR)
        return id
    }

    @Test fun library() = shot("library", before = { seed(); go("library") }) { AppRoot() }

    @Test fun palette() = shot("palette", before = { val id = seed(); go("palette/$id") }) { AppRoot() }

    @Test fun lab() = shot("lab", before = { go("lab") }) { AppRoot() }

    @Test fun generator() = shot("lab-generate", before = { go("lab/generate?daily=true") }) { AppRoot() }

    @Test fun harmony() = shot("lab-harmony", before = { go("lab/harmony") }) { AppRoot() }

    @Test fun scale() = shot("lab-scale", before = { go("lab/scale") }) { AppRoot() }

    @Test fun contrast() = shot("lab-contrast", before = { seed(); go("lab/contrast") }) { AppRoot() }

    @Test fun vision() = shot("lab-vision", before = { seed(); go("lab/vision") }) { AppRoot() }

    @Test fun compare() = shot("lab-compare", before = { seed(); go("lab/compare") }) { AppRoot() }

    @Test fun capture() = shot("capture", before = { seed(); go("capture") }) { AppRoot() }

    private fun snapshotBitmap() {
        val w = 360; val h = 640
        val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val cs = intArrayOf(0xFFC96B4A.toInt(), 0xFFE3C9A0.toInt(), 0xFF7A8B4F.toInt(), 0xFF2F5D50.toInt(), 0xFF5B5F8F.toInt())
        for (y in 0 until h) for (x in 0 until w) b.setPixel(x, y, cs[(y * cs.size / h + x / 180) % cs.size])
        com.wasimaster.wmchroma.capture.Snapshots.last = b
    }

    @Test fun snapshot() = shot("capture-snapshot", before = { snapshotBitmap(); go("capture/snapshot") }) { AppRoot() }

    @Test fun snapshotPins() {
        snapshotBitmap()
        go("capture/snapshot")
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        rule.onNodeWithText("Find palette").performClick()
        rule.waitForIdle()
        Thread.sleep(500)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/capture-pins.png")
    }

    @Test fun export() = shot("export", before = { val id = seed(); go("export?palette=$id") }) { AppRoot() }

    @Test fun share() = shot("share", before = { val id = seed(); go("share?palette=$id") }) { AppRoot() }

    @Test fun import() = shot("import", before = { go("library/import") }) { AppRoot() }

    @Test fun theme() = shot("lab-theme", before = { go("lab/theme") }) { AppRoot() }

    @Test fun themeDark() = shot("lab-theme-dark", dark = true, before = { go("lab/theme") }) { AppRoot() }

    @Test fun playground() = shot("lab-playground", before = { seed(); go("lab/playground") }) { AppRoot() }

    @Test fun gradient() = shot("lab-gradient", before = { go("lab/gradient") }) { AppRoot() }

    @Test fun mix() = shot("lab-mix", before = { seed(); go("lab/mix") }) { AppRoot() }

    @Test fun game() = shot("lab-game", before = { go("lab/game") }) { AppRoot() }

    @Test fun mesh() = shot("lab-mesh", before = { go("lab/mesh") }) { AppRoot() }

    private fun guidesOn() { Wiring.prefs(RuntimeEnvironment.getApplication())[com.wasimaster.wmchroma.settings.S.guides] = true }

    @Test fun intro() = shot("intro", before = { guidesOn() }, settle = 1500) { AppRoot() }

    @Test fun harmonyGuide() = shot("lab-harmony-guide", before = { guidesOn(); Wiring.store(RuntimeEnvironment.getApplication()).sessionPut("coach_seen", "1"); go("lab/harmony") }, settle = 1500) { AppRoot() }

    /** The colour chooser, opened from the base colour chip of a Lab tool. */
    @Test fun chooser() {
        Wiring.prefs(RuntimeEnvironment.getApplication())[com.wasimaster.wmchroma.settings.S.guides] = false
        go("lab/scale")
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Base colour", substring = true)).performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/lab-chooser.png")
    }

    /** The games hub, then the odd-one-out game. */
    @Test fun gameOdd() {
        Wiring.prefs(RuntimeEnvironment.getApplication())[com.wasimaster.wmchroma.settings.S.guides] = false
        go("lab/game")
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        rule.onNode(androidx.compose.ui.test.hasText("Odd one out")).performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/lab-game-odd.png")
    }

    /** The live loupe's overlay, drawn on its own over a soft gradient, upright and turned over. */
    @Test fun loupe() {
        val ctx = RuntimeEnvironment.getApplication()
        val n = com.wasimaster.wmchroma.loupe.LoupeView.READ
        val px = IntArray(n * n) { i -> val r = i / n; val c = i % n; android.graphics.Color.rgb(40 + c * 4, 90 + r * 3, 160) }
        for (flip in listOf(false, true)) {
            val v = com.wasimaster.wmchroma.loupe.LoupeView(ctx, object : com.wasimaster.wmchroma.loupe.LoupeView.Listener {
                override fun onMove(dx: Float, dy: Float) {}
                override fun onZoom(across: Int) {}
                override fun onKeep() {}
                override fun onClose() {}
            }, com.wasimaster.wmchroma.loupe.LoupeView.DEFAULT_ACROSS)
            v.flipped = flip
            v.show(px, "#8496a0", "Blue Slate", "Blue Slate")
            v.measure(0, 0); v.layout(0, 0, v.widthPx, v.heightPx)
            val bmp = android.graphics.Bitmap.createBitmap(v.widthPx, v.heightPx, android.graphics.Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            java.io.File("build/outputs/roborazzi").mkdirs()
            java.io.File("build/outputs/roborazzi/loupe${if (flip) "-flipped" else ""}.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun detail() {
        seed()
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        val host = Wiring.session(RuntimeEnvironment.getApplication())
        rule.runOnIdle { detailHost?.openDetail(host.committed) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/detail.png")
    }
}
