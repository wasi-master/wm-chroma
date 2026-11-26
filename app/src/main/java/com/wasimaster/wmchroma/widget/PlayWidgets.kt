package com.wasimaster.wmchroma.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.wasimaster.wmchroma.MainActivity
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Slot
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.lab.RULE_LABELS
import com.wasimaster.wmchroma.ui.lab.makeOdd
import kotlinx.coroutines.launch

/*
 * The widgets you play with rather than look at: a palette generator and the odd-one-out game.
 * Their state is small and only theirs, so it lives in its own SharedPreferences, not the store;
 * only the game's best score goes to the store, where the game in the app keeps it too.
 */

private fun widgetPrefs(context: Context): SharedPreferences = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

private fun hexOf(c: Colour) = Formats.Hex.write(c).removePrefix("#")

private fun copyColour(context: Context, c: Colour) {
    val text = copyFormat(Wiring.prefs(context)).write(c, formatOptions(Wiring.prefs(context)))
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.clip_colour), text))
    // Android 13 and up shows its own confirmation when something is copied.
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, context.getString(R.string.copied_value, text), Toast.LENGTH_SHORT).show()
}

private fun broadcast(context: Context, provider: Class<*>, action: String, request: Int, index: Int = -1): PendingIntent = PendingIntent.getBroadcast(
    context, request,
    Intent(context, provider).setAction(action).putExtra(EXTRA_AT, index),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

private fun idsOf(context: Context, provider: Class<*>): IntArray =
    AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, provider)) ?: IntArray(0)

private const val EXTRA_AT = "at"
private const val ACTION_SHUFFLE = "com.wasimaster.wmchroma.widget.SHUFFLE"
private const val ACTION_COPY_GEN = "com.wasimaster.wmchroma.widget.COPY_GEN"
private val GEN_IDS = intArrayOf(R.id.gen_0, R.id.gen_1, R.id.gen_2, R.id.gen_3, R.id.gen_4)

/** The generator widget's palette and the rule that made it. */
internal class GenState(val colours: List<Colour>, val rule: Rule)

/** What the generator widget shows: the palette it last made, or a new one the first time. */
internal fun genState(context: Context): GenState {
    val sp = widgetPrefs(context)
    val colours = sp.getString("gen_colours", null)?.split(',')?.mapNotNull { Parse.colour("#$it") }
    val rule = sp.getString("gen_rule", null)?.let { id -> Rule.entries.firstOrNull { it.id == id } }
    return if (colours != null && colours.size == GEN_IDS.size && rule != null) GenState(colours, rule) else shuffle(context)
}

/** Makes, keeps and returns a new palette from a random rule. */
internal fun shuffle(context: Context): GenState {
    val rule = Rule.entries.random()
    val colours = Generator(System.nanoTime()).next(List(GEN_IDS.size) { Slot(Colour.White) }, rule).map { it.colour }
    widgetPrefs(context).edit().putString("gen_colours", colours.joinToString(",", transform = ::hexOf)).putString("gen_rule", rule.id).apply()
    return GenState(colours, rule)
}

/** A new palette at a tap: tap a colour to copy it, the rule's name to open the palette in the generator. */
class GeneratorProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, manager, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle?) = draw(context, manager, intArrayOf(id))

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SHUFFLE -> {
                shuffle(context)
                draw(context, AppWidgetManager.getInstance(context), idsOf(context, GeneratorProvider::class.java))
            }
            ACTION_COPY_GEN -> genState(context).colours.getOrNull(intent.getIntExtra(EXTRA_AT, -1))?.let { copyColour(context, it) }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val state = genState(context)
            val d = context.resources.displayMetrics.density
            val label = context.getString(RULE_LABELS.first { it.first == state.rule }.second)
            val route = "lab/generate?colours=${state.colours.joinToString(",", transform = ::hexOf)}&rule=${state.rule.id}"
            for (id in ids) {
                val (w, h) = sizeOf(context, manager.getAppWidgetOptions(id), 250, 110)
                val v = RemoteViews(context.packageName, R.layout.widget_generate)
                v.setImageViewBitmap(R.id.gen_strip, bands(state.colours.map { it.toArgb() }, w, (h - 44 * d).toInt().coerceAtLeast(8), 24 * d, bottomRound = false))
                GEN_IDS.forEachIndexed { i, view ->
                    v.setContentDescription(view, context.getString(R.string.widget_today_copy, said(context, state.colours[i])))
                    v.setOnClickPendingIntent(view, broadcast(context, GeneratorProvider::class.java, ACTION_COPY_GEN, 40 + i, i))
                }
                v.setTextViewText(R.id.widget_title, label)
                v.setOnClickPendingIntent(R.id.widget_title, openApp(context, 46, MainActivity.EXTRA_GO, route))
                v.setOnClickPendingIntent(R.id.widget_shuffle, broadcast(context, GeneratorProvider::class.java, ACTION_SHUFFLE, 47))
                manager.updateAppWidget(id, v)
            }
        }
    }
}

private const val ACTION_ODD_TAP = "com.wasimaster.wmchroma.widget.ODD_TAP"
private const val ODD_MAX = 7
private const val BEST_ODD = "best_odd"
private val ODD_ROWS = intArrayOf(R.id.odd_row_0, R.id.odd_row_1, R.id.odd_row_2, R.id.odd_row_3, R.id.odd_row_4, R.id.odd_row_5, R.id.odd_row_6)
private val ODD_CELLS = intArrayOf(
    R.id.odd_0, R.id.odd_1, R.id.odd_2, R.id.odd_3, R.id.odd_4, R.id.odd_5, R.id.odd_6,
    R.id.odd_7, R.id.odd_8, R.id.odd_9, R.id.odd_10, R.id.odd_11, R.id.odd_12, R.id.odd_13,
    R.id.odd_14, R.id.odd_15, R.id.odd_16, R.id.odd_17, R.id.odd_18, R.id.odd_19, R.id.odd_20,
    R.id.odd_21, R.id.odd_22, R.id.odd_23, R.id.odd_24, R.id.odd_25, R.id.odd_26, R.id.odd_27,
    R.id.odd_28, R.id.odd_29, R.id.odd_30, R.id.odd_31, R.id.odd_32, R.id.odd_33, R.id.odd_34,
    R.id.odd_35, R.id.odd_36, R.id.odd_37, R.id.odd_38, R.id.odd_39, R.id.odd_40, R.id.odd_41,
    R.id.odd_42, R.id.odd_43, R.id.odd_44, R.id.odd_45, R.id.odd_46, R.id.odd_47, R.id.odd_48,
)

/**
 * Odd one out, the game from the Lab, on the home screen: tap the square that is not quite the
 * same. A right tap grows the grid and narrows the gap; a wrong one ends the run and shows where
 * the odd square was, and the next tap starts again. The best level is shared with the app.
 */
class OddOneOutProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later { draw(context, manager, ids) }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_ODD_TAP) return super.onReceive(context, intent)
        val at = intent.getIntExtra(EXTRA_AT, -1)
        later {
            tap(context, at)
            draw(context, AppWidgetManager.getInstance(context), idsOf(context, OddOneOutProvider::class.java))
        }
    }

    private fun later(work: () -> Unit) {
        val pending = goAsync()
        Wiring.io.launch { try { runCatching(work) } finally { pending.finish() } }
    }

    companion object {
        /**
         * Applies a tap on square [at] (row by row in the round's grid) to the run; -1 is the
         * Play again label, which only restarts a run that is over. Call off the main thread.
         */
        internal fun tap(context: Context, at: Int) {
            val sp = widgetPrefs(context)
            val seed = sp.getLong("odd_seed", 0L)
            val level = sp.getInt("odd_level", 0)
            when {
                at < 0 && !sp.getBoolean("odd_over", false) -> Unit
                sp.getBoolean("odd_over", false) ->
                    sp.edit().putLong("odd_seed", System.nanoTime()).putInt("odd_level", 0).putBoolean("odd_over", false).apply()
                at == makeOdd(seed + level, level).index -> {
                    sp.edit().putInt("odd_level", level + 1).apply()
                    val store = Wiring.store(context)
                    if (level + 1 > (store.sessionGet(BEST_ODD)?.toIntOrNull() ?: 0)) store.sessionPut(BEST_ODD, (level + 1).toString())
                }
                else -> sp.edit().putBoolean("odd_over", true).apply()
            }
        }

        /** Call off the main thread: it reads the best level from the store. */
        fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val sp = widgetPrefs(context)
            if (!sp.contains("odd_seed")) sp.edit().putLong("odd_seed", System.nanoTime()).apply()
            val seed = sp.getLong("odd_seed", 0L)
            val level = sp.getInt("odd_level", 0)
            val over = sp.getBoolean("odd_over", false)
            val round = makeOdd(seed + level, level)
            val best = Wiring.store(context).sessionGet(BEST_ODD)?.toIntOrNull() ?: 0
            for (id in ids) {
                val v = RemoteViews(context.packageName, R.layout.widget_odd)
                ODD_ROWS.forEachIndexed { y, row -> v.setViewVisibility(row, if (y < round.size) View.VISIBLE else View.GONE) }
                ODD_CELLS.forEachIndexed { slot, cell ->
                    val x = slot % ODD_MAX
                    val y = slot / ODD_MAX
                    if (x >= round.size || y >= round.size) {
                        v.setViewVisibility(cell, View.GONE)
                        return@forEachIndexed
                    }
                    val i = y * round.size + x
                    val isOdd = i == round.index
                    v.setViewVisibility(cell, View.VISIBLE)
                    v.setInt(cell, "setColorFilter", (if (isOdd) round.odd else round.base).toArgb())
                    // Once the run is over, the others fade so the odd square shows.
                    v.setInt(cell, "setImageAlpha", if (over && !isOdd) 70 else 255)
                    // Position by row and column, and once the run is over, which square it was: the fade alone is for the eye.
                    v.setContentDescription(cell, context.getString(if (over && isOdd) R.string.widget_odd_cell_was else R.string.widget_odd_cell, i + 1, y + 1, x + 1))
                    v.setOnClickPendingIntent(cell, broadcast(context, OddOneOutProvider::class.java, ACTION_ODD_TAP, 100 + slot, i))
                }
                // Over, the level stays where the run ended; "You reached level n" would not fit beside Play again.
                v.setTextViewText(R.id.odd_status, context.getString(R.string.game_level, level + 1))
                v.setContentDescription(R.id.odd_status, if (over) context.getString(R.string.game_odd_over, level + 1) else null)
                v.setTextViewText(R.id.odd_best, if (over) context.getString(R.string.game_again_play) else context.getString(R.string.game_best, best))
                v.setOnClickPendingIntent(R.id.odd_status, openApp(context, 150, MainActivity.EXTRA_GO, "lab/game"))
                v.setOnClickPendingIntent(R.id.odd_best, broadcast(context, OddOneOutProvider::class.java, ACTION_ODD_TAP, 151, -1))
                manager.updateAppWidget(id, v)
            }
        }
    }
}
