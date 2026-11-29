// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/CodeThemeScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.wasimaster.wmchroma.compat.LocalContext
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.CodeScheme
import com.wasimaster.wmchroma.formats.EditorFormat
import com.wasimaster.wmchroma.formats.EditorThemes
import com.wasimaster.wmchroma.formats.ThemeKind
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.CodeBlock
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.files.BrandIcons
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Palette
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Terminal
import com.wasimaster.wmchroma.ui.files.rememberSaver
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.Corners

/** Where each kind of file goes once it is saved, in a line. */
private fun whereOf(f: EditorFormat): Int = when (f) {
    EditorFormat.VSCODE -> R.string.code_where_vscode
    EditorFormat.VSCODE_SETTINGS -> R.string.code_where_vscode_settings
    EditorFormat.NEOVIM -> R.string.code_where_neovim
    EditorFormat.HELIX -> R.string.code_where_helix
    EditorFormat.ZED -> R.string.code_where_zed
    EditorFormat.SUBLIME -> R.string.code_where_sublime
    EditorFormat.BASE16 -> R.string.code_where_base16
    EditorFormat.ALACRITTY -> R.string.code_where_alacritty
    EditorFormat.KITTY -> R.string.code_where_kitty
    EditorFormat.WEZTERM -> R.string.code_where_wezterm
    EditorFormat.GHOSTTY -> R.string.code_where_ghostty
    EditorFormat.WINDOWS_TERMINAL -> R.string.code_where_windows_terminal
    EditorFormat.ITERM2 -> R.string.code_where_iterm2
    EditorFormat.TERMUX -> R.string.code_where_termux
    EditorFormat.XRESOURCES -> R.string.code_where_xresources
    EditorFormat.FOOT -> R.string.code_where_foot
}

private fun Colour.ui() = Color(toArgb())

/** Each program's own mark where there is one; a terminal or a palette where there is not. */
private fun iconOf(f: EditorFormat): androidx.compose.ui.graphics.vector.ImageVector = when (f) {
    EditorFormat.VSCODE, EditorFormat.VSCODE_SETTINGS -> BrandIcons.VsCode
    EditorFormat.NEOVIM -> BrandIcons.Neovim
    EditorFormat.HELIX -> BrandIcons.Helix
    EditorFormat.ZED -> BrandIcons.Zed
    EditorFormat.SUBLIME -> BrandIcons.Sublime
    EditorFormat.BASE16 -> androidx.compose.material.icons.Icons.Outlined.Palette
    EditorFormat.ALACRITTY -> BrandIcons.Alacritty
    EditorFormat.KITTY -> BrandIcons.Kitty
    EditorFormat.WEZTERM -> BrandIcons.WezTerm
    EditorFormat.GHOSTTY -> BrandIcons.Ghostty
    EditorFormat.WINDOWS_TERMINAL -> BrandIcons.WindowsTerminal
    EditorFormat.ITERM2 -> BrandIcons.Iterm2
    EditorFormat.TERMUX, EditorFormat.XRESOURCES, EditorFormat.FOOT -> androidx.compose.material.icons.Icons.Outlined.Terminal
}

/**
 * Editor and terminal themes from the Lab's colours: a dark or light ground, every colour that
 * carries text checked to read on it, shown as an editor and a terminal, and written out for
 * the editor or terminal chosen.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CodeThemeScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val lab = host.lab
    val haptics = rememberHaptics()
    val context = LocalContext.current
    var dark by rememberSaveable { mutableStateOf(true) }
    var high by rememberSaveable { mutableStateOf(false) }
    var formatId by rememberSaveable { mutableStateOf(EditorFormat.VSCODE_SETTINGS.id) }
    // The program last chosen in each kind, so switching back to Editors finds it again.
    val lastIn = remember { mutableMapOf<String, String>() }
    val colours = lab.set.toList().ifEmpty { listOf(lab.base) }
    val scheme = remember(colours, dark, high) { CodeScheme.of(colours, dark, high) }
    val sourceName = (lab.source as? LabSource.Stored)?.name?.takeIf { it.isNotBlank() && !lab.madeUp }
        ?: (lab.source as? LabSource.Loose)?.label
    val fallbackName = stringResource(R.string.code_default_name, Formats.Hex.write(scheme.accent).removePrefix("#"))
    var name by rememberSaveable(sourceName) { mutableStateOf(sourceName ?: fallbackName) }
    val format = EditorFormat.of(formatId) ?: EditorFormat.VSCODE_SETTINGS
    val code = remember(format, scheme, name) { EditorThemes.write(format, scheme, name) }
    val saved = stringResource(R.string.file_saved)
    val failed = stringResource(R.string.save_failed)
    val saver = rememberSaver { ok -> host.say(if (ok) saved else failed) }
    fun file() = OutFile(format.fileFor(name), format.mime, code.encodeToByteArray())

    LabScaffold(stringResource(R.string.tool_code), onBack, guide = CODE_GUIDE, tour = CODE_TOUR, set = true) {
        val look: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).coachTarget("code-mode"), verticalAlignment = Alignment.CenterVertically) {
                SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                    SegmentedButton(dark, { dark = true; haptics.tick() }, SegmentedButtonDefaults.itemShape(0, 2), icon = {}) { Text(stringResource(R.string.code_dark)) }
                    SegmentedButton(!dark, { dark = false; haptics.tick() }, SegmentedButtonDefaults.itemShape(1, 2), icon = {}) { Text(stringResource(R.string.code_light)) }
                }
            }
            // One switch, label and all: the row is what TalkBack and a tap both toggle.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(high, role = Role.Switch) { high = it; haptics.click() }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.code_high), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(if (high) R.string.code_high_on else R.string.code_high_off), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(high, null)
            }
            Column(Modifier.padding(16.dp).coachTarget("code-preview"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorPreview(scheme, name)
                TerminalPreview(scheme)
            }
        }
        val out: @Composable () -> Unit = {
            ToolHeading(R.string.code_files)
            // Editors or terminals, then the program, each with its mark, as Export lays out its formats.
            val kinds = ThemeKind.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).coachTarget("code-formats")) {
                kinds.forEachIndexed { i, k ->
                    SegmentedButton(
                        format.kind == k,
                        {
                            haptics.tick()
                            lastIn[format.kind.name] = formatId
                            formatId = lastIn[k.name] ?: EditorFormat.entries.first { it.kind == k }.id
                        },
                        SegmentedButtonDefaults.itemShape(i, kinds.size),
                        icon = {},
                        label = { Text(stringResource(if (k == ThemeKind.EDITOR) R.string.code_editors else R.string.code_terminals)) },
                    )
                }
            }
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (f in EditorFormat.entries.filter { it.kind == format.kind }) FilterChip(
                    format == f, { formatId = f.id; haptics.tick() }, label = { Text(f.label) },
                    leadingIcon = { androidx.compose.material3.Icon(iconOf(f), null, Modifier.size(androidx.compose.material3.FilterChipDefaults.IconSize)) },
                )
            }
            OutlinedTextField(
                name, { name = it.take(60) },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                label = { Text(stringResource(R.string.code_name)) },
                supportingText = { Text(format.fileFor(name), fontFamily = FontFamily.Monospace) },
            )
            ToolNote(stringResource(whereOf(format)))
            CodeBlock(code, Modifier.padding(16.dp), maxHeight = 320.dp, onCopy = { haptics.confirm(); host.copy(code, format.label) })
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).coachTarget("code-actions"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { shareFile(context, file(), format.label) }, shape = Corners.pill) { Text(stringResource(R.string.share)) }
                OutlinedButton(onClick = { saver(file()) }, shape = Corners.pill) { Text(stringResource(R.string.save_file)) }
            }
        }
        if (LocalRoom.current.split) {
            SidePanes(main = { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 32.dp)) { look() } }) {
                Spacer(Modifier.height(8.dp))
                out()
                Spacer(Modifier.height(32.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 32.dp)) {
            Centred(max = 720.dp) { Column { look(); out() } }
        }
    }
}

/** One run of code in one colour. */
private class Bit(val text: String, val colour: Colour, val italic: Boolean = false, val bold: Boolean = false)

/** A few lines of code as the theme draws them: line numbers, the cursor's line, a selection. */
@Composable
private fun EditorPreview(s: CodeScheme, name: String) {
    val x = s.syntax
    fun b(t: String, c: Colour, italic: Boolean = false, bold: Boolean = false) = Bit(t, c, italic, bold)
    val p = x.punctuation
    val lines: List<List<Bit>> = listOf(
        listOf(b("// Blend two colours in OKLab", x.comment, italic = true)),
        listOf(b("fun ", x.keyword), b("mix", x.function), b("(", p), b("a", x.parameter, italic = true), b(": ", p), b("Colour", x.type), b(", ", p), b("t", x.parameter, italic = true), b(": ", p), b("Double", x.type), b(" = ", x.operator), b("0.5", x.number), b(") {", p)),
        listOf(b("    val ", x.keyword), b("label", x.variable), b(" = ", x.operator), b("\"sea glass\"", x.string)),
        listOf(b("    if ", x.keyword), b("(", p), b("a", x.variable), b(".", p), b("alpha", x.property), b(" < ", x.operator), b("1", x.number), b(") ", p), b("return ", x.keyword), b("null", x.constant)),
        listOf(b("    return ", x.keyword), b("Colour", x.type), b("(", p), b("a", x.variable), b(".", p), b("l", x.property), b(" * ", x.operator), b("t", x.variable), b(", ", p), b("0.12", x.number), b(")", p)),
        listOf(b("}", p)),
    )
    val cursorLine = 2
    val tag = stringResource(R.string.code_preview_editor)
    // One description for the picture: its line numbers, code and status bar are not content.
    Column(Modifier.fillMaxWidth().clip(SquircleShape(16.dp)).background(s.background.ui()).clearAndSetSemantics { contentDescription = tag }) {
        // A tab bar: the open file on the editor's ground, the bar on the panels' colour.
        Row(Modifier.fillMaxWidth().background(s.surface.ui())) {
            Text(
                EditorThemes.slug(name) + ".kt",
                Modifier.background(s.background.ui()).padding(horizontal = 12.dp, vertical = 6.dp),
                color = s.foreground.ui(), fontFamily = FontFamily.Monospace, fontSize = 11.sp,
            )
            Text("notes.md", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = s.muted.ui(), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
        Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            lines.forEachIndexed { i, bits ->
                Row(Modifier.then(if (i == cursorLine) Modifier.background(s.line.ui()) else Modifier).widthIn(min = 420.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}".padStart(3), Modifier.width(32.dp), color = (if (i == cursorLine) s.foreground else s.muted).ui(), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    Text(line(bits, if (i == 4) s.selection else null), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    if (i == cursorLine) Box(Modifier.width(2.dp).height(15.dp).background(s.cursor.ui()))
                }
            }
        }
        // A status bar, with the lead colour where editors put the mode.
        Row(Modifier.fillMaxWidth().background(s.surface.ui()), verticalAlignment = Alignment.CenterVertically) {
            Text("NORMAL", Modifier.background(s.accent.ui()).padding(horizontal = 8.dp, vertical = 3.dp), color = s.onAccent.ui(), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("main", Modifier.padding(horizontal = 8.dp), color = s.foreground.ui(), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text("● 1", Modifier.padding(end = 6.dp), color = s.error.ui(), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text("▲ 2", color = s.warning.ui(), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        }
    }
}

/** [bits] as one line, the two runs before the last on the selection's colour when there is one. */
private fun line(bits: List<Bit>, selection: Colour?): AnnotatedString = buildAnnotatedString {
    bits.forEachIndexed { i, b ->
        val selected = selection != null && i >= bits.size - 3 && i < bits.size - 1
        withStyle(SpanStyle(color = b.colour.ui(), fontStyle = if (b.italic) FontStyle.Italic else FontStyle.Normal, fontWeight = if (b.bold) FontWeight.Bold else null, background = if (selected) selection!!.ui() else Color.Unspecified)) { append(b.text) }
    }
}

/** A terminal session in the theme: a prompt, a listing, a diff and the sixteen colours. */
@Composable
private fun TerminalPreview(s: CodeScheme) {
    val a = s.ansi
    val fg = s.foreground
    fun ln(vararg parts: Pair<String, Colour>, bold: Set<Int> = emptySet()) = buildAnnotatedString {
        parts.forEachIndexed { i, (t, c) -> withStyle(SpanStyle(color = c.ui(), fontWeight = if (i in bold) FontWeight.Bold else null)) { append(t) } }
    }
    val lines = listOf(
        ln("~/palette" to a[4], " on " to fg, "main" to a[5], " $ " to fg, "git status --short" to fg, bold = setOf(0)),
        ln(" M " to a[3], "colours.kt" to fg, "   A " to a[2], "notes.md" to fg, "   D " to a[1], "old.css" to fg),
        ln("~/palette" to a[4], " $ " to fg, "ls" to fg, bold = setOf(0)),
        ln("build/" to a[12], "  docs/" to a[12], "  run.sh" to a[2], "  logo.svg" to a[5], "  README" to fg, bold = setOf(0, 1)),
        ln("error" to a[9], ": no colour named 'teal-ish'" to fg, bold = setOf(0)),
        ln("warning" to a[11], ": 2 colours fail AA" to fg, bold = setOf(0)),
    )
    val tag = stringResource(R.string.code_preview_terminal)
    Column(Modifier.fillMaxWidth().clip(SquircleShape(16.dp)).background(s.background.ui()).padding(12.dp).clearAndSetSemantics { contentDescription = tag }) {
        Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (l in lines) Text(l, fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("~/palette $ ", color = fg.ui(), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Box(Modifier.size(width = 8.dp, height = 15.dp).background(s.cursor.ui()))
            }
        }
        Spacer(Modifier.height(10.dp))
        // The sixteen: normal above, bright below.
        for (row in 0..1) Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 0 until 8) Box(Modifier.weight(1f).height(16.dp).clip(SquircleShape(4.dp)).background(a[row * 8 + i].ui()))
        }
        Text(
            stringResource(R.string.code_terminal_colours),
            Modifier.padding(top = 6.dp), color = s.muted.ui(), style = MaterialTheme.typography.labelSmall,
        )
    }
}
