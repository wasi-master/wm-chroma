// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GamutScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Slice
import com.wasimaster.wmchroma.engine.image.Slices
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.channelName
import com.wasimaster.wmchroma.ui.common.channelScale
import com.wasimaster.wmchroma.ui.common.channelText
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.pickers.ChannelSlider
import com.wasimaster.wmchroma.ui.pickers.GamutModel
import com.wasimaster.wmchroma.ui.pickers.ModelWords
import com.wasimaster.wmchroma.ui.pickers.SliceView
import com.wasimaster.wmchroma.ui.pickers.SliceWords

/**
 * The gamut seen from its three sides, in OKLCH or CIE LCH: a graph for each coordinate, cut
 * through the colour in Pick, with that coordinate's slider under it. Colour fills what the
 * screen shows; lines mark where sRGB ends, and Display P3 and Rec. 2020 when asked for. Under
 * the graphs the same thing stands as a model to turn, which the graphs are cuts through.
 *
 * Every graph and slider works on Pick's colour, so what is made here is there on the way back.
 */
@Composable
fun GamutScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val session = host.session
    val p = host.prefs
    val haptics = rememberHaptics()
    var lch by rememberSaveable { mutableStateOf(false) }
    var showP3 by rememberSaveable { mutableStateOf(true) }
    var showRec by rememberSaveable { mutableStateOf(false) }
    var showModel by rememberSaveable { mutableStateOf(true) }
    val space = if (lch) Space.LCH else Space.OKLCH
    val span = Slices.span(space, showRec)
    val colour = session.colour
    val outlines = listOfNotNull(Gamut.SRGB, Gamut.DISPLAY_P3.takeIf { showP3 }, Gamut.REC2020.takeIf { showRec })
    // A grey takes the hue the editor kept for it, so its sliders and graphs have somewhere to be.
    val inSpace = colour.to(space).let { s -> if (s.c3.isNaN()) s.with(2, session.hue) else s }
    val describe: (Colour) -> String = { Describe.plain(it) }
    // The editor's kept hue is OKLCH's, whichever space the graphs are in.
    fun keepHue(c: Colour) { c.oklch.c3.takeIf { !it.isNaN() }?.let { session.hue = it } }
    val preview: (Colour) -> Unit = { keepHue(it); session.preview(it) }
    val commit: (Colour) -> Unit = { keepHue(it); session.commit(it) }
    val words = SliceWords(
        "", stringResource(R.string.plane_lighter), stringResource(R.string.plane_darker),
        stringResource(R.string.plane_more), stringResource(R.string.plane_less),
        stringResource(R.string.wheel_hue_up), stringResource(R.string.wheel_hue_down),
    )
    LabScaffold(stringResource(R.string.tool_gamut), onBack, guide = GAMUT_GUIDE, tour = GAMUT_TOUR, base = true) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Centred(max = 720.dp) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp).coachTarget("gamut-shown"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(!lch, { lch = false; haptics.tick() }, SegmentedButtonDefaults.itemShape(0, 2), icon = {}) { Text(stringResource(R.string.p_oklch)) }
                            SegmentedButton(lch, { lch = true; haptics.tick() }, SegmentedButtonDefaults.itemShape(1, 2), icon = {}) { Text(stringResource(R.string.p_lch)) }
                        }
                        FilterChip(showP3, { showP3 = !showP3; haptics.tick() }, label = { Text(stringResource(R.string.gamut_edge_p3)) })
                        FilterChip(showRec, { showRec = !showRec; haptics.tick() }, label = { Text(stringResource(R.string.gamut_rec2020)) })
                        FilterChip(showModel, { showModel = !showModel; haptics.tick() }, label = { Text(stringResource(R.string.gamut_model)) })
                    }
                    // Lightness, chroma and hue in turn: each card's graph holds one of the others still.
                    val cards = listOf(
                        Triple(0, Slice.HUE, R.string.slice_name_lc),
                        Triple(1, Slice.LIGHTNESS, R.string.slice_name_hc),
                        Triple(2, Slice.CHROMA, R.string.slice_name_hl),
                    )
                    for ((channel, slice, name) in cards) {
                        val channelSaid = channelName(space, channel)
                        GraphCard(
                            channelSaid,
                            stringResource(
                                R.string.gamut_axes, channelName(space, slice.across), channelName(space, slice.up),
                                channelName(space, slice.fixed), channelText(space, slice.fixed, inSpace[slice.fixed], p[S.precision]),
                            ),
                            if (channel == 0) Modifier.coachTarget("gamut-graph") else Modifier,
                        ) {
                            SliceView(
                                slice = slice, space = space, colour = inSpace, fallbackHue = session.hue,
                                words = words.copy(name = stringResource(name)), describe = describe,
                                modifier = Modifier.fillMaxWidth().aspectRatio(1.9f),
                                span = span, outlines = outlines, useP3 = showP3,
                                onChange = preview, onCommit = commit,
                            )
                            ChannelSlider(
                                inSpace, channel, space.channels[channel].id.take(1).uppercase(), channelText(space, channel, inSpace[channel], p[S.precision]),
                                spokenLabel = channelSaid, editLabel = stringResource(R.string.slider_type_value, channelSaid),
                                scale = channelScale(space, channel),
                                onChange = preview, onCommit = commit,
                            )
                        }
                    }
                    if (showModel) {
                        GraphCard(stringResource(R.string.gamut_model), stringResource(R.string.gamut_model_note)) {
                            GamutModel(
                                space = space, colour = inSpace, fallbackHue = session.hue,
                                words = ModelWords(
                                    stringResource(R.string.gamut_model_name), stringResource(R.string.gamut_turn_left), stringResource(R.string.gamut_turn_right),
                                    stringResource(R.string.loupe_zoom_in), stringResource(R.string.loupe_zoom_out), stringResource(R.string.gamut_whole),
                                ),
                                modifier = Modifier.fillMaxWidth().aspectRatio(1.2f),
                                span = span, useP3 = showP3,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One graph with what goes under it, on a card of its own: its name, and a line on what it shows. */
@Composable
private fun GraphCard(title: String, note: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = SquircleShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, Modifier.padding(horizontal = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            Text(
                note, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}
