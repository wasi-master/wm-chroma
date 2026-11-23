package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.random.Random

/** One round: the colours in their true order, and the order shown. */
class Round(val truth: List<Colour>, val shown: List<Int>)

/** A row of [n] colours from one end to the other in OKLCH; the ends stay put, the middle is shuffled. */
fun makeRound(seed: Long, n: Int, spread: Double): Round {
    val r = Random(seed)
    val h1 = r.nextDouble(360.0)
    val l1 = 0.45 + r.nextDouble(0.35); val l2 = 0.45 + r.nextDouble(0.35)
    val a = Colour(Space.OKLCH, l1, 0.10 + r.nextDouble(0.05), h1).mapped()
    val b = Colour(Space.OKLCH, l2, 0.10 + r.nextDouble(0.05), h1 + spread).mapped()
    val truth = (0 until n).map { Mix.lerp(a, b, it / (n - 1.0), Space.OKLCH) }
    val middle = (1 until n - 1).shuffled(r)
    return Round(truth, listOf(0) + middle + listOf(n - 1))
}

/**
 * How well [order] matches the truth, from 0 to 100: the smoothness of the steps the person
 * made, by ΔE 2000, against the smoothest possible.
 */
fun score(round: Round, order: List<Int>): Int {
    fun path(o: List<Int>) = o.zipWithNext { x, y -> Difference.de2000(round.truth[x], round.truth[y]) }.sum()
    val best = path(round.truth.indices.toList())
    val made = path(order)
    return ((best / made) * 100).toInt().coerceIn(0, 100)
}

/**
 * Hue order: the ends are fixed, the colours between are shuffled. Tap two to swap them until
 * the row runs smoothly from one end to the other, then check. Harder levels mean more,
 * closer colours.
 */
@Composable
fun GameScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var level by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    val n = listOf(6, 9, 12)[level]
    val spread = listOf(120.0, 70.0, 40.0)[level]
    val round = remember(seed, level) { makeRound(seed, n, spread) }
    val order = remember(round) { mutableStateListOf<Int>().also { it.addAll(round.shown) } }
    var picked by remember(round) { mutableStateOf<Int?>(null) }
    var result by remember(round) { mutableStateOf<Int?>(null) }
    var best by remember { mutableIntStateOf(0) }
    LaunchedEffect(level) {
        best = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { host.store.sessionGet("game_best_$level")?.toIntOrNull() ?: 0 }
    }
    ToolScaffold(stringResource(R.string.tool_game), onBack) {
        Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((i, label) in listOf(R.string.game_easy, R.string.game_medium, R.string.game_hard).withIndex()) {
                    FilterChip(level == i, { level = i; seed = System.currentTimeMillis() }, label = { Text(stringResource(label)) })
                }
            }
            Text(stringResource(R.string.game_help), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(SquircleShape(20.dp))) {
                order.forEachIndexed { pos, idx ->
                    val fixed = pos == 0 || pos == order.lastIndex
                    val isPicked = picked == pos
                    val fill by animateColorAsState(round.truth[idx].shown(), LocalMotion.current.glide(), label = "cell")
                    val grow by animateFloatAsState(if (isPicked) 0.94f else 1f, LocalMotion.current.snap(), label = "pick")
                    val wrong = result != null && idx != pos
                    Box(
                        Modifier.weight(1f).fillMaxWidth().scale(grow).background(fill)
                            .then(if (isPicked) Modifier.border(3.dp, Color.White) else Modifier)
                            .clickable(enabled = !fixed && result == null) {
                                val p = picked
                                if (p == null) { picked = pos; haptics.tick() } else {
                                    val t = order[p]; order[p] = order[pos]; order[pos] = t
                                    picked = null; haptics.click()
                                }
                            }
                            .semantics { contentDescription = if (fixed) "Fixed colour ${pos + 1}" else "Colour ${pos + 1}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (fixed) Box(Modifier.background(Color.Black.copy(alpha = 0.35f), SquircleShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("•", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                        if (wrong) Text("${idx + 1}", color = Color.White, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.background(Color.Black.copy(alpha = 0.35f), SquircleShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val r = result
                    Text(if (r == null) stringResource(R.string.game_best, best) else stringResource(R.string.game_score, r), style = MaterialTheme.typography.titleMedium)
                    if (r != null) Text(stringResource(if (r >= 99) R.string.game_perfect else if (r >= 90) R.string.game_great else R.string.game_again), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (result == null) {
                    Button(onClick = {
                        val s = score(round, order.toList())
                        result = s
                        if (s >= 90) haptics.confirm() else haptics.reject()
                        if (s > best) { best = s; host.write { host.store.sessionPut("game_best_$level", s.toString()) } }
                    }) { Text(stringResource(R.string.game_check)) }
                } else {
                    OutlinedButton(onClick = { seed = System.currentTimeMillis(); haptics.click() }) { Text(stringResource(R.string.game_next)) }
                }
            }
        }
    }
}
