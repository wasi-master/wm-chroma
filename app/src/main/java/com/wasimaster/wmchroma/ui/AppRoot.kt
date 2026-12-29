package com.wasimaster.wmchroma.ui

import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.round
import com.wasimaster.wmchroma.ui.common.across
import com.wasimaster.wmchroma.ui.common.coachTarget
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import kotlin.math.sign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import com.wasimaster.wmchroma.ui.common.LocalNavMenu
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Settings
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility
import kotlinx.coroutines.launch
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.wasimaster.wmchroma.Pending
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.settings.Looks
import com.wasimaster.wmchroma.settings.Page
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.settings.Tab
import com.wasimaster.wmchroma.ui.capture.CaptureScreen
import com.wasimaster.wmchroma.ui.lab.LabScreen
import com.wasimaster.wmchroma.ui.library.LibraryScreen
import com.wasimaster.wmchroma.ui.library.PaletteScreen
import com.wasimaster.wmchroma.ui.tray.Tray
import com.wasimaster.wmchroma.ui.detail.DetailSheet
import com.wasimaster.wmchroma.ui.kit.DragOverlay
import com.wasimaster.wmchroma.ui.kit.LocalDrag
import com.wasimaster.wmchroma.ui.pick.PickScreen
import com.wasimaster.wmchroma.ui.settings.ProvideSettingsKit
import com.wasimaster.wmchroma.ui.settings.SettingsHome
import com.wasimaster.wmchroma.ui.settings.SettingsPageScreen
import com.wasimaster.wmchroma.ui.settings.DiagnosticsScreen
import com.wasimaster.wmchroma.ui.settings.applyWindowGamut
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalVision
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.vision.Kind
import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalContext
import com.wasimaster.wmchroma.ui.kit.ChromaTheme
import com.wasimaster.wmchroma.ui.kit.LocalHapticSpec
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.rememberSystemAnimationsOff
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoCamera
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Style
import com.wasimaster.wmsuite.settings.LocalReduceMotion
import com.wasimaster.wmsuite.settings.LocalSharedTransition
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest

/** The app: theme from settings and the session, then the tabs and the navigation graph. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppRoot() {
    val scope = rememberCoroutineScope()
    val host = rememberAppHost(scope)
    val p = host.prefs
    val systemOff = rememberSystemAnimationsOff()
    val motion = remember(p[S.motionLevel], p[S.motionSpeed], systemOff) { Looks.motion(p, systemOff) }
    val haptics = remember(p[S.haptics], p[S.hapticDetents], p[S.hapticDrag], p[S.hapticConfirm], p[S.hapticStrength]) { Looks.haptics(p) }
    val context = LocalContext.current
    val wallpaper = remember(p[S.look]) { if (p[S.look] == "WALLPAPER") com.wasimaster.wmchroma.ui.common.wallpaperSeed(context) else null }
    // Prism, the secret behind the version number: the seed walks round the hue wheel. Every step
    // re-themes the whole app, and the theme glides there, so the steps are few and wide (the glide
    // fills the gap), and none is taken while a colour is being dragged: a step mid-drag would
    // rebuild every screen on every frame of it.
    val prism = p[S.prism]
    // When the screen was last touched: Prism steps only once it has been left alone a while.
    val lastTouch = remember { longArrayOf(0L) }
    // Held still while motion is reduced: every step re-themes the whole screen.
    val prismHue by androidx.compose.runtime.produceState(30.0, prism, motion.reduced) {
        while (prism && !motion.reduced) {
            kotlinx.coroutines.delay(6000)
            while (android.os.SystemClock.uptimeMillis() - lastTouch[0] < 2500) kotlinx.coroutines.delay(500)
            androidx.compose.runtime.snapshotFlow { host.session.colour == host.session.committed }.first { it }
            value = (value + 24.0) % 360.0
        }
    }
    // The theme follows the colour in Pick once it has settled: re-theming rebuilds every screen
    // and glides there, so a run of quick taps on the wheel waits and pays for it once.
    val settled by androidx.compose.runtime.produceState(host.session.committed.toArgb()) {
        androidx.compose.runtime.snapshotFlow { host.session.committed.toArgb() }
            .collectLatest { argb -> if (argb != value) { kotlinx.coroutines.delay(450); value = argb } }
    }
    val seed = when {
        prism -> com.wasimaster.wmchroma.engine.Colour(com.wasimaster.wmchroma.engine.Space.OKLCH, 0.64, 0.14, prismHue).mapped().toArgb()
        p[S.look] == "WALLPAPER" -> wallpaper ?: com.wasimaster.wmchroma.ui.kit.Accent.of(p[S.accent]).argb.toInt()
        else -> settled
    }
    val activity = remember(context) { generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull() }
    val wantWide = p[S.wideGamut] == "auto"
    val wide = remember(wantWide, activity) { applyWindowGamut(activity, wantWide) }
    val vision = Kind.of(p[S.vision])
    CompositionLocalProvider(
        LocalMotion provides motion, LocalGamut provides (if (wide) Gamut.DISPLAY_P3 else Gamut.SRGB), LocalVision provides vision,
        // A wide-colour window has a 10-bit or half-float surface; draw pickers to match it.
        com.wasimaster.wmchroma.ui.pickers.LocalDeepColour provides wide,
        com.wasimaster.wmchroma.ui.pickers.LocalSliderManner provides com.wasimaster.wmchroma.ui.pickers.SliderManner(fine = p[S.fineDrag], sumKeys = p[S.sumKeys]),
    ) {
        ChromaTheme(Looks.look(p, seed).let { if (prism) it.copy(look = com.wasimaster.wmchroma.ui.kit.Look.ACTIVE, follow = true) else it }) {
            CompositionLocalProvider(
                LocalHost provides host,
                LocalHapticSpec provides haptics,
                LocalReduceMotion provides motion.reduced,
                LocalDrag provides host.drag,
                com.wasimaster.wmchroma.ui.common.LocalCoach provides androidx.compose.runtime.remember { com.wasimaster.wmchroma.ui.common.CoachTargets() },
            ) {
                Surface(
                    Modifier.fillMaxSize().then(
                        if (prism) Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); lastTouch[0] = android.os.SystemClock.uptimeMillis() }
                            }
                        } else Modifier,
                    ),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    val flight = androidx.compose.runtime.remember { com.wasimaster.wmchroma.ui.kit.FlightOrigin() }
                    androidx.compose.foundation.layout.BoxWithConstraints(
                        Modifier.fillMaxSize().onPlaced { flight.root = it }.pointerInput(flight) {
                            // Every press, seen first and taken by no one, so a swatch can tell where it sits.
                            awaitPointerEventScope {
                                while (true) {
                                    val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    e.changes.firstOrNull { it.changedToDownIgnoreConsumed() }?.let { flight.press(it.uptimeMillis, it.position) }
                                }
                            }
                        },
                    ) {
                      val room = com.wasimaster.wmchroma.ui.common.Room(maxWidth, maxHeight)
                      CompositionLocalProvider(com.wasimaster.wmchroma.ui.common.LocalRoom provides room, com.wasimaster.wmchroma.ui.kit.LocalFlightOrigin provides flight) {
                        SharedTransitionLayout {
                            // Without flights, nothing is shared: every title and swatch moves with its own screen.
                            CompositionLocalProvider(LocalSharedTransition provides this.takeIf { p[S.flights] && !motion.reduced }) {
                                // The sheet and the tour are drawn in this window, not a dialog, so while
                                // either shows the screen beneath is taken out of TalkBack's reach by hand.
                                val coach = com.wasimaster.wmchroma.ui.common.LocalCoach.current
                                val covered = host.detail != null || coach.tour != null
                                Box(Modifier.fillMaxSize().then(if (covered) Modifier.clearAndSetSemantics {} else Modifier)) {
                                    Shell()
                                }
                            }
                        }
                        DetailSheet()
                        DragOverlay()
                        com.wasimaster.wmchroma.ui.common.RequestTour("coach_seen", com.wasimaster.wmchroma.ui.common.MAIN_TOUR)
                        com.wasimaster.wmchroma.ui.common.CoachOverlay()
                        // One place for every message and its Undo, above whichever screen is open.
                        // Above the tray and the bar; with the tabs in a rail only the tray is under it.
                        val clear = if (p[S.navStyle] == "menu" || room.wide) 56.dp else 112.dp
                        SnackbarHost(host.snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = clear).widthIn(max = 600.dp))
                      }
                    }
                }
            }
        }
    }
}

private fun Tab.icon(): ImageVector = when (this) {
    Tab.PICK -> Icons.Outlined.Colorize
    Tab.CAPTURE -> Icons.Outlined.PhotoCamera
    Tab.LIBRARY -> Icons.Outlined.Style
    Tab.LAB -> Icons.Outlined.Science
}

/** Goes to a tab the way a bottom bar does: one copy of each, each keeping its own back stack. */
fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun Shell() {
    val nav = rememberNavController()
    val host = LocalHost.current
    val p = host.prefs
    val motion = LocalMotion.current
    val tabs = Looks.tabs(p)
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val onTab = tabs.any { it.route == route }
    PhoneColoursMessage()
    LaunchedEffect(Unit) {
        Wiring.pending.filterNotNull().collect { pending ->
            Wiring.pending.value = null
            when (pending) {
                // MainActivity is exported, so a route can come from any app: one the graph does not
                // have makes navigate() throw, and is dropped here instead of ending the app.
                is Pending.Go -> runCatching { nav.goTab(pending.route) }
                is Pending.Open -> runCatching { nav.navigate(pending.route) { launchSingleTop = true } }
                // Applied here, not in the Pick screen: this collector clears the value, so a second
                // one there would miss it whenever this ran first or Pick was not on screen yet.
                is Pending.Edit -> {
                    // The app's own doors send the exact numbers: written as text, a colour is rounded,
                    // and one at the edge of sRGB came back just outside it.
                    val c = com.wasimaster.wmchroma.data.ColourText.decode(pending.text) ?: com.wasimaster.wmchroma.engine.parse.Parse.colour(pending.text)
                    // A colour picked from the screen for a Lab tool goes back to that tool.
                    if (c != null && host.deliver(c)) return@collect
                    if (c != null) host.session.commit(c)
                    else host.say(host.context.getString(com.wasimaster.wmchroma.R.string.no_colour_in, pending.text.take(40)))
                    nav.goTab(Tab.PICK.route)
                }
            }
        }
    }
    LaunchedEffect(route) { if (onTab && route != null) p[S.lastTab] = route }
    val start = remember { Tab.of(p[S.startTab])?.takeIf { it in tabs }?.route ?: tabs.first().route }
    val menuMode = p[S.navStyle] == "menu"
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val room = com.wasimaster.wmchroma.ui.common.LocalRoom.current
    // On a phone the tabs sit in a bar along the bottom; turned on its side, unfolded or on a
    // tablet, height is the scarcer side, so they move to a rail down the start edge instead.
    val rail = room.wide && !menuMode
    // A Lab tool keeps its parts clear of a hinge or a half-open fold. Its screen is worked out
    // from the whole window, less the bars and cutouts at the sides and the banner. Measured as it
    // opens, it would still be beside a rail or above a tray on its way out, and the fold would move.
    val hinge = com.wasimaster.wmchroma.ui.common.rememberHinge()
    var whole by remember { mutableStateOf<IntRect?>(null) }
    var banner by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    // As safeDrawing has them. The keyboard, which it adds, takes nothing at the sides.
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val left = if (hinge == null) 0 else bars.getLeft(density, direction)
    val right = if (hinge == null) 0 else bars.getRight(density, direction)
    val toolRoom = remember(room, hinge, whole, banner, left, right, density, direction) {
        val at = whole
        if (hinge == null || at == null) room
        else room.copy(fold = hinge.across(IntRect(at.left + left, at.top, at.right - right, at.bottom - banner), density, direction))
    }
    val labels = p[S.barLabels]
    val labelled: (Boolean) -> Boolean = { selected -> !(labels == "never" || (labels == "selected" && !selected)) }
    val body: @Composable () -> Unit = {
      Box(Modifier.fillMaxSize().then(if (hinge == null) Modifier else Modifier.onGloballyPositioned { whole = IntRect(it.positionInWindow().round(), it.size) })) {
        Row(Modifier.fillMaxSize()) {
          val railShown = rail && onTab
          AnimatedVisibility(railShown, enter = expandHorizontally(motion.glide()) + fadeIn(motion.fadeIn()), exit = shrinkHorizontally(motion.glide()) + fadeOut(motion.fadeOut())) {
              // The rail's colour reaches under a camera cutout on its side, its items clear of it.
              NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer, windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)) {
                  // Centred down the side, where a thumb holding a phone sideways or a tablet finds it.
                  Spacer(Modifier.weight(1f))
                  for (t in tabs) {
                      val selected = route == t.route
                      NavigationRailItem(
                          selected = selected,
                          onClick = { if (!selected) nav.goTab(t.route) },
                          modifier = Modifier.coachTarget("nav-${t.id}").padding(vertical = if (room.short) 0.dp else 4.dp),
                          icon = { Icon(t.icon(), contentDescription = if (labelled(selected)) null else stringResource(t.label)) },
                          label = if (labelled(selected)) ({ Text(stringResource(t.label)) }) else null,
                      )
                  }
                  Spacer(Modifier.weight(1f))
              }
          }
          // Turned on its side, the camera cutout and a 3-button bar sit at the sides: keep every
          // screen clear of them (the start side is the rail's while it shows). The bars inside
          // consume these, so they are not counted twice.
          Column(
              Modifier.weight(1f).fillMaxHeight()
                  .then(if (railShown) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier)
                  .windowInsetsPadding(WindowInsets.safeDrawing.only(if (railShown) WindowInsetsSides.End else WindowInsetsSides.Horizontal)),
          ) {
            Box(Modifier.weight(1f)) {
                CompositionLocalProvider(com.wasimaster.wmchroma.ui.common.LocalToolRoom provides toolRoom) {
                    // Tabs in a rail or a drawer run down the side, so changing tab moves up and down.
                    Graph(nav, start, tabs, vertical = rail || menuMode)
                }
            }
            Box(if (hinge == null) Modifier else Modifier.onSizeChanged { banner = it.height }) { VisionBanner() }
            AnimatedVisibility(onTab && p[S.tray], enter = expandVertically(motion.glide()) + fadeIn(motion.fadeIn()), exit = shrinkVertically(motion.glide()) + fadeOut(motion.fadeOut())) {
                Tray()
            }
            AnimatedVisibility(onTab && !menuMode && !rail, enter = expandVertically(motion.glide()) + fadeIn(motion.fadeIn()), exit = shrinkVertically(motion.glide()) + fadeOut(motion.fadeOut())) {
                // The short bar: 64dp against the standard bar's 80, the icon above a small label.
                ShortNavigationBar {
                    for (t in tabs) {
                        val selected = route == t.route
                        ShortNavigationBarItem(
                            selected = selected,
                            onClick = { if (!selected) nav.goTab(t.route) },
                            modifier = Modifier.coachTarget("nav-${t.id}"),
                            icon = { Icon(t.icon(), contentDescription = if (labelled(selected)) null else stringResource(t.label)) },
                            label = if (labelled(selected)) ({ Text(stringResource(t.label)) }) else null,
                        )
                    }
                }
            }
            // With no bar, the gesture bar still needs its inset.
            if ((menuMode || rail) && onTab) Spacer(Modifier.navigationBarsPadding())
          }
        }
        com.wasimaster.wmchroma.ui.tray.TrayRemoveZone(Modifier.align(Alignment.BottomCenter))
      }
    }
    if (!menuMode) { body(); return }
    CompositionLocalProvider(LocalNavMenu provides { scope.launch { drawer.open() } }) {
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = drawer.isOpen,
            drawerContent = {
                ModalDrawerSheet(Modifier.width(300.dp)) {
                    Text(stringResource(com.wasimaster.wmchroma.R.string.app_name), Modifier.padding(horizontal = 28.dp, vertical = 20.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    for (t in tabs) NavigationDrawerItem(
                        label = { Text(stringResource(t.label)) },
                        icon = { Icon(t.icon(), null) },
                        selected = route == t.route,
                        onClick = { scope.launch { drawer.close() }; if (route != t.route) nav.goTab(t.route) },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 28.dp, vertical = 12.dp))
                    NavigationDrawerItem(
                        label = { Text(stringResource(com.wasimaster.wmchroma.R.string.settings)) },
                        icon = { Icon(Icons.Outlined.Settings, null) },
                        selected = false,
                        onClick = { scope.launch { drawer.close() }; nav.navigate("settings") },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            },
        ) { body() }
    }
}

/**
 * While the colour-vision preview covers the whole app, a line says so and turns it off, so the
 * changed colours are never mistaken for the real ones.
 */
@Composable
private fun VisionBanner() {
    val host = LocalHost.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val phone by com.wasimaster.wmchroma.shell.PhoneFilter.showing.collectAsState()
    // The whole phone's filter colours this app too, so it is named here as well.
    val kind = phone?.let { Kind.of(it) } ?: Kind.of(host.prefs[S.vision])
    val motion = LocalMotion.current
    AnimatedVisibility(kind != Kind.NONE, enter = expandVertically(motion.glide()) + fadeIn(motion.fadeIn()), exit = shrinkVertically(motion.glide()) + fadeOut(motion.fadeOut())) {
        Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Visibility, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    stringResource(if (phone != null) com.wasimaster.wmchroma.R.string.vision_banner_phone else com.wasimaster.wmchroma.R.string.vision_banner, com.wasimaster.wmchroma.ui.lab.visionName(kind)),
                    Modifier.weight(1f).padding(horizontal = 10.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer, maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                TextButton(onClick = {
                    host.prefs[S.vision] = "none"
                    if (phone != null) scope.launch {
                        com.wasimaster.wmchroma.shell.PhoneFilter.off(context)
                        com.wasimaster.wmchroma.system.FilterNote.sync(context)
                    }
                }) { Text(stringResource(com.wasimaster.wmchroma.R.string.vision_banner_off)) }
            }
        }
    }
}

/**
 * Adds [route], giving its screen the animation scope and the route itself, for shared titles,
 * and a backdrop of its own: a screen sliding in or out carries its background with it instead
 * of showing its text over the screen underneath.
 */
private fun androidx.navigation.NavGraphBuilder.dest(
    route: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    content: @Composable (androidx.navigation.NavBackStackEntry) -> Unit,
) = composable(route, arguments) { e ->
    // By its own route, not the one being opened, so a screen on its way out keeps its layout.
    val room = com.wasimaster.wmchroma.ui.common.LocalRoom.current
    val toolRoom = com.wasimaster.wmchroma.ui.common.LocalToolRoom.current
    CompositionLocalProvider(
        com.wasimaster.wmchroma.ui.common.LocalRoom provides if (route.startsWith("lab/")) toolRoom ?: room else room,
        com.wasimaster.wmchroma.ui.common.LocalNavScope provides this,
        com.wasimaster.wmchroma.ui.common.LocalRoute provides route.substringBefore('?'),
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) { content(e) }
    }
}

@Composable
private fun Graph(nav: NavHostController, start: String, tabs: List<Tab>, vertical: Boolean) {
    val motion = LocalMotion.current
    val ms = com.wasimaster.wmchroma.ui.common.navMillis(motion)
    val order = tabs.map { it.route }
    val tabRoutes = Tab.entries.map { it.route }.toSet()
    // A bar laid out right to left puts the later tabs on the left, so the slide turns round too.
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    // How far a tab travels: a fifth of the screen, never more than this, so a wide screen
    // turned on its side does not throw it a long way.
    val reach = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.roundToPx() }
    val open: (String) -> Unit = { nav.navigate(it) }
    val back: () -> Unit = { nav.popBackStack() }

    // Between two tabs: +1 when the tab opening sits after the one leaving it (right in a bar,
    // below in a rail), -1 before, null when either is not a tab, so the screen is a deeper one.
    fun androidx.compose.animation.AnimatedContentTransitionScope<androidx.navigation.NavBackStackEntry>.tabStep(): Int? {
        val from = initialState.destination.route
        val to = targetState.destination.route
        if (from !in tabRoutes || to !in tabRoutes) return null
        val i = order.indexOf(from)
        val j = order.indexOf(to)
        return if (i < 0 || j < 0) 0 else (j - i).sign
    }
    // Tabs are places side by side: the new one slides in from its side of the bar or rail, the
    // old one slides the other way and fades out first, so the two never show through each other.
    // Back from a tab to the first one plays this too, never the deeper screens' slide, and a back
    // gesture runs it linearly under the finger. With motion reduced, only the fade.
    fun tabIn(step: Int, easing: androidx.compose.animation.core.Easing): androidx.compose.animation.EnterTransition {
        val fade = fadeIn(tween(ms * 7 / 10, delayMillis = ms * 3 / 10, easing = if (easing == LinearEasing) LinearEasing else LinearOutSlowInEasing))
        if (motion.reduced || step == 0) return fade
        val spec = tween<androidx.compose.ui.unit.IntOffset>(ms, easing = easing)
        return fade + if (vertical) slideInVertically(spec) { step * minOf(it / 5, reach) }
        else slideInHorizontally(spec) { (if (rtl) -step else step) * minOf(it / 5, reach) }
    }
    fun tabOut(step: Int, easing: androidx.compose.animation.core.Easing): androidx.compose.animation.ExitTransition {
        val fade = fadeOut(tween(ms * 3 / 10, easing = if (easing == LinearEasing) LinearEasing else FastOutLinearInEasing))
        if (motion.reduced || step == 0) return fade
        val spec = tween<androidx.compose.ui.unit.IntOffset>(ms, easing = easing)
        return fade + if (vertical) slideOutVertically(spec) { -step * minOf(it / 5, reach) }
        else slideOutHorizontally(spec) { (if (rtl) step else -step) * minOf(it / 5, reach) }
    }
    ProvideSettingsKit(nav) {
      CompositionLocalProvider(com.wasimaster.wmchroma.ui.common.LocalOpen provides open) {
        NavHost(
            nav, startDestination = start,
            // Deeper screens come in from the right and go back out to the right, the screen
            // under them easing the other way; a back gesture plays the same motion in reverse,
            // so it follows the finger instead of shrinking the screen away.
            enterTransition = {
                tabStep()?.let { tabIn(it, FastOutSlowInEasing) }
                    ?: (slideInHorizontally(tween(ms, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(ms * 2 / 3, easing = LinearOutSlowInEasing)))
            },
            exitTransition = {
                tabStep()?.let { tabOut(it, FastOutSlowInEasing) }
                    ?: (slideOutHorizontally(tween(ms, easing = FastOutSlowInEasing)) { -it / 12 } + fadeOut(tween(ms, easing = FastOutLinearInEasing), targetAlpha = 0.6f))
            },
            popEnterTransition = {
                tabStep()?.let { tabIn(it, FastOutSlowInEasing) }
                    ?: (slideInHorizontally(tween(ms, easing = FastOutSlowInEasing)) { -it / 12 } + fadeIn(tween(ms, easing = LinearOutSlowInEasing), initialAlpha = 0.6f))
            },
            popExitTransition = {
                tabStep()?.let { tabOut(it, FastOutSlowInEasing) }
                    ?: (slideOutHorizontally(tween(ms, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(ms * 2 / 3, delayMillis = ms / 3, easing = FastOutLinearInEasing)))
            },
            // A back gesture plays the same slide, following the finger: Navigation's own default
            // for it shrinks the screen to 70% instead. From the right edge it leaves to the left.
            predictivePopEnterTransition = { edge ->
                tabStep()?.let { tabIn(it, LinearEasing) } ?: run {
                    val dir = if (edge == androidx.activity.BackEventCompat.EDGE_RIGHT) 1 else -1
                    slideInHorizontally(tween(ms, easing = LinearEasing)) { dir * it / 12 } + fadeIn(tween(ms, easing = LinearEasing), initialAlpha = 0.6f)
                }
            },
            predictivePopExitTransition = { edge ->
                tabStep()?.let { tabOut(it, LinearEasing) } ?: run {
                    val dir = if (edge == androidx.activity.BackEventCompat.EDGE_RIGHT) -1 else 1
                    slideOutHorizontally(tween(ms, easing = LinearEasing)) { dir * it / 3 } + fadeOut(tween(ms / 2, delayMillis = ms / 2, easing = LinearEasing))
                }
            },
        ) {
            dest(Tab.PICK.route) { PickScreen(open) }
            dest(Tab.CAPTURE.route) { CaptureScreen(open) }
            dest(Tab.LIBRARY.route) { LibraryScreen(open) }
            dest(Tab.LAB.route) { LabScreen(open) }
            dest("settings") { SettingsHome(open = open, onBack = back) }
            for (page in Page.entries) dest(page.route) { SettingsPageScreen(page, onBack = back, open = open) }
            dest("settings/diagnostics") { DiagnosticsScreen(onBack = back) }
            dest("palette/{id}") { e -> PaletteScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, open, back) }
            dest("library/import") { com.wasimaster.wmchroma.ui.files.ImportScreen(open, back) }
            dest("export?palette={palette}") { e -> com.wasimaster.wmchroma.ui.files.ExportScreen(e.arguments?.getString("palette")?.toLongOrNull(), back) }
            dest("share?palette={palette}") { e -> com.wasimaster.wmchroma.ui.files.ShareScreen(e.arguments?.getString("palette")?.toLongOrNull(), back) }
            dest("capture/scan") { com.wasimaster.wmchroma.ui.files.ScanScreen(open, back) }
            dest("lab/gradient") { com.wasimaster.wmchroma.ui.lab.GradientScreen(back) }
            dest("lab/mix") { com.wasimaster.wmchroma.ui.lab.MixScreen(back) }
            dest("lab/mesh?fresh={fresh}", arguments = listOf(androidx.navigation.navArgument("fresh") { defaultValue = "false" })) { e -> com.wasimaster.wmchroma.ui.lab.MeshScreen(back, fresh = e.arguments?.getString("fresh") == "true") }
            dest("lab/game") { com.wasimaster.wmchroma.ui.lab.GameScreen(back) }
            dest("lab/theme?from={from}", arguments = listOf(androidx.navigation.navArgument("from") { defaultValue = "base" })) { e -> com.wasimaster.wmchroma.ui.lab.ThemeScreen(back, from0 = e.arguments?.getString("from") ?: "base") }
            dest("lab/playground") { com.wasimaster.wmchroma.ui.lab.PlaygroundScreen(back) }
            dest("capture/photo") { com.wasimaster.wmchroma.ui.capture.PhotoScreen(back) }
            dest("capture/camera") { com.wasimaster.wmchroma.ui.capture.CameraScreen(back, openPick = { nav.goTab(Tab.PICK.route) }) }
            dest("capture/snapshot") { com.wasimaster.wmchroma.ui.capture.SnapshotScreen(back) }
            dest(
                "lab/generate?daily={daily}&colours={colours}&rule={rule}",
                arguments = listOf(
                    androidx.navigation.navArgument("daily") { defaultValue = "false" },
                    androidx.navigation.navArgument("colours") { nullable = true; defaultValue = null },
                    androidx.navigation.navArgument("rule") { nullable = true; defaultValue = null },
                ),
            ) { e ->
                // colours: hex values without '#', comma-separated, as the generator widget sends them.
                val start = e.arguments?.getString("colours")?.split(',')?.mapNotNull { com.wasimaster.wmchroma.engine.parse.Parse.colour("#$it") }?.takeIf { it.isNotEmpty() }
                com.wasimaster.wmchroma.ui.lab.GeneratorScreen(e.arguments?.getString("daily") == "true", back, start, e.arguments?.getString("rule"))
            }
            dest("lab/daily") { com.wasimaster.wmchroma.ui.lab.DailyScreen(back) }
            dest("lab/harmony") { com.wasimaster.wmchroma.ui.lab.HarmonyScreen(back) }
            dest("lab/scale") { com.wasimaster.wmchroma.ui.lab.ScaleScreen(back) }
            dest("lab/chart") { com.wasimaster.wmchroma.ui.lab.ChartScreen(back) }
            dest("lab/contrast") { com.wasimaster.wmchroma.ui.lab.ContrastScreen(back) }
            dest("lab/vision") { com.wasimaster.wmchroma.ui.lab.VisionScreen(back) }
            dest("lab/compare") { com.wasimaster.wmchroma.ui.lab.CompareScreen(back) }
            dest("lab/gamut") { com.wasimaster.wmchroma.ui.lab.GamutScreen(back) }
            dest("lab/code") { com.wasimaster.wmchroma.ui.lab.CodeThemeScreen(back) }
            dest("lab/wallpaper") { com.wasimaster.wmchroma.ui.lab.WallpaperScreen(back) }
            dest("lab/recolour") { com.wasimaster.wmchroma.ui.lab.RecolourScreen(back) }
        }
      }
    }
}

/**
 * Confirms a change to the phone's colours. Android restarts the activity when they change, so
 * the notice waits in [Wiring.phoneColours] and is cleared only once a snackbar has run its
 * course: one cut off by the restart shows again in the new activity.
 */
@Composable
private fun PhoneColoursMessage() {
    val host = LocalHost.current
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        Wiring.phoneColours.filterNotNull().collect { n ->
            if (android.os.SystemClock.elapsedRealtime() - n.at > 20_000) { Wiring.phoneColours.compareAndSet(n, null); return@collect }
            host.snackbar.currentSnackbarData?.dismiss()
            val r = if (n.restored) {
                host.snackbar.showSnackbar(context.getString(com.wasimaster.wmchroma.R.string.phone_colours_restored), duration = androidx.compose.material3.SnackbarDuration.Short)
            } else {
                host.snackbar.showSnackbar(
                    context.getString(com.wasimaster.wmchroma.R.string.theme_phone_done), context.getString(com.wasimaster.wmchroma.R.string.phone_colours_restore),
                    withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Long,
                )
            }
            Wiring.phoneColours.compareAndSet(n, null)
            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                val app = context.applicationContext
                Wiring.io.launch {
                    if (com.wasimaster.wmchroma.shell.SystemColours.restore(app)) Wiring.phoneColours.value = com.wasimaster.wmchroma.PhoneColoursNotice(restored = true)
                }
            }
        }
    }
}
