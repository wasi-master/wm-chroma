package com.wasimaster.wmchroma.ui.lab

import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import com.wasimaster.wmchroma.ui.common.coachTarget
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Slot
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog
import com.wasimaster.wmchroma.ui.common.ChipRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FindReplace
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.VerticalAlignBottom
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.VerticalAlignTop
import com.wasimaster.wmchroma.ui.common.LocalOpen
import com.wasimaster.wmchroma.ui.common.MenuEntry
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.text.style.TextAlign
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Preview
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.kit.DragOrigin
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.dragSource
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Redo
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Undo
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove
import java.time.LocalDate
import kotlin.math.sqrt

/**
 * Palettes at the press of a button, or a shake: unlocked colours change, locked ones stay.
 * Every roll is a step Undo can walk back, so choosing a rule rolls at once.
 */
@Composable
/**
 * [start] and [startRule], when given, are the palette to open on, such as the one on the
 * generator widget; otherwise it opens on a fresh one by the rule last chosen. [daily] starts it
 * on today's colours instead, so a picture of it comes out the same every time.
 */
fun GeneratorScreen(daily: Boolean, onBack: () -> Unit, start: List<Colour>? = null, startRule: String? = null) {
    val host = LocalHost.current
    val p = host.prefs
    val haptics = rememberHaptics()
    val open = LocalOpen.current
    val seed0 = remember { if (daily) LocalDate.now().toEpochDay() * 7919 + 17 else System.nanoTime() }
    val gen = remember { Generator(seed0 + 1) }
    // The rule last chosen, kept across visits: "any" stands for letting each roll choose.
    val savedRule = p[S.genRule].takeUnless { it == ANY_RULE }
    var rule by rememberSaveable { mutableStateOf<String?>(if (start != null) startRule else savedRule) }
    var variety by rememberSaveable { mutableFloatStateOf(0.5f) }
    var count by rememberSaveable { mutableIntStateOf(5) }
    val slots = remember {
        mutableStateListOf<Slot>().apply {
            addAll(if (!start.isNullOrEmpty()) start.map { Slot(it) } else if (daily) Generator.daily(LocalDate.now().toEpochDay()).map { Slot(it) } else Generator(seed0).next(List(5) { Slot(Colour.White) }, savedRule?.let { Rule.of(it) }))
        }
    }
    val past = remember { ArrayDeque<List<Slot>>() }
    val future = remember { ArrayDeque<List<Slot>>() }
    var canUndo by remember { mutableStateOf(false) }
    var canRedo by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var choosingRule by remember { mutableStateOf(false) }
    var trying by remember { mutableStateOf(false) }

    fun set(next: List<Slot>) {
        past.addLast(slots.toList()); if (past.size > 100) past.removeFirst()
        future.clear()
        slots.clear(); slots.addAll(next)
        canUndo = true; canRedo = false
    }

    fun roll(r: String? = rule) {
        val base = slots.toList().let { if (it.size < count) it + List(count - it.size) { Slot(Colour.White) } else it.take(count) }
        set(gen.next(base, r?.let { Rule.of(it) }, variety.toDouble()))
    }

    // Said after each new palette, so a screen reader hears what came out.
    val names = rememberNames()
    val summary = remember(names, slots.map { it.colour }) { slots.joinToString(", ") { s -> spoken(p, s.colour, names?.nearest(s.colour)?.firstOrNull()?.name) } }
    // A screen reader steps the variety slider one notch at a time: roll once the steps stop.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var stepRoll by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val varietyLabel = stringResource(R.string.variety)
    val varietyState = stringResource(R.string.gen_variety_state, (variety * 100).roundToInt())

    val shakeOn = p[S.shake]
    val latestRoll by rememberUpdatedState({ roll(); haptics.shake() })
    ShakeListener(shakeOn) { latestRoll() }

    /** Puts these colours in the Lab's set and opens [route] on them. */
    fun tryIn(route: String) {
        host.lab.replaceAll(slots.map { it.colour }, host.context.getString(R.string.from_generator), handoff = true)
        open(tryRoute(route))
    }
    val menu = listOf(
        MenuEntry.Item(stringResource(R.string.try_in_more), Icons.Outlined.Preview) { trying = true },
        MenuEntry.Item(stringResource(R.string.lab_use_set), Icons.Outlined.Science) { host.lab.replaceAll(slots.map { it.colour }, host.context.getString(R.string.from_generator)); host.say(host.context.getString(R.string.lab_set_loaded)) },
        MenuEntry.Divider,
        com.wasimaster.wmchroma.ui.common.trayMenu({ slots.map { it.colour } }),
        MenuEntry.Item(stringResource(R.string.save_as_palette), Icons.Outlined.LibraryAdd) { saving = true },
    )

    run {
        LabScaffold(stringResource(R.string.tool_generate), onBack, guide = GENERATOR_GUIDE, tour = GENERATOR_TOUR, actionCount = 2, menu = menu, actions = {
            IconButton(onClick = { past.removeLastOrNull()?.let { future.addLast(slots.toList()); slots.clear(); slots.addAll(it) }; canUndo = past.isNotEmpty(); canRedo = future.isNotEmpty() }, enabled = canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo)) }
            IconButton(onClick = { future.removeLastOrNull()?.let { past.addLast(slots.toList()); slots.clear(); slots.addAll(it) }; canUndo = past.isNotEmpty(); canRedo = future.isNotEmpty() }, enabled = canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo)) }
        }) {
            // The bands and the controls under them; with room beside, the controls move to a
            // column at the side and the bands keep the full height.
            val stripes: @Composable (Modifier) -> Unit = { m ->
                PullToRoll(m.coachTarget("gen-stripes").semantics { liveRegion = LiveRegionMode.Polite; contentDescription = summary }, onRoll = { roll(); haptics.confirm() }) {
                    slots.forEachIndexed { i, s ->
                        Stripe(s, Modifier.weight(1f).fillMaxWidth(),
                            onLock = { slots[i] = s.copy(locked = !s.locked); haptics.click() },
                            onRemove = if (slots.size > 2) ({ set(slots.toList().filterIndexed { j, _ -> j != i }); count = slots.size }) else null,
                        )
                    }
                }
            }
            val controls: @Composable () -> Unit = {
                Row(
                    Modifier.fillMaxWidth().coachTarget("gen-rule").clickable(role = Role.Button) { choosingRule = true }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.gen_rule), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(rule?.let { id -> RULE_LABELS.first { it.first.id == id }.second } ?: R.string.rule_any), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.gen_colours), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { if (count > 2) { count--; set(slots.take(count)); haptics.tick() } }, enabled = count > 2) { Icon(Icons.Outlined.Remove, stringResource(R.string.fewer)) }
                    Text("$count", Modifier.width(28.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    IconButton(onClick = { if (count < 8) { count++; set(gen.next(slots.toList() + Slot(Colour.White), rule?.let { Rule.of(it) }, variety.toDouble()).let { n -> slots.toList() + n.last() }); haptics.tick() } }, enabled = count < 8) { Icon(Icons.Outlined.Add, stringResource(R.string.more_colours)) }
                }
                Row(Modifier.fillMaxWidth().coachTarget("gen-variety").padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    // The slider says its name and where it sits between calm and wild.
                    Text(stringResource(R.string.variety), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.gen_calm), Modifier.padding(start = 12.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Letting go rolls a new palette at the new variety; Undo brings the last one back.
                    Slider(
                        variety, { variety = it },
                        Modifier.weight(1f).padding(horizontal = 8.dp).semantics {
                            contentDescription = varietyLabel
                            stateDescription = varietyState
                            setProgress { v ->
                                variety = v.coerceIn(0f, 1f)
                                stepRoll?.cancel()
                                stepRoll = scope.launch { kotlinx.coroutines.delay(700); roll() }
                                true
                            }
                        },
                        onValueChangeFinished = { roll(); haptics.click() },
                    )
                    Text(stringResource(R.string.gen_wild), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { roll(); haptics.click() }, Modifier.weight(1f)) {
                        Text(stringResource(if (shakeOn) R.string.generate_or_shake else R.string.generate))
                    }
                    FilledTonalButton(onClick = { trying = true; haptics.click() }, Modifier.coachTarget("gen-try")) {
                        Icon(Icons.Outlined.Preview, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.try_short), Modifier.padding(start = 6.dp))
                    }
                }
            }
            if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
                com.wasimaster.wmchroma.ui.common.SidePanes(sideWidth = 360.dp, main = { stripes(Modifier.fillMaxSize()) }) {
                    Spacer(Modifier.height(8.dp))
                    controls()
                }
            } else Column(Modifier.fillMaxSize()) {
                stripes(Modifier.weight(1f).fillMaxWidth())
                controls()
            }
        }
    }
    if (saving) SaveToPaletteDialog(slots.map { it.colour }) { saving = false }
    if (trying) TrySheet(slots.map { it.colour }, onDismiss = { trying = false }) { tryIn(it) }
    if (choosingRule) RuleDialog(rule, slots.firstOrNull { it.locked }?.colour ?: slots.first().colour, onDismiss = { choosingRule = false }) { id ->
        choosingRule = false; rule = id; p[S.genRule] = id ?: ANY_RULE; roll(id); haptics.click()
    }
}

/** What the Generator keeps as its rule when each roll may choose its own. */
private const val ANY_RULE = "any"

/** What each rule does, in a line. */
private val RULE_WORDS = mapOf(
    null to R.string.rule_any_sum,
    Rule.COMPLEMENTARY.id to R.string.rule_complementary_sum, Rule.ANALOGOUS.id to R.string.rule_analogous_sum,
    Rule.TRIADIC.id to R.string.rule_triadic_sum, Rule.SPLIT.id to R.string.rule_split_sum, Rule.TETRADIC.id to R.string.rule_tetradic_sum,
    Rule.SQUARE.id to R.string.rule_square_sum, Rule.MONOCHROMATIC.id to R.string.rule_mono_sum,
)

/**
 * The rules to choose from, each with a line on what it does and a palette it could make from
 * [from], so the choice is made by seeing rather than by name.
 */
@Composable
private fun RuleDialog(current: String?, from: Colour, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val samples = remember(from) {
        (listOf<Rule?>(null) + RULE_LABELS.map { it.first }).associate { r ->
            r?.id to (if (r == null) Generator(7).next(List(5) { Slot(from) }.mapIndexed { i, s -> if (i == 0) s.copy(locked = true) else s }) else Generator(7).next(List(5) { Slot(from) }.mapIndexed { i, s -> if (i == 0) s.copy(locked = true) else s }, r, 0.5)).map { it.colour }
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.gen_rule)) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).selectableGroup()) {
                for (id in listOf<String?>(null) + RULE_LABELS.map { it.first.id }) {
                    val label = id?.let { x -> RULE_LABELS.first { it.first.id == x }.second } ?: R.string.rule_any
                    val on = id == current
                    Column(
                        Modifier.fillMaxWidth().clip(com.wasimaster.wmchroma.ui.kit.SquircleShape(14.dp))
                            .background(if (on) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                            .selectable(on, role = Role.RadioButton) { onPick(id) }.padding(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            if (on) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                        }
                        Text(stringResource(RULE_WORDS.getValue(id)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        com.wasimaster.wmchroma.ui.common.ColourStrip(samples.getValue(id), Modifier.padding(top = 8.dp).fillMaxWidth().height(24.dp).clip(com.wasimaster.wmchroma.ui.kit.SquircleShape(8.dp)))
                    }
                }
            }
        },
    )
}

internal val RULE_LABELS = listOf(
    Rule.MONOCHROMATIC to R.string.r_monochromatic, Rule.COMPLEMENTARY to R.string.r_complementary, Rule.ANALOGOUS to R.string.r_analogous, Rule.TRIADIC to R.string.r_triadic,
    Rule.SPLIT to R.string.r_split, Rule.TETRADIC to R.string.r_tetradic, Rule.SQUARE to R.string.r_square,
)

/** One colour of the palette, filling its band: its hex and name in whichever ink reads on it. */
@Composable
private fun Stripe(s: Slot, modifier: Modifier, onLock: () -> Unit, onRemove: (() -> Unit)?) {
    val host = LocalHost.current
    val motion = LocalMotion.current
    val fill by animateColorAsState(s.colour.shown(), motion.glide(), label = "stripe")
    val ink = contentOn(fill)
    val names = rememberNames()
    val nearest = remember(names, s.colour) { names?.nearest(s.colour)?.firstOrNull()?.name }
    val name = nearest ?: Describe.plain(s.colour)
    val said = spoken(host.prefs, s.colour, nearest)
    val lockedState = if (s.locked) stringResource(R.string.gen_locked) else null
    val openLabel = stringResource(R.string.open_details)
    val hex = Formats.Hex.write(s.colour, formatOptions(host.prefs))
    val lockLabel = stringResource(if (s.locked) R.string.unlock else R.string.lock)
    val toTray = stringResource(R.string.tray_add)
    Box(
        modifier
            .background(fill)
            .semantics {
                contentDescription = said
                lockedState?.let { stateDescription = it }
                customActions = listOf(CustomAccessibilityAction(lockLabel) { onLock(); true }, CustomAccessibilityAction(toTray) { host.addToTray(s.colour); true })
            }
            .dragSource({ DragOrigin(s.colour) }, onTap = { host.openDetail(s.colour) }, onHold = { host.openDetail(s.colour) }, tapLabel = openLabel, holdLabel = openLabel),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // The band itself says the colour; these would only repeat it.
                Text(hex, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace), color = ink)
                Text(name, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.8f), maxLines = 1)
            }
            if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Outlined.Remove, stringResource(R.string.remove_colour), tint = ink.copy(alpha = 0.7f)) }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onLock) { Icon(if (s.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, lockLabel, tint = ink) }
        }
    }
}

/** Calls [onShake] on a firm shake, at most once a second, while [enabled]. */
@Composable
fun ShakeListener(enabled: Boolean, onShake: () -> Unit) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onShake)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var last = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
                val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (g > 2.4f && now - last > 1000) { last = now; latest() }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }
}

/**
 * The palette, which pulls down like a page being refreshed: past the mark, letting go rolls a
 * new one. The bands follow the finger with growing resistance and spring back.
 */
@Composable
private fun PullToRoll(modifier: Modifier, onRoll: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pull = remember { androidx.compose.animation.core.Animatable(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val mark = with(density) { 88.dp.toPx() }
    var armed by remember { mutableStateOf(false) }
    val roll by rememberUpdatedState(onRoll)
    Box(
        modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragEnd = {
                    val go = pull.value >= mark
                    if (go) roll()
                    armed = false
                    scope.launch { pull.animateTo(0f, motion.release()) }
                },
                onDragCancel = { armed = false; scope.launch { pull.animateTo(0f, motion.release()) } },
            ) { change, dy ->
                if (dy > 0 || pull.value > 0) {
                    change.consume()
                    // Resistance grows as the pull goes on, so it never runs away from the finger.
                    val give = 1f - (pull.value / (mark * 2.2f)).coerceIn(0f, 0.85f)
                    val next = (pull.value + dy * give).coerceAtLeast(0f)
                    scope.launch { pull.snapTo(next) }
                    val now = next >= mark
                    if (now != armed) { armed = now; if (now) haptics.detent() else haptics.tick() }
                }
            }
        },
    ) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().graphicsLayer { translationY = pull.value }, content = content)
        val progress = (pull.value / mark).coerceIn(0f, 1f)
        if (pull.value > 0f) androidx.compose.material3.Surface(
            Modifier.align(Alignment.TopCenter).graphicsLayer {
                translationY = pull.value / 2 - 20.dp.toPx()
                alpha = progress
                scaleX = 0.6f + 0.4f * progress; scaleY = scaleX
            }.size(40.dp),
            shape = androidx.compose.foundation.shape.CircleShape,
            color = if (armed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 3.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Refresh, null,
                    Modifier.size(22.dp).graphicsLayer { rotationZ = progress * 300f },
                    tint = if (armed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
