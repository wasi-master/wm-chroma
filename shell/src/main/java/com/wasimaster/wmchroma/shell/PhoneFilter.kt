package com.wasimaster.wmchroma.shell

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A colour-vision simulation over the whole phone, through Android's own display daltonizer:
 * the one developer options calls "Simulate colour space". The values 1, 2 and 3 simulate
 * protanomaly, deuteranomaly and tritanomaly (11 to 13 are the accessibility correction modes),
 * and 0 turns the screen grey. It is a secure setting, so the shell may change it on any recent
 * Android, where the display's own colour matrix is closed to it; it lasts through a restart, and
 * the person can always turn it off from developer options too.
 */
object PhoneFilter {

    private const val ENABLED = "accessibility_display_daltonizer_enabled"
    private const val MODE = "accessibility_display_daltonizer"
    private const val BACKUP = "phone_filter_before"

    /** The app's colour-vision kind ids and the daltonizer's simulation values. */
    private val MODES = mapOf("achroma" to 0, "protan" to 1, "deutan" to 2, "tritan" to 3)

    private val _showing = MutableStateFlow<String?>(null)

    /** The kind showing on the phone, as last read or set here; see [current]. */
    val showing: StateFlow<String?> = _showing.asStateFlow()

    fun modeOf(kind: String): Int? = MODES[kind]

    fun kindOf(enabled: String?, mode: String?): String? {
        if (enabled?.trim() != "1") return null
        val m = mode?.trim()?.toIntOrNull() ?: return null
        return MODES.entries.firstOrNull { it.value == m }?.key
    }

    /** The kind showing on the phone now, or null when no simulation is (a correction mode is not one). */
    suspend fun current(context: Context): String? =
        kindOf(SecureSettings.get(context, ENABLED), SecureSettings.get(context, MODE)).also { _showing.value = it }

    /** Shows [kind] over the whole phone; true when it took. */
    suspend fun set(context: Context, kind: String): Boolean {
        val mode = modeOf(kind) ?: return off(context)
        val prefs = SystemColours.backups(context)
        if (!prefs.contains(BACKUP)) {
            // The person's own setting (a correction mode, maybe) comes back when this is turned off.
            val before = "${SecureSettings.get(context, ENABLED) ?: ""}|${SecureSettings.get(context, MODE) ?: ""}"
            prefs.edit().putString(BACKUP, before).apply()
        }
        val ok = SecureSettings.put(context, MODE, mode.toString()) && SecureSettings.put(context, ENABLED, "1")
        current(context)
        return ok
    }

    /** Takes the simulation off, putting back whatever was set before WM Chroma turned it on. */
    suspend fun off(context: Context): Boolean {
        val prefs = SystemColours.backups(context)
        val before = prefs.getString(BACKUP, null)
            // Turned on somewhere else: switch it off and leave the chosen mode alone.
            ?: return SecureSettings.put(context, ENABLED, "0").also { current(context) }
        val (enabled, mode) = before.split('|', limit = 2).let { it[0].ifEmpty { null } to it.getOrNull(1)?.ifEmpty { null } }
        // A backup that was itself one of our simulations (left by a crash) is not put back.
        val restoreOwn = kindOf(enabled, mode) == null
        val ok = SecureSettings.put(context, ENABLED, if (restoreOwn) enabled ?: "0" else "0") &&
            SecureSettings.put(context, MODE, if (restoreOwn) mode else null)
        if (ok) prefs.edit().remove(BACKUP).apply()
        current(context)
        return ok
    }
}
