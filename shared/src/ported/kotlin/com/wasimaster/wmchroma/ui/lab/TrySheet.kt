// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/TrySheet.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BlurOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Code
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Contrast
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Gradient
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Palette
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Smartphone
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Wallpaper

/** A tool a set of colours can be tried in: where it opens, and how the Try sheet shows it. */
class TryPlace(val route: String, val title: Int, val summary: Int, val icon: ImageVector)

/** Everywhere a palette can be tried, in the order the Try sheet lists them. */
val TRY_PLACES = listOf(
    TryPlace("lab/playground", R.string.tool_playground, R.string.try_playground_sum, Icons.Outlined.Smartphone),
    TryPlace("lab/theme", R.string.tool_theme, R.string.try_theme_sum, Icons.Outlined.Palette),
    TryPlace("lab/wallpaper", R.string.tool_wall, R.string.try_wall_sum, Icons.Outlined.Wallpaper),
    TryPlace("lab/code", R.string.tool_code, R.string.try_code_sum, Icons.Outlined.Code),
    TryPlace("lab/mesh", R.string.tool_mesh, R.string.try_mesh_sum, Icons.Outlined.BlurOn),
    TryPlace("lab/gradient", R.string.tool_gradient, R.string.try_gradient_sum, Icons.Outlined.Gradient),
    TryPlace("lab/contrast", R.string.tool_contrast, R.string.try_contrast_sum, Icons.Outlined.Contrast),
    TryPlace("lab/vision", R.string.tool_vision, R.string.try_vision_sum, Icons.Outlined.Visibility),
)

/** The route that opens [route] on the Lab's set just handed over, rather than on what it had before. */
fun tryRoute(route: String): String = when (route) {
    "lab/theme" -> "lab/theme?from=set"
    "lab/mesh" -> "lab/mesh?fresh=true"
    else -> route
}

/**
 * Where to try [colours]: every tool that can show them, each with a line on what it shows and
 * its icon on one of the colours, so the choice is the person's rather than a default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrySheet(colours: List<Colour>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val haptics = rememberHaptics()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text(stringResource(R.string.try_sheet_title), Modifier.padding(horizontal = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            if (colours.isNotEmpty()) ColourStrip(colours, Modifier.padding(vertical = 12.dp).fillMaxWidth().height(28.dp).clip(SquircleShape(10.dp)))
            // Two across: each place a card with its icon on one of the palette's colours.
            for (row in TRY_PLACES.withIndex().chunked(2)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((i, place) in row) {
                        val tint = colours.getOrNull(i % maxOf(1, colours.size))?.shown() ?: MaterialTheme.colorScheme.primary
                        Surface(
                            onClick = { haptics.confirm(); onDismiss(); onPick(place.route) },
                            shape = SquircleShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.weight(1f).heightIn(min = 104.dp),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Box(Modifier.size(36.dp).clip(SquircleShape(11.dp)).background(tint), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                    Icon(place.icon, null, Modifier.size(20.dp), tint = contentOn(tint))
                                }
                                Text(stringResource(place.title), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(place.summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}
