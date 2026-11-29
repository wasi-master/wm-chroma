package com.wasimaster.wmchroma.ui.capture

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R

/** The ways a pick from the screen can be taken once the person has opened what to pick from. */
enum class Trigger(val id: String, @StringRes val label: Int, @StringRes val sum: Int) {
    BUTTON("button", R.string.c_trigger_button, R.string.trigger_button_sum),
    NOTIFICATION("notification", R.string.c_trigger_notification, R.string.trigger_notification_sum),
    TILE("tile", R.string.trigger_tile_label, R.string.trigger_tile_sum),
}

/**
 * Asks how this pick should be taken, each way drawn on a small phone so the choice is seen
 * rather than read: a button floating over an app, a notification dropping down over it, or the
 * tile in Quick Settings. The answer is for this pick; Settings keeps one for every time.
 */
@Composable
fun TriggerChooser(onPick: (Trigger) -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.trigger_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(stringResource(R.string.trigger_body))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in Trigger.entries) Way(t) { onPick(t) }
                }
                Text(stringResource(R.string.trigger_settings_note), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        },
    )
}

@Composable
private fun RowScope.Way(t: Trigger, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = scheme.surfaceContainerHighest,
        modifier = Modifier.weight(1f).fillMaxHeight(),
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            WayPicture(t, Modifier.fillMaxWidth(0.82f).aspectRatio(0.56f))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(t.label), style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, textAlign = TextAlign.Center)
            Spacer(Modifier.height(2.dp))
            Text(stringResource(t.sum), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/**
 * A phone showing some app, with the way to take the picture over it in the theme's primary
 * colour, so the eye goes to it. Only a picture: the card's words say the same to TalkBack.
 */
@Composable
private fun WayPicture(t: Trigger, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val body = scheme.outline
    val screen = scheme.surface
    val lines = scheme.onSurface.copy(alpha = 0.22f)
    val accent = scheme.primary
    val onAccent = scheme.onPrimary
    Canvas(modifier.clearAndSetSemantics {}) {
        val w = size.width
        val h = size.height
        val edge = w * 0.06f
        drawRoundRect(body, cornerRadius = CornerRadius(w * 0.16f))
        val sx = edge
        val sy = edge
        val sw = w - edge * 2
        val sh = h - edge * 2
        drawRoundRect(screen, Offset(sx, sy), Size(sw, sh), CornerRadius(w * 0.12f))
        // Some app to pick from: a picture with colour in it, and lines of text.
        drawRoundRect(Color(0xFFE2583E), Offset(sx + sw * 0.1f, sy + sh * 0.16f), Size(sw * 0.8f, sh * 0.16f), CornerRadius(sw * 0.06f))
        drawRoundRect(Color(0xFF3A86FF), Offset(sx + sw * 0.1f, sy + sh * 0.3f), Size(sw * 0.8f, sh * 0.1f), CornerRadius(sw * 0.06f))
        for (i in 0..3) {
            val long = if (i == 3) 0.5f else 0.8f
            drawRoundRect(lines, Offset(sx + sw * 0.1f, sy + sh * (0.5f + i * 0.08f)), Size(sw * long, sh * 0.035f), CornerRadius(sh * 0.02f))
        }
        when (t) {
            Trigger.BUTTON -> {
                val c = Offset(sx + sw * 0.78f, sy + sh * 0.8f)
                drawCircle(accent, radius = sw * 0.14f, center = c)
                // An eyedropper's tip, near enough at this size: a ring and its point.
                drawCircle(onAccent, radius = sw * 0.05f, center = c, style = Stroke(width = sw * 0.022f))
            }
            Trigger.NOTIFICATION -> {
                val top = sy + sh * 0.04f
                val card = Size(sw * 0.9f, sh * 0.15f)
                drawRoundRect(accent, Offset(sx + sw * 0.05f, top), card, CornerRadius(sw * 0.07f))
                drawCircle(onAccent, radius = card.height * 0.2f, center = Offset(sx + sw * 0.05f + card.height * 0.42f, top + card.height / 2))
                drawRoundRect(onAccent.copy(alpha = 0.85f), Offset(sx + sw * 0.05f + card.height * 0.78f, top + card.height * 0.3f), Size(card.width * 0.5f, card.height * 0.13f), CornerRadius(card.height * 0.07f))
                drawRoundRect(onAccent.copy(alpha = 0.55f), Offset(sx + sw * 0.05f + card.height * 0.78f, top + card.height * 0.58f), Size(card.width * 0.36f, card.height * 0.12f), CornerRadius(card.height * 0.06f))
            }
            Trigger.TILE -> {
                // Quick Settings pulled down over the app, the Pick tile among the others.
                val panel = Size(sw, sh * 0.46f)
                drawRoundRect(scheme.inverseSurface, Offset(sx, sy), panel, CornerRadius(w * 0.12f))
                val gap = sw * 0.06f
                val tw = (sw - gap * 3) / 2
                val th = panel.height * 0.24f
                for (row in 0..2) for (col in 0..1) {
                    val at = Offset(sx + gap + col * (tw + gap), sy + panel.height * 0.14f + row * (th + panel.height * 0.06f))
                    val pick = row == 1 && col == 0
                    drawRoundRect(if (pick) accent else scheme.inverseOnSurface.copy(alpha = 0.22f), at, Size(tw, th), CornerRadius(th / 2))
                }
            }
        }
    }
}
