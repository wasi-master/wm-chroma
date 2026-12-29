package com.wasimaster.wmchroma

import androidx.compose.ui.test.junit4.StateRestorationTester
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

/** What an import found is still there after the phone turns. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h1600dp-xxhdpi", sdk = [35])
class ImportPreviewTest {
    @get:Rule val rule = createComposeRule()

    @Test fun thePreviewSurvivesATurn() {
        Wiring.prefs(RuntimeEnvironment.getApplication())[com.wasimaster.wmchroma.settings.S.guides] = false
        val turning = StateRestorationTester(rule)
        turning.setContent { AppRoot() }
        rule.waitForIdle()
        Wiring.pendingFile.value = "Harbour lights.css" to ":root { --a: #ff5500; --b: #00aa88; }".toByteArray()
        Wiring.pending.value = Pending.Go("library/import")
        rule.waitUntil(5_000) { rule.onAllNodes(androidx.compose.ui.test.hasText("Harbour lights")).fetchSemanticsNodes().isNotEmpty() }
        turning.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Harbour lights").assertExists()
    }
}
