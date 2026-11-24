# WM Chroma

A colour picker and colour manager for Android, part of the WM suite beside WM Keyboard, WM Pass, WM Translate and WM Calendar. It is free and open source, it has no ads and no account, and it asks for no network permission.

Chroma edits colour in OKLCH, so lightness holds while the hue moves, and it shows the edge of sRGB on the picker so you can see when a colour will not survive being written as hex. It picks from the camera, from photos and from the screen, keeps palettes and a history, checks contrast with WCAG 2 and APCA, previews colour-vision differences, and exports to CSS, Tailwind, Compose, Android XML, SwiftUI, Flutter and the usual palette files. `FEATURES.md` tracks what is built and what has been checked on a phone.

## Permissions

| Permission | Why |
|---|---|
| Camera | The camera colour meter and the QR scanner. Asked for when one of them opens |
| Notifications, foreground service (media projection) | The screen picker below Android 17 and the live loupe: Android requires a visible notification while the screen is captured, and the "Take picture" and "Stop" buttons live there |
| Display over other apps | The live loupe, which floats over whatever app is open. Granted in system settings, and asked for only when the loupe is first started |
| Vibrate | Detents, the gamut edge and confirmations |

There is no network permission. CameraX's video module asks for network state through media3; the app's manifest removes it, since Chroma never records or streams.

## What is where

| Path | What it holds |
|---|---|
| `engine/` | Plain Kotlin: colour spaces, conversions, gamut mapping, measures, generators, Material schemes |
| `formats/` | Palette files in and out, code export, share codes |
| `data/` | The store, over a small SQL interface |
| `platform/`, `capture/` | Android: SQLite, clipboard, wallpaper colours, camera, screen capture |
| `prefs/` | The settings registry |
| `ui/kit/`, `ui/pickers/` | Theme, motion, vibration, swatches, the picker planes and sliders |
| `app/` | Screens, navigation, widgets, tiles |
| `vendor/wm-suite/` | The suite's shared theme, settings screens and icons (git submodule) |
| `tools/` | Generators for the launcher icon and the colour-name table |

## Building

```bash
git submodule update --init
./gradlew :app:assembleFast
```

`fast` is the release build without R8, signed with the family key when `local.properties` names it. `./gradlew unitTests` runs every test, including the screenshot stills written to `app/build/outputs/roborazzi`.

## Licence

MIT. Colour names come from [meodai/color-names](https://github.com/meodai/color-names) (MIT); Material colour from material-color-utilities (Apache 2.0); icons are Material Symbols (Apache 2.0).
