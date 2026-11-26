package com.wasimaster.wmchroma.ui.settings

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.pickers.linearToBitmap
import com.wasimaster.wmchroma.ui.pickers.rgbaToBitmap
import kotlin.math.roundToInt
import com.wasimaster.wmsuite.settings.SettingsGroup
import com.wasimaster.wmsuite.settings.WmRow
import com.wasimaster.wmsuite.settings.WmScreen

/**
 * One Display P3 red drawn by each path the app draws colour through, beside sRGB's reddest.
 * If wide colour works end to end the first three match and stand out from the fourth.
 */
@Composable
fun DiagnosticsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val gamut = LocalGamut.current
    val screenWide = context.resources.configuration.isScreenWideColorGamut
    val windowWide = (context as? Activity)?.window?.colorMode == ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
    WmScreen(title = stringResource(R.string.diagnostics), onBack = onBack, route = "settings/diagnostics") {
        SettingsGroup(stringResource(R.string.diag_screen)) {
            item { WmRow(title = stringResource(if (screenWide) R.string.diag_wide_yes else R.string.diag_wide_no), subtitle = stringResource(R.string.diag_android, Build.VERSION.RELEASE, Build.VERSION.SDK_INT)) }
            item { WmRow(title = stringResource(if (windowWide || gamut == Gamut.DISPLAY_P3) R.string.diag_window_wide else R.string.diag_window_srgb)) }
        }
        SettingsGroup(stringResource(R.string.diag_test)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    val p3Red = Colour(Space.DISPLAY_P3, 1.0, 0.0, 0.0)
                    val bitmap = remember(gamut) {
                        val target = if (gamut == Gamut.DISPLAY_P3) Gamut.DISPLAY_P3 else Gamut.SRGB
                        ByteArray(8 * 4).also { PlaneRenderer.track(p3Red.with(0, 0.0), 0, 8, target, it) }.let { rgbaToBitmap(it, 8, 1, target) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Labelled(stringResource(R.string.diag_compose)) { drawRect(Color(1f, 0f, 0f, 1f, ColorSpaces.DisplayP3)) }
                        Labelled(stringResource(R.string.diag_bitmap)) { drawImage(bitmap, srcOffset = androidx.compose.ui.unit.IntOffset(7, 0), srcSize = IntSize(1, 1), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None) }
                        Labelled(stringResource(R.string.diag_track)) { drawImage(bitmap, srcOffset = androidx.compose.ui.unit.IntOffset(6, 0), srcSize = IntSize(2, 1), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Low) }
                        Labelled(stringResource(R.string.diag_srgb)) { drawRect(Color(0xFFFF0000)) }
                    }
                    Text(stringResource(R.string.diag_test_help), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        SettingsGroup(stringResource(R.string.diag_ramps)) {
            item {
                Column(Modifier.padding(16.dp)) {
                    val (eight, deep) = remember { ramps() }
                    Ramp(stringResource(R.string.diag_ramp_8), eight)
                    Ramp(stringResource(R.string.diag_ramp_deep), deep)
                    Text(stringResource(R.string.diag_ramps_help), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private const val RAMP_PX = 1024

/**
 * A dark, slightly blue ramp, where 8-bit steps are easiest to see, drawn twice: once as an
 * 8-bit picture and once as a half-float one. It spans only a fifth of the lightness range, so
 * 8 bits give it a few dozen steps across the screen.
 */
private fun ramps(): Pair<androidx.compose.ui.graphics.ImageBitmap, androidx.compose.ui.graphics.ImageBitmap> {
    val bytes = ByteArray(RAMP_PX * 4)
    val floats = FloatArray(RAMP_PX * 4)
    for (x in 0 until RAMP_PX) {
        val c = Colour(Space.OKLCH, 0.12 + 0.2 * x / (RAMP_PX - 1), 0.04, 250.0)
        val e = c.to(Space.SRGB); val l = c.to(Space.SRGB_LINEAR)
        val i = x * 4
        bytes[i] = (e.c1.coerceIn(0.0, 1.0) * 255).roundToInt().toByte(); bytes[i + 1] = (e.c2.coerceIn(0.0, 1.0) * 255).roundToInt().toByte()
        bytes[i + 2] = (e.c3.coerceIn(0.0, 1.0) * 255).roundToInt().toByte(); bytes[i + 3] = 0xFF.toByte()
        floats[i] = l.c1.toFloat(); floats[i + 1] = l.c2.toFloat(); floats[i + 2] = l.c3.toFloat(); floats[i + 3] = 1f
    }
    return rgbaToBitmap(bytes, RAMP_PX, 1, Gamut.SRGB) to linearToBitmap(floats, RAMP_PX, 1)
}

@Composable
private fun Ramp(label: String, image: androidx.compose.ui.graphics.ImageBitmap) {
    Text(label, Modifier.padding(top = 8.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium)
    Canvas(Modifier.fillMaxWidth().height(56.dp).clip(SquircleShape(10.dp))) {
        drawImage(image, srcOffset = androidx.compose.ui.unit.IntOffset.Zero, srcSize = IntSize(RAMP_PX, 1), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Low)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Labelled(label: String, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(SquircleShape(12.dp))) { draw() }
        Text(label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall)
    }
}

/** Puts the window in wide colour when the screen has it and the person allows it. */
fun applyWindowGamut(activity: Activity?, wanted: Boolean): Boolean {
    activity ?: return false
    val wide = wanted && activity.resources.configuration.isScreenWideColorGamut
    val mode = if (wide) ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT else ActivityInfo.COLOR_MODE_DEFAULT
    if (activity.window.colorMode != mode) activity.window.colorMode = mode
    return wide
}
