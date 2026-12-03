// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/VisionOutside.kt by shared/tools/port_ui.py. Do not edit.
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
import com.wasimaster.wmchroma.compat.LocalContext
import com.wasimaster.wmchroma.res.stringResource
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
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import kotlinx.coroutines.launch

/** What [OutsideRow] is doing. The screen keeps it, so opening or folding the phone does not close the sheet. */
@Stable
internal class OutsideState {
    var open by mutableStateOf(false)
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
    val app = Kind.of(host.prefs[S.vision]).takeIf { it != Kind.NONE }
    val on = listOfNotNull(
        app?.let { stringResource(R.string.vis_out_app, visionShort(it)) },
    )
    OptionRow(
        stringResource(R.string.vis_out),
        if (on.isEmpty()) stringResource(R.string.c_off) else on.joinToString(", "),
        Modifier.coachTarget("vision-everywhere"),
    ) {
        haptics.click()
        if (all) app?.let(onKind)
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
