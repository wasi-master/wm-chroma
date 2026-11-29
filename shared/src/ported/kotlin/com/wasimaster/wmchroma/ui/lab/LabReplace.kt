// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/LabReplace.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.data.Undo
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.AppHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Changes the Lab's set from [from] to [to], colour by colour in place, with one Undo for all of
 * them. Does nothing but say [stale] when the set is no longer [from].
 *
 * [LabColours.replace] is right for one change. Called several times over, each call looks up
 * its swatch later, on another thread, while the write before it has the set reloading, and
 * each Undo takes the place of the last. So for a stored set every swatch is found by its id,
 * and checked to hold the colour it should, before the first write. A set kept only here
 * changes at once, through [LabColours.replace].
 */
internal fun AppHost.replaceInLab(from: List<Colour>, to: List<Colour>, label: String, stale: String) {
    if (from.size != to.size) return
    val places = from.indices.filter { from[it] != to[it] }
    if (places.isEmpty()) return
    if (lab.set.toList() != from) { say(stale); return }
    val source = lab.source
    val made = lab.madeUp
    if (source is LabSource.Stored && !made) {
        scope.launch {
            val undo = withContext(Dispatchers.Default) {
                val rows = store.swatches(source.paletteId).take(LAB_MAX)
                if (rows.map { it.colour } != from) null
                else {
                    val undos = places.map { store.updateSwatch(rows[it].id, to[it]) }
                    Undo { undos.asReversed().forEach { it.run() } }
                }
            }
            if (undo == null) say(stale) else offerUndo(label, undo)
        }
    } else {
        places.forEach { lab.replace(it, to[it]) }
        offerUndo(label, Undo {
            // Undo runs off the main thread; this set lives on it. Left alone if it has changed since.
            scope.launch {
                if (lab.source == source && lab.madeUp == made && lab.set.toList() == to) {
                    places.forEach { lab.replace(it, from[it]) }
                }
            }
        })
    }
}
