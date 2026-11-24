package com.wasimaster.wmchroma.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.shownFormats
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * WM Keyboard's way in: `call()` only, and only from the real keyboard, checked by its signing
 * certificate on every call. While the person has the link off under Settings, System, every
 * answer is [ChromaWire.OFF]. See [ChromaWire] for the methods. Never throws: a failure is a state.
 */
class KeyboardProvider : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val context = context ?: return error(ChromaWire.FAILED)
        if (!SuiteTrust.callerIs(context, ChromaWire.KEYBOARD_PACKAGE)) return error(ChromaWire.UNTRUSTED)
        val prefs = Wiring.prefs(context)
        if (!prefs[S.keyboardLink]) return reply(ChromaWire.OFF)
        return runCatching {
            when (method) {
                ChromaWire.STATUS -> reply(ChromaWire.OK)
                ChromaWire.DESCRIBE -> describe(context, prefs, extras?.getString(ChromaWire.TEXT).orEmpty())
                ChromaWire.PALETTES -> palettes(context, prefs)
                ChromaWire.TAKE_PICK -> takePick(context, prefs, extras?.getString(ChromaWire.TOKEN).orEmpty())
                else -> error(ChromaWire.UNKNOWN_CALL)
            }
        }.getOrElse { error(ChromaWire.FAILED) }
    }

    private fun describe(context: Context, prefs: PrefStore, text: String): Bundle {
        if (text.length > ChromaWire.MAX_TEXT) return error(ChromaWire.NOT_A_COLOUR)
        val c = Parse.colour(text) ?: return error(ChromaWire.NOT_A_COLOUR)
        return reply(ChromaWire.OK).apply { putString(ChromaWire.VALUES, described(context, prefs, c).toString()) }
    }

    private fun takePick(context: Context, prefs: PrefStore, token: String): Bundle = when (val t = KeyboardPicks.take(context, token)) {
        is KeyboardPicks.Taken.Picked -> reply(ChromaWire.OK).apply { putString(ChromaWire.VALUES, described(context, prefs, t.colour).toString()) }
        KeyboardPicks.Taken.Waiting -> reply(ChromaWire.WAITING)
        KeyboardPicks.Taken.None -> error(ChromaWire.NO_PICK)
    }

    /** A colour as the detail sheet shows it: its name, its copy text, then every format shown there. */
    private fun described(context: Context, prefs: PrefStore, c: Colour): JsonObject {
        val names = names(context, prefs)
        val options = formatOptions(prefs)
        val first = copyFormat(prefs)
        val formats = (listOf(first) + shownFormats(prefs, names ?: Names.Empty)).distinctBy { it.id }
        return buildJsonObject {
            colour(c, names, prefs)
            putJsonArray("formats") {
                formats.map { it to it.write(c, options) }.distinctBy { it.second }.forEach { (f, text) ->
                    addJsonObject {
                        put("id", f.id)
                        put("label", f.label)
                        put("text", text)
                    }
                }
            }
        }
    }

    private fun palettes(context: Context, prefs: PrefStore): Bundle {
        val store: ChromaStore = Wiring.store(context)
        val names = names(context, prefs)
        val recent = store.history(RECENT * 4).map { it.colour }.distinctBy { it.toArgb() }.take(RECENT)
        val values = buildJsonObject {
            put("recent", buildJsonArray { recent.forEach { c -> addJsonObject { colour(c, names, prefs) } } })
            put("tray", buildJsonArray { store.swatches(store.trayId).take(SWATCHES).forEach { s -> addJsonObject { colour(s.colour, names, prefs, s.name) } } })
            putJsonArray("palettes") {
                store.palettes().take(PALETTES).forEach { p ->
                    addJsonObject {
                        put("id", p.id)
                        put("name", p.name)
                        put("pinned", p.pinned)
                        putJsonArray("swatches") {
                            p.swatches.take(SWATCHES).forEach { s -> addJsonObject { colour(s.colour, names, prefs, s.name) } }
                        }
                    }
                }
            }
        }
        return reply(ChromaWire.OK).apply { putString(ChromaWire.VALUES, values.toString()) }
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.colour(c: Colour, names: Names?, prefs: PrefStore, own: String = "") {
        put("argb", c.toArgb())
        // A swatch's own name first; otherwise the nearest one, for the colour as it shows.
        put("name", own.ifBlank { names?.nearest(Colour.fromArgb(c.toArgb()))?.firstOrNull()?.name.orEmpty() })
        put("text", copyFormat(prefs).write(c, formatOptions(prefs)))
    }

    /** The name list in force, read from the APK the first time; null when names are off. */
    private fun names(context: Context, prefs: PrefStore): Names? = when (prefs[S.names]) {
        "off" -> null
        "css" -> Wiring.cssNames
        else -> {
            Wiring.loadNames(context)
            Wiring.names.value
        }
    }

    private fun reply(state: String) = Bundle().apply {
        putString(ChromaWire.STATE, state)
        putInt(ChromaWire.V, ChromaWire.VERSION)
    }

    private fun error(code: String) = reply(ChromaWire.ERROR).apply { putString(ChromaWire.CODE, code) }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    private companion object {
        const val RECENT = 16
        const val PALETTES = 60
        const val SWATCHES = 48
    }
}
