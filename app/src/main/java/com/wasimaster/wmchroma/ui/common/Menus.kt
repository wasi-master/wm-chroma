package com.wasimaster.wmchroma.ui.common

import androidx.compose.animation.AnimatedContent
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
    DropdownMenu(expanded, onDismissRequest = onDismiss, modifier = modifier) {
        AnimatedContent(
            path.lastOrNull(),
            transitionSpec = {
                val deeper = forward
                (slideInHorizontally { if (deeper) it / 3 else -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { if (deeper) -it / 3 else it / 3 } + fadeOut())
            },
            label = "menu",
        ) { sub ->
            Column {
                if (sub != null) {
                    DropdownMenuItem(
                        text = { Text(sub.label, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) },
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
                        enabled = e.enabled,
                        onClick = { forward = true; path.add(e) },
                    )
                    MenuEntry.Divider -> HorizontalDivider()
                }
            }
        }
    }
}
