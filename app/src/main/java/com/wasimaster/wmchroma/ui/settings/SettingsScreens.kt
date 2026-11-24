package com.wasimaster.wmchroma.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wasimaster.wmchroma.BuildConfig
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.prefs.Control
import com.wasimaster.wmchroma.prefs.Setting
import com.wasimaster.wmchroma.settings.Looks
import com.wasimaster.wmchroma.settings.Page
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.AppHost
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.RestartAlt
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Search
import com.wasimaster.wmsuite.settings.ActionRow
import com.wasimaster.wmsuite.settings.ChoiceSetting
import com.wasimaster.wmsuite.settings.DepthControl
import com.wasimaster.wmsuite.settings.LocalSettingsDepth
import com.wasimaster.wmsuite.settings.MultiChoiceSetting
import com.wasimaster.wmsuite.settings.NavRow
import com.wasimaster.wmsuite.settings.SettingsDepth
import com.wasimaster.wmsuite.settings.SettingsGroup
import com.wasimaster.wmsuite.settings.SettingsHighlight
import com.wasimaster.wmsuite.settings.SettingsTables
import com.wasimaster.wmsuite.settings.SliderSetting
import com.wasimaster.wmsuite.settings.StepperSetting
import com.wasimaster.wmsuite.settings.ToggleSetting
import com.wasimaster.wmsuite.settings.WmRow
import com.wasimaster.wmsuite.settings.WmScreen
import kotlinx.coroutines.launch

/** Fills in the suite settings kit's tables: each page's colour and glyph, and the depth in force. */
@Composable
fun ProvideSettingsKit(nav: NavController, content: @Composable () -> Unit) {
    val p = LocalHost.current.prefs
    SideEffect {
        SettingsTables.routeAccent = { route -> Page.of(route)?.let { Color(it.accent) } }
        SettingsTables.routeIcon = { route -> Page.of(route)?.icon }
    }
    val depth = Looks.depth(p)
    CompositionLocalProvider(LocalSettingsDepth provides DepthControl(depth, hiddenRows = false) { p[S.depth] = (if (it == SettingsDepth.AUTO) SettingsDepth.STANDARD else it).name }) {
        content()
    }
}

@Composable
fun SettingsHome(open: (String) -> Unit, onBack: () -> Unit) {
    WmScreen(title = stringResource(R.string.settings), onBack = onBack, route = "settings", actions = {
        IconButton(onClick = { open("settings/search") }) { Icon(Icons.Outlined.Search, stringResource(R.string.settings_search_hint)) }
    }) {
        SettingsGroup {
            for (page in Page.entries) item {
                NavRow(title = stringResource(page.title), subtitle = stringResource(page.summary), route = page.route, icon = page.icon) { open(page.route) }
            }
        }
    }
}

/** Settings drawn by a row of their own rather than from their declaration. */
private val customRows = setOf(S.customFormat.key)

/** A page made from the registry: every setting declared for it, grouped, at the depth in force. */
@Composable
fun SettingsPageScreen(page: Page, onBack: () -> Unit, open: (String) -> Unit) {
    val host = LocalHost.current
    val p = host.prefs
    val context = LocalContext.current
    val settings = remember(page) { S.onPage(page.route) }
    val groups = remember(settings) { settings.groupBy { it.group } }
    WmScreen(title = stringResource(page.title), onBack = onBack, route = page.route, icon = { Icon(page.icon, null) }, actions = {
        IconButton(onClick = {
            val before = p.snapshot(settings)
            val changed = settings.count { !p.isDefault(it) }
            p.resetAll(settings)
            host.offerUndoNow(context.getString(R.string.reset_done, changed)) { p.restore(before) }
        }) { Icon(Icons.Outlined.RestartAlt, stringResource(R.string.reset_page)) }
    }) {
        // The System page draws its own rows around its two settings: most of it is live state.
        if (page == Page.SYSTEM) { SystemRows(); return@WmScreen }
        for ((group, list) in groups) {
            val shown = list.filter { it.control !is Control.Custom || it.key in customRows }
            if (shown.isEmpty()) continue
            SettingsGroup(stringResource(group)) {
                for (s in shown) item(visible = p.visible(s), level = s.level) { AutoRow(s) }
            }
        }
        if (page == Page.LOOK) SettingsGroup(stringResource(R.string.diag_screen)) {
            item { NavRow(title = stringResource(R.string.diagnostics), subtitle = stringResource(R.string.diagnostics_sum), route = "settings/diagnostics") { open("settings/diagnostics") } }
        }
        if (page == Page.ABOUT) AboutRows()
    }
}

/** One setting's row, drawn from what its declaration says it is. */
@Suppress("UNCHECKED_CAST")
@Composable
fun AutoRow(s: Setting<*>) {
    val p = LocalHost.current.prefs
    val title = stringResource(s.title)
    val summary = if (s.summary != 0) stringResource(s.summary) else null
    when (val c = s.control) {
        Control.Toggle -> {
            val t = s as Setting<Boolean>
            ToggleSetting(title = title, subtitle = summary, checked = p[t], highlightKey = s.title, default = t.default) { p[t] = it }
        }
        is Control.Choice -> {
            val t = s as Setting<String>
            ChoiceSetting(title = title, subtitle = summary, options = c.labels.map { it.first to stringResource(it.second) }, selected = p[t], highlightKey = s.title, default = t.default) { p[t] = it }
        }
        is Control.Stepper -> {
            val t = s as Setting<Int>
            StepperSetting(title = title, subtitle = summary, value = p[t], range = c.values, display = c.format, highlightKey = s.title, default = t.default) { p[t] = it }
        }
        is Control.Slider -> {
            val t = s as Setting<Float>
            SliderSetting(title = title, subtitle = summary, value = p[t], range = c.range, display = c.format, highlightKey = s.title, default = t.default) { v ->
                p[t] = if (c.steps > 0) {
                    val step = (c.range.endInclusive - c.range.start) / (c.steps + 1)
                    c.range.start + Math.round((v - c.range.start) / step) * step
                } else v
            }
        }
        is Control.Multi -> {
            val t = s as Setting<List<String>>
            MultiChoiceSetting(title = s.title, subtitle = summary, options = c.labels.map { it.first to stringResource(it.second) }, selected = p[t].toSet(), default = t.default.toSet()) { picked ->
                // Keep the declared order, so a list reads the way it was declared.
                p[t] = c.labels.map { it.first }.filter { it in picked }.ifEmpty { listOf(c.labels.first().first) }
            }
        }
        Control.Custom -> when (s.key) {
            S.customFormat.key -> TextRow(s as Setting<String>, title, summary)
        }
    }
}

@Composable
private fun TextRow(s: Setting<String>, title: String, summary: String?) {
    val p = LocalHost.current.prefs
    var open by remember { mutableStateOf(false) }
    WmRow(title = title, subtitle = p[s].ifEmpty { stringResource(R.string.none) } + (summary?.let { "\n$it" } ?: ""), onClick = { open = true })
    if (open) {
        var text by remember { mutableStateOf(p[s]) }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    OutlinedTextField(text, { text = it.take(200) }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("{r}, {g}, {b}") })
                    Text(stringResource(R.string.template_help), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { p[s] = text.trim(); open = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun AboutRows() {
    val host = LocalHost.current
    val p = host.prefs
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(p.exportJson().toString().toByteArray()) } }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val text = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
        val result = text?.let { t -> runCatching { p.importJson(t) } }
        host.say(result?.fold({ context.getString(R.string.imported_n, it) }, { it.message ?: "" }) ?: "")
    }
    SettingsGroup(stringResource(R.string.g_settings)) {
        item { ActionRow(R.string.export_settings, subtitle = null, action = stringResource(R.string.export_settings)) { export.launch("wmchroma-settings.json") } }
        item { ActionRow(R.string.import_settings, subtitle = null, action = stringResource(R.string.import_settings)) { import.launch(arrayOf("application/json", "text/plain", "*/*")) } }
    }
    SettingsGroup(stringResource(R.string.app_name)) {
        item {
            // Seven taps on the version find Prism.
            var taps by remember { mutableStateOf(0) }
            val haptics = com.wasimaster.wmchroma.ui.kit.rememberHaptics()
            WmRow(title = stringResource(R.string.version, BuildConfig.VERSION_NAME), subtitle = stringResource(R.string.licence), onClick = {
                taps++
                when {
                    p[S.prismFound] -> if (taps == 1) host.say(context.getString(R.string.prism_already))
                    taps >= 7 -> { p[S.prismFound] = true; p[S.prism] = true; haptics.confirm(); host.say(context.getString(R.string.prism_found)) }
                    taps >= 4 -> { haptics.tick(); host.say(context.resources.getQuantityString(R.plurals.prism_closer, 7 - taps, 7 - taps)) }
                }
            })
        }
        item { WmRow(title = stringResource(R.string.credits)) }
    }
}

/** Every setting, findable by its words, its summary and its choices' names. */
@Composable
fun SettingsSearchScreen(open: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val p = LocalHost.current.prefs
    var q by remember { mutableStateOf("") }
    val index = remember {
        S.all.filter { it.control !is Control.Custom || it.key in customRows }.map { s ->
            val words = buildList {
                add(context.getString(s.title))
                if (s.summary != 0) add(context.getString(s.summary))
                if (s.keywords != 0) add(context.getString(s.keywords))
                when (val c = s.control) {
                    is Control.Choice -> c.labels.forEach { add(context.getString(it.second)) }
                    is Control.Multi -> c.labels.forEach { add(context.getString(it.second)) }
                    else -> Unit
                }
                Page.of(s.page)?.let { add(context.getString(it.title)) }
            }.joinToString(" ")
            s to words
        }
    }
    val terms = q.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val hits = if (terms.isEmpty()) emptyList() else index.filter { (s, words) -> p.visible(s) && terms.all { words.contains(it, ignoreCase = true) } }
        .sortedBy { (s, _) -> if (context.getString(s.title).contains(terms.first(), ignoreCase = true)) 0 else 1 }
    WmScreen(title = stringResource(R.string.settings_search_hint), onBack = onBack, route = "settings/search") {
        val focus = remember { FocusRequester() }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(16.dp).focusRequester(focus), singleLine = true, placeholder = { Text(stringResource(R.string.settings_search_hint)) })
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        if (terms.isNotEmpty() && hits.isEmpty()) Text(stringResource(R.string.settings_search_none), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsGroup {
            for ((s, _) in hits.take(60)) item(key = s.key) {
                val page = Page.of(s.page)!!
                val title = stringResource(s.title)
                NavRow(title = title, subtitle = stringResource(page.title), icon = page.icon, accent = Color(page.accent)) {
                    SettingsHighlight.requestTitle(title)
                    open(page.route)
                }
            }
        }
    }
}

/** Runs [undo] if the person taps Undo on the message [label]; for changes that are not a store's. */
private fun AppHost.offerUndoNow(label: String, undo: () -> Unit) {
    scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        val r = snackbar.showSnackbar(label, context.getString(R.string.undo), withDismissAction = true, duration = SnackbarDuration.Long)
        if (r == SnackbarResult.ActionPerformed) undo()
    }
}
