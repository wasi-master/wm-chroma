// Copied from ui/pickers/src/main/java/com/wasimaster/wmchroma/ui/pickers/WheelView.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.pickers

import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Words for the wheel's accessibility actions. */
data class WheelWords(val name: String, val moreVivid: String, val lessVivid: String, val hueUp: String, val hueDown: String)

// A sweep runs clockwise on screen while the wheel's hues run counterclockwise, so the stops go backwards.
private val HUES = listOf(Color.Red, Color.Magenta, Color.Blue, Color.Cyan, Color.Green, Color.Yellow, Color.Red)

/**
 * The colour wheel: hue around the circle, saturation from the grey centre out to the rim, at
 * the HSV value [colour] has (set by its slider). Drawn with gradients, which mix in sRGB's
 * encoded values as HSV does, so the picture is exact: a sweep of the six hues, a white fade
 * from the centre, and a black veil for value.
 *
 * Hue 0 (red) sits at three o'clock and hues run counterclockwise, as on the usual HSV diagram
 * and the Lab's harmony wheel: yellow up and to the right, green up and to the left. Laid so, the
 * wheel is the spectrum plane's top half bent round, which lets a switch between them unroll one
 * into the other.
 *
 * With focus, Left and Right turn the hue a degree (ten with Shift), Up and Down move toward the
 * rim or the centre.
 *
 * [handoff] is for a switch to or from another kind of area: the wheel says where its thumb is,
 * and leaves the thumb out while the switch carries it.
 */
@Composable
fun WheelView(
    colour: Colour,
    fallbackHue: Double,
    words: WheelWords,
    describe: (Colour) -> String,
    modifier: Modifier = Modifier,
    handoff: AreaHandoff? = null,
    onChange: (Colour) -> Unit,
    onCommit: (Colour) -> Unit,
) {
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val hsv = colour.to(Space.HSV).let { if (it.c1.isNaN()) it.with(0, fallbackHue) else it }
    // What a touch works from, held inside HSV's ends: a colour outside sRGB has a value over 1
    // here, and every colour the wheel gave at that value would be outside too.
    val latest by rememberUpdatedState(hsv.heldToSliders())
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    var pressed by remember { mutableStateOf(false) }
    val ring by animateFloatAsState(if (pressed) 1.18f else 1f, motion.release(), label = "ring")
    val fill = colour.shown()
    val keys = remember { MutableInteractionSource() }
    val focused by keys.collectIsFocusedAsState()

    fun at(p: Offset, w: Float, h: Float, rimState: BooleanArray): Colour {
        val cx = w / 2; val cy = h / 2; val r = min(w, h) / 2
        val dx = p.x - cx; val dy = p.y - cy
        val s = (hypot(dx, dy) / r).toDouble()
        val atRim = s >= 1.0
        if (atRim != rimState[0]) haptics.fence()
        rimState[0] = atRim
        // Screen angles turn clockwise (y runs down); the wheel's hues turn the other way.
        val hue = ((360 - toDegrees(atan2(dy, dx).toDouble())) % 360)
        return Colour(Space.HSV, hue, s.coerceAtMost(1.0), latest.c3, latest.alpha)
    }

    Canvas(
        modifier
            .semantics {
                contentDescription = words.name
                stateDescription = describe(colour)
                customActions = listOf(
                    CustomAccessibilityAction(words.moreVivid) { onCommit(latest.with(1, (latest.c2 + 0.05).coerceAtMost(1.0))); true },
                    CustomAccessibilityAction(words.lessVivid) { onCommit(latest.with(1, (latest.c2 - 0.05).coerceAtLeast(0.0))); true },
                    CustomAccessibilityAction(words.hueUp) { onCommit(latest.with(0, (latest.c1 + 10) % 360)); true },
                    CustomAccessibilityAction(words.hueDown) { onCommit(latest.with(0, (latest.c1 + 350) % 360)); true },
                )
            }
            .onKeyEvent { e ->
                val big = e.isShiftPressed
                val h = latest
                val next = when (e.key) {
                    Key.DirectionRight -> h.with(0, (h.c1 + if (big) 10.0 else 1.0) % 360)
                    Key.DirectionLeft -> h.with(0, (h.c1 + 360 - if (big) 10.0 else 1.0) % 360)
                    Key.DirectionUp -> h.with(1, (h.c2 + if (big) 0.1 else 0.02).coerceAtMost(1.0))
                    Key.DirectionDown -> h.with(1, (h.c2 - if (big) 0.1 else 0.02).coerceAtLeast(0.0))
                    else -> return@onKeyEvent false
                }
                if (e.type == KeyEventType.KeyDown) commit(next)
                true
            }
            .focusable(interactionSource = keys)
            .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val rim = booleanArrayOf(false)
                    pressed = true
                    var c = at(down.position, w, h, rim)
                    change(c)
                    var dragged = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) break
                        if (p.positionChange() != Offset.Zero) {
                            dragged = true
                            p.consume()
                            c = at(p.position, w, h, rim)
                            change(c)
                        }
                    }
                    pressed = false
                    if (!dragged) haptics.click()
                    commit(c)
                }
            },
    ) {
        val r = min(size.width, size.height) / 2
        val c = center
        drawCircle(Brush.sweepGradient(HUES, c), r, c)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.White.copy(alpha = 0f)), c, r), r, c)
        drawCircle(Color.Black.copy(alpha = (1 - hsv.c3).toFloat().coerceIn(0f, 1f)), r, c)
        val a = -toRadians(hsv.c1)
        val s = hsv.c2.coerceIn(0.0, 1.0)
        val at = Offset(c.x + (r * s * cos(a)).toFloat(), c.y + (r * s * sin(a)).toFloat())
        handoff?.thumb = at
        if (handoff?.carrying == true) return@Canvas
        val tr = 11.dp.toPx() * ring
        val thumb: DrawScope.() -> Unit = { roundThumb(at, fill, tr) }
        // A colour more saturated than HSV's rim (one outside sRGB) shows half a thumb on the
        // rim, clipped to the wheel, as the planes do for a colour past their sides.
        if (hsv.c2 > 1.004) {
            clipPath(Path().apply { addOval(Rect(c, r)) }) { thumb() }
        } else thumb()
        colourBubble(at, fill, ((ring - 1f) / 0.18f).coerceIn(0f, 1f), Color.LightGray)
    }
}
