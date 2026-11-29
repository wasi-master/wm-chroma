package com.wasimaster.wmchroma.compat

import androidx.compose.runtime.staticCompositionLocalOf
import com.wasimaster.wmchroma.res.Strings

// Stand-ins for the few Android calls the phone's screens share, under the same names, so a
// screen copied by tools/port_ui.py needs only its imports changed.

/** What screens ask an Android Context for: text. Everything else goes through the app's host. */
class Context {
    val applicationContext: Context get() = this
    val resources = Resources()

    fun getString(id: Int): String = Strings.get(id)
    fun getString(id: Int, vararg args: Any?): String = Strings.get(id, *args)
}

class Resources {
    fun getQuantityString(id: Int, count: Int): String = Strings.plural(id, count)
    fun getQuantityString(id: Int, count: Int, vararg args: Any?): String = Strings.plural(id, count, *args)
}

private val context = Context()

val LocalContext = staticCompositionLocalOf { context }
