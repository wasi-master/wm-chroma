package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.CodeScheme
import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.hexDigits

/** Whether a theme is for a code editor or a terminal. */
enum class ThemeKind { EDITOR, TERMINAL }

/**
 * A theme file for an editor or a terminal. [fileName] is what the file is called where the
 * program looks for it, with `NAME` standing for the theme's own name in kebab case.
 */
enum class EditorFormat(val id: String, val label: String, val kind: ThemeKind, val fileName: String, val mime: String = "text/plain") {
    // Settings first: they recolour the editor at once, with nothing to package or publish.
    VSCODE_SETTINGS("vscode-settings", "VS Code", ThemeKind.EDITOR, "settings.json", "application/json"),
    VSCODE("vscode", "VS Code extension", ThemeKind.EDITOR, "NAME-color-theme.json", "application/json"),
    NEOVIM("neovim", "Neovim", ThemeKind.EDITOR, "NAME.lua"),
    HELIX("helix", "Helix", ThemeKind.EDITOR, "NAME.toml"),
    ZED("zed", "Zed", ThemeKind.EDITOR, "NAME.json", "application/json"),
    SUBLIME("sublime", "Sublime Text", ThemeKind.EDITOR, "NAME.sublime-color-scheme", "application/json"),
    BASE16("base16", "Base16", ThemeKind.EDITOR, "NAME.yaml"),
    ALACRITTY("alacritty", "Alacritty", ThemeKind.TERMINAL, "NAME.toml"),
    KITTY("kitty", "Kitty", ThemeKind.TERMINAL, "NAME.conf"),
    WEZTERM("wezterm", "WezTerm", ThemeKind.TERMINAL, "NAME.toml"),
    GHOSTTY("ghostty", "Ghostty", ThemeKind.TERMINAL, "NAME"),
    WINDOWS_TERMINAL("windows-terminal", "Windows Terminal", ThemeKind.TERMINAL, "NAME.json", "application/json"),
    ITERM2("iterm2", "iTerm2", ThemeKind.TERMINAL, "NAME.itermcolors", "application/xml"),
    TERMUX("termux", "Termux", ThemeKind.TERMINAL, "colors.properties"),
    XRESOURCES("xresources", "Xresources", ThemeKind.TERMINAL, "NAME.Xresources"),
    FOOT("foot", "foot", ThemeKind.TERMINAL, "NAME.ini");

    fun fileFor(name: String) = fileName.replace("NAME", EditorThemes.slug(name))

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id }
    }
}

/**
 * Editor and terminal themes from a [CodeScheme], each in the shape its program reads, so the
 * file drops in where that program looks for themes. Colours are written as sRGB hex.
 */
object EditorThemes {
    private const val MADE = "made with WM Chroma"

    /** The theme's name as a file or identifier name: lower case words joined by hyphens. */
    fun slug(name: String) = CodeExport.kebab(name).ifEmpty { "wm-chroma" }

    private fun hex(c: Colour) = Formats.Hex.write(c.mapped(Gamut.SRGB).copy(alpha = 1.0)).lowercase().let { if (it.startsWith("#")) it else "#$it" }
    private fun bare(c: Colour) = hex(c).removePrefix("#")

    /** [c] at [alpha], as #rrggbbaa. */
    private fun hexA(c: Colour, alpha: Double) = hex(c) + hexDigits((alpha.coerceIn(0.0, 1.0) * 255).toInt(), 2)

    private val ANSI_NAMES = listOf("black", "red", "green", "yellow", "blue", "magenta", "cyan", "white")

    fun write(f: EditorFormat, s: CodeScheme, name: String): String {
        val title = name.trim().ifEmpty { "WM Chroma" }
        return when (f) {
            EditorFormat.VSCODE -> vscode(s, title)
            EditorFormat.VSCODE_SETTINGS -> vscodeSettings(s)
            EditorFormat.NEOVIM -> neovim(s, title)
            EditorFormat.HELIX -> helix(s, title)
            EditorFormat.ZED -> zed(s, title)
            EditorFormat.SUBLIME -> sublime(s, title)
            EditorFormat.BASE16 -> base16(s, title)
            EditorFormat.ALACRITTY -> alacritty(s, title)
            EditorFormat.KITTY -> kitty(s, title)
            EditorFormat.WEZTERM -> wezterm(s, title)
            EditorFormat.GHOSTTY -> ghostty(s, title)
            EditorFormat.WINDOWS_TERMINAL -> windowsTerminal(s, title)
            EditorFormat.ITERM2 -> iterm2(s)
            EditorFormat.TERMUX -> termux(s, title)
            EditorFormat.XRESOURCES -> xresources(s, title)
            EditorFormat.FOOT -> foot(s, title)
        }
    }

    // ---- VS Code ----

    /** The window's colours, by VS Code's own names. */
    private fun vscodeColours(s: CodeScheme): Map<String, String> = linkedMapOf(
        "editor.background" to hex(s.background),
        "editor.foreground" to hex(s.foreground),
        "editor.lineHighlightBackground" to hex(s.line),
        "editor.selectionBackground" to hex(s.selection),
        "editor.inactiveSelectionBackground" to hexA(s.selection, 0.6),
        "editor.findMatchHighlightBackground" to hexA(s.warning, 0.3),
        "editorCursor.foreground" to hex(s.cursor),
        "editorLineNumber.foreground" to hex(s.muted),
        "editorLineNumber.activeForeground" to hex(s.foreground),
        "editorWhitespace.foreground" to hex(s.border),
        "editorIndentGuide.background1" to hex(s.border),
        "editorIndentGuide.activeBackground1" to hex(s.muted),
        "editorBracketMatch.border" to hex(s.muted),
        "editorError.foreground" to hex(s.error),
        "editorWarning.foreground" to hex(s.warning),
        "editorInfo.foreground" to hex(s.info),
        "editorGutter.addedBackground" to hex(s.added),
        "editorGutter.modifiedBackground" to hex(s.changed),
        "editorGutter.deletedBackground" to hex(s.removed),
        "editorWidget.background" to hex(s.surface),
        "editorWidget.border" to hex(s.border),
        "editorGroupHeader.tabsBackground" to hex(s.surface),
        "tab.activeBackground" to hex(s.background),
        "tab.activeForeground" to hex(s.foreground),
        "tab.inactiveBackground" to hex(s.surface),
        "tab.inactiveForeground" to hex(s.muted),
        "tab.border" to hex(s.surface),
        "tab.activeBorderTop" to hex(s.accent),
        "sideBar.background" to hex(s.surface),
        "sideBar.foreground" to hex(s.foreground),
        "sideBar.border" to hex(s.border),
        "sideBarSectionHeader.background" to hex(s.surface),
        "activityBar.background" to hex(s.surface),
        "activityBar.foreground" to hex(s.foreground),
        "activityBar.inactiveForeground" to hex(s.muted),
        "activityBarBadge.background" to hex(s.accent),
        "activityBarBadge.foreground" to hex(s.onAccent),
        "titleBar.activeBackground" to hex(s.surface),
        "titleBar.activeForeground" to hex(s.foreground),
        "titleBar.inactiveBackground" to hex(s.surface),
        "titleBar.inactiveForeground" to hex(s.muted),
        "statusBar.background" to hex(s.surface),
        "statusBar.foreground" to hex(s.foreground),
        "statusBar.border" to hex(s.border),
        "panel.background" to hex(s.surface),
        "panel.border" to hex(s.border),
        "panelTitle.activeForeground" to hex(s.foreground),
        "panelTitle.activeBorder" to hex(s.accent),
        "focusBorder" to hex(s.accent),
        "foreground" to hex(s.foreground),
        "descriptionForeground" to hex(s.muted),
        "button.background" to hex(s.accent),
        "button.foreground" to hex(s.onAccent),
        "badge.background" to hex(s.accent),
        "badge.foreground" to hex(s.onAccent),
        "input.background" to hex(s.surface),
        "input.border" to hex(s.border),
        "input.foreground" to hex(s.foreground),
        "dropdown.background" to hex(s.surface),
        "dropdown.border" to hex(s.border),
        "list.activeSelectionBackground" to hex(s.selection),
        "list.activeSelectionForeground" to hex(s.foreground),
        "list.inactiveSelectionBackground" to hex(s.line),
        "list.hoverBackground" to hex(s.line),
        "list.highlightForeground" to hex(s.accent),
        "scrollbarSlider.background" to hexA(s.muted, 0.25),
        "scrollbarSlider.hoverBackground" to hexA(s.muted, 0.4),
        "scrollbarSlider.activeBackground" to hexA(s.muted, 0.55),
        "gitDecoration.addedResourceForeground" to hex(s.added),
        "gitDecoration.modifiedResourceForeground" to hex(s.changed),
        "gitDecoration.deletedResourceForeground" to hex(s.removed),
        "gitDecoration.untrackedResourceForeground" to hex(s.added),
        "terminal.background" to hex(s.background),
        "terminal.foreground" to hex(s.foreground),
        "terminalCursor.foreground" to hex(s.cursor),
    ).also { m ->
        val names = listOf("Black", "Red", "Green", "Yellow", "Blue", "Magenta", "Cyan", "White")
        for (i in 0 until 16) m[if (i < 8) "terminal.ansi${names[i]}" else "terminal.ansiBright${names[i - 8]}"] = hex(s.ansi[i])
    }

    private fun rule(name: String, scope: List<String>, colour: Colour?, style: String? = null): Map<String, Any?> {
        val settings = LinkedHashMap<String, Any?>()
        if (colour != null) settings["foreground"] = hex(colour)
        if (style != null) settings["fontStyle"] = style
        return linkedMapOf("name" to name, "scope" to scope, "settings" to settings)
    }

    /** TextMate rules, which every grammar VS Code ships with uses. */
    private fun tokenRules(s: CodeScheme): List<Map<String, Any?>> {
        val x = s.syntax
        return listOf(
            rule("Comment", listOf("comment", "punctuation.definition.comment", "string.comment"), x.comment, "italic"),
            rule("Keyword", listOf("keyword", "keyword.control", "storage.type", "storage.modifier"), x.keyword),
            rule("Operator", listOf("keyword.operator", "punctuation.accessor"), x.operator),
            rule("String", listOf("string", "string.quoted", "string.template", "punctuation.definition.string"), x.string),
            rule("Escape", listOf("constant.character.escape", "string.regexp"), x.constant),
            rule("Number", listOf("constant.numeric"), x.number),
            rule("Constant", listOf("constant.language", "constant.character", "constant.other", "support.constant", "variable.other.constant", "variable.other.enummember"), x.constant),
            rule("Function", listOf("entity.name.function", "support.function", "meta.function-call", "variable.function"), x.function),
            rule("Type", listOf("entity.name.type", "entity.name.class", "entity.name.namespace", "support.type", "support.class", "entity.other.inherited-class", "storage.type.class"), x.type),
            rule("Variable", listOf("variable", "variable.other", "variable.other.readwrite"), x.variable),
            rule("Parameter", listOf("variable.parameter", "meta.parameter"), x.parameter, "italic"),
            rule("Property", listOf("variable.other.property", "variable.other.object.property", "support.variable.property", "meta.object-literal.key"), x.property),
            rule("Punctuation", listOf("punctuation", "meta.brace", "punctuation.separator", "punctuation.terminator"), x.punctuation),
            rule("Tag", listOf("entity.name.tag", "punctuation.definition.tag"), x.tag),
            rule("Attribute", listOf("entity.other.attribute-name", "support.type.property-name.css", "support.type.property-name.json"), x.attribute),
            rule("Decorator", listOf("meta.decorator", "storage.type.annotation", "punctuation.decorator"), x.attribute),
            rule("Invalid", listOf("invalid", "invalid.illegal"), s.error),
            rule("Deprecated", listOf("invalid.deprecated"), s.warning, "strikethrough"),
            rule("Heading", listOf("markup.heading", "entity.name.section"), x.keyword, "bold"),
            rule("Bold", listOf("markup.bold"), null, "bold"),
            rule("Italic", listOf("markup.italic"), null, "italic"),
            rule("Link", listOf("markup.underline.link", "string.other.link"), x.function, "underline"),
            rule("Code", listOf("markup.inline.raw", "markup.fenced_code", "markup.raw"), x.string),
            rule("Quote", listOf("markup.quote"), x.comment, "italic"),
            rule("Inserted", listOf("markup.inserted"), s.added),
            rule("Deleted", listOf("markup.deleted"), s.removed),
            rule("Changed", listOf("markup.changed"), s.changed),
        )
    }

    /** Semantic tokens, for languages with a language server, matching the rules above. */
    private fun semantic(s: CodeScheme): Map<String, Any?> = linkedMapOf(
        "namespace" to hex(s.syntax.type),
        "type" to hex(s.syntax.type),
        "class" to hex(s.syntax.type),
        "enum" to hex(s.syntax.type),
        "interface" to hex(s.syntax.type),
        "typeParameter" to hex(s.syntax.type),
        "parameter" to hex(s.syntax.parameter),
        "variable" to hex(s.syntax.variable),
        "property" to hex(s.syntax.property),
        "enumMember" to hex(s.syntax.constant),
        "function" to hex(s.syntax.function),
        "method" to hex(s.syntax.function),
        "macro" to hex(s.syntax.constant),
        "keyword" to hex(s.syntax.keyword),
        "comment" to hex(s.syntax.comment),
        "string" to hex(s.syntax.string),
        "number" to hex(s.syntax.number),
        "operator" to hex(s.syntax.operator),
        "variable.readonly" to hex(s.syntax.constant),
    )

    private fun vscode(s: CodeScheme, title: String): String = Json.write(
        linkedMapOf(
            "\$schema" to "vscode://schemas/color-theme",
            "name" to title,
            "type" to if (s.dark) "dark" else "light",
            "semanticHighlighting" to true,
            "colors" to vscodeColours(s),
            "tokenColors" to tokenRules(s),
            "semanticTokenColors" to semantic(s),
        ),
    ) + "\n"

    /** The same theme as settings to paste into settings.json: no extension needed. */
    private fun vscodeSettings(s: CodeScheme): String = Json.write(
        linkedMapOf(
            "workbench.colorCustomizations" to vscodeColours(s),
            "editor.tokenColorCustomizations" to linkedMapOf("textMateRules" to tokenRules(s).map { r -> linkedMapOf("scope" to r["scope"], "settings" to r["settings"]) }),
            "editor.semanticTokenColorCustomizations" to linkedMapOf("enabled" to true, "rules" to semantic(s)),
        ),
    ) + "\n"

    // ---- Neovim ----

    private fun neovim(s: CodeScheme, title: String): String {
        val x = s.syntax
        val slug = slug(title)
        val p = linkedMapOf(
            "bg" to s.background, "surface" to s.surface, "line" to s.line, "selection" to s.selection, "border" to s.border,
            "fg" to s.foreground, "muted" to s.muted, "cursor" to s.cursor, "accent" to s.accent, "on_accent" to s.onAccent,
            "keyword" to x.keyword, "func" to x.function, "string" to x.string, "number" to x.number, "constant" to x.constant,
            "type" to x.type, "parameter" to x.parameter, "property" to x.property, "operator" to x.operator,
            "punctuation" to x.punctuation, "tag" to x.tag, "attribute" to x.attribute,
            "error" to s.error, "warning" to s.warning, "info" to s.info, "hint" to s.hint,
            "added" to s.added, "changed" to s.changed, "removed" to s.removed,
        )
        val groups = listOf(
            "Normal" to "fg = c.fg, bg = c.bg",
            "NormalNC" to "fg = c.fg, bg = c.bg",
            "NormalFloat" to "fg = c.fg, bg = c.surface",
            "FloatBorder" to "fg = c.border, bg = c.surface",
            "FloatTitle" to "fg = c.fg, bg = c.surface, bold = true",
            "Cursor" to "fg = c.bg, bg = c.cursor",
            "CursorLine" to "bg = c.line",
            "CursorColumn" to "bg = c.line",
            "ColorColumn" to "bg = c.line",
            "CursorLineNr" to "fg = c.fg, bold = true",
            "LineNr" to "fg = c.muted",
            "SignColumn" to "bg = c.bg",
            "FoldColumn" to "fg = c.muted, bg = c.bg",
            "Folded" to "fg = c.muted, bg = c.line",
            "Visual" to "bg = c.selection",
            "Search" to "fg = c.bg, bg = c.warning",
            "IncSearch" to "fg = c.bg, bg = c.accent",
            "CurSearch" to "fg = c.bg, bg = c.accent",
            "Substitute" to "fg = c.bg, bg = c.error",
            "MatchParen" to "fg = c.accent, bold = true, underline = true",
            "Pmenu" to "fg = c.fg, bg = c.surface",
            "PmenuSel" to "fg = c.fg, bg = c.selection, bold = true",
            "PmenuSbar" to "bg = c.surface",
            "PmenuThumb" to "bg = c.border",
            "StatusLine" to "fg = c.fg, bg = c.surface",
            "StatusLineNC" to "fg = c.muted, bg = c.surface",
            "TabLine" to "fg = c.muted, bg = c.surface",
            "TabLineSel" to "fg = c.fg, bg = c.bg, bold = true",
            "TabLineFill" to "bg = c.surface",
            "WinSeparator" to "fg = c.border",
            "VertSplit" to "fg = c.border",
            "NonText" to "fg = c.border",
            "Whitespace" to "fg = c.border",
            "EndOfBuffer" to "fg = c.bg",
            "Directory" to "fg = c.func",
            "Title" to "fg = c.keyword, bold = true",
            "Question" to "fg = c.info",
            "MoreMsg" to "fg = c.info",
            "ModeMsg" to "fg = c.fg, bold = true",
            "WarningMsg" to "fg = c.warning",
            "ErrorMsg" to "fg = c.error",
            "SpellBad" to "sp = c.error, undercurl = true",
            "SpellCap" to "sp = c.warning, undercurl = true",
            "Comment" to "fg = c.muted, italic = true",
            "Constant" to "fg = c.constant",
            "String" to "fg = c.string",
            "Character" to "fg = c.string",
            "Number" to "fg = c.number",
            "Float" to "fg = c.number",
            "Boolean" to "fg = c.constant",
            "Identifier" to "fg = c.fg",
            "Function" to "fg = c.func",
            "Statement" to "fg = c.keyword",
            "Conditional" to "fg = c.keyword",
            "Repeat" to "fg = c.keyword",
            "Label" to "fg = c.keyword",
            "Keyword" to "fg = c.keyword",
            "Exception" to "fg = c.keyword",
            "Operator" to "fg = c.operator",
            "PreProc" to "fg = c.keyword",
            "Include" to "fg = c.keyword",
            "Define" to "fg = c.keyword",
            "Macro" to "fg = c.constant",
            "Type" to "fg = c.type",
            "StorageClass" to "fg = c.keyword",
            "Structure" to "fg = c.type",
            "Typedef" to "fg = c.type",
            "Special" to "fg = c.attribute",
            "SpecialChar" to "fg = c.constant",
            "Tag" to "fg = c.tag",
            "Delimiter" to "fg = c.punctuation",
            "Underlined" to "underline = true",
            "Error" to "fg = c.error",
            "Todo" to "fg = c.bg, bg = c.info, bold = true",
            "DiagnosticError" to "fg = c.error",
            "DiagnosticWarn" to "fg = c.warning",
            "DiagnosticInfo" to "fg = c.info",
            "DiagnosticHint" to "fg = c.hint",
            "DiagnosticOk" to "fg = c.added",
            "DiagnosticUnderlineError" to "sp = c.error, undercurl = true",
            "DiagnosticUnderlineWarn" to "sp = c.warning, undercurl = true",
            "DiagnosticUnderlineInfo" to "sp = c.info, undercurl = true",
            "DiagnosticUnderlineHint" to "sp = c.hint, undercurl = true",
            "Added" to "fg = c.added",
            "Changed" to "fg = c.changed",
            "Removed" to "fg = c.removed",
            "DiffAdd" to "fg = c.added",
            "DiffChange" to "fg = c.changed",
            "DiffDelete" to "fg = c.removed",
            "DiffText" to "fg = c.bg, bg = c.changed",
            "GitSignsAdd" to "fg = c.added",
            "GitSignsChange" to "fg = c.changed",
            "GitSignsDelete" to "fg = c.removed",
            "@variable" to "fg = c.fg",
            "@variable.builtin" to "fg = c.constant, italic = true",
            "@variable.parameter" to "fg = c.parameter, italic = true",
            "@variable.member" to "fg = c.property",
            "@property" to "fg = c.property",
            "@constant" to "link = \"Constant\"",
            "@constant.builtin" to "fg = c.constant",
            "@module" to "fg = c.type",
            "@string" to "link = \"String\"",
            "@string.escape" to "fg = c.constant",
            "@string.regexp" to "fg = c.constant",
            "@character" to "link = \"Character\"",
            "@number" to "link = \"Number\"",
            "@boolean" to "link = \"Boolean\"",
            "@function" to "link = \"Function\"",
            "@function.call" to "link = \"Function\"",
            "@function.method" to "link = \"Function\"",
            "@function.builtin" to "fg = c.func, italic = true",
            "@constructor" to "fg = c.type",
            "@keyword" to "link = \"Keyword\"",
            "@keyword.return" to "fg = c.keyword, italic = true",
            "@operator" to "link = \"Operator\"",
            "@type" to "link = \"Type\"",
            "@type.builtin" to "fg = c.type, italic = true",
            "@attribute" to "fg = c.attribute",
            "@tag" to "link = \"Tag\"",
            "@tag.attribute" to "fg = c.attribute",
            "@tag.delimiter" to "fg = c.punctuation",
            "@punctuation" to "link = \"Delimiter\"",
            "@punctuation.bracket" to "fg = c.punctuation",
            "@punctuation.delimiter" to "fg = c.punctuation",
            "@comment" to "link = \"Comment\"",
            "@markup.heading" to "fg = c.keyword, bold = true",
            "@markup.strong" to "bold = true",
            "@markup.italic" to "italic = true",
            "@markup.link.url" to "fg = c.func, underline = true",
            "@markup.raw" to "fg = c.string",
            "@lsp.type.parameter" to "link = \"@variable.parameter\"",
            "@lsp.type.property" to "link = \"@property\"",
            "@lsp.type.namespace" to "link = \"@module\"",
        )
        return buildString {
            append("-- $title, $MADE.\n")
            append("-- Save as ~/.config/nvim/colors/$slug.lua, then :colorscheme $slug\n\n")
            append("vim.cmd(\"highlight clear\")\n")
            append("if vim.fn.exists(\"syntax_on\") == 1 then vim.cmd(\"syntax reset\") end\n")
            append("vim.o.background = \"${if (s.dark) "dark" else "light"}\"\n")
            append("vim.o.termguicolors = true\n")
            append("vim.g.colors_name = \"$slug\"\n\n")
            append("local c = {\n")
            for ((k, v) in p) append("  $k = \"${hex(v)}\",\n")
            append("}\n\n")
            append("local function hl(group, opts) vim.api.nvim_set_hl(0, group, opts) end\n\n")
            for ((g, o) in groups) append("hl(\"$g\", { $o })\n")
            append('\n')
            for (i in 0 until 16) append("vim.g.terminal_color_$i = \"${hex(s.ansi[i])}\"\n")
        }
    }

    // ---- Helix ----

    private fun helix(s: CodeScheme, title: String): String {
        val x = s.syntax
        val keys = listOf(
            "\"ui.background\"" to "{ bg = \"bg\" }",
            "\"ui.text\"" to "\"fg\"",
            "\"ui.text.focus\"" to "{ fg = \"fg\", modifiers = [\"bold\"] }",
            "\"ui.text.inactive\"" to "\"muted\"",
            "\"ui.cursor\"" to "{ fg = \"bg\", bg = \"muted\" }",
            "\"ui.cursor.primary\"" to "{ fg = \"bg\", bg = \"cursor\" }",
            "\"ui.cursor.match\"" to "{ fg = \"accent\", modifiers = [\"bold\", \"underlined\"] }",
            "\"ui.selection\"" to "{ bg = \"selection\" }",
            "\"ui.cursorline.primary\"" to "{ bg = \"line\" }",
            "\"ui.linenr\"" to "\"muted\"",
            "\"ui.linenr.selected\"" to "\"fg\"",
            "\"ui.gutter\"" to "{ bg = \"bg\" }",
            "\"ui.statusline\"" to "{ fg = \"fg\", bg = \"surface\" }",
            "\"ui.statusline.inactive\"" to "{ fg = \"muted\", bg = \"surface\" }",
            "\"ui.statusline.normal\"" to "{ fg = \"on_accent\", bg = \"accent\", modifiers = [\"bold\"] }",
            "\"ui.statusline.insert\"" to "{ fg = \"bg\", bg = \"added\", modifiers = [\"bold\"] }",
            "\"ui.statusline.select\"" to "{ fg = \"bg\", bg = \"changed\", modifiers = [\"bold\"] }",
            "\"ui.popup\"" to "{ fg = \"fg\", bg = \"surface\" }",
            "\"ui.window\"" to "\"border\"",
            "\"ui.help\"" to "{ fg = \"fg\", bg = \"surface\" }",
            "\"ui.menu\"" to "{ fg = \"fg\", bg = \"surface\" }",
            "\"ui.menu.selected\"" to "{ fg = \"fg\", bg = \"selection\" }",
            "\"ui.virtual.whitespace\"" to "\"border\"",
            "\"ui.virtual.indent-guide\"" to "\"border\"",
            "\"ui.virtual.ruler\"" to "{ bg = \"line\" }",
            "\"ui.virtual.inlay-hint\"" to "\"muted\"",
            "\"ui.highlight\"" to "{ bg = \"line\" }",
            "comment" to "{ fg = \"muted\", modifiers = [\"italic\"] }",
            "keyword" to "\"keyword\"",
            "\"keyword.control\"" to "\"keyword\"",
            "operator" to "\"operator\"",
            "punctuation" to "\"punctuation\"",
            "string" to "\"string\"",
            "\"string.special\"" to "\"constant\"",
            "\"constant.character.escape\"" to "\"constant\"",
            "constant" to "\"constant\"",
            "\"constant.numeric\"" to "\"number\"",
            "function" to "\"func\"",
            "\"function.builtin\"" to "{ fg = \"func\", modifiers = [\"italic\"] }",
            "type" to "\"type\"",
            "\"type.builtin\"" to "{ fg = \"type\", modifiers = [\"italic\"] }",
            "constructor" to "\"type\"",
            "namespace" to "\"type\"",
            "variable" to "\"fg\"",
            "\"variable.builtin\"" to "{ fg = \"constant\", modifiers = [\"italic\"] }",
            "\"variable.parameter\"" to "{ fg = \"parameter\", modifiers = [\"italic\"] }",
            "\"variable.other.member\"" to "\"property\"",
            "attribute" to "\"attribute\"",
            "tag" to "\"tag\"",
            "label" to "\"keyword\"",
            "special" to "\"attribute\"",
            "\"markup.heading\"" to "{ fg = \"keyword\", modifiers = [\"bold\"] }",
            "\"markup.bold\"" to "{ modifiers = [\"bold\"] }",
            "\"markup.italic\"" to "{ modifiers = [\"italic\"] }",
            "\"markup.link.url\"" to "{ fg = \"func\", modifiers = [\"underlined\"] }",
            "\"markup.raw\"" to "\"string\"",
            "\"markup.quote\"" to "{ fg = \"muted\", modifiers = [\"italic\"] }",
            "\"diff.plus\"" to "\"added\"",
            "\"diff.delta\"" to "\"changed\"",
            "\"diff.minus\"" to "\"removed\"",
            "error" to "\"error\"",
            "warning" to "\"warning\"",
            "info" to "\"info\"",
            "hint" to "\"hint\"",
            "\"diagnostic.error\"" to "{ underline = { color = \"error\", style = \"curl\" } }",
            "\"diagnostic.warning\"" to "{ underline = { color = \"warning\", style = \"curl\" } }",
            "\"diagnostic.info\"" to "{ underline = { color = \"info\", style = \"curl\" } }",
            "\"diagnostic.hint\"" to "{ underline = { color = \"hint\", style = \"curl\" } }",
        )
        val palette = linkedMapOf(
            "bg" to s.background, "surface" to s.surface, "line" to s.line, "selection" to s.selection, "border" to s.border,
            "fg" to s.foreground, "muted" to s.muted, "cursor" to s.cursor, "accent" to s.accent, "on_accent" to s.onAccent,
            "keyword" to x.keyword, "func" to x.function, "string" to x.string, "number" to x.number, "constant" to x.constant,
            "type" to x.type, "parameter" to x.parameter, "property" to x.property, "operator" to x.operator,
            "punctuation" to x.punctuation, "tag" to x.tag, "attribute" to x.attribute,
            "error" to s.error, "warning" to s.warning, "info" to s.info, "hint" to s.hint,
            "added" to s.added, "changed" to s.changed, "removed" to s.removed,
        )
        return buildString {
            append("# $title, $MADE.\n")
            append("# Save as ~/.config/helix/themes/${slug(title)}.toml, then set theme = \"${slug(title)}\" in config.toml\n\n")
            for ((k, v) in keys) append("$k = $v\n")
            append("\n[palette]\n")
            for ((k, v) in palette) append("$k = \"${hex(v)}\"\n")
        }
    }

    // ---- Zed ----

    private fun zed(s: CodeScheme, title: String): String {
        val x = s.syntax
        fun style(c: Colour, italic: Boolean = false, bold: Boolean = false) = LinkedHashMap<String, Any?>().apply {
            put("color", hex(c)); if (italic) put("font_style", "italic"); if (bold) put("font_weight", 700)
        }
        val styleMap = linkedMapOf<String, Any?>(
            "background" to hex(s.surface),
            "border" to hex(s.border),
            "border.variant" to hex(s.border),
            "border.focused" to hex(s.accent),
            "elevated_surface.background" to hex(s.surface),
            "surface.background" to hex(s.surface),
            "element.background" to hex(s.surface),
            "element.hover" to hex(s.line),
            "element.selected" to hex(s.selection),
            "ghost_element.hover" to hex(s.line),
            "ghost_element.selected" to hex(s.selection),
            "text" to hex(s.foreground),
            "text.muted" to hex(s.muted),
            "text.placeholder" to hex(s.muted),
            "text.accent" to hex(s.accent),
            "icon" to hex(s.foreground),
            "icon.muted" to hex(s.muted),
            "status_bar.background" to hex(s.surface),
            "title_bar.background" to hex(s.surface),
            "toolbar.background" to hex(s.background),
            "tab_bar.background" to hex(s.surface),
            "tab.active_background" to hex(s.background),
            "tab.inactive_background" to hex(s.surface),
            "panel.background" to hex(s.surface),
            "scrollbar.thumb.background" to hexA(s.muted, 0.3),
            "editor.background" to hex(s.background),
            "editor.foreground" to hex(s.foreground),
            "editor.gutter.background" to hex(s.background),
            "editor.active_line.background" to hex(s.line),
            "editor.line_number" to hex(s.muted),
            "editor.active_line_number" to hex(s.foreground),
            "editor.indent_guide" to hex(s.border),
            "editor.indent_guide_active" to hex(s.muted),
            "editor.invisible" to hex(s.border),
            "editor.wrap_guide" to hex(s.border),
            "terminal.background" to hex(s.background),
            "terminal.foreground" to hex(s.foreground),
            "error" to hex(s.error),
            "warning" to hex(s.warning),
            "info" to hex(s.info),
            "hint" to hex(s.hint),
            "success" to hex(s.added),
            "created" to hex(s.added),
            "modified" to hex(s.changed),
            "deleted" to hex(s.removed),
        )
        for (i in 0 until 16) styleMap["terminal.ansi." + (if (i < 8) "" else "bright_") + ANSI_NAMES[i % 8]] = hex(s.ansi[i])
        styleMap["players"] = listOf(linkedMapOf("cursor" to hex(s.cursor), "background" to hex(s.cursor), "selection" to hexA(s.selection, 0.8)))
        styleMap["syntax"] = linkedMapOf<String, Any?>(
            "comment" to style(x.comment, italic = true),
            "comment.doc" to style(x.comment, italic = true),
            "keyword" to style(x.keyword),
            "operator" to style(x.operator),
            "punctuation" to style(x.punctuation),
            "punctuation.bracket" to style(x.punctuation),
            "punctuation.delimiter" to style(x.punctuation),
            "string" to style(x.string),
            "string.escape" to style(x.constant),
            "string.regex" to style(x.constant),
            "number" to style(x.number),
            "boolean" to style(x.constant),
            "constant" to style(x.constant),
            "function" to style(x.function),
            "type" to style(x.type),
            "constructor" to style(x.type),
            "enum" to style(x.type),
            "variable" to style(x.variable),
            "variable.special" to style(x.constant, italic = true),
            "property" to style(x.property),
            "attribute" to style(x.attribute),
            "tag" to style(x.tag),
            "label" to style(x.keyword),
            "title" to style(x.keyword, bold = true),
            "link_uri" to style(x.function),
            "link_text" to style(x.string),
            "emphasis" to linkedMapOf("font_style" to "italic"),
            "emphasis.strong" to linkedMapOf("font_weight" to 700),
            "text.literal" to style(x.string),
        )
        return Json.write(
            linkedMapOf(
                "\$schema" to "https://zed.dev/schema/themes/v0.2.0.json",
                "name" to title,
                "author" to "WM Chroma",
                "themes" to listOf(linkedMapOf("name" to title, "appearance" to if (s.dark) "dark" else "light", "style" to styleMap)),
            ),
        ) + "\n"
    }

    // ---- Sublime Text ----

    private fun sublime(s: CodeScheme, title: String): String {
        val x = s.syntax
        fun r(name: String, scope: String, colour: String?, style: String? = null) = LinkedHashMap<String, Any?>().apply {
            put("name", name); put("scope", scope); if (colour != null) put("foreground", "var($colour)"); if (style != null) put("font_style", style)
        }
        return Json.write(
            linkedMapOf(
                "name" to title,
                "author" to "WM Chroma",
                "variables" to linkedMapOf(
                    "bg" to hex(s.background), "surface" to hex(s.surface), "line" to hex(s.line), "selection" to hex(s.selection),
                    "border" to hex(s.border), "fg" to hex(s.foreground), "muted" to hex(s.muted), "cursor" to hex(s.cursor), "accent" to hex(s.accent),
                    "keyword" to hex(x.keyword), "function" to hex(x.function), "string" to hex(x.string), "number" to hex(x.number),
                    "constant" to hex(x.constant), "type" to hex(x.type), "parameter" to hex(x.parameter), "property" to hex(x.property),
                    "operator" to hex(x.operator), "punctuation" to hex(x.punctuation), "tag" to hex(x.tag), "attribute" to hex(x.attribute),
                    "error" to hex(s.error), "warning" to hex(s.warning), "added" to hex(s.added), "changed" to hex(s.changed), "removed" to hex(s.removed),
                ),
                "globals" to linkedMapOf(
                    "background" to "var(bg)", "foreground" to "var(fg)", "caret" to "var(cursor)",
                    "line_highlight" to "var(line)", "selection" to "var(selection)", "selection_border" to "var(selection)",
                    "inactive_selection" to "var(line)", "gutter" to "var(bg)", "gutter_foreground" to "var(muted)",
                    "gutter_foreground_highlight" to "var(fg)", "invisibles" to "var(border)", "guide" to "var(border)",
                    "active_guide" to "var(muted)", "find_highlight" to "var(warning)", "find_highlight_foreground" to "var(bg)",
                    "brackets_foreground" to "var(accent)", "line_diff_added" to "var(added)", "line_diff_modified" to "var(changed)",
                    "line_diff_deleted" to "var(removed)",
                ),
                "rules" to listOf(
                    r("Comment", "comment, punctuation.definition.comment", "muted", "italic"),
                    r("Keyword", "keyword, storage.type, storage.modifier", "keyword"),
                    r("Operator", "keyword.operator, punctuation.accessor", "operator"),
                    r("String", "string, punctuation.definition.string", "string"),
                    r("Escape", "constant.character.escape, string.regexp", "constant"),
                    r("Number", "constant.numeric", "number"),
                    r("Constant", "constant.language, constant.character, constant.other, support.constant", "constant"),
                    r("Function", "entity.name.function, support.function, variable.function", "function"),
                    r("Type", "entity.name.type, entity.name.class, entity.name.namespace, support.type, support.class, entity.other.inherited-class", "type"),
                    r("Parameter", "variable.parameter", "parameter", "italic"),
                    r("Property", "variable.other.member, support.variable.property, meta.mapping.key", "property"),
                    r("Punctuation", "punctuation.separator, punctuation.terminator, punctuation.section", "punctuation"),
                    r("Tag", "entity.name.tag", "tag"),
                    r("Attribute", "entity.other.attribute-name", "attribute"),
                    r("Invalid", "invalid", "error"),
                    r("Heading", "markup.heading", "keyword", "bold"),
                    r("Inserted", "markup.inserted", "added"),
                    r("Deleted", "markup.deleted", "removed"),
                    r("Changed", "markup.changed", "changed"),
                ),
            ),
        ) + "\n"
    }

    // ---- Base16 ----

    /**
     * A Base16 scheme in the tinted-theming layout. Its sixteen slots are fixed by hue (08 red,
     * 0B green, 0D blue...), so they are filled from the terminal colours, with orange and
     * brown, which a terminal has no slot for, made between red and yellow.
     */
    private fun base16(s: CodeScheme, title: String): String {
        val a = s.ansi
        val mix = com.wasimaster.wmchroma.engine.mix.Mix
        val orange = mix.lerp(a[1], a[3], 0.5, Space.OKLCH)
        val brown = orange.oklch.let { Colour(Space.OKLCH, it.c1 * 0.8, it.c2 * 0.6, it.c3) }
        // 00 to 07 run from the background to the far end of the foreground, as Base16 orders them.
        val slots = listOf(
            s.background, s.surface, s.selection, s.muted,
            mix.lerp(s.muted, s.foreground, 0.5, Space.OKLAB), s.foreground,
            mix.lerp(s.foreground, a[15], 0.5, Space.OKLAB), a[15],
            a[1], orange, a[3], a[2], a[6], a[4], a[5], brown,
        )
        val notes = listOf(
            "Default background", "Lighter background (status bars, line numbers)", "Selection background", "Comments, invisibles, line highlighting",
            "Dark foreground (status bars)", "Default foreground", "Light foreground", "Light background",
            "Red: variables, tags, deleted", "Orange: numbers, booleans, constants", "Yellow: classes, search", "Green: strings, inserted",
            "Cyan: support, regular expressions, escapes", "Blue: functions, methods, headings", "Magenta: keywords, storage, changed", "Brown: deprecated, embedded",
        )
        return buildString {
            append("system: \"base16\"\n")
            append("name: \"${title.replace("\"", "'")}\"\n")
            append("author: \"$MADE\"\n")
            append("variant: \"${if (s.dark) "dark" else "light"}\"\n")
            append("palette:\n")
            slots.forEachIndexed { i, c -> append("  base0${hexDigits(i, 1, upper = true)}: \"${hex(c)}\" # ${notes[i]}\n") }
        }
    }

    // ---- terminals ----

    private fun alacritty(s: CodeScheme, title: String) = buildString {
        append("# $title, $MADE.\n")
        append("# Save as ~/.config/alacritty/themes/${slug(title)}.toml and add to alacritty.toml:\n")
        append("# [general]\n# import = [\"~/.config/alacritty/themes/${slug(title)}.toml\"]\n\n")
        append("[colors.primary]\nbackground = \"${hex(s.background)}\"\nforeground = \"${hex(s.foreground)}\"\n\n")
        append("[colors.cursor]\ntext = \"${hex(s.background)}\"\ncursor = \"${hex(s.cursor)}\"\n\n")
        append("[colors.vi_mode_cursor]\ntext = \"${hex(s.background)}\"\ncursor = \"${hex(s.accent)}\"\n\n")
        append("[colors.selection]\ntext = \"CellForeground\"\nbackground = \"${hex(s.selection)}\"\n\n")
        append("[colors.search.matches]\nforeground = \"${hex(s.background)}\"\nbackground = \"${hex(s.warning)}\"\n\n")
        append("[colors.normal]\n")
        for (i in 0 until 8) append("${ANSI_NAMES[i]} = \"${hex(s.ansi[i])}\"\n")
        append("\n[colors.bright]\n")
        for (i in 0 until 8) append("${ANSI_NAMES[i]} = \"${hex(s.ansi[i + 8])}\"\n")
    }

    private fun kitty(s: CodeScheme, title: String) = buildString {
        append("# $title, $MADE.\n")
        append("# Save as ~/.config/kitty/themes/${slug(title)}.conf, then: kitten themes --reload-in=all ${slug(title)}\n")
        append("# or add to kitty.conf: include themes/${slug(title)}.conf\n\n")
        append("foreground ${hex(s.foreground)}\n")
        append("background ${hex(s.background)}\n")
        append("selection_foreground ${hex(s.foreground)}\n")
        append("selection_background ${hex(s.selection)}\n")
        append("cursor ${hex(s.cursor)}\n")
        append("cursor_text_color ${hex(s.background)}\n")
        append("url_color ${hex(s.syntax.function)}\n")
        append("active_border_color ${hex(s.accent)}\n")
        append("inactive_border_color ${hex(s.border)}\n")
        append("bell_border_color ${hex(s.warning)}\n")
        append("active_tab_foreground ${hex(s.onAccent)}\n")
        append("active_tab_background ${hex(s.accent)}\n")
        append("inactive_tab_foreground ${hex(s.muted)}\n")
        append("inactive_tab_background ${hex(s.surface)}\n")
        append("tab_bar_background ${hex(s.surface)}\n")
        append("mark1_background ${hex(s.info)}\n")
        append('\n')
        for (i in 0 until 16) append("color$i ${hex(s.ansi[i])}\n")
    }

    private fun wezterm(s: CodeScheme, title: String) = buildString {
        append("# $title, $MADE.\n")
        append("# Save as ~/.config/wezterm/colors/${slug(title)}.toml, then in wezterm.lua: config.color_scheme = \"${title.replace("\"", "'")}\"\n\n")
        append("[colors]\n")
        append("foreground = \"${hex(s.foreground)}\"\n")
        append("background = \"${hex(s.background)}\"\n")
        append("cursor_bg = \"${hex(s.cursor)}\"\n")
        append("cursor_border = \"${hex(s.cursor)}\"\n")
        append("cursor_fg = \"${hex(s.background)}\"\n")
        append("selection_bg = \"${hex(s.selection)}\"\n")
        append("selection_fg = \"${hex(s.foreground)}\"\n")
        append("scrollbar_thumb = \"${hex(s.border)}\"\n")
        append("split = \"${hex(s.border)}\"\n")
        append("ansi = [${(0 until 8).joinToString(", ") { "\"${hex(s.ansi[it])}\"" }}]\n")
        append("brights = [${(8 until 16).joinToString(", ") { "\"${hex(s.ansi[it])}\"" }}]\n\n")
        append("[metadata]\n")
        append("name = \"${title.replace("\"", "'")}\"\n")
        append("author = \"$MADE\"\n")
    }

    private fun ghostty(s: CodeScheme, title: String) = buildString {
        append("# $title, $MADE.\n")
        append("# Save as ~/.config/ghostty/themes/${slug(title)}, then in the config: theme = ${slug(title)}\n\n")
        for (i in 0 until 16) append("palette = $i=${hex(s.ansi[i])}\n")
        append("background = ${hex(s.background)}\n")
        append("foreground = ${hex(s.foreground)}\n")
        append("cursor-color = ${hex(s.cursor)}\n")
        append("cursor-text = ${hex(s.background)}\n")
        append("selection-background = ${hex(s.selection)}\n")
        append("selection-foreground = ${hex(s.foreground)}\n")
    }

    private fun windowsTerminal(s: CodeScheme, title: String): String {
        val names = listOf("black", "red", "green", "yellow", "blue", "purple", "cyan", "white")
        val m = linkedMapOf<String, Any?>(
            "name" to title,
            "background" to hex(s.background),
            "foreground" to hex(s.foreground),
            "cursorColor" to hex(s.cursor),
            "selectionBackground" to hex(s.selection),
        )
        for (i in 0 until 8) m[names[i]] = hex(s.ansi[i])
        for (i in 0 until 8) m["bright" + names[i].replaceFirstChar { it.uppercase() }] = hex(s.ansi[i + 8])
        return Json.write(m) + "\n"
    }

    /** An Apple property list of colours, as iTerm2 imports from Settings › Profiles › Colors. */
    private fun iterm2(s: CodeScheme): String {
        fun entry(key: String, c: Colour, alpha: Double = 1.0): String {
            val r = c.mapped(Gamut.SRGB).to(Space.SRGB)
            fun n(v: Double) = fixed(v.coerceIn(0.0, 1.0), 6)
            return "\t<key>$key</key>\n\t<dict>\n" +
                "\t\t<key>Alpha Component</key>\n\t\t<real>${n(alpha)}</real>\n" +
                "\t\t<key>Blue Component</key>\n\t\t<real>${n(r.c3)}</real>\n" +
                "\t\t<key>Color Space</key>\n\t\t<string>sRGB</string>\n" +
                "\t\t<key>Green Component</key>\n\t\t<real>${n(r.c2)}</real>\n" +
                "\t\t<key>Red Component</key>\n\t\t<real>${n(r.c1)}</real>\n" +
                "\t</dict>\n"
        }
        return buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n")
            append("<plist version=\"1.0\">\n<dict>\n")
            for (i in 0 until 16) append(entry("Ansi $i Color", s.ansi[i]))
            append(entry("Background Color", s.background))
            append(entry("Badge Color", s.accent, 0.5))
            append(entry("Bold Color", s.foreground))
            append(entry("Cursor Color", s.cursor))
            append(entry("Cursor Guide Color", s.line, 0.25))
            append(entry("Cursor Text Color", s.background))
            append(entry("Foreground Color", s.foreground))
            append(entry("Link Color", s.syntax.function))
            append(entry("Selected Text Color", s.foreground))
            append(entry("Selection Color", s.selection))
            append("</dict>\n</plist>\n")
        }
    }

    private fun termux(s: CodeScheme, title: String) = buildString {
        append("# $title, $MADE.\n")
        append("# Save as ~/.termux/colors.properties, then run termux-reload-settings\n")
        append("background=${hex(s.background)}\n")
        append("foreground=${hex(s.foreground)}\n")
        append("cursor=${hex(s.cursor)}\n")
        for (i in 0 until 16) append("color$i=${hex(s.ansi[i])}\n")
    }

    private fun xresources(s: CodeScheme, title: String) = buildString {
        append("! $title, $MADE.\n")
        append("! Add to ~/.Xresources, then run xrdb -merge ~/.Xresources\n")
        append("*.foreground: ${hex(s.foreground)}\n")
        append("*.background: ${hex(s.background)}\n")
        append("*.cursorColor: ${hex(s.cursor)}\n")
        for (i in 0 until 16) append("*.color$i: ${hex(s.ansi[i])}\n")
    }

    private fun foot(s: CodeScheme, title: String) = buildString {
        append("# $title, $MADE.\n")
        append("# Save as ~/.config/foot/${slug(title)}.ini and add to foot.ini: include=~/.config/foot/${slug(title)}.ini\n\n")
        append("[cursor]\ncolor=${bare(s.background)} ${bare(s.cursor)}\n\n")
        append("[colors]\n")
        append("foreground=${bare(s.foreground)}\n")
        append("background=${bare(s.background)}\n")
        append("selection-foreground=${bare(s.foreground)}\n")
        append("selection-background=${bare(s.selection)}\n")
        append("urls=${bare(s.syntax.function)}\n")
        for (i in 0 until 8) append("regular$i=${bare(s.ansi[i])}\n")
        for (i in 0 until 8) append("bright$i=${bare(s.ansi[i + 8])}\n")
    }
}
