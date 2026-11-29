package com.wasimaster.wmchroma.ui.capture

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.ScreenPickActivity
import com.wasimaster.wmchroma.data.HistoryItem
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.tiles.PickTileService
import com.wasimaster.wmchroma.tiles.PickTileState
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
    val tileAdded = PickTileState.added(context)
    TabScaffold(stringResource(R.string.tab_capture), open) {
        // One column of ways in on a phone; side by side wherever two or more fit across.
        val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan) = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            androidx.compose.foundation.lazy.grid.GridCells.Adaptive(320.dp), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Way(Icons.Outlined.PhotoCamera, R.string.capture_camera, R.string.capture_camera_sum) { haptics.click(); open("capture/camera") } }
            item { Way(Icons.Outlined.PhotoLibrary, R.string.capture_photo, R.string.capture_photo_sum) { haptics.click(); open("capture/photo") } }
            item {
                Way(Icons.Outlined.Colorize, R.string.capture_screen, if (Build.VERSION.SDK_INT >= 37) R.string.capture_screen_sum_17 else R.string.capture_screen_sum) {
                    haptics.click()
                    context.startActivity(Intent(context, ScreenPickActivity::class.java).putExtra(ScreenPickActivity.EXTRA_DELAY, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            item {
                Way(Icons.Outlined.ZoomIn, R.string.capture_loupe, R.string.capture_loupe_sum) {
                    haptics.click()
                    context.startActivity(Intent(context, ScreenPickActivity::class.java).putExtra(ScreenPickActivity.EXTRA_LIVE, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            if (Build.VERSION.SDK_INT >= 27) item {
                val name = stringResource(R.string.capture_wallpaper_name)
                val none = stringResource(R.string.capture_wallpaper_none)
                Way(Icons.Outlined.Wallpaper, R.string.capture_wallpaper, R.string.capture_wallpaper_sum) {
                    val colours = com.wasimaster.wmchroma.ui.common.wallpaperColours(context)
                    if (colours.isEmpty()) { haptics.reject(); host.say(none) } else {
                        haptics.confirm()
                        host.write {
                            val id = host.store.createPalette(name, colours)
                            Wiring.pending.value = com.wasimaster.wmchroma.Pending.Go("palette/$id")
                        }
                    }
                }
            }
            // Gone once the tile is in Quick Settings; back if it is taken out.
            if (Build.VERSION.SDK_INT >= 33 && !tileAdded) item(span = full) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Screenshot, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.tile_hint), Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = {
                        val sbm = context.getSystemService(StatusBarManager::class.java)
                        if (sbm == null) host.say(context.getString(R.string.trigger_tile_how_manual)) else sbm.requestAddTileService(
                            ComponentName(context, PickTileService::class.java),
                            context.getString(R.string.tile_pick),
                            AndroidIcon.createWithResource(context, R.drawable.ic_tile_pick),
                            context.mainExecutor,
                        ) { result ->
                            when (result) {
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> PickTileState.set(context, true)
                                // Android shows nothing when the tile is there already, so say it here.
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                                    PickTileState.set(context, true)
                                    host.say(context.getString(R.string.tile_already))
                                }
                                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> {}
                                // Refused by the system: the shade still takes it by hand.
                                else -> host.say(context.getString(R.string.trigger_tile_how_manual))
                            }
                        }
                    }) { Text(stringResource(R.string.tile_add)) }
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
private fun Way(icon: ImageVector, @StringRes title: Int, @StringRes summary: Int, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 88.dp).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(start = 20.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
