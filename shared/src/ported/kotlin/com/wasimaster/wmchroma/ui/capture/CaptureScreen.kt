// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/capture/CaptureScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.capture

import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.compat.LocalContext
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.HistoryItem
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Swatch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.wasimaster.wmchroma.ui.common.TabScaffold
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoCamera
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Wallpaper
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ZoomIn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoLibrary
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Screenshot

/** The three ways in: the camera, a photo, the screen. Recent captures sit underneath. */
@Composable
fun CaptureScreen(open: (String) -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val recent by rememberQuery(emptyList<HistoryItem>()) { s -> s.history(60).filter { it.source == Source.CAMERA || it.source == Source.PHOTO || it.source == Source.SCREEN }.take(24) }
    TabScaffold(stringResource(R.string.tab_capture), open) {
        // One column of ways in on a phone; side by side wherever two or more fit across.
        val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan) = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            androidx.compose.foundation.lazy.grid.GridCells.Adaptive(320.dp), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Way(Icons.Outlined.PhotoLibrary, R.string.capture_photo, stringResource(R.string.capture_photo_sum)) { haptics.click(); open("capture/photo") } }
            if (Wiring.platform.capturesScreen) item {
                Way(Icons.Outlined.Colorize, R.string.capture_screen, com.wasimaster.wmchroma.res.OwnText.captureScreen) {
                    host.scope.launch {
                        captureScreen(host, open) { c -> host.session.commit(c); Wiring.pending.value = com.wasimaster.wmchroma.Pending.Go("pick") }
                    }
                }
            }
            if (recent.isNotEmpty()) {
                item(span = full) { Text(stringResource(R.string.capture_recent), Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                item(span = full) {
                    val openLabel = stringResource(R.string.open_details)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recent, key = { it.id }) { h ->
                            Swatch(
                                h.colour, Modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = openLabel) { host.openDetail(h.colour) },
                                SquircleShape(10.dp), label = spoken(host.prefs, h.colour, nameOf(h.colour)),
                            )
                        }
                    }
                }
            } else {
                item(span = full) { Text(stringResource(R.string.capture_recent_none), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun Way(icon: ImageVector, title: Int, summary: String, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 88.dp).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(start = 20.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
