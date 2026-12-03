package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.engine.play.EyeScore
import com.wasimaster.wmchroma.engine.play.HueShape
import com.wasimaster.wmchroma.engine.play.WheelRound
import com.wasimaster.wmchroma.engine.play.hueCue
import com.wasimaster.wmchroma.engine.play.hueGap
import com.wasimaster.wmchroma.engine.play.makeWheel
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.FoldPanes
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalVision
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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
 * A colour and its partners in a harmony, to find on a hue wheel. Each has a tile with the target
 * above and the colour at its marker below, touching, so a match is seen as it is made. The
 * countdown is optional, and the shape cues make it playable without seeing colour.
 */
@Composable
fun WheelGame() {
    val haptics = rememberHaptics()
    val exploring = rememberTouchExploration()
    val (timed, setTimed) = rememberSwitch("wheel_timed", false)
    val (cues, setCues) = rememberSwitch("wheel_cues", exploring)
    var level by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }
    val round = remember(seed, level) { makeWheel(seed, level) }
    var markers by rememberSaveable(seed, level, stateSaver = IntListSaver) { mutableStateOf(round.starts(seed)) }
    var chosen by rememberSaveable(seed, level) { mutableIntStateOf(0) }
    var moved by rememberSaveable(seed, level) { mutableStateOf(false) }
    var checked by rememberSaveable(seed, level) { mutableStateOf(false) }
    var late by rememberSaveable(seed, level) { mutableStateOf(false) }
    var options by rememberSaveable { mutableStateOf(false) }
    val (best, keep) = rememberBest("best_wheel_$level")
    val done = late || checked
    val misses = round.misses(markers.map { it.toDouble() })

    // Ten seconds a marker, or longer where the phone's accessibility settings ask for more.
    val allowed = round.answers.size * 10_000L
    val limit = wholeSeconds(LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(allowed, containsText = true, containsControls = true) ?: allowed)
    val canTime = !exploring && limit != null
    val timing = timed && canTime
    val running = timing && moved && !done && !options
    var left by rememberSaveable(seed, level, limit) { mutableIntStateOf(limit ?: 0) }

    fun finish() {
        val s = EyeScore.wheel(misses)
        keep(s)
        if (s >= 80) haptics.confirm() else haptics.reject()
    }
    // Time running out marks the markers where they are.
    val timeUp by rememberUpdatedState({ late = true; finish() })
    LaunchedEffect(seed, level, limit, running) {
        if (!running) return@LaunchedEffect
        while (left > 0) { delay(1000); left-- }
        timeUp()
    }
    fun choose(i: Int) { if (i != chosen) { chosen = i; haptics.tick() } }
    fun move(i: Int, hue: Int) {
        chosen = i
        if (markers[i] == hue) return
        markers = markers.toMutableList().also { it[i] = hue }
        moved = true
    }

    val room = LocalRoom.current
    // Lambdas, not ::choose and ::move. References to a local function are equal whatever they
    // capture, so the ring would keep the first round's and turn markers no longer on screen.
    val ring: @Composable (Modifier) -> Unit = { m ->
        HueRing(round, markers, chosen, cues, done, m, onChoose = { i -> choose(i) }, onMove = { i, hue -> move(i, hue) })
    }
    val rest: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            ChoiceChips(LEVEL_NAMES, level) { level = it; seed = System.nanoTime(); haptics.tick() }
            Text(
                if (!done) stringResource(R.string.g2_wheel_help)
                else (if (late) stringResource(R.string.g2_wheel_time_up) + " " else "") + stringResource(R.string.g2_wheel_result, oneDecimal(misses.average())),
                // The same line all through, so the result is spoken.
                Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
            )
            // Shown but not read out by itself: a live countdown would talk every second.
            if (timing && !done) Text(stringResource(R.string.g2_wheel_left, left), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
            Row(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).widthIn(max = 480.dp).fillMaxWidth()
                    .clip(SquircleShape(22.dp)).background(LocalChromaColors.current.surround).padding(8.dp),
            ) {
                round.answers.forEachIndexed { i, answer ->
                    MatchTile(
                        i + 1, round.at(answer), round.at(markers[i].toDouble()), markers[i],
                        chosen = !done && i == chosen, miss = if (done) misses[i].roundToInt() else null,
                        answerCue = if (cues) cueText(answer) else null,
                        Modifier.weight(1f), onChoose = { choose(i) }, onHue = { move(i, it) },
                    )
                }
            }
            if (cues) HueCueLine(round.answers[chosen])
            // Small enough in a short window for the tiles to stay in sight while it is turned.
            if (!room.apart) ring(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).widthIn(max = minOf(if (room.wide) 480.dp else 340.dp, room.height * 0.4f)).fillMaxWidth().aspectRatio(1f))
            ResultRow(done, EyeScore.wheel(misses), best, R.string.game_check, onNext = { seed = System.nanoTime(); haptics.click() }) {
                checked = true
                finish()
            }
            Text(
                stringResource(R.string.g2_wheel_steps, ruleName(round.rule), round.steps.joinToString(", ") { "${it.roundToInt()}°" }),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val on = listOfNotNull(R.string.g2_wheel_timer.takeIf { timing }, R.string.g2_wheel_cues.takeIf { cues }).map { stringResource(it) }
        OptionRow(stringResource(R.string.g2_wheel_options), on.joinToString(", ").ifEmpty { stringResource(R.string.c_off) }, Modifier.padding(top = 8.dp)) { options = true }
    }
    val fold = room.tabletop
    val alone: @Composable BoxScope.() -> Unit = { ring(Modifier.align(Alignment.Center).padding(16.dp).aspectRatio(1f, matchHeightConstraintsFirst = true)) }
    val scroll = rememberScrollState()
    val scrolled: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(scroll).padding(vertical = 16.dp)) {
            Centred { Column(Modifier.fillMaxWidth(), content = rest) }
        }
    }
    if (fold != null) FoldPanes(fold, above = alone) { scrolled() }
    else if (room.split) SidePanes(
        Modifier.navigationBarsPadding(), sideWidth = room.side, sideScroll = false, main = alone,
        side = { scrolled() },
    ) else scrolled()
    if (options) OptionSheet(stringResource(R.string.g2_wheel_options), { options = false }) {
        WheelSwitch(R.string.g2_wheel_timer, if (canTime) R.string.g2_wheel_timer_sum else R.string.g2_wheel_timer_off, timing, canTime) { setTimed(it); haptics.click() }
        WheelSwitch(R.string.g2_wheel_cues, R.string.g2_wheel_cues_sum, cues, true) { setCues(it); haptics.click() }
    }
}

/**
 * One colour to match: [target] over [mine], touching. Tapping it picks its marker, [number].
 * A screen reader sees the tile as the marker's slider. With focus, Left and Right turn the
 * marker a degree, or ten with Shift. Once checked, [miss] is how far off it was.
 */
@Composable
private fun MatchTile(
    number: Int, target: Colour, mine: Colour, hue: Int, chosen: Boolean, miss: Int?, answerCue: String?,
    modifier: Modifier, onChoose: () -> Unit, onHue: (Int) -> Unit,
) {
    val open = miss == null
    val latest by rememberUpdatedState(hue)
    val turnTo by rememberUpdatedState(onHue)
    fun nudge(step: Int) = turnTo(Math.floorMod(latest + step, 360))
    val name = listOfNotNull(stringResource(R.string.g2_wheel_tile, number, Describe.plain(target)), answerCue).joinToString(". ")
    val state = listOfNotNull(
        stringResource(R.string.g2_wheel_hue, hue),
        if (answerCue != null) cueText(hue.toDouble()) else null,
        if (miss != null) stringResource(R.string.g2_wheel_off, miss) else null,
    ).joinToString(". ")
    val on = stringResource(R.string.g2_wheel_on)
    val back = stringResource(R.string.g2_wheel_back)
    val shape = SquircleShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .border(2.dp, if (chosen) LocalChromaColors.current.ink else Color.Transparent, shape)
            .onFocusChanged { if (it.isFocused && open) onChoose() }
            .onKeyEvent { e ->
                val dir = when (e.key) {
                    Key.DirectionRight -> 1
                    Key.DirectionLeft -> -1
                    else -> return@onKeyEvent false
                }
                if (open && e.type == KeyEventType.KeyDown) nudge(dir * (if (e.isShiftPressed) 10 else 1))
                open
            }
            .clickable(enabled = open, onClick = onChoose)
            .semantics {
                contentDescription = name
                stateDescription = state
                selected = chosen
                progressBarRangeInfo = ProgressBarRangeInfo(hue.toFloat(), 0f..359f, steps = 358)
                if (open) {
                    setProgress { turnTo(it.roundToInt().coerceIn(0, 359)); true }
                    // Bigger steps than the slider's one degree.
                    customActions = listOf(
                        CustomAccessibilityAction(on) { nudge(15); true },
                        CustomAccessibilityAction(back) { nudge(-15); true },
                    )
                }
            }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(48.dp).background(target.shown()))
        Box(Modifier.fillMaxWidth().height(48.dp).background(mine.shown()))
        // The tile says both of these. The second line is there before its number, so nothing moves when it comes.
        val ink = LocalChromaColors.current.ink
        Text("$number", Modifier.padding(top = 4.dp).clearAndSetSemantics {}, color = ink, style = MaterialTheme.typography.labelLarge)
        Text(if (miss != null) "$miss°" else "", Modifier.clearAndSetSemantics {}, color = ink, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun WheelSwitch(title: Int, summary: Int, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    // One switch, label and all: the row is what TalkBack and a tap both toggle.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 4.dp),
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
 * whichever way the language runs. It has the round's own lightness and chroma. Each marker is
 * a line across the ring with its number inside, and the answers are diamonds once [done]. With
 * [cues], the six shapes stand inside the ring at their own hues.
 *
 * A touch by a marker takes hold of it where it is, the [chosen] one first; anywhere else on the
 * ring brings the chosen one there. Screen readers and keyboards use the tiles.
 */
@Composable
private fun HueRing(
    round: WheelRound, markers: List<Int>, chosen: Int, cues: Boolean, done: Boolean,
    modifier: Modifier, onChoose: (Int) -> Unit, onMove: (Int, Int) -> Unit,
) {
    val cc = LocalChromaColors.current
    val choose by rememberUpdatedState(onChoose)
    val move by rememberUpdatedState(onMove)
    val now by rememberUpdatedState(markers)
    val first by rememberUpdatedState(chosen)
    // A sweep runs clockwise on screen while hues here run counter-clockwise, so the stops go backwards.
    val gamut = LocalGamut.current
    val vision = LocalVision.current
    val ring = remember(round, gamut, vision) { (0..36).map { round.at(360.0 - it * 10.0).toCompose(gamut, vision) } }
    val scheme = MaterialTheme.colorScheme
    val name = stringResource(R.string.g2_wheel_ring)
    // The tiles say the numbers, so these keep the size of their circles.
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(fontSize = with(LocalDensity.current) { 14.dp.toSp() })
    val numbers = remember(measurer, style, markers.size) { markers.indices.map { measurer.measure("${it + 1}", style) } }

    Canvas(
        modifier
            .semantics { contentDescription = name; role = Role.Image }
            .pointerInput(round, done) {
                if (done) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val r = min(size.width, size.height) / 2f
                    fun reach(p: Offset) = hypot(p.x - size.width / 2f, p.y - size.height / 2f)
                    // Screen angles turn clockwise (y runs down); the hues turn the other way.
                    fun hueAt(p: Offset) = normHue(-Math.toDegrees(atan2(p.y - size.height / 2f, p.x - size.width / 2f).toDouble()))
                    // The middle and the corners are left for scrolling.
                    if (reach(down.position) !in r * 0.4f..r + 12.dp.toPx()) return@awaitEachGesture
                    val touched = hueAt(down.position)
                    fun gap(i: Int) = hueGap(now[i].toDouble(), touched)
                    val close = Math.toDegrees((24.dp.toPx() / reach(down.position)).toDouble())
                    val held = if (gap(first) <= close) first else now.indices.filter { gap(it) <= close }.minByOrNull { gap(it) }
                    val i = held ?: first
                    // Held by its side, a marker keeps its distance from the finger and does not jump.
                    val beside = if (held != null) now[i] - touched else 0.0
                    fun follow(p: Offset) {
                        // Near the centre, a tiny movement would swing the marker right round.
                        if (reach(p) >= r * 0.16f) move(i, Math.floorMod((hueAt(p) + beside).roundToInt(), 360))
                    }
                    choose(i)
                    if (held == null) follow(down.position)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) break
                        if (p.positionChange() != Offset.Zero) { p.consume(); follow(p.position) }
                    }
                }
            },
    ) {
        val r = size.minDimension / 2
        val ringW = r * 0.22f
        val mid = r - ringW / 2
        fun spot(hue: Double, reach: Float): Offset {
            val a = Math.toRadians(-hue)
            return Offset(center.x + (cos(a) * reach).toFloat(), center.y + (sin(a) * reach).toFloat())
        }
        drawCircle(cc.surround, r, center)
        drawCircle(Brush.sweepGradient(ring, center), mid, center, style = Stroke(ringW))
        if (cues) for (s in HueShape.entries) hueShape(s, spot(s.ordinal * 60.0, r - ringW - 46.dp.toPx()), 9.dp.toPx(), cc.ink)
        // Light over dark, so each mark reads on any part of the ring.
        if (done) for (h in round.answers) {
            val p = spot(h, mid)
            drawPath(points(p, FloatArray(4) { 13.dp.toPx() }), Color.Black)
            drawPath(points(p, FloatArray(4) { 10.dp.toPx() }), Color.White)
        }
        // The chosen one last, so it is on top where two meet.
        for (i in markers.indices.sortedBy { it == chosen }) {
            val h = markers[i].toDouble()
            val strong = !done && i == chosen
            drawLine(Color.Black, spot(h, r - ringW), spot(h, r), 5.dp.toPx())
            drawLine(Color.White, spot(h, r - ringW), spot(h, r), 2.dp.toPx())
            val p = spot(h, r - ringW - 16.dp.toPx())
            drawCircle(scheme.outline, 14.dp.toPx(), p)
            drawCircle(if (strong) scheme.primary else scheme.surface, 13.dp.toPx(), p)
            val n = numbers[i]
            drawText(n, if (strong) scheme.onPrimary else scheme.onSurface, Offset(p.x - n.size.width / 2f, p.y - n.size.height / 2f))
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
