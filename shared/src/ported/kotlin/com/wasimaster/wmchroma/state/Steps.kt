// Copied from app/src/main/java/com/wasimaster/wmchroma/state/Steps.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A line of steps that Undo and Redo walk: what a history card shows and moves along. [here] is
 * the step it is at; [behind] runs oldest first up to it, [ahead] from the next one on.
 */
@Stable
interface History<T> {
    val here: T
    val behind: List<T>
    val ahead: List<T>
    val canUndo: Boolean
    val canRedo: Boolean

    /** Moves on at every step, so a view of [behind] and [ahead] redraws. */
    val version: Int

    fun undo(): Boolean
    fun redo(): Boolean

    /** Moves [steps] along in one go, back when negative; false when there was nowhere to go. */
    fun jump(steps: Int): Boolean
}

/**
 * A [History] of whole values, such as a palette: [push] makes a step, [replace] changes the
 * step it is at without making one. Keeps [limit] steps back.
 */
@Stable
class Steps<T>(initial: T, private val limit: Int = 100) : History<T> {
    override var here by mutableStateOf(initial)
        private set
    override var canUndo by mutableStateOf(false)
        private set
    override var canRedo by mutableStateOf(false)
        private set
    override var version by mutableIntStateOf(0)
        private set

    private val past = ArrayDeque<T>()
    private val future = ArrayDeque<T>()

    override val behind: List<T> get() = past.toList()
    override val ahead: List<T> get() = future.asReversed().toList()

    /** [next] as a new step: the old one goes behind, and what could be redone is dropped. */
    fun push(next: T) {
        past.addLast(here)
        while (past.size > limit) past.removeFirst()
        future.clear()
        set(next)
    }

    /** [next] in place of the step it is at, with nothing to undo it. */
    fun replace(next: T) = set(next)

    override fun undo(): Boolean = jump(-1)

    override fun redo(): Boolean = jump(1)

    override fun jump(steps: Int): Boolean {
        var to = here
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

    private fun set(v: T) {
        here = v
        canUndo = past.isNotEmpty()
        canRedo = future.isNotEmpty()
        version++
    }

    /** Every step, oldest first, and which of them it is at: for saving it. */
    fun all(): Pair<List<T>, Int> = (past.toList() + here + future.asReversed()) to past.size

    companion object {
        /** Steps made again from what [all] gave, at step [at]. */
        fun <T> of(all: List<T>, at: Int, limit: Int = 100): Steps<T> {
            val i = at.coerceIn(0, all.lastIndex)
            return Steps(all[i], limit).apply {
                past.addAll(all.subList(0, i))
                future.addAll(all.subList(i + 1, all.size).asReversed())
                set(all[i])
            }
        }
    }
}
