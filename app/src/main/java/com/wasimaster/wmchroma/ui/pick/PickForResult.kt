package com.wasimaster.wmchroma.ui.pick

import android.app.Activity
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.settings.Looks
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.AppHost
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.Room
import com.wasimaster.wmchroma.ui.kit.ChromaTheme
import com.wasimaster.wmchroma.ui.kit.LocalDrag
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalHapticSpec
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.rememberSystemAnimationsOff
import com.wasimaster.wmchroma.ui.lab.SavedPart
import com.wasimaster.wmchroma.ui.settings.applyWindowGamut
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmsuite.settings.LocalReduceMotion
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.wasimaster.wmchroma.ui.kit.Corners

private val ColourSaver = Saver<Colour, String>({ ColourText.encode(it) }, { ColourText.decode(it) })

/**
 * The window another app opens to have a colour picked. It wears the app's own look, settings
 * and saved colours, so picking here is picking in WM Chroma; but it works on a colour of its
 * own and leaves Pick's alone. [start] is where it begins (the calling app's colour, or Pick's).
 */
@Composable
fun PickForResult(start: Colour, alpha: Boolean, title: String?, caller: String?, onUse: (Colour) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Its own host, not the main window's: it must not take the place the tiles and capture
    // screens look in for the window that is waiting on a colour.
    val host = remember { AppHost(context.applicationContext, Wiring.prefs(context), Wiring.store(context), Wiring.session(context), scope) }
    val p = host.prefs
    val systemOff = rememberSystemAnimationsOff()
    val motion = remember(p[S.motionLevel], p[S.motionSpeed], systemOff) { Looks.motion(p, systemOff) }
    val haptics = remember(p[S.haptics], p[S.hapticDetents], p[S.hapticDrag], p[S.hapticConfirm], p[S.hapticStrength]) { Looks.haptics(p) }
    var current by rememberSaveable(stateSaver = ColourSaver) { mutableStateOf(start) }
    // As in the app, the theme follows the colour once it has settled, not on every frame of a drag.
    val settled by produceState(current.toArgb()) {
        snapshotFlow { current.toArgb() }.collectLatest { argb -> if (argb != value) { kotlinx.coroutines.delay(450); value = argb } }
    }
    val seed = if (p[S.look] == "WALLPAPER") com.wasimaster.wmchroma.ui.common.wallpaperSeed(context) ?: settled else settled
    val activity = context as? Activity
    val wide = remember(p[S.wideGamut], activity) { applyWindowGamut(activity, p[S.wideGamut] == "auto") }
    CompositionLocalProvider(
        LocalMotion provides motion,
        LocalGamut provides (if (wide) Gamut.DISPLAY_P3 else Gamut.SRGB),
        com.wasimaster.wmchroma.ui.pickers.LocalDeepColour provides wide,
        com.wasimaster.wmchroma.ui.pickers.LocalSliderManner provides com.wasimaster.wmchroma.ui.pickers.SliderManner(fine = p[S.fineDrag], sumKeys = p[S.sumKeys]),
    ) {
        ChromaTheme(Looks.look(p, seed)) {
            CompositionLocalProvider(LocalHost provides host, LocalHapticSpec provides haptics, LocalReduceMotion provides motion.reduced, LocalDrag provides host.drag) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalRoom provides Room(maxWidth, maxHeight)) {
                            Body(start, current, { current = it }, alpha, title, caller, onUse, onCancel)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Body(start: Colour, current: Colour, change: (Colour) -> Unit, alpha: Boolean, title: String?, caller: String?, onUse: (Colour) -> Unit, onCancel: () -> Unit) {
    val haptics = rememberHaptics()
    var hue by rememberSaveable { mutableDoubleStateOf(current.to(Space.HSV).c1.takeUnless { it.isNaN() } ?: 0.0) }
    var settled by remember { mutableStateOf(current) }
    var text by remember(settled) { mutableStateOf(Formats.Hex.write(settled)) }
    val pager = rememberPagerState { 2 }
    val pagerScope = rememberCoroutineScope()
    val short = LocalRoom.current.short
    // Shown as typed, without rewriting the field under the person's fingers.
    fun show(c: Colour) {
        val next = if (alpha) c else c.copy(alpha = 1.0)
        change(next)
        next.to(Space.HSV).c1.takeUnless { it.isNaN() }?.let { hue = it }
    }
    fun pick(c: Colour) { show(c); settled = if (alpha) c else c.copy(alpha = 1.0) }
    val use = { haptics.confirm(); onUse(current) }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopAppBar(
            title = {
                Column {
                    Text(title ?: stringResource(R.string.pfr_title), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    if (caller != null) Text(stringResource(R.string.pfr_for, caller), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            },
            navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Outlined.Close, stringResource(R.string.cancel)) } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        // The colour it came with beside the one being made: tap the first to go back to it.
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val prefs = LocalHost.current.prefs
            val startSaid = stringResource(R.string.pfr_start_said, spoken(prefs, start, nameOf(start)))
            Row(Modifier.height(56.dp).width(112.dp).clip(SquircleShape(16.dp)).border(1.dp, Color.Black.copy(alpha = 0.12f), SquircleShape(16.dp))) {
                Swatch(start, Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Button, onClickLabel = stringResource(R.string.pfr_back_to_start)) { haptics.click(); pick(start) }.semantics { contentDescription = startSaid }, androidx.compose.ui.graphics.RectangleShape)
                Swatch(current, Modifier.weight(1f).fillMaxHeight(), androidx.compose.ui.graphics.RectangleShape, label = spoken(prefs, current, nameOf(current)))
            }
            // Said, not only tinted: text that reads as no colour is marked as an error.
            val bad = text.isNotBlank() && Parse.colour(text) == null
            val badSaid = stringResource(R.string.no_colour_in_text)
            OutlinedTextField(
                text,
                { t -> text = t; Parse.colour(t)?.let { show(it) } },
                Modifier.weight(1f).padding(start = 12.dp).semantics { if (bad) error(badSaid) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                label = { Text(stringResource(R.string.chooser_value)) },
                isError = bad,
                supportingText = if (bad) ({ Text(badSaid) }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { use() }),
            )
        }
        SecondaryTabRow(pager.currentPage, containerColor = Color.Transparent) {
            for ((i, label) in listOf(R.string.chooser_tab_pick, R.string.chooser_tab_saved).withIndex()) {
                Tab(pager.currentPage == i, { pagerScope.launch { pager.animateScrollToPage(i) }; haptics.tick() }, text = { Text(stringResource(label)) })
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { page ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 12.dp)) {
                when (page) {
                    0 -> PickerPanel(
                        current, settled, hue,
                        onHue = { hue = it },
                        onPreview = { change(if (alpha) it else it.copy(alpha = 1.0)) },
                        onCommit = { pick(it) },
                        aspect = if (short) 2f else 1.2f,
                        allowAlpha = alpha,
                        areaMaxHeight = if (short) 180.dp else androidx.compose.ui.unit.Dp.Unspecified,
                    )
                    else -> SavedPart(current) { c -> haptics.click(); pick(c) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            OutlinedButton(onClick = onCancel, shape = Corners.pill) { Text(stringResource(R.string.cancel)) }
            Button(onClick = use, shape = Corners.pill) {
                Swatch(current, Modifier.size(18.dp), SquircleShape(6.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.pfr_use))
            }
        }
    }
}
