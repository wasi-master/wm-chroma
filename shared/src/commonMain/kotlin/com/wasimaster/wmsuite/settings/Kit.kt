package com.wasimaster.wmsuite.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.res.stringResource
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.ArrowBack
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove
import kotlinx.coroutines.delay

/*
 * The suite's settings library as far as these screens use it: a screen, groups of rows, and a
 * row for each kind of setting, under its names, so a copied screen reads as the phone's does.
 * Rows answer the mouse and the keyboard. GroupRows, which opens and closes them, is copied.
 */

/** How wide the column of rows grows before it stops and centres. */
private val MAX_WIDTH = 760.dp

/** Each page's colour and glyph, filled in by the app. */
object SettingsTables {
    var routeAccent: (String) -> Color? = { null }
    var routeIcon: (String) -> ImageVector? = { null }
}

/** The row a search result opened its page for: it comes into view and lights up for a moment. */
object SettingsHighlight {
    internal var title by mutableStateOf<String?>(null)

    fun requestTitle(title: String) { this.title = title }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WmScreen(
    title: String,
    onBack: (() -> Unit)? = null,
    route: String? = null,
    icon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        Tile(route?.let(SettingsTables.routeAccent)) { icon() }
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(title, Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            navigationIcon = {
                if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = MAX_WIDTH).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp), content = content)
        }
    }
}

/** What a [SettingsGroup]'s block adds rows with. */
class SettingsGroupScope internal constructor() {
    class Entry(val key: Any?, val visible: Boolean, val conditional: Boolean, val content: @Composable () -> Unit)

    internal val entries = ArrayList<Entry>()

    fun item(key: Any? = null, content: @Composable () -> Unit) {
        entries += Entry(key, visible = true, conditional = false, content)
    }

    /** A row there only while [visible], as a switch hides the settings under it. */
    fun item(visible: Boolean, key: Any? = null, content: @Composable () -> Unit) {
        entries += Entry(key, visible, conditional = true, content)
    }
}

/** A heading over rows on tiles; one with nothing to show is not drawn. */
@Composable
fun SettingsGroup(title: String? = null, content: SettingsGroupScope.() -> Unit) {
    val rows = SettingsGroupScope().apply(content).entries
    if (rows.none { it.visible }) return
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp)) {
        if (title != null) {
            Text(
                title,
                Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        GroupRows(rows) { modifier, gapAbove, first, last, row ->
            val outer = Corners.of(20.dp)
            val inner = Corners.of(6.dp)
            val top = if (first) outer else inner
            val bottom = if (last) outer else inner
            Box(modifier.fillMaxWidth().padding(top = if (gapAbove) 3.dp else 0.dp)) {
                Surface(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) { row() }
            }
        }
    }
}

/** The tile behind a page's glyph, in that page's colour. */
@Composable
private fun Tile(accent: Color?, glyph: @Composable () -> Unit) {
    val fill = accent ?: MaterialTheme.colorScheme.primary
    val ink = if (accent != null) Color.White else MaterialTheme.colorScheme.onPrimary
    Surface(Modifier.size(36.dp), shape = RoundedCornerShape(Corners.of(10.dp)), color = fill, contentColor = ink) {
        Box(contentAlignment = Alignment.Center) { Box(Modifier.size(20.dp), propagateMinConstraints = true) { glyph() } }
    }
}

/** The row every other is made of: a title, a line under it, and something at either end. */
@Composable
fun WmRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accent: Color? = null,
    titleContent: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    role: Role? = null,
    onClick: (() -> Unit)? = null,
) {
    val view = remember { BringIntoViewRequester() }
    var lit by remember { mutableStateOf(false) }
    val wanted = SettingsHighlight.title == title && titleContent == null
    LaunchedEffect(wanted) {
        if (!wanted) return@LaunchedEffect
        // Off at once, so a second search for the same row lights it again.
        delay(250)
        view.bringIntoView()
        lit = true
        SettingsHighlight.title = null
    }
    LaunchedEffect(lit) {
        if (lit) {
            delay(1200)
            lit = false
        }
    }
    val wash by animateColorAsState(
        if (lit) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0f), tween(if (lit) 150 else 600), label = "highlight",
    )
    Row(
        modifier.fillMaxWidth().bringIntoViewRequester(view).background(wash)
            .then(if (onClick != null) Modifier.clickable(role = role, onClick = onClick) else Modifier)
            .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> { leading(); Spacer(Modifier.width(16.dp)) }
            icon != null -> { Tile(accent) { Icon(icon, null) }; Spacer(Modifier.width(16.dp)) }
        }
        Column(Modifier.weight(1f)) {
            if (titleContent != null) titleContent() else Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            supporting?.invoke()
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** A row that opens another screen. */
@Composable
fun NavRow(title: String, subtitle: String? = null, route: String? = null, icon: ImageVector? = null, onClick: () -> Unit) {
    WmRow(
        title = title, subtitle = subtitle, icon = icon, accent = route?.let(SettingsTables.routeAccent), role = Role.Button, onClick = onClick,
        trailing = { Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
    )
}

@Composable
fun ToggleSetting(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    WmRow(title = title, subtitle = subtitle, role = Role.Switch, onClick = { onChange(!checked) }, trailing = {
        Switch(checked, onChange, Modifier.semantics { contentDescription = title })
    })
}

/** One of a few values, picked from a menu under the value now. */
@Composable
fun ChoiceSetting(title: String, subtitle: String?, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    WmRow(title = title, subtitle = subtitle, role = Role.DropdownList, onClick = { open = true }, trailing = {
        Box {
            TextButton(onClick = { open = true }, Modifier.widthIn(max = 220.dp)) {
                Text(options.firstOrNull { it.first == selected }?.second ?: selected, textAlign = TextAlign.End)
            }
            DropdownMenu(open, { open = false }) {
                for ((id, name) in options) {
                    DropdownMenuItem(
                        text = { Text(name, fontWeight = if (id == selected) FontWeight.SemiBold else null) },
                        onClick = { open = false; onSelect(id) },
                    )
                }
            }
        }
    })
}

/** A number from a short list, stepped through with minus and plus. */
@Composable
fun StepperSetting(title: String, subtitle: String? = null, value: Int, range: List<Int>, display: (Int) -> String, onChange: (Int) -> Unit) {
    // A value kept from another version may not be in the list: step from the next one up.
    val at = range.indexOfFirst { it >= value }.let { if (it < 0) range.lastIndex else it }
    WmRow(title = title, subtitle = subtitle, trailing = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onChange(range[at - 1]) }, enabled = at > 0) { Icon(Icons.Outlined.Remove, title + ", " + stringResource(R.string.pk2_minus)) }
            Text(display(value), Modifier.widthIn(min = 56.dp), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            IconButton({ onChange(range[at + 1]) }, enabled = at < range.lastIndex) { Icon(Icons.Outlined.Add, title + ", " + stringResource(R.string.pk2_plus)) }
        }
    })
}

/** A value along a range. It is kept when the slider is let go, not at every move. */
@Composable
fun SliderSetting(
    title: String,
    subtitle: String? = null,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var live by remember { mutableFloatStateOf(value) }
    val shown = if (dragging) live else value
    WmRow(title = title, subtitle = subtitle, trailing = {
        Text(display(shown), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }, supporting = {
        Slider(
            value = shown,
            onValueChange = { dragging = true; live = it },
            modifier = Modifier.semantics { contentDescription = title },
            onValueChangeFinished = { dragging = false; onChange(live) },
            valueRange = range,
        )
    })
}

/** A title over any other control. */
@Composable
fun ControlSetting(title: Int, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    WmRow(title = stringResource(title), subtitle = subtitle, supporting = { Column(content = content) })
}

/** A row with a button that does something at once. */
@Composable
fun ActionRow(title: Int, subtitle: String?, action: String, onAction: () -> Unit) {
    WmRow(title = stringResource(title), subtitle = subtitle, trailing = {
        FilledTonalButton(onAction, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) { Text(action) }
    })
}
