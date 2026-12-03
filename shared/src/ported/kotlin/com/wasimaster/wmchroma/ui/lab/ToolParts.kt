// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ToolParts.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.ui.semantics.paneTitle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.FoldPanes
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.Room
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove

// The parts the Lab's bigger tools are laid out with, after the Generator. DESIGN.md says how
// they are used, under "Tool screens".

/**
 * A tool with what it makes on top and always in view, its controls scrolling under that, and
 * its [actions] along the foot. [share] is how much of the window's height [stage] gets. With
 * room beside it the stage fills one side, and the controls and actions take the other. On a
 * foldable stood like a laptop, the stage is above the fold and the rest below it. Where the
 * window is too short or the text too large for both, the stage scrolls with its controls, or on
 * its own side by itself.
 */
@Composable
internal fun ToolStage(
    stage: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    share: Float = 0.38f,
    actions: (@Composable RowScope.() -> Unit)? = null,
    controls: @Composable ColumnScope.() -> Unit,
) {
    val room = LocalRoom.current
    val fold = room.tabletop
    val fontScale = LocalDensity.current.fontScale
    // Kept here, so opening or folding the phone leaves the controls where they were.
    val scroll = rememberScrollState()
    if (fold != null) {
        FoldPanes(fold, modifier, above = {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // The bars leave less than half the screen. Large text needs more than that.
                if (maxHeight < 160.dp * fontScale) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { stage(Modifier.fillMaxWidth().height(240.dp)) }
                else stage(Modifier.fillMaxSize())
            }
        }) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 8.dp)) {
                Centred(max = 720.dp) { Column(Modifier.fillMaxWidth(), content = controls) }
            }
            if (actions != null) ActionBar(actions)
        }
        return
    }
    val clear = modifier.navigationBarsPadding()
    if (room.split) {
        // A phone on its side with large text has too little height for the stage to fit its side.
        val scrolls = room.short && fontScale >= 1.3f
        SidePanes(clear, sideWidth = room.side, sideScroll = false, main = {
            if (scrolls) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { stage(Modifier.fillMaxWidth().height(240.dp)) }
            else stage(Modifier.fillMaxSize())
        }) {
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(vertical = 8.dp), content = controls)
            if (actions != null) ActionBar(actions)
        }
        return
    }
    val fits = room.height >= 600.dp && fontScale < 1.5f
    Column(clear.fillMaxSize()) {
        if (fits) stage(Modifier.fillMaxWidth().height(room.height * room.stageShare(share)))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(bottom = 8.dp)) {
            if (!fits) stage(Modifier.fillMaxWidth().height(240.dp))
            Centred(max = 720.dp) { Column(Modifier.fillMaxWidth(), content = controls) }
        }
        if (actions != null) ActionBar(actions)
    }
}

/** [share] of the height for the stage, or half on a tablet held upright, whose controls leave room to spare. */
internal fun Room.stageShare(share: Float): Float = if (wide && height >= 1000.dp) maxOf(share, 0.5f) else share

/** What to do with the result: one filled button that grows, then one or two beside it. */
@Composable
private fun ActionBar(actions: @Composable RowScope.() -> Unit) {
    Centred(max = 720.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions,
        )
    }
}

/**
 * An option as a row: its name with what it is set to under it, opening the rest of its choices.
 * [lead] can show the setting as a picture or a swatch.
 */
@Composable
internal fun OptionRow(title: String, value: String, modifier: Modifier = Modifier, lead: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) Box(Modifier.padding(end = 12.dp)) { lead() }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A sheet of related options. [preview] stays above them, so a change is seen while it is made.
 * Where the stage has a pane to itself, the sheet covers only the controls and nothing is dimmed,
 * so the colours on the stage look as they are. Pass [foldStage] as false from a tool that does
 * not put its stage above a fold.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OptionSheet(
    title: String,
    onDismiss: () -> Unit,
    preview: (@Composable () -> Unit)? = null,
    foldStage: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val room = LocalRoom.current
    val fold = room.tabletop
    val atSide = room.beside && !room.short
    // The stage is in sight above the fold, so the preview need not stay in sight too.
    val underStage = fold != null && foldStage
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // The sheet centres itself in the width it is given, so it is given only its own, at the
        // end, clear of a bar or a cutout there.
        // Named as its title, so a reader says which sheet opened.
        modifier = (if (atSide) Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End)).wrapContentWidth(Alignment.End) else Modifier)
            .semantics { paneTitle = title },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = if (atSide) room.side else BottomSheetDefaults.SheetMaxWidth,
        scrimColor = if (atSide || underStage) Color.Transparent else BottomSheetDefaults.ScrimColor,
    ) {
        // Below a fold it stays under it, with its handle (48dp) and the navigation bar, which
        // the sheet adds around its content.
        val bar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val most = if (fold != null) Modifier.heightIn(max = (fold.end - 48.dp - bar).coerceAtLeast(0.dp)) else Modifier
        Column(most.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            // On a phone on its side, the keyboard leaves room only for what is being typed.
            val typing = room.short && WindowInsets.ime.getBottom(LocalDensity.current) > 0
            if (!typing) {
                Text(title, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                if (!underStage) preview?.invoke()
            }
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (underStage) preview?.invoke()
                content()
            }
        }
    }
}

/** A slider with its name on the left and what it is set to on the right. It is read out as both. */
@Composable
internal fun SliderRow(
    label: String,
    shown: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onDone: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        // The slider says both of these itself.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(shown, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value, onChange, // The slider lays itself out 44dp tall inside whatever holds it; its name goes on the 48dp
            // box around it, where a finger can reach it anyway.
            Modifier.fillMaxWidth().semantics { contentDescription = label; stateDescription = shown }.heightIn(min = 48.dp),
            valueRange = range, steps = steps, onValueChangeFinished = onDone,
        )
    }
}

/** A small whole number with − and +. [less] and [more] are what a screen reader calls them. */
@Composable
internal fun CountRow(
    label: String,
    count: Int,
    range: IntRange,
    modifier: Modifier = Modifier,
    less: String = stringResource(R.string.fewer),
    more: String = stringResource(R.string.more_colours),
    onChange: (Int) -> Unit,
) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        IconButton(onClick = { onChange(count - 1) }, enabled = count > range.first) { Icon(Icons.Outlined.Remove, less) }
        Text("$count", Modifier.widthIn(min = 28.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        IconButton(onClick = { onChange(count + 1) }, enabled = count < range.last) { Icon(Icons.Outlined.Add, more) }
    }
}
