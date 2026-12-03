// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/PlaygroundScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.ui.common.coachTarget
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.ui.common.ChipRow
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.IconButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import com.wasimaster.wmchroma.engine.make.RolePalette
import com.wasimaster.wmchroma.engine.make.Vigour
import com.wasimaster.wmchroma.state.Steps
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog
import com.wasimaster.wmchroma.ui.common.trayMenu
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The parts of a sample screen a palette colour can be given to. */
enum class Part(val label: Int) {
    BACKGROUND(R.string.part_background), SURFACE(R.string.part_surface), TEXT(R.string.part_text),
    PRIMARY(R.string.part_primary), ON_PRIMARY(R.string.part_on_primary), ACCENT(R.string.part_accent),
}

/**
 * How far the sample screen's ground sits from white or black. Few apps paint either: light
 * ones mostly lay white cards on an off-white page, dark ones a lighter grey on a dark grey,
 * and true black is kept for OLED themes, with the cards a step lighter.
 */
enum class Depth(val lightLabel: Int, val darkLabel: Int) {
    PURE(R.string.ground_white, R.string.ground_black),
    STANDARD(R.string.ground_off_white, R.string.ground_dark_grey),
    SOFT(R.string.ground_light_grey, R.string.ground_dim);

    /** OKLCH lightness of the background, the surface and the text, in dark or light mode. */
    fun levels(dark: Boolean): Triple<Double, Double, Double> = when (this) {
        PURE -> if (dark) Triple(0.0, 0.2, 0.94) else Triple(1.0, 0.97, 0.2)
        STANDARD -> if (dark) Triple(0.19, 0.24, 0.93) else Triple(0.978, 1.0, 0.21)
        SOFT -> if (dark) Triple(0.27, 0.32, 0.92) else Triple(0.95, 0.99, 0.24)
    }
}

/** Which way the added neutrals lean: toward the palette's own hue, warm, cool, or none. */
enum class Lean(val label: Int) {
    PALETTE(R.string.neutral_palette), WARM(R.string.neutral_warm), COOL(R.string.neutral_cool), GREY(R.string.neutral_grey),
}

/**
 * The background, surface and text a sample screen gets on top of the palette, at [depth] and
 * leaning [lean]. Each carries a trace of one hue, as designed greys do; the palette's lean takes
 * the hue of its most colourful colour, and a palette with no colour in it gets plain greys.
 */
fun neutrals(colours: List<Colour>, dark: Boolean, depth: Depth, lean: Lean): List<Colour> {
    val lead = colours.map { it.oklch }.maxByOrNull { it.c2 }
    val (hue, tint) = when (lean) {
        Lean.PALETTE -> if (lead == null || lead.c2 < 0.03 || lead.c3.isNaN()) 0.0 to 0.0 else lead.c3 to 1.0
        Lean.WARM -> 70.0 to 1.0
        Lean.COOL -> 255.0 to 1.0
        Lean.GREY -> 0.0 to 0.0
    }
    val (bgL, surfaceL, textL) = depth.levels(dark)
    fun at(l: Double, c: Double) = when {
        l >= 0.999 -> Colour.White
        l <= 0.001 -> Colour.Black
        else -> Colour.oklch(l, c * tint, hue).mapped()
    }
    // Dark grounds carry a little more chroma than light ones for the tint to show at all.
    return if (dark) listOf(at(bgL, 0.016), at(surfaceL, 0.018), at(textL, 0.008))
    else listOf(at(bgL, 0.008), at(surfaceL, 0.006), at(textL, 0.022))
}

/**
 * The best arrangement of [choices] on the sample screen, found by trying every background,
 * text and primary colour together and scoring each arrangement:
 * - text must read on the background (WCAG 4.5 at least, more is better), and leans quiet;
 * - the background sits near the lightness [depth] asks for, and is quiet (low chroma);
 * - the primary is the most colourful colour that still stands out from the background;
 * - text on the primary is whichever colour reads best on it;
 * - the surface sits near the lightness [depth] gives cards, a step off the background;
 * - the accent is colourful and a different hue from the primary.
 * The palette's own colours win ties over the neutrals, white and black added at the end ([own]
 * of them are the palette's), except that a palette's own white or black gets no say in the
 * background, surface or text: [depth] decides those.
 */
fun guessParts(choices: List<Colour>, own: Int = choices.size, dark: Boolean = false, depth: Depth = Depth.STANDARD): Map<Part, Int> {
    val n = choices.size
    if (n == 0) return emptyMap()
    if (n == 1) return Part.entries.associateWith { 0 }
    val lch = choices.map { it.oklch }
    val l = lch.map { it.c1 }; val ch = lch.map { it.c2 }
    val hue = lch.map { if (it.c3.isNaN()) 0.0 else it.c3 }
    val cr = Array(n) { a -> DoubleArray(n) { b -> Contrast.wcag(choices[a], choices[b]) } }
    val (bgL, surfaceL, _) = depth.levels(dark)
    fun mine(i: Int) = if (i < own) 0.6 else 0.0
    fun extreme(i: Int) = l[i] > 0.995 || l[i] < 0.005
    fun quiet(i: Int) = if (extreme(i)) 0.0 else mine(i)
    fun hueGap(a: Int, b: Int) = kotlin.math.abs(((hue[a] - hue[b] + 540) % 360) - 180)
    var best = Double.NEGATIVE_INFINITY
    var pick = Triple(0, 1, 0)
    for (bg in 0 until n) {
        val bgScore = -kotlin.math.abs(l[bg] - bgL) * 12 - ch[bg] * 8 + quiet(bg) * 0.5
        for (text in 0 until n) {
            if (text == bg) continue
            val c = cr[text][bg]
            // Past 12:1 more contrast adds nothing, so a quiet near-black or near-white beats the
            // pure one, which glares on a dark ground.
            val textScore = (if (c < 4.5) -10.0 else 0.0) + kotlin.math.min(c, 12.0) / 3 + quiet(text) * 0.5 - ch[text] * 4 - (if (extreme(text)) 0.2 else 0.0)
            for (pr in 0 until n) {
                if (pr == bg || pr == text) continue
                val prScore = ch[pr] * 12 + (if (cr[pr][bg] >= 3) 2.0 else -3.0) + mine(pr)
                val total = bgScore + textScore + prScore
                if (total > best) { best = total; pick = Triple(bg, text, pr) }
            }
        }
    }
    val (bg, text, pr) = pick
    val onPr = (0 until n).filter { it != pr }.maxBy { cr[it][pr] + (if (it == bg || it == text) 0.3 else 0.0) }
    val surface = (0 until n).filter { it != text && it != pr }
        .maxByOrNull { sf -> (if (cr[text][sf] < 4.5) -10.0 else 0.0) - kotlin.math.abs(l[sf] - surfaceL) * 12 - ch[sf] * 8 + (if (sf != bg) quiet(sf) * 0.7 else 0.0) } ?: bg
    val accent = (0 until n).filter { it != bg && it != text }
        .maxByOrNull { a -> ch[a] * 10 + (if (a != pr) hueGap(a, pr) / 90 else -2.0) + mine(a) } ?: pr
    return mapOf(Part.BACKGROUND to bg, Part.SURFACE to surface, Part.TEXT to text, Part.PRIMARY to pr, Part.ON_PRIMARY to onPr, Part.ACCENT to accent)
}

/** A pale tint and a deep shade of each colour, for sets with fewer colours than the screen has parts. */
internal fun kin(colours: List<Colour>): List<Colour> {
    if (colours.size >= Part.entries.size) return emptyList()
    return colours.flatMap { c ->
        val o = c.to(com.wasimaster.wmchroma.engine.Space.OKLCH)
        val h = if (o.c3.isNaN()) 0.0 else o.c3
        val ch = o.c2
        listOf(
            Colour(com.wasimaster.wmchroma.engine.Space.OKLCH, 0.965, kotlin.math.min(ch * 0.22, 0.03), h).mapped(),
            Colour(com.wasimaster.wmchroma.engine.Space.OKLCH, 0.24, kotlin.math.min(ch * 0.45, 0.06), h).mapped(),
        )
    }
}

/**
 * The colours on offer. Designed neutrals for the ground, cards and text come first, then white
 * and black for whoever wants them pure; a short set also gets a pale tint and a deep shade of
 * each of its colours, so six parts are not left to the neutrals.
 */
private fun choicesFor(colours: List<Colour>, dark: Boolean, depth: Depth, lean: Lean): List<Colour> =
    (colours + kin(colours) + neutrals(colours, dark, depth, lean) + listOf(Colour.White, Colour.Black)).distinctBy { Formats.Hex.write(it) }

/**
 * The Lab's colours tried on a sample app screen. Each part of the screen takes one colour: a
 * first guess, then whatever the person gives it, or whatever Shuffle makes for the parts that
 * are not locked. The list under the screen says who plays what. Text that fails WCAG AA on what
 * it sits on is marked where it sits. Everything given here is a [Board], and stays here.
 */
@Composable
fun PlaygroundScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val colours = host.lab.set.toList().ifEmpty { fallbackColours(host.lab.base) }
    // Every change of colours is a step that Undo walks back; a lock is not one, as in the Generator.
    val steps = rememberSaveable(saver = BoardSteps) { Steps(Board()) }
    val board = steps.here
    val dark = board.dark
    var depthName by rememberSaveable { mutableStateOf(Depth.STANDARD.name) }
    var leanName by rememberSaveable { mutableStateOf(Lean.PALETTE.name) }
    val depth = Depth.entries.firstOrNull { it.name == depthName } ?: Depth.STANDARD
    val lean = Lean.entries.firstOrNull { it.name == leanName } ?: Lean.PALETTE
    val choices = remember(colours, dark, depth, lean) { choicesFor(colours, dark, depth, lean) }
    // Another set starts from its own guess, and only the locked parts keep their colours. What
    // was given stays while its tray or palette is only changed, as saving these colours to it
    // would. The Lab's set is empty until it loads, and the colours standing in for it are not a
    // new set. The set last seen is no part of a step, so Undo never makes it look like a new one.
    val stored = (host.lab.source as? LabSource.Stored)?.paletteId
    val setKey = "${stored ?: "loose"}>" + colours.joinToString { Formats.Hex.write(it) }
    val loaded = host.lab.set.isNotEmpty()
    var seenSet by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(setKey, loaded) {
        if (!loaded || seenSet == setKey) return@LaunchedEffect
        val first = seenSet.isEmpty()
        val sameSource = stored != null && seenSet.substringBefore('>') == setKey.substringBefore('>')
        seenSet = setKey
        val now = steps.here
        if (!first && !sameSource && now.touched) steps.push(now.cleared())
    }
    var selected by rememberSaveable { mutableStateOf(Part.PRIMARY.name) }
    var screen by rememberSaveable { mutableStateOf(DEMOS.first().id) }
    val demo = DEMOS.firstOrNull { it.id == screen } ?: DEMOS.first()
    val guess = remember(choices, dark, depth) { guessParts(choices, colours.size, dark, depth) }
    fun of(p: Part): Colour = board.colour(p, choices, guess)
    val parts = Part.entries.associateWith { of(it) }
    // A new step only when something changed, so Undo always has something to show for itself.
    fun change(next: Board) { if (next != steps.here) steps.push(next) }
    val look = remember(host.prefs, colours, depth, lean) {
        boardLook(host.prefs) { b ->
            val offered = choicesFor(colours, b.dark, depth, lean)
            val guessed = guessParts(offered, colours.size, b.dark, depth)
            Part.entries.map { b.colour(it, offered, guessed) }
        }
    }
    var vigourName by rememberSaveable { mutableStateOf(Vigour.STANDARD.name) }
    // The strength just asked for, until its colours are made.
    var asked by remember { mutableStateOf<Vigour?>(null) }
    // Then the one these colours were made at, which Undo takes back with them.
    val vigour = asked ?: board.roll?.vigour ?: Vigour.entries.firstOrNull { it.name == vigourName } ?: Vigour.STANDARD
    val scope = rememberCoroutineScope()
    var rolling by remember { mutableStateOf<Job?>(null) }
    fun roll(next: Roll) {
        haptics.click()
        val from = steps.here
        vigourName = next.vigour.name
        asked = next.vigour
        rolling?.cancel()
        rolling = scope.launch {
            val made = withContext(Dispatchers.Default) { RolePalette.shuffle(from.lockedRoles(), from.dark, next.vigour, next.seed) }
            // A part locked or given a colour meanwhile wins, as this palette was made without it.
            if (steps.here == from) change(from.shuffledTo(made, next))
            asked = null
        }
    }
    val shuffle: () -> Unit = { roll(Roll(kotlin.random.Random.nextLong(), vigour)) }
    // A strength makes the shuffled colours here calmer or bolder. Any others are shuffled at it.
    val strengthen: (Vigour) -> Unit = { v -> roll(Roll(steps.here.roll?.seed ?: kotlin.random.Random.nextLong(), v)) }
    val outcome = rememberShuffleOutcome(board, parts)
    val flipDark: () -> Unit = {
        val now = steps.here
        val next = now.cleared().copy(dark = !now.dark)
        if (now.touched) steps.push(next) else steps.replace(next)
        haptics.click()
    }
    val show: (Demo) -> Unit = { d -> screen = d.id; haptics.tick() }
    var saving by remember { mutableStateOf(false) }
    val partNames = Part.entries.map { stringResource(it.label) }
    // Keeping these colours is always asked for, never a side effect of a shuffle.
    val menu = listOf(
        trayMenu({ parts.values.toList() }, names = { partNames }),
        MenuEntry.Item(stringResource(R.string.save_as_palette), Icons.Outlined.LibraryAdd) { saving = true },
    )
    val select: (Part) -> Unit = { haptics.tick(); selected = it.name }
    LabScaffold(stringResource(R.string.tool_playground), onBack, guide = PLAYGROUND_GUIDE, tour = PLAYGROUND_TOUR, actionCount = 1, set = true, menu = menu, actions = {
        TextButton(onClick = { change(steps.here.cleared()); haptics.click() }, enabled = board.touched) { Text(stringResource(R.string.playground_auto)) }
    }) {
        val chips: @Composable () -> Unit = {
            ChipRow {
                FilterChip(dark, flipDark, label = { Text(stringResource(R.string.playground_dark)) })
                VerticalDivider(Modifier.height(24.dp))
                for (d in DEMOS) FilterChip(demo == d, { show(d) }, label = { Text(stringResource(d.label)) })
            }
        }
        val mock: @Composable (Modifier) -> Unit = { sizing ->
            Box(sizing.coachTarget("play-screen").clip(SquircleShape(28.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(28.dp))) {
                demo.draw(rememberKit(parts, Part.valueOf(selected), select))
            }
        }
        val shuffleBar: @Composable () -> Unit = {
            ShuffleBar(steps, look, outcome, vigour, strengthen, shuffle, Modifier.coachTarget("play-shuffle"))
        }
        val ground: @Composable () -> Unit = {
            ToolHeading(R.string.playground_neutrals)
            ToolNote(stringResource(R.string.playground_neutrals_note))
            ChipRow(Modifier.padding(top = 4.dp).coachTarget("play-ground")) {
                for (d in Depth.entries) FilterChip(
                    depth == d, { if (depth != d) change(steps.here.freeNeutrals()); depthName = d.name; haptics.tick() },
                    label = { Text(stringResource(if (dark) d.darkLabel else d.lightLabel)) },
                    leadingIcon = {
                        // The page and a card on it, as this depth draws them.
                        val (page, card) = remember(colours, dark, d, lean) { neutrals(colours, dark, d, lean) }
                        Box(Modifier.size(18.dp).clip(CircleShape).background(page.shown()).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(card.shown()))
                        }
                    },
                )
            }
            ChipRow {
                for (t in Lean.entries) FilterChip(lean == t, { if (lean != t) change(steps.here.freeNeutrals()); leanName = t.name; haptics.tick() }, label = { Text(stringResource(t.label)) })
            }
        }
        val roles: @Composable () -> Unit = {
            ground()
            ToolHeading(R.string.playground_roles)
            ToolNote(stringResource(if (!board.touched) R.string.playground_guessed else R.string.playground_help))
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).coachTarget("play-roles").clip(SquircleShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).selectableGroup()) {
                for (p in Part.entries) {
                    val on = selected == p.name
                    val c = of(p)
                    val isLocked = p in board.locked
                    val partName = stringResource(p.label)
                    val fill by animateColorAsState(c.shown(), LocalMotion.current.glide(), label = "role")
                    // The colour in words rather than its hex read out letter by letter.
                    val plain = stringResource(R.string.playground_role_said, partName, spoken(host.prefs, c, nameOf(c)))
                    val said = if (isLocked) stringResource(R.string.pg_role_locked, plain) else plain
                    // The lock sits beside the row rather than in it, so each is its own thing to tap.
                    Row(
                        Modifier.fillMaxWidth().background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .selectable(on, role = Role.RadioButton) { select(p) }.semantics { contentDescription = said }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(28.dp).clip(SquircleShape(8.dp)).background(fill).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(8.dp)))
                            Text(partName, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyLarge)
                            Text(Formats.Hex.write(c), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { steps.replace(steps.here.lock(p, c)); haptics.click() }) {
                            Icon(
                                if (isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                stringResource(if (isLocked) R.string.pg_unlock else R.string.pg_lock, partName),
                                tint = if (isLocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Text(stringResource(R.string.playground_give, stringResource(Part.valueOf(selected).label)), Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), style = MaterialTheme.typography.labelLarge)
            ChipRow(Modifier.padding(vertical = 8.dp).selectableGroup()) {
                // A colour a shuffle made is not among the choices, so it goes first while it is the one.
                val current = of(Part.valueOf(selected))
                (if (current in choices) choices else listOf(current) + choices).forEach { c ->
                    val on = current == c
                    val said = spoken(host.prefs, c, nameOf(c))
                    Box(
                        Modifier.size(48.dp).clip(SquircleShape(12.dp)).background(c.shown())
                            .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, SquircleShape(12.dp))
                            .selectable(on, role = Role.RadioButton) { haptics.click(); if (c in choices) change(steps.here.give(Part.valueOf(selected), c)) }
                            .semantics { contentDescription = said },
                    )
                }
            }
        }
        // With room beside it, the phone stands the full height on one side and its roles sit beside.
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
            com.wasimaster.wmchroma.ui.common.SidePanes(main = {
                Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    chips()
                    // Drawn at a phone's size and scaled down to the height there is, so the mock
                    // keeps a phone's proportions of text to frame instead of cramming its words.
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        val w = 328.dp; val h = w / 0.62f
                        val k = minOf(maxWidth / w, maxHeight / h, 1f)
                        Box(Modifier.size(w * k, h * k)) {
                            mock(Modifier.requiredSize(w, h).graphicsLayer { scaleX = k; scaleY = k })
                        }
                    }
                }
            }) {
                Spacer(Modifier.height(8.dp))
                shuffleBar()
                roles()
                Spacer(Modifier.height(24.dp))
            }
        } else PinnedResult(
            // Upright on a tablet the phone keeps a phone's size, so its roles stay in view below.
            result = { mock(Modifier.widthIn(max = 420.dp).padding(16.dp).fillMaxWidth().aspectRatio(0.62f)) },
            // A whole screen of small parts needs more room than a picture to be made out.
            share = 0.36f,
            above = {
                Spacer(Modifier.height(8.dp))
                chips()
                shuffleBar()
            },
            // Beside the small phone, what has scrolled away above it.
            start = { ShuffleRail(steps, look, outcome, vigour, strengthen, shuffle) },
            end = {
                SideRail(from = (DEMOS.indexOf(demo) + 1f) / DEMOS.size) {
                    RailChip(stringResource(R.string.playground_dark), dark, onClick = flipDark)
                    for (d in DEMOS) RailChip(stringResource(d.label), demo == d) { show(d) }
                }
            },
        ) { com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) { Column { roles() } } }
    }
    if (saving) SaveToPaletteDialog(parts.values.toList()) { saving = false }
}

/** A small warning where text fails AA against what it sits on. */
@Composable
internal fun BoxScope.Fails(fg: Colour, bg: Colour, large: Boolean = false) {
    val r = Contrast.wcag(fg, bg)
    val need = if (large) 3.0 else 4.5
    if (r >= need) return
    val cc = LocalChromaColors.current
    val said = stringResource(R.string.playground_contrast_fails, Contrast.wcagText(r))
    Row(
        Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).clip(CircleShape).background(cc.fail).padding(horizontal = 6.dp, vertical = 2.dp)
            .semantics { contentDescription = said },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Warning, null, Modifier.size(12.dp), tint = Color.White)
        Text(Contrast.wcagText(r), color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}
