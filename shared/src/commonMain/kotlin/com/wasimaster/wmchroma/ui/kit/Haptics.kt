package com.wasimaster.wmchroma.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** The phone's touch feedback settings, kept so that a settings file carries them both ways. */
@Immutable
data class HapticSpec(
    val enabled: Boolean = true,
    val detents: Boolean = true,
    val drag: Boolean = true,
    val confirm: Boolean = true,
    val strength: Float = 0.7f,
)

/** The phone's [Haptics] where nothing vibrates: every call the screens make, doing nothing. */
@Stable
class Haptics {
    fun detent() = Unit
    fun fence() = Unit
    fun tick() = Unit
    fun click() = Unit
    fun lift() = Unit
    fun confirm() = Unit
    fun shake() = Unit
    fun reject() = Unit
}

val LocalHapticSpec = staticCompositionLocalOf { HapticSpec() }

@Composable
fun rememberHaptics(): Haptics = remember { Haptics() }
