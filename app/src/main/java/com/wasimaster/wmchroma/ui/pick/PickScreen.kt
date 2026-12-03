package com.wasimaster.wmchroma.ui.pick

import android.content.ClipDescription
import android.content.ClipboardManager
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Okhsl
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.Slice
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourEntryDialog
import com.wasimaster.wmchroma.ui.common.CopyGlyph
import com.wasimaster.wmchroma.ui.common.FormatRow
import com.wasimaster.wmchroma.ui.common.TabScaffold
import com.wasimaster.wmchroma.ui.common.channelText
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.fits
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.rememberCopier
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.shownFormats
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightName
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.pickers.ChannelSlider
import com.wasimaster.wmchroma.ui.pickers.MathsWords
import com.wasimaster.wmchroma.ui.pickers.OkhslLightness
import com.wasimaster.wmchroma.ui.pickers.PlaneView
import com.wasimaster.wmchroma.ui.pickers.PlaneWords
import com.wasimaster.wmchroma.ui.pickers.SliceView
import com.wasimaster.wmchroma.ui.pickers.SliceWords
import com.wasimaster.wmchroma.ui.pickers.WheelView
import com.wasimaster.wmchroma.ui.pickers.WheelWords
import com.wasimaster.wmchroma.ui.pickers.GridPicker
import com.wasimaster.wmchroma.ui.pickers.hueOn
import com.wasimaster.wmchroma.ui.pickers.isAchromatic
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Redo
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Undo
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentPaste
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmchroma.ui.common.channelName
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Stable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.ui.kit.Corners
import kotlin.math.roundToInt

/** Spaces a slider set can show, with the label it is shown under. */
private val SLIDER_SPACES = listOf(
    "oklch" to Space.OKLCH, "oklab" to Space.OKLAB, "srgb" to Space.SRGB, "hsl" to Space.HSL, "hsv" to Space.HSV,
    "hwb" to Space.HWB, "lab" to Space.LAB, "lch" to Space.LCH, "hct" to Space.HCT, "p3" to Space.DISPLAY_P3,
)

@Composable
fun PickScreen(open: (String) -> Unit) {
    val host = LocalHost.current
    val p = host.prefs
    val session = host.session
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    var entering by remember { mutableStateOf(false) }

    val clipHasText = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        clipHasText.value = cm?.primaryClipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true
    }

    TabScaffold(stringResource(R.string.tab_pick), open, actions = {
        if (p[S.pasteChip] && clipHasText.value) IconButton(onClick = {
            val cm = context.getSystemService(ClipboardManager::class.java)
            val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            val c = Parse.colour(text) ?: Parse.all(text).firstOrNull()?.colour
            if (c != null) { session.commit(c); haptics.confirm(); host.remember(c, com.wasimaster.wmchroma.data.Source.PASTE) } else { haptics.reject(); host.say(context.getString(R.string.no_colour_in, text.take(40))) }
        }) { Icon(Icons.Outlined.ContentPaste, stringResource(R.string.paste)) }
        // A hold on either opens the history; see HoldCards.kt.
        UndoRedoButtons()
    }) {
        // Lazy, so a drag lays out and draws only the rows on screen: the slider sets and the
        // format list below the fold would otherwise re-measure their text on every frame.
        val names = rememberNames() ?: com.wasimaster.wmchroma.engine.names.Names.Empty
        val formats = shownFormats(p, names)
        val modelSpace = Picker.of(p[S.model]).space
        // Every chosen set keeps its row; the one the picker's own sliders already show folds
        // away inside it, so a switch of picker moves nothing below in a jump.
        val sliderSets = SLIDER_SPACES.filter { it.first in p[S.sliders] }
        val list = rememberLazyListState()
        val room = com.wasimaster.wmchroma.ui.common.LocalRoom.current
        // With room beside it, the picker stands on its own on the start side, sized to the
        // height, and the colour, its sliders and its values scroll beside it.
        if (room.split) {
            Row(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    // The chips row above the area takes ~64dp with its padding, and 16dp is kept
                    // under it; the area fits what is left and the sliders scroll up from below.
                    val areaMax = (maxHeight - 80.dp).coerceAtLeast(140.dp)
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) { Editor(areaMax) }
                }
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item("header") { Header(session.colour, onEdit = { entering = true }) }
                    item("recent") { Recent() }
                    items(sliderSets, key = { "sliders-" + it.first }) { (_, space) -> SliderSet(space, session.colour, shown = space != modelSpace) }
                    item("formats") {
                        Spacer(Modifier.height(16.dp))
                        Text(stringResource(R.string.formats), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    itemsIndexed(formats, key = { _, f -> "format-" + f.label }) { i, f ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        FormatRow(f.label, f.write(session.colour, formatOptions(p)))
                    }
                }
            }
            return@TabScaffold
        }
        // The hex and the name stay at the top of the list while the header goes up under them,
        // and when it has no room left to hold them a slim bar takes them over, with the swatch:
        // the colour being edited is in view wherever the list is.
        val density = LocalDensity.current
        val pin = remember(list, density) { HeaderPin(list, with(density) { BAR_PAD_Y.toPx() }) }
        val collapsed = pin.collapsed
        LaunchedEffect(pin, collapsed, motion) { pin.morph.animateTo(if (collapsed) 1f else 0f, motion.glide()) }
        // Upright on a tablet or an open foldable, the column stops at a width that still reads as one piece.
        val gutter = com.wasimaster.wmchroma.ui.common.sideGutter(room.width, 720.dp)
        Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = gutter, end = gutter, bottom = 24.dp)) {
            item("header") { Header(session.colour, onEdit = { entering = true }, pin = pin) }
            item("editor") { Column { Editor() } }
            item("recent") { Recent() }
            items(sliderSets, key = { "sliders-" + it.first }) { (_, space) -> SliderSet(space, session.colour, shown = space != modelSpace) }
            item("formats") {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.formats), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            itemsIndexed(formats, key = { _, f -> "format-" + f.label }) { i, f ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                FormatRow(f.label, f.write(session.colour, formatOptions(p)))
            }
        }
        // Clipped to the list, so what flies in from above its edge never shows over the top bar.
        if (pin.morphing) Box(Modifier.matchParentSize().clipToBounds()) { MiniBar(session.colour, pin, gutter) }
        }
    }
    if (entering) {
        ColourEntryDialog(
            initial = com.wasimaster.wmchroma.engine.format.Formats.Hex.write(session.committed),
            onDismiss = { entering = false },
            onColour = { session.commit(it); entering = false; haptics.confirm() },
        )
    }
}

/** The header's swatch as it is drawn, with the sliver of it the colour before keeps. */
private val SWATCH_WIDTH = 132.dp
private val SWATCH_HEIGHT = 104.dp
private val SWATCH_CORNER = 22.dp
private val SLIVER = 30.dp

/** The bar's swatch, and the space round what the bar holds. */
private val BAR_SWATCH_WIDTH = 56.dp
private val BAR_SWATCH_HEIGHT = 32.dp
private val BAR_SWATCH_CORNER = 10.dp
private val BAR_PAD_X = 16.dp
private val BAR_PAD_Y = 8.dp

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun mix(a: Offset, b: Offset, t: Float) = Offset(mix(a.x, b.x, t), mix(a.y, b.y, t))

private fun Offset.rounded() = IntOffset(x.roundToInt(), y.roundToInt())

/**
 * What keeps the colour's hex and name in view while the list scrolls. As the header goes up
 * they are held at the top of the list, [inset] under its edge, for as long as the header has
 * room beside its swatch to hold them ([push]). Past that the bar takes them over ([collapsed]),
 * flying its swatch, hex and name from where the header's were and back again ([morph]: 0 with
 * all of them in the header, 1 with all of them in the bar). The header says where its parts sit
 * ([place]), each measured from the header's own top corner.
 */
@Stable
private class HeaderPin(private val list: LazyListState, private val inset: Float) {
    var root: LayoutCoordinates? = null
    var swatchAt: LayoutCoordinates? = null

    /** The hex and the name together: where the header lays them out, and where they are held. */
    var blockAt: LayoutCoordinates? = null
    var heldAt: LayoutCoordinates? = null
    var hexAt: LayoutCoordinates? = null
    var nameAt: LayoutCoordinates? = null

    private var height by mutableIntStateOf(0)
    var swatch by mutableStateOf(Rect.Zero)
        private set

    /** The hex and the name together, as laid out: not yet held. */
    var block by mutableStateOf(Rect.Zero)
        private set

    /** The hex and the name, each within [block]. */
    var hex by mutableStateOf(Rect.Zero)
        private set
    var name by mutableStateOf(Rect.Zero)
        private set

    val measured: Boolean get() = swatch.height > 0f && block.height > 0f

    val morph = Animatable(if (list.firstVisibleItemIndex > 0) 1f else 0f)

    /** Whether the bar has any of the header's parts, on their way or arrived. */
    val morphing by derivedStateOf { morph.value > 0f }

    /** How far up the header has gone. Once it has left the list, as if it had only just left. */
    val scroll by derivedStateOf { if (list.firstVisibleItemIndex > 0) height else list.firstVisibleItemScrollOffset }

    /** How far down the header the hex and the name can be held: to the foot of the swatch. */
    private val room: Float get() = (swatch.bottom - block.bottom).coerceAtLeast(0f)

    /** How far down the header the hex and the name are held, with the header [scroll] up the list. */
    fun push(scroll: Int): Float = if (measured) (scroll + inset - block.top).coerceIn(0f, room) else 0f

    /** Whether the header has gone too far up to hold them, or has left the list. */
    val collapsed by derivedStateOf {
        list.firstVisibleItemIndex > 0 || (measured && list.firstVisibleItemScrollOffset + inset - block.top > room)
    }

    /** Reads again where the header's parts sit. The header calls it when any of them moves. */
    fun place() {
        val r = root?.takeIf { it.isAttached } ?: return
        height = r.size.height
        swatchAt?.takeIf { it.isAttached }?.let { swatch = r.localBoundingBoxOf(it, clipBounds = false) }
        blockAt?.takeIf { it.isAttached }?.let { block = r.localBoundingBoxOf(it, clipBounds = false) }
        val held = heldAt?.takeIf { it.isAttached } ?: return
        hexAt?.takeIf { it.isAttached }?.let { hex = held.localBoundingBoxOf(it, clipBounds = false) }
        nameAt?.takeIf { it.isAttached }?.let { name = held.localBoundingBoxOf(it, clipBounds = false) }
    }
}

/**
 * Keeps [content]'s place in the layout, but while [away] neither draws it nor lets it be
 * touched: something else is showing in its stead.
 */
@Composable
private fun StandIn(away: () -> Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints) }
        layout(placeables.maxOfOrNull { it.width } ?: constraints.minWidth, placeables.maxOfOrNull { it.height } ?: constraints.minHeight) {
            if (!away()) placeables.forEach { it.place(0, 0) }
        }
    }
}

/**
 * The swatch's corners on its way between the header and the bar. They follow its height: the
 * header's corners at the header's height, the bar's at the bar's.
 */
private class TravelCorners : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val small = with(density) { BAR_SWATCH_HEIGHT.toPx() }
        val large = with(density) { SWATCH_HEIGHT.toPx() }
        val k = ((size.height - small) / (large - small)).coerceIn(0f, 1f)
        return SquircleShape(BAR_SWATCH_CORNER + (SWATCH_CORNER - BAR_SWATCH_CORNER) * k).createOutline(size, layoutDirection, density)
    }
}

/**
 * The colour being edited, small, over the top of the list once the header can no longer hold
 * its hex and name in view. The bar comes down from the list's top edge with the gamut tag on it;
 * the swatch, the hex and the name come from where the header's are, and go back there when the
 * header has room for them again.
 */
@Composable
private fun MiniBar(colour: Colour, pin: HeaderPin, gutter: Dp) {
    val host = LocalHost.current
    val scheme = MaterialTheme.colorScheme
    val hex = Formats.Hex.write(colour, formatOptions(host.prefs))
    val name = nameOf(colour) ?: Describe.plain(colour)
    val old = host.session.old?.takeIf { it != colour }?.shown()
    val corners = remember(Corners.scale) { TravelCorners() }
    val hexStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
    val at = { pin.morph.value.coerceIn(0f, 1f) }
    Box(Modifier.fillMaxWidth()) {
        Surface(Modifier.matchParentSize().graphicsLayer { translationY = -size.height * (1f - at()) }, color = scheme.surface, shadowElevation = 3.dp) {}
        Layout(
            content = {
                Box(Modifier.clip(corners)) {
                    Swatch(colour, Modifier.matchParentSize(), RectangleShape, flightShape = corners)
                    // The colour before keeps its sliver while the swatch is still the header's.
                    if (old != null) Canvas(Modifier.matchParentSize()) {
                        val wide = size.width * (SLIVER / SWATCH_WIDTH) * (1f - at())
                        drawRect(old, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - wide else 0f, 0f), Size(wide, size.height))
                    }
                }
                Text(
                    hex, style = hexStyle, color = scheme.onSurface, maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = hexStyle.fontSize, stepSize = 1.sp),
                )
                Text(name, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box { GamutChip(colour) }
            },
            modifier = Modifier.padding(horizontal = gutter).padding(horizontal = BAR_PAD_X, vertical = BAR_PAD_Y),
        ) { measurables, constraints ->
            val t = if (pin.measured) at() else 1f
            val width = constraints.maxWidth
            val rtl = layoutDirection == LayoutDirection.Rtl
            val gap = 8.dp.roundToPx()
            val swatchWide = BAR_SWATCH_WIDTH.roundToPx()
            val swatchTall = BAR_SWATCH_HEIGHT.roundToPx()
            // Along the bar: the swatch, the hex at its own width, the name in what is left, the tag at the end.
            val chip = measurables[3].measure(Constraints(maxWidth = width))
            val hexX = swatchWide + 12.dp.roundToPx()
            val hexP = measurables[1].measure(Constraints(maxWidth = (width - hexX - gap - chip.width).coerceAtLeast(0)))
            val nameX = hexX + hexP.width + 10.dp.roundToPx()
            val nameRoom = (width - chip.width - gap - nameX).coerceAtLeast(0)
            // Where the header's own are now, seen from here: the header has gone up by its
            // scroll, and holds the hex and the name down it by their push.
            val scroll = if (t < 1f) pin.scroll else 0
            val header = Offset(-BAR_PAD_X.toPx(), -BAR_PAD_Y.toPx() - scroll)
            val held = header + Offset(pin.block.left, pin.block.top + pin.push(scroll))
            val swatchFrom = pin.swatch.translate(header)
            val hexFrom = pin.hex.translate(held)
            val nameFrom = pin.name.translate(held)
            // The swatch and the name's room change size on the way; the hex is scaled, below.
            val swatchP = measurables[0].measure(
                Constraints.fixed(mix(swatchFrom.width, swatchWide.toFloat(), t).roundToInt(), mix(swatchFrom.height, swatchTall.toFloat(), t).roundToInt()),
            )
            val nameP = measurables[2].measure(Constraints(maxWidth = mix(nameFrom.width, nameRoom.toFloat(), t).roundToInt()))
            val height = maxOf(swatchTall, hexP.height, nameP.height, chip.height)
            val drop = ((height + 2 * BAR_PAD_Y.roundToPx()) * (1f - t)).roundToInt()
            layout(width, height) {
                // From the start edge, whichever side that is.
                fun x(left: Int, wide: Int) = (if (rtl) width - left - wide else left).toFloat()
                fun y(tall: Int) = ((height - tall) / 2).toFloat()
                // The tag rides the bar down.
                chip.place(x(width - chip.width, chip.width).roundToInt(), y(chip.height).roundToInt() - drop)
                swatchP.place(mix(swatchFrom.topLeft, Offset(x(0, swatchWide), y(swatchTall)), t).rounded(), 1f)
                nameP.place(mix(nameFrom.topLeft, Offset(x(nameX, nameP.width), y(nameP.height)), t).rounded(), 2f)
                // The header's hex is the larger: this one sets off at that size, over the
                // header's own, and comes down to the bar's.
                val grown = if (hexP.width > 0 && hexFrom.width > 0f) hexFrom.width / hexP.width else 1f
                val setOff = Offset(hexFrom.left, hexFrom.center.y - hexP.height * grown / 2f)
                hexP.placeWithLayer(mix(setOff, Offset(x(hexX, hexP.width), y(hexP.height)), t).rounded(), 3f) {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = mix(grown, 1f, t)
                    scaleY = mix(grown, 1f, t)
                }
            }
        }
    }
}

/**
 * The colour itself, large, with its hex, its name, where it fits and how it reads on white and
 * black. Given a [pin], it holds the hex and the name in view as it scrolls, and hands them and
 * the swatch to the bar when it no longer can.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Header(colour: Colour, onEdit: () -> Unit, pin: HeaderPin? = null) {
    val host = LocalHost.current
    val p = host.prefs
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    val name = nameOf(colour)
    val format = copyFormat(p)
    val text = format.write(colour, formatOptions(p))
    val hex = com.wasimaster.wmchroma.engine.format.Formats.Hex.write(colour, formatOptions(p))
    val spokenText = spoken(p, colour, name)
    // Each part the bar flies says where it sits, and steps aside while the bar has it.
    fun Modifier.marks(set: HeaderPin.(LayoutCoordinates) -> Unit): Modifier =
        if (pin == null) this else onGloballyPositioned { pin.set(it); pin.place() }
    val away = { pin?.morphing == true }
    // Holding the swatch opens its details, and its hex and name fly up with it.
    val spot = com.wasimaster.wmchroma.ui.kit.rememberFlightSpot()
    Row(Modifier.marks { root = it }.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val outside = fits(colour) != Gamut.SRGB
        // The colour came from: a sliver beside the new one, tap to go back. The pair always
        // takes the same width, so nothing below moves when the sliver comes and goes.
        val old = host.session.old?.takeIf { it != colour }
        val oldLabel = old?.let { stringResource(R.string.previous_colour_said, spoken(p, it, nameOf(it))) }
        val backLabel = stringResource(R.string.previous_colour_back)
        // A pick hands over: the colour that was showing shrinks into the old slot, the one
        // there slides out to the left, and the new colour comes in from the right.
        val shown = remember { arrayOf<Colour?>(colour) }
        val leaving = remember { mutableStateOf<Colour?>(null) }
        val t = remember { androidx.compose.animation.core.Animatable(1f) }
        val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
        val lastOld = remember { arrayOf<Colour?>(old) }
        LaunchedEffect(old) {
            val before = shown[0]
            leaving.value = lastOld[0]
            lastOld[0] = old
            if (old != null && old == before && !motion.still) {
                t.snapTo(0f)
                t.animateTo(1f, androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            }
            leaving.value = null
        }
        LaunchedEffect(colour) { shown[0] = colour }
        // The effect above starts only after this frame is drawn, so on the frame the pick lands
        // the handover's start is worked out here: without it that one frame would show the end
        // state, then jump back to the start and play, as if the two colours swapped.
        val pending = old != lastOld[0]
        val k = if (pending && old != null && old == shown[0] && !motion.still) 0f else t.value
        val sliver = SLIVER; val full = SWATCH_WIDTH
        fun lerp(a: androidx.compose.ui.unit.Dp, b: androidx.compose.ui.unit.Dp) = a + (b - a) * k
        StandIn(away, Modifier.marks { swatchAt = it }) {
            Box(Modifier.size(width = full, height = SWATCH_HEIGHT).coachTarget("pick-swatch").clip(SquircleShape(SWATCH_CORNER))) {
                val out = (if (pending) lastOld[0] else leaving.value)?.takeIf { k < 1f && it != old }
                if (out != null) Box(Modifier.offset(x = lerp(0.dp, -sliver)).width(sliver).fillMaxHeight().background(out.shown()))
                if (old != null) Box(
                    Modifier.offset(x = lerp(sliver, 0.dp)).width(lerp(full - sliver, sliver)).fillMaxHeight().background(old.shown())
                        .clickable(role = Role.Button, onClickLabel = backLabel) { if (host.session.colour == host.session.committed) host.session.undo() else host.session.commit(old) }
                        .semantics { contentDescription = oldLabel.orEmpty() },
                )
                SplitSwatch(
                    colour, outside,
                    Modifier
                        .offset(x = if (old != null) lerp(full, sliver) else 0.dp)
                        .width(if (old != null) full - sliver else full).fillMaxHeight()
                        .dropTarget("editor") { o, _ -> host.session.commit(o.colour) }
                        .combinedClickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, format.label), onLongClickLabel = stringResource(R.string.detail_title), onLongClick = { host.openDetail(colour) }) { copy(text); copies++; host.remember(colour, com.wasimaster.wmchroma.data.Source.EDITOR) },
                    spokenText,
                    spot,
                    square = old != null,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            val gap = 6.dp
            // The hex and the name are held at the top of the list while the header goes up
            // under them. They come down over the tags, so a press on the two is theirs alone.
            val held = if (pin == null) Modifier else Modifier
                .marks { blockAt = it }.zIndex(1f)
                .offset { IntOffset(0, pin.push(pin.scroll).roundToInt()) }
                .marks { heldAt = it }.pointerInput(Unit) {}
            Column(held) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StandIn(away, Modifier.weight(1f, fill = false).marks { hexAt = it }) { HexText(colour, hex, onEdit, Modifier.flightLabel(spot, hex, MaterialTheme.colorScheme.onSurface)) }
                    // The bar has no buttons: they fade as it takes the hex from beside them.
                    Row(Modifier.graphicsLayer { alpha = 1f - (pin?.morph?.value ?: 0f).coerceIn(0f, 1f) }, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.Edit, stringResource(R.string.entry_title), Modifier.size(20.dp)) }
                        val copyLabel = stringResource(R.string.copy_value, format.label)
                        CopyHoldButton(
                            colour, copies, copyLabel,
                            onCopy = { copy(text); copies++; host.remember(colour, com.wasimaster.wmchroma.data.Source.EDITOR) },
                            onCopied = { copies++; host.remember(colour, com.wasimaster.wmchroma.data.Source.EDITOR) },
                        )
                    }
                }
                StandIn(away, Modifier.marks { nameAt = it }) { NameText(colour, Modifier.flightName(spot, name ?: Describe.plain(colour), MaterialTheme.colorScheme.onSurfaceVariant)) }
            }
            Spacer(Modifier.height(gap))
            // The tags slide in under the hex and the name as those are held: cut off where they meet.
            val under = if (pin == null) Modifier else Modifier.drawWithContent {
                val cut = pin.push(pin.scroll) - gap.toPx()
                if (cut <= 0f) drawContent() else if (cut < size.height) clipRect(top = cut) { this@drawWithContent.drawContent() }
            }
            // One line that never wraps, so the header keeps its height whatever the tag says.
            Row(
                Modifier.heightIn(min = 30.dp).then(under).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GamutChip(colour)
                if (p[S.pickContrast] == "compact") ContrastChip(colour)
            }
        }
    }
    if (p[S.pickContrast] == "cards") ContrastStrip(colour)
}

/** The backgrounds the contrast readout measures against, as chosen in settings. */
@Composable
private fun contrastBackgrounds(): List<Colour> {
    val p = LocalHost.current.prefs
    val surface = MaterialTheme.colorScheme.surface
    return when (p[S.contrastBg]) {
        "white" -> listOf(Colour.White)
        "black" -> listOf(Colour.Black)
        "surface" -> listOf(Colour.fromArgb(surface.toArgb()))
        else -> listOf(Colour.White, Colour.Black)
    }
}

/**
 * The colour, and when it lies outside sRGB, its right half shows what hex and rgb() will give:
 * the nearest colour inside sRGB. Side by side, the loss can be judged before copying.
 */
@Composable
private fun SplitSwatch(colour: Colour, outside: Boolean, modifier: Modifier, label: String, spot: com.wasimaster.wmchroma.ui.kit.FlightSpot, square: Boolean = false) {
    // Square-edged when it sits beside the old colour: the pair is rounded as one. A flight to
    // the detail sheet sets off in the shape that shows, rounded only on the pair's outer side,
    // and the whole of it, the sRGB half too, goes up with it.
    val shape = if (square) androidx.compose.ui.graphics.RectangleShape else SquircleShape(22.dp)
    val flightShape = if (square) com.wasimaster.wmchroma.ui.kit.CornerSquircle(0.dp, 22.dp, 22.dp, 0.dp) else shape
    Box(modifier.flightSwatch(spot, flightShape)) {
        Swatch(colour, Modifier.matchParentSize(), shape, label = label, spot = spot, flightShape = flightShape)
        if (outside) {
            val clipped = colour.mapped(Gamut.SRGB).shown()
            Box(Modifier.matchParentSize().clip(shape)) {
                Canvas(Modifier.matchParentSize()) {
                    drawRect(clipped, topLeft = androidx.compose.ui.geometry.Offset(size.width / 2, 0f), size = androidx.compose.ui.geometry.Size(size.width / 2, size.height))
                }
                Text(
                    "sRGB", Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    style = MaterialTheme.typography.labelSmall, color = com.wasimaster.wmchroma.ui.kit.contentOn(clipped),
                )
            }
        }
    }
}

/** "Aa" in the colour on the backgrounds the person chose, with the measure they chose. */
@Composable
private fun ContrastStrip(colour: Colour) {
    val c = remember(colour) { measured(colour) }
    val p = LocalHost.current.prefs
    val bgs = contrastBackgrounds()
    val method = p[S.contrastMethod]
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (bg in bgs) {
            val wcag = Contrast.wcag(c, bg)
            val apca = Contrast.apca(c, bg)
            val cc = LocalChromaColors.current
            val pass = when (method) {
                "apca" -> kotlin.math.abs(apca) >= 60
                else -> wcag >= 4.5
            }
            val wcagLine = if (method != "apca") Contrast.wcagText(wcag) + " " + Contrast.wcagLevel(wcag) else null
            val apcaLine = if (method != "wcag") "Lc " + kotlin.math.abs(apca).toInt() else null
            val ink = if (bg.oklch.c1 > 0.5) androidx.compose.ui.graphics.Color(0xFF222222) else androidx.compose.ui.graphics.Color(0xFFEEEEEE)
            // Read as one sentence: "Aa" alone is spelt out, and the dot says pass or fail by colour only.
            val on = stringResource(
                when (bg) {
                    Colour.White -> R.string.aa_on_white
                    Colour.Black -> R.string.aa_on_black
                    else -> R.string.aa_on_surface
                },
            )
            val said = stringResource(R.string.aa_said, on, listOfNotNull(wcagLine, apcaLine).joinToString(", "), stringResource(if (pass) R.string.aa_pass else R.string.aa_fail))
            Row(
                Modifier.weight(1f).clip(SquircleShape(12.dp)).background(bg.shown()).padding(horizontal = 12.dp, vertical = 8.dp)
                    .clearAndSetSemantics { contentDescription = said },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Aa", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = c.shown())
                Spacer(Modifier.width(10.dp))
                // One measure per line: side by side they overflow a half-width chip.
                Column(Modifier.weight(1f)) {
                    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                    for (line in listOfNotNull(wcagLine, apcaLine)) Text(line, style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                // A tick or a cross, so the result does not rest on telling green from red.
                Icon(if (pass) Icons.Outlined.Check else Icons.Outlined.Close, null, Modifier.size(14.dp), tint = if (pass) cc.pass else cc.fail)
            }
        }
    }
}

/**
 * The ways to pick, in the order the chips show them: the familiar ones first, the specialist
 * planes last. Each brings the sliders of its own model; the grid brings none. Two are OKLCH cut
 * the other ways ([slice]): hue across, with chroma or lightness up. Okhsl, which is no space of
 * the app's, brings a slider for the lightness its plane holds still, and OKLCH's under it.
 */
internal enum class Picker(val id: String, @androidx.annotation.StringRes val label: Int, val plane: Plane?, val space: Space?, val slice: Slice? = null) {
    WHEEL("wheel", R.string.p_wheel, null, Space.HSV),
    SQUARE("hsv", R.string.p_square, Plane.HSV, Space.HSV),
    SPECTRUM("spectrum", R.string.p_spectrum, Plane.SPECTRUM, Space.HSL),
    GRID("grid", R.string.p_grid, null, null),
    RGB("rgb", R.string.p_rgb, null, Space.SRGB),
    HSL("hsl", R.string.p_hsl, Plane.HSL, Space.HSL),
    OKHSV("okhsv", R.string.p_okhsv, Plane.OKHSV, Space.OKLCH),
    OKHSL("okhsl", R.string.pk2_okhsl, Plane.OKHSL, Space.OKLCH),
    OKLCH("oklch", R.string.p_oklch, Plane.OKLCH, Space.OKLCH),
    HUE_CHROMA("hue-chroma", R.string.p_hue_chroma, null, Space.OKLCH, Slice.LIGHTNESS),
    HUE_LIGHTNESS("hue-lightness", R.string.p_hue_lightness, null, Space.OKLCH, Slice.CHROMA),
    LCH("lch", R.string.p_lch, Plane.LCH, Space.LCH),
    HCT("hct", R.string.p_hct, Plane.HCT, Space.HCT),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: WHEEL
    }
}

@Composable
private fun Editor(areaMaxHeight: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified) {
    val session = LocalHost.current.session
    PickerPanel(session.colour, session.committed, session.hue, onHue = { session.hue = it }, onPreview = { session.preview(it) }, onCommit = { session.commit(it) }, tour = true, areaMaxHeight = areaMaxHeight)
}

/**
 * Pick's picker on its own: the chips for the way to pick, its area and its sliders, working on
 * [colour] (with [committed] as the colour before a drag, for the hue detents). Used by Pick and
 * by the Lab's colour chooser, so both pick the same way. [aspect] sets the area's shape.
 * [allowAlpha] false keeps the opacity slider away even where settings would show it.
 */
@Composable
fun PickerPanel(
    colour: Colour,
    committed: Colour,
    hue: Double,
    onHue: (Double) -> Unit,
    onPreview: (Colour) -> Unit,
    onCommit: (Colour) -> Unit,
    aspect: Float = 1.2f,
    tour: Boolean = false,
    areaMaxHeight: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
    allowAlpha: Boolean = true,
) {
    val host = LocalHost.current
    val p = host.prefs
    val haptics = rememberHaptics()
    val picker = Picker.of(p[S.model])
    val describe: (Colour) -> String = { Describe.plain(it) }
    // The chosen picker's chip is always in sight, even in a sheet that opens on the last one.
    val chips = com.wasimaster.wmchroma.ui.common.rememberChipFocus(picker)
    com.wasimaster.wmchroma.ui.common.ChipRow(Modifier.padding(vertical = 4.dp).then(if (tour) Modifier.coachTarget("picker-chips") else Modifier), padding = 12.dp, state = chips.scroll) {
        // The two hue graphs are out of the row until settings ask for them; one chosen there as the picker shows regardless.
        for (pk in Picker.entries) if (pk.slice == null || pk == picker || p[S.hueGraphs]) {
            FilterChip(selected = pk == picker, onClick = { if (pk != picker) { p[S.model] = pk.id; haptics.tick() } }, label = { Text(stringResource(pk.label)) }, modifier = with(chips) { Modifier.chip(pk) })
        }
    }
    // Every picker's area has the same shape, so switching between them moves nothing below.
    // Where height is short (a phone on its side), the area is held to [areaMaxHeight] and centred.
    val area = (if (areaMaxHeight == androidx.compose.ui.unit.Dp.Unspecified) Modifier else Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = areaMaxHeight * aspect + 32.dp))
        .padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(aspect).then(if (tour && picker != Picker.RGB) Modifier.coachTarget("pick-area") else Modifier)
    PickerArea(picker, colour, hue, area) { pk, handoff ->
        val plane = pk.plane
        val slice = pk.slice
        when {
            slice != null -> SliceView(
                slice = slice, space = Space.OKLCH, colour = colour, fallbackHue = hue,
                words = SliceWords(
                    stringResource(if (slice == Slice.CHROMA) R.string.slice_name_hl else R.string.slice_name_hc),
                    stringResource(R.string.plane_lighter), stringResource(R.string.plane_darker),
                    stringResource(R.string.plane_more), stringResource(R.string.plane_less),
                    stringResource(R.string.wheel_hue_up), stringResource(R.string.wheel_hue_down),
                ),
                describe = describe, modifier = Modifier.fillMaxSize(),
                outlines = if (p[S.fence]) listOf(Gamut.SRGB) else emptyList(), useP3 = p[S.fenceP3],
                handoff = handoff,
                // The hue is picked here, so the editor keeps it for when the colour goes grey.
                onChange = { c -> onHue(c.c3); onPreview(c) },
                onCommit = { c -> onHue(c.c3); onCommit(c) },
            )
            plane != null -> {
                // Okhsl has hue across, so as on the cuts above the hue picked is kept, and a grey
                // takes the kept one for its thumb to sit at. One view for every plane, so a
                // switch to it or from it morphs as the others do.
                val okhsl = plane == Plane.OKHSL
                val picked: (Colour) -> Colour = { c ->
                    if (!okhsl) c else {
                        val h = c.oklch.c3
                        if (!h.isNaN()) onHue(h)
                        // A pinch gives back the colour it was handed: the grey, then, not its stand-in.
                        if (c == withHue(committed, h)) committed else c
                    }
                }
                val more = stringResource(R.string.plane_more)
                val less = stringResource(R.string.plane_less)
                PlaneView(
                    plane = plane, hue = plane.fixedOf(colour, hue), colour = if (okhsl) withHue(colour, hue) else colour,
                    words = PlaneWords(
                        stringResource(if (okhsl) R.string.pk2_okhsl_plane else R.string.plane_name),
                        // On Okhsl up is more vivid, not lighter, and across is the hue.
                        if (okhsl) more else stringResource(R.string.plane_lighter), if (okhsl) less else stringResource(R.string.plane_darker),
                        if (okhsl) stringResource(R.string.wheel_hue_up) else more, if (okhsl) stringResource(R.string.wheel_hue_down) else less,
                        stringResource(R.string.plane_whole),
                        outside = stringResource(R.string.plane_outside),
                    ),
                    describe = describe, modifier = Modifier.fillMaxSize(),
                    showFence = p[S.fence], useP3 = p[S.fenceP3],
                    handoff = handoff,
                    onChange = { onPreview(picked(it)) },
                    onCommit = { onCommit(picked(it)) },
                )
            }
            pk == Picker.WHEEL -> WheelView(
                colour = colour, fallbackHue = hue,
                words = WheelWords(stringResource(R.string.wheel_name), stringResource(R.string.plane_more), stringResource(R.string.plane_less), stringResource(R.string.wheel_hue_up), stringResource(R.string.wheel_hue_down)),
                describe = describe, modifier = Modifier.fillMaxSize(),
                handoff = handoff,
                onChange = onPreview,
                onCommit = onCommit,
            )
            pk == Picker.GRID -> GridPicker(colour, describe, Modifier.fillMaxSize(), onPreview = onPreview, onPick = onCommit)
        }
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        OkhslSlider(picker == Picker.OKHSL, colour, hue, onHue, onPreview, onCommit)
        ModelSliders(picker.space, colour, committed, hue, onHue, onPreview, onCommit)
        // Opacity is out of the way until asked for, or until the colour is see-through.
        if (allowAlpha && (p[S.showAlpha] || colour.alpha < 0.999)) {
            val alphaName = channelName(colour.space, 3)
            ChannelSlider(
                colour, 3, stringResource(R.string.ch_alpha), channelText(colour.space, 3, colour.alpha),
                spokenLabel = alphaName, editLabel = stringResource(R.string.slider_type_value, alphaName),
                maths = mathsWords(),
                onChange = onPreview, onCommit = onCommit,
            )
        }
    }
}

/** [c], or if it is a grey, black or white, the same colour in OKLCH at [hue]. */
private fun withHue(c: Colour, hue: Double): Colour = c.oklch.let { if (it.c3.isNaN()) it.copy(c3 = hue) else c }

/** What a screen reader calls the signs of a sum typed as a slider's value. */
@Composable
internal fun mathsWords() = MathsWords(
    stringResource(R.string.pk2_plus), stringResource(R.string.pk2_minus), stringResource(R.string.pk2_times),
    stringResource(R.string.pk2_over), stringResource(R.string.pk2_open), stringResource(R.string.pk2_close),
)

/**
 * The hue and saturation Okhsl's lightness slider holds still. They are read off the colour, but
 * black and white have neither: so for as long as the colour is the last one the slider [made],
 * they stay as they were, and a drag to black and back brings the same colour back.
 */
private class OkhslHold {
    var made: Colour? = null
    private var axis = OkhslLightness(0.0, 0.0)

    fun axis(colour: Colour, hue: Double): OkhslLightness {
        if (made == null || made != colour.copy(alpha = 1.0)) {
            made = null
            axis = OkhslLightness(withHue(colour, hue).oklch.c3, Okhsl.of(colour).first)
        }
        return axis
    }
}

/** The lightness Okhsl's plane holds still, as a slider under it; folded away under any other picker. */
@Composable
private fun OkhslSlider(shown: Boolean, colour: Colour, hue: Double, onHue: (Double) -> Unit, onPreview: (Colour) -> Unit, onCommit: (Colour) -> Unit) {
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    val hold = remember { OkhslHold() }
    androidx.compose.animation.AnimatedVisibility(
        shown,
        enter = androidx.compose.animation.fadeIn(motion.fadeIn()) + androidx.compose.animation.expandVertically(motion.glide()),
        exit = androidx.compose.animation.fadeOut(motion.fadeOut()) + androidx.compose.animation.shrinkVertically(motion.glide()),
    ) {
        val name = stringResource(R.string.pk2_okhsl_lightness)
        val inOklch = colour.oklch
        // OKLCH's lightness is a percentage with one place too, so it is written and read the same.
        ChannelSlider(
            inOklch, 0, stringResource(R.string.pk2_okhsl_light), channelText(Space.OKLCH, 0, Okhsl.lightness(colour)),
            spokenLabel = name, editLabel = stringResource(R.string.slider_type_value, name),
            scale = com.wasimaster.wmchroma.ui.common.channelScale(Space.OKLCH, 0),
            axis = hold.axis(colour, hue), maths = mathsWords(),
            onChange = { c -> hold.made = c.copy(alpha = 1.0); onHue(c.c3); onPreview(c) },
            onCommit = { c -> hold.made = c.copy(alpha = 1.0); onHue(c.c3); onCommit(c) },
        )
    }
}

/**
 * One set of sliders, for the model of the picker above, in that model's own order: H S V under
 * the square, L C H under OKLCH. Other models' sets are opt-in, in settings. A picker of another
 * model turns each slider into the new one's in its place, the thumbs travelling; the grid has
 * none, so they fold away under it and unfold again after.
 */
@Composable
private fun ModelSliders(
    model: Space?,
    colour: Colour,
    committed: Colour,
    hue: Double,
    onHue: (Double) -> Unit,
    onPreview: (Colour) -> Unit,
    onCommit: (Colour) -> Unit,
) {
    val p = LocalHost.current.prefs
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    val tray by com.wasimaster.wmchroma.ui.common.rememberQuery(emptyList<com.wasimaster.wmchroma.data.Swatch>()) { it.swatches(it.trayId) }
    // Kept while the sliders fold away, so they leave showing what they showed.
    val last = remember { arrayOfNulls<Space>(1) }
    if (model != null) last[0] = model
    androidx.compose.animation.AnimatedVisibility(
        model != null,
        enter = androidx.compose.animation.fadeIn(motion.fadeIn()) + androidx.compose.animation.expandVertically(motion.glide()),
        exit = androidx.compose.animation.fadeOut(motion.fadeOut()) + androidx.compose.animation.shrinkVertically(motion.glide()),
    ) {
        val space = last[0] ?: return@AnimatedVisibility
        Column {
            val inSpace = colour.to(space).let { s -> if (space.hueIndex >= 0 && s[space.hueIndex].isNaN()) s.with(space.hueIndex, hue) else s }
            val anchorHue = if (space.hueIndex >= 0) committed.to(space)[space.hueIndex].takeIf { !it.isNaN() } ?: hue else 0.0
            val detents = remember(p[S.detents], p[S.detentStep], p[S.detentPalette], space, anchorHue, tray) {
                if (!p[S.detents] || space.hueIndex < 0) emptyList()
                else hueDetents(space, p[S.detentStep], anchorHue, if (p[S.detentPalette]) tray.map { it.colour } else emptyList())
            }
            for (i in 0..2) {
                val isHue = i == space.hueIndex
                val spokenName = channelName(space, i)
                ChannelSlider(
                    inSpace, i, space.channels[i].id.take(1).uppercase(), channelText(space, i, inSpace[i], p[S.precision]),
                    spokenLabel = spokenName, editLabel = stringResource(R.string.slider_type_value, spokenName),
                    detents = if (isHue) detents else emptyList(), detentPull = if (isHue) 3.0 else 0.0,
                    trackColour = if (isHue) hueTrack(space, inSpace) else inSpace,
                    scale = com.wasimaster.wmchroma.ui.common.channelScale(space, i),
                    maths = mathsWords(),
                    onChange = { c -> if (isHue) onHue(c[i]); onPreview(c) },
                    onCommit = { c -> if (isHue) onHue(c[i]); onCommit(c) },
                )
            }
        }
    }
}

/** The colours most recently picked, kept, copied or captured, newest first: one tap to use again. */
@Composable
private fun Recent() {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val recent by com.wasimaster.wmchroma.ui.common.rememberQuery(emptyList<com.wasimaster.wmchroma.data.HistoryItem>()) { it.history(40) }
    val colours = remember(recent) { recent.map { it.colour }.distinctBy { com.wasimaster.wmchroma.engine.format.Formats.Hex.write(it) }.take(12) }
    if (colours.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(stringResource(R.string.recent_colours), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val useLabel = stringResource(R.string.use_colour)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in colours) {
                Swatch(
                    c,
                    Modifier.size(40.dp).clickable(role = Role.Button, onClickLabel = useLabel) { haptics.click(); host.session.commit(c) },
                    SquircleShape(12.dp),
                    label = spoken(host.prefs, c, nameOf(c)),
                )
            }
        }
    }
}

/**
 * Where the hue thumb settles: even steps round the circle, the harmony partners of the colour
 * as it was before the drag (opposite, a third and a twelfth of the way round), and the hues
 * already in the tray. Hues within two degrees of one another count once.
 */
private fun hueDetents(space: Space, step: Int, anchor: Double, tray: List<Colour>): List<Double> {
    val even = (0 until 360 step step.coerceAtLeast(1)).map { it.toDouble() }
    val partners = listOf(180.0, 120.0, 240.0, 30.0, 330.0).map { (anchor + it).mod(360.0) }
    val held = tray.mapNotNull { c -> c.to(space)[space.hueIndex].takeIf { !it.isNaN() && !isAchromatic(c) } }
    val all = (even + partners + held).sorted()
    val out = ArrayList<Double>()
    for (h in all) if (out.isEmpty() || h - out.last() > 2.0) out += h
    return out + 360.0
}

/**
 * The colour a hue track is drawn at: the current one, pulled into a band where hues can be
 * told apart. Near black, white or grey every hue looks the same, and the track would be one flat
 * colour that says nothing about where the thumb goes.
 */
private fun hueTrack(space: Space, c: Colour): Colour = when (space) {
    Space.OKLCH -> c.with(0, c[0].coerceIn(0.45, 0.85)).with(1, c[1].coerceAtLeast(0.09))
    Space.LCH -> c.with(0, c[0].coerceIn(45.0, 85.0)).with(1, c[1].coerceAtLeast(35.0))
    Space.HCT -> c.with(2, c[2].coerceIn(45.0, 85.0)).with(1, c[1].coerceAtLeast(35.0))
    // Capped at 1 too: a colour beyond sRGB has HSV or HSL saturation above 1, and the track
    // would turn black for the hues where that pushes a channel below zero.
    Space.HSV -> c.with(1, c[1].coerceIn(0.45, 1.0)).with(2, c[2].coerceIn(0.6, 1.0))
    Space.HSL -> c.with(1, c[1].coerceIn(0.45, 1.0)).with(2, c[2].coerceIn(0.35, 0.75))
    else -> c
}

/** Three sliders for one space, each track showing what its coordinate would do. */
@Composable
private fun SliderSet(space: Space, colour: Colour, shown: Boolean) {
    val session = LocalHost.current.session
    val p = LocalHost.current.prefs
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    val c = colour.to(space).let { s -> if (space.hueIndex >= 0 && s[space.hueIndex].isNaN()) s.with(space.hueIndex, session.hue) else s }
    // Folded away while the picker's own sliders are this set, unfolding when they become another.
    androidx.compose.animation.AnimatedVisibility(
        shown,
        enter = androidx.compose.animation.fadeIn(motion.fadeIn()) + androidx.compose.animation.expandVertically(motion.glide()),
        exit = androidx.compose.animation.fadeOut(motion.fadeOut()) + androidx.compose.animation.shrinkVertically(motion.glide()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp).animateContentSize()) {
            Text(space.label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            for (i in 0..2) {
                val ch = space.channels[i]
                val spokenName = channelName(space, i)
                ChannelSlider(
                    c, i, ch.label.take(1).let { if (space == Space.OKLCH || space == Space.LCH || space == Space.HCT) ch.id.uppercase() else it }, channelText(space, i, c[i], p[S.precision]),
                    spokenLabel = spokenName, editLabel = stringResource(R.string.slider_type_value, spokenName),
                    scale = com.wasimaster.wmchroma.ui.common.channelScale(space, i),
                    maths = mathsWords(),
                    onChange = { session.preview(it) }, onCommit = { session.commit(it) },
                )
            }
        }
    }
}
