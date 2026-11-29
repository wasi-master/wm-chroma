// Copied from ui/kit/src/main/java/com/wasimaster/wmchroma/ui/kit/Motion.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.kit

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** How much moves. Every level still follows the finger; only what plays on its own changes. */
enum class MotionLevel { OFF, REDUCED, STANDARD, EXPRESSIVE }

/**
 * The motion tokens. Under a finger ([snap]), changing place ([glide]), arriving with some joy
 * ([lively]), and large slow things ([slow]). Speed scales durations by 1/speed and stiffness by
 * speed², so a spring keeps its shape and only runs faster or slower.
 *
 * Every animation in the app reads these through [LocalMotion]; none builds its own spring.
 */
@Immutable
class Motion(val level: MotionLevel, val speed: Float) {
    val still: Boolean get() = level == MotionLevel.OFF
    val reduced: Boolean get() = level == MotionLevel.OFF || level == MotionLevel.REDUCED
    val expressive: Boolean get() = level == MotionLevel.EXPRESSIVE

    private fun <T> springOf(damping: Float, stiffness: Float): FiniteAnimationSpec<T> = when (level) {
        MotionLevel.OFF -> androidx.compose.animation.core.snap()
        MotionLevel.REDUCED -> spring(dampingRatio = 1f, stiffness = stiffness * speed * speed)
        MotionLevel.STANDARD -> spring(damping, stiffness * speed * speed)
        MotionLevel.EXPRESSIVE -> spring((damping - 0.07f).coerceAtLeast(0.45f), stiffness * speed * speed)
    }

    fun <T> snap(): FiniteAnimationSpec<T> = springOf(0.86f, 900f)
    fun <T> glide(): FiniteAnimationSpec<T> = springOf(0.92f, 320f)
    fun <T> lively(): FiniteAnimationSpec<T> = springOf(0.62f, 420f)
    fun <T> slow(): FiniteAnimationSpec<T> = springOf(Spring.DampingRatioNoBouncy, 90f)

    fun <T> tween(ms: Int, delay: Int = 0): FiniteAnimationSpec<T> =
        if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween((ms / speed).toInt(), (delay / speed).toInt(), FastOutSlowInEasing)

    fun <T> fadeIn(): FiniteAnimationSpec<T> = tween(180, 50)
    fun <T> fadeOut(): FiniteAnimationSpec<T> = tween(140)

    /** A spring for a value that tracks a gesture's release: never bouncy, always fast. */
    fun <T> release(): FiniteAnimationSpec<T> = if (still) androidx.compose.animation.core.snap() else spring(1f, 700f * speed * speed)

    companion object {
        val Default = Motion(MotionLevel.STANDARD, 1f)
    }
}

val LocalMotion = staticCompositionLocalOf { Motion.Default }
