// Copied from app/src/main/java/com/wasimaster/wmchroma/state/Session.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wasimaster.wmchroma.engine.Colour

/**
 * What the person is working on, shared by every screen: the colour in the editor and the last
 * one they settled on. [colour] moves with a finger; [committed] moves when the finger lifts,
 * and the theme follows [committed] so the chrome does not flicker through a drag.
 *
 * Each commit is a step that Undo and Redo walk, up to [LIMIT] back.
 */
@Stable
class Session(initial: Colour = DEFAULT) : History<Colour> {
    var colour by mutableStateOf(initial)
        private set
    var committed by mutableStateOf(initial)
        private set

    /** The hue the editor keeps for a grey, which has none of its own. */
    var hue by mutableDoubleStateOf(initial.oklch.c3.takeIf { !it.isNaN() } ?: 40.0)

    override var canUndo by mutableStateOf(false)
        private set
    override var canRedo by mutableStateOf(false)
        private set

    /** The colour settled on before [committed], for an old-beside-new swatch; null at the start. */
    var previous by mutableStateOf<Colour?>(null)
        private set

    /** What the new colour is set against: during a drag the colour it started from, otherwise [previous]. */
    val old: Colour? get() = if (colour != committed) committed else previous

    /** Called after each commit, so the store can keep it. */
    var onCommit: ((Colour) -> Unit)? = null

    /** Moves on at every step, even one that lands on an equal colour, so a view of [behind] and [ahead] redraws. */
    override var version by mutableIntStateOf(0)
        private set

    private val past = ArrayDeque<Colour>()
    private val future = ArrayDeque<Colour>()

    /** The steps Undo walks back through, oldest first. Read with [version]. */
    override val behind: List<Colour> get() = past.toList()

    /** The steps Redo walks forward through, the next one first. Read with [version]. */
    override val ahead: List<Colour> get() = future.asReversed().toList()

    /** The step the history is at: the colour settled on. */
    override val here: Colour get() = committed

    /**
     * Moves [steps] along the history in one go, back when negative, as that many presses of
     * Undo or Redo would, but with one commit at the end so the store keeps only where it lands.
     */
    override fun jump(steps: Int): Boolean {
        var to = committed
        var moved = 0
        if (steps < 0) {
            while (moved < -steps) {
                val prev = past.removeLastOrNull() ?: break
                future.addLast(to); to = prev; moved++
            }
        } else {
            while (moved < steps) {
                val next = future.removeLastOrNull() ?: break
                past.addLast(to); to = next; moved++
            }
        }
        if (moved == 0) return false
        set(to)
        return true
    }

    /** A change in progress. */
    fun preview(c: Colour) {
        colour = c
    }

    /** A change the person meant: the end of a drag, a typed value, a swatch opened. */
    fun commit(c: Colour = colour) {
        if (c != committed) {
            past.addLast(committed)
            while (past.size > LIMIT) past.removeFirst()
            future.clear()
        }
        set(c)
    }

    override fun undo(): Boolean {
        val prev = past.removeLastOrNull() ?: return false
        future.addLast(committed)
        set(prev)
        return true
    }

    override fun redo(): Boolean {
        val next = future.removeLastOrNull() ?: return false
        past.addLast(committed)
        set(next)
        return true
    }

    private fun set(c: Colour) {
        colour = c
        committed = c
        c.oklch.c3.takeIf { !it.isNaN() }?.let { hue = it }
        canUndo = past.isNotEmpty()
        canRedo = future.isNotEmpty()
        previous = past.lastOrNull()
        version++
        onCommit?.invoke(c)
    }

    companion object {
        val DEFAULT = Colour.oklch(0.62, 0.14, 40.0)
        const val LIMIT = 200
    }
}
