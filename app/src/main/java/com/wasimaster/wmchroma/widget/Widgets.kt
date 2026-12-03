package com.wasimaster.wmchroma.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.Toast
import com.wasimaster.wmchroma.MainActivity
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.settings.S
import java.time.LocalDate
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.spoken
import kotlinx.coroutines.launch

/*
 * The home-screen widgets, as plain RemoteViews; the generator and game widgets are in
 * PlayWidgets.kt. No Glance, so no WorkManager, and so none of the wake-lock, boot and
 * network-state permissions WorkManager brings with it.
 */

private const val ACTION_COPY = "com.wasimaster.wmchroma.widget.COPY"

internal fun inkOn(c: Colour): Int = if (c.oklch.c1 > 0.66) 0xFF111316.toInt() else 0xFFFAFBFC.toInt()

internal fun openApp(context: Context, request: Int, extra: String, value: String): PendingIntent = PendingIntent.getActivity(
    context, request,
    Intent(context, MainActivity::class.java).putExtra(extra, value).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

/** The widget's size in pixels, from what the launcher reports, capped to keep the bitmap small. */
internal fun sizeOf(context: Context, options: Bundle?, fallbackW: Int, fallbackH: Int): Pair<Int, Int> {
    val d = context.resources.displayMetrics.density
    val w = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)?.takeIf { it > 0 } ?: fallbackW
    val h = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)?.takeIf { it > 0 } ?: fallbackH
    val k = minOf(1f, 900f / (maxOf(w, h) * d))
    return ((w * d * k).toInt().coerceAtLeast(8)) to ((h * d * k).toInt().coerceAtLeast(8))
}

/** Colour bands in a rounded rectangle; [bottomRound] false leaves the lower corners square. */
internal fun bands(colours: List<Int>, w: Int, h: Int, radius: Float, bottomRound: Boolean = true): Bitmap {
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    val r = floatArrayOf(radius, radius, radius, radius, if (bottomRound) radius else 0f, if (bottomRound) radius else 0f, if (bottomRound) radius else 0f, if (bottomRound) radius else 0f)
    c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, Path.Direction.CW) })
    val p = Paint()
    val each = w.toFloat() / colours.size.coerceAtLeast(1)
    colours.forEachIndexed { i, argb ->
        p.color = argb
        c.drawRect(i * each, 0f, if (i == colours.lastIndex) w.toFloat() else (i + 1) * each + 1, h.toFloat(), p)
    }
    return b
}

/** The colour in the editor: tap to open it, tap Copy to copy it in the person's format. */
class LastColourProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later { draw(context, manager, ids) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle?) = later { draw(context, manager, intArrayOf(id)) }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COPY) return super.onReceive(context, intent)
        val c = Wiring.session(context).committed
        val text = copyFormat(Wiring.prefs(context)).write(c, formatOptions(Wiring.prefs(context)))
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.clip_colour), text))
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, context.getString(R.string.copied_value, text), Toast.LENGTH_SHORT).show()
    }

    private fun later(work: () -> Unit) {
        val pending = goAsync()
        Wiring.io.launch { try { runCatching(work) } finally { pending.finish() } }
    }

    companion object {
        fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val c = Wiring.session(context).committed
            val name = Wiring.namesFor(Wiring.nameChoice(Wiring.prefs(context)))?.nearest(c)?.firstOrNull()?.name
            val ink = inkOn(c)
            val hex = Formats.Hex.write(c)
            for (id in ids) {
                val (w, h) = sizeOf(context, manager.getAppWidgetOptions(id), 110, 110)
                val v = RemoteViews(context.packageName, R.layout.widget_last)
                v.setImageViewBitmap(R.id.widget_fill, bands(listOf(c.toArgb()), w, h, 24 * context.resources.displayMetrics.density))
                v.setTextViewText(R.id.widget_hex, hex)
                v.setTextColor(R.id.widget_hex, ink)
                v.setTextViewText(R.id.widget_name, name.orEmpty())
                v.setTextColor(R.id.widget_name, ink)
                v.setTextColor(R.id.widget_copy, ink)
                v.setContentDescription(R.id.widget_root, context.getString(R.string.widget_last_said, said(context, c, name)))
                v.setOnClickPendingIntent(R.id.widget_root, openApp(context, 10, MainActivity.EXTRA_GO, "pick"))
                v.setOnClickPendingIntent(
                    R.id.widget_copy,
                    PendingIntent.getBroadcast(context, 11, Intent(context, LastColourProvider::class.java).setAction(ACTION_COPY), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
                )
                manager.updateAppWidget(id, v)
            }
        }
    }
}

/** A palette on the home screen: the first pinned one, or the newest. Tap to open it. */
class PaletteProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = later { draw(context, manager, ids) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle?) = later { draw(context, manager, intArrayOf(id)) }

    private fun later(work: () -> Unit) {
        val pending = goAsync()
        Wiring.io.launch { try { runCatching(work) } finally { pending.finish() } }
    }

    companion object {
        fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val all = Wiring.store(context).palettes().filter { it.kind != Kind.TRAY && it.swatches.isNotEmpty() }
            val p = all.firstOrNull { it.pinned } ?: all.maxByOrNull { it.modified }
            val d = context.resources.displayMetrics.density
            for (id in ids) {
                val (w, h) = sizeOf(context, manager.getAppWidgetOptions(id), 180, 80)
                val v = RemoteViews(context.packageName, R.layout.widget_palette)
                if (p == null) {
                    v.setImageViewBitmap(R.id.widget_strip, bands(listOf(0xFFF1E7E2.toInt()), w, (h - 36 * d).toInt().coerceAtLeast(8), 24 * d, bottomRound = false))
                    v.setTextViewText(R.id.widget_title, context.getString(R.string.widget_no_palette))
                    v.setOnClickPendingIntent(R.id.widget_root, openApp(context, 20, MainActivity.EXTRA_GO, "library"))
                } else {
                    val colours = p.swatches.take(12).map { it.colour.toArgb() }
                    v.setImageViewBitmap(R.id.widget_strip, bands(colours, w, (h - 36 * d).toInt().coerceAtLeast(8), 24 * d, bottomRound = false))
                    v.setTextViewText(R.id.widget_title, p.name)
                    val n = p.swatches.size
                    v.setContentDescription(R.id.widget_root, context.getString(R.string.widget_palette_said, p.name, context.resources.getQuantityString(R.plurals.colours_n, n, n)))
                    v.setOnClickPendingIntent(R.id.widget_root, openApp(context, 21, MainActivity.EXTRA_GO, "palette/${p.id}"))
                }
                manager.updateAppWidget(id, v)
            }
        }
    }
}

private const val ACTION_COPY_DAILY = "com.wasimaster.wmchroma.widget.COPY_DAILY"
private const val EXTRA_INDEX = "index"
private const val EXTRA_ARGB = "argb"
private val TODAY_IDS = intArrayOf(R.id.today_0, R.id.today_1, R.id.today_2, R.id.today_3, R.id.today_4)

private fun todaysColours(): List<Colour> = Generator.daily(LocalDate.now().toEpochDay())

/** Today's palette, the same as in Lab: tap a colour to copy it, tap the title to open the generator. */
class TodayProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, manager, ids)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COPY_DAILY) return super.onReceive(context, intent)
        // The colour drawn is copied, not today's: the widget is redrawn only every hour or so, and
        // after midnight it still shows yesterday's. A tap set up before this was kept has only the index.
        val c = if (intent.hasExtra(EXTRA_ARGB)) Colour.fromArgb(intent.getIntExtra(EXTRA_ARGB, 0))
            else todaysColours().getOrNull(intent.getIntExtra(EXTRA_INDEX, -1)) ?: return
        val text = copyFormat(Wiring.prefs(context)).write(c, formatOptions(Wiring.prefs(context)))
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.clip_colour), text))
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, context.getString(R.string.copied_value, text), Toast.LENGTH_SHORT).show()
    }

    companion object {
        fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val colours = todaysColours()
            for (id in ids) {
                val v = RemoteViews(context.packageName, R.layout.widget_today)
                TODAY_IDS.forEachIndexed { i, view ->
                    val c = colours.getOrNull(i) ?: return@forEachIndexed
                    v.setInt(view, "setBackgroundColor", c.toArgb())
                    v.setContentDescription(view, context.getString(R.string.widget_today_copy, said(context, c)))
                    val copy = Intent(context, TodayProvider::class.java).setAction(ACTION_COPY_DAILY).putExtra(EXTRA_INDEX, i).putExtra(EXTRA_ARGB, c.toArgb())
                    v.setOnClickPendingIntent(view, PendingIntent.getBroadcast(context, 30 + i, copy, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                }
                v.setOnClickPendingIntent(R.id.widget_title, openApp(context, 35, MainActivity.EXTRA_GO, "lab/daily"))
                manager.updateAppWidget(id, v)
            }
        }
    }
}

/** A colour as a screen reader should hear it on a widget, by the app's setting: never the hex spelt out unless asked for. */
internal fun said(context: Context, c: Colour, name: String? = Wiring.namesFor(Wiring.nameChoice(Wiring.prefs(context)))?.nearest(c)?.firstOrNull()?.name): String =
    spoken(Wiring.prefs(context), c, name)

/** Redraws both widgets where they are placed; does nothing when none is. Call off the main thread. */
fun refreshWidgets(context: Context) {
    val m = AppWidgetManager.getInstance(context) ?: return
    runCatching {
        val last = m.getAppWidgetIds(ComponentName(context, LastColourProvider::class.java))
        if (last.isNotEmpty()) LastColourProvider.draw(context, m, last)
        val pal = m.getAppWidgetIds(ComponentName(context, PaletteProvider::class.java))
        if (pal.isNotEmpty()) PaletteProvider.draw(context, m, pal)
    }
}
