# WM Chroma features

Status words: **planned**, **built** (in the code, with its tests passing), **verified** (seen working on a phone), **deferred** (left out of this release, with the reason).

## Foundation

| Feature | Status | Notes |
|---|---|---|
| Gradle build, wm-suite at f6d3e1d, one build plus `fast` | built | No INTERNET permission in any build |
| Settings registry, generated pages, search, reset, settings file | built | Copied from WM Calendar |
| Theme that wears the active colour; graphite, wallpaper and accent looks | built | Scheme rebuilt on commit, glides on the `slow` spring |
| Motion levels and speed, vibration with detent and fence kinds | built | |
| Four tabs, configurable order and start tab | built | |
| Launcher icon | built | `tools/gen_icon.py` |

## Colour engine

| Feature | Status | Notes |
|---|---|---|
| sRGB, linear sRGB, Display P3, Rec. 2020, HSL, HSV, HWB, XYZ D65/D50, Lab, LCH, OKLab, OKLCH, HCT | built | Round trips at 1e-9, CSS Color 4 reference values, colormath as an oracle |
| CSS Color 4 gamut mapping, gamut edge | built | |
| Material 3 schemes and tonal palettes | built | material-color-utilities 6.0.0, golden master |
| Parsing and formats | planned | |
| Delta E 76, 2000, OK; WCAG and APCA contrast with a fix | planned | |
| Colour-vision simulation | planned | |
| Harmonies, scales, generator | planned | |
| Image palette, camera maths | planned | |
| Paint-style mixing, gradients | planned | |
| Colour names | planned | |

## Screens

| Feature | Status | Notes |
|---|---|---|
| Pick: OKLCH plane with gamut edge, hue ring, sliders, entry | planned | |
| Colour detail sheet | planned | |
| Tray and drag between tools | planned | |
| Library, history, search, undo | planned | |
| Capture: photo, camera, screen | planned | |
| Lab tools | planned | |
| Import, export, share | planned | |
| Tiles, shortcuts, widgets, text selection | planned | |
