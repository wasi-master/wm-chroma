package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.ui.common.coachTarget
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.common.CodeBlock
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.m3.M3
import com.wasimaster.wmchroma.engine.m3.Role
import com.wasimaster.wmchroma.engine.m3.Scheme
import com.wasimaster.wmchroma.engine.m3.Variant
import com.wasimaster.wmchroma.formats.ThemeCode
import com.wasimaster.wmchroma.formats.ThemeFormat
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.common.wallpaperSeed
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.toColorScheme
import androidx.compose.runtime.rememberCoroutineScope
import com.wasimaster.wmchroma.shell.SecureSettings
import com.wasimaster.wmchroma.shell.SystemColours
import com.wasimaster.wmchroma.ui.common.openSystemSettings
import com.wasimaster.wmchroma.ui.common.rememberShellReady
import com.wasimaster.wmchroma.PhoneColoursNotice
import com.wasimaster.wmchroma.Wiring
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.launch
import com.wasimaster.wmchroma.ui.kit.Corners

/**
 * A whole Material 3 colour scheme from one seed: the editor's colour, the tray's first colour
 * or the wallpaper. Each variant in light and dark, at three contrast levels, with sample
 * components drawn in it and code to paste.
 */
@Composable
fun ThemeScreen(onBack: () -> Unit, from0: String = "base") {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val lab = host.lab
    val wallpaper = remember { wallpaperSeed(context) }
    var from by rememberSaveable { mutableStateOf(from0) }
    var variantName by rememberSaveable { mutableStateOf(Variant.TONAL_SPOT.name) }
    var dark by rememberSaveable { mutableStateOf(false) }
    var contrast by rememberSaveable { mutableFloatStateOf(0f) }
    var format by rememberSaveable { mutableStateOf(ThemeFormat.COMPOSE_THEME.id) }
    val seeds = listOfNotNull(
        Triple("base", R.string.theme_from_base, lab.base),
        lab.set.firstOrNull()?.let { Triple("set", R.string.theme_from_set, it) },
        wallpaper?.let { Triple("wallpaper", R.string.theme_from_wallpaper, Colour.fromArgb(it)) },
    )
    val seedColour: Colour = seeds.firstOrNull { it.first == from }?.third ?: lab.base
    val seed = seedColour.toArgb()
    val variant = Variant.valueOf(variantName)
    // From the Lab's colours: three of them lead, primary, secondary and tertiary, each keeping
    // its own hue, so a whole palette (from the generator, say) shapes the theme.
    val trio = remember(lab.set.toList()) { themeTrio(lab.set.toList()) }
    val fromSet = from == "set" && trio.isNotEmpty()
    fun build(v: Variant, dk: Boolean, ct: Double) =
        if (fromSet) M3.schemeFrom(trio[0].toArgb(), trio.getOrNull(1)?.toArgb(), trio.getOrNull(2)?.toArgb(), v, dk, ct) else M3.scheme(seed, v, dk, ct)
    val light = remember(seed, variant, contrast, fromSet, trio) { build(variant, false, contrast.toDouble()) }
    val darkS = remember(seed, variant, contrast, fromSet, trio) { build(variant, true, contrast.toDouble()) }
    // Each style's three key colours for this seed, so its chip shows what it does.
    val previews = remember(seed, dark, fromSet, trio) { Variant.entries.associateWith { v -> build(v, dark, 0.0).let { sc -> listOf(sc[Role.PRIMARY], sc[Role.SECONDARY], sc[Role.TERTIARY]) } } }
    val shown = if (dark) darkS else light
    val name = Formats.Hex.write(seedColour).removePrefix("#")
    val saved = stringResource(R.string.theme_saved)
    val title = stringResource(R.string.theme_palette_name, Formats.Hex.write(seedColour))
    LabScaffold(stringResource(R.string.tool_theme), onBack, guide = THEME_GUIDE, tour = THEME_TOUR, base = true) {
        val choices: @Composable () -> Unit = {
            Text(stringResource(R.string.theme_seed), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChipRow(Modifier.padding(vertical = 4.dp).coachTarget("theme-seed")) {
                for ((id, label, c) in seeds) FilterChip(
                    from == id, { from = id; haptics.tick() },
                    label = { Text(stringResource(label)) },
                    leadingIcon = {
                        if (id == "set") Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                            for (t in trio) Box(Modifier.size(14.dp).clip(CircleShape).background(t.shown()).border(1.dp, MaterialTheme.colorScheme.surface, CircleShape))
                        } else Box(Modifier.size(18.dp).clip(CircleShape).background(c.shown()).border(1.dp, Color.Black.copy(alpha = 0.15f), CircleShape))
                    },
                )
            }
            Text(stringResource(R.string.theme_style), Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChipRow(Modifier.padding(vertical = 4.dp).coachTarget("theme-style")) {
                for (v in Variant.entries) FilterChip(
                    variant == v, { haptics.tick(); variantName = v.name },
                    label = { Text(stringResource(variantLabel(v))) },
                    leadingIcon = {
                        Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                            for (argb in previews.getValue(v)) Box(Modifier.size(14.dp).clip(CircleShape).background(Color(argb)).border(1.dp, MaterialTheme.colorScheme.surface, CircleShape))
                        }
                    },
                )
            }
            // One switch, label and all: the row is what TalkBack and a tap both toggle.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(dark, role = androidx.compose.ui.semantics.Role.Switch) { dark = it; haptics.click() }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.theme_dark), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(dark, null)
            }
            val level = stringResource(when { contrast < -0.25f -> R.string.theme_contrast_reduced; contrast > 0.75f -> R.string.theme_contrast_high; contrast > 0.25f -> R.string.theme_contrast_medium; else -> R.string.theme_contrast_standard })
            val contrastName = stringResource(R.string.theme_contrast)
            // The slider says the level itself.
            Text(level, Modifier.padding(horizontal = 16.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
            Slider(contrast, { contrast = it }, Modifier.padding(horizontal = 16.dp).semantics { contentDescription = contrastName; stateDescription = level }.heightIn(min = 48.dp), valueRange = -1f..1f, steps = 3)
            Preview(shown.toColorScheme())
        }
        val roles: @Composable () -> Unit = {
            ToolHeading(R.string.theme_roles)
            Roles(shown)
            ToolHeading(R.string.theme_code)
            ChipRow {
                for (f in ThemeFormat.entries) FilterChip(format == f.id, { format = f.id }, label = { Text(f.label) })
            }
            val f = ThemeFormat.entries.first { it.id == format }
            val code = remember(f, light, darkS) { ThemeCode.write(f, light, darkS, name) }
            CodeBlock(code, Modifier.padding(16.dp), maxHeight = 320.dp, onCopy = { haptics.confirm(); host.copy(code, f.fileName) })
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { shareFile(context, OutFile(f.fileName, "text/plain", code.toByteArray()), f.label) }, shape = Corners.pill) { Text(stringResource(R.string.share)) }
                OutlinedButton(onClick = {
                    val roles = listOf(Role.PRIMARY, Role.SECONDARY, Role.TERTIARY, Role.ERROR, Role.SURFACE, Role.ON_SURFACE, Role.OUTLINE)
                    host.write {
                        val l = roles.map { Colour.fromArgb(light[it]) } + roles.map { Colour.fromArgb(darkS[it]) }
                        host.store.createPalette(title, l, kind = Kind.THEME, names = roles.map { "${it.id} light" } + roles.map { "${it.id} dark" })
                    }
                    host.say(saved)
                }, shape = Corners.pill) { Text(stringResource(R.string.save)) }
            }
            if (SystemColours.supported) PhoneColours(if (fromSet) trio[0].toArgb() else seed, variant, fromSet)
        }
        // With room beside it, the choices and the preview make one column, the roles and code another.
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
            com.wasimaster.wmchroma.ui.common.SidePanes(main = {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp, top = 8.dp)) { choices() }
            }) {
                Spacer(Modifier.height(8.dp))
                roles()
                Spacer(Modifier.height(32.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp, top = 8.dp)) {
            com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) {
                Column {
                    choices()
                    roles()
                }
            }
        }
    }
}

/**
 * Hands the seed and style to the phone itself, so its launcher, quick settings and every app
 * with dynamic colour wear them. Through Shizuku, root or the secure-settings grant; without
 * one, the button opens the System page that sets one up.
 */
@Composable
private fun PhoneColours(seed: Int, variant: Variant, fromSet: Boolean) {
    val host = LocalHost.current
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val ready = rememberShellReady() || SecureSettings.direct(context)
    val changed by SystemColours.changed(context).collectAsState()
    var busy by remember { mutableStateOf(false) }
    val app = context.applicationContext
    val failed = stringResource(R.string.system_failed)
    ToolHeading(R.string.theme_phone)
    ToolNote(stringResource(R.string.theme_phone_note))
    if (fromSet) ToolNote(stringResource(R.string.theme_phone_set_note))
    if (!ready) ToolNote(stringResource(R.string.shell_needed))
    // The change restarts this activity, so the work runs past it and AppRoot confirms it.
    fun run(restore: Boolean) {
        busy = true
        Wiring.io.launch {
            val ok = if (restore) SystemColours.restore(app) else SystemColours.apply(app, seed, variant.name)
            busy = false
            if (ok) Wiring.phoneColours.value = PhoneColoursNotice(restored = restore) else host.say(failed)
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(enabled = !busy, onClick = {
            if (!ready) { openSystemSettings(); return@Button }
            haptics.confirm()
            run(restore = false)
        }, shape = Corners.pill) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(Color(seed)).border(1.dp, MaterialTheme.colorScheme.onPrimary, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (ready) R.string.theme_phone_apply else R.string.page_system))
        }
        if (changed == true) OutlinedButton(enabled = !busy, onClick = { run(restore = true) }, shape = Corners.pill) { Text(stringResource(R.string.phone_colours_restore)) }
    }
}

/** Common components drawn in [cs], so the scheme is judged in use, not as chips. */
@Composable
private fun Preview(cs: ColorScheme) {
    val said = stringResource(R.string.theme_preview_said)
    // The sample controls do nothing, so a keyboard skips them too.
    val still = Modifier.focusProperties { canFocus = false }
    MaterialTheme(colorScheme = cs) {
        // A picture of controls, not controls: one description instead of buttons that do nothing.
        Column(
            Modifier.padding(16.dp).fillMaxWidth().clip(SquircleShape(24.dp)).background(cs.surface).clearAndSetSemantics { contentDescription = said }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.theme_sample_title), style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.theme_sample_card), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.theme_sample_body), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {}, still, shape = Corners.pill) { Text(stringResource(R.string.theme_sample_primary)) }
                FilledTonalButton(onClick = {}, still, shape = Corners.pill) { Text(stringResource(R.string.theme_sample_tonal)) }
                Checkbox(true, {}, still)
                Switch(true, {}, still)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(true, {}, label = { Text(stringResource(R.string.theme_sample_chip)) }, modifier = still)
                Box(Modifier.clip(SquircleShape(8.dp)).background(cs.tertiaryContainer).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(stringResource(R.string.theme_sample_tag), color = cs.onTertiaryContainer, style = MaterialTheme.typography.labelMedium)
                }
                Box(Modifier.clip(SquircleShape(8.dp)).background(cs.errorContainer).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(stringResource(R.string.theme_sample_error), color = cs.onErrorContainer, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.weight(1f))
                ExtendedFloatingActionButton(onClick = {}, still) { Text(stringResource(R.string.theme_sample_fab)) }
            }
        }
    }
}

/** The main roles as pairs, each with its "on" colour written on it. */
@Composable
private fun Roles(s: Scheme) {
    val pairs = listOf(
        Role.PRIMARY to Role.ON_PRIMARY, Role.PRIMARY_CONTAINER to Role.ON_PRIMARY_CONTAINER,
        Role.SECONDARY to Role.ON_SECONDARY, Role.SECONDARY_CONTAINER to Role.ON_SECONDARY_CONTAINER,
        Role.TERTIARY to Role.ON_TERTIARY, Role.TERTIARY_CONTAINER to Role.ON_TERTIARY_CONTAINER,
        Role.ERROR to Role.ON_ERROR, Role.ERROR_CONTAINER to Role.ON_ERROR_CONTAINER,
        Role.SURFACE to Role.ON_SURFACE, Role.SURFACE_CONTAINER_HIGHEST to Role.ON_SURFACE_VARIANT,
        Role.INVERSE_SURFACE to Role.INVERSE_ON_SURFACE, Role.OUTLINE to Role.SURFACE,
    )
    val host = LocalHost.current
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        pairs.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((bg, fg) in row) {
                    val c = Colour.fromArgb(s[bg])
                    // "primaryContainer" read as words, "primary container", then the colour.
                    val words = bg.id.replace(Regex("[A-Z]")) { " " + it.value.lowercase() }
                    val said = stringResource(R.string.theme_role_said, words, spoken(host.prefs, c, nameOf(c)))
                    val spot = rememberFlightSpot()
                    Column(
                        Modifier.weight(1f).flightSwatch(spot, 12.dp).flightPress(spot, c).clip(SquircleShape(12.dp)).background(Color(s[bg]))
                            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = stringResource(R.string.open_details)) { host.openDetail(c) }
                            .clearAndSetSemantics { contentDescription = said }.padding(10.dp),
                    ) {
                        Text(bg.id, color = Color(s[fg]), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                        Text(Formats.Hex.write(c), Modifier.flightLabel(spot, Formats.Hex.write(c), Color(s[fg]).copy(alpha = 0.85f)), color = Color(s[fg]).copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** The style's name in the phone's language: the engine's own labels are English. */
@androidx.annotation.StringRes
private fun variantLabel(v: Variant): Int = when (v) {
    Variant.TONAL_SPOT -> R.string.v_tonal_spot
    Variant.VIBRANT -> R.string.v_vibrant
    Variant.EXPRESSIVE -> R.string.v_expressive
    Variant.FIDELITY -> R.string.v_fidelity
    Variant.CONTENT -> R.string.v_content
    Variant.NEUTRAL -> R.string.v_neutral
    Variant.MONOCHROME -> R.string.v_monochrome
    Variant.RAINBOW -> R.string.v_rainbow
    Variant.FRUIT_SALAD -> R.string.v_fruit_salad
}

/**
 * Three colours of [set] to lead a theme: the most colourful first, then the colour whose hue is
 * farthest from it, then the one farthest from both. Near-greys only lead when nothing else can.
 */
fun themeTrio(set: List<Colour>): List<Colour> {
    if (set.isEmpty()) return emptyList()
    fun hue(c: Colour) = c.to(com.wasimaster.wmchroma.engine.Space.OKLCH).c3.takeUnless { it.isNaN() } ?: 0.0
    fun gap(a: Double, b: Double) = kotlin.math.abs(((a - b + 540) % 360) - 180)
    val byChroma = set.sortedByDescending { it.oklch.c2 }
    val out = mutableListOf(byChroma.first())
    while (out.size < 3) {
        val next = set.filter { c -> out.none { com.wasimaster.wmchroma.engine.format.Formats.Hex.write(it) == com.wasimaster.wmchroma.engine.format.Formats.Hex.write(c) } }
            .maxByOrNull { c -> out.minOf { gap(hue(it), hue(c)) } * (0.3 + kotlin.math.min(c.oklch.c2, 0.15) / 0.15) } ?: break
        out += next
    }
    return out
}
