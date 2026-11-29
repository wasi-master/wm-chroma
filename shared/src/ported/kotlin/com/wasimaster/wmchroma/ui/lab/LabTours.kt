// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/LabTours.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.CoachStep

// The first-open tours of the Lab's tools. Each ends with the tool's base colour or colour set,
// where it has one, and the ? for the whole guide; LabScaffold adds those.

val GENERATOR_TOUR = listOf(
    CoachStep("gen-stripes", R.string.coach_gen_stripes_title, R.string.coach_gen_stripes_body),
    CoachStep("gen-rule", R.string.coach_gen_rule_title, R.string.coach_gen_rule_body),
    CoachStep("gen-path", R.string.bl_coach_path_title, R.string.bl_coach_path_body),
    CoachStep("gen-variety", R.string.coach_gen_variety_title, R.string.coach_gen_variety_body),
    CoachStep("gen-try", R.string.coach_gen_try_title, R.string.coach_gen_try_body),
)

val HARMONY_TOUR = listOf(
    CoachStep("harmony-tabs", R.string.coach_harmony_tabs_title, R.string.coach_harmony_tabs_body),
    CoachStep("harmony-wheel", R.string.coach_harmony_wheel_title, R.string.coach_harmony_wheel_body),
)

val GRADIENT_TOUR = listOf(
    CoachStep("grad-preview", R.string.coach_grad_preview_title, R.string.coach_grad_preview_body),
    CoachStep("grad-stops", R.string.coach_grad_stops_title, R.string.coach_grad_stops_body),
    CoachStep("grad-stop", R.string.coach_grad_stop_title, R.string.coach_grad_stop_body),
    CoachStep("grad-presets", R.string.coach_grad_presets_title, R.string.coach_grad_presets_body),
    CoachStep("grad-kind", R.string.coach_grad_kind_title, R.string.coach_grad_kind_body),
    CoachStep("grad-shape", R.string.coach_grad_shape_title, R.string.coach_grad_shape_body),
    CoachStep("grad-space", R.string.coach_grad_space_title, R.string.coach_grad_space_body),
    CoachStep("grad-compare", R.string.bl_coach_compare_title, R.string.bl_coach_compare_body),
    CoachStep("grad-samples", R.string.coach_grad_samples_title, R.string.coach_grad_samples_body),
    CoachStep("grad-code", R.string.coach_grad_code_title, R.string.coach_grad_code_body),
)

val MESH_TOUR = listOf(
    CoachStep("mesh-grid", R.string.coach_mesh_grid_title, R.string.coach_mesh_grid_body),
    CoachStep("mesh-canvas", R.string.coach_mesh_title, R.string.coach_mesh_body),
    CoachStep("mesh-colours", R.string.coach_mesh_colours_title, R.string.coach_mesh_colours_body),
    CoachStep("mesh-actions", R.string.coach_mesh_actions_title, R.string.coach_mesh_actions_body),
)

val THEME_TOUR = listOf(
    CoachStep("theme-seed", R.string.coach_theme_seed_title, R.string.coach_theme_seed_body),
    CoachStep("theme-style", R.string.coach_theme_style_title, R.string.coach_theme_style_body),
)

val PLAYGROUND_TOUR = listOf(
    CoachStep("play-screen", R.string.coach_play_screen_title, R.string.coach_play_screen_body),
    CoachStep("play-shuffle", R.string.pg_coach_shuffle_title, R.string.pg_coach_shuffle_body),
    CoachStep("play-ground", R.string.coach_play_ground_title, R.string.coach_play_ground_body),
    CoachStep("play-roles", R.string.coach_play_roles_title, R.string.coach_play_roles_body),
)

val VISION_TOUR = listOf(
    CoachStep("vision-kinds", R.string.coach_vision_kinds_title, R.string.coach_vision_kinds_body),
    CoachStep("vision-severity", R.string.coach_vision_severity_title, R.string.coach_vision_severity_body),
    CoachStep("vision-typical", R.string.coach_vision_typical_title, R.string.coach_vision_typical_body),
    CoachStep("vision-seen", R.string.coach_vision_seen_title, R.string.coach_vision_seen_body),
    CoachStep("vision-clash", R.string.coach_vision_clash_title, R.string.coach_vision_clash_body),
    CoachStep("vision-everywhere", R.string.coach_vision_everywhere_title, R.string.coach_vision_everywhere_body),
    CoachStep("vision-phone", R.string.coach_vision_phone_title, R.string.coach_vision_phone_body),
)

val GAMUT_TOUR = listOf(
    CoachStep("gamut-shown", R.string.coach_gamut_shown_title, R.string.coach_gamut_shown_body),
    CoachStep("gamut-graph", R.string.coach_gamut_graph_title, R.string.coach_gamut_graph_body),
)

val COMPARE_TOUR = listOf(
    CoachStep("compare-sides", R.string.coach_compare_sides_title, R.string.coach_compare_sides_body),
    CoachStep("compare-swap", R.string.coach_compare_swap_title, R.string.coach_compare_swap_body),
    CoachStep("compare-reading", R.string.coach_compare_reading_title, R.string.coach_compare_reading_body),
    CoachStep("compare-de", R.string.coach_compare_de_title, R.string.coach_compare_de_body),
    CoachStep("compare-where", R.string.coach_compare_where_title, R.string.coach_compare_where_body),
)

val MIX_TOUR = listOf(
    CoachStep("mix-tabs", R.string.coach_mix_tabs_title, R.string.coach_mix_tabs_body),
    CoachStep("mix-result", R.string.coach_mix_result_title, R.string.coach_mix_result_body),
    CoachStep("mix-mode", R.string.coach_mix_mode_title, R.string.coach_mix_mode_body),
    CoachStep("mix-paint", R.string.coach_mix_paint_title, R.string.coach_mix_paint_body),
    CoachStep("mix-parts", R.string.coach_mix_parts_title, R.string.coach_mix_parts_body),
    CoachStep("mix-add", R.string.coach_mix_add_title, R.string.coach_mix_add_body),
    CoachStep("mix-use", R.string.coach_mix_use_title, R.string.coach_mix_use_body),
)

val CONTRAST_TOUR = listOf(
    CoachStep("contrast-method", R.string.coach_contrast_method_title, R.string.coach_contrast_method_body),
    CoachStep("contrast-target", R.string.coach_contrast_target_title, R.string.coach_contrast_target_body),
    CoachStep("contrast-grid", R.string.coach_contrast_grid_title, R.string.coach_contrast_grid_body),
)

val SCALE_TOUR = listOf(
    CoachStep("scale-kinds", R.string.coach_scale_kinds_title, R.string.coach_scale_kinds_body),
    CoachStep("scale-steps", R.string.coach_scale_steps_title, R.string.coach_scale_steps_body),
    CoachStep("scale-save", R.string.coach_scale_save_title, R.string.coach_scale_save_body),
)

val GAME_TOUR = listOf(
    CoachStep("game-grid", R.string.coach_game_grid_title, R.string.coach_game_grid_body),
    CoachStep("game-card", R.string.coach_game_card_title, R.string.coach_game_card_body),
    CoachStep("game-tint", R.string.coach_game_tint_title, R.string.coach_game_tint_body),
)

val CODE_TOUR = listOf(
    CoachStep("code-mode", R.string.coach_code_mode_title, R.string.coach_code_mode_body),
    CoachStep("code-preview", R.string.coach_code_preview_title, R.string.coach_code_preview_body),
    CoachStep("code-formats", R.string.coach_code_formats_title, R.string.coach_code_formats_body),
    CoachStep("code-actions", R.string.coach_code_actions_title, R.string.coach_code_actions_body),
)

val WALL_TOUR = listOf(
    CoachStep("wall-preview", R.string.coach_wall_preview_title, R.string.coach_wall_preview_body),
    CoachStep("wall-templates", R.string.coach_wall_templates_title, R.string.coach_wall_templates_body),
    CoachStep("wall-controls", R.string.coach_wall_controls_title, R.string.coach_wall_controls_body),
    CoachStep("wall-actions", R.string.coach_wall_actions_title, R.string.coach_wall_actions_body),
)

val RECOLOUR_TOUR = listOf(
    CoachStep("recolour-photo", R.string.coach_recolour_photo_title, R.string.coach_recolour_photo_body),
    CoachStep("recolour-modes", R.string.coach_recolour_modes_title, R.string.coach_recolour_modes_body),
    CoachStep("recolour-strength", R.string.coach_recolour_strength_title, R.string.coach_recolour_strength_body),
    CoachStep("recolour-actions", R.string.coach_recolour_actions_title, R.string.coach_recolour_actions_body),
)
