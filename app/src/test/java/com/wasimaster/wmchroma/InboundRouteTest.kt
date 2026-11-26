package com.wasimaster.wmchroma

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.wasimaster.wmchroma.ui.AppRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** MainActivity is exported, so a route can come from any app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi", sdk = [35])
class InboundRouteTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aRouteTheAppDoesNotHaveIsDropped() {
        Wiring.prefs(RuntimeEnvironment.getApplication())[com.wasimaster.wmchroma.settings.S.guides] = false
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        Wiring.pending.value = Pending.Go("no/such/place")
        rule.waitForIdle()
        Wiring.pending.value = Pending.Open("nor/this?x=1")
        rule.waitForIdle()
        // Still up, and a real route still works afterwards.
        Wiring.pending.value = Pending.Go("settings")
        rule.waitForIdle()
        rule.onNodeWithText("Settings").assertExists()
    }
}
