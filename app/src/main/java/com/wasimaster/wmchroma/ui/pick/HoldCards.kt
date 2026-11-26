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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.FormatOptions
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.state.Session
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
import com.wasimaster.wmchroma.ui.kit.Motion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Redo
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Undo
import com.wasimaster.wmkeyboard.core.icons.symbols.filled.Star
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.StarBorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

// Cards that grow out of what was held on the pick screen, the way the contrast chip's does:
// the gamut chip, the copy, undo and redo buttons, the hex and the name. Each one's frame
// moves and stretches from the thing held to the card, and shrinks back into it on close.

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
        scope.launch {
            reveal.animateTo(0f, motion.glide())
            lifted = false
            open = false
        }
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

private val HoldCardRadius = 28.dp

/** A squircle of [height] inside whatever it is given, for a layer whose clip shrinks with it. */
private class HoldClip(private val height: Float, private val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        SquircleShape(radius).createOutline(Size(size.width, height.coerceIn(0f, size.height)), layoutDirection, density)
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The card a [hold] opens, grown out of its anchor. [ghost] is the face of what was held, drawn
 * on [ghostFill] (and [ghostOutline], if any) with corners of [fromRadius]; it fades as the
 * frame grows and the card's own rows come in after it.
 */
@Composable
internal fun HoldFrame(
    hold: Hold,
    fromRadius: Dp,
    ghostFill: Color,
    ghostOutline: Color?,
    ghost: @Composable () -> Unit,
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val reveal = hold.reveal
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
                Column(Modifier.background(surface).verticalScroll(scroll), content = content)
                Box(
                    Modifier.drawBehind {
                        val r = mix(fromRadius.toPx(), HoldCardRadius.toPx(), reveal.value.coerceIn(0f, 1f)).toDp()
                        val o = SquircleShape(r).createOutline(size, layoutDirection, this)
                        drawOutline(o, ghostFill)
                        if (ghostOutline != null) drawOutline(o, ghostOutline, style = Stroke(1.dp.toPx()))
                    },
                    contentAlignment = Alignment.Center,
                ) { ghost() }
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
            }
        }
    }
}

// The things a hold opens, ready to stand in for what the pick screen draws now.

private fun gamutWord(g: Gamut?) = when (g) {
    Gamut.SRGB -> R.string.gamut_srgb
    Gamut.DISPLAY_P3 -> R.string.gamut_p3
    Gamut.REC2020 -> R.string.gamut_2020
    null -> R.string.gamut_none
}

/** Where the colour fits, as a small tag. A tap or a hold opens the gamut card. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GamutChip(c: Colour) {
    val hold = rememberHold()
    val g = fits(c)
    val cc = LocalChromaColors.current
    val scheme = MaterialTheme.colorScheme
    val warn = g != Gamut.SRGB
    val fill = if (warn) cc.warn.copy(alpha = 0.14f).compositeOver(scheme.surface) else scheme.surfaceContainerHigh
    val ink = if (warn) cc.warn else scheme.onSurfaceVariant
    val text = stringResource(gamutWord(g))
    val open = stringResource(R.string.hold_g_open)
    val face: @Composable () -> Unit = {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, color = ink, maxLines = 1)
    }
    Box(
        Modifier.holdSource(hold).clip(SquircleShape(8.dp)).background(fill)
            .combinedClickable(role = Role.Button, onClickLabel = open, onLongClickLabel = open, onLongClick = hold::show, onClick = hold::show),
    ) { face() }
    if (hold.open) GamutCard(c, hold, fill, face)
}

/** Undo and Redo for the top bar. A hold on either opens the history, at that end. */
@Composable
internal fun UndoRedoButtons() {
    val session = LocalHost.current.session
    val haptics = rememberHaptics()
    val back = rememberHold()
    val ahead = rememberHold()
    val any = session.canUndo || session.canRedo
    val tint = LocalContentColor.current
    val holdLabel = stringResource(R.string.hold_h_open)
    val undoFace: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Outlined.Undo, null, tint = if (session.canUndo) tint else tint.copy(alpha = 0.38f)) }
    val redoFace: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Outlined.Redo, null, tint = if (session.canRedo) tint else tint.copy(alpha = 0.38f)) }
    HoldButton(back, stringResource(R.string.undo), holdLabel, session.canUndo, any, 48.dp, onClick = { if (session.undo()) haptics.click() }, face = undoFace)
    HoldButton(ahead, stringResource(R.string.redo), holdLabel, session.canRedo, any, 48.dp, onClick = { if (session.redo()) haptics.click() }, face = redoFace)
    if (back.open) HistoryCard(session, back, fromAhead = false, ghost = undoFace)
    if (ahead.open) HistoryCard(session, ahead, fromAhead = true, ghost = redoFace)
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
    )
    if (hold.open) HexCard(c, hold) { Text(hex, style = style, color = ink, maxLines = 1) }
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
    if (hold.open) NameCard(c, hold) { Text(text, style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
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

// The cards.

/** The colour across the top of a card, with [title] and [line] in whichever of light or dark reads on it. */
@Composable
private fun Band(c: Colour, title: String, line: String, note: String? = null) {
    val fill = c.shown()
    val ink = contentOn(fill)
    Column(Modifier.fillMaxWidth().background(fill).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(line, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), color = ink.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (note != null) {
            Spacer(Modifier.height(6.dp))
            Text(note, style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun SectionTitle(id: Int, hold: Hold, at: Float) {
    Text(
        stringResource(id),
        Modifier.arrive(hold, at).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    )
}

private fun fixed(v: Double, places: Int) = "%.${places}f".format(Locale.ROOT, v)

/** One value: its label above it, a tap to copy, and a star to make it the default when [star] is not null. */
@Composable
private fun ValueRow(label: String, value: String, modifier: Modifier, onCopied: () -> Unit, star: Boolean? = null, onStar: () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, label)) { copy(value); copies++; onCopied() }
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace), color = scheme.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (star != null) {
            val said = stringResource(if (star) R.string.hold_c_is_default else R.string.hold_c_make_default, label)
            IconButton(onClick = onStar, modifier = Modifier.size(40.dp).semantics { contentDescription = said }) {
                Icon(if (star) Icons.Filled.Star else Icons.Outlined.StarBorder, null, Modifier.size(20.dp), tint = if (star) scheme.primary else scheme.onSurfaceVariant)
            }
        }
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { CopyGlyph(copies) }
    }
}

/** A colour near this one: a tap uses it, the button copies [copyText]. */
@Composable
private fun NearRow(colour: Colour, label: String, line: String, copyText: String, modifier: Modifier, onUse: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    val copyLabel = stringResource(R.string.copy_value, copyText)
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = stringResource(R.string.hold_use), onClick = onUse)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp, 38.dp).clip(SquircleShape(10.dp)).background(colour.shown()).border(1.dp, scheme.outlineVariant, SquircleShape(10.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { copy(copyText); copies++ }, modifier = Modifier.size(40.dp).semantics { contentDescription = copyLabel }) { CopyGlyph(copies) }
    }
}

// Gamut.

@Composable
private fun GamutCard(c: Colour, hold: Hold, fill: Color, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 8.dp, fill, null, ghost) {
        val p = LocalHost.current.prefs
        val scheme = MaterialTheme.colorScheme
        val g = fits(c)
        val outside = g != Gamut.SRGB
        val name = nameOf(c) ?: Describe.plain(c)
        val hex = Formats.Hex.write(c, formatOptions(p))
        // The colour, and when it lies outside sRGB, what hex and rgb() give beside it, as on the big swatch.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            val left = c.shown()
            val leftInk = contentOn(left)
            Column(Modifier.weight(1f).fillMaxHeight().background(left).padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text(name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = leftInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                if (outside) {
                    Text(stringResource(gamutWord(g)), style = MaterialTheme.typography.labelLarge, color = leftInk.copy(alpha = 0.85f))
                } else {
                    Text(hex, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), color = leftInk.copy(alpha = 0.85f), maxLines = 1)
                }
            }
            if (outside) {
                val right = c.mapped(Gamut.SRGB).shown()
                val rightInk = contentOn(right)
                Column(
                    Modifier.weight(1f).fillMaxHeight().background(right).padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.Bottom,
                ) {
                    Text("sRGB", style = MaterialTheme.typography.labelLarge, color = rightInk.copy(alpha = 0.85f))
                    Text(hex, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), color = rightInk, maxLines = 1)
                }
            }
        }
        if (outside) {
            Text(
                stringResource(R.string.outside_note), Modifier.arrive(hold, 0.16f).padding(start = 16.dp, end = 16.dp, top = 12.dp),
                style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
            )
        }
        SectionTitle(R.string.hold_g_where, hold, 0.2f)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Gamut.entries.forEachIndexed { i, gm -> LadderRow(c, gm, Modifier.arrive(hold, 0.24f + i * 0.04f)) }
        }
        SectionTitle(R.string.hold_g_vivid, hold, 0.36f)
        Headroom(c, Modifier.arrive(hold, 0.4f).padding(horizontal = 16.dp))
        SectionTitle(R.string.hold_g_channels, hold, 0.44f)
        Channels(c, Modifier.arrive(hold, 0.48f).padding(horizontal = 16.dp))
        SectionTitle(R.string.hold_g_screen, hold, 0.52f)
        Text(
            screenLine(c), Modifier.arrive(hold, 0.56f).padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
            style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface,
        )
    }
}

/** One gamut: whether the colour fits it, and if not, the nearest colour inside and how far it is. */
@Composable
private fun LadderRow(c: Colour, g: Gamut, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val cc = LocalChromaColors.current
    val ok = c.inGamut(g, 1e-5)
    val near = if (ok) c else c.mapped(g)
    val de = Difference.deOk(c, near)
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp, 38.dp).clip(SquircleShape(10.dp)).background(near.shown()).border(1.dp, scheme.outlineVariant, SquircleShape(10.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(g.label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            Text(
                if (ok) stringResource(R.string.hold_g_fits) else stringResource(R.string.hold_g_nearest, fixed(de, 1)),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant,
            )
        }
        // A tick or a cross, so the result does not rest on telling green from red.
        Icon(if (ok) Icons.Outlined.Check else Icons.Outlined.Close, null, Modifier.size(18.dp), tint = if (ok) cc.pass else cc.fail)
    }
}

/** How much chroma the colour has, against the most sRGB and Display P3 can show at its lightness and hue. */
@Composable
private fun Headroom(c: Colour, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val ok = c.oklch
    val l = ok.c1.coerceIn(0.0, 1.0)
    val h = ok.c3.takeIf { !it.isNaN() } ?: 0.0
    val chroma = ok.c2.coerceAtLeast(0.0)
    val sEdge = GamutEdge.maxChroma(l, h, Gamut.SRGB)
    val pEdge = GamutEdge.maxChroma(l, h, Gamut.DISPLAY_P3)
    val share = if (sEdge > 1e-4) chroma / sEdge else 0.0
    val top = maxOf(pEdge, chroma, 1e-4)
    val fill = c.shown()
    val track = scheme.surfaceVariant
    val mark = scheme.onSurface
    Column(modifier) {
        Text(stringResource(R.string.hold_g_vivid_share, (share * 100).roundToInt()), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(12.dp).clearAndSetSemantics { }) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = r)
            drawRoundRect(fill, size = Size((chroma / top).toFloat() * size.width, size.height), cornerRadius = r)
            // Full strength at the sRGB edge, fainter at P3's.
            for ((edge, a) in listOf(sEdge to 1f, pEdge to 0.45f)) {
                val x = ((edge / top).toFloat() * size.width).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
                drawLine(mark.copy(alpha = a), Offset(x, -3.dp.toPx()), Offset(x, size.height + 3.dp.toPx()), strokeWidth = 2.dp.toPx())
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.hold_g_edges, fixed(chroma, 3), fixed(sEdge, 3), fixed(pEdge, 3)),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant,
        )
    }
}

private fun pct(x: Double): String = if (x * 100 < 10) fixed(x * 100, 1) else fixed(x * 100, 0)

/** Red, green and blue unclamped, flagged where they go past 0 or 255, beside what hex gives. */
@Composable
private fun Channels(c: Colour, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val cc = LocalChromaColors.current
    val raw = c.to(Space.SRGB)
    val argb = c.toArgb()
    val bytes = intArrayOf((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)
    val names = listOf(R.string.ch_name_red, R.string.ch_name_green, R.string.ch_name_blue)
    val hues = listOf(Color(0xFFE5484D), Color(0xFF30A46C), Color(0xFF3E63DD))
    val track = scheme.surfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0..2) {
            val v = raw[i]
            val over = v > 1 + 1e-5
            val under = v < -1e-5
            val flag = when {
                over -> stringResource(R.string.hold_g_over, pct(v - 1))
                under -> stringResource(R.string.hold_g_under, pct(-v))
                else -> null
            }
            val hue = hues[i]
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(names[i]), Modifier.width(64.dp), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
                Canvas(Modifier.weight(1f).height(8.dp)) {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(track, cornerRadius = r)
                    drawRoundRect(hue, size = Size(v.coerceIn(0.0, 1.0).toFloat() * size.width, size.height), cornerRadius = r)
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
        Text(stringResource(R.string.hold_g_raw_note), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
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

// Copy.

@Composable
private fun CopyCard(c: Colour, hold: Hold, onCopied: () -> Unit, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 18.dp, Color.Transparent, null, ghost) {
        val host = LocalHost.current
        val p = host.prefs
        val haptics = rememberHaptics()
        val names = rememberNames() ?: Names.Empty
        val o = formatOptions(p)
        val word = nameOf(c) ?: Describe.plain(c)
        val default = copyFormat(p)
        val value = default.write(c, o)
        Band(c, word, value)
        SectionTitle(R.string.hold_c_formats, hold, 0.18f)
        val choosable = remember { S.formatOptions.map { it.first }.toSet() }
        val formats = Formats.builtIn + listOfNotNull(customFormat(p, names))
        formats.forEachIndexed { i, f ->
            ValueRow(
                f.label, f.write(c, o), Modifier.arrive(hold, 0.22f + i * 0.012f), onCopied,
                star = if (f.id in choosable) f.id == default.id else null,
                onStar = { p[S.copyFormat] = f.id; haptics.tick() },
            )
        }
        SectionTitle(R.string.hold_c_with_name, hold, 0.44f)
        ValueRow(stringResource(R.string.hold_c_name_space), "$word $value", Modifier.arrive(hold, 0.46f), onCopied)
        ValueRow(stringResource(R.string.hold_c_name_colon), "$word: $value", Modifier.arrive(hold, 0.48f), onCopied)
        SectionTitle(R.string.hold_c_code, hold, 0.5f)
        snippets(c, word, o).forEachIndexed { i, (label, line) ->
            ValueRow(label, line, Modifier.arrive(hold, 0.52f + i * 0.012f), onCopied)
        }
        Spacer(Modifier.height(10.dp))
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

// History.

@Composable
private fun HistoryCard(session: Session, hold: Hold, fromAhead: Boolean, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 24.dp, Color.Transparent, null, ghost) {
        val p = LocalHost.current.prefs
        val haptics = rememberHaptics()
        val scheme = MaterialTheme.colorScheme
        val version = session.version
        val steps = remember(version) { session.behind + session.committed + session.ahead }
        val now = remember(version) { session.behind.size }
        val here = session.committed
        val name = nameOf(here) ?: Describe.plain(here)
        Band(here, name, Formats.Hex.write(here, formatOptions(p)), stringResource(R.string.hold_h_step, now + 1, steps.size))
        SectionTitle(R.string.hold_h_title, hold, 0.2f)
        // Oldest on the left, as Undo points left and Redo right. Opened from Undo, the steps
        // back are in view; from Redo, the steps ahead.
        val strip = rememberLazyListState(initialFirstVisibleItemIndex = if (fromAhead) now else (now - 5).coerceAtLeast(0))
        LazyRow(
            Modifier.fillMaxWidth().arrive(hold, 0.26f),
            state = strip,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(steps) { i, colour ->
                val at = i == now
                val said = stringResource(R.string.hold_h_said, spoken(p, colour, nameOf(colour)), i + 1, steps.size)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(44.dp).clip(SquircleShape(12.dp)).background(colour.shown())
                            .border(if (at) 2.dp else 1.dp, if (at) scheme.primary else scheme.outlineVariant, SquircleShape(12.dp))
                            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.hold_use)) { if (session.jump(i - now)) haptics.tick() }
                            .clearAndSetSemantics { contentDescription = said },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (at) stringResource(R.string.hold_h_now) else "",
                        style = MaterialTheme.typography.labelSmall, color = scheme.primary, maxLines = 1,
                    )
                }
            }
        }
        Text(
            stringResource(R.string.hold_h_counts, now, steps.size - 1 - now),
            Modifier.arrive(hold, 0.3f).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 18.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant,
        )
    }
}

// Hex.

@Composable
private fun HexCard(c: Colour, hold: Hold, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 8.dp, Color.Transparent, null, ghost) {
        val host = LocalHost.current
        val p = host.prefs
        val haptics = rememberHaptics()
        val o = formatOptions(p)
        val argb = c.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        val a = (argb ushr 24) and 0xFF
        val lower = "#%02x%02x%02x".format(Locale.ROOT, r, g, b)
        Band(c, nameOf(c) ?: Describe.plain(c), Formats.Hex.write(c, o))

        SectionTitle(R.string.hold_x_ways, hold, 0.18f)
        val ways = buildList {
            add(R.string.hold_x_lower to lower)
            add(R.string.hold_x_upper to lower.uppercase(Locale.ROOT))
            add(R.string.hold_x_alpha to lower + "%02x".format(Locale.ROOT, a))
            if (r % 17 == 0 && g % 17 == 0 && b % 17 == 0) add(R.string.hold_x_short to "#" + listOf(r, g, b).joinToString("") { (it / 17).toString(16) })
            add(R.string.hold_x_no_hash to lower.drop(1))
            add(R.string.hold_x_android to Formats.Android.write(c, o))
            add(R.string.hold_x_int to argb.toString())
        }
        ways.forEachIndexed { i, (label, value) -> ValueRow(stringResource(label), value, Modifier.arrive(hold, 0.22f + i * 0.02f), onCopied = {}) }

        SectionTitle(R.string.hold_x_close, hold, 0.38f)
        val base = Colour.fromArgb(argb)
        for ((i, pair) in listOf(R.string.hold_x_short3 to 17, R.string.hold_x_websafe to 51).withIndex()) {
            val (label, step) = pair
            fun snap(v: Int) = ((v / step.toDouble()).roundToInt() * step).coerceIn(0, 255)
            val sr = snap(r); val sg = snap(g); val sb = snap(b)
            val near = Colour.fromArgb((a shl 24) or (sr shl 16) or (sg shl 8) or sb).copy(alpha = c.alpha)
            val text = if (step == 17) "#" + listOf(sr, sg, sb).joinToString("") { (it / 17).toString(16) } else "#%02x%02x%02x".format(Locale.ROOT, sr, sg, sb)
            val exact = sr == r && sg == g && sb == b
            val how = if (exact) stringResource(R.string.hold_exact) else stringResource(R.string.hold_delta, fixed(Difference.deOk(base, near), 1))
            NearRow(near, stringResource(label), "$text · $how", text, Modifier.arrive(hold, 0.42f + i * 0.03f)) {
                host.session.commit(near)
                haptics.confirm()
                hold.hide()
            }
        }

        SectionTitle(R.string.hold_x_bytes, hold, 0.48f)
        val channels = buildList {
            add(Triple("R", R.string.ch_name_red, r))
            add(Triple("G", R.string.ch_name_green, g))
            add(Triple("B", R.string.ch_name_blue, b))
            if (a < 255) add(Triple("A", R.string.ch_name_alpha, a))
        }
        Row(Modifier.arrive(hold, 0.52f).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((letter, name, v) in channels) ByteTile(letter, stringResource(name), v)
        }
    }
}

/** One byte of the hex: its two digits, its value out of 255 and as a share of it. */
@Composable
private fun RowScope.ByteTile(letter: String, name: String, v: Int) {
    val scheme = MaterialTheme.colorScheme
    val digits = "%02X".format(Locale.ROOT, v)
    val said = stringResource(R.string.hold_x_byte_said, name, digits, v)
    Column(
        Modifier.weight(1f).clip(SquircleShape(14.dp)).background(scheme.surfaceContainerHighest).padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = said },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(letter, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        Text(digits, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium), color = scheme.onSurface)
        Text(v.toString(), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = scheme.onSurface)
        Text("${(v * 100 / 255.0).roundToInt()}%", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant)
    }
}

// Name.

@Composable
private fun NameCard(c: Colour, hold: Hold, ghost: @Composable () -> Unit) {
    HoldFrame(hold, 8.dp, Color.Transparent, null, ghost) {
        val host = LocalHost.current
        val p = host.prefs
        val haptics = rememberHaptics()
        val scheme = MaterialTheme.colorScheme
        val o = formatOptions(p)
        val names = rememberNames()
        val name = nameOf(c)
        val plain = Describe.plain(c)
        val word = name ?: plain
        val hex = Formats.Hex.write(c, o)
        Band(c, word, hex, if (name != null) plain else null)

        SectionTitle(R.string.hold_n_nearest, hold, 0.18f)
        if (names == null || names.size == 0) {
            Text(
                stringResource(R.string.hold_n_off), Modifier.arrive(hold, 0.22f).padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
        } else {
            // Named for what is shown, as the header's name is.
            val argb = c.toArgb()
            val near = remember(names, argb) { names.nearest(Colour.fromArgb(argb), 5) }
            near.forEachIndexed { i, n ->
                val how = if (n.distance < 0.05) stringResource(R.string.hold_exact) else stringResource(R.string.hold_delta, fixed(n.distance, 1))
                NearRow(n.colour, n.name, Formats.Hex.write(n.colour, o) + " · " + how, n.name, Modifier.arrive(hold, 0.22f + i * 0.03f)) {
                    host.session.commit(n.colour)
                    haptics.confirm()
                    hold.hide()
                }
            }
        }

        SectionTitle(R.string.hold_n_plain, hold, 0.4f)
        val ok = c.oklch
        Text(plain, Modifier.arrive(hold, 0.42f).padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
        Row(Modifier.arrive(hold, 0.44f).padding(start = 16.dp, end = 16.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(stringResource(R.string.hold_n_light), "${(ok.c1 * 100).roundToInt()}%")
            Stat(stringResource(R.string.hold_n_chroma), fixed(ok.c2.coerceAtLeast(0.0), 3))
            Stat(stringResource(R.string.hold_n_hue), if (ok.c3.isNaN() || ok.c2 < 0.0005) "—" else "${ok.c3.roundToInt()}°")
        }

        SectionTitle(R.string.hold_n_copy, hold, 0.48f)
        ValueRow(stringResource(R.string.hold_n_name), word, Modifier.arrive(hold, 0.5f), onCopied = {})
        ValueRow(stringResource(R.string.hold_n_name_hex), "$word $hex", Modifier.arrive(hold, 0.52f), onCopied = {})
        Spacer(Modifier.height(10.dp))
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
