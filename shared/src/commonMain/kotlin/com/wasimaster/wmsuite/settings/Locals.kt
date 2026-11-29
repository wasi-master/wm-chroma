package com.wasimaster.wmsuite.settings

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.compositionLocalOf

// What the suite's settings library hands down the tree, for the screens that read it.

/** Where titles and swatches fly between screens; null while flights are off. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }

/** True while motion is reduced. */
val LocalReduceMotion = compositionLocalOf { false }
