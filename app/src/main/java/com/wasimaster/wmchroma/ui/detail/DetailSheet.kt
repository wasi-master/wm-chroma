package com.wasimaster.wmchroma.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.Pending
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.ReferenceColour
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Scale
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.Named
import com.wasimaster.wmchroma.ui.DetailTarget
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.FormatRow
import com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog
import com.wasimaster.wmchroma.ui.common.fits
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.shareText
import com.wasimaster.wmchroma.ui.common.shownFormats
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Image
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Share
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * One colour, everything about it: every format a tap from the clipboard, its nearest names
 * and library matches, where it fits, how it reads, its scale and harmonies, and the saved
 * colours like it. Drawn in the window itself (not a dialog window) so the tray and drags
 * stay live above it. Drag it down or press back to close.
 */
@Composable
fun DetailSheet() {
    val host = LocalHost.current
    val motion = LocalMotion.current
    val target = host.detail
    // Keep the last target while the sheet slides away.
    var shown by remember { mutableStateOf<DetailTarget?>(null) }
    if (target != null) shown = target
    BackHandler(enabled = target != null) { host.closeDetail() }
    AnimatedVisibility(target != null, enter = fadeIn(motion.fadeIn()), exit = fadeOut(motion.fadeOut())) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
            ) { host.closeDetail() },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val maxH = maxHeight * 0.9f
        AnimatedVisibility(
            target != null,
            enter = slideInVertically(motion.glide()) { it } + fadeIn(motion.fadeIn()),
            exit = slideOutVertically(motion.glide()) { it } + fadeOut(motion.fadeOut()),
        ) {
            shown?.let { t -> Sheet(t, maxH) }
        }
    }
}

@Composable
private fun Sheet(t: DetailTarget, maxH: androidx.compose.ui.unit.Dp) {
    val host = LocalHost.current
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val offset = remember(t) { Animatable(0f) }
    val density = LocalDensity.current
    val closeAt = with(density) { 120.dp.toPx() }
    val title = stringResource(R.string.detail_title)
    Column(
        Modifier
            // A sheet stops at 640dp, as Material's do: past that it reads as a strip, not a sheet.
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .heightIn(max = maxH)
            .offset { IntOffset(0, offset.value.roundToInt()) }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .semantics { paneTitle = title }
            .navigationBarsPadding(),
    ) {
        // The handle and header follow the finger down; let go past the line and the sheet closes.
        Column(
            Modifier.fillMaxWidth().draggable(
                rememberDraggableState { d -> scope.launch { offset.snapTo((offset.value + d).coerceAtLeast(0f)) } },
                Orientation.Vertical,
                onDragStopped = { v ->
                    if (offset.value > closeAt || v > 1800f) host.closeDetail() else offset.animateTo(0f, motion.release())
                },
            ),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant))
            }
            Head(t)
        }
        Body(t)
    }
}

@Composable
private fun Head(t: DetailTarget) {
    val host = LocalHost.current
    val p = host.prefs
    val names = rememberNames()
    val c = t.colour
    val name = remember(names, c) { names?.nearest(c)?.firstOrNull()?.name }
    val motion = LocalMotion.current
    val grow = remember(t) { Animatable(0.85f) }
    LaunchedEffect(t) { grow.animateTo(1f, motion.lively()) }
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Swatch(c, Modifier.size(76.dp).scale(grow.value), SquircleShape(18.dp), label = spoken(p, c, name))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(Formats.Hex.write(c, formatOptions(p)), style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium))
            Text(name ?: Describe.plain(c), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(gamutText(c)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { host.closeDetail() }) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
    }
}

private fun gamutText(c: Colour) = when (fits(c)) {
    com.wasimaster.wmchroma.engine.Gamut.SRGB -> R.string.detail_in_srgb
    com.wasimaster.wmchroma.engine.Gamut.DISPLAY_P3 -> R.string.detail_in_p3
    else -> R.string.detail_wider
}

@Composable
private fun Body(t: DetailTarget) {
    val host = LocalHost.current
    val p = host.prefs
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val c = t.colour
    var saving by remember { mutableStateOf(false) }
    val names = rememberNames()
    val o = formatOptions(p)
    val removed = stringResource(R.string.removed)
    val added = stringResource(R.string.tray_added)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { host.session.commit(c); host.closeDetail(); Wiring.pending.value = Pending.Go("pick") }) {
                Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.detail_edit))
            }
            OutlinedButton(onClick = { host.copy(Formats.Hex.write(c, o)); haptics.confirm() }) {
                Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.copy))
            }
            com.wasimaster.wmchroma.ui.common.TrayButton({ listOf(c) }, after = { haptics.click() }) { click ->
                OutlinedButton(onClick = click) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.tray_add_short))
                }
            }
            OutlinedButton(onClick = { saving = true }) {
                Icon(Icons.Outlined.LibraryAdd, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.save))
            }
            OutlinedButton(onClick = { shareText(context, shownFormats(p, names ?: com.wasimaster.wmchroma.engine.names.Names.Empty).joinToString("\n") { "${it.label}: ${it.write(c, o)}" }) }) {
                Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.share))
            }
            OutlinedButton(onClick = {
                val named = names?.nearest(c)?.firstOrNull()?.name
                val card = com.wasimaster.wmchroma.ui.files.colourCard(c, named)
                com.wasimaster.wmchroma.ui.files.shareFile(context, com.wasimaster.wmchroma.ui.files.OutFile("colour-" + Formats.Hex.write(c).drop(1) + ".png", "image/png", card), named ?: Formats.Hex.write(c))
                haptics.click()
            }) {
                Icon(Icons.Outlined.Image, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.share_card))
            }
            if (t.swatchId != null) OutlinedButton(onClick = { host.closeDetail(); host.change(removed) { host.store.deleteSwatch(t.swatchId) } }) {
                Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.delete))
            }
        }
        Section(R.string.formats)
        for ((i, f) in shownFormats(p, names ?: com.wasimaster.wmchroma.engine.names.Names.Empty).withIndex()) {
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            FormatRow(f.label, f.write(c, o))
        }
        Contrasts(c)
        ScaleRow(c)
        Harmonies(c)
        Names(c)
        Similar(c, t.swatchId)
    }
    if (saving) SaveToPaletteDialog(listOf(c)) { saving = false }
}

@Composable
private fun Section(title: Int) {
    Text(stringResource(title), Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Contrasts(c: Colour) {
    Section(R.string.detail_contrast)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (bg in listOf(Colour.White, Colour.Black)) {
            val w = Contrast.wcag(c, bg)
            val a = Contrast.apca(c, bg)
            Column(Modifier.weight(1f).clip(SquircleShape(14.dp)).background(bg.shown()).padding(12.dp)) {
                Text("Aa", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold), color = c.shown())
                val ink = if (bg == Colour.White) Color(0xFF222222) else Color(0xFFEEEEEE)
                Text("${Contrast.wcagText(w)} · ${Contrast.wcagLevel(w)}", style = MaterialTheme.typography.labelLarge, color = ink)
                Text("${Contrast.wcagLevel(w, large = true)} large · Lc ${kotlin.math.abs(a).toInt()}", style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
private fun ScaleRow(c: Colour) {
    val host = LocalHost.current
    val steps = remember(c) { Scale.tailwind(c) }
    Section(R.string.detail_scale)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (s in steps) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Swatch(s.colour, Modifier.fillMaxWidth().height(if (s.isBase) 48.dp else 40.dp).clickable { host.openDetail(s.colour) }, SquircleShape(8.dp))
                Text(s.name, style = MaterialTheme.typography.labelSmall, color = if (s.isBase) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Harmonies(c: Colour) {
    val host = LocalHost.current
    Section(R.string.detail_harmonies)
    for ((rule, label) in listOf(Rule.COMPLEMENTARY to R.string.r_complementary, Rule.ANALOGOUS to R.string.r_analogous, Rule.TRIADIC to R.string.r_triadic, Rule.SPLIT to R.string.r_split)) {
        val list = remember(c, rule) { Harmony.of(c, rule) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.width(112.dp), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (h in list) Swatch(h, Modifier.weight(1f).height(32.dp).clickable { host.openDetail(h) }, SquircleShape(8.dp))
            }
        }
    }
}

@Composable
private fun Names(c: Colour) {
    val host = LocalHost.current
    val names = rememberNames() ?: return
    val near: List<Named> = remember(names, c) { names.nearest(c, 5) }
    val refs by rememberQuery(emptyList<ReferenceColour>(), c) { it.nearestReference(c, 5) }
    if (near.isEmpty() && refs.isEmpty()) return
    Section(R.string.detail_names)
    for (n in near) NearRow(n.name, null, n.colour, Difference.de2000(c, n.colour)) { host.openDetail(n.colour) }
    for (r in refs) NearRow(r.name, "${r.library}${if (r.code.isNotEmpty()) " · " + r.code else ""}", r.colour, Difference.de2000(c, r.colour)) { host.openDetail(r.colour) }
}

@Composable
private fun NearRow(name: String, sub: String?, colour: Colour, de: Double, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Swatch(colour, Modifier.size(32.dp), SquircleShape(8.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("ΔE ${"%.1f".format(java.util.Locale.ROOT, de)}", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Similar(c: Colour, self: Long?) {
    val host = LocalHost.current
    val list by rememberQuery(emptyList<Swatch>(), c) { it.similar(c, 13).filter { s -> s.id != self }.take(12) }
    if (list.isEmpty()) return
    Section(R.string.detail_similar)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (s in list) Swatch(s.colour, Modifier.size(40.dp).clickable { host.openDetail(s.colour, s.id) }, SquircleShape(10.dp))
    }
}
