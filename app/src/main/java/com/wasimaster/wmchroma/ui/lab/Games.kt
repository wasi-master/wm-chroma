package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.pickers.ChannelSlider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** How close a guess came, from 0 to 100: 100 at no visible difference, 0 at ΔE 2000 of 25 or more. */
fun closeness(target: Colour, guess: Colour): Int = (100 - Difference.de2000(target, guess) * 4).roundToInt().coerceIn(0, 100)

/** One "odd one out" round: a [size] by [size] grid of [base], one cell of which, [index], is [odd]. */
class OddRound(val size: Int, val base: Colour, val odd: Colour, val index: Int)

/**
 * A round for [level] (0 and up): the grid grows from 3 by 3 to 7 by 7, and the odd colour moves
 * from about ΔE 2000 14 away down to about 1.2, where only a careful eye can see it.
 */
fun makeOdd(seed: Long, level: Int): OddRound {
    val r = Random(seed)
    val size = (3 + level / 3).coerceAtMost(7)
    val want = (14.0 * 0.85.pow(level)).coerceAtLeast(1.2)
    val base = Colour(Space.OKLCH, 0.45 + r.nextDouble(0.4), 0.05 + r.nextDouble(0.12), r.nextDouble(360.0)).mapped()
    val lab = base.to(Space.OKLAB)
    // A random direction in OKLab, then the distance along it that gives the wanted difference.
    var dx = r.nextDouble(-1.0, 1.0); var dy = r.nextDouble(-1.0, 1.0); var dz = r.nextDouble(-1.0, 1.0)
    val n = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6); dx /= n; dy /= n; dz /= n
    fun at(t: Double) = Colour(Space.OKLAB, (lab.c1 + dx * t).coerceIn(0.05, 0.98), lab.c2 + dy * t, lab.c3 + dz * t).mapped()
    var lo = 0.0; var hi = 0.4
    repeat(30) { val mid = (lo + hi) / 2; if (Difference.de2000(base, at(mid)) < want) lo = mid else hi = mid }
    return OddRound(size, base, at(hi), r.nextInt(size * size))
}

/** Keeps and reads a game's best score in the store's session table. */
@Composable
private fun rememberBest(key: String): Pair<Int, (Int) -> Unit> {
    val host = LocalHost.current
    var best by remember(key) { mutableIntStateOf(0) }
    LaunchedEffect(key) { best = withContext(Dispatchers.IO) { host.store.sessionGet(key)?.toIntOrNull() ?: 0 } }
    return best to { v: Int -> if (v > best) { best = v; host.write { host.store.sessionPut(key, v.toString()) } } }
}

/** Find the cell that is not quite the same. Each find makes the next grid bigger and closer. */
@Composable
fun OddOneOutGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var over by rememberSaveable { mutableStateOf(false) }
    val round = remember(seed, level) { makeOdd(seed + level, level) }
    val (best, keep) = rememberBest("best_odd")
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.game_odd_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(stringResource(R.string.game_level, level + 1), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.game_best, best), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.fillMaxWidth().aspectRatio(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (y in 0 until round.size) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (x in 0 until round.size) {
                    val i = y * round.size + x
                    val isOdd = i == round.index
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(10.dp)).background((if (isOdd) round.odd else round.base).shown())
                            .then(if (over && isOdd) Modifier.border(3.dp, cc.fail, SquircleShape(10.dp)) else Modifier)
                            .clickable(enabled = !over) {
                                if (isOdd) { haptics.confirm(); level++; keep(level) } else { haptics.reject(); over = true }
                            }
                            .semantics { contentDescription = "Cell ${i + 1}" },
                    )
                }
            }
        }
        if (over) {
            Text(stringResource(R.string.game_odd_over, level), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.game_odd_gap, "%.1f".format(java.util.Locale.ROOT, Difference.de2000(round.base, round.odd))), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { seed = System.nanoTime(); level = 0; over = false; haptics.click() }, Modifier.padding(top = 8.dp)) { Text(stringResource(R.string.game_again_play)) }
        }
    }
}

/** A colour, and three sliders for its red, green and blue without a preview: then the reveal. */
@Composable
fun RgbGuessGame() {
    val haptics = rememberHaptics()
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    val target = remember(seed) { Random(seed).let { r -> Colour.srgb(r.nextInt(256) / 255.0, r.nextInt(256) / 255.0, r.nextInt(256) / 255.0) } }
    var rr by rememberSaveable(seed) { mutableIntStateOf(128) }
    var gg by rememberSaveable(seed) { mutableIntStateOf(128) }
    var bb by rememberSaveable(seed) { mutableIntStateOf(128) }
    var shown by rememberSaveable(seed) { mutableStateOf(false) }
    val (best, keep) = rememberBest("best_rgb")
    val guess = Colour.srgb(rr / 255.0, gg / 255.0, bb / 255.0)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.game_rgb_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(160.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(22.dp)).background(target.shown()).semantics { contentDescription = "Colour to guess" })
            if (shown) Box(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(22.dp)).background(guess.shown()), contentAlignment = Alignment.BottomStart) {
                Text(stringResource(R.string.game_yours), Modifier.padding(12.dp), color = contentOn(guess.shown()), style = MaterialTheme.typography.labelLarge)
            }
        }
        val t = Formats.Hex.write(target).removePrefix("#")
        val truth = listOf(t.substring(0, 2), t.substring(2, 4), t.substring(4, 6)).map { it.toInt(16) }
        for ((i, pair) in listOf(R.string.game_red to rr, R.string.game_green to gg, R.string.game_blue to bb).withIndex()) {
            val (label, v) = pair
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(label), Modifier.width(56.dp), style = MaterialTheme.typography.labelLarge)
                Slider(v.toFloat(), { x -> val n = x.roundToInt(); if (n != v) { if (n % 16 == 0) haptics.tick(); when (i) { 0 -> rr = n; 1 -> gg = n; else -> bb = n } } }, Modifier.weight(1f), enabled = !shown, valueRange = 0f..255f)
                Text("$v", Modifier.width(48.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
            }
            if (shown) ChannelAnswer(i, v, truth[i], Modifier.padding(start = 56.dp, end = 48.dp, bottom = 8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (shown) {
                    val s = closeness(target, guess)
                    Text(stringResource(R.string.game_score, s), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.game_answer, Formats.Hex.write(target)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else Text(stringResource(R.string.game_best, best), style = MaterialTheme.typography.titleMedium)
            }
            if (!shown) Button(onClick = { shown = true; val s = closeness(target, guess); keep(s); if (s >= 80) haptics.confirm() else haptics.reject() }) { Text(stringResource(R.string.game_reveal)) }
            else OutlinedButton(onClick = { seed = System.nanoTime(); haptics.click() }) { Text(stringResource(R.string.game_next)) }
        }
    }
}

/** A colour shown for three seconds, then made again from memory with hue, saturation and value. */
@Composable
fun MemoryGame() {
    val haptics = rememberHaptics()
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    val target = remember(seed) { Random(seed).let { r -> Colour(Space.OKLCH, 0.4 + r.nextDouble(0.45), 0.06 + r.nextDouble(0.12), r.nextDouble(360.0)).mapped() } }
    var phase by rememberSaveable(seed) { mutableIntStateOf(0) } // 0 look, 1 make, 2 result
    var left by remember(seed) { mutableIntStateOf(3) }
    var mine by remember(seed) { mutableStateOf(Colour(Space.HSV, Random(seed + 1).nextDouble(360.0), 0.5, 0.6)) }
    val (best, keep) = rememberBest("best_memory")
    LaunchedEffect(seed) { phase = 0; left = 3; while (left > 0) { delay(1000); left-- }; phase = 1; haptics.tick() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(if (phase == 0) R.string.game_memory_look else R.string.game_memory_make), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(180.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val fill by animateColorAsState(if (phase == 0 || phase == 2) target.shown() else MaterialTheme.colorScheme.surfaceVariant, LocalMotion.current.glide(), label = "memory")
            Box(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(22.dp)).background(fill), contentAlignment = Alignment.Center) {
                if (phase == 0) Text("$left", style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold), color = contentOn(target.shown()))
                if (phase == 1) Text("?", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (phase >= 1) Box(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(22.dp)).background(mine.shown()), contentAlignment = Alignment.BottomStart) {
                Text(stringResource(R.string.game_yours), Modifier.padding(12.dp), color = contentOn(mine.shown()), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (phase >= 1) {
            for ((i, label) in listOf("H", "S", "V").withIndex()) ChannelSlider(
                mine, i, label, if (i == 0) "${mine.c1.roundToInt()}°" else "${(mine[i] * 100).roundToInt()}%",
                trackColour = if (i == 0) mine.with(1, 1.0).with(2, 1.0) else mine,
                scale = if (i == 0) 1.0 else 100.0,
                onChange = { if (phase == 1) mine = it }, onCommit = { if (phase == 1) mine = it },
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (phase == 2) Text(stringResource(R.string.game_score, closeness(target, mine)), style = MaterialTheme.typography.titleMedium)
                else Text(stringResource(R.string.game_best, best), style = MaterialTheme.typography.titleMedium)
            }
            when (phase) {
                1 -> Button(onClick = { phase = 2; val s = closeness(target, mine); keep(s); if (s >= 80) haptics.confirm() else haptics.reject() }) { Text(stringResource(R.string.game_reveal)) }
                2 -> OutlinedButton(onClick = { seed = System.nanoTime(); haptics.click() }) { Text(stringResource(R.string.game_next)) }
                else -> {}
            }
        }
    }
}

/** One "name it" round: a colour, its name, and three names of clearly different colours. */
class NameRound(val colour: Colour, val options: List<String>, val right: Int)

fun makeNameRound(seed: Long, names: Names): NameRound? {
    val r = Random(seed)
    fun any() = Colour(Space.OKLCH, 0.3 + r.nextDouble(0.6), 0.04 + r.nextDouble(0.15), r.nextDouble(360.0)).mapped()
    val colour = any()
    val answer = names.nearest(colour).firstOrNull() ?: return null
    val out = mutableListOf(answer.name)
    var tries = 0
    while (out.size < 4 && tries++ < 200) {
        val other = any()
        if (Difference.de2000(colour, other) < 18) continue
        val n = names.nearest(other).firstOrNull()?.name ?: continue
        if (n !in out) out += n
    }
    if (out.size < 4) return null
    val shuffled = out.shuffled(r)
    return NameRound(answer.colour, shuffled, shuffled.indexOf(answer.name))
}

/** Which of four names belongs to the colour shown? Right answers build a streak. */
@Composable
fun NameItGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    val names = rememberNames()
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    var chosen by remember(seed) { mutableStateOf<Int?>(null) }
    var streak by rememberSaveable { mutableIntStateOf(0) }
    val (best, keep) = rememberBest("best_name")
    val round = remember(seed, names) { names?.let { makeNameRound(seed, it) } }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (round == null) { Text(stringResource(R.string.game_name_off), style = MaterialTheme.typography.bodyLarge); return@Column }
        Text(stringResource(R.string.game_name_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp).clip(SquircleShape(28.dp)).background(round.colour.shown()))
        round.options.forEachIndexed { i, name ->
            val done = chosen != null
            val border = when {
                done && i == round.right -> cc.pass
                done && i == chosen -> cc.fail
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            OutlinedButton(
                onClick = {
                    if (done) return@OutlinedButton
                    chosen = i
                    if (i == round.right) { haptics.confirm(); streak++; keep(streak) } else { haptics.reject(); streak = 0 }
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                border = androidx.compose.foundation.BorderStroke(if (done && (i == round.right || i == chosen)) 2.dp else 1.dp, border),
            ) { Text(name, maxLines = 1) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.guess_streak, streak, best), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Button(enabled = chosen != null, onClick = { seed = System.nanoTime(); haptics.click() }) { Text(stringResource(R.string.game_next)) }
        }
    }
}


/**
 * After the reveal, one channel as a bar from 0 to 255 in its own colour, with a ring where the
 * guess was and a filled dot where the answer is, and both numbers by them.
 */
@Composable
private fun ChannelAnswer(channel: Int, yours: Int, truth: Int, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val end = when (channel) { 0 -> Color.Red; 1 -> Color.Green; else -> Color.Blue }
    val off = yours - truth
    Column(modifier.fillMaxWidth()) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(22.dp).semantics { contentDescription = "Yours $yours, answer $truth" }) {
            val y = size.height / 2
            val r = 7.dp.toPx()
            val w = size.width - 2 * r
            drawRoundRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Black, end), r, size.width - r), androidx.compose.ui.geometry.Offset(r, y - 3.dp.toPx()), androidx.compose.ui.geometry.Size(w, 6.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            val xa = r + truth / 255f * w; val xy = r + yours / 255f * w
            if (kotlin.math.abs(xa - xy) > 1f) drawLine(ink.copy(alpha = 0.5f), androidx.compose.ui.geometry.Offset(xy, y), androidx.compose.ui.geometry.Offset(xa, y), 2.dp.toPx())
            drawCircle(Color.White, r, androidx.compose.ui.geometry.Offset(xa, y)); drawCircle(Color.Black, r - 2.dp.toPx(), androidx.compose.ui.geometry.Offset(xa, y))
            drawCircle(ink, r, androidx.compose.ui.geometry.Offset(xy, y), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
        Text(
            stringResource(R.string.game_rgb_off, yours, truth, if (off > 0) "+$off" else "$off"),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Which of two colours is lighter? Pairs that differ in hue and chroma as well as lightness are the hard ones. */
@Composable
fun LighterGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    var streak by rememberSaveable { mutableIntStateOf(0) }
    var chosen by remember(seed) { mutableStateOf<Int?>(null) }
    val (best, keep) = rememberBest("best_lighter")
    val pair = remember(seed) {
        val r = Random(seed)
        // The gap in lightness narrows as the streak grows.
        val gap = (0.12 * 0.85.pow(streak)).coerceAtLeast(0.015)
        val l = 0.35 + r.nextDouble(0.4)
        val a = Colour(Space.OKLCH, l, 0.04 + r.nextDouble(0.14), r.nextDouble(360.0)).mapped()
        val b = Colour(Space.OKLCH, l + gap * (if (r.nextBoolean()) 1 else -1), 0.04 + r.nextDouble(0.14), r.nextDouble(360.0)).mapped()
        listOf(a, b)
    }
    val right = if (pair[0].oklch.c1 >= pair[1].oklch.c1) 0 else 1
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.game_lighter_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0..1) Box(
                Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(24.dp)).background(pair[i].shown())
                    .then(if (chosen != null && i == right) Modifier.border(4.dp, cc.pass, SquircleShape(24.dp)) else if (chosen == i) Modifier.border(4.dp, cc.fail, SquircleShape(24.dp)) else Modifier)
                    .clickable(enabled = chosen == null) { chosen = i; if (i == right) { haptics.confirm(); streak++; keep(streak) } else { haptics.reject(); streak = 0 } }
                    .semantics { contentDescription = if (i == 0) "Left colour" else "Right colour" },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.guess_streak, streak, best), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Button(enabled = chosen != null, onClick = { seed = System.nanoTime(); haptics.click() }) { Text(stringResource(R.string.game_next)) }
        }
    }
}

/** Which of four colours sits opposite this one on the colour wheel? */
@Composable
fun ComplementGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    var streak by rememberSaveable { mutableIntStateOf(0) }
    var chosen by remember(seed) { mutableStateOf<Int?>(null) }
    val (best, keep) = rememberBest("best_complement")
    val round = remember(seed) {
        val r = Random(seed)
        val l = 0.55 + r.nextDouble(0.2); val c = 0.12 + r.nextDouble(0.04); val h = r.nextDouble(360.0)
        val target = Colour(Space.OKLCH, l, c, h).mapped()
        val offsets = listOf(180.0, 120.0, 240.0, 60.0 + r.nextDouble(-15.0, 15.0)).shuffled(r)
        Triple(target, offsets.map { Colour(Space.OKLCH, l, c, h + it).mapped() }, offsets.indexOf(180.0))
    }
    val (target, options, right) = round
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.game_complement_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp).clip(SquircleShape(24.dp)).background(target.shown()))
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, o ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(18.dp)).background(o.shown())
                        .then(if (chosen != null && i == right) Modifier.border(4.dp, cc.pass, SquircleShape(18.dp)) else if (chosen == i) Modifier.border(4.dp, cc.fail, SquircleShape(18.dp)) else Modifier)
                        .clickable(enabled = chosen == null) { chosen = i; if (i == right) { haptics.confirm(); streak++; keep(streak) } else { haptics.reject(); streak = 0 } }
                        .semantics { contentDescription = "Option ${i + 1}" },
                )
            }
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.guess_streak, streak, best), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Button(enabled = chosen != null, onClick = { seed = System.nanoTime(); haptics.click() }) { Text(stringResource(R.string.game_next)) }
        }
    }
}

/** Two paints, mixed half and half: which of four colours do they make? */
@Composable
fun MixGuessGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }
    var streak by rememberSaveable { mutableIntStateOf(0) }
    var chosen by remember(seed) { mutableStateOf<Int?>(null) }
    val (best, keep) = rememberBest("best_mixguess")
    val round = remember(seed) {
        val r = Random(seed)
        fun paint() = Colour(Space.OKLCH, 0.45 + r.nextDouble(0.4), 0.08 + r.nextDouble(0.1), r.nextDouble(360.0)).mapped()
        val a = paint(); val b = paint()
        val mix = com.wasimaster.wmchroma.engine.mix.Mix.paint(listOf(a to 1.0, b to 1.0))
        // Wrong answers: the same two mixed as light, and two mixes leaning to one side.
        val light = com.wasimaster.wmchroma.engine.mix.Mix.lerp(a, b, 0.5, Space.SRGB)
        val leanA = com.wasimaster.wmchroma.engine.mix.Mix.paint(listOf(a to 3.0, b to 1.0))
        val leanB = com.wasimaster.wmchroma.engine.mix.Mix.paint(listOf(a to 1.0, b to 3.0))
        val opts = listOf(mix, light, leanA, leanB).shuffled(r)
        Triple(a to b, opts, opts.indexOf(mix))
    }
    val (paints, options, right) = round
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.game_mixguess_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(24.dp)).background(paints.first.shown()))
            Text("+", style = MaterialTheme.typography.headlineMedium)
            Box(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(24.dp)).background(paints.second.shown()))
        }
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, o ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(18.dp)).background(o.shown())
                        .then(if (chosen != null && i == right) Modifier.border(4.dp, cc.pass, SquircleShape(18.dp)) else if (chosen == i) Modifier.border(4.dp, cc.fail, SquircleShape(18.dp)) else Modifier)
                        .clickable(enabled = chosen == null) { chosen = i; if (i == right) { haptics.confirm(); streak++; keep(streak) } else { haptics.reject(); streak = 0 } }
                        .semantics { contentDescription = "Option ${i + 1}" },
                )
            }
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.guess_streak, streak, best), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Button(enabled = chosen != null, onClick = { seed = System.nanoTime(); haptics.click() }) { Text(stringResource(R.string.game_next)) }
        }
    }
}
