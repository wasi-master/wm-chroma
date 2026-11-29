// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/TabScaffold.kt by shared/tools/port_ui.py. Do not edit.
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
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.ArrowBack
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Menu
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Settings

/** The animation scope of the screen's place in the navigation graph, for shared elements. */
val LocalNavScope = staticCompositionLocalOf<androidx.compose.animation.AnimatedVisibilityScope?> { null }

/** The route of the screen, without its arguments: "lab/harmony", say. */
val LocalRoute = staticCompositionLocalOf<String?> { null }

/**
 * How long a move between screens takes: every screen's slide and fade, and every flight
 * between them, run on this one clock, so none is still moving once the screens have settled.
 */
fun navMillis(motion: com.wasimaster.wmchroma.ui.kit.Motion): Int = if (motion.still) 0 else (320 / motion.speed).toInt()

/**
 * A flight between screens, on the screens' own clock and curve. On a spring of its own, a
 * flight cut short by a quick Back outran the screens: they settled, and what had flown hung
 * over the screen underneath, half faded, until its spring ran out.
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
private fun navBounds(): androidx.compose.animation.BoundsTransform {
    val ms = navMillis(com.wasimaster.wmchroma.ui.kit.LocalMotion.current)
    return androidx.compose.runtime.remember(ms) {
        androidx.compose.animation.BoundsTransform { _, _ -> androidx.compose.animation.core.tween(ms, easing = androidx.compose.animation.core.FastOutSlowInEasing) }
    }
}

/**
 * The two ends of a shared title crossing over within the move: the one being left fades in the
 * first half, the one arriving in the second, overlapping only a little in the middle. Two copies
 * of the same words both at half strength read as a smudge rather than as one title.
 */
@Composable
private fun titleFades(): Pair<androidx.compose.animation.EnterTransition, androidx.compose.animation.ExitTransition> {
    val ms = navMillis(com.wasimaster.wmchroma.ui.kit.LocalMotion.current)
    return androidx.compose.runtime.remember(ms) {
        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ms * 6 / 10, delayMillis = ms * 4 / 10)) to
            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ms * 6 / 10))
    }
}

/** The same crossing for two looks of one thing, a swatch and a band: evenly over the move. */
@Composable
private fun morphFades(): Pair<androidx.compose.animation.EnterTransition, androidx.compose.animation.ExitTransition> {
    val ms = navMillis(com.wasimaster.wmchroma.ui.kit.LocalMotion.current)
    return androidx.compose.runtime.remember(ms) {
        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ms)) to androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ms))
    }
}

/**
 * Shares this element's bounds, under [key], between the screens a navigation moves between:
 * a Lab card's title flies up into the tool's bar. Does nothing outside the graph, or with
 * flights between screens turned off.
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTitle(key: String): Modifier {
    val shared = com.wasimaster.wmsuite.settings.LocalSharedTransition.current ?: return this
    val scope = LocalNavScope.current ?: return this
    val (enter, exit) = titleFades()
    val bounds = navBounds()
    return with(shared) {
        this@sharedTitle.sharedBounds(
            rememberSharedContentState("title-$key"), scope,
            enter = enter, exit = exit, boundsTransform = bounds,
            // Titles start at their start edge on both screens, so the words grow from there.
            resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.scaleToBounds(androidx.compose.ui.layout.ContentScale.FillWidth, Alignment.CenterStart),
            zIndexInOverlay = 1f,
        )
    }
}

/**
 * The same thing drawn differently on two screens: the bounds move and scale from one to the
 * other while the two looks crossfade, so a small swatch can grow into a full band.
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedMorph(key: String): Modifier {
    val shared = com.wasimaster.wmsuite.settings.LocalSharedTransition.current ?: return this
    val scope = LocalNavScope.current ?: return this
    val (enter, exit) = morphFades()
    val bounds = navBounds()
    return with(shared) {
        this@sharedMorph.sharedBounds(rememberSharedContentState(key), scope, enter = enter, exit = exit, boundsTransform = bounds, resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.scaleToBounds())
    }
}

/** The same element on two screens, moving and resizing from one to the other as the screen changes. */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedPiece(key: String, remeasure: Boolean = false): Modifier {
    val shared = com.wasimaster.wmsuite.settings.LocalSharedTransition.current ?: return this
    val scope = LocalNavScope.current ?: return this
    val bounds = navBounds()
    return with(shared) {
        if (remeasure) {
            val (enter, exit) = morphFades()
            this@sharedPiece.sharedBounds(rememberSharedContentState(key), scope, enter = enter, exit = exit, boundsTransform = bounds, resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.RemeasureToBounds)
        } else this@sharedPiece.sharedElement(rememberSharedContentState(key), scope, boundsTransform = bounds)
    }
}

/** Opens a route inside the app, keeping the current screen underneath; a no-op outside the graph. */
val LocalOpen = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Opens the navigation menu when the tabs live in one instead of a bottom bar; null otherwise. */
val LocalNavMenu = staticCompositionLocalOf<(() -> Unit)?> { null }

/** How tall a tab's top bar is: shorter than Material's 64dp, since every tab has little in it. */
val TAB_BAR_HEIGHT = 52.dp

/** [TAB_BAR_HEIGHT], grown with the font size so a large title is not cut off. */
@Composable
private fun barHeight(): androidx.compose.ui.unit.Dp {
    val line = MaterialTheme.typography.titleLarge.lineHeight
    if (!line.isSp) return TAB_BAR_HEIGHT
    // 28sp of line and 24dp round it at the default size, which is the 52dp.
    val grown = with(androidx.compose.ui.platform.LocalDensity.current) { line.toDp() } + 24.dp
    return if (grown > TAB_BAR_HEIGHT) grown else TAB_BAR_HEIGHT
}

/**
 * A tab's frame: its name, its own actions, and the gear to settings. With [selecting] set
 * (things chosen with a long press, say) the bar turns into that mode's bar: a close button,
 * the count as its title and only the given actions, the gear stepping aside. With [searching]
 * set the title gives way to a search field and the actions step aside for it; a selection
 * made while searching still takes the bar over, and hands it back when it closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabScaffold(
    title: String,
    open: (String) -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    selecting: Selecting? = null,
    searching: Searching? = null,
    content: @Composable () -> Unit,
) {
    val menu = LocalNavMenu.current
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    val on = selecting != null
    val mode = when { on -> BarMode.SELECT; searching != null -> BarMode.SEARCH; else -> BarMode.TITLE }
    // The last search shown, so the field does not empty itself while the bar turns back.
    var lastSearch by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Searching?>(null) }
    if (searching != null) lastSearch = searching
    val bar by androidx.compose.animation.animateColorAsState(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, motion.snap(), label = "bar")
    // The last count shown, so the title does not go blank while the bar turns back.
    var lastTitle by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    if (selecting != null) lastTitle = selecting.title
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                // The field and the title replace each other as whole stages, the way WM Keyboard's search does.
                androidx.compose.animation.AnimatedContent(mode == BarMode.SEARCH, transitionSpec = { searchStageTransform(motion) }, label = "search") { typing ->
                    val s = lastSearch
                    if (typing && s != null) {
                        val takeCaret = androidx.compose.runtime.remember { s.query.isEmpty() }
                        SearchField(s.query, s.onQuery, s.hint, motion, Modifier.fillMaxWidth(), takeCaret)
                    } else {
                        val shown = if (on) lastTitle else title
                        // Said from one node that stays while the words cross-fade, so a new count is a change
                        // TalkBack hears: the count of things chosen is read out as each one is picked.
                        androidx.compose.animation.AnimatedContent(
                            shown,
                            Modifier.clearAndSetSemantics { contentDescription = shown; heading(); if (on) liveRegion = LiveRegionMode.Polite },
                            transitionSpec = { androidx.compose.animation.fadeIn(motion.fadeIn()) togetherWith androidx.compose.animation.fadeOut(motion.fadeOut()) },
                            label = "title",
                        ) { Text(it, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            },
            navigationIcon = {
                androidx.compose.animation.AnimatedContent(mode, transitionSpec = { androidx.compose.animation.scaleIn(motion.snap(), initialScale = 0.6f) + androidx.compose.animation.fadeIn(motion.fadeIn()) togetherWith androidx.compose.animation.fadeOut(motion.fadeOut()) }, label = "nav") { m ->
                    when {
                        m == BarMode.SELECT -> IconButton(onClick = { selecting?.onClose?.invoke() }) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                        m == BarMode.SEARCH -> IconButton(onClick = { searching?.onClose?.invoke() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.search_close)) }
                        menu != null -> IconButton(onClick = menu, modifier = Modifier.coachTarget("nav-lab")) { Icon(Icons.Outlined.Menu, stringResource(R.string.open_menu)) }
                        else -> {}
                    }
                }
            },
            expandedHeight = barHeight(),
            actions = {
                if (selecting != null) selecting.actions(this) else if (searching == null) {
                    actions()
                    IconButton(onClick = { open("settings") }) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = bar),
        )
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** The bar of a tab while things are chosen: what it says, how to stop, and what can be done. */
class Selecting(val title: String, val onClose: () -> Unit, val actions: @Composable RowScope.() -> Unit)

/** The bar of a tab while searching in it: what is typed, what the empty field says, and how to stop. */
class Searching(val query: String, val onQuery: (String) -> Unit, val hint: String, val onClose: () -> Unit)

private enum class BarMode { TITLE, SELECT, SEARCH }

/**
 * A tool's frame inside a tab: a back arrow, a title and actions. The title flies in from
 * whatever shares [titleKey] on the screen it was opened from; [titleSlot] draws it some other
 * way (as a field to rename it in, say), given the modifier that makes it fly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    titleKey: String? = LocalRoute.current,
    titleSlot: (@Composable (Modifier) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                val m = if (titleKey != null) Modifier.sharedTitle(titleKey) else Modifier
                if (titleSlot != null) titleSlot(m)
                else Text(title, m.semantics { heading() }, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) } },
            actions = actions,
            expandedHeight = barHeight(),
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
