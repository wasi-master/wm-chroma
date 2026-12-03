package com.wasimaster.wmchroma

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.wasimaster.wmchroma.ui.AppRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every main screen at the window sizes beyond a phone held upright: the phone turned on its
 * side, a book-style foldable open both ways, and small and large tablets both ways. Written to
 * app/build/outputs/roborazzi/layout/<size>/<screen>.png. Run one size with
 * LAYOUT_SIZE=fold-land in the environment, or one screen with LAYOUT_SCREEN=pick.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LayoutShots(private val size: String, private val qualifiers: String, private val screen: String) {
    @get:Rule val rule = createComposeRule()

    companion object {
        private val SIZES = listOf(
            "phone-land" to "w800dp-h360dp-land-xxhdpi",
            "fold-port" to "w673dp-h841dp-port-xhdpi",
            "fold-land" to "w841dp-h673dp-land-xhdpi",
            "tablet-port" to "w800dp-h1280dp-port-hdpi",
            "tablet-land" to "w1280dp-h800dp-land-hdpi",
            "small-tablet-land" to "w960dp-h600dp-land-hdpi",
        )
        private val SCREENS = listOf(
            "pick", "capture", "library", "lab", "palette", "settings", "settings-look", "detail",
            "lab-generate", "lab-harmony", "lab-scale", "lab-chart", "lab-contrast", "lab-vision", "lab-compare", "lab-gamut",
            "lab-gradient", "lab-mix", "lab-mesh", "lab-theme", "lab-playground", "lab-game",
            "export", "import", "capture-snapshot",
        )

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}/{2}")
        fun params(): List<Array<Any>> {
            val onlySize = (System.getenv("LAYOUT_SIZE") ?: System.getProperty("layout.size"))?.takeIf { it.isNotBlank() }
            val onlyScreen = (System.getenv("LAYOUT_SCREEN") ?: System.getProperty("layout.screen"))?.takeIf { it.isNotBlank() }
            return SIZES.filter { onlySize == null || it.first in onlySize.split(',') }.flatMap { (s, q) ->
                SCREENS.filter { onlyScreen == null || it in onlyScreen.split(',') }.map { arrayOf<Any>(s, q, it) }
            }
        }
    }

    private val app get() = RuntimeEnvironment.getApplication()

    private fun seed(): Long {
        val store = Wiring.store(app)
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

    private fun snapshotBitmap() {
        val w = 360; val h = 640
        val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val cs = intArrayOf(0xFFC96B4A.toInt(), 0xFFE3C9A0.toInt(), 0xFF7A8B4F.toInt(), 0xFF2F5D50.toInt(), 0xFF5B5F8F.toInt())
        for (y in 0 until h) for (x in 0 until w) b.setPixel(x, y, cs[(y * cs.size / h + x / 180) % cs.size])
        com.wasimaster.wmchroma.capture.Snapshots.last = b
    }

    private fun go(route: String) { Wiring.pending.value = Pending.Go(route) }

    @Test fun shot() {
        RuntimeEnvironment.setQualifiers(qualifiers)
        val prefs = Wiring.prefs(app)
        prefs[com.wasimaster.wmchroma.settings.S.model] = "wheel"
        prefs[com.wasimaster.wmchroma.settings.S.guides] = false
        val id = seed()
        when (screen) {
            "pick", "detail" -> {}
            "palette" -> go("palette/$id")
            "lab-generate" -> go("lab/generate?daily=true")
            "export" -> go("export?palette=$id")
            "import" -> go("library/import")
            "capture-snapshot" -> { snapshotBitmap(); go("capture/snapshot") }
            "settings-look" -> go("settings/look")
            else -> go(screen.replace('-', '/'))
        }
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        if (screen == "detail") {
            rule.runOnIdle { com.wasimaster.wmchroma.ui.lastHost?.openDetail(Wiring.session(app).committed) }
            rule.waitForIdle()
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/layout/$size/$screen.png")
    }
}
