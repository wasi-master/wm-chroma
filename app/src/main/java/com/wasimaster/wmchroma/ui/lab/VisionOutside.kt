package com.wasimaster.wmchroma.ui.lab

import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.shell.PhoneFilter
import com.wasimaster.wmchroma.shell.SecureSettings
import com.wasimaster.wmchroma.system.FilterNote
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.openSystemSettings
import com.wasimaster.wmchroma.ui.common.rememberShellReady
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import kotlinx.coroutines.launch

/** What [OutsideRow] is doing. The screen keeps it, so opening or folding the phone does not close the sheet. */
@Stable
internal class OutsideState {
    var open by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var refused by mutableStateOf(false)
}

/**
 * Shows one kind of vision outside this screen: over the whole app, or over the whole phone
 * through Android's own display daltonizer. The row says what is on now. Its sheet has both
 * switches, and the kind they turn on, [kind], which [onKind] changes. With [all] kinds on the
 * stage, the sheet opens on the kind that is on, if one is.
 *
 * The phone's filter needs Shizuku, root or the secure-settings grant. Without one of them, its
 * row says so and opens the System page.
 */
@Composable
internal fun OutsideRow(state: OutsideState, kind: Kind, all: Boolean, onKind: (Kind) -> Unit) {
    val host = LocalHost.current
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val showing by PhoneFilter.showing.collectAsState()
    // It may have been turned off elsewhere while the app was away.
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumed++ }
    LaunchedEffect(resumed) { PhoneFilter.current(context) }
    val app = Kind.of(host.prefs[S.vision]).takeIf { it != Kind.NONE }
    val phone = showing?.let { Kind.of(it) }?.takeIf { it != Kind.NONE }
    val failed = stringResource(R.string.system_failed)

    fun turnPhone(on: Boolean) {
        haptics.click()
        state.busy = true
        state.refused = false
        // On the app's scope, so closing the sheet cannot stop it before the notification is in step.
        host.scope.launch {
            // One simulation at a time: the in-app preview on top of the phone's would double it.
            if (on) host.prefs[S.vision] = "none"
            val ok = if (on) PhoneFilter.set(context, kind.id) else PhoneFilter.off(context)
            FilterNote.sync(context)
            state.busy = false
            // The sheet covers the app's messages, so it says so as well.
            state.refused = !ok
            if (!ok) host.say(failed)
        }
    }

    val on = listOfNotNull(
        app?.let { stringResource(R.string.vis_out_app, visionShort(it)) },
        phone?.let { stringResource(R.string.vis_out_phone, visionShort(it)) },
    )
    OptionRow(
        stringResource(R.string.vis_out),
        if (on.isEmpty()) stringResource(R.string.c_off) else on.joinToString(", "),
        Modifier.coachTarget("vision-everywhere"),
    ) {
        haptics.click()
        if (all) (phone ?: app)?.let(onKind)
        state.refused = false
        state.open = true
    }
    if (state.open) OptionSheet(stringResource(R.string.vis_out), { state.open = false }) {
        Text(stringResource(R.string.vis_out_kind), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge)
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in BLINDNESS) FilterChip(k == kind, { haptics.tick(); onKind(k) }, label = { Text(visionShort(k)) })
        }
        // Each switch is for the kind chosen. When another kind is on, it says which.
        val appOther = app?.takeIf { it != kind }?.let { stringResource(R.string.vis_out_other, visionShort(it)) }
        OutsideSwitch(stringResource(R.string.vision_everywhere), appOther ?: stringResource(R.string.vis_out_app_sum), app == kind) {
            host.prefs[S.vision] = if (it) kind.id else "none"
            haptics.click()
        }
        val ready = rememberShellReady() || SecureSettings.direct(context)
        if (ready) {
            val phoneOther = phone?.takeIf { it != kind }?.let { stringResource(R.string.vis_out_other, visionShort(it)) }
            OutsideSwitch(stringResource(R.string.vision_phone), phoneOther ?: stringResource(R.string.vis_out_phone_sum), phone == kind, enabled = !state.busy) { turnPhone(it) }
        } else {
            // Until it can be turned on, the row is a way to the System page rather than a switch.
            val setUp = stringResource(R.string.vision_phone_setup)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClickLabel = setUp) {
                    // Closed first, or it would stay up over the page it opens.
                    state.open = false
                    openSystemSettings()
                }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.vision_phone), style = MaterialTheme.typography.titleSmall)
                    if (phone != null) Text(stringResource(R.string.vis_out_other, visionShort(phone)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.vision_phone_need), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (state.refused) Text(
            failed, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
        )
        ToolNote(stringResource(R.string.vis_out_full))
    }
}

/** A switch with a line under its name. The whole row turns it on and off. */
@Composable
private fun OutsideSwitch(title: String, sum: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(sum, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, onCheckedChange = null, enabled = enabled)
    }
}
