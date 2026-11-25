package com.wasimaster.wmchroma.ui.pick

import android.content.ClipDescription
import android.content.ClipboardManager
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.togetherWith
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourEntryDialog
import com.wasimaster.wmchroma.ui.common.CopyGlyph
import com.wasimaster.wmchroma.ui.common.FormatRow
import com.wasimaster.wmchroma.ui.common.TabScaffold
import com.wasimaster.wmchroma.ui.common.channelText
import com.wasimaster.wmchroma.ui.common.copyFormat
import com.wasimaster.wmchroma.ui.common.fits
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.rememberCopier
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.shownFormats
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.pickers.ChannelSlider
import com.wasimaster.wmchroma.ui.pickers.PlaneView
import com.wasimaster.wmchroma.ui.pickers.PlaneWords
import com.wasimaster.wmchroma.ui.pickers.WheelView
import com.wasimaster.wmchroma.ui.pickers.WheelWords
import com.wasimaster.wmchroma.ui.pickers.GridPicker
import com.wasimaster.wmchroma.ui.pickers.hueOn
import com.wasimaster.wmchroma.ui.pickers.isAchromatic
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Redo
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Undo
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentPaste
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit

/** Spaces a slider set can show, with the label it is shown under. */
private val SLIDER_SPACES = listOf(
    "oklch" to Space.OKLCH, "oklab" to Space.OKLAB, "srgb" to Space.SRGB, "hsl" to Space.HSL, "hsv" to Space.HSV,
    "hwb" to Space.HWB, "lab" to Space.LAB, "lch" to Space.LCH, "hct" to Space.HCT, "p3" to Space.DISPLAY_P3,
)

@Composable
fun PickScreen(open: (String) -> Unit) {
    val host = LocalHost.current
    val p = host.prefs
    val session = host.session
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var entering by remember { mutableStateOf(false) }

    val clipHasText = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val cm = context.getSystemService(ClipboardManager::class.java)
        clipHasText.value = cm?.primaryClipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true
    }

    TabScaffold(stringResource(R.string.tab_pick), open, actions = {
        if (p[S.pasteChip] && clipHasText.value) IconButton(onClick = {
            val cm = context.getSystemService(ClipboardManager::class.java)
            val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            val c = Parse.colour(text) ?: Parse.all(text).firstOrNull()?.colour
            if (c != null) { session.commit(c); haptics.confirm(); host.remember(c, com.wasimaster.wmchroma.data.Source.PASTE) } else { haptics.reject(); host.say(context.getString(R.string.no_colour_in, text.take(40))) }
        }) { Icon(Icons.Outlined.ContentPaste, stringResource(R.string.paste)) }
        IconButton(onClick = { if (session.undo()) haptics.click() }, enabled = session.canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo)) }
        IconButton(onClick = { if (session.redo()) haptics.click() }, enabled = session.canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo)) }
    }) {
        // Lazy, so a drag lays out and draws only the rows on screen: the slider sets and the
        // format list below the fold would otherwise re-measure their text on every frame.
        val names = rememberNames() ?: com.wasimaster.wmchroma.engine.names.Names.Empty
        val formats = shownFormats(p, names)
        val modelSpace = Picker.of(p[S.model]).space
        val sliderSets = SLIDER_SPACES.filter { it.first in p[S.sliders] && it.second != modelSpace }
        val list = rememberLazyListState()
        // Once the big swatch has scrolled away, a slim bar keeps the colour being edited in view.
        val headerGone by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
        val room = com.wasimaster.wmchroma.ui.common.LocalRoom.current
        // With room beside it, the picker stands on its own on the start side, sized to the
        // height, and the colour, its sliders and its values scroll beside it.
        if (room.split) {
            Row(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    // The chips row above the area takes ~64dp with its padding, and 16dp is kept
                    // under it; the area fits what is left and the sliders scroll up from below.
                    val areaMax = (maxHeight - 80.dp).coerceAtLeast(140.dp)
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) { Editor(areaMax) }
                }
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item("header") { Header(session.colour, onEdit = { entering = true }) }
                    item("recent") { Recent() }
                    items(sliderSets, key = { "sliders-" + it.first }) { (_, space) -> SliderSet(space, session.colour) }
                    item("formats") {
                        Spacer(Modifier.height(16.dp))
                        Text(stringResource(R.string.formats), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    itemsIndexed(formats, key = { _, f -> "format-" + f.label }) { i, f ->
                        if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        FormatRow(f.label, f.write(session.colour, formatOptions(p)))
                    }
                }
            }
            return@TabScaffold
        }
        Box(Modifier.fillMaxSize()) {
        // Upright on a tablet or an open foldable, the column stops at a width that still reads as one piece.
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = com.wasimaster.wmchroma.ui.common.sideGutter(room.width, 720.dp), end = com.wasimaster.wmchroma.ui.common.sideGutter(room.width, 720.dp), bottom = 24.dp)) {
            item("header") { Header(session.colour, onEdit = { entering = true }) }
            item("editor") { Column { Editor() } }
            item("recent") { Recent() }
            items(sliderSets, key = { "sliders-" + it.first }) { (_, space) -> SliderSet(space, session.colour) }
            item("formats") {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.formats), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            itemsIndexed(formats, key = { _, f -> "format-" + f.label }) { i, f ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                FormatRow(f.label, f.write(session.colour, formatOptions(p)))
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            headerGone,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically(),
        ) { MiniBar(session.colour) }
        }
    }
    if (entering) {
        ColourEntryDialog(
            initial = com.wasimaster.wmchroma.engine.format.Formats.Hex.write(session.committed),
            onDismiss = { entering = false },
            onColour = { session.commit(it); entering = false; haptics.confirm() },
        )
    }
}

/** The colour being edited, small, pinned over the top of the list while the header is out of view. */
@Composable
private fun MiniBar(colour: Colour) {
    val p = LocalHost.current.prefs
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Swatch(colour, Modifier.size(width = 56.dp, height = 32.dp), SquircleShape(10.dp))
            Text(
                com.wasimaster.wmchroma.engine.format.Formats.Hex.write(colour, formatOptions(p)),
                Modifier.padding(start = 12.dp).weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            GamutTag(colour)
        }
    }
}

/** The colour itself, large, with its hex, its name, where it fits and how it reads on white and black. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Header(colour: Colour, onEdit: () -> Unit) {
    val host = LocalHost.current
    val p = host.prefs
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    val name = nameOf(colour)
    val format = copyFormat(p)
    val text = format.write(colour, formatOptions(p))
    val hex = com.wasimaster.wmchroma.engine.format.Formats.Hex.write(colour, formatOptions(p))
    val spokenText = spoken(p, colour, name)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val outside = fits(colour) != Gamut.SRGB
        // The colour came from: a sliver beside the new one, tap to go back. The pair always
        // takes the same width, so nothing below moves when the sliver comes and goes.
        val old = host.session.old?.takeIf { it != colour }
        val oldLabel = old?.let { stringResource(R.string.previous_colour, com.wasimaster.wmchroma.engine.format.Formats.Hex.write(it)) }
        // A pick hands over: the colour that was showing shrinks into the old slot, the one
        // there slides out to the left, and the new colour comes in from the right.
        val shown = remember { arrayOf<Colour?>(colour) }
        val leaving = remember { mutableStateOf<Colour?>(null) }
        val t = remember { androidx.compose.animation.core.Animatable(1f) }
        val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
        val lastOld = remember { arrayOf<Colour?>(old) }
        LaunchedEffect(old) {
            val before = shown[0]
            leaving.value = lastOld[0]
            lastOld[0] = old
            if (old != null && old == before && !motion.still) {
                t.snapTo(0f)
                t.animateTo(1f, androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            }
            leaving.value = null
        }
        LaunchedEffect(colour) { shown[0] = colour }
        // The effect above starts only after this frame is drawn, so on the frame the pick lands
        // the handover's start is worked out here: without it that one frame would show the end
        // state, then jump back to the start and play, as if the two colours swapped.
        val pending = old != lastOld[0]
        val k = if (pending && old != null && old == shown[0] && !motion.still) 0f else t.value
        val sliver = 30.dp; val full = 132.dp
        fun lerp(a: androidx.compose.ui.unit.Dp, b: androidx.compose.ui.unit.Dp) = a + (b - a) * k
        Box(Modifier.size(width = full, height = 104.dp).coachTarget("pick-swatch").clip(SquircleShape(22.dp))) {
            val out = (if (pending) lastOld[0] else leaving.value)?.takeIf { k < 1f && it != old }
            if (out != null) Box(Modifier.offset(x = lerp(0.dp, -sliver)).width(sliver).fillMaxHeight().background(out.shown()))
            if (old != null) Box(
                Modifier.offset(x = lerp(sliver, 0.dp)).width(lerp(full - sliver, sliver)).fillMaxHeight().background(old.shown())
                    .clickable(onClickLabel = oldLabel) { if (host.session.colour == host.session.committed) host.session.undo() else host.session.commit(old) }
                    .semantics { contentDescription = oldLabel.orEmpty() },
            )
            SplitSwatch(
                colour, outside,
                Modifier
                    .offset(x = if (old != null) lerp(full, sliver) else 0.dp)
                    .width(if (old != null) full - sliver else full).fillMaxHeight()
                    .dropTarget("editor") { o, _ -> host.session.commit(o.colour) }
                    .combinedClickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, format.label), onLongClickLabel = stringResource(R.string.detail_title), onLongClick = { host.openDetail(colour) }) { copy(text); copies++; host.remember(colour, com.wasimaster.wmchroma.data.Source.EDITOR) },
                spokenText,
                square = old != null,
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hex,
                    Modifier.weight(1f, fill = false).combinedClickable(onClickLabel = stringResource(R.string.edit), onClick = onEdit),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.Edit, stringResource(R.string.entry_title), Modifier.size(20.dp)) }
                IconButton(onClick = { copy(text); copies++; host.remember(colour, com.wasimaster.wmchroma.data.Source.EDITOR) }, modifier = Modifier.size(36.dp)) { CopyGlyph(copies) }
            }
            Text(name ?: Describe.plain(colour), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            // One line that never wraps, so the header keeps its height whatever the tag says.
            Row(
                Modifier.height(30.dp).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GamutTag(colour)
                if (p[S.pickContrast] == "compact") ContrastChip(colour)
            }
        }
    }
    if (p[S.pickContrast] == "cards") ContrastStrip(colour)
}

/** The backgrounds the contrast readout measures against, as chosen in settings. */
@Composable
private fun contrastBackgrounds(): List<Colour> {
    val p = LocalHost.current.prefs
    val surface = MaterialTheme.colorScheme.surface
    return when (p[S.contrastBg]) {
        "white" -> listOf(Colour.White)
        "black" -> listOf(Colour.Black)
        "surface" -> listOf(Colour.fromArgb(surface.toArgb()))
        else -> listOf(Colour.White, Colour.Black)
    }
}

/**
 * The contrast readout as one small chip: "Aa" and its ratio for one pairing at a time, the
 * colour as text on white, on black, then white and black text on the colour. A tap moves to the
 * next pairing, sliding the new one in.
 */
@Composable
private fun ContrastChip(c: Colour) {
    val p = LocalHost.current.prefs
    val haptics = rememberHaptics()
    var mode by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val apcaOnly = p[S.contrastMethod] == "apca"
    val pairs = listOf(c to Colour.White, c to Colour.Black, Colour.White to c, Colour.Black to c)
    val words = listOf(R.string.aa_on_white, R.string.aa_on_black, R.string.aa_white_on, R.string.aa_black_on)
    val (fg, bg) = pairs[mode]
    val wcag = Contrast.wcag(fg, bg)
    val apca = kotlin.math.abs(Contrast.apca(fg, bg))
    val pass = if (apcaOnly) apca >= 60 else wcag >= 4.5
    val value = if (apcaOnly) "Lc ${apca.toInt()}" else "%.1f".format(java.util.Locale.ROOT, kotlin.math.floor(wcag * 10) / 10)
    val said = stringResource(R.string.aa_said, stringResource(words[mode]), value, stringResource(if (pass) R.string.aa_pass else R.string.aa_fail))
    androidx.compose.animation.AnimatedContent(
        mode,
        transitionSpec = {
            (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(160)) { it } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160))) togetherWith
                (androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(160)) { -it } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)))
        },
        label = "aa",
        modifier = Modifier.coachTarget("pick-aa").clip(SquircleShape(8.dp))
            .clickable(onClickLabel = stringResource(R.string.aa_next)) { mode = (mode + 1) % pairs.size; haptics.tick() }
            .clearAndSetSemantics { contentDescription = said },
    ) { m ->
        val (f, b) = pairs[m]
        val w = Contrast.wcag(f, b)
        val a = kotlin.math.abs(Contrast.apca(f, b))
        val ok = if (apcaOnly) a >= 60 else w >= 4.5
        val v = if (apcaOnly) "Lc ${a.toInt()}" else "%.1f".format(java.util.Locale.ROOT, kotlin.math.floor(w * 10) / 10)
        val bf = b.shown()
        Row(
            Modifier.background(bf, SquircleShape(8.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Aa", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = f.shown())
            Spacer(Modifier.width(6.dp))
            Text(
                v, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", textDecoration = if (ok) null else androidx.compose.ui.text.style.TextDecoration.LineThrough),
                color = com.wasimaster.wmchroma.ui.kit.contentOn(bf),
            )
        }
    }
}

/**
 * The colour, and when it lies outside sRGB, its right half shows what hex and rgb() will give:
 * the nearest colour inside sRGB. Side by side, the loss can be judged before copying.
 */
@Composable
private fun SplitSwatch(colour: Colour, outside: Boolean, modifier: Modifier, label: String, square: Boolean = false) {
    // Square-edged when it sits beside the old colour: the pair is rounded as one.
    val shape = if (square) androidx.compose.ui.graphics.RectangleShape else SquircleShape(22.dp)
    Box(modifier) {
        Swatch(colour, Modifier.matchParentSize(), shape, label = label)
        if (outside) {
            val clipped = colour.mapped(Gamut.SRGB).shown()
            Box(Modifier.matchParentSize().clip(shape)) {
                Canvas(Modifier.matchParentSize()) {
                    drawRect(clipped, topLeft = androidx.compose.ui.geometry.Offset(size.width / 2, 0f), size = androidx.compose.ui.geometry.Size(size.width / 2, size.height))
                }
                Text(
                    "sRGB", Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    style = MaterialTheme.typography.labelSmall, color = com.wasimaster.wmchroma.ui.kit.contentOn(clipped),
                )
            }
        }
    }
}

@Composable
private fun GamutTag(c: Colour) {
    val host = LocalHost.current
    val g = fits(c)
    // What the split swatch means, on tap: said in a message, so the header never changes height
    // as a drag crosses the sRGB edge (which moved the plane under the finger and made it flicker).
    val note = stringResource(R.string.outside_note)
    val text = stringResource(
        when (g) {
            Gamut.SRGB -> R.string.gamut_srgb
            Gamut.DISPLAY_P3 -> R.string.gamut_p3
            Gamut.REC2020 -> R.string.gamut_2020
            null -> R.string.gamut_none
        },
    )
    val cc = LocalChromaColors.current
    val warn = g != Gamut.SRGB
    Text(
        text,
        Modifier.clip(SquircleShape(8.dp)).background(if (warn) cc.warn.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (warn) Modifier.clickable { host.say(note) } else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (warn) cc.warn else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** "Aa" in the colour on the backgrounds the person chose, with the measure they chose. */
@Composable
private fun ContrastStrip(c: Colour) {
    val p = LocalHost.current.prefs
    val bgs = contrastBackgrounds()
    val method = p[S.contrastMethod]
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (bg in bgs) {
            val wcag = Contrast.wcag(c, bg)
            val apca = Contrast.apca(c, bg)
            val cc = LocalChromaColors.current
            val pass = when (method) {
                "apca" -> kotlin.math.abs(apca) >= 60
                else -> wcag >= 4.5
            }
            val wcagLine = if (method != "apca") Contrast.wcagText(wcag) + " " + Contrast.wcagLevel(wcag) else null
            val apcaLine = if (method != "wcag") "Lc " + kotlin.math.abs(apca).toInt() else null
            val ink = if (bg.oklch.c1 > 0.5) androidx.compose.ui.graphics.Color(0xFF222222) else androidx.compose.ui.graphics.Color(0xFFEEEEEE)
            Row(
                Modifier.weight(1f).clip(SquircleShape(12.dp)).background(bg.shown()).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Aa", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = c.shown())
                Spacer(Modifier.width(10.dp))
                // One measure per line: side by side they overflow a half-width chip.
                Column(Modifier.weight(1f)) {
                    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                    for (line in listOfNotNull(wcagLine, apcaLine)) Text(line, style = style, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(6.dp))
                Canvas(Modifier.size(8.dp)) { drawCircle(if (pass) cc.pass else cc.fail) }
            }
        }
    }
}

/**
 * The ways to pick, in the order the chips show them: the familiar ones first, the specialist
 * planes last. Each brings the sliders of its own model; the grid brings none.
 */
internal enum class Picker(val id: String, @androidx.annotation.StringRes val label: Int, val plane: Plane?, val space: Space?) {
    WHEEL("wheel", R.string.p_wheel, null, Space.HSV),
    SQUARE("hsv", R.string.p_square, Plane.HSV, Space.HSV),
    SPECTRUM("spectrum", R.string.p_spectrum, Plane.SPECTRUM, Space.HSL),
    GRID("grid", R.string.p_grid, null, null),
    RGB("rgb", R.string.p_rgb, null, Space.SRGB),
    HSL("hsl", R.string.p_hsl, Plane.HSL, Space.HSL),
    OKLCH("oklch", R.string.p_oklch, Plane.OKLCH, Space.OKLCH),
    LCH("lch", R.string.p_lch, Plane.LCH, Space.LCH),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: WHEEL
    }
}

@Composable
private fun Editor(areaMaxHeight: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified) {
    val session = LocalHost.current.session
    PickerPanel(session.colour, session.committed, session.hue, onHue = { session.hue = it }, onPreview = { session.preview(it) }, onCommit = { session.commit(it) }, tour = true, areaMaxHeight = areaMaxHeight)
}

/**
 * Pick's picker on its own: the chips for the way to pick, its area and its sliders, working on
 * [colour] (with [committed] as the colour before a drag, for the hue detents). Used by Pick and
 * by the Lab's colour chooser, so both pick the same way. [aspect] sets the area's shape.
 */
@Composable
fun PickerPanel(
    colour: Colour,
    committed: Colour,
    hue: Double,
    onHue: (Double) -> Unit,
    onPreview: (Colour) -> Unit,
    onCommit: (Colour) -> Unit,
    aspect: Float = 1.2f,
    tour: Boolean = false,
    areaMaxHeight: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
) {
    val host = LocalHost.current
    val p = host.prefs
    val haptics = rememberHaptics()
    val picker = Picker.of(p[S.model])
    val describe: (Colour) -> String = { Describe.plain(it) }
    com.wasimaster.wmchroma.ui.common.ChipRow(Modifier.padding(vertical = 4.dp).then(if (tour) Modifier.coachTarget("picker-chips") else Modifier), padding = 12.dp) {
        for (pk in Picker.entries) {
            FilterChip(selected = pk == picker, onClick = { if (pk != picker) { p[S.model] = pk.id; haptics.tick() } }, label = { Text(stringResource(pk.label)) })
        }
    }
    // Every picker's area has the same shape, so switching between them moves nothing below.
    // Where height is short (a phone on its side), the area is held to [areaMaxHeight] and centred.
    val area = (if (areaMaxHeight == androidx.compose.ui.unit.Dp.Unspecified) Modifier else Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = areaMaxHeight * aspect + 32.dp))
        .padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(aspect).then(if (tour) Modifier.coachTarget("pick-area") else Modifier)
    val plane = picker.plane
    when {
        plane != null -> PlaneView(
            plane = plane, hue = plane.fixedOf(colour, hue), colour = colour,
            words = PlaneWords(
                stringResource(R.string.plane_name), stringResource(R.string.plane_lighter), stringResource(R.string.plane_darker),
                stringResource(R.string.plane_more), stringResource(R.string.plane_less),
            ),
            describe = describe, modifier = area,
            showFence = p[S.fence], useP3 = p[S.fenceP3],
            onChange = onPreview,
            onCommit = onCommit,
        )
        picker == Picker.WHEEL -> WheelView(
            colour = colour, fallbackHue = hue,
            words = WheelWords(stringResource(R.string.wheel_name), stringResource(R.string.plane_more), stringResource(R.string.plane_less), stringResource(R.string.wheel_hue_up), stringResource(R.string.wheel_hue_down)),
            describe = describe, modifier = area,
            onChange = onPreview,
            onCommit = onCommit,
        )
        picker == Picker.GRID -> GridPicker(colour, describe, area) { onCommit(it) }
    }
    if (picker != Picker.RGB) Spacer(Modifier.height(8.dp))
    val tray by com.wasimaster.wmchroma.ui.common.rememberQuery(emptyList<com.wasimaster.wmchroma.data.Swatch>()) { it.swatches(it.trayId) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        // One set of sliders, for the model of the picker above, in that model's own order:
        // H S V under the square, L C H under OKLCH. Other models' sets are opt-in, in settings.
        picker.space?.let { space ->
            val inSpace = colour.to(space).let { s -> if (space.hueIndex >= 0 && s[space.hueIndex].isNaN()) s.with(space.hueIndex, hue) else s }
            val anchorHue = if (space.hueIndex >= 0) committed.to(space)[space.hueIndex].takeIf { !it.isNaN() } ?: hue else 0.0
            val detents = remember(p[S.detents], p[S.detentStep], space, anchorHue, tray) {
                if (!p[S.detents] || space.hueIndex < 0) emptyList() else hueDetents(space, p[S.detentStep], anchorHue, tray.map { it.colour })
            }
            for (i in 0..2) {
                val isHue = i == space.hueIndex
                ChannelSlider(
                    inSpace, i, space.channels[i].id.take(1).uppercase(), channelText(space, i, inSpace[i], p[S.precision]),
                    detents = if (isHue) detents else emptyList(), detentPull = if (isHue) 3.0 else 0.0,
                    trackColour = if (isHue) hueTrack(space, inSpace) else inSpace,
                    scale = com.wasimaster.wmchroma.ui.common.channelScale(space, i),
                    onChange = { c -> if (isHue) onHue(c[i]); onPreview(c) },
                    onCommit = { c -> if (isHue) onHue(c[i]); onCommit(c) },
                )
            }
        }
        // Opacity is out of the way until asked for, or until the colour is see-through.
        if (p[S.showAlpha] || colour.alpha < 0.999) {
            ChannelSlider(
                colour, 3, stringResource(R.string.ch_alpha), channelText(colour.space, 3, colour.alpha),
                onChange = onPreview, onCommit = onCommit,
            )
        }
    }
}

/** The colours most recently picked, kept, copied or captured, newest first: one tap to use again. */
@Composable
private fun Recent() {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val recent by com.wasimaster.wmchroma.ui.common.rememberQuery(emptyList<com.wasimaster.wmchroma.data.HistoryItem>()) { it.history(40) }
    val colours = remember(recent) { recent.map { it.colour }.distinctBy { com.wasimaster.wmchroma.engine.format.Formats.Hex.write(it) }.take(12) }
    if (colours.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(stringResource(R.string.recent_colours), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in colours) {
                val label = "${Describe.plain(c)}, ${com.wasimaster.wmchroma.engine.format.Formats.Hex.write(c)}"
                Swatch(
                    c,
                    Modifier.size(40.dp).clickable { haptics.click(); host.session.commit(c) }.semantics { contentDescription = label },
                    SquircleShape(12.dp),
                )
            }
        }
    }
}

/**
 * Where the hue thumb settles: even steps round the circle, the harmony partners of the colour
 * as it was before the drag (opposite, a third and a twelfth of the way round), and the hues
 * already in the tray. Hues within two degrees of one another count once.
 */
private fun hueDetents(space: Space, step: Int, anchor: Double, tray: List<Colour>): List<Double> {
    val even = (0 until 360 step step.coerceAtLeast(1)).map { it.toDouble() }
    val partners = listOf(180.0, 120.0, 240.0, 30.0, 330.0).map { (anchor + it).mod(360.0) }
    val held = tray.mapNotNull { c -> c.to(space)[space.hueIndex].takeIf { !it.isNaN() && !isAchromatic(c) } }
    val all = (even + partners + held).sorted()
    val out = ArrayList<Double>()
    for (h in all) if (out.isEmpty() || h - out.last() > 2.0) out += h
    return out + 360.0
}

/**
 * The colour a hue track is drawn at: the current one, pulled into a band where hues can be
 * told apart. Near black, white or grey every hue looks the same, and the track would be one flat
 * colour that says nothing about where the thumb goes.
 */
private fun hueTrack(space: Space, c: Colour): Colour = when (space) {
    Space.OKLCH -> c.with(0, c[0].coerceIn(0.45, 0.85)).with(1, c[1].coerceAtLeast(0.09))
    Space.LCH -> c.with(0, c[0].coerceIn(45.0, 85.0)).with(1, c[1].coerceAtLeast(35.0))
    // Capped at 1 too: a colour beyond sRGB has HSV or HSL saturation above 1, and the track
    // would turn black for the hues where that pushes a channel below zero.
    Space.HSV -> c.with(1, c[1].coerceIn(0.45, 1.0)).with(2, c[2].coerceIn(0.6, 1.0))
    Space.HSL -> c.with(1, c[1].coerceIn(0.45, 1.0)).with(2, c[2].coerceIn(0.35, 0.75))
    else -> c
}

/** Three sliders for one space, each track showing what its coordinate would do. */
@Composable
private fun SliderSet(space: Space, colour: Colour) {
    val session = LocalHost.current.session
    val p = LocalHost.current.prefs
    val c = colour.to(space).let { s -> if (space.hueIndex >= 0 && s[space.hueIndex].isNaN()) s.with(space.hueIndex, session.hue) else s }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp).animateContentSize()) {
        Text(space.label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        for (i in 0..2) {
            val ch = space.channels[i]
            ChannelSlider(
                c, i, ch.label.take(1).let { if (space == Space.OKLCH || space == Space.LCH || space == Space.HCT) ch.id.uppercase() else it }, channelText(space, i, c[i], p[S.precision]),
                scale = com.wasimaster.wmchroma.ui.common.channelScale(space, i),
                onChange = { session.preview(it) }, onCommit = { session.commit(it) },
            )
        }
    }
}
