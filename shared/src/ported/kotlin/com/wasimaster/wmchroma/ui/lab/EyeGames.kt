// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/EyeGames.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalAccessibilityManager
import com.wasimaster.wmchroma.compat.LocalContext
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.SurveyName
import com.wasimaster.wmchroma.engine.names.SurveyNames
import com.wasimaster.wmchroma.engine.play.EyeScore
import com.wasimaster.wmchroma.engine.play.SeamRound
import com.wasimaster.wmchroma.engine.play.makeSeam
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.FoldPanes
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.channelName
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.pickers.ChannelSlider
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

// ---- Shared by the newer games ----

private val MadeSaver = Saver<Colour, String>({ ColourText.encode(it) }, { ColourText.decode(it) })

private val MadeListSaver = listSaver<List<Colour>, String>({ list -> list.map { ColourText.encode(it) } }, { saved -> saved.mapNotNull { ColourText.decode(it) } })

/** Keeps a list of whole numbers: slider steps, or markers already placed. */
internal val IntListSaver = listSaver<List<Int>, Int>({ it }, { it })

/** The three usual levels, for [ChoiceChips]. */
internal val LEVEL_NAMES = listOf(R.string.game_easy, R.string.game_medium, R.string.game_hard)

/** One choice from a few, as chips that scroll sideways when large text leaves no room for them. */
@Composable
internal fun ChoiceChips(labels: List<Int>, chosen: Int, enabled: Boolean = true, onChoose: (Int) -> Unit) {
    ChipRow(Modifier.selectableGroup(), padding = 0.dp) {
        labels.forEachIndexed { i, label ->
            FilterChip(chosen == i, { onChoose(i) }, label = { Text(stringResource(label)) }, enabled = enabled)
        }
    }
}

/** [ms] as whole seconds, rounded up, or null when the phone's accessibility settings allow unlimited time. */
internal fun wholeSeconds(ms: Long): Int? = if (ms >= Int.MAX_VALUE) null else ((ms + 999) / 1000).toInt()

internal fun oneDecimal(v: Double): String = fixed(v, 1)

/** A made-up colour to start the sliders from, which says nothing about the answer. */
private fun startColour(seed: Long) = Colour(Space.HSV, Random(seed).nextDouble(360.0), 0.5, 0.6)

/** Hue, saturation and value for [colour], an HSV colour. With [open] false they only record the answer. */
@Composable
private fun HsvSliders(colour: Colour, open: Boolean, onChange: (Colour) -> Unit) {
    for ((i, label) in listOf("H", "S", "V").withIndex()) {
        val name = channelName(Space.HSV, i)
        val value = if (i == 0) "${colour.c1.roundToInt()}°" else "${(colour[i] * 100).roundToInt()}%"
        ChannelSlider(
            colour, i, label, value,
            modifier = if (open) Modifier else Modifier.clearAndSetSemantics { contentDescription = "$name, $value" },
            spokenLabel = name, editLabel = stringResource(R.string.slider_type_value, name),
            trackColour = if (i == 0) colour.with(1, 1.0).with(2, 1.0) else colour,
            scale = if (i == 0) 1.0 else 100.0,
            onChange = { if (open) onChange(it) }, onCommit = { if (open) onChange(it) },
        )
    }
}

/**
 * A game's [picture] with what is done to it. Upright, [top], [intro], [picture] and [play] come
 * one under another, no wider than reads well, and the picture is [height] tall, or half as tall
 * again on a big screen. With room the picture fills one side, or the part above a fold, and the
 * rest scrolls in the other. [top] reaches the edges of its pane.
 */
@Composable
internal fun GamePanes(
    height: Dp,
    picture: @Composable (Modifier) -> Unit,
    intro: @Composable ColumnScope.() -> Unit,
    top: @Composable () -> Unit = {},
    play: @Composable ColumnScope.() -> Unit,
) {
    val room = LocalRoom.current
    val fold = room.tabletop
    val scroll = rememberScrollState()
    val rest: @Composable ColumnScope.() -> Unit = {
        top()
        Centred {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                intro()
                if (!room.apart) picture(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(if (room.wide && room.height >= 800.dp) height * 1.5f else height))
                play()
            }
        }
    }
    val alone: @Composable BoxScope.() -> Unit = { picture(Modifier.fillMaxSize().padding(16.dp)) }
    when {
        fold != null -> FoldPanes(fold, above = alone) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(vertical = 16.dp), content = rest)
        }
        room.split -> SidePanes(Modifier.navigationBarsPadding(), sideWidth = room.side, sideScroll = false, main = alone) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(vertical = 16.dp), content = rest)
        }
        else -> Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(scroll).padding(vertical = 16.dp), content = rest)
    }
}

// ---- Make this name ----

/** An everyday name to make the colour of, scored against the value typical of the xkcd survey's answers. */
@Composable
fun MakeNameGame() {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    val names by produceState<List<SurveyName>?>(null) {
        value = withContext(Dispatchers.Default) {
            runCatching { SurveyNames.parse(com.wasimaster.wmchroma.Wiring.platform.asset("xkcdnames.txt")!!.decodeToString()) }.getOrDefault(emptyList())
        }
    }
    var seed by rememberSaveable { mutableLongStateOf(kotlin.random.Random.nextLong()) }
    var mine by rememberSaveable(seed, stateSaver = MadeSaver) { mutableStateOf(startColour(seed + 1)) }
    var done by rememberSaveable(seed) { mutableStateOf(false) }
    val (best, keep) = rememberBest("best_make_name")
    val list = names ?: return
    if (list.isEmpty()) {
        Text(stringResource(R.string.g2_name_missing), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        return
    }
    val asked = remember(seed, list) { list[Random(seed).nextInt(list.size)] }
    val typical = asked.colour
    val score = EyeScore.made(typical, mine)
    // The survey's list says "grey".
    val name = if (Describe.american) asked.name.replace("grey", "gray") else asked.name
    GamePanes(178.dp, intro = {
        Text(stringResource(R.string.g2_name_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, Modifier.padding(top = 12.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineMedium)
    }, picture = { m ->
        val mineSaid = stringResource(R.string.game_yours_said, Describe.plain(mine))
        val typicalSaid = stringResource(R.string.g2_name_typical_said, Describe.plain(typical))
        Row(m.clip(SquircleShape(22.dp)).background(cc.surround).padding(14.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().background(mine.shown()).clearAndSetSemantics { contentDescription = mineSaid }, contentAlignment = Alignment.BottomStart) {
                Text(stringResource(R.string.game_yours), Modifier.padding(10.dp), color = contentOn(mine.shown()), style = MaterialTheme.typography.labelLarge)
            }
            if (done) Box(Modifier.weight(1f).fillMaxHeight().background(typical.shown()).clearAndSetSemantics { contentDescription = typicalSaid }, contentAlignment = Alignment.BottomStart) {
                Text(stringResource(R.string.g2_name_typical), Modifier.padding(10.dp), color = contentOn(typical.shown()), style = MaterialTheme.typography.labelLarge)
            }
        }
    }) {
        HsvSliders(mine, open = !done) { mine = it }
        ResultRow(done, score, best, R.string.game_reveal, onNext = { seed = kotlin.random.Random.nextLong(); haptics.click() }) {
            done = true; keep(score)
            if (score >= 50) haptics.confirm() else haptics.reject()
        }
        if (done) {
            Text(stringResource(R.string.g2_name_value, Formats.Hex.write(typical)), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.g2_de, oneDecimal(Difference.de2000(typical, mine))), style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(R.string.g2_name_note), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The best score, which turns into this round's and is spoken once [done], beside the button that checks or moves on. */
@Composable
internal fun ResultRow(done: Boolean, score: Int, best: Int, check: Int, onNext: () -> Unit, onCheck: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (done) stringResource(R.string.game_score, score) else stringResource(R.string.game_best, best),
            Modifier.weight(1f).semantics { if (done) liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium,
        )
        if (done) OutlinedButton(onClick = onNext, shape = Corners.pill) { Text(stringResource(R.string.game_next)) }
        else Button(onClick = onCheck, shape = Corners.pill) { Text(stringResource(check)) }
    }
}

// ---- Match the seam ----

/** Two halves that meet: change the lower one until the line between them can't be seen. */
@Composable
fun SeamGame() {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    var level by rememberSaveable { mutableIntStateOf(0) }
    var seed by rememberSaveable { mutableLongStateOf(kotlin.random.Random.nextLong()) }
    val round = remember(seed, level) { makeSeam(seed, level) }
    var places by rememberSaveable(seed, level, stateSaver = IntListSaver) { mutableStateOf(round.start) }
    var done by rememberSaveable(seed, level) { mutableStateOf(false) }
    val (best, keep) = rememberBest("best_seam_$level")
    val mine = remember(round, places) { round.at(places) }
    val score = EyeScore.seam(round.target, mine)
    val above = round.target.shown()
    val below = mine.shown()
    GamePanes(260.dp, intro = {
        ChoiceChips(LEVEL_NAMES, level) { level = it; seed = kotlin.random.Random.nextLong(); haptics.tick() }
        Text(stringResource(R.string.g2_seam_help), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        VisualOnlyNote()
    }, picture = { m ->
        val said = stringResource(R.string.g2_seam_said)
        Box(m.clip(SquircleShape(22.dp)).background(cc.surround).padding(20.dp)) {
            // One over the other, so it's the same in either reading direction. The edge is on a whole
            // pixel: anywhere else, blending would draw a line of its own.
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = said }) {
                val edge = floor(size.height / 2)
                drawRect(above, size = Size(size.width, edge))
                drawRect(below, Offset(0f, edge), Size(size.width, size.height - edge))
            }
        }
    }) {
        round.parts.forEachIndexed { i, part ->
            StepSlider(channelName(Space.OKLCH, part.channel), places.getOrElse(i) { 0 }, !done) { v ->
                places = places.mapIndexed { k, old -> if (k == i) v else old }
            }
        }
        ResultRow(done, score, best, R.string.game_check, onNext = { seed = kotlin.random.Random.nextLong(); haptics.click() }) {
            done = true; keep(score)
            if (score >= 80) haptics.confirm() else haptics.reject()
        }
        if (done) {
            val de = Difference.de2000(round.target, mine)
            Text(stringResource(R.string.g2_de, oneDecimal(de)), style = MaterialTheme.typography.bodyMedium)
            Text(readingText(Difference.reading(de)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A coordinate as a plain slider, whose track gives nothing away, with a button at each end to move it one step. */
@Composable
private fun StepSlider(name: String, place: Int, enabled: Boolean, onPlace: (Int) -> Unit) {
    val haptics = rememberHaptics()
    fun put(v: Int) { val to = v.coerceIn(0, SeamRound.STEPS); if (enabled && to != place) onPlace(to) }
    // The slider says its own name.
    Text(name, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { haptics.click(); put(place - 1) }, enabled = enabled && place > 0) { Icon(Icons.Outlined.Remove, stringResource(R.string.g2_down, name)) }
        Slider(
            place.toFloat(), { put(it.roundToInt()) },
            // Whole steps for a screen reader, as in Guess the RGB.
            Modifier.weight(1f).clearAndSetSemantics {
                contentDescription = name
                stateDescription = "$place"
                progressBarRangeInfo = ProgressBarRangeInfo(place.toFloat(), 0f..SeamRound.STEPS.toFloat(), steps = SeamRound.STEPS - 1)
                if (enabled) setProgress { put(it.roundToInt()); true } else disabled()
            },
            enabled = enabled, valueRange = 0f..SeamRound.STEPS.toFloat(),
        )
        IconButton(onClick = { haptics.click(); put(place + 1) }, enabled = enabled && place < SeamRound.STEPS) { Icon(Icons.Outlined.Add, stringResource(R.string.g2_up, name)) }
    }
}

// ---- From memory, one colour or five ----

private const val RUN_ROUNDS = 5

/** From memory as it was, one colour at a time, or a run of five with a best score of its own. */
@Composable
fun MemoryModes() {
    val haptics = rememberHaptics()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
            ChoiceChips(listOf(R.string.g2_run_one, R.string.g2_run_five), mode) { mode = it; haptics.tick() }
        }
        Box(Modifier.weight(1f)) { if (mode == 0) MemoryGame() else MemoryRun() }
    }
}

/** A run's colours, each made the way the one-colour game makes its own. */
fun makeRun(seed: Long): List<Colour> {
    val r = Random(seed)
    return List(RUN_ROUNDS) { Colour(Space.OKLCH, 0.4 + r.nextDouble(0.45), 0.06 + r.nextDouble(0.12), r.nextDouble(360.0)).mapped() }
}

/** Five colours, each seen and then made from memory, with every result kept for a recap at the end. */
@Composable
private fun MemoryRun() {
    val haptics = rememberHaptics()
    var seed by rememberSaveable { mutableLongStateOf(kotlin.random.Random.nextLong()) }
    val targets = remember(seed) { makeRun(seed) }
    var made by rememberSaveable(seed, stateSaver = MadeListSaver) { mutableStateOf(emptyList<Colour>()) }
    val (best, keep) = rememberBest("best_memory_run")
    val round = made.size
    val finished = round >= RUN_ROUNDS
    val total = if (finished) targets.zip(made) { t, m -> EyeScore.made(t, m) }.sum() else 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { Centred { Column(Modifier.fillMaxWidth()) {
        // The same line from start to finish, so each change is spoken.
        Text(
            if (finished) stringResource(R.string.g2_run_total, total, RUN_ROUNDS * 100) else stringResource(R.string.g2_run_round, round + 1, RUN_ROUNDS),
            Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleLarge,
        )
        Text(stringResource(R.string.g2_run_best, best), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (finished) {
            RunRecap(targets, made)
            Button(onClick = { seed = kotlin.random.Random.nextLong(); haptics.click() }, Modifier.padding(top = 12.dp), shape = Corners.pill) { Text(stringResource(R.string.game_again_play)) }
        } else {
            RunRound(seed, round, targets[round]) { c ->
                val all = made + c
                made = all
                if (all.size == RUN_ROUNDS) { keep(targets.zip(all) { t, m -> EyeScore.made(t, m) }.sum()); haptics.confirm() } else haptics.click()
            }
        }
    } } }
}

/** One colour of a run: look at it, then make it. */
@Composable
private fun RunRound(seed: Long, round: Int, target: Colour, onMade: (Colour) -> Unit) {
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    // Three seconds, or longer where the phone's accessibility settings ask for more. With no limit, Ready ends the look.
    val seconds = wholeSeconds(LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(3000L, containsText = true, containsControls = true) ?: 3000L)
    var looking by rememberSaveable(seed, round) { mutableStateOf(true) }
    var left by remember(seed, round, seconds) { mutableIntStateOf(seconds ?: 0) }
    var mine by rememberSaveable(seed, round, stateSaver = MadeSaver) { mutableStateOf(startColour(seed + round + 1)) }
    LaunchedEffect(seed, round, seconds, looking) {
        if (!looking || seconds == null) return@LaunchedEffect
        while (left > 0) { delay(1000); left-- }
        looking = false
        haptics.tick()
    }
    val targetSaid = stringResource(R.string.game_colour_said, Describe.plain(target))
    val mineSaid = stringResource(R.string.game_yours_said, Describe.plain(mine))
    Text(
        stringResource(if (looking) R.string.game_memory_look else R.string.g2_run_make),
        Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(SquircleShape(22.dp)).background(cc.surround).padding(14.dp)) {
        // Changes at once: a glide would lag behind the sliders, and show the target a little longer than the look.
        Box(
            Modifier.fillMaxWidth().height(170.dp).background(if (looking) target.shown() else mine.shown()).clearAndSetSemantics {
                contentDescription = if (looking) targetSaid else mineSaid
                // The colour in words as each look starts. Not the countdown, which would talk every second.
                if (looking) liveRegion = LiveRegionMode.Polite
            },
            contentAlignment = Alignment.Center,
        ) {
            if (looking && seconds != null) Text("$left", color = contentOn(target.shown()), style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold))
        }
    }
    if (looking) OutlinedButton(onClick = { looking = false; haptics.tick() }, shape = Corners.pill) { Text(stringResource(R.string.game_memory_ready)) }
    else {
        HsvSliders(mine, open = true) { mine = it }
        Button(onClick = { onMade(mine) }, Modifier.padding(top = 12.dp), shape = Corners.pill) { Text(stringResource(R.string.g2_run_done)) }
    }
}

/** Each target touching the colour made for it, with the difference and the points. */
@Composable
private fun RunRecap(targets: List<Colour>, made: List<Colour>) {
    val cc = LocalChromaColors.current
    Text(stringResource(R.string.g2_run_recap), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        targets.zip(made).forEachIndexed { i, (t, m) ->
            val de = stringResource(R.string.g2_de, oneDecimal(Difference.de2000(t, m)))
            val points = EyeScore.made(t, m)
            val said = stringResource(R.string.g2_run_row_said, i + 1, Describe.plain(t), Describe.plain(m), de, points)
            Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }, verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clip(SquircleShape(14.dp)).background(cc.surround).padding(8.dp).width(128.dp).height(48.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(t.shown()))
                    Box(Modifier.weight(1f).fillMaxHeight().background(m.shown()))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(stringResource(R.string.g2_run_row, i + 1, points), style = MaterialTheme.typography.titleSmall)
                    Text(de, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
