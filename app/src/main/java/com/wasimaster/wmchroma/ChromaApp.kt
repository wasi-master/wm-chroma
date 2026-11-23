package com.wasimaster.wmchroma

import android.app.Application
import android.content.Context
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.state.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** The process: one settings store and one session, made on first use. No DI, as in the other WM apps. */
class ChromaApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch(Dispatchers.IO) { Wiring.loadNames(this@ChromaApp) }
    }
}

/** Something a door into the app (a tile, a shortcut, shared text) asked the app to do once it is open. */
sealed interface Pending {
    /** Open a colour in the editor. */
    data class Edit(val text: String) : Pending

    /** Open a tab or a screen. */
    data class Go(val route: String) : Pending
}

object Wiring {
    @Volatile private var prefs: PrefStore? = null
    @Volatile private var session: Session? = null

    val pending = MutableStateFlow<Pending?>(null)

    /** The full name table, empty until it has been read from the APK. */
    val names = MutableStateFlow(Names.Empty)
    val cssNames: Names by lazy { Names.css() }

    fun prefs(context: Context): PrefStore = prefs ?: synchronized(this) {
        prefs ?: PrefStore(context.applicationContext, S).also { prefs = it }
    }

    fun session(context: Context): Session = session ?: synchronized(this) {
        session ?: Session().also { session = it }
    }

    fun loadNames(context: Context) {
        if (names.value.size > 0) return
        val bytes = runCatching { context.assets.open("colornames.bin").use { it.readBytes() } }.getOrNull() ?: return
        names.value = Names.load(bytes)
    }
}
