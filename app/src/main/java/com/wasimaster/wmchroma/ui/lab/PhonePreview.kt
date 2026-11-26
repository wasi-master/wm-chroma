package com.wasimaster.wmchroma.ui.lab

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BatteryStd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashlightOff
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Mic
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoCamera
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Search
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SignalCellularAlt
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Wifi
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Notifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale

/** What the wallpaper preview shows over the picture. */
enum class WallView { PLAIN, HOME, LOCK }

/** An app as the home screen shows it: its name, its icon, and its one-colour icon where it has one. */
class LauncherApp(val label: String, val icon: ImageBitmap, val mono: ImageBitmap?)

/** The apps for the home screen preview: the phone's own dialer, messages, browser and camera in the dock, then others in the grid. */
class HomeApps(val dock: List<LauncherApp>, val grid: List<LauncherApp>)

/**
 * This phone's apps, read once off the main thread: the ones Android would open to call, text,
 * browse and take a photo go in the dock, as on most home screens, and the most recently
 * updated of the rest fill the grid. Nothing leaves the phone; the icons are only drawn here.
 */
@Composable
fun rememberHomeApps(gridCount: Int): HomeApps? {
    val context = LocalContext.current
    val apps by produceState<HomeApps?>(null, gridCount) {
        value = withContext(Dispatchers.IO) { runCatching { loadHomeApps(context.applicationContext, gridCount) }.getOrNull() }
    }
    return apps
}

private fun loadHomeApps(context: Context, gridCount: Int): HomeApps {
    val pm = context.packageManager
    val launchable = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
    val byPackage = launchable.associateBy { it.activityInfo.packageName }
    fun defaultFor(i: Intent): String? = runCatching {
        pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.takeIf { it != "android" && it in byPackage }
    }.getOrNull()
    val dockPackages = listOfNotNull(
        defaultFor(Intent(Intent.ACTION_DIAL)),
        defaultFor(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))),
        defaultFor(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org"))),
        defaultFor(Intent(MediaStore.ACTION_IMAGE_CAPTURE)),
    ).distinct()
    val size = (48 * context.resources.displayMetrics.density).toInt().coerceIn(96, 192)
    fun app(packageName: String): LauncherApp? = byPackage[packageName]?.let { r ->
        runCatching {
            val d = r.loadIcon(pm)
            val mono = if (Build.VERSION.SDK_INT >= 33) (d as? AdaptiveIconDrawable)?.monochrome?.let { bitmapOf(it, size, inset = true) } else null
            LauncherApp(r.loadLabel(pm).toString(), bitmapOf(d, size), mono)
        }.getOrNull()
    }
    val rest = launchable.map { it.activityInfo.packageName }.filter { it !in dockPackages }
        .sortedByDescending { runCatching { pm.getPackageInfo(it, 0).lastUpdateTime }.getOrDefault(0L) }
    // A dock of four, topped up from the rest where a default is missing.
    val dock = (dockPackages + rest).distinct().take(4)
    val grid = rest.filter { it !in dock }.take(gridCount)
    return HomeApps(dock.mapNotNull(::app), grid.mapNotNull(::app))
}

/** [d] drawn into a square bitmap; a monochrome layer drawn with the margin an adaptive icon keeps. */
private fun bitmapOf(d: Drawable, size: Int, inset: Boolean = false): ImageBitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    // An adaptive icon's layers are 108 units with the 72 in the middle shown.
    val pad = if (inset) -(size * 18 / 72) else 0
    d.setBounds(pad, pad, size - pad, size - pad)
    d.draw(c)
    return bmp.asImageBitmap()
}

/** The average colour of a part of [img], from fractions of its width and height. */
fun averageOf(img: ImageBitmap?, x0: Float, y0: Float, x1: Float, y1: Float): Color {
    val b = img?.asAndroidBitmap() ?: return Color.DarkGray
    var r = 0f; var g = 0f; var bl = 0f; var n = 0
    for (j in 0 until 8) for (i in 0 until 8) {
        val x = ((x0 + (x1 - x0) * (i + 0.5f) / 8) * (b.width - 1)).toInt().coerceIn(0, b.width - 1)
        val y = ((y0 + (y1 - y0) * (j + 0.5f) / 8) * (b.height - 1)).toInt().coerceIn(0, b.height - 1)
        val p = b.getPixel(x, y)
        r += (p shr 16 and 0xFF) / 255f; g += (p shr 8 and 0xFF) / 255f; bl += (p and 0xFF) / 255f; n++
    }
    return Color(r / n, g / n, bl / n)
}

/**
 * Lays its content out at the phone's full screen size ([w] by [h] pixels) and scales it down to
 * the space it is given, so text, icons and gaps sit where they would on the phone itself.
 */
fun Modifier.phoneScale(w: Int, h: Int): Modifier = layout { m, c ->
    val p = m.measure(Constraints.fixed(w, h))
    val width = if (c.hasBoundedWidth) c.maxWidth else w
    val scale = width.toFloat() / w
    layout(width, (h * scale).toInt()) {
        p.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
    }
}

/** The time as the status bar and lock screen show it: in the phone's 12 or 24 hour choice, without AM or PM. */
private fun timeText(context: Context): String =
    java.text.SimpleDateFormat(if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", Locale.getDefault()).format(Date())

private fun batteryLevel(context: Context): Int =
    runCatching { context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) }.getOrNull()?.takeIf { it in 0..100 } ?: 80

/** The status bar: the time at the left, signal, Wi-Fi and battery at the right, in [ink]. */
@Composable
private fun StatusBar(ink: Color, height: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val time = remember { timeText(context) }
    val battery = remember { batteryLevel(context) }
    Row(Modifier.fillMaxWidth().height(height).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(time, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Outlined.Wifi, null, Modifier.size(16.dp), tint = ink)
        Icon(Icons.Outlined.SignalCellularAlt, null, Modifier.padding(start = 4.dp).size(16.dp), tint = ink)
        Icon(Icons.Outlined.BatteryStd, null, Modifier.padding(start = 4.dp).size(16.dp), tint = ink)
        Text("$battery%", Modifier.padding(start = 2.dp), color = ink, fontSize = 13.sp)
    }
}

/** The gesture handle at the foot of the screen. */
@Composable
private fun GestureBar(ink: Color, height: androidx.compose.ui.unit.Dp) {
    Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        Box(Modifier.width(108.dp).height(4.dp).clip(CircleShape).background(ink.copy(alpha = 0.85f)))
    }
}

/** How a themed icon is drawn: its tile and its mark, from the palette, light or dark like the phone. */
private class Themed(val tile: Color, val mark: Color)

private fun themedOf(palette: List<Colour>, dark: Boolean): Themed {
    val lead = palette.maxByOrNull { it.oklch.c2 }?.oklch ?: Colour.oklch(0.6, 0.1, 250.0)
    val h = lead.c3.takeUnless { it.isNaN() } ?: 250.0
    val c = minOf(lead.c2, 0.12)
    fun col(l: Double, cc: Double) = Color(Colour.oklch(l, cc, h).mapped(Gamut.SRGB).toArgb())
    return if (dark) Themed(col(0.3, c * 0.5), col(0.88, c * 0.6)) else Themed(col(0.92, c * 0.35), col(0.32, c * 0.8))
}

/** One app's icon, plain or themed. */
@Composable
private fun AppIcon(app: LauncherApp, themed: Themed?, size: androidx.compose.ui.unit.Dp) {
    // An icon without a one-colour layer stays as it is when icons are themed, as on Android.
    if (themed != null && app.mono != null) {
        Box(Modifier.size(size).clip(CircleShape).background(themed.tile), contentAlignment = Alignment.Center) {
            Image(app.mono, null, Modifier.size(size), colorFilter = ColorFilter.tint(themed.mark))
        }
    } else Image(app.icon, null, Modifier.size(size))
}

private fun shadowed(ink: Color) = TextStyle(shadow = if (ink.luminance() > 0.5f) Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 4f) else null)

/**
 * The home screen over [picture]: status bar, the date at a glance, a grid of this phone's apps
 * with their names, the dock and the search bar, in ink that reads on the part of the wallpaper
 * under it, as the launcher itself chooses.
 */
@Composable
fun HomeOverlay(picture: ImageBitmap?, palette: List<Colour>, themedIcons: Boolean, columns: Int) {
    val density = LocalDensity.current
    val statusH = with(density) { WindowInsets.statusBars.getTop(this).toDp() }.coerceAtLeast(24.dp)
    val navH = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }.coerceAtLeast(16.dp)
    val apps = rememberHomeApps(columns * 2)
    val topInk = contentOn(averageOf(picture, 0f, 0f, 1f, 0.08f))
    val midInk = contentOn(averageOf(picture, 0f, 0.55f, 1f, 0.8f))
    val lowInk = contentOn(averageOf(picture, 0f, 0.85f, 1f, 1f))
    val themed = if (themedIcons) themedOf(palette, isSystemInDarkTheme()) else null
    val date = remember { java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd"), Locale.getDefault()).format(Date()) }
    Column(Modifier.fillMaxSize()) {
        StatusBar(topInk, statusH)
        Text(date, Modifier.padding(start = 28.dp, top = 20.dp), color = topInk, fontSize = 22.sp, style = shadowed(topInk))
        Spacer(Modifier.weight(1f))
        val icon = 56.dp
        apps?.grid?.chunked(columns)?.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                for (a in row) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AppIcon(a, themed, icon)
                    Text(a.label, Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp), color = midInk, fontSize = 12.sp, maxLines = 1, textAlign = TextAlign.Center, style = shadowed(midInk))
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)) {
            apps?.dock?.forEach { a -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { AppIcon(a, themed, icon) } }
            repeat(columns - (apps?.dock?.size ?: 0)) { Spacer(Modifier.weight(1f)) }
        }
        // The search bar, in the dark or light glass most launchers use.
        val glass = if (lowInk.luminance() > 0.5f) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.7f)
        Row(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(themed?.tile ?: glass).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ink = themed?.mark ?: lowInk
            Icon(Icons.Outlined.Search, null, Modifier.size(22.dp), tint = ink)
            Text(stringResource(R.string.wall_search), Modifier.padding(start = 12.dp).weight(1f), color = ink.copy(alpha = 0.8f), fontSize = 16.sp)
            Icon(Icons.Outlined.Mic, null, Modifier.size(22.dp), tint = ink)
        }
        Spacer(Modifier.height(8.dp))
        GestureBar(lowInk, navH)
    }
}

/**
 * The lock screen over [picture]: the clock, large and stacked or small at the top, the date,
 * a notification, and the shortcuts at the foot. The clock takes a palette colour that reads on
 * the wallpaper behind it, as Android tints its clock from the wallpaper's colours.
 */
@Composable
fun LockOverlay(picture: ImageBitmap?, palette: List<Colour>, bigClock: Boolean) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val statusH = with(density) { WindowInsets.statusBars.getTop(this).toDp() }.coerceAtLeast(24.dp)
    val navH = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }.coerceAtLeast(16.dp)
    val topInk = contentOn(averageOf(picture, 0f, 0f, 1f, 0.08f))
    val behindClock = averageOf(picture, 0.1f, 0.12f, 0.9f, 0.45f)
    val lowInk = contentOn(averageOf(picture, 0f, 0.85f, 1f, 1f))
    // A pale (or deep) tint of the palette colour that stands out most from what is behind the clock.
    val clock = remember(palette, behindClock) {
        val light = behindClock.luminance() < 0.4f
        val pick = palette.maxByOrNull { it.oklch.c2 }?.oklch
        if (pick == null) contentOn(behindClock)
        else Color(Colour.oklch(if (light) 0.9 else 0.28, minOf(pick.c2, if (light) 0.08 else 0.1), pick.c3.takeUnless { it.isNaN() } ?: 0.0).mapped(Gamut.SRGB).toArgb())
    }
    val time = remember { timeText(context) }
    val (hh, mm) = remember(time) { time.split(':', '.', limit = 2).let { (it.getOrNull(0) ?: "12").padStart(2, '0') to (it.getOrNull(1)?.take(2) ?: "00") } }
    val date = remember { java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd"), Locale.getDefault()).format(Date()) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            StatusBar(topInk, statusH)
            if (bigClock) {
                Text(date, Modifier.fillMaxWidth().padding(top = 28.dp), color = clock, fontSize = 18.sp, textAlign = TextAlign.Center, style = shadowed(clock))
                Text(
                    "$hh\n$mm", Modifier.fillMaxWidth().padding(top = 8.dp), color = clock, textAlign = TextAlign.Center,
                    style = TextStyle(fontSize = 150.sp, lineHeight = 132.sp, fontWeight = FontWeight.Normal), maxLines = 2,
                )
            } else {
                Text(time, Modifier.padding(start = 28.dp, top = 28.dp), color = clock, fontSize = 64.sp, fontWeight = FontWeight.Normal, style = shadowed(clock))
                Text(date, Modifier.padding(start = 30.dp), color = clock, fontSize = 16.sp, style = shadowed(clock))
            }
            Spacer(Modifier.weight(1f))
            // One notification, on the frosted card the lock screen uses.
            val card = if (lowInk.luminance() > 0.5f) Color(0xFF1E2023).copy(alpha = 0.82f) else Color(0xFFF4F5F7).copy(alpha = 0.9f)
            val cardInk = contentOn(card.copy(alpha = 1f))
            Row(Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(card).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(clock), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Notifications, null, Modifier.size(20.dp), tint = contentOn(clock))
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(stringResource(R.string.wall_notif_title), color = cardInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.wall_notif_body), color = cardInk.copy(alpha = 0.75f), fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(36.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = 28.dp).height(64.dp)) {
                ShortcutButton(Icons.Outlined.FlashlightOff, lowInk, Modifier.align(Alignment.CenterStart))
                Icon(Icons.Outlined.Lock, null, Modifier.align(Alignment.Center).size(28.dp), tint = lowInk)
                ShortcutButton(Icons.Outlined.PhotoCamera, lowInk, Modifier.align(Alignment.CenterEnd))
            }
            Spacer(Modifier.height(8.dp))
            GestureBar(lowInk, navH)
        }
    }
}

@Composable
private fun ShortcutButton(icon: androidx.compose.ui.graphics.vector.ImageVector, ink: Color, modifier: Modifier) {
    val fill = if (ink.luminance() > 0.5f) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f)
    Box(modifier.size(56.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp), tint = ink)
    }
}
