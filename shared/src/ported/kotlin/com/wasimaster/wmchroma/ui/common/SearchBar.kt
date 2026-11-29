// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/SearchBar.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.kit.Motion
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import kotlin.math.min

/*
 * Search that happens in the bar it was opened from, rather than on a screen of its own: the
 * title gives way to a field, and the list under it turns into the results. The motion is
 * WM Keyboard's settings search, so the two apps feel the same under the finger.
 *
 * Three things move, and each differently:
 *  - Arriving. A list just put on screen rises in as a wave, top row first ([rememberSearchReveal]).
 *  - Updating. Each further keystroke edits the list that is there: rows that lost their match
 *    fade out first and fast, the rest glide into the gaps on a spring, and the new rows fade in
 *    once the list has settled ([searchItemMotion]). Rows are keyed, so a row that moved is the
 *    same row travelling, not one leaving and another arriving.
 *  - Changing state. The bar turning into a field, or the results giving way to "nothing
 *    matches": whole pages replacing each other, so they cross-fade and lift ([searchStageTransform]).
 *
 * Reduced motion collapses all of it to a cut.
 */

/**
 * The field that is the bar while searching. Drawn bare, with no box or line of its own,
 * because the bar is its container; the clear button springs in with the first letter.
 *
 * It takes focus once it is placed, and only when [takeCaret]: coming back to results already
 * typed, the person wants to read them, not to have the keyboard cover them again.
 */
@Composable
fun SearchField(
    query: String,
    onQuery: (String) -> Unit,
    hint: String,
    motion: Motion,
    modifier: Modifier = Modifier,
    takeCaret: Boolean = true,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val ink = LocalContentColor.current
    val style = MaterialTheme.typography.titleMedium.copy(color = ink)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f).semantics { contentDescription = hint }.focusOncePlaced(focus, takeCaret),
            textStyle = style,
            singleLine = true,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(hint, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
        AnimatedVisibility(query.isNotEmpty(), enter = searchClearEnter(motion), exit = searchClearExit(motion)) {
            IconButton(onClick = { onQuery(""); runCatching { focus.requestFocus() } }) {
                Icon(Icons.Outlined.Close, stringResource(R.string.search_clear))
            }
        }
    }
}

/**
 * Asks for focus once the field has a node to focus. A request from a plain effect can land
 * before a top bar's first layout, find nothing and throw; waiting for placement asks at the
 * one moment the node is known to be there, and only once, so the keyboard does not come back
 * every time the field moves.
 */
@Composable
private fun Modifier.focusOncePlaced(requester: FocusRequester, enabled: Boolean): Modifier {
    var placed by remember(requester) { mutableStateOf(false) }
    LaunchedEffect(placed, enabled, requester) {
        if (placed && enabled) runCatching { requester.requestFocus() }
    }
    return focusRequester(requester).onPlaced { placed = true }
}

/** A row falls this far short of its place at the start of the wave. */
private val RevealRise = 16.dp

/** A row's size at the start of the wave: a hair small, not a zoom. */
private const val RevealScaleFrom = 0.96f

/** How long one row takes to arrive, and how far behind the row above it each starts. */
private const val RevealRowMs = 300
private const val RevealStaggerMs = 28

/** Rows past this one ride its slice: they are below the fold, and the wave stays short. */
private const val RevealMaxStagger = 12

private const val RevealTotalMs = RevealRowMs + RevealStaggerMs * RevealMaxStagger

/**
 * One clock for a whole list's arrival, sliced per row in the draw phase, so the wave costs a
 * redraw a frame and no recomposition. [instant] is reduced motion: the clock starts finished.
 */
@Stable
class SearchReveal internal constructor(private val instant: Boolean, private val speed: Float) {
    private val clock = Animatable(if (instant) 1f else 0f)

    internal suspend fun run() {
        if (instant) return
        clock.animateTo(1f, tween((RevealTotalMs / speed).toInt(), easing = LinearEasing))
    }

    /** How far the row at [index] has arrived, 0 to 1. The curve is per row, so the middle of the list is not faster than its ends. */
    fun at(index: Int): Float {
        val t = clock.value
        if (t >= 1f) return 1f
        val start = RevealStaggerMs * min(index, RevealMaxStagger) / RevealTotalMs.toFloat()
        val span = RevealRowMs / RevealTotalMs.toFloat()
        return FastOutSlowInEasing.transform(((t - start) / span).coerceIn(0f, 1f))
    }
}

/**
 * The wave for the list being composed, started on its first frame. Unkeyed on purpose: it
 * belongs to one stage of the search, and typing another letter must not start it again.
 * [settled] skips it, for a list that is being come back to rather than put on screen.
 */
@Composable
fun rememberSearchReveal(motion: Motion, settled: Boolean = false): SearchReveal {
    val reveal = remember(motion.reduced) { SearchReveal(motion.reduced || settled, motion.speed) }
    LaunchedEffect(reveal) { reveal.run() }
    return reveal
}

/** Draws this row at its point in the wave: below its place, a little small and see-through. */
fun Modifier.searchReveal(reveal: SearchReveal, index: Int): Modifier = graphicsLayer {
    val arrived = reveal.at(index)
    alpha = arrived
    translationY = (1f - arrived) * RevealRise.toPx()
    val scale = RevealScaleFrom + (1f - RevealScaleFrom) * arrived
    scaleX = scale
    scaleY = scale
}

/**
 * A row's part in a list edited under it as the query grows or shrinks: what no longer matches
 * leaves first and fast, the survivors glide on a spring that settles without a wobble, and the
 * newcomers wait for both before fading in.
 */
fun LazyItemScope.searchItemMotion(motion: Motion): Modifier =
    if (motion.reduced) Modifier else Modifier.animateItem(fadeInSpec = motion.tween(200, 90), placementSpec = searchGlide(motion), fadeOutSpec = motion.tween(140))

/** [searchItemMotion] for a grid. */
fun LazyGridItemScope.searchItemMotion(motion: Motion): Modifier =
    if (motion.reduced) Modifier else Modifier.animateItem(fadeInSpec = motion.tween(200, 90), placementSpec = searchGlide(motion), fadeOutSpec = motion.tween(140))

private fun searchGlide(motion: Motion) = spring(
    dampingRatio = 0.9f,
    stiffness = Spring.StiffnessMediumLow * motion.speed * motion.speed,
    visibilityThreshold = IntOffset.VisibilityThreshold,
)

/**
 * One whole stage replacing another: the outgoing page goes first and fast, the incoming one
 * waits for it to be mostly gone before lifting a fraction of its height into place, so the two
 * are never legible at once. Unclipped, so the shorter stage is not cut while the box resizes.
 */
fun AnimatedContentTransitionScope<*>.searchStageTransform(motion: Motion): ContentTransform =
    if (motion.reduced) {
        fadeIn(snap()) togetherWith fadeOut(snap())
    } else {
        val enter = fadeIn(motion.tween(220, 70)) + slideInVertically(motion.tween(320, 70)) { it / 18 }
        enter togetherWith fadeOut(motion.tween(130)) using SizeTransform(clip = false)
    }

/** The clear button arriving with the first letter: it springs, as an answer to the typing. */
private fun searchClearEnter(motion: Motion): EnterTransition =
    if (motion.reduced) EnterTransition.None
    else scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow * motion.speed * motion.speed), initialScale = 0.6f) + fadeIn(motion.tween(120))

/** The clear button leaving with the last letter deleted. Plain, and quick. */
private fun searchClearExit(motion: Motion): ExitTransition =
    if (motion.reduced) ExitTransition.None
    else scaleOut(motion.tween(120), targetScale = 0.6f) + fadeOut(motion.tween(120))

/**
 * [text] with the query's words in bold, so a result says why it is there. Three letters or
 * more, so a one-letter query does not speckle every title.
 */
fun highlightMatches(text: String, terms: List<String>): AnnotatedString {
    val lower = text.lowercase()
    val bold = BooleanArray(text.length)
    var any = false
    for (term in terms) {
        if (term.length < 3) continue
        val t = term.lowercase()
        var from = lower.indexOf(t)
        while (from >= 0) {
            for (i in from until min(from + t.length, text.length)) bold[i] = true
            any = true
            from = lower.indexOf(t, from + t.length)
        }
    }
    if (!any) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var start = -1
        for (i in 0..text.length) {
            val on = i < text.length && bold[i]
            if (on && start < 0) start = i
            if (!on && start >= 0) { addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, i); start = -1 }
        }
    }
}
