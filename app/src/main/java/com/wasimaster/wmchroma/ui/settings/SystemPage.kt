package com.wasimaster.wmchroma.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wasimaster.wmchroma.PhoneColoursNotice
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.m3.Variant
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.shell.Grants
import com.wasimaster.wmchroma.shell.PhoneFilter
import com.wasimaster.wmchroma.shell.ShellAccess
import com.wasimaster.wmchroma.shell.ShizukuState
import com.wasimaster.wmchroma.shell.SystemColours
import com.wasimaster.wmchroma.system.FilterNote
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.rememberShellReady
import com.wasimaster.wmsuite.settings.SettingsGroup
import com.wasimaster.wmsuite.settings.ToggleSetting
import com.wasimaster.wmsuite.settings.WmRow
import kotlinx.coroutines.launch

/**
 * The System page: the shell door (Shizuku, or root once the person turns it on) and what it
 * opens. Every row says what it needs, and nothing here touches the phone until a row is used.
 */
@Composable
fun SystemRows() {
    val host = LocalHost.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = host.prefs
    val ready = rememberShellReady()
    // Bumped on every return to the page (from Shizuku's app, say), so states are read afresh.
    var seen by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ShellAccess.refresh(); seen++ }
    val granted by ShellAccess.shizukuGranted.collectAsState()
    val running by ShellAccess.shizukuRunning.collectAsState()
    val shizuku = remember(granted, running, seen) { ShellAccess.shizukuState(context) }
    val failed = stringResource(R.string.system_failed)
    val needed = stringResource(R.string.shell_needed)

    SettingsGroup(stringResource(R.string.g_access)) {
        item {
            WmRow(
                title = stringResource(R.string.shizuku),
                subtitle = stringResource(
                    when (shizuku) {
                        ShizukuState.READY -> R.string.shizuku_ready
                        ShizukuState.ASK -> R.string.shizuku_ask
                        ShizukuState.STOPPED -> R.string.shizuku_stopped
                        ShizukuState.MISSING -> R.string.shizuku_missing
                    },
                ),
                trailing = {
                    val label = when (shizuku) {
                        ShizukuState.READY -> null
                        ShizukuState.ASK -> R.string.shizuku_allow
                        ShizukuState.STOPPED -> R.string.shizuku_open
                        ShizukuState.MISSING -> R.string.shizuku_get
                    }
                    if (label != null) TextButton(onClick = {
                        when (shizuku) {
                            ShizukuState.ASK -> when (ShellAccess.requestShizuku()) {
                                ShellAccess.Request.DENIED_FOR_GOOD -> host.say(context.getString(R.string.shizuku_denied))
                                ShellAccess.Request.UNAVAILABLE -> host.say(context.getString(R.string.shizuku_unavailable))
                                ShellAccess.Request.ASKED -> Unit
                            }
                            ShizukuState.STOPPED -> ShellAccess.openShizuku(context)
                            else -> runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }) { Text(stringResource(label)) }
                },
            )
        }
        item {
            val suMissing = p[S.root] && !ShellAccess.suPresent
            ToggleSetting(
                title = stringResource(R.string.s_root),
                subtitle = stringResource(if (suMissing) R.string.root_missing else R.string.s_root_sum),
                checked = p[S.root],
                highlightKey = R.string.s_root,
                default = false,
            ) { p[S.root] = it }
        }
        item {
            var answer by remember { mutableStateOf<String?>(null) }
            WmRow(
                title = stringResource(R.string.shell_check),
                subtitle = answer ?: stringResource(R.string.shell_check_sum),
                onClick = {
                    answer = context.getString(R.string.shell_checking)
                    scope.launch {
                        val who = if (ShellAccess.available) Grants.whoAmI(context) else null
                        val said = context.getString(
                            when {
                                !ShellAccess.available -> R.string.shell_none
                                who == null -> R.string.shell_failed
                                who.startsWith("uid=0") -> R.string.shell_as_root
                                else -> R.string.shell_as_shell
                            },
                        )
                        answer = said
                        // The row's subtitle changes later, unannounced: said as well.
                        host.say(said)
                    }
                },
            )
        }
    }

    SettingsGroup(stringResource(R.string.g_system_screen)) {
        item { AutoRow(S.shellScreen) }
        item {
            var allowed by remember(seen) { mutableStateOf(Grants.projectionAllowed(context)) }
            ToggleSetting(
                title = stringResource(R.string.skip_prompt),
                subtitle = if (ready || allowed) stringResource(R.string.skip_prompt_sum) else needed,
                checked = allowed,
                enabled = ready,
                highlightKey = R.string.skip_prompt,
            ) { on ->
                scope.launch {
                    if (Grants.setProjection(context, on)) allowed = on else host.say(failed)
                }
            }
        }
    }

    SettingsGroup(stringResource(R.string.g_system_colours)) {
        item {
            var direct by remember(seen) { mutableStateOf(Grants.secureSettings(context)) }
            ToggleSetting(
                title = stringResource(R.string.write_secure),
                subtitle = if (ready || direct) stringResource(R.string.write_secure_sum) else needed,
                checked = direct,
                enabled = ready,
                highlightKey = R.string.write_secure,
            ) { on ->
                scope.launch {
                    if (Grants.setSecureSettings(context, on)) direct = on else host.say(failed)
                }
            }
        }
        if (SystemColours.supported) item {
            var current by remember { mutableStateOf<SystemColours.Current?>(null) }
            val changed by SystemColours.changed(context).collectAsState()
            LaunchedEffect(seen, ready, changed) { current = SystemColours.current(context) }
            val c = current
            WmRow(
                title = stringResource(R.string.phone_colours),
                subtitle = when {
                    c == null || (c.seed == null && !c.fromWallpaper) -> stringResource(R.string.phone_colours_unknown)
                    c.fromWallpaper -> stringResource(R.string.phone_colours_wallpaper)
                    else -> stringResource(R.string.phone_colours_seed, Formats.Hex.write(Colour.fromArgb(c.seed!!)), styleLabel(c.style))
                } + "\n" + stringResource(R.string.phone_colours_how),
                leading = c?.seed?.let { seed ->
                    { Box(Modifier.size(24.dp).clip(CircleShape).background(Color(seed)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)) }
                },
                trailing = {
                    if (changed == true) TextButton(onClick = {
                        val app = context.applicationContext
                        Wiring.io.launch {
                            if (SystemColours.restore(app)) Wiring.phoneColours.value = PhoneColoursNotice(restored = true)
                            else host.say(if (ready) failed else needed)
                        }
                    }) { Text(stringResource(R.string.phone_colours_restore)) }
                },
            )
        }
        item {
            val showing by PhoneFilter.showing.collectAsState()
            LaunchedEffect(seen) { PhoneFilter.current(context) }
            WmRow(
                title = stringResource(R.string.phone_filter),
                subtitle = showing?.let { stringResource(R.string.phone_filter_on, FilterNote.label(context, it)) } ?: stringResource(R.string.phone_filter_off),
                trailing = {
                    if (showing != null) TextButton(onClick = {
                        scope.launch { if (PhoneFilter.off(context)) FilterNote.sync(context) else host.say(failed) }
                    }) { Text(stringResource(R.string.phone_filter_turn_off)) }
                },
            )
        }
    }

    SettingsGroup(stringResource(R.string.g_other_apps)) {
        item { AutoRow(S.keyboardLink) }
    }
}

/** The app's name for a System UI style name, so the page speaks one language. */
private fun styleLabel(system: String?): String = when (system) {
    "SPRITZ" -> Variant.NEUTRAL.label
    "MONOCHROMATIC" -> Variant.MONOCHROME.label
    null -> Variant.TONAL_SPOT.label
    else -> Variant.entries.firstOrNull { it.name == system }?.label ?: system.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
}
