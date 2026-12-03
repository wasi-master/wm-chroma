// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/MoreGames.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.toRadians
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random
import com.wasimaster.wmchroma.ui.kit.Corners

/** A colour said by numbers, hue then lightness, so tiles and cards can be told apart and matched by ear. */
@Composable
private fun saidByNumbers(at: Int, c: Colour): String {
    val ok = c.oklch
    return stringResource(R.string.game_cell_said, at, (if (ok.c3.isNaN()) 0.0 else (ok.c3 % 360.0 + 360.0) % 360.0).roundToInt(), (ok.c1 * 100).roundToInt())
}

// ---- Mosaic ----

/** A mosaic round: a [cols] by [rows] blend between four corner colours, and which tiles stay put. */
class MosaicRound(val cols: Int, val rows: Int, val truth: List<Colour>, val fixed: Set<Int>, val start: List<Int>)

/**
 * Four corners far apart in OKLab and every tile a blend of them, so each has one right place.
 * Easy fixes the whole border, medium every other border tile, hard only the corners.
 */
fun makeMosaic(seed: Long, level: Int): MosaicRound {
    val r = Random(seed)
    val (cols, rows) = listOf(4 to 5, 5 to 7, 6 to 9)[level.coerceIn(0, 2)]
    val h = r.nextDouble(360.0)
    fun corner(dh: Double, l: Double) = Colour(Space.OKLCH, l, 0.1 + r.nextDouble(0.06), h + dh + r.nextDouble(-20.0, 20.0)).mapped().to(Space.OKLAB)
    val c00 = corner(0.0, 0.5 + r.nextDouble(0.15)); val c10 = corner(90.0, 0.75 + r.nextDouble(0.15))
    val c01 = corner(200.0, 0.35 + r.nextDouble(0.15)); val c11 = corner(290.0, 0.6 + r.nextDouble(0.15))
    val truth = (0 until rows * cols).map { i ->
        val x = (i % cols) / (cols - 1.0); val y = (i / cols) / (rows - 1.0)
        val top = Mix.lerp(c00, c10, x, Space.OKLAB); val bottom = Mix.lerp(c01, c11, x, Space.OKLAB)
        Mix.lerp(top, bottom, y, Space.OKLAB).mapped()
    }
    val corners = setOf(0, cols - 1, (rows - 1) * cols, rows * cols - 1)
    val border = (0 until rows * cols).filter { val x = it % cols; val y = it / cols; x == 0 || y == 0 || x == cols - 1 || y == rows - 1 }
    val fixed = when (level) {
        0 -> border.toSet()
        1 -> corners + border.filterIndexed { k, _ -> k % 2 == 0 }
        else -> corners
    }
    val free = (0 until rows * cols).filter { it !in fixed }
    val shuffled = free.shuffled(r)
    val start = MutableList(rows * cols) { it }
    free.forEachIndexed { k, at -> start[at] = shuffled[k] }
    return MosaicRound(cols, rows, truth, fixed, start)
}

/** A blend of four colours, its tiles shuffled: swap them back into a smooth sheet in as few moves as you can. */
@Composable
fun MosaicGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    val motion = LocalMotion.current
    var level by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(kotlin.random.Random.nextLong()) }
    val round = remember(seed, level) { makeMosaic(seed, level) }
    val order = remember(round) { mutableStateListOf<Int>().also { it.addAll(round.start) } }
    var picked by remember(round) { mutableStateOf<Int?>(null) }
    var moves by remember(round) { mutableIntStateOf(0) }
    val solved = order.withIndex().all { (i, v) -> i == v }
    // Kept as 1000 less the moves, so the store's "highest is best" means fewest moves.
    val (best, keep) = rememberBest("best_mosaic_$level")
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Levels(level) { level = it; seed = kotlin.random.Random.nextLong() }
        Text(stringResource(R.string.game_mosaic_help), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).fillMaxWidth().clip(SquircleShape(18.dp))) {
            for (y in 0 until round.rows) Row(Modifier.weight(1f).fillMaxWidth()) {
                for (x in 0 until round.cols) {
                    val at = y * round.cols + x
                    val fixed = at in round.fixed
                    val fill by animateColorAsState(round.truth[order[at]].shown(), motion.glide(), label = "tile")
                    val grow by animateFloatAsState(if (picked == at) 0.86f else 1f, motion.snap(), label = "pick")
                    val said = saidByNumbers(at + 1, round.truth[order[at]])
                    val fixedSaid = stringResource(R.string.game_fixed)
                    val label = stringResource(if (picked == null) R.string.game_pick else R.string.game_swap)
                    Box(
                        Modifier.weight(1f).fillMaxHeight().graphicsLayer { scaleX = grow; scaleY = grow }.background(fill)
                            .clickable(enabled = !fixed && !solved, role = Role.Button, onClickLabel = label) {
                                val p = picked
                                if (p == null) { picked = at; haptics.tick() }
                                else if (p == at) picked = null
                                else {
                                    val t = order[p]; order[p] = order[at]; order[at] = t
                                    picked = null; moves++; haptics.click()
                                    if (order.withIndex().all { (i, v) -> i == v }) { haptics.confirm(); keep(1000 - moves) }
                                }
                            }
                            .semantics {
                                contentDescription = said
                                selected = picked == at
                                if (fixed) stateDescription = fixedSaid
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (fixed) Box(Modifier.size(6.dp).clip(SquircleShape(3.dp)).background(contentOn(fill).copy(alpha = 0.6f)))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (solved) R.string.game_mosaic_done else R.string.game_moves, moves), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium, color = if (solved) cc.pass else MaterialTheme.colorScheme.onSurface)
                if (best > 0) Text(stringResource(R.string.game_fewest, 1000 - best), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { seed = kotlin.random.Random.nextLong(); haptics.click() }, shape = Corners.pill) { Text(stringResource(if (solved) R.string.game_next else R.string.game_new)) }
        }
    }
}

// ---- Pairs ----

/** A board of face-down cards, each colour on two of them; harder boards use colours closer together. */
fun makePairs(seed: Long, level: Int): Pair<Int, List<Colour>> {
    val r = Random(seed)
    val (cols, rows) = listOf(4 to 4, 4 to 5, 5 to 6)[level.coerceIn(0, 2)]
    val n = cols * rows / 2
    // Easy spreads the hues round the wheel; hard keeps them to a third of it and a band of lightness.
    val span = listOf(360.0, 200.0, 120.0)[level.coerceIn(0, 2)]
    val h0 = r.nextDouble(360.0)
    val colours = ArrayList<Colour>()
    var tries = 0
    val gap = listOf(14.0, 9.0, 6.0)[level.coerceIn(0, 2)]
    while (colours.size < n && tries < 4000) {
        tries++
        val c = Colour(Space.OKLCH, 0.45 + r.nextDouble(0.4), 0.06 + r.nextDouble(0.13), h0 + r.nextDouble(span)).mapped()
        if (colours.all { Difference.de2000(it, c) >= gap * (if (tries > 2000) 0.6 else 1.0) }) colours += c
    }
    return cols to (colours + colours).shuffled(r)
}

/** Turn two cards at a time to find the pairs; the fewer turns, the better. */
@Composable
fun PairsGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var level by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(kotlin.random.Random.nextLong()) }
    val (cols, cards) = remember(seed, level) { makePairs(seed, level) }
    val found = remember(seed, level) { mutableStateListOf<Int>() }
    val up = remember(seed, level) { mutableStateListOf<Int>() }
    var turns by remember(seed, level) { mutableIntStateOf(0) }
    val (best, keep) = rememberBest("best_pairs_$level")
    val done = found.size == cards.size
    // Two cards that do not match turn back after a moment, longer where the phone's accessibility settings ask for more.
    val turnBack = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(750L, containsText = true)?.coerceAtMost(30_000L) ?: 750L
    LaunchedEffect(up.toList()) {
        if (up.size == 2) {
            val (a, b) = up
            if (cards[a] == cards[b]) { found += a; found += b; up.clear(); haptics.confirm(); if (found.size == cards.size) keep(1000 - turns) }
            else { delay(turnBack); up.clear(); haptics.tick() }
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Levels(level) { level = it; seed = kotlin.random.Random.nextLong() }
        Text(stringResource(R.string.game_pairs_help), Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val rows = cards.size / cols
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (y in 0 until rows) Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (x in 0 until cols) {
                    val i = y * cols + x
                    val faceUp = i in up || i in found
                    val turn by animateFloatAsState(if (faceUp) 180f else 0f, LocalMotion.current.snap(), label = "card")
                    val showFace = turn > 90f
                    val said = if (faceUp) saidByNumbers(i + 1, cards[i]) else stringResource(R.string.game_card_down, i + 1)
                    val matched = stringResource(R.string.game_card_matched)
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .graphicsLayer { rotationY = turn; cameraDistance = 12f * density }
                            .clip(SquircleShape(12.dp))
                            .background(if (showFace) cards[i].shown() else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .then(if (i in found) Modifier.border(2.dp, cc.pass.copy(alpha = 0.7f), SquircleShape(12.dp)) else Modifier)
                            .clickable(enabled = !faceUp && up.size < 2, role = Role.Button) { up += i; haptics.click(); if (up.size == 2) turns++ }
                            .semantics {
                                contentDescription = said
                                if (i in found) stateDescription = matched
                                // A turned card says its colour as it turns.
                                if (i in up) liveRegion = LiveRegionMode.Polite
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!showFace) Text("?", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (done) R.string.game_pairs_done else R.string.game_turns, turns), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium, color = if (done) cc.pass else MaterialTheme.colorScheme.onSurface)
                if (best > 0) Text(stringResource(R.string.game_fewest_turns, 1000 - best), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { seed = kotlin.random.Random.nextLong(); haptics.click() }, shape = Corners.pill) { Text(stringResource(if (done) R.string.game_next else R.string.game_new)) }
        }
    }
}

// ---- Colour rush ----

/** The questions a rush asks of two colours. */
enum class RushAsk(val prompt: Int) { LIGHTER(R.string.rush_lighter), DARKER(R.string.rush_darker), BOLDER(R.string.rush_bolder), DULLER(R.string.rush_duller), WARMER(R.string.rush_warmer), COOLER(R.string.rush_cooler) }

/** How warm a colour looks: its colourfulness towards orange, against towards blue. */
private fun warmth(c: Colour): Double { val o = c.oklch; val h = o.c3.takeUnless { it.isNaN() } ?: return 0.0; return o.c2 * cos(toRadians(h - 50.0)) }

class RushRound(val ask: RushAsk, val pair: List<Colour>, val right: Int)

/** A question and two colours to answer it with; the difference shrinks as [score] climbs. */
fun makeRush(seed: Long, score: Int): RushRound {
    val r = Random(seed)
    val ask = RushAsk.entries[r.nextInt(RushAsk.entries.size)]
    val hard = 0.88.pow(score)
    val l = 0.4 + r.nextDouble(0.35); val c = 0.06 + r.nextDouble(0.1); val h = r.nextDouble(360.0)
    val a = Colour(Space.OKLCH, l, c, h)
    val b = when (ask) {
        RushAsk.LIGHTER, RushAsk.DARKER -> Colour(Space.OKLCH, l + (0.03 + 0.14 * hard) * (if (r.nextBoolean()) 1 else -1), c, h + r.nextDouble(-40.0, 40.0))
        RushAsk.BOLDER, RushAsk.DULLER -> Colour(Space.OKLCH, l, (c + (0.025 + 0.09 * hard) * (if (c < 0.1) 1 else -1)).coerceAtLeast(0.0), h)
        RushAsk.WARMER, RushAsk.COOLER -> Colour(Space.OKLCH, l, c, h + (25 + 110 * hard) * (if (r.nextBoolean()) 1 else -1))
    }
    val pair = listOf(a.mapped(), b.mapped()).shuffled(r)
    val key: (Colour) -> Double = when (ask) {
        RushAsk.LIGHTER -> { x -> x.oklch.c1 }; RushAsk.DARKER -> { x -> -x.oklch.c1 }
        RushAsk.BOLDER -> { x -> x.oklch.c2 }; RushAsk.DULLER -> { x -> -x.oklch.c2 }
        RushAsk.WARMER -> ::warmth; RushAsk.COOLER -> { x -> -warmth(x) }
    }
    return RushRound(ask, pair, if (key(pair[0]) >= key(pair[1])) 0 else 1)
}

/** Thirty seconds of quick questions: lighter, darker, bolder, duller, warmer, cooler. A wrong tap costs three seconds. */
@Composable
fun RushGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var running by rememberSaveable { mutableStateOf(false) }
    var over by rememberSaveable { mutableStateOf(false) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    // Thirty seconds, or longer where the phone's accessibility settings ask for more (ten minutes at most).
    val total = ((LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(30_000L, containsText = true, containsControls = true) ?: 30_000L)
        .coerceIn(30_000L, 600_000L) / 100).toInt()
    var left by rememberSaveable { mutableIntStateOf(total) } // tenths of a second
    var seed by rememberSaveable { mutableLongStateOf(kotlin.random.Random.nextLong()) }
    var flash by remember { mutableStateOf<Boolean?>(null) }
    val (best, keep) = rememberBest("best_rush")
    val round = remember(seed, score) { makeRush(seed, score) }
    LaunchedEffect(running) {
        while (running && left > 0) { delay(100); left-- }
        if (running) { running = false; over = true; keep(score); haptics.confirm() }
    }
    LaunchedEffect(flash) { if (flash != null) { delay(220); flash = null } }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.game_rush_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinearProgressIndicator({ left / total.toFloat() }, Modifier.fillMaxWidth().padding(vertical = 10.dp).height(6.dp).clip(SquircleShape(3.dp)))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.game_rush_score, score), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.game_best, best), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val border = when (flash) { true -> cc.pass; false -> cc.fail; null -> Color.Transparent }
        Text(
            if (running) stringResource(round.ask.prompt) else if (over) stringResource(R.string.game_rush_over, score) else stringResource(R.string.game_rush_ready),
            Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        )
        VisualOnlyNote()
        val sides = listOf(stringResource(R.string.game_rush_left), stringResource(R.string.game_rush_right))
        Row(Modifier.weight(1f).fillMaxWidth().border(3.dp, border, SquircleShape(28.dp)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0..1) Box(
                Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(24.dp))
                    .background(if (running) round.pair[i].shown() else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = running, role = Role.Button) {
                        if (i == round.right) { score++; flash = true; haptics.tick() }
                        else { left = (left - 30).coerceAtLeast(0); flash = false; haptics.reject() }
                        seed = kotlin.random.Random.nextLong()
                    }
                    .semantics { contentDescription = sides[i] },
            )
        }
        if (!running) Button(onClick = { score = 0; left = total; over = false; seed = kotlin.random.Random.nextLong(); running = true; haptics.click() }, Modifier.fillMaxWidth().padding(top = 12.dp), shape = Corners.pill) {
            Text(stringResource(if (over) R.string.game_again_play else R.string.game_start))
        }
    }
}

// ---- Readable? ----

/** Text on a ground, and whether it passes WCAG AA for body text (4.5:1). */
class ReadRound(val text: Colour, val ground: Colour, val ratio: Double)

/** A pair near the 4.5:1 line: harder rounds sit closer to it. */
fun makeRead(seed: Long, streak: Int): ReadRound {
    val r = Random(seed)
    val ground = Colour(Space.OKLCH, r.nextDouble(0.15, 0.97), r.nextDouble(0.02, 0.16), r.nextDouble(360.0)).mapped()
    // Aim for a ratio a little either side of 4.5, closer as the streak grows.
    val spread = (2.5 * 0.85.pow(streak)).coerceAtLeast(0.35)
    val aim = (4.5 + (if (r.nextBoolean()) 1 else -1) * r.nextDouble(0.15, 1.0) * spread).coerceIn(1.3, 15.0)
    val gl = ground.oklch.c1
    val dir = if (gl > 0.6) -1.0 else 1.0
    val h = r.nextDouble(360.0); val c = r.nextDouble(0.0, 0.15)
    var lo = gl; var hi = if (dir > 0) 1.0 else 0.0
    var text = Colour(Space.OKLCH, hi, c, h).mapped()
    repeat(30) {
        val mid = (lo + hi) / 2
        val t = Colour(Space.OKLCH, mid, c, h).mapped()
        if (Contrast.wcag(t, ground) < aim) lo = mid else { hi = mid; text = t }
    }
    return ReadRound(text, ground, Contrast.wcag(text, ground))
}

/** Text on a colour: readable enough for body text, or not? Judge by eye, then see the ratio. */
@Composable
fun ReadableGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var seed by rememberSaveable { mutableLongStateOf(kotlin.random.Random.nextLong()) }
    var streak by rememberSaveable { mutableIntStateOf(0) }
    var said by remember(seed) { mutableStateOf<Boolean?>(null) }
    val (best, keep) = rememberBest("best_readable")
    val round = remember(seed) { makeRead(seed, streak) }
    val passes = round.ratio >= 4.5
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.game_read_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        VisualOnlyNote()
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp).clip(SquircleShape(24.dp)).background(round.ground.shown()).padding(20.dp)) {
            Column {
                Text(stringResource(R.string.game_read_sample_title), color = round.text.shown(), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.game_read_sample), Modifier.padding(top = 8.dp), color = round.text.shown(), style = MaterialTheme.typography.bodyMedium)
            }
            if (said != null) Text(
                // The line under the buttons says the ratio with the result.
                Contrast.wcagText(round.ratio), Modifier.align(Alignment.BottomEnd).clearAndSetSemantics {}.clip(SquircleShape(10.dp)).background(if (passes) cc.pass else cc.fail).padding(horizontal = 10.dp, vertical = 4.dp),
                color = contentOn(if (passes) cc.pass else cc.fail), style = MaterialTheme.typography.labelLarge,
            )
        }
        if (said == null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fun answer(yes: Boolean) { said = yes; if (yes == passes) { haptics.confirm(); streak++; keep(streak) } else { haptics.reject(); streak = 0 } }
            Button(onClick = { answer(true) }, Modifier.weight(1f), shape = Corners.pill) { Text(stringResource(R.string.game_read_yes)) }
            OutlinedButton(onClick = { answer(false) }, Modifier.weight(1f), shape = Corners.pill) { Text(stringResource(R.string.game_read_no)) }
        } else Text(
            stringResource(if (said == passes) R.string.game_read_right else R.string.game_read_wrong, Contrast.wcagText(round.ratio)),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium, color = if (said == passes) cc.pass else cc.fail,
        )
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.guess_streak, streak, best), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Button(enabled = said != null, onClick = { seed = kotlin.random.Random.nextLong(); haptics.click() }, shape = Corners.pill) { Text(stringResource(R.string.game_next)) }
        }
    }
}
