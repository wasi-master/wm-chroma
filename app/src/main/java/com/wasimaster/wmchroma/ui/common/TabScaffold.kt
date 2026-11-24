package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.ArrowBack
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Menu
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Settings

/** The animation scope of the screen's place in the navigation graph, for shared elements. */
val LocalNavScope = staticCompositionLocalOf<androidx.compose.animation.AnimatedVisibilityScope?> { null }

/** The route of the screen, without its arguments: "lab/harmony", say. */
val LocalRoute = staticCompositionLocalOf<String?> { null }

/**
 * Shares this element's bounds, under [key], between the screens a navigation moves between:
 * a Lab card's title flies up into the tool's bar. Does nothing outside the graph.
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTitle(key: String): Modifier {
    val shared = com.wasimaster.wmsuite.settings.LocalSharedTransition.current ?: return this
    val scope = LocalNavScope.current ?: return this
    return with(shared) {
        this@sharedTitle.sharedBounds(rememberSharedContentState("title-$key"), scope, resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.scaleToBounds())
    }
}

/** The same element on two screens, moving and resizing from one to the other as the screen changes. */
@Composable
fun Modifier.sharedPiece(key: String, remeasure: Boolean = false): Modifier {
    val shared = com.wasimaster.wmsuite.settings.LocalSharedTransition.current ?: return this
    val scope = LocalNavScope.current ?: return this
    return with(shared) {
        if (remeasure) this@sharedPiece.sharedBounds(rememberSharedContentState(key), scope, resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.RemeasureToBounds)
        else this@sharedPiece.sharedElement(rememberSharedContentState(key), scope)
    }
}

/** Opens a route inside the app, keeping the current screen underneath; a no-op outside the graph. */
val LocalOpen = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Opens the navigation menu when the tabs live in one instead of a bottom bar; null otherwise. */
val LocalNavMenu = staticCompositionLocalOf<(() -> Unit)?> { null }

/** How tall a tab's top bar is: shorter than Material's 64dp, since every tab has little in it. */
val TAB_BAR_HEIGHT = 52.dp

/** A tab's frame: its name, its own actions, and the gear to settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabScaffold(
    title: String,
    open: (String) -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val menu = LocalNavMenu.current
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            navigationIcon = { if (menu != null) IconButton(onClick = menu, modifier = Modifier.coachTarget("nav-lab")) { Icon(Icons.Outlined.Menu, stringResource(R.string.open_menu)) } },
            expandedHeight = TAB_BAR_HEIGHT,
            actions = {
                actions()
                IconButton(onClick = { open("settings") }) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** A tool's frame inside a tab: a back arrow, a title and actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                val route = LocalRoute.current
                Text(title, if (route != null) Modifier.sharedTitle(route) else Modifier, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) } },
            actions = actions,
            expandedHeight = TAB_BAR_HEIGHT,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** What a place says before it has anything in it. */
@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
