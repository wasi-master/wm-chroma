// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GameScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.nowMillis
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.unit.IntOffset
import com.wasimaster.wmchroma.ui.common.navMillis
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.ui.LocalHost
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.GridView
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LightMode
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Contrast
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Brush
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LinearScale
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Psychology
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Tag
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Tune
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Window
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Flip
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Bolt
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Adjust
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Dialpad
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Draw
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SwapVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.TextFields
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Label
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.math.roundToInt
import kotlin.random.Random
import com.wasimaster.wmchroma.ui.kit.Corners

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

/** One "guess the hex" round: a colour, four hex values that look alike, and which is right. */
class Guess(val answer: Colour, val options: List<Colour>, val right: Int)

/**
 * A colour and three others about [gap] ΔE 2000 from it, so that a closer gap is a harder round.
 * Each wrong answer is also kept apart from the others, so no two choices look the same.
 */
fun makeGuess(seed: Long, gap: Double): Guess {
    val r = Random(seed)
    val answer = Colour(Space.OKLCH, 0.35 + r.nextDouble(0.5), 0.05 + r.nextDouble(0.13), r.nextDouble(360.0)).mapped()
    val a = answer.oklch
    val hue = if (a.c3.isNaN()) 0.0 else a.c3
    val options = mutableListOf(answer)
    var tries = 0
    while (options.size < 4 && tries < 2000) {
        tries++
        // Loosen the band if this colour sits where few neighbours fit inside sRGB.
        val low = if (tries < 1000) 0.7 else 0.4
        val k = gap / 10
        val c = Colour(
            Space.OKLCH,
            (a.c1 + r.nextDouble(-0.1, 0.1) * k).coerceIn(0.08, 0.97),
            (a.c2 + r.nextDouble(-0.05, 0.05) * k).coerceAtLeast(0.0),
            hue + r.nextDouble(-20.0, 20.0) * k,
        ).mapped()
        val de = Difference.de2000(answer, c)
        if (de < gap * low || de > gap * 1.6) continue
        if (options.any { Formats.Hex.write(it) == Formats.Hex.write(c) || Difference.de2000(it, c) < gap * 0.5 }) continue
        options += c
    }
    val shuffled = options.shuffled(r)
    return Guess(answer, shuffled, shuffled.indexOf(answer))
}

/** The games, as the hub lists them. */
enum class Game(val id: String, val title: Int, val summary: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    ORDER("order", R.string.game_mode_order, R.string.game_order_sum, Icons.Outlined.LinearScale),
    ODD("odd", R.string.game_odd, R.string.game_odd_sum, Icons.Outlined.GridView),
    RGB("rgb", R.string.game_rgb, R.string.game_rgb_sum, Icons.Outlined.Tune),
    MEMORY("memory", R.string.game_memory, R.string.game_memory_sum, Icons.Outlined.Psychology),
    NAME("name", R.string.game_name, R.string.game_name_sum, Icons.AutoMirrored.Outlined.Label),
    HEX("hex", R.string.game_mode_guess, R.string.game_hex_sum, Icons.Outlined.Tag),
    LIGHTER("lighter", R.string.game_lighter, R.string.game_lighter_sum, Icons.Outlined.LightMode),
    COMPLEMENT("complement", R.string.game_complement, R.string.game_complement_sum, Icons.Outlined.Contrast),
    MIXGUESS("mixguess", R.string.game_mixguess, R.string.game_mixguess_sum, Icons.Outlined.Brush),
    MOSAIC("mosaic", R.string.game_mosaic, R.string.game_mosaic_sum, Icons.Outlined.Window),
    PAIRS("pairs", R.string.game_pairs, R.string.game_pairs_sum, Icons.Outlined.Flip),
    RUSH("rush", R.string.game_rush, R.string.game_rush_sum, Icons.Outlined.Bolt),
    READABLE("readable", R.string.game_read, R.string.game_read_sum, Icons.Outlined.TextFields),
    DAILY_HEX("daily_hex", R.string.g2_hex, R.string.g2_hex_sum, Icons.Outlined.Dialpad),
    MAKE_NAME("make_name", R.string.g2_name, R.string.g2_name_sum, Icons.Outlined.Draw),
    SEAM("seam", R.string.g2_seam, R.string.g2_seam_sum, Icons.Outlined.SwapVert),
    WHEEL("wheel", R.string.g2_wheel, R.string.g2_wheel_sum, Icons.Outlined.Adjust),
}

/** The games: a hub of cards, each opening its own game, with its best score kept. */
@Composable
fun GameScreen(onBack: () -> Unit) {
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    val game = Game.entries.firstOrNull { it.id == id }
    // Kept here, as the list itself goes while a game is open, so Back finds it where it was.
    val list = rememberLazyGridState()
    val motion = LocalMotion.current
    val ms = navMillis(motion)
    com.wasimaster.wmchroma.compat.BackHandler(game != null) { id = null }
    LabScaffold(stringResource(game?.title ?: R.string.tool_game), onBack = { if (game != null) id = null else onBack() }, guide = GAME_GUIDE, tour = GAME_TOUR) {
        AnimatedContent(
            game, Modifier.fillMaxSize(), label = "game",
            transitionSpec = {
                // As the app's deeper screens open and close: a game in from the right over the
                // list and back out to it, the list easing the other way. With motion reduced, a fade.
                val opening = targetState != null
                val move = tween<IntOffset>(ms, easing = FastOutSlowInEasing)
                val change = if (opening) {
                    val fade = fadeIn(tween(ms * 2 / 3, easing = LinearOutSlowInEasing))
                    val under = fadeOut(tween(ms, easing = FastOutLinearInEasing), targetAlpha = 0.6f)
                    if (motion.reduced) fade togetherWith under
                    else (slideInHorizontally(move) { it / 4 } + fade) togetherWith (slideOutHorizontally(move) { -it / 12 } + under)
                } else {
                    val under = fadeIn(tween(ms, easing = LinearOutSlowInEasing), initialAlpha = 0.6f)
                    val fade = fadeOut(tween(ms * 2 / 3, delayMillis = ms / 3, easing = FastOutLinearInEasing))
                    if (motion.reduced) under togetherWith fade
                    else (slideInHorizontally(move) { -it / 12 } + under) togetherWith (slideOutHorizontally(move) { it / 4 } + fade)
                }
                // The game stays above the list both ways.
                change.apply { targetContentZIndex = if (opening) 1f else 0f }
            },
        ) { shown ->
            // Its own backdrop, so the list does not show through a game on its way in or out.
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                when (shown) {
                    // A second card tapped while the first one opens does nothing.
                    null -> Hub(list) { if (id == null) id = it.id }
                    Game.ORDER -> Column(Modifier.fillMaxSize()) { HueOrderGame() }
                    Game.HEX -> Column(Modifier.fillMaxSize()) { var level by rememberSaveable { mutableIntStateOf(0) }; Levels(level) { level = it }; GuessGame(level) }
                    Game.ODD -> OddOneOutGame()
                    Game.RGB -> RgbGuessGame()
                    Game.MEMORY -> MemoryModes()
                    Game.NAME -> NameItGame()
                    Game.LIGHTER -> LighterGame()
                    Game.COMPLEMENT -> ComplementGame()
                    Game.MIXGUESS -> MixGuessGame()
                    Game.MOSAIC -> MosaicGame()
                    Game.PAIRS -> PairsGame()
                    Game.RUSH -> RushGame()
                    Game.READABLE -> ReadableGame()
                    Game.DAILY_HEX -> DailyHexGame()
                    Game.MAKE_NAME -> MakeNameGame()
                    Game.SEAM -> SeamGame()
                    Game.WHEEL -> WheelGame()
                }
            }
        }
    }
}

@Composable
private fun Hub(state: LazyGridState, open: (Game) -> Unit) {
    val lab = LocalHost.current.lab
    val exploring = touchExploring()
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        com.wasimaster.wmchroma.ui.common.TwoOrMore, Modifier.fillMaxSize().coachTarget("game-grid"), state,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(Game.entries.size) { i ->
            val g = Game.entries[i]
            val tint = lab.set.getOrNull(i % maxOf(1, lab.set.size)) ?: lab.base
            androidx.compose.material3.Surface(onClick = { open(g) }, if (i == 0) Modifier.coachTarget("game-card") else Modifier, shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(14.dp).fillMaxWidth()) {
                    Box(Modifier.size(40.dp).then(if (i == 0) Modifier.coachTarget("game-tint") else Modifier).clip(SquircleShape(12.dp)).background(tint.shown()), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Icon(g.icon, null, Modifier.size(22.dp), tint = com.wasimaster.wmchroma.ui.kit.contentOn(tint.shown()))
                    }
                    Text(stringResource(g.title), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(g.summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    if (exploring && (g == Game.ODD || g == Game.LIGHTER || g == Game.SEAM)) Text(stringResource(R.string.game_visual_only), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Easy, medium, hard. */
@Composable
fun Levels(level: Int, onLevel: (Int) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((i, label) in listOf(R.string.game_easy, R.string.game_medium, R.string.game_hard).withIndex()) {
            FilterChip(level == i, { onLevel(i) }, label = { Text(stringResource(label)) })
        }
    }
}

/**
 * Hue order: the ends are fixed, the colours between are shuffled. Tap two to swap them until
 * the row runs smoothly from one end to the other, then check. Harder levels mean more,
 * closer colours.
 */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.HueOrderGame() {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var level by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableStateOf(nowMillis()) }
    val n = listOf(6, 9, 12)[level]
    val spread = listOf(120.0, 70.0, 40.0)[level]
    val round = remember(seed, level) { makeRound(seed, n, spread) }
    val order = remember(round) { mutableStateListOf<Int>().also { it.addAll(round.shown) } }
    var picked by remember(round) { mutableStateOf<Int?>(null) }
    var result by remember(round) { mutableStateOf<Int?>(null) }
    var best by remember { mutableIntStateOf(0) }
    LaunchedEffect(level) {
        best = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { host.store.sessionGet("game_best_$level")?.toIntOrNull() ?: 0 }
    }
    Levels(level) { level = it; seed = nowMillis() }
            Text(stringResource(R.string.game_help), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val fixedSaid = stringResource(R.string.game_fixed)
            val rightSaid = stringResource(R.string.game_right)
            val pickLabel = stringResource(R.string.game_pick)
            val swapLabel = stringResource(R.string.game_swap)
            val upLabel = stringResource(R.string.game_move_up)
            val downLabel = stringResource(R.string.game_move_down)
            fun swap(a: Int, b: Int) { val t = order[a]; order[a] = order[b]; order[b] = t; picked = null; haptics.click() }
            // The cells share the space, but never shrink under 48dp: on Hard on a small phone the column scrolls.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(SquircleShape(20.dp))) {
            val cell = maxOf(48.dp, maxHeight / order.size)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                order.forEachIndexed { pos, idx ->
                    val fixed = pos == 0 || pos == order.lastIndex
                    val isPicked = picked == pos
                    val fill by animateColorAsState(round.truth[idx].shown(), LocalMotion.current.glide(), label = "cell")
                    val grow by animateFloatAsState(if (isPicked) 0.94f else 1f, LocalMotion.current.snap(), label = "pick")
                    val wrong = result != null && idx != pos
                    // Said by numbers, so the order can be worked out by ear: hue then lightness.
                    val ok = round.truth[idx].oklch
                    val said = stringResource(R.string.game_cell_said, pos + 1, (if (ok.c3.isNaN()) 0.0 else (ok.c3 % 360.0 + 360.0) % 360.0).roundToInt(), (ok.c1 * 100).roundToInt())
                    val state = when { fixed -> fixedSaid; result == null -> null; wrong -> stringResource(R.string.game_belongs_at, idx + 1); else -> rightSaid }
                    val open = !fixed && result == null
                    Box(
                        Modifier.height(cell).fillMaxWidth().scale(grow).background(fill)
                            .then(if (isPicked) Modifier.border(3.dp, contentOn(fill)) else Modifier)
                            .clickable(enabled = open, role = Role.Button, onClickLabel = if (picked == null) pickLabel else swapLabel) {
                                val p = picked
                                if (p == null) { picked = pos; haptics.tick() } else swap(p, pos)
                            }
                            .semantics {
                                contentDescription = said
                                selected = isPicked
                                if (state != null) stateDescription = state
                                // Moves by one place, for those who can't pick out two cells to swap.
                                if (open) customActions = buildList {
                                    if (pos > 1) add(CustomAccessibilityAction(upLabel) { swap(pos, pos - 1); true })
                                    if (pos < order.lastIndex - 1) add(CustomAccessibilityAction(downLabel) { swap(pos, pos + 1); true })
                                }
                            },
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
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val r = result
                    Text(
                        if (r == null) stringResource(R.string.game_best, best) else stringResource(R.string.game_score, r),
                        Modifier.semantics { if (r != null) liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium,
                    )
                    if (r != null) Text(stringResource(if (r >= 99) R.string.game_perfect else if (r >= 90) R.string.game_great else R.string.game_again), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (result == null) {
                    Button(onClick = {
                        val s = score(round, order.toList())
                        result = s
                        if (s >= 90) haptics.confirm() else haptics.reject()
                        if (s > best) { best = s; host.write { host.store.sessionPut("game_best_$level", s.toString()) } }
                    }, shape = Corners.pill) { Text(stringResource(R.string.game_check)) }
                } else {
                    OutlinedButton(onClick = { seed = nowMillis(); haptics.click() }, shape = Corners.pill) { Text(stringResource(R.string.game_next)) }
                }
            }
}

/** Which of four hex values is the colour shown? Right answers build a streak; the best is kept per level. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.GuessGame(level: Int) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var seed by rememberSaveable(level) { mutableStateOf(nowMillis()) }
    val round = remember(seed, level) { makeGuess(seed, listOf(20.0, 10.0, 5.0)[level]) }
    var chosen by remember(round) { mutableStateOf<Int?>(null) }
    var streak by rememberSaveable(level) { mutableIntStateOf(0) }
    var best by remember(level) { mutableIntStateOf(0) }
    LaunchedEffect(level) {
        best = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { host.store.sessionGet("guess_best_$level")?.toIntOrNull() ?: 0 }
    }
    val fill by animateColorAsState(round.answer.shown(), LocalMotion.current.glide(), label = "guess")
    Text(stringResource(R.string.guess_help), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val targetSaid = stringResource(R.string.game_colour_said, Describe.plain(round.answer))
    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).clip(SquircleShape(28.dp)).background(fill).semantics { contentDescription = targetSaid })
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (col in 0..1) {
                val i = row * 2 + col
                val c = round.options[i]
                val done = chosen != null
                val tint = when {
                    done && i == round.right -> com.wasimaster.wmchroma.ui.kit.LocalChromaColors.current.pass
                    done && i == chosen -> com.wasimaster.wmchroma.ui.kit.LocalChromaColors.current.fail
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                val hex = Formats.Hex.write(c)
                val state = answerState(done, i == round.right, i == chosen)
                OutlinedButton(
                    onClick = {
                        if (done) return@OutlinedButton
                        chosen = i
                        if (i == round.right) {
                            haptics.confirm(); streak++
                            if (streak > best) { best = streak; val s = streak; host.write { host.store.sessionPut("guess_best_$level", s.toString()) } }
                        } else { haptics.reject(); streak = 0 }
                    },
                    // Spelt out digit by digit, the same way for all four.
                    modifier = Modifier.weight(1f).semantics { contentDescription = hex.drop(1).toList().joinToString(" "); if (state != null) stateDescription = state },
                    border = androidx.compose.foundation.BorderStroke(if (done && (i == round.right || i == chosen)) 2.dp else 1.dp, tint), shape = Corners.pill
                ) {
                    if (state != null) Icon(if (i == round.right) Icons.Outlined.Check else Icons.Outlined.Close, null, Modifier.padding(end = 6.dp).size(18.dp))
                    Text(hex, style = MaterialTheme.typography.titleMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace))
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        val c = chosen
        Text(
            when { c == null -> stringResource(R.string.guess_streak, streak, best); c == round.right -> stringResource(R.string.game_right_streak, streak); else -> stringResource(R.string.game_wrong_was, Formats.Hex.write(round.answer)) },
            Modifier.weight(1f).semantics { if (c != null) liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium,
        )
        Button(enabled = chosen != null, onClick = { seed = nowMillis(); haptics.click() }, shape = Corners.pill) { Text(stringResource(R.string.game_next)) }
    }
}
