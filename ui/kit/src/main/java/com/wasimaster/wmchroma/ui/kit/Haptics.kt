package com.wasimaster.wmchroma.ui.kit

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

/** Which kinds of touch feedback are on, and how strong. */
@Immutable
data class HapticSpec(
    val enabled: Boolean = true,
    /** Detents on a hue ring or slider, and the gamut edge. */
    val detents: Boolean = true,
    /** Picking a swatch up, a slot opening under it. */
    val drag: Boolean = true,
    /** Copied, saved, fixed. */
    val confirm: Boolean = true,
    /** 0.2 to 1. */
    val strength: Float = 0.7f,
)

/**
 * Touch feedback, composed where the hardware can (a click primitive stops dead, raw vibration
 * feels mushy), and falling back to the view's own feedback where it cannot.
 *
 * What the vibrator supports is asked once, here, not on every tick: a drag across a hue ring
 * can cross a detent every few frames, and each question is a call into the system.
 */
// The primitives are plain numbers (see the companion), which lint cannot match to their names.
@Suppress("WrongConstant")
@Stable
class Haptics(private val view: View, context: Context, private val spec: HapticSpec) {
    private val vibrator: Vibrator? = context.getSystemService(Vibrator::class.java)
    private val composition: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    private val tickOk = composition && vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) == true
    private val clickOk = composition && vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true
    private val lowTickOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) == true
    private val thudOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD) == true
    private var lastTick = 0L

    private fun play(on: Boolean, primitive: Int, supported: Boolean, scale: Float, fallback: Int) {
        if (!spec.enabled || !on) return
        if (supported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            vibrator?.vibrate(VibrationEffect.startComposition().addPrimitive(primitive, (scale * spec.strength).coerceIn(0.05f, 1f)).compose())
        } else {
            view.performHapticFeedback(fallback)
        }
    }

    /** At most one tick every 28 ms, so a fast drag buzzes instead of stuttering. */
    private fun ratePassed(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastTick < 28) return false
        lastTick = now
        return true
    }

    /** A hue detent or a slider mark crossed. */
    fun detent() {
        if (ratePassed()) play(spec.detents, PRIM_TICK, tickOk, 0.55f, HapticFeedbackConstants.CLOCK_TICK)
    }

    /** The edge of the screen's gamut crossed: lower and softer than a detent, so the two are told apart. */
    fun fence() {
        if (!ratePassed()) return
        if (lowTickOk) play(spec.detents, PRIM_LOW_TICK, true, 0.9f, HapticFeedbackConstants.CLOCK_TICK)
        else play(spec.detents, PRIM_TICK, tickOk, 0.3f, HapticFeedbackConstants.CLOCK_TICK)
    }

    /** A slot opened under a dragged swatch, a list place passed. */
    fun tick() {
        if (ratePassed()) play(spec.drag, PRIM_TICK, tickOk, 0.4f, HapticFeedbackConstants.CLOCK_TICK)
    }

    fun click() = play(true, PRIM_CLICK, clickOk, 0.7f, HapticFeedbackConstants.KEYBOARD_TAP)

    /** Something was picked up. */
    fun lift() = if (thudOk) play(spec.drag, PRIM_THUD, true, 0.6f, HapticFeedbackConstants.LONG_PRESS) else play(spec.drag, PRIM_CLICK, clickOk, 0.8f, HapticFeedbackConstants.LONG_PRESS)

    /** It worked. */
    fun confirm() {
        if (!spec.enabled || !spec.confirm) return
        if (clickOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val c = VibrationEffect.startComposition().addPrimitive(PRIM_CLICK, 0.5f * spec.strength)
            if (thudOk) c.addPrimitive(PRIM_THUD, 0.6f * spec.strength, 70) else c.addPrimitive(PRIM_CLICK, 0.35f * spec.strength, 70)
            vibrator?.vibrate(c.compose())
        } else {
            view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    /**
     * A shake was felt: two firm buzzes, strong enough to notice through a shaking hand, so the
     * person knows the shake counted. Plays whenever haptics are on, as the only sign of it.
     */
    fun shake() {
        if (!spec.enabled) return
        val v = vibrator ?: return
        val a = (255 * (0.55f + 0.45f * spec.strength)).toInt().coerceIn(1, 255)
        if (v.hasAmplitudeControl()) v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 45, 70, 70), intArrayOf(0, a, 0, a), -1))
        else v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 45, 70, 70), -1))
    }

    /** It did not. */
    fun reject() {
        if (!spec.enabled) return
        if (clickOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            vibrator?.vibrate(
                VibrationEffect.startComposition()
                    .addPrimitive(PRIM_CLICK, 0.9f * spec.strength)
                    .addPrimitive(PRIM_CLICK, 0.9f * spec.strength, 90)
                    .compose(),
            )
        } else {
            view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private companion object {
        // The primitive ids, as plain numbers so this class loads on Android 8 (the constants are API 30 and 31).
        const val PRIM_CLICK = 1
        const val PRIM_THUD = 2
        const val PRIM_TICK = 7
        const val PRIM_LOW_TICK = 8
    }
}

val LocalHapticSpec = staticCompositionLocalOf { HapticSpec() }

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val context = LocalContext.current
    val spec = LocalHapticSpec.current
    return remember(view, context, spec) { Haptics(view, context, spec) }
}
