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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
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

/** Where each element the tour can point at sits on screen, as the elements report it. */
@Stable
class CoachTargets {
    val bounds = mutableStateMapOf<String, Rect>()
}

val LocalCoach = staticCompositionLocalOf { CoachTargets() }

/** Marks this as an element the tour can point at, under [id]. */
fun Modifier.coachTarget(id: String): Modifier = composed {
    val coach = LocalCoach.current
    onGloballyPositioned { coach.bounds[id] = it.boundsInRoot() }
}

/**
 * The first-run tour: the screen dims except for one element at a time, ringed, with a note
 * beside it on what it does. Next moves on, Skip ends it; it shows once, and only while guides
 * are on. Place it last in the root, over everything.
 */
@Composable
fun CoachTour(steps: List<CoachStep> = MAIN_TOUR) {
    val host = LocalHost.current
    val coach = LocalCoach.current
    var show by androidx.compose.runtime.remember { mutableStateOf(false) }
    var index by androidx.compose.runtime.remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (!host.prefs[S.guides]) return@LaunchedEffect
        // Give the screen a moment to lay out, so the first element is in place.
        kotlinx.coroutines.delay(600)
        show = withContext(Dispatchers.IO) { host.store.sessionGet(KEY) } == null
    }
    fun done() { show = false; host.write { host.store.sessionPut(KEY, "1") } }
    // Pass over steps whose element is not on screen (the tray turned off, say).
    val live = steps.filter { coach.bounds[it.target]?.let { b -> b.width > 0 && b.height > 0 } == true }
    LaunchedEffect(show, live.size) { if (show && live.isEmpty()) done() }
    AnimatedVisibility(show && live.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
        val step = live[index.coerceIn(0, live.lastIndex)]
        val target = coach.bounds.getValue(step.target)
        val density = LocalDensity.current
        val pad = with(density) { 8.dp.toPx() }
        val hole by animateRectAsState(Rect(target.left - pad, target.top - pad, target.right + pad, target.bottom + pad), tween(280), label = "hole")
        val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "ring")
        val ring = MaterialTheme.colorScheme.primary
        val last = index >= live.lastIndex
        fun next() { if (last) done() else index++ }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Canvas(
                Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    // Taps anywhere move the tour on; nothing underneath reacts while it shows.
                    .pointerInput(index) { detectTapGestures { next() } },
            ) {
                drawRect(Color.Black.copy(alpha = 0.68f))
                val r = CornerRadius(16.dp.toPx())
                drawRoundRect(Color.Transparent, hole.topLeft, hole.size, r, blendMode = BlendMode.Clear)
                drawRoundRect(ring, hole.topLeft, hole.size, r, style = Stroke(3.dp.toPx()))
                val grow = 10.dp.toPx() * pulse
                drawRoundRect(
                    ring.copy(alpha = 0.6f * (1 - pulse)), Offset(hole.left - grow, hole.top - grow), Size(hole.width + 2 * grow, hole.height + 2 * grow),
                    CornerRadius(16.dp.toPx() + grow), style = Stroke(2.dp.toPx()),
                )
            }
            // The note goes below the element when it is in the top half of the screen, above it otherwise.
            val screenH = with(density) { maxHeight.toPx() }
            val below = hole.center.y < screenH / 2
            val gap = with(density) { 16.dp.toPx() }
            var noteH by androidx.compose.runtime.remember { mutableIntStateOf(0) }
            val y = if (below) hole.bottom + gap else hole.top - gap - noteH
            Surface(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().widthIn(max = 420.dp)
                    .offset { IntOffset(0, y.roundToInt().coerceAtLeast(0)) }
                    .onGloballyPositioned { noteH = it.size.height }
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = com.wasimaster.wmchroma.ui.kit.SquircleShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)) {
                    Text(stringResource(step.title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(step.body), Modifier.padding(top = 4.dp, end = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("${index + 1} / ${live.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        if (!last) TextButton(onClick = ::done) { Text(stringResource(R.string.intro_skip)) }
                        Button(onClick = ::next) { Text(stringResource(if (last) R.string.coach_done else R.string.intro_next)) }
                    }
                }
            }
        }
    }
}

private const val KEY = "coach_seen"
