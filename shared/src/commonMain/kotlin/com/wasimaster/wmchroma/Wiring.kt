package com.wasimaster.wmchroma

import com.wasimaster.wmchroma.compat.Uri
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.res.Strings
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.state.Session
import com.wasimaster.wmchroma.system.PrinterProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Something outside the screens (a link, a file, a menu) asked the app to do. As on the phone. */
sealed interface Pending {
    /** Open a colour in the editor. */
    data class Edit(val text: String) : Pending

    /** Open a tab or a screen. */
    data class Go(val route: String) : Pending

    /** Open a screen on top of the one showing, so Back returns to it. */
    data class Open(val route: String) : Pending
}

/** The phone's Wiring: one settings store, one palette store and one session, made by [start]. */
object Wiring {
    lateinit var platform: Platform
        private set
    lateinit var prefs: PrefStore
        private set
    lateinit var store: ChromaStore
        private set
    lateinit var session: Session
        private set

    val pending = MutableStateFlow<Pending?>(null)

    /** A picture opened with the app, waiting for the photo screen. */
    val pendingImage = MutableStateFlow<Uri?>(null)

    /** A palette file opened with the app, waiting for the import screen: its name and bytes. */
    val pendingFile = MutableStateFlow<Pair<String, ByteArray>?>(null)

    /** Background work that should outlive a screen: writing the session, adding to history. */
    val io = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The full name table, empty until it has been read. See [namesFor] for the list the setting picks. */
    val names = MutableStateFlow(Names.Empty)
    val cssNames: Names by lazy { Names.css() }
    val cssSpacedNames: Names by lazy { Names.css(spaced = true) }

    /** Opens everything on [on]. Call once, and wait for it, before the first screen is drawn. */
    suspend fun start(on: Platform) {
        platform = on
        Strings.american = on.american
        Describe.american = on.american
        prefs = PrefStore(on.settings, S)
        store = ChromaStore(on.openDatabase())
        val saved = store.sessionGet("colour")?.let { ColourText.decode(it) }
        session = Session(saved ?: Session.DEFAULT).also { s ->
            store.sessionGet("hue")?.toDoubleOrNull()?.let { s.hue = it }
            s.onCommit = { c ->
                val hue = s.hue
                io.launch {
                    store.sessionPut("colour", ColourText.encode(c))
                    store.sessionPut("hue", hue.toString())
                }
            }
        }
        io.launch { PrinterProfile.load(on) }
        io.launch { on.asset("colornames.bin")?.let { names.value = Names.load(it) } }
    }

    /**
     * The list the Names setting [choice] picks out of [full]: the whole table, its best of, its
     * short names or the CSS names; null when names are off. A table not read yet gives an empty list.
     */
    fun namesFor(choice: String, full: Names = names.value): Names? = when (choice) {
        "off" -> null
        "css" -> cssNames
        CSS_SPACED -> cssSpacedNames
        "best" -> full.bestOf
        "short" -> full.short
        else -> full
    }

    /** The name list [namesFor] should give: the names setting, with CSS names split into words when asked. */
    fun nameChoice(p: PrefStore): String = p[S.names].let { if (it == "css" && p[S.cssSpaced]) CSS_SPACED else it }

    private const val CSS_SPACED = "css_spaced"
}
