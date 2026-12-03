// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/Guides.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.ui.kit.toCompose

val DAILY_GUIDE = Guide(
    "daily", R.string.daily_title, R.string.guide_daily_what,
    listOf(R.string.guide_daily_1, R.string.guide_daily_2, R.string.guide_daily_3),
)

val GENERATOR_GUIDE = Guide(
    "generate", R.string.tool_generate, R.string.guide_generate_what,
    listOf(R.string.guide_generate_1, R.string.guide_generate_2, R.string.guide_generate_3, R.string.guide_generate_4, R.string.bl_guide_ramp, R.string.bl_guide_path),
)

val HARMONY_GUIDE = Guide(
    "harmony", R.string.tool_harmony, R.string.guide_harmony_what,
    listOf(R.string.guide_harmony_1, R.string.guide_harmony_2, R.string.guide_harmony_3),
    legend = { HarmonyLegend() },
)

val SCALE_GUIDE = Guide(
    "scale", R.string.tool_scale, R.string.guide_scale_what,
    listOf(
        R.string.guide_scale_1, R.string.guide_scale_2, R.string.sc_guide_step, R.string.sc_guide_ui,
        R.string.sc_guide_contrast, R.string.sc_guide_over, R.string.guide_scale_3,
    ),
)

val THEME_GUIDE = Guide(
    "theme", R.string.tool_theme, R.string.guide_theme_what,
    listOf(R.string.guide_theme_1, R.string.guide_theme_2, R.string.guide_theme_3),
)

val CONTRAST_GUIDE = Guide(
    "contrast", R.string.tool_contrast, R.string.guide_contrast_what,
    listOf(R.string.guide_contrast_1, R.string.guide_contrast_2, R.string.guide_contrast_3, R.string.con_guide_system, R.string.con_guide_partners),
)

val VISION_GUIDE = Guide(
    "vision", R.string.tool_vision, R.string.guide_vision_what,
    listOf(R.string.guide_vision_1, R.string.guide_vision_2, R.string.guide_vision_3, R.string.vis_guide_all, R.string.vis_guide_fix, R.string.vision_note),
)

val GAMUT_GUIDE = Guide(
    "gamut", R.string.tool_gamut, R.string.guide_gamut_what,
    listOf(R.string.guide_gamut_1, R.string.guide_gamut_2, R.string.guide_gamut_3, R.string.guide_gamut_4),
)

val COMPARE_GUIDE = Guide(
    "compare", R.string.tool_compare, R.string.guide_compare_what,
    listOf(R.string.guide_compare_1, R.string.guide_compare_2),
)

val GRADIENT_GUIDE = Guide(
    "gradient", R.string.tool_gradient, R.string.guide_gradient_what,
    listOf(R.string.guide_gradient_1, R.string.guide_gradient_midpoints, R.string.guide_gradient_hard, R.string.guide_gradient_2, R.string.guide_gradient_3, R.string.guide_gradient_4, R.string.bl_guide_ease, R.string.bl_guide_scrim, R.string.bl_guide_compare),
)

val MESH_GUIDE = Guide(
    "mesh", R.string.tool_mesh, R.string.guide_mesh_what,
    listOf(R.string.guide_mesh_1, R.string.guide_mesh_2, R.string.guide_mesh_3),
)

val MIX_GUIDE = Guide(
    "mix", R.string.tool_mix, R.string.guide_mix_what,
    listOf(R.string.guide_mix_1, R.string.guide_mix_2, R.string.guide_mix_3),
)

val PLAYGROUND_GUIDE = Guide(
    "playground", R.string.tool_playground, R.string.guide_playground_what,
    listOf(R.string.guide_playground_1, R.string.guide_playground_2, R.string.guide_playground_3, R.string.pg_guide_shuffle),
)

val GAME_GUIDE = Guide(
    "game", R.string.tool_game, R.string.guide_game_what, emptyList(),
)

val WALL_GUIDE = Guide(
    "wall", R.string.tool_wall, R.string.guide_wall_what,
    listOf(R.string.guide_wall_1, R.string.guide_wall_2, R.string.guide_wall_3, R.string.guide_wall_size, R.string.guide_wall_4),
)

val RECOLOUR_GUIDE = Guide(
    "recolour", R.string.tool_recolour, R.string.guide_recolour_what,
    listOf(R.string.guide_recolour_1, R.string.guide_recolour_2, R.string.guide_recolour_3),
)

val CODE_GUIDE = Guide(
    "code", R.string.tool_code, R.string.guide_code_what,
    listOf(R.string.guide_code_1, R.string.guide_code_2, R.string.guide_code_3, R.string.guide_code_4),
)

/** What each mark on the harmony wheel means, drawn as it appears there. */
@Composable
private fun HarmonyLegend() {
    val outline = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    val ring = (0..12).map { Colour(Space.OKLCH, 0.72, 0.13, it * 30.0).toCompose() }
    val sample = Colour(Space.OKLCH, 0.65, 0.15, 30.0).toCompose()
    LegendRow({
        Canvas(Modifier.size(36.dp)) { drawCircle(Brush.sweepGradient(ring, center), size.minDimension / 2 - 4.dp.toPx(), center, style = Stroke(6.dp.toPx())) }
    }, stringResource(R.string.legend_ring))
    LegendRow({
        Canvas(Modifier.size(36.dp)) { drawCircle(outline, 4.dp.toPx(), center) }
    }, stringResource(R.string.legend_centre))
    LegendRow({
        Canvas(Modifier.size(36.dp)) {
            drawLine(outline, Offset(2.dp.toPx(), size.height - 2.dp.toPx()), center, strokeWidth = 2.dp.toPx())
            drawCircle(surface, 13.dp.toPx(), center); drawCircle(sample, 10.dp.toPx(), center)
        }
    }, stringResource(R.string.legend_dot))
    LegendRow({
        Canvas(Modifier.size(36.dp)) {
            drawCircle(ink, 16.dp.toPx(), center, style = Stroke(2.dp.toPx()))
            drawCircle(surface, 13.dp.toPx(), center); drawCircle(sample, 10.dp.toPx(), center)
        }
    }, stringResource(R.string.legend_base))
    LegendRow({
        Canvas(Modifier.size(36.dp)) {
            drawLine(outline, Offset(4.dp.toPx(), size.height / 2), Offset(size.width - 4.dp.toPx(), size.height / 2), strokeWidth = 2.dp.toPx())
            drawCircle(Color.Gray, 3.dp.toPx(), center)
        }
    }, stringResource(R.string.legend_spoke))
}
