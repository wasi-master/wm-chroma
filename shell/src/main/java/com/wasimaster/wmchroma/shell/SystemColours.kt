package com.wasimaster.wmchroma.shell

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * The phone's own Material You colours (Android 12 and later), which every app with dynamic
 * colour, the quick settings and the launcher wear. Android keeps the choice as JSON in the
 * secure setting [KEY]; the wallpaper picker writes it when someone picks a "basic colour", and
 * System UI rebuilds every palette when it changes. Writing it with any seed and style is what
 * this does. Keys this does not know (OEMs add their own) are kept as they were.
 */
object SystemColours {

    const val KEY = "theme_customization_overlay_packages"
    private const val SOURCE = "android.theme.customization.color_source"
    private const val STYLE = "android.theme.customization.theme_style"
    private const val PALETTE = "android.theme.customization.system_palette"
    private const val ACCENT = "android.theme.customization.accent_color"
    private const val INDEX = "android.theme.customization.color_index"
    private const val BOTH = "android.theme.customization.color_both"
    private const val STAMP = "_applied_timestamp"

    private const val BACKUP = "system_colours_before"

    val supported: Boolean get() = Build.VERSION.SDK_INT >= 31

    /**
     * System UI's name for a scheme style. Its enum has no Fidelity (Content is the nearest:
     * both keep the seed's own chroma) and calls Neutral "Spritz"; Monochromatic came in
     * Android 13. Before Android 13 only Tonal spot is drawn; other names are ignored there.
     */
    fun styleName(variant: String, sdk: Int = Build.VERSION.SDK_INT): String = when (variant) {
        "TONAL_SPOT", "VIBRANT", "EXPRESSIVE", "RAINBOW", "FRUIT_SALAD", "CONTENT" -> variant
        "FIDELITY" -> "CONTENT"
        "NEUTRAL" -> "SPRITZ"
        "MONOCHROME" -> if (sdk >= 33) "MONOCHROMATIC" else "SPRITZ"
        else -> "TONAL_SPOT"
    }

    /** What the phone's colours are now made from. */
    data class Current(val seed: Int?, val style: String?, val fromWallpaper: Boolean)

    fun read(json: String?): Current {
        val o = parse(json) ?: return Current(null, null, true)
        fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
        val seed = s(PALETTE)?.let { hex -> runCatching { hex.removePrefix("#").toLong(16).toInt() }.getOrNull() }
        val source = s(SOURCE)
        return Current(seed?.let { it or (0xFF shl 24) }, s(STYLE), source == null || source.contains("wallpaper"))
    }

    /** [old] with the seed and style set to [argb] and [style], as the wallpaper picker writes a basic colour. */
    fun compose(old: String?, argb: Int, style: String, now: Long): String {
        val hex = "%08X".format(argb or (0xFF shl 24))
        val o = LinkedHashMap(parse(old) ?: emptyMap())
        o.remove(INDEX)
        o[SOURCE] = JsonPrimitive("preset")
        o[STYLE] = JsonPrimitive(style)
        o[PALETTE] = JsonPrimitive(hex)
        o[ACCENT] = JsonPrimitive(hex)
        o[BOTH] = JsonPrimitive("1")
        o[STAMP] = JsonPrimitive(now)
        return JsonObject(o).toString()
    }

    /**
     * What to write to go back: [backup] as it was (with a new stamp, or System UI may not
     * notice), or, with no backup, [current] handed back to the wallpaper.
     */
    fun restored(current: String?, backup: String?, now: Long): String {
        val base = parse(backup) ?: parse(current)?.let { o ->
            LinkedHashMap(o).apply {
                remove(PALETTE); remove(ACCENT); remove(BOTH); remove(INDEX)
                this[SOURCE] = JsonPrimitive("home_wallpaper")
            }
        } ?: mapOf(SOURCE to JsonPrimitive("home_wallpaper"))
        return JsonObject(LinkedHashMap(base).apply { this[STAMP] = JsonPrimitive(now) }).toString()
    }

    private fun parse(json: String?): Map<String, kotlinx.serialization.json.JsonElement>? =
        json?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }

    // ---- On the phone ----

    suspend fun current(context: Context): Current = read(SecureSettings.get(context, KEY))

    /** Sets the phone's colours from [argb] in [variant] (one of the app's style names). True when it took. */
    suspend fun apply(context: Context, argb: Int, variant: String): Boolean {
        val old = SecureSettings.get(context, KEY)
        val prefs = backups(context)
        // Keep what the person had before WM Chroma first changed it, so Restore goes all the way back.
        if (!prefs.contains(BACKUP)) prefs.edit().putString(BACKUP, old ?: "").apply()
        return SecureSettings.put(context, KEY, compose(old, argb, styleName(variant), System.currentTimeMillis()))
            .also { if (it) _changed.value = true }
    }

    private val _changed = MutableStateFlow<Boolean?>(null)

    /**
     * Whether WM Chroma has changed the phone's colours and not yet put them back, shared by
     * every screen with a Restore button so one restoring clears them all.
     */
    fun changed(context: Context): StateFlow<Boolean?> {
        if (_changed.value == null) _changed.value = backups(context).contains(BACKUP)
        return _changed.asStateFlow()
    }

    /** Puts the phone's colours back as they were before WM Chroma first changed them. */
    suspend fun restore(context: Context): Boolean {
        val prefs = backups(context)
        val backup = prefs.getString(BACKUP, null)?.takeIf { it.isNotEmpty() }
        val ok = SecureSettings.put(context, KEY, restored(SecureSettings.get(context, KEY), backup, System.currentTimeMillis()))
        if (ok) {
            prefs.edit().remove(BACKUP).apply()
            _changed.value = false
        }
        return ok
    }

    internal fun backups(context: Context) = context.getSharedPreferences("shell_backups", Context.MODE_PRIVATE)
}
