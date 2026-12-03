package com.wasimaster.wmchroma

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.AppRoot
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A few screens compared with the pictures kept in app/src/test/goldens, so a change to how they
 * are drawn fails the build instead of passing unseen. The other stills (Shots, LayoutShots) are
 * only written, for a person to look at.
 *
 * A screen here should draw the same on any day and in any order: nothing that follows the
 * date, and nothing the other tests leave in the library. When a change is meant, record again:
 *
 *     ./gradlew :app:testDebugUnitTest --tests '*GoldenShots' -Pgoldens=record
 *
 * and look at each new picture before committing it. A screen with no picture yet records one
 * instead of failing; CI keeps those as the goldens artifact, to be looked at and committed. A failed comparison writes the two
 * pictures side by side, with what differs marked, to app/build/outputs/roborazzi.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi", sdk = [35])
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class GoldenShots {
    @get:Rule val rule = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    /** Records when asked, and when a screen has no picture yet, so a new golden is made the first time it runs. */
    private fun options(file: java.io.File) = RoborazziOptions(
        taskType = if (System.getProperty("chroma.goldens") == "record" || !file.exists()) RoborazziTaskType.Record else RoborazziTaskType.Verify,
        // Text edges are smoothed a little differently from one machine to the next: a hundredth
        // of the pixels may differ before the comparison fails.
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
    )

    @Before fun sameStart() {
        val prefs = Wiring.prefs(app)
        prefs.resetAll(S.all)
        prefs[S.guides] = false
        val store = Wiring.store(app)
        store.clearPalette(store.trayId)
        store.clearHistory()
        Wiring.session(app).commit(com.wasimaster.wmchroma.engine.parse.Parse.colour("#2f6fb5")!!)
    }

    private fun golden(name: String, dark: Boolean = false, route: String? = null, before: () -> Unit = {}) {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        before()
        if (route != null) Wiring.pending.value = Pending.Go(route)
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        val file = java.io.File("src/test/goldens/$name.png")
        rule.onRoot().captureRoboImage(file.path, options(file))
    }

    private fun picker(id: String) { Wiring.prefs(app)[S.model] = id }

    @Test fun pickWheel() = golden("pick-wheel")

    @Test fun pickWheelDark() = golden("pick-wheel-dark", dark = true)

    @Test fun pickOklch() = golden("pick-oklch", before = { picker("oklch") })

    @Test fun pickOkhsv() = golden("pick-okhsv", before = { picker("okhsv") })

    @Test fun settings() = golden("settings", route = "settings")

    @Test fun settingsLibrary() = golden("settings-library", route = "settings/library")
}
