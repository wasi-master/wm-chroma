package com.wasimaster.wmchroma.ui.pick

import android.content.ClipDescription
import android.content.ClipboardManager
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.semantics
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
        val modelSpace = Plane.of(p[S.model]).space
        val sliderSets = SLIDER_SPACES.filter { it.first in p[S.sliders] && it.second != modelSpace }
        val list = rememberLazyListState()
        // Once the big swatch has scrolled away, a slim bar keeps the colour being edited in view.
        val headerGone by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
        Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            item("header") { Header(session.colour, onEdit = { entering = true }) }
            item("editor") { Column { Editor() } }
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
        SplitSwatch(
            colour, outside,
            Modifier
                .size(width = 132.dp, height = 104.dp)
                .dropTarget("editor") { o, _ -> host.session.commit(o.colour) }
                .combinedClickable(role = Role.Button, onClickLabel = stringResource(R.string.copy_value, format.label), onLongClickLabel = stringResource(R.string.detail_title), onLongClick = { host.openDetail(colour) }) { copy(text); copies++; host.remember(colour, com.wasimaster.wmchroma.data.Source.EDITOR) },
            spokenText,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hex,
                    Modifier.weight(1f, fill = false).combinedClickable(onClickLabel = stringResource(R.string.edit), onClick = onEdit),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
                IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.entry_title), Modifier.size(20.dp)) }
            }
            Text(name ?: Describe.plain(colour), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GamutTag(colour)
                IconButton(onClick = { copy(text); copies++; host.remember(colour, com.wasimaster.wmchroma.data.Source.EDITOR) }, modifier = Modifier.size(36.dp)) { CopyGlyph(copies) }
            }

        }
    }
    ContrastStrip(colour)
}

/**
 * The colour, and when it lies outside sRGB, its right half shows what hex and rgb() will give:
 * the nearest colour inside sRGB. Side by side, the loss can be judged before copying.
 */
@Composable
private fun SplitSwatch(colour: Colour, outside: Boolean, modifier: Modifier, label: String) {
    val shape = SquircleShape(22.dp)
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
    val surface = MaterialTheme.colorScheme.surface
    val bgs = when (p[S.contrastBg]) {
        "white" -> listOf(Colour.White)
        "black" -> listOf(Colour.Black)
        "surface" -> listOf(Colour.fromArgb(surface.toArgb()))
        else -> listOf(Colour.White, Colour.Black)
    }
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

@Composable
private fun Editor() {
    val host = LocalHost.current
    val p = host.prefs
    val session = host.session
    val colour = session.colour
    val plane = Plane.of(p[S.model])
    val hue = com.wasimaster.wmchroma.ui.pickers.hueOn(plane, colour, session.hue)
    val words = PlaneWords(
        stringResource(R.string.plane_name), stringResource(R.string.plane_lighter), stringResource(R.string.plane_darker),
        stringResource(R.string.plane_more), stringResource(R.string.plane_less),
    )
    val describe: (Colour) -> String = { Describe.plain(it) }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // The familiar squares first; OKLCH and CIE LCH are there for those who want them.
        for (pl in listOf(Plane.HSV, Plane.HSL, Plane.OKLCH, Plane.LCH)) {
            FilterChip(selected = pl == plane, onClick = { p[S.model] = pl.id }, label = { Text(stringResource(planeLabel(pl))) })
        }
    }
    PlaneView(
        plane = plane, hue = hue, colour = colour, words = words, describe = describe,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1.2f),
        showFence = p[S.fence], useP3 = p[S.fenceP3],
        onChange = { session.preview(it) },
        onCommit = { session.commit(it) },
    )
    Spacer(Modifier.height(8.dp))
    val inPlane = colour.to(plane.space).let { s -> if (s[plane.space.hueIndex].isNaN()) s.with(plane.space.hueIndex, hue) else s }
    val tray by com.wasimaster.wmchroma.ui.common.rememberQuery(emptyList<com.wasimaster.wmchroma.data.Swatch>()) { it.swatches(it.trayId) }
    val anchorHue = hueOn(plane, session.committed, session.hue)
    val detents = remember(p[S.detents], p[S.detentStep], plane, anchorHue, tray) {
        if (!p[S.detents]) emptyList() else hueDetents(plane, p[S.detentStep], anchorHue, tray.map { it.colour })
    }
    // One set of sliders, for the model chosen above, in that model's own order: H S V under the
    // square, L C H under OKLCH. Then alpha. Other models' sliders are opt-in, in settings.
    val space = plane.space
    Column(Modifier.padding(horizontal = 16.dp)) {
        for (i in 0..2) {
            val isHue = i == space.hueIndex
            ChannelSlider(
                inPlane, i, space.channels[i].id.take(1).uppercase(), channelText(space, i, inPlane[i], p[S.precision]),
                detents = if (isHue) detents else emptyList(), detentPull = if (isHue) 3.0 else 0.0,
                trackColour = if (isHue) hueTrack(plane, inPlane) else inPlane,
                onChange = { c -> if (isHue) session.hue = c[i]; session.preview(c) },
                onCommit = { c -> if (isHue) session.hue = c[i]; session.commit(c) },
            )
        }
        ChannelSlider(
            inPlane, 3, stringResource(R.string.ch_alpha), channelText(space, 3, colour.alpha),
            onChange = { session.preview(it) }, onCommit = { session.commit(it) },
        )
    }
}

/**
 * Where the hue thumb settles: even steps round the circle, the harmony partners of the colour
 * as it was before the drag (opposite, a third and a twelfth of the way round), and the hues
 * already in the tray. Hues within two degrees of one another count once.
 */
private fun hueDetents(plane: Plane, step: Int, anchor: Double, tray: List<Colour>): List<Double> {
    val even = (0 until 360 step step.coerceAtLeast(1)).map { it.toDouble() }
    val partners = listOf(180.0, 120.0, 240.0, 30.0, 330.0).map { (anchor + it).mod(360.0) }
    val held = tray.mapNotNull { c -> c.to(plane.space)[plane.space.hueIndex].takeIf { !it.isNaN() && !isAchromatic(c) } }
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
private fun hueTrack(plane: Plane, c: Colour): Colour = when (plane) {
    Plane.OKLCH -> c.with(0, c[0].coerceIn(0.45, 0.85)).with(1, c[1].coerceAtLeast(0.09))
    Plane.LCH -> c.with(0, c[0].coerceIn(45.0, 85.0)).with(1, c[1].coerceAtLeast(35.0))
    // Capped at 1 too: a colour beyond sRGB has HSV or HSL saturation above 1, and the track
    // would turn black for the hues where that pushes a channel below zero.
    Plane.HSV -> c.with(1, c[1].coerceIn(0.45, 1.0)).with(2, c[2].coerceIn(0.6, 1.0))
    Plane.HSL -> c.with(1, c[1].coerceIn(0.45, 1.0)).with(2, c[2].coerceIn(0.35, 0.75))
}

private fun planeLabel(p: Plane) = when (p) {
    Plane.OKLCH -> R.string.m_oklch
    Plane.HSV -> R.string.m_hsv
    Plane.HSL -> R.string.m_hsl
    Plane.LCH -> R.string.m_lch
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
                onChange = { session.preview(it) }, onCommit = { session.commit(it) },
            )
        }
    }
}
