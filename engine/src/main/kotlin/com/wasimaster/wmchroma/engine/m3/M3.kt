package com.wasimaster.wmchroma.engine.m3

import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicColor
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.palettes.TonalPalette
import com.materialkolor.scheme.SchemeContent
import com.materialkolor.scheme.SchemeExpressive
import com.materialkolor.scheme.SchemeFidelity
import com.materialkolor.scheme.SchemeFruitSalad
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeRainbow
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant

/** Material's scheme styles, as Android's wallpaper picker and Material Theme Builder name them. */
enum class Variant(val label: String) {
    TONAL_SPOT("Tonal spot"),
    VIBRANT("Vibrant"),
    EXPRESSIVE("Expressive"),
    FIDELITY("Fidelity"),
    CONTENT("Content"),
    NEUTRAL("Neutral"),
    MONOCHROME("Monochrome"),
    RAINBOW("Rainbow"),
    FRUIT_SALAD("Fruit salad"),
}

/** The colour roles of a Material 3 scheme, in the order Compose's ColorScheme lists them. */
enum class Role(val id: String) {
    PRIMARY("primary"), ON_PRIMARY("onPrimary"), PRIMARY_CONTAINER("primaryContainer"), ON_PRIMARY_CONTAINER("onPrimaryContainer"),
    INVERSE_PRIMARY("inversePrimary"),
    SECONDARY("secondary"), ON_SECONDARY("onSecondary"), SECONDARY_CONTAINER("secondaryContainer"), ON_SECONDARY_CONTAINER("onSecondaryContainer"),
    TERTIARY("tertiary"), ON_TERTIARY("onTertiary"), TERTIARY_CONTAINER("tertiaryContainer"), ON_TERTIARY_CONTAINER("onTertiaryContainer"),
    BACKGROUND("background"), ON_BACKGROUND("onBackground"), SURFACE("surface"), ON_SURFACE("onSurface"),
    SURFACE_VARIANT("surfaceVariant"), ON_SURFACE_VARIANT("onSurfaceVariant"), SURFACE_TINT("surfaceTint"),
    INVERSE_SURFACE("inverseSurface"), INVERSE_ON_SURFACE("inverseOnSurface"),
    ERROR("error"), ON_ERROR("onError"), ERROR_CONTAINER("errorContainer"), ON_ERROR_CONTAINER("onErrorContainer"),
    OUTLINE("outline"), OUTLINE_VARIANT("outlineVariant"), SCRIM("scrim"),
    SURFACE_BRIGHT("surfaceBright"), SURFACE_CONTAINER("surfaceContainer"), SURFACE_CONTAINER_HIGH("surfaceContainerHigh"),
    SURFACE_CONTAINER_HIGHEST("surfaceContainerHighest"), SURFACE_CONTAINER_LOW("surfaceContainerLow"),
    SURFACE_CONTAINER_LOWEST("surfaceContainerLowest"), SURFACE_DIM("surfaceDim"),
    PRIMARY_FIXED("primaryFixed"), PRIMARY_FIXED_DIM("primaryFixedDim"), ON_PRIMARY_FIXED("onPrimaryFixed"), ON_PRIMARY_FIXED_VARIANT("onPrimaryFixedVariant"),
    SECONDARY_FIXED("secondaryFixed"), SECONDARY_FIXED_DIM("secondaryFixedDim"), ON_SECONDARY_FIXED("onSecondaryFixed"), ON_SECONDARY_FIXED_VARIANT("onSecondaryFixedVariant"),
    TERTIARY_FIXED("tertiaryFixed"), TERTIARY_FIXED_DIM("tertiaryFixedDim"), ON_TERTIARY_FIXED("onTertiaryFixed"), ON_TERTIARY_FIXED_VARIANT("onTertiaryFixedVariant"),
}

/** One scheme: every role as 8-bit sRGB. */
class Scheme(val variant: Variant, val dark: Boolean, val contrast: Double, private val argb: IntArray) {
    operator fun get(r: Role): Int = argb[r.ordinal]
    val roles: List<Pair<Role, Int>> get() = Role.entries.map { it to argb[it.ordinal] }
}

/** A tonal palette: the colour at each Material tone. */
class Tones(val hue: Double, val chroma: Double, val tones: List<Pair<Int, Int>>)

/**
 * Material 3 colour from one seed, through material-color-utilities. The rest of the app sees
 * only [Scheme] and [Tones], so the library can be replaced without touching a screen.
 */
object M3 {
    val TONES = listOf(0, 4, 5, 6, 10, 12, 15, 17, 20, 22, 24, 25, 30, 35, 40, 50, 60, 70, 80, 87, 90, 92, 94, 95, 96, 98, 99, 100)
    val KEY_TONES = listOf(0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 95, 99, 100)

    private val colors = MaterialDynamicColors()

    private fun dynamic(seed: Int, variant: Variant, dark: Boolean, contrast: Double): DynamicScheme {
        val hct = Hct.fromInt(seed)
        val spec = ColorSpec.SpecVersion.SPEC_2021
        val platform = DynamicScheme.Platform.PHONE
        return when (variant) {
            Variant.TONAL_SPOT -> SchemeTonalSpot(hct, dark, contrast, spec, platform)
            Variant.VIBRANT -> SchemeVibrant(hct, dark, contrast, spec, platform)
            Variant.EXPRESSIVE -> SchemeExpressive(hct, dark, contrast, spec, platform)
            Variant.FIDELITY -> SchemeFidelity(hct, dark, contrast, spec, platform)
            Variant.CONTENT -> SchemeContent(hct, dark, contrast, spec, platform)
            Variant.NEUTRAL -> SchemeNeutral(hct, dark, contrast, spec, platform)
            Variant.MONOCHROME -> SchemeMonochrome(hct, dark, contrast, spec, platform)
            Variant.RAINBOW -> SchemeRainbow(hct, dark, contrast, spec, platform)
            Variant.FRUIT_SALAD -> SchemeFruitSalad(hct, dark, contrast, spec, platform)
        }
    }

    private fun roleColor(r: Role): DynamicColor = when (r) {
        Role.PRIMARY -> colors.primary
        Role.ON_PRIMARY -> colors.onPrimary
        Role.PRIMARY_CONTAINER -> colors.primaryContainer
        Role.ON_PRIMARY_CONTAINER -> colors.onPrimaryContainer
        Role.INVERSE_PRIMARY -> colors.inversePrimary
        Role.SECONDARY -> colors.secondary
        Role.ON_SECONDARY -> colors.onSecondary
        Role.SECONDARY_CONTAINER -> colors.secondaryContainer
        Role.ON_SECONDARY_CONTAINER -> colors.onSecondaryContainer
        Role.TERTIARY -> colors.tertiary
        Role.ON_TERTIARY -> colors.onTertiary
        Role.TERTIARY_CONTAINER -> colors.tertiaryContainer
        Role.ON_TERTIARY_CONTAINER -> colors.onTertiaryContainer
        Role.BACKGROUND -> colors.background
        Role.ON_BACKGROUND -> colors.onBackground
        Role.SURFACE -> colors.surface
        Role.ON_SURFACE -> colors.onSurface
        Role.SURFACE_VARIANT -> colors.surfaceVariant
        Role.ON_SURFACE_VARIANT -> colors.onSurfaceVariant
        Role.SURFACE_TINT -> colors.surfaceTint
        Role.INVERSE_SURFACE -> colors.inverseSurface
        Role.INVERSE_ON_SURFACE -> colors.inverseOnSurface
        Role.ERROR -> colors.error
        Role.ON_ERROR -> colors.onError
        Role.ERROR_CONTAINER -> colors.errorContainer
        Role.ON_ERROR_CONTAINER -> colors.onErrorContainer
        Role.OUTLINE -> colors.outline
        Role.OUTLINE_VARIANT -> colors.outlineVariant
        Role.SCRIM -> colors.scrim
        Role.SURFACE_BRIGHT -> colors.surfaceBright
        Role.SURFACE_CONTAINER -> colors.surfaceContainer
        Role.SURFACE_CONTAINER_HIGH -> colors.surfaceContainerHigh
        Role.SURFACE_CONTAINER_HIGHEST -> colors.surfaceContainerHighest
        Role.SURFACE_CONTAINER_LOW -> colors.surfaceContainerLow
        Role.SURFACE_CONTAINER_LOWEST -> colors.surfaceContainerLowest
        Role.SURFACE_DIM -> colors.surfaceDim
        Role.PRIMARY_FIXED -> colors.primaryFixed
        Role.PRIMARY_FIXED_DIM -> colors.primaryFixedDim
        Role.ON_PRIMARY_FIXED -> colors.onPrimaryFixed
        Role.ON_PRIMARY_FIXED_VARIANT -> colors.onPrimaryFixedVariant
        Role.SECONDARY_FIXED -> colors.secondaryFixed
        Role.SECONDARY_FIXED_DIM -> colors.secondaryFixedDim
        Role.ON_SECONDARY_FIXED -> colors.onSecondaryFixed
        Role.ON_SECONDARY_FIXED_VARIANT -> colors.onSecondaryFixedVariant
        Role.TERTIARY_FIXED -> colors.tertiaryFixed
        Role.TERTIARY_FIXED_DIM -> colors.tertiaryFixedDim
        Role.ON_TERTIARY_FIXED -> colors.onTertiaryFixed
        Role.ON_TERTIARY_FIXED_VARIANT -> colors.onTertiaryFixedVariant
    }

    /** The whole scheme for [seed]. [contrast] runs from -1 (reduced) through 0 (standard) to 1 (high). */
    fun scheme(seed: Int, variant: Variant = Variant.TONAL_SPOT, dark: Boolean = false, contrast: Double = 0.0): Scheme {
        val s = dynamic(seed or (0xFF shl 24), variant, dark, contrast.coerceIn(-1.0, 1.0))
        val out = IntArray(Role.entries.size) { roleColor(Role.entries[it]).getArgb(s) }
        return Scheme(variant, dark, contrast, out)
    }

    /**
     * A scheme whose primary, secondary and tertiary palettes come from three colours of their
     * own ([primary], [secondary], [tertiary], each keeping its hue and chroma), as Material's
     * custom-colour themes do. Neutrals and error come from [primary]'s scheme for [variant].
     */
    fun schemeFrom(primary: Int, secondary: Int?, tertiary: Int?, variant: Variant = Variant.TONAL_SPOT, dark: Boolean = false, contrast: Double = 0.0): Scheme {
        val base = dynamic(primary or (0xFF shl 24), variant, dark, contrast.coerceIn(-1.0, 1.0))
        val s = DynamicScheme(
            base.sourceColorHct, base.variant, dark, contrast.coerceIn(-1.0, 1.0), base.platform, base.specVersion,
            TonalPalette.fromInt(primary or (0xFF shl 24)),
            secondary?.let { TonalPalette.fromInt(it or (0xFF shl 24)) } ?: base.secondaryPalette,
            tertiary?.let { TonalPalette.fromInt(it or (0xFF shl 24)) } ?: base.tertiaryPalette,
            base.neutralPalette, base.neutralVariantPalette, base.errorPalette,
        )
        val out = IntArray(Role.entries.size) { roleColor(Role.entries[it]).getArgb(s) }
        return Scheme(variant, dark, contrast, out)
    }

    /** The tonal palettes behind a scheme: primary, secondary, tertiary, neutral, neutral variant, error. */
    fun palettes(seed: Int, variant: Variant = Variant.TONAL_SPOT, tones: List<Int> = KEY_TONES): List<Pair<String, Tones>> {
        val s = dynamic(seed or (0xFF shl 24), variant, false, 0.0)
        fun t(p: TonalPalette) = Tones(p.hue, p.chroma, tones.map { it to p.tone(it) })
        return listOf(
            "primary" to t(s.primaryPalette), "secondary" to t(s.secondaryPalette), "tertiary" to t(s.tertiaryPalette),
            "neutral" to t(s.neutralPalette), "neutralVariant" to t(s.neutralVariantPalette), "error" to t(s.errorPalette),
        )
    }

    /** The tones of the one palette made from [argb] as it is, without a scheme's adjustments. */
    fun tonesOf(argb: Int, tones: List<Int> = KEY_TONES): Tones {
        val p = TonalPalette.fromInt(argb)
        return Tones(p.hue, p.chroma, tones.map { it to p.tone(it) })
    }
}
