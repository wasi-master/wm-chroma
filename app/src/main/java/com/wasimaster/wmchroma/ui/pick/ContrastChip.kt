package com.wasimaster.wmchroma.ui.pick

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Whichever of white and black reads better on [c], by the measure the person chose. Checked on
 * every colour, so the text flips as a drag crosses the point where the other one wins.
 */
private fun inkOn(c: Colour, apca: Boolean): Colour =
    if (apca) {
        if (abs(Contrast.apca(Colour.White, c)) >= abs(Contrast.apca(Colour.Black, c))) Colour.White else Colour.Black
    } else {
        if (Contrast.wcag(Colour.White, c) >= Contrast.wcag(Colour.Black, c)) Colour.White else Colour.Black
    }

/** The ratio cut, never rounded, to [places] decimals, so a fail never shows as a pass. */
private fun ratioText(r: Double, places: Int): String {
    val k = if (places == 2) 100.0 else 10.0
    return "%.${places}f".format(Locale.ROOT, floor(r * k) / k) + ":1"
}

/** The chip's measure for one pairing: what it says, and whether that reads as body text. */
private class Reading(fg: Colour, bg: Colour, apcaOnly: Boolean) {
    val wcag = Contrast.wcag(fg, bg)
    val lc = abs(Contrast.apca(fg, bg))
    val pass = if (apcaOnly) lc >= 60 else wcag >= 4.5
    val value = if (apcaOnly) "Lc ${lc.toInt()}" else "%.1f".format(Locale.ROOT, floor(wcag * 10) / 10)
}

private val ChipRadius = 8.dp
private val CardRadius = 28.dp

/**
 * The contrast readout as one small chip. It starts on the colour itself, with white or black
 * text, whichever reads better; a tap moves on to the colour as text on white, then on black.
 * A hold opens every number, grown out of the chip.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ContrastChip(c: Colour) {
    val p = LocalHost.current.prefs
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val apcaOnly = p[S.contrastMethod] == "apca"
    val ink = inkOn(c, apcaOnly)
    val pairs = listOf(ink to c, c to Colour.White, c to Colour.Black)
    val words = listOf(if (ink == Colour.White) R.string.aa_white_on else R.string.aa_black_on, R.string.aa_on_white, R.string.aa_on_black)
    val m = mode % pairs.size
    val now = Reading(pairs[m].first, pairs[m].second, apcaOnly)
    val said = stringResource(R.string.aa_said, stringResource(words[m]), now.value, stringResource(if (now.pass) R.string.aa_pass else R.string.aa_fail))

    // The chip's place on screen, where the details grow from and shrink back to.
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val reveal = remember { Animatable(0f) }
    var open by remember { mutableStateOf(false) }
    // Hidden only once the card's window has drawn the chip's face over it, so it never blinks.
    var lifted by remember { mutableStateOf(false) }
    val show = {
        if (!open) {
            open = true
            haptics.lift()
        }
    }
    val shown: () -> Unit = {
        lifted = true
        scope.launch { reveal.animateTo(1f, motion.glide()) }
    }
    val hide: () -> Unit = {
        scope.launch {
            reveal.animateTo(0f, motion.glide())
            lifted = false
            open = false
        }
    }

    // What the chip shows, as one key: a flip of the text between white and black slides in
    // the same way a tap does. 0 and 3 are white and black text on the colour.
    val face = if (m == 0) (if (ink == Colour.White) 0 else 3) else m
    fun pairOf(k: Int) = when (k) {
        0 -> Colour.White to c
        3 -> Colour.Black to c
        1 -> c to Colour.White
        else -> c to Colour.Black
    }
    AnimatedContent(
        face,
        transitionSpec = {
            (slideInVertically(tween(160)) { it } + fadeIn(tween(160))) togetherWith
                (slideOutVertically(tween(160)) { -it } + fadeOut(tween(120)))
        },
        label = "aa",
        modifier = Modifier.coachTarget("pick-aa")
            .onGloballyPositioned { anchor = Rect(it.positionOnScreen(), it.size.toSize()) }
            // Hidden while the details are up: the card is the chip, stretched.
            .graphicsLayer { alpha = if (lifted) 0f else 1f }
            .clip(SquircleShape(ChipRadius))
            .combinedClickable(
                onClickLabel = stringResource(R.string.aa_next),
                onLongClickLabel = stringResource(R.string.aa_details),
                onLongClick = show,
            ) { mode = (m + 1) % pairs.size; haptics.tick() }
            .clearAndSetSemantics { contentDescription = said },
    ) { k ->
        val (f, b) = pairOf(k)
        ChipFace(f, b, Reading(f, b, apcaOnly), apcaOnly, Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(ChipRadius)).background(b.shown(), SquircleShape(ChipRadius)))
    }

    if (open) {
        val (f, b) = pairs[m]
        ContrastDetails(c, ink, apcaOnly, anchor, reveal, b, ghost = { ChipFace(f, b, now, apcaOnly) }, onShown = shown, onClose = hide)
    }
}

/** "Aa" in the text colour and the measure beside it, in white or black as reads best on [bg]. */
@Composable
private fun ChipFace(fg: Colour, bg: Colour, r: Reading, apcaOnly: Boolean, modifier: Modifier = Modifier) {
    val ink = fg.shown()
    val note = inkOn(bg, apcaOnly).shown()
    Row(modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Aa", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = ink)
        Spacer(Modifier.width(6.dp))
        Text(
            r.value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", textDecoration = if (r.pass) null else TextDecoration.LineThrough),
            color = note,
        )
    }
}

/** A squircle of [height] inside whatever it is given, for a layer whose clip shrinks with it. */
private class TopSquircle(private val height: Float, private val radius: androidx.compose.ui.unit.Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        SquircleShape(radius).createOutline(Size(size.width, height.coerceIn(0f, size.height)), layoutDirection, density)
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Every number for the colour, on a card that grows out of the chip at [anchor]. The card's frame
 * moves and stretches from the chip's bounds to its own while the chip's face fades out of it and
 * the card's rows fade in after it, one by one; closing runs the same path back into the chip.
 */
@Composable
private fun ContrastDetails(
    c: Colour,
    ink: Colour,
    apcaOnly: Boolean,
    anchor: Rect,
    reveal: Animatable<Float, AnimationVector1D>,
    ghostBg: Colour,
    ghost: @Composable () -> Unit,
    onShown: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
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
            onShown()
        }
        val insets = WindowInsets.safeDrawing
        val outline = MaterialTheme.colorScheme.outlineVariant
        val chipFill = ghostBg.shown()
        val close = stringResource(R.string.close)
        Layout(
            content = {
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer { alpha = reveal.value.coerceIn(0f, 1f) }
                        .background(Color.Black.copy(alpha = 0.32f))
                        .clickable(interactionSource = null, indication = null, onClickLabel = close, onClick = onClose),
                )
                DetailsCard(c, ink, apcaOnly, reveal)
                // The chip's face, drawn over the moving frame until the card has taken over.
                Box(
                    Modifier.drawBehind {
                        val r = lerp(ChipRadius.toPx(), CardRadius.toPx(), reveal.value.coerceIn(0f, 1f)).toDp()
                        val o = SquircleShape(r).createOutline(size, layoutDirection, this)
                        drawOutline(o, chipFill)
                        drawOutline(o, outline, style = Stroke(1.dp.toPx()))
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
            val chip = anchor.translate(-origin)
            // The card opens just up and left of the chip, so the chip seems to swell into it.
            val inset = 10.dp.toPx()
            val tx = (chip.left - inset).coerceIn(margin.toFloat(), (w - margin - cardW).toFloat().coerceAtLeast(margin.toFloat()))
            val ty = (chip.top - inset).coerceIn(minY.toFloat(), (maxY - body.height).toFloat().coerceAtLeast(minY.toFloat()))
            val t = reveal.value
            val fx = lerp(chip.left, tx, t)
            val fy = lerp(chip.top, ty, t)
            val fw = lerp(chip.width, cardW.toFloat(), t).coerceAtLeast(1f)
            val fh = lerp(chip.height, body.height.toFloat(), t).coerceAtLeast(1f)
            val radius = lerp(ChipRadius.toPx(), CardRadius.toPx(), t.coerceIn(0f, 1f))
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
                    shape = TopSquircle(fh / s, (radius / s).toDp())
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

/** A child of the card arriving in its turn: [at] is where in the reveal it starts. */
private fun Modifier.arriving(reveal: Animatable<Float, AnimationVector1D>, at: Float): Modifier = graphicsLayer {
    val k = ((reveal.value - at) / 0.4f).coerceIn(0f, 1f)
    alpha = k
    translationY = (1f - k) * 10.dp.toPx()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailsCard(c: Colour, ink: Colour, apcaOnly: Boolean, reveal: Animatable<Float, AnimationVector1D>) {
    val scheme = MaterialTheme.colorScheme
    val back = c.shown()
    val inkShown = ink.shown()
    val best = Reading(ink, c, apcaOnly)
    Column(Modifier.background(scheme.surfaceContainerHigh).verticalScroll(rememberScrollState())) {
        // The colour, with the text that reads best on it, at sizes from heading to fine print.
        Column(Modifier.fillMaxWidth().background(back).padding(horizontal = 20.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Aa", style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold), color = inkShown)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    val big = if (apcaOnly) "Lc ${best.lc.toInt()}" else ratioText(best.wcag, 2)
                    val small = if (apcaOnly) ratioText(best.wcag, 2) + " · " + Contrast.wcagLevel(best.wcag) else Contrast.wcagLevel(best.wcag) + " · Lc ${best.lc.toInt()}"
                    Text(big, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold), color = inkShown)
                    Text(small, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = inkShown.copy(alpha = 0.8f))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.aa_sample), Modifier.arriving(reveal, 0.18f), style = MaterialTheme.typography.titleMedium, color = inkShown)
            Text(stringResource(R.string.aa_sample), Modifier.arriving(reveal, 0.22f), style = MaterialTheme.typography.bodySmall, color = inkShown)
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(if (ink == Colour.White) R.string.aa_best_white else R.string.aa_best_black),
                Modifier.arriving(reveal, 0.26f),
                style = MaterialTheme.typography.labelMedium, color = inkShown.copy(alpha = 0.8f),
            )
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.aa_details_title), Modifier.arriving(reveal, 0.3f).semantics { heading() },
                style = MaterialTheme.typography.titleSmall, color = scheme.primary,
            )
            val rows = listOf(
                Triple(Colour.White, c, R.string.aa_white_on),
                Triple(Colour.Black, c, R.string.aa_black_on),
                Triple(c, Colour.White, R.string.aa_on_white),
                Triple(c, Colour.Black, R.string.aa_on_black),
            )
            for ((i, row) in rows.withIndex()) {
                PairRow(row.first, row.second, stringResource(row.third), Modifier.arriving(reveal, 0.34f + i * 0.06f))
            }
            Text(
                stringResource(R.string.aa_luminance, "%.2f".format(Locale.ROOT, Contrast.luminance(c) * 100)) + "\n" + stringResource(R.string.contrast_note_wcag),
                Modifier.arriving(reveal, 0.58f),
                style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
            )
        }
    }
}

/** One pairing: a sample, its name, the levels it meets and both measures. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PairRow(fg: Colour, bg: Colour, label: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val w = Contrast.wcag(fg, bg)
    val lc = abs(Contrast.apca(fg, bg)).toInt()
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(46.dp, 38.dp).clip(SquircleShape(10.dp)).background(bg.shown())
                .border(1.dp, scheme.outlineVariant, SquircleShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("Aa", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = fg.shown())
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Level("AA", w >= 4.5)
                Level("AAA", w >= 7.0)
                Level(stringResource(R.string.aa_large, "AA"), w >= 3.0)
                Level(stringResource(R.string.aa_large, "AAA"), w >= 4.5)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(ratioText(w, 2), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = scheme.onSurface)
            Text("Lc $lc", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant)
        }
    }
}

/** A WCAG level, marked with a tick or a cross as well as its colour. */
@Composable
private fun Level(name: String, ok: Boolean) {
    val cc = LocalChromaColors.current
    val tint = if (ok) cc.pass else cc.fail
    val said = stringResource(if (ok) R.string.aa_level_pass else R.string.aa_level_fail, name)
    Text(
        (if (ok) "✓ " else "✕ ") + name,
        Modifier.clip(SquircleShape(6.dp)).background(tint.copy(alpha = 0.14f)).padding(horizontal = 6.dp, vertical = 1.dp)
            .clearAndSetSemantics { contentDescription = said },
        style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1,
    )
}
