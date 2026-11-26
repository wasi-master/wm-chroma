package com.wasimaster.wmchroma.bridge

import android.content.Intent
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.parse.Parse
import java.util.Locale

/**
 * WM Chroma as the colour picker of any other app. The app starts [ACTION_PICK_COLOR] for a
 * result; the person picks a colour, and the app gets it back, or RESULT_CANCELED.
 *
 * What the app may send:
 * - [EXTRA_COLOR], an ARGB int, or [EXTRA_COLOR_TEXT], any colour WM Chroma reads (hex, rgb(),
 *   hsl(), oklch(), a CSS name), to start from. Without either, the picker starts on the colour
 *   in Pick.
 * - [EXTRA_ALPHA] true to let the person choose opacity too. Without it the colour comes back opaque.
 * - [Intent.EXTRA_TITLE], what the colour is for ("Text colour"), shown as the screen's title.
 *
 * What comes back with RESULT_OK:
 * - [EXTRA_COLOR], the colour as an ARGB int, mapped into sRGB.
 * - [EXTRA_HEX], "#rrggbb", or "#rrggbbaa" when opacity was asked for and is below 100%.
 * - [EXTRA_OKLCH], the colour as CSS oklch(), which keeps a colour wider than sRGB whole.
 * - [EXTRA_NAME], the nearest colour name, when names are on in settings.
 *
 * The OpenIntents colour picker's [OI_ACTION_PICK_COLOR] is answered the same way, reading and
 * writing [OI_EXTRA_COLOR] as well, so apps written for that picker work unchanged.
 */
object PickContract {
    const val ACTION_PICK_COLOR = "com.wasimaster.wmchroma.action.PICK_COLOR"
    const val EXTRA_COLOR = "com.wasimaster.wmchroma.extra.COLOR"
    const val EXTRA_COLOR_TEXT = "com.wasimaster.wmchroma.extra.COLOR_TEXT"
    const val EXTRA_ALPHA = "com.wasimaster.wmchroma.extra.ALPHA"
    const val EXTRA_HEX = "com.wasimaster.wmchroma.extra.HEX"
    const val EXTRA_OKLCH = "com.wasimaster.wmchroma.extra.OKLCH"
    const val EXTRA_NAME = "com.wasimaster.wmchroma.extra.NAME"

    const val OI_ACTION_PICK_COLOR = "org.openintents.action.PICK_COLOR"
    const val OI_EXTRA_COLOR = "org.openintents.extra.COLOR"

    /** What the calling app asked for. [initial] is null when it sent no colour. */
    data class Request(val initial: Colour?, val alpha: Boolean, val title: String?)

    /** Reads a request; anything unreadable is left out rather than refused. */
    fun request(intent: Intent?): Request {
        if (intent == null) return Request(null, false, null)
        val alpha = runCatching { intent.getBooleanExtra(EXTRA_ALPHA, false) }.getOrDefault(false)
        val text = runCatching { intent.getStringExtra(EXTRA_COLOR_TEXT) }.getOrNull()
        val start = text?.take(200)?.let { Parse.colour(it) }
            ?: intOf(intent, EXTRA_COLOR)?.let { Colour.fromArgb(it) }
            ?: intOf(intent, OI_EXTRA_COLOR)?.let { Colour.fromArgb(it) }
        val title = runCatching { intent.getCharSequenceExtra(Intent.EXTRA_TITLE)?.toString() }.getOrNull()
            ?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
        return Request(start?.let { if (alpha) it else it.copy(alpha = 1.0) }, alpha, title)
    }

    /** An int extra; a long is taken too, since some apps keep colours in one. */
    @Suppress("DEPRECATION")
    private fun intOf(intent: Intent, key: String): Int? = runCatching {
        when (val v = intent.extras?.get(key)) {
            is Int -> v
            is Long -> v.toInt()
            else -> null
        }
    }.getOrNull()

    /** The reply for [c]: every form at once, so the calling app takes whichever it reads. */
    fun result(c: Colour, alpha: Boolean, name: String?): Intent {
        val colour = if (alpha) c else c.copy(alpha = 1.0)
        val argb = colour.toArgb()
        return Intent().apply {
            putExtra(EXTRA_COLOR, argb)
            putExtra(OI_EXTRA_COLOR, argb)
            putExtra(EXTRA_HEX, hex(argb, alpha))
            putExtra(EXTRA_OKLCH, Formats.Oklch.write(colour))
            if (!name.isNullOrBlank()) putExtra(EXTRA_NAME, name)
        }
    }

    /** "#rrggbb", with the opacity byte after it when [alpha] is allowed and the colour is see-through. */
    fun hex(argb: Int, alpha: Boolean): String {
        val a = argb ushr 24
        val rgb = "#%06x".format(Locale.ROOT, argb and 0xFFFFFF)
        return if (alpha && a < 255) rgb + "%02x".format(Locale.ROOT, a) else rgb
    }
}
