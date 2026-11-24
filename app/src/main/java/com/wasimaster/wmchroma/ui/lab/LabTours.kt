package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.CoachStep

// The first-open tours of the Lab's tools. Each ends with the tool's base colour or colour set,
// where it has one, and the ? for the whole guide; LabScaffold adds those.

val GENERATOR_TOUR = listOf(
    CoachStep("gen-stripes", R.string.coach_gen_stripes_title, R.string.coach_gen_stripes_body),
    CoachStep("gen-rule", R.string.coach_gen_rule_title, R.string.coach_gen_rule_body),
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
)

val MESH_TOUR = listOf(
    CoachStep("mesh-canvas", R.string.coach_mesh_title, R.string.coach_mesh_body),
)

val THEME_TOUR = listOf(
    CoachStep("theme-seed", R.string.coach_theme_seed_title, R.string.coach_theme_seed_body),
    CoachStep("theme-style", R.string.coach_theme_style_title, R.string.coach_theme_style_body),
)

val PLAYGROUND_TOUR = listOf(
    CoachStep("play-screen", R.string.coach_play_screen_title, R.string.coach_play_screen_body),
    CoachStep("play-roles", R.string.coach_play_roles_title, R.string.coach_play_roles_body),
)
