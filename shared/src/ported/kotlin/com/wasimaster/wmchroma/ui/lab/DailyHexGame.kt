// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/DailyHexGame.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import kotlin.concurrent.Volatile
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.compat.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.play.HexGame
import com.wasimaster.wmchroma.engine.play.HexHint
import com.wasimaster.wmchroma.engine.play.HexLevel
import com.wasimaster.wmchroma.engine.play.HexLog
import com.wasimaster.wmchroma.engine.play.HexPuzzle
import com.wasimaster.wmchroma.ui.AppHost
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.shareText
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Backspace
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ArrowDownward
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ArrowUpward
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.KeyboardDoubleArrowDown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.KeyboardDoubleArrowUp
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Share
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.wasimaster.wmchroma.compat.LocalDate
import com.wasimaster.wmchroma.compat.DateTimeFormatter
import com.wasimaster.wmchroma.compat.FormatStyle

/**
 * The daily puzzle's one log, so neither a quick second guess nor a screen rebuilt before the
 * last write has landed can lose a guess.
 */
private object HexKeeper {
    private const val KEY = "hex_daily"

    @Volatile private var log: HexLog? = null

    /** The log, read from [store] the first time. Call off the main thread. */
    fun load(store: ChromaStore): HexLog = run {
        log ?: HexLog.parse(store.sessionGet(KEY).orEmpty()).also { log = it }
    }

    /**
     * Adds a guess at once and writes the log in the background. Main thread only. Null if the
     * log hasn't been read yet, as writing a new one then would lose every game.
     */
    fun guess(host: AppHost, day: Long, level: HexLevel, guess: Int, today: Long): HexLog? {
        val before = log ?: return null
        val after = before.guess(day, level, guess, today)
        if (after === before) return after
        log = after
        // Whichever write runs last, it writes the log as it stands by then.
        host.write { log?.let { host.store.sessionPut(KEY, it.text()) } }
        return after
    }
}

/** The phone's date now, as days since 1970. Read again for each guess, because midnight or a changed clock can move it. */
private fun localDay(): Long = LocalDate.now().toEpochDay()

private fun HexLevel.title(): Int = when (this) {
    HexLevel.NEAR -> R.string.g2_hex_near
    HexLevel.ARROWS -> R.string.g2_hex_arrows
    HexLevel.RIGHT -> R.string.g2_hex_right
}

/**
 * The day's colour as a six-digit code, in five tries. Everyone has the same one on the same
 * date, and the days before it can be played without touching the streak. See [HexLog] for how
 * the saved games stand up to a wrong clock.
 */
@Composable
fun DailyHexGame() {
    val host = LocalHost.current
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var log by remember { mutableStateOf<HexLog?>(null) }
    LaunchedEffect(Unit) { log = withContext(Dispatchers.Default) { HexKeeper.load(host.store) } }
    var today by remember { mutableLongStateOf(localDay()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val watcher = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) today = localDay() }
        lifecycle.addObserver(watcher)
        onDispose { lifecycle.removeObserver(watcher) }
    }
    // Null for today, so a screen brought back tomorrow opens tomorrow's puzzle.
    var past by rememberSaveable { mutableStateOf<Long?>(null) }
    val day = past?.takeIf { it < today } ?: today
    var chosen by rememberSaveable { mutableIntStateOf(HexLevel.NEAR.id) }
    var typed by rememberSaveable(day) { mutableStateOf("") }

    val games = log
    val game = games?.get(day)
    val level = game?.level ?: HexLevel.of(chosen) ?: HexLevel.NEAR
    val over = game?.over == true
    val guesses = game?.guesses.orEmpty()
    val targetRgb = remember(day) { HexPuzzle.target(day) }
    val again = stringResource(R.string.g2_hex_again)
    val newDay = stringResource(R.string.g2_hex_new_day)

    fun submit() {
        val now = localDay()
        // Midnight or a changed clock: nothing is kept until the person has seen the new date.
        if (now != today) { today = now; haptics.reject(); host.say(newDay); return }
        if (typed.length != HexPuzzle.DIGITS) return
        val guess = typed.toIntOrNull(16) ?: return
        if (guess in guesses) { haptics.reject(); host.say(again); return }
        val next = HexKeeper.guess(host, day, level, guess, now) ?: return
        log = next
        typed = ""
        val played = next[day]
        when {
            played?.won == true -> haptics.confirm()
            played?.over == true -> haptics.reject()
            else -> haptics.click()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        HexDays(today, day, games) { past = it.takeIf { d -> d < today }; haptics.tick() }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.g2_hex_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChoiceChips(HexLevel.entries.map { it.title() }, level.ordinal, enabled = games != null && game == null) { chosen = HexLevel.entries[it].id; haptics.tick() }
            val levelSum = when (level) {
                HexLevel.NEAR -> R.string.g2_hex_near_sum
                HexLevel.ARROWS -> R.string.g2_hex_arrows_sum
                HexLevel.RIGHT -> R.string.g2_hex_right_sum
            }
            Text(
                stringResource(levelSum) + if (game == null) " " + stringResource(R.string.g2_hex_locked) else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HexSwatches(targetRgb, guesses.lastOrNull())

            // Codes read left to right, whichever way the language runs.
            val rows = guesses.mapIndexed { i, g ->
                val hints = remember(targetRgb, g, level) { HexPuzzle.hints(targetRgb, g, level) }
                val parts = HexPuzzle.text(g).mapIndexed { k, d -> stringResource(hintWords(hints[k]), d.toString()) }
                Triple(g, hints, stringResource(R.string.g2_hex_row, i + 1, parts.joinToString("; ")))
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((g, hints, said) in rows) HexGuessRow(g, hints, said)
                    if (games != null && !over) HexTypedRow(typed)
                }
            }

            val tries = HexPuzzle.TRIES
            val status = when {
                games == null -> ""
                game == null -> stringResource(R.string.g2_hex_left, tries)
                game.won -> stringResource(R.string.g2_hex_won, guesses.size, tries)
                game.over -> stringResource(R.string.g2_hex_lost, HexPuzzle.text(targetRgb))
                else -> stringResource(R.string.g2_hex_status, rows.last().second.count { it == HexHint.RIGHT }, tries - guesses.size)
            }
            // Always there, so each change is spoken: the new try digit by digit, then how the game stands.
            val statusSaid = listOfNotNull(rows.lastOrNull()?.third, status).joinToString(". ")
            Text(
                status,
                Modifier.padding(top = 12.dp).semantics { contentDescription = statusSaid; liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium,
            )
            if (games != null) {
                Text(stringResource(R.string.guess_streak, games.streak(today), games.best()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (day != today || game?.live == false) {
                    Text(stringResource(R.string.g2_hex_archive), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (over) {
                // The date as numbers, the same wherever it's read, with nothing about the code or the hints.
                val date = LocalDate.ofEpochDay(day).toString()
                val levelName = stringResource(level.title())
                val result = if (game?.won == true) stringResource(R.string.g2_hex_share_won, date, levelName, guesses.size, tries)
                else stringResource(R.string.g2_hex_share_lost, date, levelName, tries)
                FilledTonalButton(onClick = { haptics.click(); shareText(context, result) }, Modifier.padding(vertical = 12.dp), shape = Corners.pill) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.g2_hex_share), Modifier.padding(start = 8.dp))
                }
            } else if (games != null) {
                HexKeypad(
                    typed.length,
                    onDigit = { if (typed.length < HexPuzzle.DIGITS) { typed += it; haptics.click() } },
                    onDelete = { typed = typed.dropLast(1); haptics.tick() },
                    onGuess = { submit() },
                )
            }
        }
    }
}

/** Today and every day back to the first puzzle, newest first, each marked with how it went. */
@Composable
private fun HexDays(today: Long, shown: Long, games: HexLog?, onChoose: (Long) -> Unit) {
    val weekday = remember { DateTimeFormatter.ofPattern("EEE") }
    val short = remember { DateTimeFormatter.ofPattern("d MMM") }
    val full = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL) }
    // A clock set before the first puzzle still gets today's. One set far ahead can't make an endless strip.
    val count = (today - HexPuzzle.FIRST_DAY + 1).coerceIn(1L, 36_525L).toInt()
    LazyRow(
        Modifier.selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(count, key = { today - it }) { back ->
            val d = today - back
            val on = d == shown
            val date = remember(d) { LocalDate.ofEpochDay(d) }
            val (icon, word) = dayMark(games?.get(d))
            val state = stringResource(word)
            val said = if (d == today) stringResource(R.string.daily_today_is, date.format(full)) else date.format(full)
            val ink = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            Surface(
                onClick = { onChoose(d) },
                modifier = Modifier.widthIn(min = 72.dp).semantics { selected = on; role = Role.RadioButton; contentDescription = said; stateDescription = state },
                shape = SquircleShape(14.dp),
                color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                // The description above says all of this.
                Column(Modifier.padding(8.dp).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (d) { today -> stringResource(R.string.daily_today); today - 1 -> stringResource(R.string.daily_yesterday); else -> date.format(weekday) },
                        style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1,
                    )
                    Text(date.format(short), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else null, color = ink, maxLines = 1)
                    Box(Modifier.padding(top = 2.dp).size(18.dp)) { if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = ink) }
                }
            }
        }
    }
}

/** How a day's game went, as a mark and a word. Never its colour, which would give the code away. */
private fun dayMark(game: HexGame?): Pair<ImageVector?, Int> = when {
    game == null -> null to R.string.g2_hex_s_new
    game.won -> Icons.Outlined.Check to R.string.g2_hex_s_won
    game.over -> Icons.Outlined.Close to R.string.g2_hex_s_lost
    else -> Icons.Outlined.Edit to R.string.g2_hex_s_begun
}

/** The target and the last guess, touching so they can be compared, on the neutral grey. */
@Composable
private fun HexSwatches(target: Int, last: Int?) {
    val cc = LocalChromaColors.current
    val motion = LocalMotion.current
    val targetColour = Colour.fromArgb(0xFF000000.toInt() or target)
    val lastColour = last?.let { Colour.fromArgb(0xFF000000.toInt() or it) }
    val targetFill by animateColorAsState(targetColour.shown(), motion.glide(), label = "target")
    val lastFill by animateColorAsState(lastColour?.shown() ?: cc.surroundHigh, motion.glide(), label = "last")
    val targetSaid = stringResource(R.string.game_colour_said, Describe.plain(targetColour))
    val lastSaid = if (lastColour == null) stringResource(R.string.g2_hex_no_guess) else stringResource(R.string.g2_hex_last_said, Describe.plain(lastColour))
    // The target stays on the left, as the help says, whichever way the language runs.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(SquircleShape(22.dp)).background(cc.surround).padding(14.dp).height(128.dp)) {
            Box(Modifier.weight(1f).fillMaxHeight().background(targetFill).clearAndSetSemantics { contentDescription = targetSaid }, contentAlignment = Alignment.BottomStart) {
                Text(stringResource(R.string.g2_hex_target), Modifier.padding(10.dp), color = contentOn(targetFill), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(1f).fillMaxHeight().background(lastFill).clearAndSetSemantics { contentDescription = lastSaid }, contentAlignment = Alignment.BottomStart) {
                Text(stringResource(if (last == null) R.string.g2_hex_no_guess else R.string.g2_hex_last), Modifier.padding(10.dp), color = contentOn(lastFill), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun hintIcon(h: HexHint): ImageVector = when (h) {
    HexHint.RIGHT -> Icons.Outlined.Check
    HexHint.UP -> Icons.Outlined.ArrowUpward
    HexHint.FAR_UP -> Icons.Outlined.KeyboardDoubleArrowUp
    HexHint.DOWN -> Icons.Outlined.ArrowDownward
    HexHint.FAR_DOWN -> Icons.Outlined.KeyboardDoubleArrowDown
    HexHint.WRONG -> Icons.Outlined.Close
}

private fun hintWords(h: HexHint): Int = when (h) {
    HexHint.RIGHT -> R.string.g2_hex_d_right
    HexHint.UP -> R.string.g2_hex_d_up
    HexHint.FAR_UP -> R.string.g2_hex_d_far_up
    HexHint.DOWN -> R.string.g2_hex_d_down
    HexHint.FAR_DOWN -> R.string.g2_hex_d_far_down
    HexHint.WRONG -> R.string.g2_hex_d_wrong
}

/** One try: its colour, then each digit over its mark. The shape of the mark carries the hint; the fill only backs up a right digit. */
@Composable
private fun HexGuessRow(guess: Int, hints: List<HexHint>, said: String) {
    val cc = LocalChromaColors.current
    val text = HexPuzzle.text(guess)
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).clip(SquircleShape(8.dp)).background(Colour.fromArgb(0xFF000000.toInt() or guess).shown())
                .border(1.dp, Color.Black.copy(alpha = 0.12f), SquircleShape(8.dp)),
        )
        hints.forEachIndexed { i, h ->
            val fill = if (h == HexHint.RIGHT) cc.pass else MaterialTheme.colorScheme.surfaceContainerHighest
            val ink = if (h == HexHint.RIGHT) contentOn(cc.pass) else MaterialTheme.colorScheme.onSurface
            Column(Modifier.weight(1f).clip(SquircleShape(10.dp)).background(fill).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text[i].toString(), color = ink, style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), maxLines = 1)
                Icon(hintIcon(h), null, Modifier.size(18.dp), tint = ink)
            }
        }
    }
}

/** The code being typed, one box for each digit. */
@Composable
private fun HexTypedRow(typed: String) {
    val said = if (typed.isEmpty()) stringResource(R.string.g2_hex_typing_none) else stringResource(R.string.g2_hex_typing, typed.toList().joinToString(" "))
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // As wide as the colour on the rows above, so the digits line up.
        Box(Modifier.size(28.dp))
        repeat(HexPuzzle.DIGITS) { i ->
            val next = i == typed.length
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp)
                    .border(if (next) 2.dp else 1.dp, if (next) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, SquircleShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(typed.getOrNull(i)?.toString().orEmpty(), style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), maxLines = 1)
            }
        }
    }
}

private const val HEX_KEYS = "0123456789ABCDEF"

/** The sixteen digits, delete and the try key: six to a row where every key can be 48dp wide, otherwise three. */
@Composable
private fun HexKeypad(length: Int, onDigit: (Char) -> Unit, onDelete: () -> Unit, onGuess: () -> Unit) {
    val full = length == HexPuzzle.DIGITS
    val scheme = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            val columns = if (maxWidth >= 318.dp) 6 else 3
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in (0 until HEX_KEYS.length + 2).chunked(columns)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (k in row) {
                            val key = HEX_KEYS.getOrNull(k)
                            val width = Modifier.weight(1f)
                            when {
                                key != null -> HexKey(width, !full, scheme.surfaceContainerHigh, scheme.onSurface, { onDigit(key) }) {
                                    Text(key.toString(), style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace), maxLines = 1)
                                }
                                k == HEX_KEYS.length -> HexKey(width, length > 0, scheme.surfaceContainerHigh, scheme.onSurface, onDelete) {
                                    Icon(Icons.AutoMirrored.Outlined.Backspace, stringResource(R.string.g2_hex_delete))
                                }
                                else -> HexKey(width, full, scheme.primary, scheme.onPrimary, onGuess) {
                                    Icon(Icons.Outlined.Check, stringResource(R.string.g2_hex_guess))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HexKey(modifier: Modifier, enabled: Boolean, fill: Color, ink: Color, onClick: () -> Unit, label: @Composable () -> Unit) {
    // As faint as Material makes its own buttons when they're off.
    val off = MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp).semantics { role = Role.Button },
        enabled = enabled,
        shape = SquircleShape(14.dp),
        color = if (enabled) fill else off.copy(alpha = 0.12f),
        contentColor = if (enabled) ink else off.copy(alpha = 0.38f),
    ) { Box(Modifier.padding(6.dp), contentAlignment = Alignment.Center) { label() } }
}
