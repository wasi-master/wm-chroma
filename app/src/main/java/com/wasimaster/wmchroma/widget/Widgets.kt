package com.wasimaster.wmchroma.widget

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.wasimaster.wmchroma.MainActivity
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.formatOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun ink(c: Colour): Color {
    val l = c.oklch.c1
    return if (l > 0.66) Color(0xFF111316) else Color(0xFFFAFBFC)
}

private fun open(context: Context, extra: String, value: String) =
    Intent(context, MainActivity::class.java).putExtra(extra, value).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

/** The colour last in the editor: tap to open it, tap Copy to copy it in the person's format. */
class LastColourWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = withContext(Dispatchers.IO) { Wiring.session(context).committed }
        val name = Wiring.names.value.takeIf { it.size > 0 }?.nearest(c)?.firstOrNull()?.name
        val text = copyFormat(Wiring.prefs(context)).write(c, formatOptions(Wiring.prefs(context)))
        provideContent { LastColour(context, c, name, text) }
    }

    @Composable
    private fun LastColour(context: Context, c: Colour, name: String?, text: String) {
        val fg = ColorProvider(ink(c))
        Column(
            GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(Color(c.toArgb())).padding(14.dp)
                .clickable(actionStartActivity(open(context, MainActivity.EXTRA_GO, "pick"))),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(Formats.Hex.write(c), style = TextStyle(color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold))
            if (name != null) Text(name, style = TextStyle(color = fg, fontSize = 13.sp), maxLines = 1)
            Spacer(GlanceModifier.height(6.dp))
            Box(
                GlanceModifier.cornerRadius(12.dp).background(ink(c).copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<CopyLastColour>()),
            ) {
                Text(context.getString(R.string.copy), style = TextStyle(color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
        }
    }
}

/** Copies the editor's colour from the widget. */
class CopyLastColour : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val c = withContext(Dispatchers.IO) { Wiring.session(context).committed }
        val text = copyFormat(Wiring.prefs(context)).write(c, formatOptions(Wiring.prefs(context)))
        withContext(Dispatchers.Main) {
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Colour", text))
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, context.getString(R.string.copied_value, text), Toast.LENGTH_SHORT).show()
        }
    }
}

/** A palette on the home screen: the first pinned one, or the newest. Tap to open it. */
class PaletteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p: Palette? = withContext(Dispatchers.IO) {
            val all = Wiring.store(context).palettes().filter { it.kind != Kind.TRAY && it.swatches.isNotEmpty() }
            all.firstOrNull { it.pinned } ?: all.maxByOrNull { it.modified }
        }
        provideContent { PaletteContent(context, p) }
    }

    @Composable
    private fun PaletteContent(context: Context, p: Palette?) {
        val surface = ColorProvider(Color(0xFF1E1F22))
        if (p == null) {
            Box(
                GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(Color(0xFFF1E7E2)).padding(16.dp)
                    .clickable(actionStartActivity(open(context, MainActivity.EXTRA_GO, "library"))),
                contentAlignment = Alignment.Center,
            ) { Text(context.getString(R.string.widget_no_palette), style = TextStyle(color = surface, fontSize = 14.sp)) }
            return
        }
        Column(
            GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(Color(0xFFFAF7F5))
                .clickable(actionStartActivity(open(context, MainActivity.EXTRA_GO, "palette/${p.id}"))),
        ) {
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                for (s in p.swatches.take(8)) {
                    Box(GlanceModifier.defaultWeight().fillMaxHeight().background(Color(s.colour.toArgb()))) {}
                }
            }
            Text(p.name, GlanceModifier.padding(horizontal = 14.dp, vertical = 8.dp), style = TextStyle(color = surface, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
    }
}

class LastColourReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LastColourWidget()
}

class PaletteReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PaletteWidget()
}

/** Redraws both widgets; cheap when none is placed. */
suspend fun refreshWidgets(context: Context) {
    runCatching { LastColourWidget().updateAll(context) }
    runCatching { PaletteWidget().updateAll(context) }
}
