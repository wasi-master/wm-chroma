package com.wasimaster.wmchroma

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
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

    private fun shot(name: String, dark: Boolean = false, before: () -> Unit = {}, content: @Composable () -> Unit) {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        before()
        rule.setContent { content() }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun go(route: String) {
        Wiring.pending.value = Pending.Go(route)
    }

    @Test fun pick() = shot("pick") { AppRoot() }

    @Test fun pickDark() = shot("pick-dark", dark = true) { AppRoot() }

    @Test fun settings() = shot("settings", before = { go("settings") }) { AppRoot() }

    @Test fun settingsLook() = shot("settings-look", before = { go("settings/look") }) { AppRoot() }
}
