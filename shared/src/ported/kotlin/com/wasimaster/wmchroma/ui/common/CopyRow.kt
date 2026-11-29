// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/CopyRow.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import kotlinx.coroutines.delay

/** Copies [text] with the confirm feel, and gives back a counter that ticks once per copy for a glyph to answer. */
@Composable
fun rememberCopier(): (String) -> Unit {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    return remember(host, haptics) { { text: String -> host.copy(text); haptics.confirm() } }
}

/**
 * A copy glyph that turns into a tick for a moment after [copies] changes, as the person asked
 * for something and it happened.
 */
@Composable
fun CopyGlyph(copies: Int) {
    val motion = LocalMotion.current
    var ticked by remember { mutableStateOf(false) }
    LaunchedEffect(copies) {
        if (copies == 0) return@LaunchedEffect
        ticked = true
        delay(1300)
        ticked = false
    }
    AnimatedContent(ticked, transitionSpec = { (fadeIn(motion.fadeIn()) + scaleIn(motion.snap(), initialScale = 0.6f)) togetherWith fadeOut(motion.fadeOut()) }, label = "copy") { done ->
        Icon(if (done) Icons.Outlined.Check else Icons.Outlined.ContentCopy, null, Modifier.size(20.dp), tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One format of a colour: what it is called, how it reads, and a tap to copy it. */
@Composable
fun FormatRow(label: String, value: String, modifier: Modifier = Modifier) {
    val copy = rememberCopier()
    var copies by remember { mutableIntStateOf(0) }
    val copyLabel = stringResource(R.string.copy_value, label)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClickLabel = copyLabel) { copy(value); copies++ }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        CopyGlyph(copies)
    }
}

/**
 * A field that takes a colour in any syntax the app reads, with the colour it found beside it.
 * Done stays off until the text is a colour.
 */
@Composable
fun ColourEntryDialog(initial: String, onDismiss: () -> Unit, onColour: (Colour) -> Unit) {
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val parsed = remember(field.text) { Parse.colour(field.text) }
    val focus = remember { FocusRequester() }
    val bad = field.text.isNotBlank() && parsed == null
    val unknown = stringResource(R.string.entry_unknown)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        field, { field = it }, Modifier.weight(1f).focusRequester(focus).semantics { if (bad) error(unknown) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        label = { Text(stringResource(R.string.entry_title)) },
                        // The help sits under the field, so TalkBack reads it with the field.
                        supportingText = { Text(stringResource(if (bad) R.string.entry_unknown else R.string.entry_help)) },
                        isError = bad,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { parsed?.let(onColour) }),
                    )
                    Spacer(Modifier.width(12.dp))
                    if (parsed != null) Swatch(parsed, Modifier.size(44.dp), SquircleShape(10.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = { parsed?.let(onColour) }, enabled = parsed != null) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** A semantics click label for a row that only reads. */
fun Modifier.describedClick(label: String, action: () -> Unit) = semantics { onClick(label) { action(); true } }
