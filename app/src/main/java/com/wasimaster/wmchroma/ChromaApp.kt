package com.wasimaster.wmchroma

import android.app.Application
import android.content.Context
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.platform.ChromaDb
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.state.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/** The process: one settings store and one session, made on first use. No DI, as in the other WM apps. */
@OptIn(kotlinx.coroutines.FlowPreview::class)
open class ChromaApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        com.wasimaster.wmchroma.engine.names.Describe.american = resources.getBoolean(R.bool.us_spelling)
        // Shizuku's binder arrives on its own; root is asked for only once Use root is on.
        com.wasimaster.wmchroma.shell.ShellAccess.rootAllowed = { Wiring.prefs(this)[S.root] }
        com.wasimaster.wmchroma.shell.ShellAccess.init(this)
        scope.launch(Dispatchers.IO) { com.wasimaster.wmchroma.system.FilterNote.sync(this@ChromaApp) }
        scope.launch(Dispatchers.IO) { Wiring.loadNames(this@ChromaApp) }
        scope.launch(Dispatchers.IO) { com.wasimaster.wmchroma.system.PrinterProfile.load(this@ChromaApp) }
        // Opens the database and reads the last colour while the activity is still being made, so
        // the first frame finds the session ready instead of reading the disk on the main thread.
        scope.launch(Dispatchers.IO) { Wiring.session(this@ChromaApp) }
        scope.launch(Dispatchers.IO) { com.wasimaster.wmchroma.system.KeptPhotos.sweep(this@ChromaApp, Wiring.store(this@ChromaApp)) }
        // Widgets follow the library and the editor, at most once a second.
        scope.launch {
            kotlinx.coroutines.flow.merge(Wiring.store(this@ChromaApp).changes, Wiring.commits)
                .debounce(1000)
                .collect { com.wasimaster.wmchroma.widget.refreshWidgets(this@ChromaApp) }
        }
        // A snapshot taken on a countdown has no screen waiting for it: open it when the app is next shown.
        scope.launch {
            com.wasimaster.wmchroma.capture.Snapshots.result.collect { s ->
                if (s is com.wasimaster.wmchroma.capture.Snap.Ready) {
                    kotlinx.coroutines.delay(400)
                    if (com.wasimaster.wmchroma.capture.Snapshots.result.value === s) {
                        com.wasimaster.wmchroma.capture.Snapshots.result.value = null
                        Wiring.pending.value = Pending.Go("capture/snapshot")
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // The phone's language changed under a running app.
        com.wasimaster.wmchroma.engine.names.Describe.american = resources.getBoolean(R.bool.us_spelling)
    }
}

/** Something a door into the app (a tile, a shortcut, shared text) asked the app to do once it is open. */
sealed interface Pending {
    /** Open a colour in the editor. */
    data class Edit(val text: String) : Pending

    /** Open a tab or a screen. */
    data class Go(val route: String) : Pending

    /** Open a screen on top of the one showing, so Back returns to it. */
    data class Open(val route: String) : Pending
}

object Wiring {
    @Volatile private var prefs: PrefStore? = null
    @Volatile private var session: Session? = null

    val pending = MutableStateFlow<Pending?>(null)

    /** A picture shared into the app, waiting for the photo screen to open it. */
    val pendingImage = MutableStateFlow<android.net.Uri?>(null)

    /** Ticks after each committed colour is written, for the widgets. */
    val commits = kotlinx.coroutines.flow.MutableSharedFlow<Long>(extraBufferCapacity = 1, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)

    /** A palette file opened from another app, waiting for the import screen: its name and bytes. */
    val pendingFile = MutableStateFlow<Pair<String, ByteArray>?>(null)

    /**
     * The phone's colours were just set (or, with `restored`, put back). Changing them makes
     * Android restart the activity, so the confirmation is shown from here by whichever activity
     * is up, not by the screen that asked; see AppRoot.
     */
    val phoneColours = MutableStateFlow<PhoneColoursNotice?>(null)

    /** Background work that should outlive a screen: writing the session, adding to history. */
    val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The full name table, empty until it has been read from the APK. See [namesFor] for the list the setting picks. */
    val names = MutableStateFlow(Names.Empty)
    val cssNames: Names by lazy { Names.css() }
    val cssSpacedNames: Names by lazy { Names.css(spaced = true) }

    fun prefs(context: Context): PrefStore = prefs ?: synchronized(this) {
        prefs ?: PrefStore(context.applicationContext, S).also { prefs = it }
    }

    fun store(context: Context): ChromaStore = ChromaDb.store(context)

    /** The session, restored from the store and written back on every commit. */
    fun session(context: Context): Session = session ?: synchronized(this) {
        session ?: run {
            val store = store(context)
            val saved = store.sessionGet("colour")?.let { ColourText.decode(it) }
            Session(saved ?: Session.DEFAULT).also { s ->
                store.sessionGet("hue")?.toDoubleOrNull()?.let { s.hue = it }
                s.onCommit = { c ->
                    val hue = s.hue
                    io.launch {
                        store.sessionPut("colour", ColourText.encode(c))
                        store.sessionPut("hue", hue.toString())
                        commits.tryEmit(System.nanoTime())
                    }
                }
                session = s
            }
        }
    }

    /**
     * Makes sure the settings and the session exist. Call before setContent. Both hold Compose
     * state and may be made on another thread as the app starts; state made after the first
     * composition has taken its snapshot cannot be read in it, and the app ended there. This
     * waits for the thread already making them rather than making them twice.
     */
    fun ready(context: Context) {
        prefs(context)
        session(context)
    }

    fun loadNames(context: Context) {
        if (names.value.size > 0) return
        val bytes = runCatching { context.assets.open("colornames.bin").use { it.readBytes() } }.getOrNull() ?: return
        names.value = Names.load(bytes)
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

    /** [namesFor] the setting as it stands, reading the table from the APK first if it is needed. Call off the main thread. */
    fun chosenNames(context: Context, p: PrefStore = prefs(context)): Names? {
        val choice = nameChoice(p)
        if (choice != "off" && choice != "css" && choice != CSS_SPACED) loadNames(context)
        return namesFor(choice)
    }

    /** The name list [namesFor] should give: the names setting, with CSS names split into words when asked. */
    fun nameChoice(p: PrefStore): String = p[S.names].let { if (it == "css" && p[S.cssSpaced]) CSS_SPACED else it }

    private const val CSS_SPACED = "css_spaced"
}

/** See [Wiring.phoneColours]; [at] is elapsedRealtime, so a stale notice is dropped. */
data class PhoneColoursNotice(val restored: Boolean, val at: Long = android.os.SystemClock.elapsedRealtime())
