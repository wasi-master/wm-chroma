// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/WallpaperSize.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.ui.semantics.error
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.art.Frame
import com.wasimaster.wmchroma.engine.art.PictureSizes
import com.wasimaster.wmchroma.engine.art.PixelSize
import com.wasimaster.wmchroma.engine.art.SizeChoice
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check

/** Keeps the size chosen through a turn of the phone. */
internal val SizeChoiceSaver: Saver<SizeChoice, Any> = listSaver(
    save = { listOf<Any>(it.frame.id, it.short, it.wide, it.custom.w, it.custom.h) },
    restore = { SizeChoice(Frame.of(it[0] as String), it[1] as Int, it[2] as Boolean, PixelSize(it[3] as Int, it[4] as Int)) },
)

/** A shape's name: a ratio is written width first, as the picture stands. */
@Composable
private fun frameWords(frame: Frame, wide: Boolean): String = when (frame) {
    Frame.SCREEN -> stringResource(R.string.wall_size_screen)
    Frame.CUSTOM -> stringResource(R.string.wall_size_custom)
    else -> frame.id.split('-').let { (long, short) -> if (wide) "$long:$short" else "$short:$long" }
}

@Composable
private fun pixelWords(s: PixelSize): String = stringResource(R.string.wall_size_px, s.w, s.h)

/** The shape and size chosen, in a few words. */
@Composable
internal fun sizeWords(choice: SizeChoice, size: PixelSize): String =
    stringResource(R.string.wall_size_value, frameWords(choice.frame, choice.wide), pixelWords(size))

/** A wallpaper's shape, which way up it is and its resolution, or a width and height typed in. */
@Composable
internal fun SizeOptions(choice: SizeChoice, device: PixelSize, onChange: (SizeChoice) -> Unit) {
    val size = choice.size(device)
    Chips(stringResource(R.string.wall_size_shape), Frame.entries, choice.frame, { frameWords(it, choice.wide) }) {
        // A custom size starts from the one it takes over from.
        onChange(if (it == Frame.CUSTOM) choice.copy(frame = it, custom = size) else choice.copy(frame = it))
    }
    if (choice.frame == Frame.CUSTOM) {
        CustomSize(choice.custom) { onChange(choice.copy(custom = it)) }
        return
    }
    if (choice.frame != Frame.SQUARE) {
        Chips(
            stringResource(R.string.wall_size_way), listOf(false, true), choice.wide,
            { stringResource(if (it) R.string.wall_size_wide else R.string.wall_size_upright) },
        ) { onChange(choice.copy(wide = it)) }
    }
    val sizes = remember(choice.frame, choice.wide, device) { PictureSizes.choices(choice.frame, device).map { it.turned(choice.wide) } }
    Chips(stringResource(R.string.wall_size_resolution), sizes, size, { pixelWords(it) }) {
        // This screen's own size is kept as that, so it is still right on a foldable's other screen.
        val own = choice.frame == Frame.SCREEN && it.short == PictureSizes.fitted(device).short
        onChange(choice.copy(short = if (own) 0 else it.short))
    }
}

/** A width and a height to type. A size that is not allowed is marked, and the last one that was stays. */
@Composable
private fun CustomSize(start: PixelSize, onSize: (PixelSize) -> Unit) {
    var w by remember { mutableStateOf("${start.w}") }
    var h by remember { mutableStateOf("${start.h}") }
    fun read(): PixelSize? {
        val across = w.toIntOrNull() ?: return null
        val down = h.toIntOrNull() ?: return null
        return PixelSize(across, down).takeIf(PictureSizes::allowed)
    }
    val wrong = read() == null
    val range = stringResource(R.string.wall_size_range, PictureSizes.MIN_SIDE, PictureSizes.MAX_SIDE)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SideField(stringResource(R.string.wall_size_width), w, wrong, range, ImeAction.Next, Modifier.weight(1f)) { w = it; read()?.let(onSize) }
        SideField(stringResource(R.string.wall_size_height), h, wrong, range, ImeAction.Done, Modifier.weight(1f)) { h = it; read()?.let(onSize) }
    }
    Text(
        range,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SideField(label: String, text: String, wrong: Boolean, range: String, ime: ImeAction, modifier: Modifier, onText: (String) -> Unit) {
    // A reader hears why the size is not taken, not only that it is wrong.
    OutlinedTextField(
        text, { t -> onText(t.filter { it in '0'..'9' }.take(4)) }, modifier.semantics { if (wrong) error(range) },
        singleLine = true,
        label = { Text(label) },
        isError = wrong,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ime),
    )
}

/** A few choices under their name, the one in force ticked. */
@Composable
private fun <T> Chips(title: String, options: List<T>, chosen: T, words: @Composable (T) -> String, onPick: (T) -> Unit) {
    val haptics = rememberHaptics()
    Text(title, Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge)
    FlowRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (o in options) {
            val on = o == chosen
            FilterChip(
                on, { if (!on) { haptics.tick(); onPick(o) } }, label = { Text(words(o)) },
                leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
            )
        }
    }
}
