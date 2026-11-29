package com.wasimaster.wmchroma.compat

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.savedstate.read

/** As Android's: while [enabled], Back (Escape here) runs [onBack] instead of leaving the screen. */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled, onBackCompleted = onBack)
}

/** The text of a route's argument. */
fun NavBackStackEntry.argument(name: String): String? = arguments?.read { getStringOrNull(name) }
