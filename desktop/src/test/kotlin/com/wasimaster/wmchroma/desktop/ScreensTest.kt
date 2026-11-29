package com.wasimaster.wmchroma.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.navigation.NavHostController
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.settings.pagesHere
import com.wasimaster.wmchroma.ui.AppRoot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.time.Duration.Companion.minutes

/**
 * Opens every screen of the real app, over a real database in a folder of its own, and keeps a
 * picture of each in build/screens. A screen that throws as it is drawn fails the test.
 */
@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    private val out = File("build/screens").apply { mkdirs() }

    @Test
    fun `every screen opens`() {
        val dir = Files.createTempDirectory("wmchroma-screens")
        val platform = DesktopPlatform(dir)
        runBlocking { Wiring.start(platform) }
        // The first-run tours would cover what is under them.
        Wiring.prefs[S.guides] = false
        val store = Wiring.store
        val palette = store.createPalette("Test", listOf(0xFFE8574A, 0xFF3A6DF0, 0xFFF2C230, 0xFF10131A).map { Colour.fromArgb(it.toInt()) })
        val routes = listOf("pick", "capture", "library", "lab", "settings") + pagesHere.map { it.route } + listOf(
            "palette/$palette", "library/import", "export?palette=$palette", "share?palette=$palette", "capture/photo", "capture/snapshot",
            "lab/gradient", "lab/mix", "lab/mesh?fresh=true", "lab/game", "lab/theme?from=set", "lab/playground",
            "lab/generate?colours=ff8800,003366&rule=any", "lab/generate?daily=true", "lab/daily", "lab/harmony", "lab/scale", "lab/chart",
            "lab/contrast", "lab/vision", "lab/compare", "lab/gamut", "lab/code", "lab/wallpaper", "lab/recolour",
        )
        try {
            for ((name, w, h) in listOf(Triple("wide", 1200, 800), Triple("narrow", 420, 860))) runDesktopComposeUiTest(w, h, testTimeout = 5.minutes) {
                mainClock.autoAdvance = false
                var nav: NavHostController? = null
                setContent { AppRoot(onNav = { nav = it }) }
                fun settle() = repeat(12) {
                    mainClock.advanceTimeBy(100)
                    // What is read or drawn on another thread lands between frames.
                    Thread.sleep(40)
                }
                settle()
                for (route in routes) {
                    // Opening a photo would ask for a file; that is the platform's own dialog.
                    if (route == "capture/photo") continue
                    runOnUiThread { nav!!.navigate(route) }
                    settle()
                    // Its template cards all show at once, when the last of them is drawn.
                    if (route == "lab/wallpaper") repeat(5) { settle() }
                    assertEquals(route.substringBefore('?'), nav!!.currentDestination!!.route!!.substringBefore('?').replace("{id}", "$palette"))
                    val roots = onAllNodes(isRoot())
                    val picture = roots[0].captureToImage()
                    assertTrue(picture.width == w && picture.height == h)
                    ImageIO.write(picture.toAwtImage(), "png", File(out, "$name-${route.replace(Regex("[^a-z0-9]+"), "-")}.png"))
                }
            }
        } finally {
            platform.close()
            dir.toFile().deleteRecursively()
        }
    }
}
