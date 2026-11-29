package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.engine.play.EyeScore
import com.wasimaster.wmchroma.engine.play.HueShape
import com.wasimaster.wmchroma.engine.play.hueCue
import com.wasimaster.wmchroma.engine.play.hueGap
import com.wasimaster.wmchroma.engine.play.makeWheel
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalVision
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** True while a screen reader explores by touch, kept up to date, because the countdown stops as soon as one starts. */
@Composable
private fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(android.view.accessibility.AccessibilityManager::class.java) }
    var on by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = android.view.accessibility.AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

/** A switch kept in the store's session table: [fallback] until the person first changes it. */
@Composable
private fun rememberSwitch(key: String, fallback: Boolean): Pair<Boolean, (Boolean) -> Unit> {
    val host = LocalHost.current
    var kept by remember(key) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(key) {
        val saved = withContext(Dispatchers.IO) { host.store.sessionGet(key) }
        // A change made before this read finished is the newer one.
        if (kept == null && saved != null) kept = saved == "1"
    }
    return (kept ?: fallback) to { on: Boolean -> kept = on; host.write { host.store.sessionPut(key, if (on) "1" else "0") } }
}

/**
 * Find a colour's hue on the OKLCH wheel that Harmonies uses, then place its partners under a
 * rule. The countdown is optional, and the shape cues make it playable without seeing colour.
 */
@Composable
fun WheelGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    val exploring = rememberTouchExploration()
    val (timed, setTimed) = rememberSwitch("wheel_timed", true)
    val (cues, setCues) = rememberSwitch("wheel_cues", exploring)
    var level by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }
    val round = remember(seed, level) { makeWheel(seed, level) }
    var placed by rememberSaveable(seed, level, stateSaver = IntListSaver) { mutableStateOf(emptyList<Int>()) }
    // Starts at least 90° from the answer.
    var turn by rememberSaveable(seed, level) { mutableIntStateOf(Math.floorMod(round.hue.toInt() + 90 + Math.floorMod(seed, 180L).toInt(), 360)) }
    var moved by rememberSaveable(seed, level) { mutableStateOf(false) }
    var late by rememberSaveable(seed, level) { mutableStateOf(false) }
    val (best, keep) = rememberBest("best_wheel_$level")
    val done = late || placed.size >= round.count

    // Ten seconds a marker, or longer where the phone's accessibility settings ask for more.
    val allowed = round.count * 10_000L
    val limit = wholeSeconds(LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(allowed, containsText = true, containsControls = true) ?: allowed)
    val canTime = !exploring && limit != null
    val timing = timed && canTime
    val running = timing && moved && !done
    var left by rememberSaveable(seed, level, limit) { mutableIntStateOf(limit ?: 0) }

    fun score(markers: List<Int>) = EyeScore.wheel(round.misses(markers.map { it.toDouble() }))
    fun finish(markers: List<Int>) {
        val s = score(markers)
        keep(s)
        if (s >= 80) haptics.confirm() else haptics.reject()
    }
    val timeUp by rememberUpdatedState({ late = true; finish(placed) })
    LaunchedEffect(seed, level, limit, running) {
        if (!running) return@LaunchedEffect
        while (left > 0) { delay(1000); left-- }
        timeUp()
    }

    val rule = ruleName(round.rule)
    val fill = round.target.shown()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ChoiceChips(LEVEL_NAMES, level) { level = it; seed = System.nanoTime(); haptics.tick() }
        val targetSaid = stringResource(R.string.game_colour_said, Describe.plain(round.target))
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(SquircleShape(22.dp)).background(cc.surround).padding(14.dp)) {
            Box(Modifier.fillMaxWidth().height(88.dp).background(fill).semantics { contentDescription = targetSaid })
        }
        if (cues) HueCueLine(round.hue)
        Text(
            when {
                done -> stringResource(R.string.g2_wheel_result, oneDecimal(round.misses(placed.map { it.toDouble() }).average()))
                placed.isEmpty() -> stringResource(R.string.g2_wheel_find)
                else -> stringResource(R.string.g2_wheel_first, hueGap(round.hue, placed.first().toDouble()).roundToInt()) + " " +
                    stringResource(R.string.g2_wheel_partner, rule, placed.size, round.count - 1)
            }.let { if (late) stringResource(R.string.g2_wheel_time_up) + " " + it else it },
            // The same line all through, so each step is spoken.
            Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyLarge,
        )
        if (done) {
            val angles = round.rule.offsets.filter { it != 0.0 }.joinToString(", ") { "${normHue(it).roundToInt()}°" }
            Text(stringResource(R.string.g2_wheel_angles, rule, angles), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Shown but not read out by itself: a live countdown would talk every second.
        if (timing && !done) Text(stringResource(R.string.g2_wheel_left, left), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))

        // Nothing is given away before its own step: the first hue once it's been placed, the partners at the end.
        val answers = when { done -> listOf(round.hue) + round.partners; placed.isNotEmpty() -> listOf(round.hue); else -> emptyList() }
        HueRing(
            turn, placed, answers, cues, open = !done,
            Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp).widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f),
        ) { turn = it; moved = true }
        ResultRow(done, score(placed), best, R.string.g2_wheel_place, onNext = { seed = System.nanoTime(); haptics.click() }) {
            val all = placed + turn
            placed = all
            moved = true
            if (all.size >= round.count) finish(all) else haptics.click()
        }

        WheelSwitch(R.string.g2_wheel_timer, if (canTime) R.string.g2_wheel_timer_sum else R.string.g2_wheel_timer_off, timing, canTime) { setTimed(it); haptics.click() }
        WheelSwitch(R.string.g2_wheel_cues, R.string.g2_wheel_cues_sum, cues, true) { setCues(it); haptics.click() }
    }
}

@Composable
private fun WheelSwitch(title: Int, summary: Int, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    // One switch, label and all: the row is what TalkBack and a tap both toggle.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun shapeName(s: HueShape): String = stringResource(
    when (s) {
        HueShape.CIRCLE -> R.string.g2_shape_circle
        HueShape.TRIANGLE -> R.string.g2_shape_triangle
        HueShape.SQUARE -> R.string.g2_shape_square
        HueShape.PLUS -> R.string.g2_shape_plus
        HueShape.STAR -> R.string.g2_shape_star
        HueShape.BAR -> R.string.g2_shape_bar
    },
)

@Composable
private fun cueText(hue: Double): String {
    val cue = hueCue(hue)
    return if (cue.tenths == 0) stringResource(R.string.g2_wheel_cue_at, shapeName(cue.from))
    else stringResource(R.string.g2_wheel_cue_between, cue.tenths * 10, shapeName(cue.from), shapeName(cue.to))
}

/** Where a hue is, by shape: a dot on the line between the two shapes it lies between on the wheel, then the same in words. */
@Composable
private fun HueCueLine(hue: Double) {
    val cue = hueCue(hue)
    val ink = MaterialTheme.colorScheme.onSurface
    val line = MaterialTheme.colorScheme.outline
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        // Drawn only: the words below say the same.
        Canvas(Modifier.fillMaxWidth().height(32.dp)) {
            val r = 10.dp.toPx()
            val y = size.height / 2
            val x0 = r * 3
            val x1 = size.width - r * 3
            drawLine(line, Offset(x0, y), Offset(x1, y), 2.dp.toPx())
            hueShape(cue.from, Offset(r, y), r, ink)
            hueShape(cue.to, Offset(size.width - r, y), r, ink)
            drawCircle(ink, 6.dp.toPx(), Offset(x0 + (x1 - x0) * cue.tenths / 10f, y))
        }
        Text(cueText(hue), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * The hue ring, laid out like the one in Harmonies: hue 0 to the right, counting anticlockwise,
 * whichever way the language runs. One marker turns. [placed] markers are circles and [answers]
 * are diamonds. With [cues], the six shapes stand inside the ring at their own hues.
 *
 * With focus, Left and Right turn the marker a degree (ten with Shift).
 */
@Composable
private fun HueRing(turn: Int, placed: List<Int>, answers: List<Double>, cues: Boolean, open: Boolean, modifier: Modifier, onTurn: (Int) -> Unit) {
    val cc = LocalChromaColors.current
    val change by rememberUpdatedState(onTurn)
    val latest by rememberUpdatedState(turn)
    // A sweep runs clockwise on screen while hues here run counter-clockwise, so the stops go backwards.
    val gamut = LocalGamut.current
    val vision = LocalVision.current
    val ring = remember(gamut, vision) { (0..36).map { Colour(Space.OKLCH, 0.72, 0.13, (360.0 - it * 10.0) % 360.0).toCompose(gamut, vision) } }
    val marker = Colour(Space.OKLCH, 0.72, 0.13, turn.toDouble()).shown()
    val ink = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val name = stringResource(R.string.g2_wheel_ring)
    val first = answers.firstOrNull()
    val at = if (first == null) stringResource(R.string.g2_wheel_hue, turn) else stringResource(R.string.g2_wheel_hue_first, turn, first.roundToInt())
    val state = if (cues) at + ". " + cueText(turn.toDouble()) else at
    val on = stringResource(R.string.g2_wheel_on)
    val back = stringResource(R.string.g2_wheel_back)
    fun nudge(step: Int) = change(Math.floorMod(latest + step, 360))
    val keys = remember { MutableInteractionSource() }
    val focused by keys.collectIsFocusedAsState()

    Canvas(
        modifier
            .semantics {
                contentDescription = name
                stateDescription = state
                progressBarRangeInfo = ProgressBarRangeInfo(turn.toFloat(), 0f..359f, steps = 358)
                if (open) {
                    setProgress { change(it.roundToInt().coerceIn(0, 359)); true }
                    // Bigger steps than the slider's one degree.
                    customActions = listOf(
                        CustomAccessibilityAction(on) { nudge(15); true },
                        CustomAccessibilityAction(back) { nudge(-15); true },
                    )
                } else disabled()
            }
            .onKeyEvent { e ->
                val dir = when (e.key) {
                    Key.DirectionRight -> 1
                    Key.DirectionLeft -> -1
                    else -> return@onKeyEvent false
                }
                if (open && e.type == KeyEventType.KeyDown) nudge(dir * (if (e.isShiftPressed) 10 else 1))
                true
            }
            .focusable(enabled = open, interactionSource = keys)
            .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
            .pointerInput(open) {
                if (!open) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun turnTo(p: Offset) {
                        val dx = p.x - size.width / 2f
                        val dy = p.y - size.height / 2f
                        // Near the centre, a tiny movement would swing the marker right round.
                        if (hypot(dx, dy) < min(size.width, size.height) * 0.08f) return
                        // Screen angles turn clockwise (y runs down); the hues turn the other way.
                        change(Math.floorMod(-Math.toDegrees(atan2(dy, dx).toDouble()).roundToInt(), 360))
                    }
                    turnTo(down.position)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) break
                        if (p.positionChange() != Offset.Zero) { p.consume(); turnTo(p.position) }
                    }
                }
            },
    ) {
        val r = size.minDimension / 2
        val ringW = r * 0.2f
        val mid = r - ringW / 2
        fun spot(hue: Double, reach: Float): Offset {
            val a = Math.toRadians(-hue)
            return Offset(center.x + (cos(a) * reach).toFloat(), center.y + (sin(a) * reach).toFloat())
        }
        drawCircle(cc.surround, r, center)
        drawCircle(Brush.sweepGradient(ring, center), mid, center, style = Stroke(ringW))
        if (cues) for (s in HueShape.entries) hueShape(s, spot(s.ordinal * 60.0, r - ringW - 18.dp.toPx()), 9.dp.toPx(), cc.ink)
        // Light over dark, so each mark reads on any part of the ring.
        for (h in answers) {
            val p = spot(h, mid)
            drawPath(points(p, FloatArray(4) { 13.dp.toPx() }), Color.Black)
            drawPath(points(p, FloatArray(4) { 10.dp.toPx() }), Color.White)
        }
        for (h in placed) {
            val p = spot(h.toDouble(), mid)
            drawCircle(Color.Black, 10.dp.toPx(), p, style = Stroke(5.dp.toPx()))
            drawCircle(Color.White, 10.dp.toPx(), p, style = Stroke(2.dp.toPx()))
        }
        if (open) {
            val p = spot(turn.toDouble(), mid)
            drawLine(cc.ink, center, spot(turn.toDouble(), r - ringW), 3.dp.toPx())
            drawCircle(ink, 18.dp.toPx(), p)
            drawCircle(surface, 16.dp.toPx(), p)
            drawCircle(marker, 12.dp.toPx(), p)
        }
    }
}

/** A closed shape with a corner for each of [radii], evenly spaced round [at] from the top. */
private fun points(at: Offset, radii: FloatArray): Path = Path().apply {
    radii.forEachIndexed { i, r ->
        val a = Math.toRadians(-90.0 + 360.0 * i / radii.size)
        val x = at.x + (cos(a) * r).toFloat()
        val y = at.y + (sin(a) * r).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** One of the six cue shapes, about [r] from its middle to its edge. */
private fun DrawScope.hueShape(shape: HueShape, at: Offset, r: Float, ink: Color) {
    fun bar(halfWidth: Float, halfHeight: Float) = drawRect(ink, Offset(at.x - halfWidth, at.y - halfHeight), Size(halfWidth * 2, halfHeight * 2))
    when (shape) {
        HueShape.CIRCLE -> drawCircle(ink, r, at)
        HueShape.TRIANGLE -> drawPath(points(at, FloatArray(3) { r * 1.15f }), ink)
        HueShape.SQUARE -> bar(r * 0.85f, r * 0.85f)
        HueShape.PLUS -> { bar(r, r * 0.3f); bar(r * 0.3f, r) }
        HueShape.STAR -> drawPath(points(at, FloatArray(10) { if (it % 2 == 0) r * 1.15f else r * 0.48f }), ink)
        HueShape.BAR -> bar(r, r * 0.3f)
    }
}
