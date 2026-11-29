// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Coach.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** One stop of the tour: the element it points at, and what it says about it. */
data class CoachStep(val target: String, val title: Int, val body: Int)

/** The tour of the main screen, in the order it visits. Steps whose element is not on screen are passed by. */
val MAIN_TOUR = listOf(
    CoachStep("picker-chips", R.string.coach_chips_title, R.string.coach_chips_body),
    CoachStep("pick-area", R.string.coach_area_title, R.string.coach_area_body),
    CoachStep("pick-swatch", R.string.coach_swatch_title, R.string.coach_swatch_body),
    CoachStep("pick-aa", R.string.coach_aa_title, R.string.coach_aa_body),
    CoachStep("tray", R.string.coach_tray_title, R.string.coach_tray_body),
    CoachStep("nav-capture", R.string.coach_capture_title, R.string.coach_capture_body),
    CoachStep("nav-lab", R.string.coach_lab_title, R.string.coach_lab_body),
)

/** A tour: [key] is remembered once it has been seen through, so it shows only once. */
data class Tour(val key: String, val steps: List<CoachStep>)

/** Where each element a tour can point at sits on screen, as the elements report it, and the tour showing. */
@Stable
class CoachTargets {
    val bounds = mutableStateMapOf<String, Rect>()
    var tour by mutableStateOf<Tour?>(null)
}

val LocalCoach = staticCompositionLocalOf { CoachTargets() }

/** Marks this as an element a tour can point at, under [id], for as long as it is on screen. */
fun Modifier.coachTarget(id: String): Modifier = composed {
    val coach = LocalCoach.current
    DisposableEffect(id) { onDispose { coach.bounds.remove(id) } }
    onGloballyPositioned { coach.bounds[id] = it.boundsInRoot() }
}

/**
 * Shows [steps] as a tour the first time this is composed (while guides are on), once the screen
 * has had a moment to lay out. Leaving the screen ends it, unseen, so it comes back next time.
 */
@Composable
fun RequestTour(key: String, steps: List<CoachStep>) {
    val host = LocalHost.current
    val coach = LocalCoach.current
    LaunchedEffect(key) {
        if (!host.prefs[S.guides] || steps.isEmpty()) return@LaunchedEffect
        kotlinx.coroutines.delay(650)
        val seen = withContext(Dispatchers.Default) { host.store.sessionGet(key) } != null
        if (!seen && coach.tour == null) coach.tour = Tour(key, steps)
    }
    DisposableEffect(key) { onDispose { if (coach.tour?.key == key) coach.tour = null } }
}

/**
 * The tour showing, if any: the screen dims except for one element at a time, ringed, with a
 * note beside it on what it does, and back and forward buttons either side of the count. Skip
 * ends it. Place it last in the root, over everything.
 */
@Composable
fun CoachOverlay() {
    val host = LocalHost.current
    val coach = LocalCoach.current
    val tour = coach.tour
    var index by androidx.compose.runtime.remember(tour?.key) { mutableIntStateOf(0) }
    fun done() { val t = coach.tour ?: return; coach.tour = null; host.write { host.store.sessionPut(t.key, "1") } }
    // Pass over steps whose element is not on screen (the tray turned off, say).
    val live = tour?.steps.orEmpty().filter { coach.bounds[it.target]?.let { b -> b.width > 0 && b.height > 0 } == true }
    LaunchedEffect(tour, live.isEmpty()) { if (tour != null && live.isEmpty()) { kotlinx.coroutines.delay(300); if (coach.tour == tour) done() } }
    // The last step shown stays while the overlay fades out.
    var lastStep by androidx.compose.runtime.remember { mutableStateOf<CoachStep?>(null) }
    val stepNow = live.getOrNull(index.coerceIn(0, (live.size - 1).coerceAtLeast(0)))
    if (stepNow != null) lastStep = stepNow
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    AnimatedVisibility(tour != null && live.isNotEmpty(), enter = fadeIn(motion.fadeIn()), exit = fadeOut(motion.fadeOut())) {
        val step = stepNow ?: lastStep ?: return@AnimatedVisibility
        val target = coach.bounds[step.target] ?: return@AnimatedVisibility
        val density = LocalDensity.current
        val haptics = com.wasimaster.wmchroma.ui.kit.rememberHaptics()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = with(density) { maxWidth.toPx() }
            val screenH = with(density) { maxHeight.toPx() }
            val pad = with(density) { 8.dp.toPx() }
            val edge = with(density) { 3.dp.toPx() }
            // Kept inside the screen, so the ring shows whole around full-width elements.
            val want = Rect(
                (target.left - pad).coerceAtLeast(edge), (target.top - pad).coerceAtLeast(edge),
                (target.right + pad).coerceAtMost(w - edge), (target.bottom + pad).coerceAtMost(screenH - edge),
            )
            val hole by animateRectAsState(want, motion.glide(), label = "hole")
            // With motion reduced the ring stays still: no pulse at all, rather than a slower one.
            val pulse = if (motion.reduced) null else rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "ring")
            val ring = MaterialTheme.colorScheme.primary
            val last = index >= live.lastIndex
            fun next() { haptics.tick(); if (last) done() else index++ }
            fun back() { if (index > 0) { haptics.tick(); index-- } }
            Canvas(
                Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    // Taps anywhere move the tour on; nothing underneath reacts while it shows.
                    .pointerInput(index, live.size) { detectTapGestures { next() } },
            ) {
                drawRect(Color.Black.copy(alpha = 0.66f))
                val r = CornerRadius(16.dp.toPx())
                drawRoundRect(Color.Transparent, hole.topLeft, hole.size, r, blendMode = BlendMode.Clear)
                drawRoundRect(ring, hole.topLeft, hole.size, r, style = Stroke(3.dp.toPx()))
                if (pulse != null) {
                    val t = pulse.value
                    val grow = 10.dp.toPx() * t
                    drawRoundRect(
                        ring.copy(alpha = 0.5f * (1 - t)), Offset(hole.left - grow, hole.top - grow), Size(hole.width + 2 * grow, hole.height + 2 * grow),
                        CornerRadius(16.dp.toPx() + grow), style = Stroke(2.dp.toPx()),
                    )
                }
            }
            // The note goes below the element when it is in the top half of the screen, above it otherwise.
            val below = want.center.y < screenH / 2
            val gap = with(density) { 16.dp.toPx() }
            var noteH by androidx.compose.runtime.remember { mutableIntStateOf(0) }
            val wantY = (if (below) want.bottom + gap else want.top - gap - noteH).coerceIn(0f, (screenH - noteH).coerceAtLeast(0f))
            val y by androidx.compose.animation.core.animateFloatAsState(wantY, motion.glide(), label = "note")
            val pane = stringResource(R.string.coach_pane)
            val said = stringResource(R.string.coach_said, stringResource(step.title), stringResource(step.body))
            val count = stringResource(R.string.coach_count, index + 1, live.size)
            Surface(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().widthIn(max = 420.dp)
                    .offset { IntOffset(0, y.roundToInt()) }
                    .graphicsLayer { alpha = if (noteH == 0) 0f else 1f }
                    .onGloballyPositioned { noteH = it.size.height }
                    .semantics { paneTitle = pane },
                shape = com.wasimaster.wmchroma.ui.kit.SquircleShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp).animateContentSize(motion.glide())) {
                    // Only the words are a live region, read once per step; the buttons and the count are
                    // not read again each time. One node that stays, so a new step is a change TalkBack hears.
                    androidx.compose.animation.AnimatedContent(
                        step,
                        Modifier.clearAndSetSemantics { contentDescription = said; liveRegion = LiveRegionMode.Polite },
                        transitionSpec = { fadeIn(motion.fadeIn()) togetherWith fadeOut(motion.fadeOut()) using androidx.compose.animation.SizeTransform(clip = false) },
                        label = "words",
                    ) { s ->
                        Column {
                            Text(stringResource(s.title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(s.body), Modifier.padding(top = 4.dp, end = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        TextButton(onClick = ::done) { Text(stringResource(if (last) R.string.coach_done else R.string.intro_skip)) }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = ::back, enabled = index > 0) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.coach_back))
                        }
                        Text(
                            "${index + 1} / ${live.size}", Modifier.widthIn(min = 40.dp).semantics { contentDescription = count },
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        FilledIconButton(onClick = ::next) {
                            Icon(if (last) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.ArrowForward, stringResource(if (last) R.string.coach_done else R.string.intro_next))
                        }
                    }
                }
            }
        }
    }
}
