package com.wasimaster.wmchroma.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.prefs.Codecs
import com.wasimaster.wmchroma.prefs.Control
import com.wasimaster.wmchroma.prefs.Portability
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.prefs.Setting
import com.wasimaster.wmchroma.prefs.SettingsRegistry
import com.wasimaster.wmchroma.ui.files.BrandIcons
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Accessibility
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Animation
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.AutoAwesome
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Code
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Contrast
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Dashboard
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Gradient
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Info
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LightMode
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Palette
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoCamera
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Style
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Tag
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Terminal
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Tune
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Tv
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.WaterDrop

/** The settings pages, in the order the settings home lists them. Each keeps its own colour, so a colour comes to mean a place. */
enum class Page(val route: String, @StringRes val title: Int, @StringRes val summary: Int, val icon: ImageVector, val accent: Long) {
    VALUES("settings/values", R.string.page_values, R.string.page_values_sum, Icons.Outlined.Code, 0xFF46566B),
    LOOK("settings/look", R.string.page_look, R.string.page_look_sum, Icons.Outlined.Palette, 0xFFA4452C),
    PICKER("settings/picker", R.string.page_picker, R.string.page_picker_sum, Icons.Outlined.Tune, 0xFF1E5BC6),
    CAPTURE("settings/capture", R.string.page_capture, R.string.page_capture_sum, Icons.Outlined.PhotoCamera, 0xFF0B6E79),
    LIBRARY("settings/library", R.string.page_library, R.string.page_library_sum, Icons.Outlined.Style, 0xFF8A5100),
    NAVIGATION("settings/navigation", R.string.page_navigation, R.string.page_navigation_sum, Icons.Outlined.Dashboard, 0xFF5B6B2F),
    MOTION("settings/motion", R.string.page_motion, R.string.page_motion_sum, Icons.Outlined.Animation, 0xFF9C3F5E),
    ACCESSIBILITY("settings/accessibility", R.string.page_accessibility, R.string.page_accessibility_sum, Icons.Outlined.Accessibility, 0xFF2E6B2F),
    SYSTEM("settings/system", R.string.page_system, R.string.page_system_sum, Icons.Outlined.Terminal, 0xFF6E4B7E),
    ABOUT("settings/about", R.string.page_about, R.string.page_about_sum, Icons.Outlined.Info, 0xFF5A5F66),
    ;

    companion object {
        fun of(route: String) = entries.firstOrNull { it.route == route }
    }
}

/** The four places of the bottom bar. */
enum class Tab(val id: String, val route: String, @StringRes val label: Int) {
    PICK("pick", "pick", R.string.tab_pick),
    CAPTURE("capture", "capture", R.string.tab_capture),
    LIBRARY("library", "library", R.string.tab_library),
    LAB("lab", "lab", R.string.tab_lab),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id }
    }
}

/**
 * Every setting, declared once. Pages, search, reset, the settings file and import are made
 * from these declarations; a new setting needs nothing else to show up in all of them.
 */
object S : SettingsRegistry() {

    private fun toggle(
        key: String, default: Boolean, page: Page, @StringRes group: Int, @StringRes title: Int, @StringRes summary: Int = 0, portability: Portability = Portability.PORTABLE, visibleWhen: (PrefStore.() -> Boolean)? = null,
    ) = add(Setting(key, default, Codecs.bool, page.route, group, title, summary, control = Control.Toggle, portability = portability, visibleWhen = visibleWhen))

    private fun choice(
        key: String, default: String, options: List<Pair<String, Int>>, page: Page, @StringRes group: Int, @StringRes title: Int,
        @StringRes summary: Int = 0, portability: Portability = Portability.PORTABLE, visibleWhen: (PrefStore.() -> Boolean)? = null,
    ) = add(Setting(key, default, Codecs.word(options.map { it.first }), page.route, group, title, summary, control = Control.Choice(options), portability = portability, visibleWhen = visibleWhen))

    private fun stepper(
        key: String, default: Int, values: List<Int>, page: Page, @StringRes group: Int, @StringRes title: Int,
        @StringRes summary: Int = 0, visibleWhen: (PrefStore.() -> Boolean)? = null, format: (Int) -> String,
    ) = add(Setting(key, default, Codecs.int(values.min()..values.max()), page.route, group, title, summary, control = Control.Stepper(values, format), visibleWhen = visibleWhen))

    private fun slider(
        key: String, default: Float, range: ClosedFloatingPointRange<Float>, steps: Int, page: Page, @StringRes group: Int, @StringRes title: Int,
        @StringRes summary: Int = 0, visibleWhen: (PrefStore.() -> Boolean)? = null, format: (Float) -> String,
    ) = add(Setting(key, default, Codecs.float(range), page.route, group, title, summary, control = Control.Slider(range, steps, format), visibleWhen = visibleWhen))

    private fun hidden(key: String, default: String, page: Page, portability: Portability = Portability.DEVICE) =
        add(Setting(key, default, Codecs.word(null), page.route, R.string.g_settings, R.string.app_name, control = Control.Custom, portability = portability, visibleWhen = { false }))

    /** The ids of the copy formats a person can choose as their default; matches engine Formats. */
    val formatOptions = listOf(
        "hex" to R.string.f_hex, "rgb" to R.string.f_rgb, "hsl" to R.string.f_hsl, "hwb" to R.string.f_hwb, "oklch" to R.string.f_oklch,
        "oklab" to R.string.f_oklab, "lab" to R.string.f_lab, "lch" to R.string.f_lch, "p3" to R.string.f_p3,
        "compose" to R.string.f_compose, "android" to R.string.f_android, "swiftui" to R.string.f_swiftui, "flutter" to R.string.f_flutter,
        "cmyk" to R.string.f_cmyk, "hsv" to R.string.f_hsv,
    )

    // ---- Colour values ----
    val copyFormat = choice("copy_format", "hex", formatOptions, Page.VALUES, R.string.g_copy, R.string.s_copy_format, R.string.s_copy_format_sum)
    val hexUpper = toggle("hex_upper", false, Page.VALUES, R.string.g_copy, R.string.s_hex_upper)
    val hexHash = toggle("hex_hash", true, Page.VALUES, R.string.g_copy, R.string.s_hex_hash)
    val cssLegacy = toggle("css_legacy", true, Page.VALUES, R.string.g_copy, R.string.s_css_legacy, R.string.s_css_legacy_sum)
    val precision = stepper("precision", 3, listOf(0, 1, 2, 3, 4, 5), Page.VALUES, R.string.g_copy, R.string.s_precision, R.string.s_precision_sum) { it.toString() }
    val alphaHex = choice("alpha_hex", "auto", listOf("auto" to R.string.c_alpha_auto, "always" to R.string.c_alpha_always, "never" to R.string.c_alpha_never), Page.VALUES, R.string.g_copy, R.string.s_alpha_hex)
    val formatsShown = add(Setting(
        "formats_shown", listOf("hex", "rgb", "hsl", "oklch", "lab", "p3", "compose", "android"), Codecs.words(formatOptions.map { it.first }),
        Page.VALUES.route, R.string.g_detail, R.string.s_formats_shown, R.string.s_formats_shown_sum,
        control = Control.Multi(formatOptions),
    ))
    /** Glyphs for the options of a several-choice setting that have a fitting one, by setting key. */
    val optionIcons: Map<String, Map<String, ImageVector>> by lazy {
        val formats = mapOf(
            "hex" to Icons.Outlined.Tag, "rgb" to Icons.Outlined.Tune, "oklch" to Icons.Outlined.Visibility, "oklab" to Icons.Outlined.Visibility,
            "lab" to Icons.Outlined.Science, "lch" to Icons.Outlined.Science, "p3" to Icons.Outlined.Tv, "compose" to BrandIcons.Compose,
            "android" to BrandIcons.Android, "swiftui" to BrandIcons.Swift, "flutter" to BrandIcons.Flutter,
            "cmyk" to Icons.Outlined.WaterDrop, "hsl" to Icons.Outlined.Gradient, "hsv" to Icons.Outlined.LightMode,
            "hwb" to Icons.Outlined.Contrast, "hct" to Icons.Outlined.AutoAwesome,
        )
        mapOf("formats_shown" to formats, "slider_spaces" to formats + ("srgb" to Icons.Outlined.Tune))
    }
    /** Several-choice settings that may be left with nothing picked; the rest keep at least one. */
    val mayBeEmpty: Set<String> = setOf("slider_spaces")
    val customFormat = add(Setting("custom_format", "", Codecs.word(null), Page.VALUES.route, R.string.g_detail, R.string.s_custom_format, R.string.s_custom_format_sum, control = Control.Custom))
    val names = choice("names", "full", listOf("full" to R.string.c_names_full, "best" to R.string.c_names_best, "short" to R.string.c_names_short, "css" to R.string.c_names_css, "off" to R.string.c_off), Page.VALUES, R.string.g_names, R.string.s_names, R.string.s_names_sum)
    val cssSpaced = toggle("css_spaced", false, Page.VALUES, R.string.g_names, R.string.s_css_spaced, R.string.s_css_spaced_sum, visibleWhen = { this[names] == "css" })

    // ---- Look ----
    val themeMode = choice("theme_mode", "SYSTEM", listOf("SYSTEM" to R.string.c_system, "LIGHT" to R.string.c_light, "DARK" to R.string.c_dark, "AMOLED" to R.string.c_amoled), Page.LOOK, R.string.g_theme, R.string.s_theme_mode)
    val look = choice(
        "look", "ACTIVE",
        listOf("ACTIVE" to R.string.c_look_active, "GRAPHITE" to R.string.c_look_graphite, "WALLPAPER" to R.string.c_look_wallpaper, "ACCENT" to R.string.c_look_accent),
        Page.LOOK, R.string.g_theme, R.string.s_look, R.string.s_look_sum,
    )
    val strength = choice("look_strength", "ACCENT", listOf("ACCENT" to R.string.c_strength_accent, "FULL" to R.string.c_strength_full), Page.LOOK, R.string.g_theme, R.string.s_strength, R.string.s_strength_sum, visibleWhen = { this[look] == "ACTIVE" || this[look] == "ACCENT" })
    val accent = choice(
        "accent", "terracotta",
        listOf("terracotta" to R.string.c_terracotta, "cobalt" to R.string.c_cobalt, "teal" to R.string.c_teal, "green" to R.string.c_green, "amber" to R.string.c_amber, "rose" to R.string.c_rose, "slate" to R.string.c_slate),
        Page.LOOK, R.string.g_theme, R.string.s_accent, R.string.s_accent_sum, visibleWhen = { this[look] != "GRAPHITE" },
    )
    val lookVariant = choice(
        "look_variant", "TONAL_SPOT",
        listOf("TONAL_SPOT" to R.string.v_tonal_spot, "VIBRANT" to R.string.v_vibrant, "EXPRESSIVE" to R.string.v_expressive, "FIDELITY" to R.string.v_fidelity, "CONTENT" to R.string.v_content, "NEUTRAL" to R.string.v_neutral),
        Page.LOOK, R.string.g_theme, R.string.s_look_variant, visibleWhen = { this[look] == "ACTIVE" || this[look] == "ACCENT" },
    )
    /** Found by tapping the version seven times: the app's own colours drift slowly round the hue wheel. */
    val prismFound = toggle("prism_found", false, Page.LOOK, R.string.g_theme, R.string.s_prism, portability = Portability.DEVICE, visibleWhen = { false })
    val prism = toggle("prism", false, Page.LOOK, R.string.g_theme, R.string.s_prism, R.string.s_prism_sum, portability = Portability.DEVICE, visibleWhen = { this[prismFound] })
    val lookFollow = toggle("look_follow", true, Page.LOOK, R.string.g_theme, R.string.s_look_follow, R.string.s_look_follow_sum, visibleWhen = { this[look] == "ACTIVE" })
    val wideGamut = choice("wide_gamut", "auto", listOf("auto" to R.string.c_gamut_auto, "off" to R.string.c_gamut_off), Page.LOOK, R.string.g_screen, R.string.s_wide_gamut, R.string.s_wide_gamut_sum, portability = Portability.DEVICE)
    val fontScale = slider("font_scale", 100f, 80f..160f, 15, Page.LOOK, R.string.g_text, R.string.s_font_scale, R.string.s_font_scale_sum) { "${it.toInt()}%" }
    val corner = stepper("corner", 16, listOf(0, 4, 8, 12, 16, 20, 24, 28), Page.LOOK, R.string.g_text, R.string.s_corner) { "$it dp" }

    // ---- Picker ----
    val model = choice(
        "picker_model", "wheel",
        listOf(
            "wheel" to R.string.p_wheel, "hsv" to R.string.p_square, "spectrum" to R.string.p_spectrum, "grid" to R.string.p_grid,
            "rgb" to R.string.p_rgb, "hsl" to R.string.p_hsl, "okhsv" to R.string.p_okhsv, "okhsl" to R.string.pk2_okhsl, "oklch" to R.string.p_oklch,
            "hue-chroma" to R.string.p_hue_chroma, "hue-lightness" to R.string.p_hue_lightness, "lch" to R.string.p_lch,
            "hct" to R.string.p_hct,
        ),
        Page.PICKER, R.string.g_plane, R.string.s_model, R.string.s_model_sum,
    )
    val hueGraphs = toggle("hue_graphs", false, Page.PICKER, R.string.g_plane, R.string.s_hue_graphs, R.string.s_hue_graphs_sum)
    val sliders = add(Setting(
        "slider_spaces", emptyList(), Codecs.words(listOf("oklch", "oklab", "srgb", "hsl", "hsv", "hwb", "lab", "lch", "hct", "p3")),
        Page.PICKER.route, R.string.g_sliders, R.string.s_slider_spaces, R.string.s_slider_spaces_sum,
        control = Control.Multi(listOf("oklch" to R.string.m_oklch, "oklab" to R.string.f_oklab, "srgb" to R.string.f_rgb, "hsl" to R.string.m_hsl, "hsv" to R.string.m_hsv, "hwb" to R.string.f_hwb, "lab" to R.string.f_lab, "lch" to R.string.m_lch, "hct" to R.string.m_hct, "p3" to R.string.f_p3)),
    ))
    val showAlpha = toggle("show_alpha", false, Page.PICKER, R.string.g_sliders, R.string.s_show_alpha, R.string.s_show_alpha_sum)
    val fineDrag = toggle("fine_drag", false, Page.PICKER, R.string.g_sliders, R.string.s_fine_drag, R.string.s_fine_drag_sum)
    val sumKeys = toggle("sum_keys", false, Page.PICKER, R.string.g_sliders, R.string.s_sum_keys, R.string.s_sum_keys_sum)
    val detents = toggle("hue_detents", true, Page.PICKER, R.string.g_hue, R.string.s_detents, R.string.s_detents_sum)
    val detentStep = stepper("detent_step", 30, listOf(10, 15, 30, 45, 60, 90), Page.PICKER, R.string.g_hue, R.string.s_detent_step, visibleWhen = { this[detents] }) { "$it°" }
    val detentPalette = toggle("detent_palette", true, Page.PICKER, R.string.g_hue, R.string.s_detent_palette, R.string.s_detent_palette_sum, visibleWhen = { this[detents] })
    val fence = toggle("gamut_fence", true, Page.PICKER, R.string.g_gamut, R.string.s_fence, R.string.s_fence_sum)
    val fenceP3 = toggle("fence_p3", true, Page.PICKER, R.string.g_gamut, R.string.s_fence_p3, R.string.s_fence_p3_sum, visibleWhen = { this[fence] })
    val contrastBg = choice(
        "contrast_bg", "both", listOf("both" to R.string.c_bg_both, "white" to R.string.c_bg_white, "black" to R.string.c_bg_black, "surface" to R.string.c_bg_surface),
        Page.PICKER, R.string.g_readout, R.string.s_contrast_bg,
    )
    val pickContrast = choice(
        "pick_contrast", "compact", listOf("compact" to R.string.c_contrast_compact, "cards" to R.string.c_contrast_cards, "off" to R.string.c_off),
        Page.PICKER, R.string.g_readout, R.string.s_pick_contrast, R.string.s_pick_contrast_sum,
    )
    val contrastMethod = choice("contrast_method", "wcag", listOf("wcag" to R.string.c_wcag, "apca" to R.string.c_apca, "both" to R.string.c_both), Page.PICKER, R.string.g_readout, R.string.s_contrast_method, R.string.s_contrast_method_sum)

    // ---- Capture ----
    val sampleSize = stepper("sample_size", 5, listOf(1, 3, 5, 9, 15, 25), Page.CAPTURE, R.string.g_sampling, R.string.s_sample_size, R.string.s_sample_size_sum) { "$it × $it px" }
    val averaging = stepper("averaging", 8, listOf(1, 2, 4, 8, 12, 16), Page.CAPTURE, R.string.g_camera, R.string.s_averaging, R.string.s_averaging_sum) { if (it == 1) "Off" else "$it frames" }
    val lockOnWhite = toggle("lock_on_white", true, Page.CAPTURE, R.string.g_camera, R.string.s_lock_on_white, R.string.s_lock_on_white_sum)
    val cameraSample = toggle("camera_sample", false, Page.CAPTURE, R.string.g_camera, R.string.s_camera_sample, R.string.s_camera_sample_sum)
    val torch = toggle("torch_default", false, Page.CAPTURE, R.string.g_camera, R.string.s_torch, portability = Portability.DEVICE)
    val photoCount = stepper("photo_count", 6, (1..8).toList(), Page.CAPTURE, R.string.g_photo, R.string.s_photo_count) { it.toString() }
    val keepPhotos = toggle("keep_photos", true, Page.CAPTURE, R.string.g_photo, R.string.s_keep_photos, R.string.s_keep_photos_sum)
    val historyFromCapture = toggle("history_capture", true, Page.CAPTURE, R.string.g_history, R.string.s_history_capture)
    /** How a pick from the screen that waits for the person is taken; "ask" puts the question each time. */
    val screenTrigger = choice(
        // Renamed from screen_trigger, which the first test build filled in from the question.
        "screen_pick_way", "ask",
        listOf("ask" to R.string.c_trigger_ask, "button" to R.string.c_trigger_button, "notification" to R.string.c_trigger_notification),
        Page.CAPTURE, R.string.g_screen, R.string.s_screen_trigger, R.string.s_screen_trigger_sum, portability = Portability.DEVICE,
    )

    // ---- Library ----
    val sort = choice(
        "library_sort", "manual",
        listOf("manual" to R.string.c_sort_manual, "hue" to R.string.c_sort_hue, "lightness" to R.string.c_sort_lightness, "chroma" to R.string.c_sort_chroma, "name" to R.string.c_sort_name, "recent" to R.string.c_sort_recent),
        Page.LIBRARY, R.string.g_order, R.string.s_sort,
    )
    val historyLimit = stepper("history_limit", 1000, listOf(100, 500, 1000, 5000, 20000), Page.LIBRARY, R.string.g_history, R.string.s_history_limit) { it.toString() }
    val historyCoalesce = toggle("history_coalesce", true, Page.LIBRARY, R.string.g_history, R.string.s_history_coalesce, R.string.s_history_coalesce_sum)
    val undoSeconds = stepper("undo_seconds", 8, listOf(4, 8, 15, 30, 60), Page.LIBRARY, R.string.g_safety, R.string.s_undo_seconds) { "$it s" }
    val confirmDelete = toggle("confirm_delete", false, Page.LIBRARY, R.string.g_safety, R.string.s_confirm_delete)
    /** Off until asked for: see system/ChromaBackupAgent. This phone's choice, so a settings file never turns it on. */
    val androidBackup = toggle("android_backup", false, Page.LIBRARY, R.string.g_backup, R.string.s_android_backup, R.string.s_android_backup_sum, portability = Portability.DEVICE)
    val pasteChip = toggle("paste_chip", true, Page.LIBRARY, R.string.g_clipboard, R.string.s_paste_chip, R.string.s_paste_chip_sum)
    val readClipboard = toggle("read_clipboard", false, Page.LIBRARY, R.string.g_clipboard, R.string.s_read_clipboard, R.string.s_read_clipboard_sum, portability = Portability.DEVICE)

    // ---- Navigation ----
    val tabs = add(Setting(
        "tabs", Tab.entries.map { it.id }, Codecs.words(Tab.entries.map { it.id }),
        Page.NAVIGATION.route, R.string.g_bar, R.string.s_tabs, R.string.s_tabs_sum, control = Control.Multi(Tab.entries.map { it.id to it.label }),
    ))
    val startTab = choice("start_tab", "pick", Tab.entries.map { it.id to it.label }, Page.NAVIGATION, R.string.g_bar, R.string.s_start_tab, visibleWhen = { this[tabs].size > 1 })
    val navStyle = choice("nav_style", "bar", listOf("bar" to R.string.c_nav_bar, "menu" to R.string.c_nav_menu), Page.NAVIGATION, R.string.g_bar, R.string.s_nav_style, R.string.s_nav_style_sum)
    val barLabels = choice("bar_labels", "always", listOf("always" to R.string.c_labels_always, "selected" to R.string.c_labels_selected, "never" to R.string.c_labels_never), Page.NAVIGATION, R.string.g_bar, R.string.s_bar_labels, visibleWhen = { this[navStyle] == "bar" })
    val tray = toggle("tray", true, Page.NAVIGATION, R.string.g_tray, R.string.s_tray, R.string.s_tray_sum)
    val guides = toggle("guides", true, Page.NAVIGATION, R.string.g_help, R.string.s_guides, R.string.s_guides_sum)
    val shake = toggle("shake", true, Page.NAVIGATION, R.string.g_gestures, R.string.s_shake, R.string.s_shake_sum)

    // ---- Motion ----
    val motionLevel = choice("motion_level", "STANDARD", listOf("OFF" to R.string.c_off, "REDUCED" to R.string.c_reduced, "STANDARD" to R.string.c_standard, "EXPRESSIVE" to R.string.c_expressive), Page.MOTION, R.string.g_motion, R.string.s_motion_level)
    val motionSpeed = slider("motion_speed", 1f, 0.5f..2f, 5, Page.MOTION, R.string.g_motion, R.string.s_motion_speed, visibleWhen = { this[motionLevel] != "OFF" }) { "%.2g×".format(it) }
    /** Titles and swatches flying from where they were tapped into what they open; with motion reduced, nothing flies. */
    val flights = toggle("flights", true, Page.MOTION, R.string.g_motion, R.string.s_flights, R.string.s_flights_sum, visibleWhen = { this[motionLevel] != "OFF" && this[motionLevel] != "REDUCED" })
    val haptics = toggle("haptics", true, Page.MOTION, R.string.g_haptics, R.string.s_haptics)
    val hapticDetents = toggle("haptic_detents", true, Page.MOTION, R.string.g_haptics, R.string.s_haptic_detents, visibleWhen = { this[haptics] })
    val hapticDrag = toggle("haptic_drag", true, Page.MOTION, R.string.g_haptics, R.string.s_haptic_drag, visibleWhen = { this[haptics] })
    val hapticConfirm = toggle("haptic_confirm", true, Page.MOTION, R.string.g_haptics, R.string.s_haptic_confirm, visibleWhen = { this[haptics] })
    val hapticStrength = slider("haptic_strength", 0.7f, 0.2f..1f, 7, Page.MOTION, R.string.g_haptics, R.string.s_haptic_strength, visibleWhen = { this[haptics] }) { "${(it * 100).toInt()}%" }

    // ---- Accessibility ----
    val describe = choice("describe", "plain", listOf("plain" to R.string.c_describe_plain, "name" to R.string.c_describe_name, "value" to R.string.c_describe_value), Page.ACCESSIBILITY, R.string.g_seeing, R.string.s_describe, R.string.s_describe_sum)
    val simpleNames = toggle("simple_names", false, Page.ACCESSIBILITY, R.string.g_seeing, R.string.s_simple_names, R.string.s_simple_names_sum)
    val bigLoupe = toggle("big_loupe", false, Page.ACCESSIBILITY, R.string.g_seeing, R.string.s_big_loupe)
    val vision = choice(
        "vision_default", "none",
        listOf("none" to R.string.c_vision_none, "protan" to R.string.c_vision_protan, "deutan" to R.string.c_vision_deutan, "tritan" to R.string.c_vision_tritan, "achroma" to R.string.c_vision_achroma),
        Page.ACCESSIBILITY, R.string.g_vision, R.string.s_vision, R.string.s_vision_sum,
    )

    // ---- System (Shizuku and root) ----
    /** Never carried in by a settings file: root is this person's own decision on this phone. */
    val root = toggle("use_root", false, Page.SYSTEM, R.string.g_access, R.string.s_root, R.string.s_root_sum, portability = Portability.PROTECTED)
    val shellScreen = toggle("shell_screen", true, Page.SYSTEM, R.string.g_system_screen, R.string.s_shell_screen, R.string.s_shell_screen_sum, portability = Portability.DEVICE)
    /** What WM Keyboard may ask for; see bridge/KeyboardProvider. This phone's choice, so a settings file never turns it on. */
    val keyboardLink = toggle("keyboard_link", true, Page.SYSTEM, R.string.g_other_apps, R.string.s_keyboard_link, R.string.s_keyboard_link_sum, portability = Portability.DEVICE)

    // ---- About ----
    /** Done once: the first run was walked or skipped. */
    val onboarded = add(Setting("onboarded", false, Codecs.bool, Page.ABOUT.route, R.string.g_settings, R.string.app_name, control = Control.Custom, portability = Portability.DEVICE, visibleWhen = { false }))
    val lastTab = hidden("last_tab", "pick", Page.NAVIGATION)
    /** The Generator's rule, as last chosen there; "any" lets each roll choose. */
    val genRule = hidden("gen_rule", "monochromatic", Page.NAVIGATION)
}
