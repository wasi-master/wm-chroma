package com.wasimaster.wmchroma

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.wasimaster.wmchroma.engine.play.hueGap
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.AppRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Wheel match with a finger, in the whole app, on a phone small enough for the game to scroll. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi", sdk = [35])
class WheelGameTest {
    @get:Rule val rule = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()

    private fun open() {
        Wiring.prefs(app)[S.guides] = false
        Wiring.pending.value = Pending.Go("lab/game")
        rule.setContent { AppRoot() }
        rule.waitForIdle()
        val card = hasText(app.getString(R.string.g2_wheel))
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(card)
        rule.onNode(card).performClick()
        rule.waitForIdle()
    }

    private fun tile(number: Int) = rule.onNode(
        SemanticsMatcher("is the tile of marker $number") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith("Marker $number.") }
        },
    )

    /** The marker's hue, from what its tile says. */
    private fun hue(number: Int): Int {
        val said = tile(number).fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        return Regex("\\d+").find(said)!!.value.toInt()
    }

    private fun isChosen(number: Int) = tile(number).fetchSemanticsNode().config[SemanticsProperties.Selected]

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        rule.onNode(hasContentDescription(app.getString(R.string.g2_wheel_ring))).performScrollTo().performTouchInput(block)
        rule.waitForIdle()
    }

    /** Where [hue] is on the ring, [part] of the way out from its middle. */
    private fun TouchInjectionScope.at(hue: Double, part: Float): Offset {
        val r = min(width, height) / 2f * part
        val a = Math.toRadians(-hue)
        return Offset(width / 2f + r * cos(a).toFloat(), height / 2f + r * sin(a).toFloat())
    }

    /** Drags marker [number] 60° round, held [part] of the way out, and checks that it went along. */
    private fun dragged(number: Int, part: Float) {
        val from = hue(number)
        touch {
            down(at(from.toDouble(), part))
            for (step in 1..20) moveTo(at(from + step * 3.0, part))
            up()
        }
        val to = hue(number)
        assertTrue("marker $number went from $from° to $to°, not 60° on", hueGap(from + 60.0, to.toDouble()) <= 3)
    }

    @Test fun aTapOnATileChoosesItsMarker() {
        open()
        assertEquals(listOf(true, false), listOf(isChosen(1), isChosen(2)))
        tile(2).performClick()
        rule.waitForIdle()
        assertEquals(listOf(false, true), listOf(isChosen(1), isChosen(2)))
    }

    @Test fun aTapOnTheRingBringsTheChosenMarker() {
        open()
        // Halfway between the two, so it is by neither.
        val want = (hue(1) + 90) % 360
        touch { down(at(want.toDouble(), 0.89f)); up() }
        assertTrue("marker 1 is at ${hue(1)}°, not $want°", hueGap(want.toDouble(), hue(1).toDouble()) <= 2)
    }

    @Test fun aMarkerIsDraggedByItsLine() { open(); dragged(1, 0.89f) }

    @Test fun aMarkerIsDraggedByItsNumber() { open(); dragged(1, 0.68f) }

    @Test fun theOtherMarkerIsDraggedToo() { open(); dragged(2, 0.89f) }

    /** Each round has markers of its own, and the ring once went on turning the first round's. */
    @Test fun theNextRoundCanBePlayed() {
        open()
        dragged(1, 0.89f)
        rule.onNode(hasText(app.getString(R.string.game_check))).performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNode(hasText(app.getString(R.string.game_next))).performScrollTo().performClick()
        rule.waitForIdle()
        dragged(1, 0.89f)
        dragged(2, 0.68f)
    }

    @Test fun anotherLevelCanBePlayed() {
        open()
        rule.onNode(hasText(app.getString(R.string.game_medium))).performScrollTo().performClick()
        rule.waitForIdle()
        dragged(1, 0.89f)
        dragged(3, 0.68f)
    }
}
