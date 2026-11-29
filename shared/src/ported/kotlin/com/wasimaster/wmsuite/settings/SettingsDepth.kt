// Copied from vendor/wm-suite/settings-ui/src/main/java/com/wasimaster/wmsuite/settings/SettingsDepth.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmsuite.settings

public enum class SettingLevel {
    /**
     * Shown at every depth: what other keyboards offer, a feature's master
     * switch, or the list a page exists for.
     */
    BASIC,

    /** Shown at Standard and Everything: a choice a non-technical person could still want. */
    STANDARD,

    /** Shown at Everything only: timings, thresholds, multipliers, per-variant overrides. */
    ADVANCED,
}
