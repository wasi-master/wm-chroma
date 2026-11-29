package com.wasimaster.wmchroma.ui.pick

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.HctEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.FormatOptions
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.Named
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.state.History
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.CopyGlyph
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.customFormat
import com.wasimaster.wmchroma.ui.common.fits
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.rememberCopier
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.LocalVision
import com.wasimaster.wmchroma.ui.kit.Motion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Redo
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Undo
import com.wasimaster.wmkeyboard.core.icons.symbols.filled.Star
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Smartphone
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.StarBorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

// Cards that grow out of what was held on the pick screen, the way the contrast chip's does:
// the gamut chip, the copy, undo and redo buttons, the hex and the name. Each card's frame
// moves and stretches from the thing held to the card. The thing held flies on its own to its
// twin on the card (the same hex, the same tag, the same icon) and back home on close, so it
// lands where it started instead of drifting in from the middle of a shrinking frame.

/**
 * One thing a hold opens: where its card grows from and how far it has grown. The thing held
 * hides once the card's window has drawn its face over it, so nothing blinks, and comes back
 * once the card has shrunk into it again.
 */
@Stable
internal class Hold(private val scope: CoroutineScope, private val motion: Motion, private val lift: () -> Unit) {
    var anchor by mutableStateOf(Rect.Zero)
    val reveal = Animatable(0f)
    var open by mutableStateOf(false)
        private set
    var lifted by mutableStateOf(false)
        private set

    /** From the moment a close starts until the card has gone. */
    var closing by mutableStateOf(false)
        private set

    /** Where the twin of the thing held sits on the card, in the card's own unscaled space; null until laid out. */
    var landing by mutableStateOf<Rect?>(null)
        private set

    private var body: LayoutCoordinates? = null
    private var twin: LayoutCoordinates? = null

    fun show() {
        if (!open) {
            open = true
            lift()
        }
    }

    /** Called by the frame once its window has drawn the first time. */
    fun shown() {
        lifted = true
        scope.launch { reveal.animateTo(1f, motion.glide()) }
    }

    fun hide() {
        closing = true
        scope.launch {
            reveal.animateTo(0f, motion.glide())
            lifted = false
            open = false
            closing = false
            landing = null
            body = null
            twin = null
        }
    }

    internal fun placeBody(c: LayoutCoordinates) {
        body = c
        measureTwin()
    }

    internal fun placeTwin(c: LayoutCoordinates) {
        twin = c
        measureTwin()
    }

    private fun measureTwin() {
        val b = body ?: return
        val t = twin ?: return
        if (!b.isAttached || !t.isAttached) return
        landing = Rect(b.localPositionOf(t, Offset.Zero), t.size.toSize())
    }
}

@Composable
internal fun rememberHold(): Hold {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val haptics by rememberUpdatedState(rememberHaptics())
    return remember(scope, motion) { Hold(scope, motion) { haptics.lift() } }
}

/** Marks what a hold grows its card from: it keeps the place, and hides while the card is up. */
internal fun Modifier.holdSource(hold: Hold): Modifier =
    onGloballyPositioned { hold.anchor = Rect(it.positionOnScreen(), it.size.toSize()) }
        .graphicsLayer { alpha = if (hold.lifted) 0f else 1f }

/** A child of the card arriving in its turn: [at] is where in the reveal it starts. */
internal fun Modifier.arrive(hold: Hold, at: Float): Modifier = graphicsLayer {
    val k = ((hold.reveal.value - at) / 0.4f).coerceIn(0f, 1f)
    alpha = k
    translationY = (1f - k) * 10.dp.toPx()
}

/**
 * Marks the twin on the card that the thing held flies to. It shows only once the flight has
 * landed on it, crossfading with the flier, and hides again before the flight home.
 */
internal fun Modifier.holdLanding(hold: Hold): Modifier =
    onGloballyPositioned(hold::placeTwin).graphicsLayer { alpha = landed(hold.reveal.value) }

/** How far the flier has crossed into its twin: none until the flight is over, all of it near the end. */
private fun landed(t: Float) = ((t - FLIGHT) / 0.3f).coerceIn(0f, 1f)

/** The share of the reveal the flight takes; the crossfade into the twin comes after it. */
private const val FLIGHT = 0.6f

private val HoldCardRadius = 28.dp

/** A squircle of [height] inside whatever it is given, for a layer whose clip shrinks with it. */
private class HoldClip(private val height: Float, private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        SquircleShape(radius).createOutline(Size(size.width, height.coerceIn(0f, size.height)), layoutDirection, density)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The card a [hold] opens, grown out of its anchor. [ghost] is the face of what was held. Without
 * [flies] it is drawn on [ghostFill] (and [ghostOutline], if any) with corners of [fromRadius],
 * centred in the frame, and fades as the frame grows: right for a chip that becomes the card.
 * With [flies] it travels on its own from the anchor to the twin a [holdLanding] marks on the card.
 */
@Composable
internal fun HoldFrame(
    hold: Hold,
    fromRadius: Dp,
    ghostFill: Color,
    ghostOutline: Color?,
    ghost: @Composable () -> Unit,
    flies: Boolean = false,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val reveal = hold.reveal
    // A card scrolled down goes back to its top as it closes, where the twin is.
    LaunchedEffect(hold.closing) { if (hold.closing) scroll.animateScrollTo(0) }
    Dialog(onDismissRequest = hold::hide, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // The window's own dim and fade would run apart from the card: the scrim here does both, in step with it.
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let {
                it.setDimAmount(0f)
                it.setWindowAnimations(0)
            }
        }
        var origin by remember { mutableStateOf(Offset.Zero) }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            hold.shown()
        }
        val insets = WindowInsets.safeDrawing
        val surface = MaterialTheme.colorScheme.surfaceContainerHigh
        val close = stringResource(R.string.close)
        Layout(
            content = {
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer { alpha = reveal.value.coerceIn(0f, 1f) }
                        .background(Color.Black.copy(alpha = 0.32f))
                        .clickable(interactionSource = null, indication = null, onClickLabel = close, onClick = hold::hide),
                )
                Column(Modifier.onGloballyPositioned(hold::placeBody).background(surface).verticalScroll(scroll), content = content)
                Box(
                    Modifier.drawBehind {
                        val r = mix(fromRadius.toPx(), HoldCardRadius.toPx(), reveal.value.coerceIn(0f, 1f)).toDp()
                        val o = SquircleShape(r).createOutline(size, layoutDirection, this)
                        drawOutline(o, ghostFill)
                        if (ghostOutline != null) drawOutline(o, ghostOutline, style = Stroke(1.dp.toPx()))
                    },
                    contentAlignment = Alignment.Center,
                ) { if (!flies) ghost() }
                if (flies) Box(contentAlignment = Alignment.Center) { ghost() }
            },
            modifier = Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() },
        ) { ms, cons ->
            val w = cons.maxWidth
            val h = cons.maxHeight
            val margin = 16.dp.roundToPx()
            val cardW = minOf(w - 2 * margin, 380.dp.roundToPx()).coerceAtLeast(1)
            val minY = insets.getTop(this) + margin
            val maxY = (h - insets.getBottom(this) - margin).coerceAtLeast(minY + 1)
            val body = ms[1].measure(Constraints(minWidth = cardW, maxWidth = cardW, maxHeight = maxY - minY))
            val from = hold.anchor.translate(-origin)
            // The card opens just up and left of what was held, so it seems to swell into it.
            val inset = 10.dp.toPx()
            val tx = (from.left - inset).coerceIn(margin.toFloat(), (w - margin - cardW).toFloat().coerceAtLeast(margin.toFloat()))
            val ty = (from.top - inset).coerceIn(minY.toFloat(), (maxY - body.height).toFloat().coerceAtLeast(minY.toFloat()))
            val t = reveal.value
            val fx = mix(from.left, tx, t)
            val fy = mix(from.top, ty, t)
            val fw = mix(from.width, cardW.toFloat(), t).coerceAtLeast(1f)
            val fh = mix(from.height, body.height.toFloat(), t).coerceAtLeast(1f)
            val radius = mix(fromRadius.toPx(), HoldCardRadius.toPx(), t.coerceIn(0f, 1f))
            val scrim = ms[0].measure(Constraints.fixed(w, h))
            val face = ms[2].measure(Constraints.fixed(fw.roundToInt(), fh.roundToInt()))
            // The flier keeps the size of what was held, so it lays out just as that did.
            val flier = if (flies) ms[3].measure(Constraints.fixed(from.width.roundToInt().coerceAtLeast(1), from.height.roundToInt().coerceAtLeast(1))) else null
            val twin = hold.landing
            layout(w, h) {
                scrim.place(0, 0)
                // The card keeps its own layout and is scaled to the frame's width; the frame's
                // height clips it, so it is uncovered from the top as the frame grows.
                val s = fw / cardW
                val shadow = 12.dp.toPx()
                body.placeWithLayer(0, 0) {
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = fx
                    translationY = fy
                    scaleX = s
                    scaleY = s
                    shape = HoldClip(fh / s, (radius / s).toDp())
                    clip = true
                    shadowElevation = shadow * t.coerceIn(0f, 1f)
                    alpha = ((t - 0.06f) / 0.38f).coerceIn(0f, 1f)
                }
                face.placeWithLayer(0, 0) {
                    translationX = fx
                    translationY = fy
                    alpha = 1f - (t / 0.36f).coerceIn(0f, 1f)
                }
                if (flier != null) {
                    // Eased in and out over the flight, then held on the twin, which moves on
                    // with the card, through the crossfade.
                    val x = (t / FLIGHT).coerceIn(0f, 1f)
                    val p = x * x * (3f - 2f * x)
                    val gx: Float
                    val gy: Float
                    val gs: Float
                    if (twin == null) {
                        gx = from.left
                        gy = from.top
                        gs = 1f
                    } else {
                        gx = mix(from.left, fx + twin.left * s, p)
                        gy = mix(from.top, fy + twin.top * s, p)
                        gs = mix(1f, twin.height * s / from.height.coerceAtLeast(1f), p)
                    }
                    flier.placeWithLayer(0, 0) {
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = gx
                        translationY = gy
                        scaleX = gs
                        scaleY = gs
                        alpha = 1f - landed(t)
                    }
                }
            }
        }
    }
}

// The things a hold opens, standing in for what the pick screen drew before.

/** True for an HCT colour asking for more chroma than sRGB holds at its hue and tone, so shown with less. */
private fun hctCapped(c: Colour) = c.space == Space.HCT && !c.reachable()

private fun gamutWord(g: Gamut?) = when (g) {
    Gamut.SRGB -> R.string.gamut_srgb
    Gamut.DISPLAY_P3 -> R.string.gamut_p3
    Gamut.REC2020 -> R.string.gamut_2020
    null -> R.string.gamut_none
}

/** The gamut tag's face, the same on the header and on its card, so one flies into the other. */
@Composable
private fun GamutFace(text: String, fill: Color, ink: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.clip(SquircleShape(8.dp)).background(fill).padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1,
    )
}

/** Where the colour fits, as a small tag. A tap or a hold opens the gamut card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GamutChip(c: Colour) {
    val hold = rememberHold()
    val g = fits(c)
    val cc = LocalChromaColors.current
    val scheme = MaterialTheme.colorScheme
    val capped = hctCapped(c)
    val warn = g != Gamut.SRGB || capped
    val fill = if (warn) cc.warn.copy(alpha = 0.14f).compositeOver(scheme.surface) else scheme.surfaceContainerHigh
    val ink = if (warn) cc.warn else scheme.onSurfaceVariant
    val text = stringResource(if (capped) R.string.gamut_hct_capped else gamutWord(g))
    val open = stringResource(R.string.hold_g_open)
    GamutFace(
        text, fill, ink,
        Modifier.holdSource(hold).clip(SquircleShape(8.dp))
            .combinedClickable(role = Role.Button, onClickLabel = open, onLongClickLabel = open, onLongClick = hold::show, onClick = hold::show),
    )
    if (hold.open) GamutCard(c, hold, text, fill, ink) { GamutFace(text, fill, ink) }
}

/** Undo and Redo for the top bar. A hold on either opens the history, flying into its twin there. */
@Composable
internal fun UndoRedoButtons() {
    val p = LocalHost.current.prefs
    UndoRedoButtons(LocalHost.current.session, remember(p) { colourSteps(p) })
}

/** How the session's steps look on the history card: each its colour, the one it is at named. */
private fun colourSteps(p: com.wasimaster.wmchroma.prefs.PrefStore) = StepLook<Colour>(
    said = { c -> spoken(p, c, nameOf(c)) },
    frame = { c, m -> Box(m.background(c.shown())) },
    here = { c, step ->
        val scheme = MaterialTheme.colorScheme
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(SquircleShape(14.dp)).background(c.shown()).border(1.dp, scheme.outlineVariant, SquircleShape(14.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(nameOf(c) ?: Describe.plain(c), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Formats.Hex.write(c, formatOptions(p)), style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace), color = scheme.onSurfaceVariant)
                step()
            }
        }
    },
)

/**
 * How a history card draws its steps. [said] is what TalkBack reads for one; [frame] draws one
 * on the strip, filling the modifier it is given (already sized and clipped); [here] draws the
 * step it is at under the strip, calling the slot it is given where "Step n of m" goes.
 */
internal class StepLook<T>(
    val said: @Composable (T) -> String,
    val frame: @Composable (T, Modifier) -> Unit,
    val here: @Composable (T, step: @Composable () -> Unit) -> Unit,
)

/**
 * Undo and Redo for any [history], as the pick screen has them: a tap steps once, a hold on
 * either opens the history card, the button flying into its twin there.
 */
@Composable
internal fun <T> UndoRedoButtons(history: History<T>, look: StepLook<T>) {
    val haptics = rememberHaptics()
    val back = rememberHold()
    val ahead = rememberHold()
    val any = history.canUndo || history.canRedo
    val tint = LocalContentColor.current
    val holdLabel = stringResource(R.string.hold_h_open)
    val undoFace: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = if (history.canUndo) tint else tint.copy(alpha = 0.38f)) }
    val redoFace: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Outlined.Redo, null, tint = if (history.canRedo) tint else tint.copy(alpha = 0.38f)) }
    HoldButton(back, stringResource(R.string.undo), holdLabel, history.canUndo, any, 48.dp, onClick = { if (history.undo()) haptics.click() }, face = undoFace)
    HoldButton(ahead, stringResource(R.string.redo), holdLabel, history.canRedo, any, 48.dp, onClick = { if (history.redo()) haptics.click() }, face = redoFace)
    if (back.open) HistoryCard(history, look, back, fromAhead = false, tint = tint, ghost = undoFace)
    if (ahead.open) HistoryCard(history, look, ahead, fromAhead = true, tint = tint, ghost = redoFace)
}

/**
 * The header's copy button: a tap copies [c] as [label] says and calls [onCopy]; a hold opens
 * every format. [onCopied] runs after a copy from the card, as after one from the button.
 */
@Composable
internal fun CopyHoldButton(c: Colour, copies: Int, label: String, onCopy: () -> Unit, onCopied: () -> Unit) {
    val hold = rememberHold()
    val face: @Composable () -> Unit = { CopyGlyph(copies) }
    HoldButton(hold, label, stringResource(R.string.hold_c_open), enabled = true, canHold = true, size = 36.dp, onClick = onCopy, face = face)
    if (hold.open) CopyCard(c, hold, onCopied, face)
}

/** The header's hex: a tap edits it, a hold opens its card. [modifier] takes the row's weight. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HexText(c: Colour, hex: String, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val hold = rememberHold()
    val style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
    val ink = MaterialTheme.colorScheme.onSurface
    Text(
        hex,
        modifier.holdSource(hold).combinedClickable(
            onClickLabel = stringResource(R.string.edit),
            onLongClickLabel = stringResource(R.string.hold_x_open),
            onLongClick = hold::show,
            onClick = onEdit,
        ),
        style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        // #RRGGBBAA is two characters longer than the row has room for on a narrow phone:
        // the text steps down until it fits rather than losing its end to an ellipsis.
        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
    if (hold.open) HexCard(c, hex, style, hold) { Text(hex, style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** The header's name, or a plain description when names are off. A tap or a hold opens its card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NameText(c: Colour, modifier: Modifier = Modifier) {
    val hold = rememberHold()
    val text = nameOf(c) ?: Describe.plain(c)
    val style = MaterialTheme.typography.bodyMedium
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val open = stringResource(R.string.hold_n_open)
    Text(
        text,
        modifier.holdSource(hold).combinedClickable(role = Role.Button, onClickLabel = open, onLongClickLabel = open, onLongClick = hold::show, onClick = hold::show),
        style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    if (hold.open) NameCard(c, text, style, hold) { Text(text, style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/**
 * A round button that a hold can grow a card from. [enabled] is for the tap only: Undo with
 * nothing to undo can still open the history when there is something to redo.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HoldButton(
    hold: Hold,
    label: String,
    holdLabel: String,
    enabled: Boolean,
    canHold: Boolean,
    size: Dp,
    onClick: () -> Unit,
    face: @Composable () -> Unit,
) {
    Box(
        Modifier.size(size).holdSource(hold).clip(CircleShape)
            .combinedClickable(
                enabled = enabled || canHold,
                role = Role.Button,
                onClickLabel = label,
                onLongClickLabel = if (canHold) holdLabel else null,
                onLongClick = if (canHold) hold::show else null,
                onClick = { if (enabled) onClick() },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { face() }
}

// Pieces the cards share.

@Composable
private fun SectionTitle(id: Int, hold: Hold, at: Float) {
    Text(
        stringResource(id),
        Modifier.arrive(hold, at).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    )
}

private fun fixed(v: Double, places: Int) = "%.${places}f".format(Locale.ROOT, v)

/** [this] grown by [k], line height and all, so a text in it is the same text scaled. */
private fun TextStyle.grown(k: Float) = copy(
    fontSize = if (fontSize.isSpecified) fontSize * k else fontSize,
    lineHeight = if (lineHeight.isSpecified) lineHeight * k else lineHeight,
)

/** A copy glyph in a colour of its own, for a dark block where the usual one would not show. */
@Composable
private fun TintedCopyGlyph(copies: Int, tint: Color) {
    var ticked by remember { mutableStateOf(false) }
    LaunchedEffect(copies) {
        if (copies == 0) return@LaunchedEffect
        ticked = true
        delay(1300)
        ticked = false
    }
    Icon(if (ticked) Icons.Outlined.Check else Icons.Outlined.ContentCopy, null, Modifier.size(18.dp), tint = tint)
}

/** A rounded button that copies [value], said as [label]. */
@Composable
private fun CopyPill(label: String, value: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    Row(
        modifier.clip(CircleShape).border(1.dp, scheme.outlineVariant, CircleShape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, label)) { copy(value); copies++ }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CopyGlyph(copies)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// Gamut: the colour split where sRGB ends, how far along the gamuts its chroma reaches, and
// what each gamut, each channel and this screen make of it.

@Composable
private fun GamutCard(c: Colour, hold: Hold, tag: String, tagFill: Color, tagInk: Color, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 8.dp, Color.Transparent, null, ghost, flies = true) {
        val p = LocalHost.current.prefs
        val scheme = MaterialTheme.colorScheme
        val outside = fits(c) != Gamut.SRGB
        val name = nameOf(c) ?: Describe.plain(c)
        val hex = Formats.Hex.write(c, formatOptions(p))
        // The colour, and when it lies outside sRGB, what hex and rgb() give beside it, as on the big swatch.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            val left = c.shown()
            val leftInk = contentOn(left)
            Column(Modifier.weight(1f).fillMaxHeight().background(left).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 18.dp)) {
                // The tag that was held lands here.
                GamutFace(tag, tagFill, tagInk, Modifier.holdLanding(hold))
                Spacer(Modifier.height(14.dp))
                Text(name, Modifier.arrive(hold, 0.12f), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = leftInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!outside) Text(hex, Modifier.arrive(hold, 0.14f), style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), color = leftInk.copy(alpha = 0.85f), maxLines = 1)
            }
            if (outside) {
                val right = c.mapped(Gamut.SRGB).shown()
                val rightInk = contentOn(right)
                Column(
                    Modifier.weight(1f).fillMaxHeight().background(right).padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Bottom,
                ) {
                    Text("sRGB", Modifier.arrive(hold, 0.14f), style = MaterialTheme.typography.labelLarge, color = rightInk.copy(alpha = 0.85f))
                    Text(hex, Modifier.arrive(hold, 0.16f), style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), color = rightInk, maxLines = 1)
                }
            }
        }
        if (outside) {
            Text(
                stringResource(R.string.outside_note), Modifier.arrive(hold, 0.18f).padding(start = 16.dp, end = 16.dp, top = 12.dp),
                style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
            )
        }
        if (hctCapped(c)) {
            // HCT is built on sRGB: past its edge there is no wider colour to show, only less chroma.
            val most = HctEdge.maxChroma(if (c.c1.isNaN()) 0.0 else c.c1, c.c3)
            Text(
                stringResource(R.string.hold_g_hct_capped, fixed(c.c2, 0), fixed(most, 0)), Modifier.arrive(hold, 0.18f).padding(start = 16.dp, end = 16.dp, top = 12.dp),
                style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
            )
        }
        SectionTitle(R.string.hold_g_vivid, hold, 0.2f)
        ChromaRamp(c, Modifier.arrive(hold, 0.24f).padding(horizontal = 16.dp))
        SectionTitle(R.string.hold_g_where, hold, 0.3f)
        Row(Modifier.padding(horizontal = 16.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Gamut.entries.forEachIndexed { i, g -> GamutColumn(c, g, Modifier.weight(1f).fillMaxHeight().arrive(hold, 0.34f + i * 0.04f)) }
        }
        SectionTitle(R.string.hold_g_channels, hold, 0.44f)
        Channels(c, Modifier.arrive(hold, 0.48f).padding(horizontal = 16.dp))
        ScreenNote(c, Modifier.arrive(hold, 0.54f).padding(16.dp))
    }
}

/**
 * Every chroma the colour's lightness and hue can take, from grey to past Rec. 2020, with each
 * gamut's edge marked and the colour itself as a ring on it. Past the sRGB edge the ramp is
 * hatched: hex and rgb() cannot follow it there.
 */
@Composable
private fun ChromaRamp(c: Colour, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val ok = c.oklch
    val l = ok.c1.coerceIn(0.0, 1.0)
    val chroma = ok.c2.coerceAtLeast(0.0)
    // A grey has no hue of its own: the ramp takes the one the editor keeps for it.
    val h = ok.c3.takeIf { !it.isNaN() && chroma > 1e-4 } ?: LocalHost.current.session.hue
    val edges = remember(l, h) { Gamut.entries.map { GamutEdge.maxChroma(l, h, it) } }
    val sEdge = edges[0]
    val top = maxOf(edges.max(), chroma, 1e-4) * 1.06
    val gamut = LocalGamut.current
    val vision = LocalVision.current
    val steps = 48
    val ramp = remember(l, h, top, gamut, vision) { List(steps) { i -> Colour.oklch(l, top * (i + 0.5) / steps, h).toCompose(gamut, vision) } }
    val dot = c.shown()
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant)
    val mark = scheme.onSurface
    val ring = scheme.surface
    val share = if (sEdge > 1e-4) chroma / sEdge else 0.0
    val labels = listOf("sRGB", "P3", "2020")
    Column(modifier) {
        Text(stringResource(R.string.hold_g_vivid_share, (share * 100).roundToInt()), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(50.dp).clearAndSetSemantics { }) {
            val barH = 26.dp.toPx()
            val bar = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, barH, CornerRadius(barH / 2))) }
            val sx = (sEdge / top).toFloat() * size.width
            clipPath(bar) {
                val step = size.width / steps
                ramp.forEachIndexed { i, col -> drawRect(col, Offset(i * step, 0f), Size(step + 1f, barH)) }
                clipRect(left = sx) {
                    val gap = 6.dp.toPx()
                    var x = sx - barH
                    while (x < size.width) {
                        drawLine(Color.White.copy(alpha = 0.4f), Offset(x, barH), Offset(x + barH, 0f), 1.dp.toPx())
                        x += gap
                    }
                }
            }
            // Each gamut's edge, labelled under the bar where there is room for it.
            var lastEnd = -1e9f
            edges.forEachIndexed { i, e ->
                val x = ((e / top).toFloat() * size.width).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
                drawLine(mark.copy(alpha = if (i == 0) 0.9f else 0.5f), Offset(x, -3.dp.toPx()), Offset(x, barH + 3.dp.toPx()), 1.5.dp.toPx())
                val text = measurer.measure(labels[i], labelStyle)
                val lx = (x - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
                if (lx > lastEnd + 4.dp.toPx()) {
                    drawText(text, topLeft = Offset(lx, barH + 6.dp.toPx()))
                    lastEnd = lx + text.size.width
                }
            }
            // The colour itself, ringed so it reads on any part of the ramp.
            val r = 9.dp.toPx()
            val cx = ((chroma / top).toFloat() * size.width).coerceIn(r, size.width - r)
            val centre = Offset(cx, barH / 2)
            drawCircle(dot, r, centre)
            drawCircle(ring, r, centre, style = Stroke(3.dp.toPx()))
            drawCircle(mark, r + 1.5.dp.toPx(), centre, style = Stroke(1.dp.toPx()))
        }
    }
}

/** One gamut as a column: the nearest colour it holds, its name, and a tick or how far off. */
@Composable
private fun GamutColumn(c: Colour, g: Gamut, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val cc = LocalChromaColors.current
    val ok = c.inGamut(g, 1e-5)
    val near = if (ok) c else c.mapped(g)
    val de = Difference.deOk(c, near)
    Column(modifier.clip(SquircleShape(16.dp)).background(scheme.surfaceContainerHighest).padding(10.dp).semantics(mergeDescendants = true) {}) {
        Box(Modifier.fillMaxWidth().height(40.dp).clip(SquircleShape(10.dp)).background(near.shown()))
        Spacer(Modifier.height(8.dp))
        Text(g.label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // A tick or a cross, so the result does not rest on telling green from red.
            Icon(
                if (ok) Icons.Outlined.Check else Icons.Outlined.Close,
                stringResource(if (ok) R.string.hold_g_fits_short else R.string.hold_g_outside),
                Modifier.size(14.dp), tint = if (ok) cc.pass else cc.fail,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                if (ok) stringResource(R.string.hold_g_fits_short) else stringResource(R.string.hold_delta, fixed(de, 1)),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant, maxLines = 1,
            )
        }
    }
}

private fun pct(x: Double): String = if (x * 100 < 10) fixed(x * 100, 1) else fixed(x * 100, 0)

/**
 * Red, green and blue. A colour past sRGB first shows them in the gamut that holds it, where
 * each is in range, as color(display-p3 …) or color(rec2020 …) gives them; then in sRGB
 * unclamped, flagged where they go past 0 or 255, beside what hex gives.
 */
@Composable
private fun Channels(c: Colour, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val cc = LocalChromaColors.current
    val raw = c.to(Space.SRGB)
    val argb = c.toArgb()
    val bytes = intArrayOf((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)
    val names = listOf(R.string.ch_name_red, R.string.ch_name_green, R.string.ch_name_blue)
    val track = scheme.surfaceVariant
    val own = fits(c)?.takeIf { it != Gamut.SRGB }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (own != null) {
            val inOwn = c.to(own.space)
            Text(stringResource(R.string.hold_g_in, own.label), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            for (i in 0..2) {
                val v = inOwn[i]
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(names[i]), Modifier.width(64.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
                    Canvas(Modifier.weight(1f).height(8.dp)) {
                        val r = CornerRadius(size.height / 2)
                        drawRoundRect(track, cornerRadius = r)
                        drawRoundRect(ChannelHues[i], size = Size(v.coerceIn(0.0, 1.0).toFloat() * size.width, size.height), cornerRadius = r)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        fixed(v.coerceIn(0.0, 1.0), 3), Modifier.widthIn(min = 84.dp),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", textAlign = TextAlign.End), color = scheme.onSurface, maxLines = 1,
                    )
                }
            }
            Text(stringResource(R.string.hold_g_in, Gamut.SRGB.label), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        }
        for (i in 0..2) {
            val v = raw[i]
            val over = v > 1 + 1e-5
            val under = v < -1e-5
            val flag = when {
                over -> stringResource(R.string.hold_g_over, pct(v - 1))
                under -> stringResource(R.string.hold_g_under, pct(-v))
                else -> null
            }
            val hue = ChannelHues[i]
            val warn = cc.warn
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(names[i]), Modifier.width(64.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
                Canvas(Modifier.weight(1f).height(8.dp)) {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(track, cornerRadius = r)
                    drawRoundRect(hue, size = Size(v.coerceIn(0.0, 1.0).toFloat() * size.width, size.height), cornerRadius = r)
                    // A channel past the end shows it at that end, in the warning colour.
                    if (over || under) {
                        val x = if (over) size.width - size.height else 0f
                        drawRoundRect(warn, topLeft = Offset(x, 0f), size = Size(size.height, size.height), cornerRadius = r)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.widthIn(min = 84.dp), horizontalAlignment = Alignment.End) {
                    Text(
                        if (over || under) fixed(v * 255, 1) + " → " + bytes[i] else bytes[i].toString(),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = scheme.onSurface, maxLines = 1,
                    )
                    if (flag != null) Text(flag, style = MaterialTheme.typography.labelSmall, color = cc.warn, maxLines = 1)
                }
            }
        }
        Text(stringResource(if (own != null) R.string.hold_g_raw_note_wide else R.string.hold_g_raw_note), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
    }
}

private val ChannelHues = listOf(Color(0xFFE5484D), Color(0xFF30A46C), Color(0xFF3E63DD))

/** What this phone does with the colour, beside a phone. */
@Composable
private fun ScreenNote(c: Colour, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(SquircleShape(16.dp)).background(scheme.surfaceContainerHighest).padding(12.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.Smartphone, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(stringResource(R.string.hold_g_screen), style = MaterialTheme.typography.labelLarge, color = scheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(screenLine(c), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
    }
}

/** What this phone does with the colour: shows it whole, or shows the nearest it can. */
@Composable
private fun screenLine(c: Colour): String {
    val screenWide = LocalConfiguration.current.isScreenWideColorGamut
    val windowWide = LocalGamut.current == Gamut.DISPLAY_P3
    return stringResource(
        when {
            c.inGamut(Gamut.SRGB, 1e-5) -> R.string.hold_g_screen_srgb_fits
            windowWide && c.inGamut(Gamut.DISPLAY_P3, 1e-5) -> R.string.hold_g_screen_p3_fits
            windowWide -> R.string.hold_g_screen_p3_past
            screenWide -> R.string.hold_g_screen_off
            else -> R.string.hold_g_screen_srgb_past
        },
    )
}

// Copy: a menu of every way to write the colour, by where it goes, with the one a tap copies
// starred, and code to paste as a dark block.

private val WebFormats = setOf("hex", "rgb", "hsl", "hwb", "hsv", "oklch", "oklab", "lab", "lch", "p3")
private val AppFormats = setOf("compose", "android", "xml", "flutter", "swiftui")

@Composable
private fun CopyCard(c: Colour, hold: Hold, onCopied: () -> Unit, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 18.dp, Color.Transparent, null, ghost, flies = true) {
        val host = LocalHost.current
        val p = host.prefs
        val haptics = rememberHaptics()
        val scheme = MaterialTheme.colorScheme
        val names = rememberNames() ?: Names.Empty
        val o = formatOptions(p)
        val word = nameOf(c) ?: Describe.plain(c)
        val default = copyFormat(p)
        val value = default.write(c, o)
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // The copy button that was held lands here.
            Box(Modifier.size(36.dp).holdLanding(hold), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ContentCopy, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).arrive(hold, 0.14f)) {
                Text(stringResource(R.string.hold_c_title), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text(stringResource(R.string.hold_c_tap_copies, default.label), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            Box(Modifier.arrive(hold, 0.16f).size(32.dp).clip(CircleShape).background(c.shown()).border(1.dp, scheme.outlineVariant, CircleShape))
        }
        val choosable = remember { S.formatOptions.map { it.first }.toSet() }
        val custom = customFormat(p, names)
        val groups = buildList {
            add(R.string.hold_c_web to Formats.builtIn.filter { it.id in WebFormats })
            add(R.string.hold_c_apps to Formats.builtIn.filter { it.id in AppFormats })
            add(R.string.hold_c_print to Formats.builtIn.filter { it.id !in WebFormats && it.id !in AppFormats })
            if (custom != null) add(R.string.hold_c_yours to listOf(custom))
        }
        var at = 0.18f
        for ((title, list) in groups) {
            if (list.isEmpty()) continue
            SectionTitle(title, hold, at)
            for (f in list) {
                FormatLine(
                    f.label, f.write(c, o), Modifier.arrive(hold, at), onCopied,
                    star = if (f.id in choosable) f.id == default.id else null,
                    onStar = { p[S.copyFormat] = f.id; haptics.tick() },
                )
                at += 0.012f
            }
            at += 0.02f
        }
        SectionTitle(R.string.hold_c_with_name, hold, at)
        FormatLine(stringResource(R.string.hold_c_name_space), "$word $value", Modifier.arrive(hold, at), onCopied)
        FormatLine(stringResource(R.string.hold_c_name_colon), "$word: $value", Modifier.arrive(hold, at), onCopied)
        SectionTitle(R.string.hold_c_code, hold, at)
        CodeBlock(snippets(c, word, o), onCopied, Modifier.arrive(hold, at).padding(start = 16.dp, end = 16.dp, bottom = 18.dp))
    }
}

/** One format as a line of the menu: its name, its value, a star when it can be the default, and a tap to copy. */
@Composable
private fun FormatLine(label: String, value: String, modifier: Modifier, onCopied: () -> Unit, star: Boolean? = null, onStar: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    val chosen = star == true
    val ink = if (chosen) scheme.onSecondaryContainer else scheme.onSurface
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(SquircleShape(14.dp))
            .background(if (chosen) scheme.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, label)) { copy(value); copies++; onCopied() }
            .heightIn(min = 44.dp).padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.labelMedium, color = if (chosen) ink else scheme.onSurfaceVariant, maxLines = 2)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace), color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (star != null) {
            val said = stringResource(if (star) R.string.hold_c_is_default else R.string.hold_c_make_default, label)
            IconButton(onClick = onStar, modifier = Modifier.size(40.dp).semantics { contentDescription = said }) {
                Icon(if (star) Icons.Filled.Star else Icons.Outlined.StarBorder, null, Modifier.size(20.dp), tint = if (star) scheme.primary else scheme.onSurfaceVariant)
            }
        }
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { CopyGlyph(copies) }
    }
}

/** Lines of code as one dark block, each with a comment naming where it goes and a tap to copy it. */
@Composable
private fun CodeBlock(lines: List<Pair<String, String>>, onCopied: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().clip(SquircleShape(18.dp)).background(scheme.inverseSurface).padding(vertical = 6.dp)) {
        for ((label, line) in lines) CodeLine(label, line, onCopied)
    }
}

@Composable
private fun CodeLine(label: String, line: String, onCopied: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    val ink = scheme.inverseOnSurface
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, label)) { copy(line); copies++; onCopied() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("// $label", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = ink.copy(alpha = 0.6f))
            Text(line, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        TintedCopyGlyph(copies, ink.copy(alpha = 0.8f))
    }
}

/** Lines to paste into code, each naming the colour after [word]: "Vivid Lime" gives vivid-lime, vividLime and the rest. */
private fun snippets(c: Colour, word: String, o: FormatOptions): List<Pair<String, String>> {
    val plain = Normalizer.normalize(word, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    val parts = plain.lowercase(Locale.ROOT).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.ifEmpty { listOf("colour") }
    val lead = if (parts[0][0].isDigit()) listOf("c") + parts else parts
    val kebab = lead.joinToString("-")
    val snake = lead.joinToString("_")
    val camel = lead.first() + lead.drop(1).joinToString("") { s -> s.replaceFirstChar { it.uppercaseChar() } }
    val pascal = camel.replaceFirstChar { it.uppercaseChar() }
    val hex = Formats.Hex.write(c, o.copy(hexHash = true))
    return listOf(
        "CSS" to "--$kebab: $hex;",
        "Android XML" to "<color name=\"$snake\">${Formats.AndroidXml.write(c, o)}</color>",
        "Jetpack Compose" to "val $pascal = ${Formats.Compose.write(c, o)}",
        "SwiftUI" to "static let $camel = ${Formats.SwiftUI.write(c, o)}",
        "Flutter" to "const $camel = ${Formats.Flutter.write(c, o)};",
        "Tailwind" to "'$kebab': '$hex',",
    )
}

// History: the held button lands on its twin in a pair that steps through it, over a
// filmstrip of every step, with the colour at this one below.

@Composable
private fun <T> HistoryCard(history: History<T>, look: StepLook<T>, hold: Hold, fromAhead: Boolean, tint: Color, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 24.dp, Color.Transparent, null, ghost, flies = true) {
        val haptics = rememberHaptics()
        val scheme = MaterialTheme.colorScheme
        val version = history.version
        val steps = remember(version) { history.behind + history.here + history.ahead }
        val now = remember(version) { history.behind.size }
        val here = history.here
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // The button that was held lands on its twin; both step one at a time from here.
            StepButton(
                Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo), history.canUndo, tint,
                if (fromAhead) Modifier.arrive(hold, 0.14f) else Modifier.holdLanding(hold),
            ) { if (history.undo()) haptics.click() }
            StepButton(
                Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo), history.canRedo, tint,
                if (fromAhead) Modifier.holdLanding(hold) else Modifier.arrive(hold, 0.14f),
            ) { if (history.redo()) haptics.click() }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).arrive(hold, 0.16f), horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.hold_h_title), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text(
                    stringResource(R.string.hold_h_counts, now, steps.size - 1 - now),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant,
                )
            }
        }
        // Oldest on the left, as Undo points left and Redo right. Opened from Undo, the steps
        // back are in view; from Redo, the steps ahead.
        val strip = rememberLazyListState(initialFirstVisibleItemIndex = if (fromAhead) now else (now - 4).coerceAtLeast(0))
        val use = stringResource(R.string.hold_use_step)
        LazyRow(
            Modifier.fillMaxWidth().arrive(hold, 0.22f).padding(top = 10.dp),
            state = strip,
            contentPadding = PaddingValues(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(steps) { i, step ->
                val said = stringResource(R.string.hold_h_said, look.said(step), i + 1, steps.size)
                FilmFrame(i == now, i == 0, i == steps.lastIndex, said, use, { m -> look.frame(step, m) }) { if (history.jump(i - now)) haptics.tick() }
            }
        }
        // The step it is at.
        Box(
            Modifier.arrive(hold, 0.28f).padding(16.dp).fillMaxWidth().clip(SquircleShape(18.dp)).background(scheme.surfaceContainerHighest).padding(12.dp)
                .semantics(mergeDescendants = true) {},
        ) {
            look.here(here) {
                Text(
                    stringResource(R.string.hold_h_step, now + 1, steps.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Undo or Redo inside the history card, a step at a time. */
@Composable
private fun StepButton(icon: ImageVector, label: String, enabled: Boolean, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(48.dp).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (enabled) tint else tint.copy(alpha = 0.38f)) }
}

/**
 * One step on the filmstrip, joined to its neighbours by a track; the step it is at is larger
 * and ringed. [face] draws the step in the modifier it is given.
 */
@Composable
private fun FilmFrame(at: Boolean, first: Boolean, last: Boolean, said: String, use: String, face: @Composable (Modifier) -> Unit, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val track = scheme.outlineVariant
    val corner = if (at) 16.dp else 12.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(56.dp).drawBehind {
                val y = size.height / 2
                val stroke = 2.dp.toPx()
                if (!first) drawLine(track, Offset(0f, y), Offset(size.width / 2, y), stroke)
                if (!last) drawLine(track, Offset(size.width / 2, y), Offset(size.width, y), stroke)
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(if (at) 52.dp else 40.dp).clip(SquircleShape(corner))
                    .clickable(role = Role.Button, onClickLabel = use, onClick = onClick)
                    .semantics { contentDescription = said },
            ) {
                face(Modifier.matchParentSize())
                Box(Modifier.matchParentSize().border(if (at) 3.dp else 1.dp, if (at) scheme.primary else scheme.outlineVariant, SquircleShape(corner)))
            }
        }
        Text(
            if (at) stringResource(R.string.hold_h_now) else "",
            style = MaterialTheme.typography.labelSmall, color = scheme.primary, maxLines = 1,
        )
    }
}

// Hex: the hex itself on top, taken apart a byte at a time under it, the other ways to write
// it as chips, and the shorter hexes close by.

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HexCard(c: Colour, hex: String, style: TextStyle, hold: Hold, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 8.dp, Color.Transparent, null, ghost, flies = true) {
        val host = LocalHost.current
        val p = host.prefs
        val haptics = rememberHaptics()
        val scheme = MaterialTheme.colorScheme
        val o = formatOptions(p)
        val argb = c.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        val a = (argb ushr 24) and 0xFF
        val lower = "#%02x%02x%02x".format(Locale.ROOT, r, g, b)
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // The hex that was held lands here, in the same type, so it only moves.
                Text(hex, Modifier.holdLanding(hold), style = style, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    nameOf(c) ?: Describe.plain(c), Modifier.arrive(hold, 0.16f),
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.arrive(hold, 0.14f).size(56.dp).clip(SquircleShape(16.dp)).background(c.shown()).border(1.dp, scheme.outlineVariant, SquircleShape(16.dp)))
        }
        val bytes = buildList {
            add(Triple("R", R.string.ch_name_red, r))
            add(Triple("G", R.string.ch_name_green, g))
            add(Triple("B", R.string.ch_name_blue, b))
            if (a < 255) add(Triple("A", R.string.ch_name_alpha, a))
        }
        Row(Modifier.arrive(hold, 0.2f).padding(start = 16.dp, end = 16.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bytes.forEachIndexed { i, (letter, name, v) -> ByteTile(letter, stringResource(name), v, ChannelHues.getOrElse(i) { scheme.onSurfaceVariant }) }
        }

        SectionTitle(R.string.hold_x_ways, hold, 0.28f)
        val ways = buildList {
            add(R.string.hold_x_lower to lower)
            add(R.string.hold_x_upper to lower.uppercase(Locale.ROOT))
            add(R.string.hold_x_alpha to lower + "%02x".format(Locale.ROOT, a))
            if (r % 17 == 0 && g % 17 == 0 && b % 17 == 0) add(R.string.hold_x_short to "#" + listOf(r, g, b).joinToString("") { (it / 17).toString(16) })
            add(R.string.hold_x_no_hash to lower.drop(1))
            add(R.string.hold_x_android to Formats.Android.write(c, o))
            add(R.string.hold_x_int to argb.toString())
        }
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ways.forEachIndexed { i, (label, value) -> WayChip(stringResource(label), value, Modifier.arrive(hold, 0.32f + i * 0.02f)) }
        }

        SectionTitle(R.string.hold_x_close, hold, 0.46f)
        val base = Colour.fromArgb(argb)
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((i, pair) in listOf(R.string.hold_x_short3 to 17, R.string.hold_x_websafe to 51).withIndex()) {
                val (label, step) = pair
                fun snap(v: Int) = ((v / step.toDouble()).roundToInt() * step).coerceIn(0, 255)
                val sr = snap(r)
                val sg = snap(g)
                val sb = snap(b)
                val near = Colour.fromArgb((a shl 24) or (sr shl 16) or (sg shl 8) or sb).copy(alpha = c.alpha)
                val text = if (step == 17) "#" + listOf(sr, sg, sb).joinToString("") { (it / 17).toString(16) } else "#%02x%02x%02x".format(Locale.ROOT, sr, sg, sb)
                val exact = sr == r && sg == g && sb == b
                val how = if (exact) stringResource(R.string.hold_exact) else stringResource(R.string.hold_delta, fixed(Difference.deOk(base, near), 1))
                CloseTile(base, near, stringResource(label), text, how, Modifier.weight(1f).fillMaxHeight().arrive(hold, 0.5f + i * 0.03f)) {
                    host.session.commit(near)
                    haptics.confirm()
                    hold.hide()
                }
            }
        }
    }
}

/** One byte of the hex: its two digits, its value out of 255 as a number and as a bar in its channel's colour. */
@Composable
private fun RowScope.ByteTile(letter: String, name: String, v: Int, hue: Color) {
    val scheme = MaterialTheme.colorScheme
    val digits = "%02X".format(Locale.ROOT, v)
    val said = stringResource(R.string.hold_x_byte_said, name, digits, v)
    val track = scheme.surfaceVariant
    Column(
        Modifier.weight(1f).clip(SquircleShape(14.dp)).background(scheme.surfaceContainerHighest).padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)
            .clearAndSetSemantics { contentDescription = said },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(letter, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        Text(digits, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium), color = scheme.onSurface)
        Text(v.toString(), style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = r)
            drawRoundRect(hue, size = Size(v / 255f * size.width, size.height), cornerRadius = r)
        }
    }
}

/** One way of writing the hex, as a chip that copies it. */
@Composable
private fun WayChip(label: String, value: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    Row(
        modifier.clip(SquircleShape(14.dp)).background(scheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, label)) { copy(value); copies++ }
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace), color = scheme.onSurface, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        CopyGlyph(copies)
    }
}

/** A shorter hex beside the real one, half and half, with how far apart they are. A tap uses it. */
@Composable
private fun CloseTile(base: Colour, near: Colour, label: String, value: String, how: String, modifier: Modifier, onUse: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.clip(SquircleShape(16.dp)).background(scheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.hold_use), onClick = onUse)
            .padding(10.dp).semantics(mergeDescendants = true) {},
    ) {
        Row(Modifier.fillMaxWidth().height(40.dp).clip(SquircleShape(10.dp))) {
            Box(Modifier.weight(1f).fillMaxHeight().background(base.shown()))
            Box(Modifier.weight(1f).fillMaxHeight().background(near.shown()))
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 2)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace), color = scheme.onSurface, maxLines = 1)
        Text(how, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant, maxLines = 1)
    }
}

// Name: a paint chip with the name on its label, the measures under it, the nearest names as
// a row of small chips, and buttons to copy it.

@Composable
private fun NameCard(c: Colour, text: String, style: TextStyle, hold: Hold, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 8.dp, Color.Transparent, null, ghost, flies = true) {
        val host = LocalHost.current
        val p = host.prefs
        val haptics = rememberHaptics()
        val scheme = MaterialTheme.colorScheme
        val o = formatOptions(p)
        val names = rememberNames()
        val name = nameOf(c)
        val plain = Describe.plain(c)
        val hex = Formats.Hex.write(c, o)
        Column(Modifier.padding(16.dp).fillMaxWidth().clip(SquircleShape(22.dp)).border(1.dp, scheme.outlineVariant, SquircleShape(22.dp))) {
            Box(Modifier.arrive(hold, 0.08f).fillMaxWidth().height(128.dp).background(c.shown()))
            Column(Modifier.fillMaxWidth().background(scheme.surfaceContainerLowest).padding(horizontal = 16.dp, vertical = 14.dp)) {
                // The name that was held lands here, grown in proportion, so it only moves and scales.
                Text(text, Modifier.holdLanding(hold), style = style.grown(1.6f), color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.arrive(hold, 0.18f), verticalAlignment = Alignment.CenterVertically) {
                    Text(hex, style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace), color = scheme.onSurfaceVariant, maxLines = 1)
                    if (name != null) {
                        Text("  ·  ", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                        Text(plain, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        val ok = c.oklch
        Row(Modifier.arrive(hold, 0.24f).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(stringResource(R.string.hold_n_light), "${(ok.c1 * 100).roundToInt()}%")
            Stat(stringResource(R.string.hold_n_chroma), fixed(ok.c2.coerceAtLeast(0.0), 3))
            Stat(stringResource(R.string.hold_n_hue), if (ok.c3.isNaN() || ok.c2 < 0.0005) "—" else "${ok.c3.roundToInt()}°")
        }

        SectionTitle(R.string.hold_n_nearest, hold, 0.3f)
        if (names == null || names.size == 0) {
            Text(
                stringResource(R.string.hold_n_off), Modifier.arrive(hold, 0.34f).padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
        } else {
            // Named for what is shown, as the header's name is.
            val argb = c.toArgb()
            val near = remember(names, argb) { names.nearest(Colour.fromArgb(argb), 6) }
            val exact = stringResource(R.string.hold_exact)
            LazyRow(
                Modifier.arrive(hold, 0.34f),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(near) { n ->
                    val how = if (n.distance < 0.05) exact else stringResource(R.string.hold_delta, fixed(n.distance, 1))
                    NameChip(n, how) {
                        host.session.commit(n.colour)
                        haptics.confirm()
                        hold.hide()
                    }
                }
            }
        }

        val word = name ?: plain
        Row(Modifier.arrive(hold, 0.42f).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CopyPill(stringResource(R.string.hold_n_name), word, Modifier.weight(1f))
            CopyPill(stringResource(R.string.hold_n_name_hex), "$word $hex", Modifier.weight(1f))
        }
    }
}

@Composable
private fun RowScope.Stat(label: String, value: String) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.weight(1f).clip(SquircleShape(14.dp)).background(scheme.surfaceContainerHighest).padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurface, maxLines = 1)
    }
}

/** A named colour near this one, as a small paint chip. A tap uses it. */
@Composable
private fun NameChip(n: Named, how: String, onUse: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.width(108.dp).clip(SquircleShape(16.dp)).border(1.dp, scheme.outlineVariant, SquircleShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.hold_use), onClick = onUse)
            .semantics(mergeDescendants = true) {},
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp).background(n.colour.shown()))
        Column(Modifier.fillMaxWidth().background(scheme.surfaceContainerLowest).padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(n.name, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            Text(how, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
