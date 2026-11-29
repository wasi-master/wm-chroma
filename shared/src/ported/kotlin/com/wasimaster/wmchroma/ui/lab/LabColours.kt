// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/LabColours.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.AppHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The most colours a Lab set holds. */
const val LAB_MAX = 12

/** Where the Lab's colour set comes from. */
sealed interface LabSource {
    /** The tray, or another palette: changes to the set are changes to it. */
    data class Stored(val paletteId: Long, val name: String?) : LabSource

    /** A set handed over for a look (from the generator, a harmony, the wallpaper), kept only here. */
    data class Loose(val label: String) : LabSource
}

/**
 * The colours the Lab works on, which are the app's own: the base is the colour in Pick, and
 * the set is the tray, or a palette chosen instead. A tool can also hand the Lab a loose set to
 * look at (the generator's palette, say) without touching the tray. When the tray holds fewer
 * than two colours, the set is the base colour's harmony, so no tool starts empty.
 */
@Stable
class LabColours(private val host: AppHost) {
    /** The colour in Pick. */
    val base: Colour get() = host.session.committed

    val set = mutableStateListOf<Colour>()
    var source by mutableStateOf<LabSource>(LabSource.Stored(host.store.trayId, null))
        private set

    /** True while the set is made from the base, because the tray has too few colours. */
    var madeUp by mutableStateOf(false)
        private set

    private val ids = mutableListOf<Long>()
    private var watching: Job? = null

    fun changeBase(c: Colour) {
        host.session.commit(c)
        host.remember(c, Source.TOOL)
    }

    /** Starts following the store, so the set stays the tray's (or palette's) current colours. */
    fun load() {
        if (watching != null) return
        watching = host.scope.launch { host.store.changes.collect { reload() } }
    }

    private suspend fun reload() {
        val s = source as? LabSource.Stored ?: return
        val swatches = withContext(Dispatchers.Default) { runCatching { host.store.swatches(s.paletteId) }.getOrDefault(emptyList()) }
        ids.clear()
        set.clear()
        if (swatches.size < 2 && s.paletteId == host.store.trayId) {
            madeUp = true
            set.addAll(fallbackColours(base))
        } else {
            madeUp = false
            ids.addAll(swatches.take(LAB_MAX).map { it.id })
            set.addAll(swatches.take(LAB_MAX).map { it.colour })
        }
    }

    /** Works on the tray again. */
    fun useTray() = use(LabSource.Stored(host.store.trayId, null))

    fun usePalette(id: Long, name: String) = use(LabSource.Stored(id, name))

    /** Back at the Lab's list: a set handed over by a Try goes, and the tray (or chosen palette) is back. */
    fun endHandoff() {
        if (!handedOver) return
        handedOver = false
        use(beforeHandoff ?: LabSource.Stored(host.store.trayId, null))
    }

    private fun use(s: LabSource.Stored) {
        handedOver = false
        source = s
        host.scope.launch { reload() }
    }

    /** True while the set is one a tool handed to the next for a try; back at the Lab's list it is the tray again. */
    private var handedOver = false
    private var beforeHandoff: LabSource.Stored? = null

    /**
     * Looks at [cs] for now, leaving the tray as it is. A [handoff] (a tool's Try) lasts only
     * for the tools opened from there: a tool opened from the Lab's list works on the tray.
     */
    fun replaceAll(cs: List<Colour>, label: String = host.context.getString(com.wasimaster.wmchroma.R.string.lab_source_loose), handoff: Boolean = false) {
        if (cs.isEmpty()) return
        if (handoff && !handedOver) beforeHandoff = source as? LabSource.Stored
        handedOver = handoff
        source = LabSource.Loose(label)
        madeUp = false
        ids.clear(); set.clear(); set.addAll(cs.take(LAB_MAX))
    }

    private val stored get() = (source as? LabSource.Stored)?.takeIf { !madeUp }

    fun add(c: Colour) {
        val s = stored
        when {
            s != null -> host.write { host.store.addSwatch(s.paletteId, c) }
            madeUp -> host.addToTray(c)
            set.size < LAB_MAX -> set.add(c)
        }
    }

    fun replace(i: Int, c: Colour) {
        if (i !in set.indices) return
        val s = stored
        if (s != null && i in ids.indices) host.change(host.context.getString(com.wasimaster.wmchroma.R.string.lab_changed)) { host.store.updateSwatch(ids[i], c) }
        else set[i] = c
    }

    fun remove(i: Int) {
        if (i !in set.indices || set.size <= 1) return
        val s = stored
        if (s != null && i in ids.indices) host.change(host.context.getString(com.wasimaster.wmchroma.R.string.removed)) { host.store.deleteSwatch(ids[i]) }
        else set.removeAt(i)
    }

    fun move(from: Int, to: Int) {
        if (from !in set.indices || to !in set.indices || from == to) return
        val s = stored
        if (s != null && ids.size == set.size) {
            val order = ids.toMutableList().also { val x = it.removeAt(from); it.add(to, x) }
            host.change(host.context.getString(com.wasimaster.wmchroma.R.string.tray_moved)) { host.store.reorderSwatches(s.paletteId, order) }
        } else {
            val c = set.removeAt(from); set.add(to, c)
        }
    }
}
