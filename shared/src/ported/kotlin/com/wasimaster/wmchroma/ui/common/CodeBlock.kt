// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/CodeBlock.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy

/** The colours code is drawn in, from the theme so it reads in light and dark. */
@Immutable
data class CodeColours(val plain: Color, val comment: Color, val keyword: Color, val function: Color, val string: Color, val number: Color, val name: Color)

@Composable
fun codeColours(): CodeColours {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    return CodeColours(
        plain = cs.onSurface,
        comment = cs.onSurfaceVariant.copy(alpha = 0.8f),
        keyword = cs.primary,
        function = cs.tertiary,
        string = if (dark) Color(0xFF8BD49C) else Color(0xFF2E7D32),
        number = if (dark) Color(0xFFF2B872) else Color(0xFFA0510E),
        name = cs.secondary,
    )
}

// One pass picks out comments, strings, functions, tags, property and attribute names, numbers
// and keywords, the first that matches at each point; colour values are marked after, on top.
private val TOKENS = Regex(
    """(?<comment>//[^\n]*|/\*[\s\S]*?\*/|<!--[\s\S]*?-->)""" +
        """|(?<string>"(?:[^"\\\n]|\\.)*"|'(?:[^'\\\n]|\\.)*')""" +
        """|(?<function>\b[A-Za-z_][\w-]*(?=\())""" +
        """|(?<tag></?[A-Za-z][\w:.-]*)""" +
        """|(?<name>(?<![\w#-])-{0,2}[a-z][\w-]*(?=\s*:(?!:))|\b[A-Za-z_:][\w:.-]*(?==))""" +
        """|(?<number>(?<![\w#])-?\d+(?:\.\d+)?(?:%|deg|px|dp|sp|em|rem|f)?\b%?)""" +
        """|(?<keyword>\b(?:val|var|fun|import|package|class|object|data|private|public|internal|override|return|let|static|final|const|struct|extension|enum|true|false|null|nil|in|from|at|to|theme|extend|func|some|var|final|Color|@theme|@layer|@media|:root)\b)""",
)

private val COLOUR = Regex("""#[0-9a-fA-F]{8}\b|#[0-9a-fA-F]{6}\b|#[0-9a-fA-F]{3,4}\b|0x[0-9a-fA-F]{8}\b|\b(?:oklch|oklab|rgb|rgba|hsl|hsla|lab|lch|hwb|color)\([^()]*\)""")

/**
 * Code coloured the way an editor colours it, with every colour value shown on its own colour,
 * so the values are easy to find and check at a glance.
 */
fun highlight(code: String, c: CodeColours): AnnotatedString = buildAnnotatedString {
    append(code)
    addStyle(SpanStyle(color = c.plain), 0, code.length)
    for (m in TOKENS.findAll(code)) {
        val g = m.groups
        val style = when {
            g["comment"] != null -> SpanStyle(color = c.comment, fontStyle = FontStyle.Italic)
            g["string"] != null -> SpanStyle(color = c.string)
            g["function"] != null -> SpanStyle(color = c.function)
            g["tag"] != null -> SpanStyle(color = c.keyword, fontWeight = FontWeight.Medium)
            g["name"] != null -> SpanStyle(color = c.name)
            g["number"] != null -> SpanStyle(color = c.number)
            g["keyword"] != null -> SpanStyle(color = c.keyword, fontWeight = FontWeight.SemiBold)
            else -> null
        } ?: continue
        addStyle(style, m.range.first, m.range.last + 1)
    }
    for (m in COLOUR.findAll(code)) {
        val text = m.value.let { if (it.startsWith("0x")) "#" + it.drop(4) + it.substring(2, 4) else it }
        val colour = Parse.colour(text) ?: continue
        val bg = colour.toCompose()
        addStyle(SpanStyle(background = bg, color = contentOn(bg), fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Normal), m.range.first, m.range.last + 1)
    }
}

/**
 * A block of code: highlighted, selectable, and scrolling inside a box no taller than
 * [maxHeight], so long code never pushes the rest of the screen away or gets cut off with "…".
 * A copy button sits in its corner when [onCopy] is given.
 */
@Composable
fun CodeBlock(code: String, modifier: Modifier = Modifier, maxHeight: Dp = 280.dp, onCopy: (() -> Unit)? = null) {
    val colours = codeColours()
    val text = remember(code, colours) { highlight(code, colours) }
    Box(modifier.fillMaxWidth().heightIn(max = maxHeight).clip(SquircleShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        // No selection container: it re-measured the whole block on every frame the page
        // scrolled. The copy button takes it all.
        Text(
            text,
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = if (onCopy != null) 52.dp else 12.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            softWrap = false,
        )
        if (onCopy != null) FilledTonalIconButton(onClick = onCopy, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(36.dp)) {
            Icon(Icons.Outlined.ContentCopy, stringResource(R.string.copy), Modifier.size(18.dp))
        }
    }
}
