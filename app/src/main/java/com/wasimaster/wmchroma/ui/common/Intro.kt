package com.wasimaster.wmchroma.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoCamera
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class IntroPage(val icon: ImageVector, val title: Int, val body: Int)

private val PAGES = listOf(
    IntroPage(Icons.Outlined.Colorize, R.string.intro_pick_title, R.string.intro_pick_body),
    IntroPage(Icons.Outlined.PhotoCamera, R.string.intro_capture_title, R.string.intro_capture_body),
    IntroPage(Icons.Outlined.Inventory2, R.string.intro_tray_title, R.string.intro_tray_body),
    IntroPage(Icons.Outlined.Science, R.string.intro_lab_title, R.string.intro_lab_body),
)

/**
 * A short tour of the app, shown over everything the first time it opens: four pages, one per
 * place, each a picture and two lines. Skip ends it at once; it never comes back on its own.
 */
@Composable
fun IntroTour() {
    val host = LocalHost.current
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!host.prefs[S.guides]) return@LaunchedEffect
        show = withContext(Dispatchers.IO) { host.store.sessionGet(KEY) } == null
    }
    fun done() { show = false; host.write { host.store.sessionPut(KEY, "1") } }
    AnimatedVisibility(show, enter = fadeIn(), exit = fadeOut()) {
        val pager = rememberPagerState { PAGES.size }
        val scope = rememberCoroutineScope()
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
                // Swallow taps, so nothing under the tour reacts.
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .statusBarsPadding().navigationBarsPadding(),
        ) {
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = ::done) { Text(stringResource(R.string.intro_skip)) }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val page = PAGES[i]
                Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(120.dp).clip(SquircleShape(36.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(page.icon, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Text(stringResource(page.title), Modifier.padding(top = 32.dp).semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Text(stringResource(page.body), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in PAGES.indices) Box(
                        Modifier.size(if (i == pager.currentPage) 10.dp else 8.dp).clip(CircleShape)
                            .background(if (i == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    )
                }
                Spacer(Modifier.weight(1f))
                val last = pager.currentPage == PAGES.lastIndex
                Button(onClick = { if (last) done() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                    Text(stringResource(if (last) R.string.intro_start else R.string.intro_next))
                }
            }
        }
    }
}

private const val KEY = "intro_seen"
