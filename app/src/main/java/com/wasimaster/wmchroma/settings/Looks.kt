package com.wasimaster.wmchroma.settings

import com.wasimaster.wmchroma.engine.m3.Variant
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.ui.kit.Accent
import com.wasimaster.wmchroma.ui.kit.HapticSpec
import com.wasimaster.wmchroma.ui.kit.Look
import com.wasimaster.wmchroma.ui.kit.LookSpec
import com.wasimaster.wmchroma.ui.kit.Motion
import com.wasimaster.wmchroma.ui.kit.MotionLevel
import com.wasimaster.wmchroma.ui.kit.Strength
import com.wasimaster.wmsuite.settings.SettingsDepth
import com.wasimaster.wmsuite.theme.ThemeMode

/** Settings turned into the values the theme and the motion read. */
object Looks {
    fun look(p: PrefStore, seed: Int) = LookSpec(
        mode = runCatching { ThemeMode.valueOf(p[S.themeMode]) }.getOrDefault(ThemeMode.SYSTEM),
        look = runCatching { Look.valueOf(p[S.look]) }.getOrDefault(Look.ACTIVE),
        strength = runCatching { Strength.valueOf(p[S.strength]) }.getOrDefault(Strength.ACCENT),
        accent = Accent.of(p[S.accent]),
        variant = runCatching { Variant.valueOf(p[S.lookVariant]) }.getOrDefault(Variant.TONAL_SPOT),
        seed = seed,
        fontScale = p[S.fontScale].toInt(),
        corner = p[S.corner],
        follow = p[S.lookFollow],
    )

    fun motion(p: PrefStore, systemOff: Boolean) = Motion(
        level = if (systemOff) MotionLevel.OFF else runCatching { MotionLevel.valueOf(p[S.motionLevel]) }.getOrDefault(MotionLevel.STANDARD),
        speed = p[S.motionSpeed],
    )

    fun haptics(p: PrefStore) = HapticSpec(
        enabled = p[S.haptics], detents = p[S.hapticDetents], drag = p[S.hapticDrag], confirm = p[S.hapticConfirm], strength = p[S.hapticStrength],
    )

    fun depth(p: PrefStore) = runCatching { SettingsDepth.valueOf(p[S.depth]) }.getOrDefault(SettingsDepth.STANDARD)

    /** The tabs shown, in order; never none. */
    fun tabs(p: PrefStore): List<Tab> = p[S.tabs].mapNotNull { Tab.of(it) }.ifEmpty { listOf(Tab.PICK) }
}
