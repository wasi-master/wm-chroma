package com.wasimaster.wmchroma.ui.lab

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.ui.AppHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The most colours a Lab set holds. */
const val LAB_MAX = 12

/**
 * The colours the Lab works on, apart from Pick: one base colour for the tools that grow
 * things from a single colour (harmonies, scales, themes), and a set for the tools that look at
 * several at once (contrast, colour vision, mesh, the playground). Both start from what is at
 * hand the first time (the colour in Pick, the tray or today's palette) and from then on change
 * only when the person changes them. Kept in the store's session table between visits.
 */
@Stable
class LabColours(private val host: AppHost) {
    var base by mutableStateOf(host.session.committed)
        private set
    val set = mutableStateListOf<Colour>()
    var loaded by mutableStateOf(false)
        private set
    private var loading = false

    /** Reads the saved colours once; until then the tools see Pick's colour and an empty set. */
    fun load() {
        if (loaded || loading) return
        loading = true
        host.scope.launch {
            val store = host.store
            val (savedBase, savedSet, tray) = withContext(Dispatchers.IO) {
                Triple(
                    store.sessionGet(KEY_BASE)?.let { ColourText.decode(it) },
                    store.sessionGet(KEY_SET)?.split('|')?.mapNotNull { ColourText.decode(it) },
                    runCatching { store.swatches(store.trayId).map { it.colour } }.getOrDefault(emptyList()),
                )
            }
            if (savedBase != null) base = savedBase
            set.clear()
            set.addAll(
                savedSet?.takeIf { it.isNotEmpty() }
                    ?: tray.takeIf { it.size >= 2 }?.take(LAB_MAX)
                    ?: Generator.daily(LocalDate.now().toEpochDay()),
            )
            loaded = true
            save()
        }
    }

    fun changeBase(c: Colour) { base = c; save() }

    fun replaceAll(cs: List<Colour>) {
        if (cs.isEmpty()) return
        set.clear(); set.addAll(cs.take(LAB_MAX)); save()
    }

    fun add(c: Colour) { if (set.size < LAB_MAX) { set.add(c); save() } }

    fun replace(i: Int, c: Colour) { if (i in set.indices) { set[i] = c; save() } }

    fun remove(i: Int) { if (i in set.indices && set.size > 1) { set.removeAt(i); save() } }

    fun move(from: Int, to: Int) {
        if (from !in set.indices || to !in set.indices || from == to) return
        val c = set.removeAt(from); set.add(to, c); save()
    }

    private fun save() {
        val store = host.store
        val b = ColourText.encode(base)
        val s = set.joinToString("|") { ColourText.encode(it) }
        host.write { store.sessionPut(KEY_BASE, b); store.sessionPut(KEY_SET, s) }
    }

    private companion object {
        const val KEY_BASE = "lab_base"
        const val KEY_SET = "lab_set"
    }
}
