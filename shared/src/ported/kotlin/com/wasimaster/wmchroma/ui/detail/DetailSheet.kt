// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/detail/DetailSheet.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.detail

import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.nowMillis
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import com.wasimaster.wmchroma.ui.kit.flightName
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.compat.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.runtime.withFrameNanos
import com.wasimaster.wmchroma.ui.kit.LocalFlightOrigin
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.compat.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.Pending
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.ReferenceColour
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Scale
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.Named
import com.wasimaster.wmchroma.ui.DetailTarget
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.FormatRow
import com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog
import com.wasimaster.wmchroma.ui.common.fits
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.shareText
import com.wasimaster.wmchroma.ui.common.shownFormats
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Image
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Share
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.wasimaster.wmchroma.ui.kit.FlightLabel
import com.wasimaster.wmchroma.ui.kit.Corners

/**
 * The swatch flying from where it was pressed to the sheet's header while the sheet slides up,
 * and back again as it slides away. [from] is where it set off (null when nothing flies); [to]
 * is where a flight home lands (null on the way up, which ends at the header's rest). [home] is
 * where the sheet's first swatch came from, kept while it is open. [box], [sheet] and [head] are
 * where the sheet's frame, the sheet and its header swatch were laid out, read as the flight draws.
 *
 * The hex and the name with a swatch can fly too, each a [Line] of its own.
 */
private class Flight {
    var from by mutableStateOf<Rect?>(null)
    var to by mutableStateOf<Rect?>(null)
    var home: Rect? = null
    /** The shape of the swatch at the far end from the header; null for a swatch's own squircle. */
    var shape: androidx.compose.ui.graphics.Shape? = null
    var homeShape: androidx.compose.ui.graphics.Shape? = null
    val progress = Animatable(0f)
    var box: LayoutCoordinates? = null
    var sheet: LayoutCoordinates? = null
    var head: LayoutCoordinates? = null

    val hex = Line()
    val name = Line()
    val lines = listOf(hex, name)

    /** Where the flying copy of [line] is drawn this frame, or null when it does not fly. */
    fun lineNow(line: Line, w: Float, h: Float): Rect? {
        if (line.words == null) return null
        val a = line.from ?: return null
        val b = line.to ?: restOf(line.at, w, h) ?: return null
        return lerp(a, b, progress.value)
    }

    /** Counts flights, so one cut short does not clear the one that took its place. */
    var flights = 0

    /** Whether the sheet was open when the target last changed. */
    var open = false

    /** Where [part] of the sheet is drawn this frame, drag and slide included. */
    fun nowOf(part: LayoutCoordinates?): Rect? {
        val b = box?.takeIf { it.isAttached } ?: return null
        val d = part?.takeIf { it.isAttached } ?: return null
        return b.localBoundingBoxOf(d, clipBounds = false)
    }

    /**
     * Where the flying copy is drawn this frame, in a [w] by [h] window, or null when none flies.
     * Until the sheet is laid out it waits where it set off, standing in for the swatch it hides.
     */
    fun now(w: Float, h: Float): Rect? {
        val a = from ?: return null
        val b = to ?: rest(w, h) ?: return a
        return lerp(a, b, progress.value)
    }

    /** True once the sheet and its header are laid out, so [rest] has an answer. */
    val placed: Boolean get() = sheet?.isAttached == true && head?.isAttached == true

    /** Where the header swatch will rest once the sheet is fully up, in a [w] by [h] window. */
    fun rest(w: Float, h: Float): Rect? = restOf(head, w, h)

    /** Where [part] of the sheet will rest once the sheet is fully up, in a [w] by [h] window. */
    fun restOf(part: LayoutCoordinates?, w: Float, h: Float): Rect? {
        val s = sheet?.takeIf { it.isAttached } ?: return null
        val d = part?.takeIf { it.isAttached } ?: return null
        val at = s.localPositionOf(d, Offset.Zero)
        val left = (w - s.size.width) / 2f
        val top = h - s.size.height
        return Rect(Offset(left + at.x, top + at.y), Size(d.size.width.toFloat(), d.size.height.toFloat()))
    }
}

/**
 * A line of text flying to or from the header's own: [words] is what it says (null when it does
 * not fly), going from [from] to [to] (null: the header line's rest) and from [inkFrom] to
 * [inkTo] ([Color.Unspecified]: the header's ink). [home] is the text the sheet opened from, and
 * [at] is where the header's line was laid out.
 */
private class Line {
    var words by mutableStateOf<String?>(null)
    var from: Rect? = null
    var to: Rect? = null
    var inkFrom = Color.Unspecified
    var inkTo = Color.Unspecified
    var home: FlightLabel? = null
    var at: LayoutCoordinates? = null
}

private fun lerp(a: Rect, b: Rect, p: Float): Rect {
    fun l(x: Float, y: Float) = x + (y - x) * p
    return Rect(l(a.left, b.left), l(a.top, b.top), l(a.right, b.right), l(a.bottom, b.bottom))
}

/**
 * One colour, everything about it: every format a tap from the clipboard, its nearest names
 * and library matches, where it fits, how it reads, its scale and harmonies, and the saved
 * colours like it. Drawn in the window itself (not a dialog window) so the tray and drags
 * stay live above it. Drag it down or press back to close.
 */
@Composable
fun DetailSheet() {
    val host = LocalHost.current
    val motion = LocalMotion.current
    val target = host.detail
    // Keep the last target while the sheet slides away.
    var shown by remember { mutableStateOf<DetailTarget?>(null) }
    if (target != null) shown = target
    // Registered only while open, so it is the newest back callback and runs before the nav
    // host's and any screen's below. One registered at start would lose to every callback a
    // screen or the nav host adds later, and back would leave the screen with the sheet still up.
    if (target != null) BackHandler { host.closeDetail() }
    val origin = LocalFlightOrigin.current
    val flight = remember { Flight() }
    // Flights can be turned off in settings; with motion reduced, nothing flies.
    val flies = !motion.reduced && host.prefs[com.wasimaster.wmchroma.settings.S.flights]
    // Named for what the person sees, as it is everywhere else, so it reads the same as the name
    // it opened from.
    val name = shown?.let { nameOf(it.colour) }
    val nameLine = shown?.let { name ?: Describe.plain(it.colour) }
    val measurer = rememberTextMeasurer()
    val nameStyle = nameStyle()
    val density = LocalDensity.current
    // Opened by a press on a swatch of this colour, the swatch flies up into the header as the
    // sheet rises, on the same spring, so both arrive together. Closed, it flies back down to
    // that swatch as the sheet falls away, from wherever the header is (or the copy, if the
    // sheet closes before it lands).
    LaunchedEffect(target) {
        val opened = !flight.open
        flight.open = target != null
        val w = flight.box?.size?.width?.toFloat() ?: 0f
        val h = flight.box?.size?.height?.toFloat() ?: 0f
        val inFlight = flight.now(w, h)
        val linesInFlight = flight.lines.map { flight.lineNow(it, w, h) }
        val home = flight.home
        val homeLabels = flight.lines.map { it.home }
        val says = listOf(shown?.let { Formats.Hex.write(it.colour, formatOptions(host.prefs)) }, nameLine)
        val n = ++flight.flights
        val from: Rect?
        val to: Rect?
        val words = arrayOfNulls<String>(flight.lines.size)
        if (target != null) {
            val away = origin?.take(target.colour.toArgb(), nowMillis())?.takeIf { flies }
            from = away?.swatch
            to = null
            flight.shape = away?.shape
            // Only text that reads as the header's own flies into it; anything else would turn
            // into other words on the way. A name can be long, so it also has to fit on one line
            // at both ends: a line cannot fly into two.
            val nameRoom = minOf(w, with(density) { SHEET_WIDTH.toPx() }) - with(density) { HEAD_BESIDE.toPx() }
            val labels = listOf(
                away?.label?.takeIf { it.words == says[0] },
                away?.name?.takeIf { it.words == says[1] && measurer.measure(it.words, nameStyle, softWrap = false, maxLines = 1).size.oneLine(it.bounds, nameRoom) },
            )
            flight.lines.forEachIndexed { i, line ->
                val label = labels[i]
                if (label != null) {
                    words[i] = label.words
                    line.from = label.bounds; line.to = null
                    line.inkFrom = label.ink; line.inkTo = Color.Unspecified
                }
                line.home = if (opened) label else null
            }
            // Only the swatch the sheet opened from is home: one opened from inside the sheet
            // has nowhere outside to go back to, and the swatch outside, no longer its home,
            // shows again where it was.
            flight.home = if (opened) from else null
            flight.homeShape = if (opened) flight.shape else null
            // What the sheet opened from goes up into it rather than being copied: it is not
            // drawn where it was while the sheet holds it.
            if (opened && away != null) origin?.lift(away, label = labels[0] != null, name = labels[1] != null) else origin?.land()
        } else {
            from = (inFlight ?: flight.nowOf(flight.head)).takeIf { home != null && host.detailFliesHome && flies }
            to = home
            flight.lines.forEachIndexed { i, line ->
                val label = homeLabels[i]
                val start = linesInFlight[i] ?: flight.nowOf(line.at)
                // Unless it has come to say something else, as a name can once the names have loaded.
                if (from != null && label != null && start != null && label.words == says[i]) {
                    words[i] = label.words
                    line.from = start; line.to = label.bounds
                    line.inkFrom = Color.Unspecified; line.inkTo = label.ink
                }
                line.home = null
            }
            flight.shape = flight.homeShape
            flight.home = null
            flight.homeShape = null
            // Nothing flies home: what was lifted shows again as the sheet goes.
            if (from == null) origin?.land()
        }
        // Set before anything suspends, so the header, composed in the same frame, knows a
        // copy is on its way to it.
        flight.from = from
        flight.to = to
        flight.lines.forEachIndexed { i, line -> line.words = words[i] }
        flight.progress.snapTo(0f)
        if (from == null) return@LaunchedEffect
        try {
            // The sheet is laid out a frame after it is asked for; past a few frames, nothing flies.
            var frames = 0
            while (to == null && !flight.placed && frames++ < 8) withFrameNanos { }
            if (to != null || flight.placed) flight.progress.animateTo(1f, motion.glide())
        } finally {
            if (flight.flights == n) {
                flight.from = null; flight.to = null
                for (line in flight.lines) line.words = null
                // Landed home: the swatch there takes over from the copy in the same frame.
                if (to != null) origin?.land()
            }
        }
    }
    AnimatedVisibility(target != null, enter = fadeIn(motion.fadeIn()), exit = fadeOut(motion.fadeOut())) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f))
                // Close and back already dismiss the sheet; a screen-wide button would only be noise.
                // Ahead of the clickable, so it clears the clickable's semantics too.
                .clearAndSetSemantics {}
                .clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                ) { host.closeDetail() },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize().onPlaced { flight.box = it }, contentAlignment = Alignment.BottomCenter) {
        val maxH = maxHeight * 0.9f
        AnimatedVisibility(
            target != null,
            enter = slideInVertically(motion.glide()) { it } + fadeIn(motion.fadeIn()),
            exit = slideOutVertically(motion.glide()) { it } + fadeOut(motion.fadeOut()),
        ) {
            shown?.let { t -> Sheet(t, name, maxH, flight) }
        }
        val from = flight.from
        val flying = shown
        if (from != null && flying != null) {
            val fill = flying.colour.shown()
            val cc = com.wasimaster.wmchroma.ui.kit.LocalChromaColors.current
            val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
            val home = flight.to
            val headShape = headShape()
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val r = flight.now(w, h) ?: return@Canvas
                val p = flight.progress.value
                // The pressed swatch's own corners at one end and the header tile's at the other,
                // each corner turning into its twin on the way, so the copy lands as the tile
                // itself (or as the swatch it left) rather than fading into it.
                fun corners(shape: androidx.compose.ui.graphics.Shape?, at: Rect) =
                    shape?.let { com.wasimaster.wmchroma.ui.kit.cornerRadii(it, at.size, layoutDirection, this) }
                        ?: com.wasimaster.wmchroma.ui.kit.cornerRadii(com.wasimaster.wmchroma.ui.kit.SquircleShape(12.dp), at.size, layoutDirection, this)!!
                val far = corners(flight.shape, home ?: from)
                val head = corners(headShape, r)
                val (a, b) = if (home == null) far to head else head to far
                val path = com.wasimaster.wmchroma.ui.kit.squirclePath(
                    r.size,
                    a[0] + (b[0] - a[0]) * p, a[1] + (b[1] - a[1]) * p, a[2] + (b[2] - a[2]) * p, a[3] + (b[3] - a[3]) * p,
                )
                translate(r.left, r.top) {
                    if (fill.alpha < 0.999f) drawPath(path, cc.checkerA)
                    drawPath(path, fill)
                }
            }
        }
        if (from != null) {
            val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
            FlyingLine(flight.hex, hexStyle(), LocalContentColor.current, flight, w, h)
            FlyingLine(flight.name, nameStyle, MaterialTheme.colorScheme.onSurfaceVariant, flight, w, h)
        }
    }
}

/** Whether words this size on one line are on one line at [at] too, whole, and would be in [room]. */
private fun IntSize.oneLine(at: Rect, room: Float): Boolean =
    // Wrapped or cut short, they are much narrower for their height than they are on one line.
    width in 1..room.toInt() && at.height * width < 1.5f * at.width * height

/**
 * One of the header's lines in flight: set in the header's type ([style]), scaled to the width it
 * has on the way, its ink turning as it goes to or from the header's own, [headInk].
 */
@Composable
private fun FlyingLine(line: Line, style: TextStyle, headInk: Color, flight: Flight, w: Float, h: Float) {
    val words = line.words ?: return
    var natural by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        BasicText(
            words,
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .onSizeChanged { natural = it }
                .graphicsLayer {
                    val r = flight.lineNow(line, w, h)
                    if (r == null || natural.width == 0) { alpha = 0f; return@graphicsLayer }
                    // Both ends are the same characters, so the widths alone say the scale.
                    val s = r.width / natural.width
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = s; scaleY = s
                    translationX = r.left
                    translationY = r.center.y - natural.height * s / 2f
                },
            style = style,
            maxLines = 1,
            softWrap = false,
            color = {
                val a = line.inkFrom.takeOrElse { headInk }
                val b = line.inkTo.takeOrElse { headInk }
                androidx.compose.ui.graphics.lerp(a, b, flight.progress.value)
            },
        )
    }
}

/** The header swatch's shape, which a flying swatch turns into on the way up. */
@Composable
private fun headShape(): androidx.compose.ui.graphics.Shape = SquircleShape(18.dp)

/** The header hex's type, which a flying hex is set in too. */
@Composable
private fun hexStyle() = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)

/** The header name's type, which a flying name is set in too. */
@Composable
private fun nameStyle() = MaterialTheme.typography.bodyMedium

/** The widest the sheet gets. */
private val SHEET_WIDTH = 640.dp

/** What the header keeps beside its lines: its own space (32dp), the swatch and the gap after it (92dp), and the close button (48dp). */
private val HEAD_BESIDE = 172.dp

/** [name] is the colour's nearest name, or null when names are off or not loaded yet. */
@Composable
private fun Sheet(t: DetailTarget, name: String?, maxH: androidx.compose.ui.unit.Dp, flight: Flight) {
    val host = LocalHost.current
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val offset = remember(t) { Animatable(0f) }
    val density = LocalDensity.current
    val closeAt = with(density) { 120.dp.toPx() }
    val title = stringResource(R.string.detail_title)
    Column(
        Modifier
            .onPlaced { flight.sheet = it }
            // A sheet stops at 640dp, as Material's do: past that it reads as a strip, not a sheet.
            .widthIn(max = SHEET_WIDTH)
            .fillMaxWidth()
            .heightIn(max = maxH)
            .offset { IntOffset(0, offset.value.roundToInt()) }
            .clip(RoundedCornerShape(topStart = Corners.of(28.dp), topEnd = Corners.of(28.dp)))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            // Swallows taps so they do not reach the scrim, without making the sheet one big button.
            .pointerInput(Unit) { detectTapGestures { } }
            .semantics { paneTitle = title }
            .navigationBarsPadding(),
    ) {
        // The handle and header follow the finger down; let go past the line and the sheet closes.
        Column(
            Modifier.fillMaxWidth().draggable(
                rememberDraggableState { d -> scope.launch { offset.snapTo((offset.value + d).coerceAtLeast(0f)) } },
                Orientation.Vertical,
                onDragStopped = { v ->
                    if (offset.value > closeAt || v > 1800f) host.closeDetail() else offset.animateTo(0f, motion.release())
                },
            ),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant))
            }
            Head(t, name, flight)
        }
        Body(t)
    }
}

@Composable
private fun Head(t: DetailTarget, name: String?, flight: Flight) {
    val host = LocalHost.current
    val p = host.prefs
    val c = t.colour
    val motion = LocalMotion.current
    // A swatch that flew in arrives at full size, so the copy hands over to it unseen; otherwise
    // it grows into place. The flight is known by the time this runs (see DetailSheet).
    val grow = remember(t) { Animatable(0.85f) }
    LaunchedEffect(t) { if (flight.from != null) grow.snapTo(1f) else grow.animateTo(1f, motion.lively()) }
    // Focus starts in the sheet, not on the screen it covers.
    val close = remember { FocusRequester() }
    LaunchedEffect(t) { runCatching { close.requestFocus() } }
    val hex = Formats.Hex.write(c, formatOptions(p))
    val nameLine = name ?: Describe.plain(c)
    // The lines beside it already say the hex and the name; the swatch speaks only when it adds something.
    val said = spoken(p, c, name).takeIf { it != nameLine && it != hex }
    Row(Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Swatch(
            c,
            Modifier.size(76.dp)
                .onPlaced { flight.head = it }
                // Hidden while its flying copy is on the way.
                .graphicsLayer { val s = grow.value; scaleX = s; scaleY = s; alpha = if (flight.from != null) 0f else 1f },
            headShape(),
            label = said,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                hex,
                Modifier.semantics { heading() }.flies(flight, flight.hex),
                style = hexStyle(),
            )
            Text(nameLine, Modifier.flies(flight, flight.name), style = nameStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(gamutText(c)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { host.closeDetail() }, Modifier.focusRequester(close)) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
    }
}

/** Where [line] rests in the header. Hidden while its flying copy is on the way. */
private fun Modifier.flies(flight: Flight, line: Line): Modifier =
    onPlaced { line.at = it }.graphicsLayer { alpha = if (flight.from != null && line.words != null) 0f else 1f }

private fun gamutText(c: Colour) = when (fits(c)) {
    com.wasimaster.wmchroma.engine.Gamut.SRGB -> R.string.detail_in_srgb
    com.wasimaster.wmchroma.engine.Gamut.DISPLAY_P3 -> R.string.detail_in_p3
    else -> R.string.detail_wider
}

@Composable
private fun Body(t: DetailTarget) {
    val host = LocalHost.current
    val p = host.prefs
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val c = t.colour
    var saving by remember { mutableStateOf(false) }
    val names = rememberNames()
    val o = formatOptions(p)
    val removed = stringResource(R.string.removed)
    val added = stringResource(R.string.tray_added)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { host.session.commit(c); host.closeDetail(flyHome = false); Wiring.pending.value = Pending.Go("pick") }, shape = Corners.pill) {
                Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.detail_edit))
            }
            OutlinedButton(onClick = { host.copy(Formats.Hex.write(c, o)); haptics.confirm() }, shape = Corners.pill) {
                Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.copy))
            }
            com.wasimaster.wmchroma.ui.common.TrayButton({ listOf(c) }, after = { haptics.click() }) { click ->
                OutlinedButton(onClick = click, shape = Corners.pill) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.tray_add_short))
                }
            }
            OutlinedButton(onClick = { saving = true }, shape = Corners.pill) {
                Icon(Icons.Outlined.LibraryAdd, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.save))
            }
            OutlinedButton(onClick = { shareText(context, shownFormats(p, names ?: com.wasimaster.wmchroma.engine.names.Names.Empty).joinToString("\n") { "${it.label}: ${it.write(c, o)}" }) }, shape = Corners.pill) {
                Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.share))
            }
            OutlinedButton(onClick = {
                val named = names?.nearest(c)?.firstOrNull()?.name
                val card = com.wasimaster.wmchroma.ui.files.colourCard(c, named)
                com.wasimaster.wmchroma.ui.files.shareFile(context, com.wasimaster.wmchroma.ui.files.OutFile("colour-" + Formats.Hex.write(c).drop(1) + ".png", "image/png", card), named ?: Formats.Hex.write(c))
                haptics.click()
            }, shape = Corners.pill) {
                Icon(Icons.Outlined.Image, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.share_card))
            }
            if (t.swatchId != null) OutlinedButton(onClick = { host.closeDetail(flyHome = false); host.change(removed) { host.store.deleteSwatch(t.swatchId) } }, shape = Corners.pill) {
                Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.delete))
            }
        }
        Section(R.string.formats)
        for ((i, f) in shownFormats(p, names ?: com.wasimaster.wmchroma.engine.names.Names.Empty).withIndex()) {
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            FormatRow(f.label, f.write(c, o))
        }
        Contrasts(c)
        ScaleRow(c)
        Harmonies(c)
        Names(c)
        Similar(c, t.swatchId)
    }
    if (saving) SaveToPaletteDialog(listOf(c)) { saving = false }
}

@Composable
private fun Section(title: Int) {
    Text(stringResource(title), Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Contrasts(c: Colour) {
    Section(R.string.detail_contrast)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (bg in listOf(Colour.White, Colour.Black)) {
            val w = Contrast.wcag(c, bg)
            val a = Contrast.apca(c, bg)
            val lc = kotlin.math.abs(a).toInt()
            // Read as one line: the card's ground is shown only by its colour, and "Aa" is not a word.
            val said = stringResource(
                R.string.detail_contrast_card,
                stringResource(if (bg == Colour.White) R.string.detail_on_white else R.string.detail_on_black),
                Contrast.wcagText(w).removeSuffix(":1"),
                stringResource(levelWord(Contrast.wcagLevel(w))),
                stringResource(levelWord(Contrast.wcagLevel(w, large = true))),
                lc,
            )
            Column(Modifier.weight(1f).clip(SquircleShape(14.dp)).background(bg.shown()).padding(12.dp).clearAndSetSemantics { contentDescription = said }) {
                Text("Aa", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold), color = c.shown())
                val ink = if (bg == Colour.White) Color(0xFF222222) else Color(0xFFEEEEEE)
                Text("${Contrast.wcagText(w)} · ${Contrast.wcagLevel(w)}", style = MaterialTheme.typography.labelLarge, color = ink)
                Text(stringResource(R.string.detail_contrast_large, Contrast.wcagLevel(w, large = true), lc), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.75f))
            }
        }
    }
}

/** What a WCAG level from [Contrast.wcagLevel] is called aloud. */
private fun levelWord(level: String) = when (level) {
    "AAA" -> R.string.detail_level_aaa
    "AA" -> R.string.detail_level_aa
    else -> R.string.detail_level_fail
}

@Composable
private fun ScaleRow(c: Colour) {
    val host = LocalHost.current
    val p = host.prefs
    val steps = remember(c) { Scale.tailwind(c) }
    val open = stringResource(R.string.open_details)
    val base = stringResource(R.string.detail_scale_base)
    Section(R.string.detail_scale)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (s in steps) {
            val spot = rememberFlightSpot()
            // The whole step, swatch and name, is the button, so it reads as one and is tall enough to hit.
            Column(
                Modifier.weight(1f)
                    .flightPress(spot, s.colour)
                    .clickable(role = Role.Button, onClickLabel = open) { host.openDetail(s.colour) }
                    .semantics { if (s.isBase) stateDescription = base },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Swatch(s.colour, Modifier.fillMaxWidth().height(if (s.isBase) 48.dp else 40.dp), SquircleShape(8.dp), label = spoken(p, s.colour, nameOf(s.colour)), spot = spot)
                Text(s.name, style = MaterialTheme.typography.labelSmall, color = if (s.isBase) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Harmonies(c: Colour) {
    val host = LocalHost.current
    val p = host.prefs
    val open = stringResource(R.string.open_details)
    Section(R.string.detail_harmonies)
    for ((rule, label) in listOf(Rule.COMPLEMENTARY to R.string.r_complementary, Rule.ANALOGOUS to R.string.r_analogous, Rule.TRIADIC to R.string.r_triadic, Rule.SPLIT to R.string.r_split)) {
        val list = remember(c, rule) { Harmony.of(c, rule) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.width(112.dp), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // The swatch stays 32dp tall; the button around it is the 48dp a finger needs.
                for (h in list) {
                    val spot = rememberFlightSpot()
                    Box(Modifier.weight(1f).heightIn(min = 48.dp).flightPress(spot, h).clickable(role = Role.Button, onClickLabel = open) { host.openDetail(h) }, contentAlignment = Alignment.Center) {
                        Swatch(h, Modifier.fillMaxWidth().height(32.dp), SquircleShape(8.dp), label = spoken(p, h, nameOf(h)), spot = spot)
                    }
                }
            }
        }
    }
}

@Composable
private fun Names(c: Colour) {
    val host = LocalHost.current
    val names = rememberNames() ?: return
    val near: List<Named> = remember(names, c) { names.nearest(c, 5) }
    val refs by rememberQuery(emptyList<ReferenceColour>(), c) { it.nearestReference(c, 5) }
    if (near.isEmpty() && refs.isEmpty()) return
    Section(R.string.detail_names)
    for (n in near) NearRow(n.name, null, n.colour, Difference.de2000(c, n.colour)) { host.openDetail(n.colour) }
    for (r in refs) NearRow(r.name, "${r.library}${if (r.code.isNotEmpty()) " · " + r.code else ""}", r.colour, Difference.de2000(c, r.colour)) { host.openDetail(r.colour) }
}

@Composable
private fun NearRow(name: String, sub: String?, colour: Colour, de: Double, onClick: () -> Unit) {
    val spot = rememberFlightSpot()
    Row(
        Modifier.fillMaxWidth().flightPress(spot, colour)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_details), onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Swatch(colour, Modifier.size(32.dp), SquircleShape(8.dp), spot = spot)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(name, Modifier.flightName(spot, name, LocalContentColor.current), style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("ΔE ${fixed(de, 1)}", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Similar(c: Colour, self: Long?) {
    val host = LocalHost.current
    val p = host.prefs
    val open = stringResource(R.string.open_details)
    val list by rememberQuery(emptyList<Swatch>(), c) { it.similar(c, 13).filter { s -> s.id != self }.take(12) }
    if (list.isEmpty()) return
    Section(R.string.detail_similar)
    // Each 40dp swatch sits in a 48dp button; the buttons touch, so the swatches stay about as far apart.
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
        for (s in list) {
            val spot = rememberFlightSpot()
            Box(Modifier.size(48.dp).flightPress(spot, s.colour).clickable(role = Role.Button, onClickLabel = open) { host.openDetail(s.colour, s.id) }, contentAlignment = Alignment.Center) {
                val near = nameOf(s.colour)
                Swatch(s.colour, Modifier.size(40.dp), SquircleShape(10.dp), label = spoken(p, s.colour, s.name.ifEmpty { near }), spot = spot)
            }
        }
    }
}
