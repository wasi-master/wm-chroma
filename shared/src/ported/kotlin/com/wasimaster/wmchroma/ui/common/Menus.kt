// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Menus.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.ArrowBack
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight

/** One line of a [NestedMenu]: an action, a way into a smaller menu, or a rule between groups. */
sealed interface MenuEntry {
    data class Item(
        val label: String,
        val icon: ImageVector,
        val enabled: Boolean = true,
        val danger: Boolean = false,
        val onClick: () -> Unit,
    ) : MenuEntry

    data class Sub(val label: String, val icon: ImageVector, val enabled: Boolean = true, val children: List<MenuEntry>) : MenuEntry

    data object Divider : MenuEntry
}

/**
 * A drop-down menu whose entries can open smaller menus in place: the chosen group slides in
 * with a back row at its top, so a long list of actions reads as a few groups. Every entry has
 * an icon. Choosing an action closes the menu, then runs it.
 */
@Composable
fun NestedMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>, modifier: Modifier = Modifier) {
    val path = remember { mutableStateListOf<MenuEntry.Sub>() }
    var forward by remember { mutableStateOf(true) }
    LaunchedEffect(expanded) { if (!expanded) path.clear() }
    val width = remember(expanded) { MenuWidth() }
    val motion = com.wasimaster.wmchroma.ui.kit.LocalMotion.current
    val back = com.wasimaster.wmchroma.res.stringResource(com.wasimaster.wmchroma.R.string.back)
    val opens = com.wasimaster.wmchroma.res.stringResource(com.wasimaster.wmchroma.R.string.menu_submenu)
    val group = path.lastOrNull()?.label.orEmpty()
    val goal = width.natural[group]
    LaunchedEffect(width, goal) {
        val g = goal?.toFloat() ?: return@LaunchedEffect
        // The first group shows at its own width; a change of group eases between widths.
        if (width.now.value <= 0f) width.now.snapTo(g)
        else width.now.animateTo(g, motion.glide())
    }
    DropdownMenu(expanded, onDismissRequest = onDismiss, modifier = modifier) {
        AnimatedContent(
            path.lastOrNull(),
            // The menu is as wide as the animation is at, asked and laid out alike, so a narrower
            // group closes in smoothly instead of the menu snapping and the rows sliding about.
            modifier = Modifier.then(FollowWidth(width)),
            transitionSpec = {
                val deeper = forward
                // With motion reduced the groups only cross-fade.
                if (motion.reduced) (fadeIn(motion.fadeIn()) togetherWith fadeOut(motion.fadeOut())).using(SizeTransform(clip = true))
                else ((slideInHorizontally(motion.glide()) { if (deeper) it / 3 else -it / 3 } + fadeIn(motion.fadeIn())) togetherWith (slideOutHorizontally(motion.glide()) { if (deeper) -it / 3 else it / 3 } + fadeOut(motion.fadeOut())))
                    .using(SizeTransform(clip = true))
            },
            label = "menu",
        ) { sub ->
            // Says how wide its widest row wants to be; every row fills whatever width it is given.
            Column(Modifier.then(ReportWidth(width, sub?.label.orEmpty())).width(IntrinsicSize.Max)) {
                if (sub != null) {
                    DropdownMenuItem(
                        text = { Text(sub.label, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowBack, back) },
                        onClick = { forward = false; path.removeAt(path.lastIndex) },
                    )
                    HorizontalDivider()
                }
                for (e in sub?.children ?: entries) when (e) {
                    is MenuEntry.Item -> DropdownMenuItem(
                        text = { Text(e.label, color = if (e.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(e.icon, null, tint = if (e.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) },
                        enabled = e.enabled,
                        onClick = { onDismiss(); e.onClick() },
                    )
                    is MenuEntry.Sub -> DropdownMenuItem(
                        text = { Text(e.label) },
                        leadingIcon = { Icon(e.icon, null) },
                        trailingIcon = { Icon(Icons.Outlined.ChevronRight, null) },
                        modifier = androidx.compose.ui.Modifier.semantics { stateDescription = opens },
                        enabled = e.enabled,
                        onClick = { forward = true; path.add(e) },
                    )
                    MenuEntry.Divider -> HorizontalDivider()
                }
            }
        }
    }
}

/** The width a [NestedMenu] is drawn at, and how wide each of its groups would like to be. */
private class MenuWidth {
    val now = androidx.compose.animation.core.Animatable(0f)
    val natural = androidx.compose.runtime.mutableStateMapOf<String, Int>()
}

/**
 * Notes how wide a group's rows would like to be, from their own measure of themselves, so the
 * menu can ease to it.
 */
private class ReportWidth(private val w: MenuWidth, private val group: String) : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val want = measurable.maxIntrinsicWidth(Constraints.Infinity)
        if (w.natural[group] != want) w.natural[group] = want
        val p = measurable.measure(constraints)
        return layout(p.width, p.height) { p.place(0, 0) }
    }

    override fun equals(other: Any?) = other is ReportWidth && other.w === w && other.group == group
    override fun hashCode() = w.hashCode() * 31 + group.hashCode()
}

/**
 * Lays the menu's content out at the animated width, and gives the same answer when the
 * drop-down asks how wide its content wants to be: it sizes itself from that question, and
 * answered with the end width it jumped there on the first frame while the rows slid about.
 */
private class FollowWidth(private val w: MenuWidth) : LayoutModifier {
    private fun now(): Int = w.now.value.roundToInt()

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val n = now().coerceIn(constraints.minWidth, constraints.maxWidth)
        val c = if (now() > 0) constraints.copy(minWidth = n, maxWidth = n) else constraints
        val p = measurable.measure(c)
        return layout(p.width, p.height) { p.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        now().takeIf { it > 0 } ?: measurable.maxIntrinsicWidth(height)

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        now().takeIf { it > 0 } ?: measurable.minIntrinsicWidth(height)

    override fun equals(other: Any?) = other is FollowWidth && other.w === w
    override fun hashCode() = w.hashCode()
}
