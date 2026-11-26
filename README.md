<div align="center">

<img alt="WM Chroma. Pick, build and check colours." src=".github/media/banner.png" width="1000">

### Every colour, on your phone.

A colour picker and colour toolbox for Android, from the WM suite. Pick a colour from anywhere,
keep it, build palettes and themes from it, check that it reads, and take it into your code.
No ads, no account, and no internet permission.

<a href="https://github.com/wasi-master/wm-chroma/releases/latest"><img src="https://img.shields.io/github/v/release/wasi-master/wm-chroma?style=flat-square&label=Release&color=3DDC84&logo=android&logoColor=white" alt="Latest release"></a>
<a href="https://play.google.com/store/apps/details?id=com.wasimaster.wmchroma"><img src="https://img.shields.io/badge/Google%20Play-WM%20Chroma-414141?style=flat-square&logo=googleplay&logoColor=white" alt="Google Play"></a>
<a href="https://f-droid.org/packages/com.wasimaster.wmchroma/"><img src="https://img.shields.io/f-droid/v/com.wasimaster.wmchroma?style=flat-square&label=F-Droid&color=1976D2&logo=fdroid&logoColor=white" alt="F-Droid"></a>
<a href="https://github.com/wasi-master/wm-chroma/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/wasi-master/wm-chroma/ci.yml?style=flat-square&label=CI&logo=githubactions&logoColor=white" alt="CI"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-1f6feb?style=flat-square&logo=spdx&logoColor=white" alt="MIT license"></a>

<a href="#how-it-treats-colour">How it treats colour</a> · <a href="#the-tour">Tour</a> · <a href="#privacy">Privacy</a> · <a href="#install">Install</a> · <a href="#build-it-yourself">Build</a>

</div>

## How it treats colour

Chroma is a tool for judging colour, so it tries to stay out of the way of the colour you are judging.

**The app wears your colour.** Its bars and buttons take on a theme made from the colour you are working on, and change when you let go of a drag, not during it. The pages themselves stay grey, because a tinted page changes how the colour on it looks. Large swatches and comparisons always sit on the same fixed grey. If you would rather the app stayed one colour, graphite, your wallpaper's colours or a fixed accent are a setting away.

**Lightness you can trust.** The picker works in OKLCH, a colour space built around how bright colours look to people rather than how a screen stores them. Move the hue and the lightness holds: a yellow does not glare beside a blue of the same lightness, and every palette, scale and ramp in the app is built the same way.

**Honest values.** Some colours cannot be written as hex. When yours is one of them, the swatch splits in two and the right half shows what hex and `rgb()` would really give; `oklch()` keeps the whole colour. Numbers line up in fixed-width figures, and a contrast ratio of 4.49 never rounds up to a pass. CMYK is marked approximate until you give it your printer's ICC profile in Settings › Colour values; from then on it goes through that profile.

**It explains itself.** A short tour on first launch points at the controls that matter, one at a time. Every Lab tool has its own tour the first time you open it, and a ? in its bar that says what the tool is for, how to read it and what to try.

**Nothing leaves your phone.** There is no internet permission in any build. A colour or palette goes somewhere only when you share it, save a file or write a backup. Android's own backup gets nothing from the app unless you turn that on in Settings › Library.

## A few screenshots

<table>
  <tr>
    <td><img src=".github/media/shots/1.png" width="130" alt="Pick a colour, the app wears it: the colour wheel"></td>
    <td><img src=".github/media/shots/2.png" width="130" alt="From the camera, a photo or the screen: the Capture tab"></td>
    <td><img src=".github/media/shots/3.png" width="130" alt="Pull down for a new palette: the generator with locks"></td>
    <td><img src=".github/media/shots/4.png" width="130" alt="Will the text be readable: the contrast grid"></td>
    <td><img src=".github/media/shots/5.png" width="130" alt="See it as others do: colour blindness preview"></td>
    <td><img src=".github/media/shots/6.png" width="130" alt="A whole Material theme from one colour"></td>
    <td><img src=".github/media/shots/7.png" width="130" alt="Straight into your code: CSS, Tailwind, Compose and swatch files"></td>
    <td><img src=".github/media/shots/8.png" width="130" alt="Keep what you find: palettes, tags and history"></td>
  </tr>
</table>

## The tour

The app has four tabs, and a tray of kept colours that follows you across all of them. Tap + on the tray to keep the colour you are on, tap a kept colour to edit it, hold it to move or remove it, or drag it into a tool.

### Pick

Drag on a wheel, a square, a spectrum or a grid of ready colours, or use plain sliders: RGB, HSL, OKLCH or CIE LCH. The Okhsv square is the familiar square with a hue that holds as you see it, and the HCT plane lays out Material's own space, tone down the side. Pinch a plane to zoom in for small steps. Move your finger up or down off a slider and it slows to a half, a quarter, then a tenth, for small steps. The hue slider pauses at colours that go with the one you started from, and at hues already in your tray, then lets go a few degrees past. Tap any number to type it. Where a slider's track runs past what your screen can show, that stretch is hatched.

The big swatch keeps the colour before beside the new one; tap the old side to go back. Tap the swatch to copy, hold it for every detail: each format, the nearest of about 30,000 colour names, contrast and harmonies. An Aa chip tells you how text reads in and on your colour, and Undo and Redo walk back through what you picked.

### Capture

- **Camera.** Point at a surface; the reading settles over a few frames and a ring fills as it steadies. Hold exposure and white balance, read a white card to correct for the light, turn on the torch, or freeze the frame and drop pins on it.
- **Photo.** Choose a photo (no permission needed) and pins land on its main colours, one to eight of them. Drag a pin, with a loupe, to wherever you like.
- **Screen.** Open what you want to pick from, then take a picture from the notification or from a Quick Settings tile. The live loupe floats over any app and reads the pixel under its crosshair as you move it.
- **Wallpaper.** Your wallpaper's own colours and, from Android 12, the system palettes made from it, saved as a palette in one tap.

### Library

Palettes in folders, with tags, search, pins and your own order, and a history of every colour by day and by where it came from. Deleting, reordering and contrast fixes can all be undone. Open a palette to share it as a link or QR (the page at wmchroma.pages.dev shows it to anyone without the app, and the colours stay in the link), export it, or send it to the Lab.

Export to CSS (with `oklch()` if you like), SCSS, Tailwind 3 and 4, Jetpack Compose, Android XML, SwiftUI, Flutter, design tokens, SVG and a plain hex list, or as ASE, ACO, GPL and Procreate swatch files, or a PNG or PDF sheet. Import any of those, or CSS and plain text with colours in it, as palettes or as a reference library to match against. A backup is one file with everything in it, and restoring one adds to what you have.

### Lab

The Lab works on your colour from Pick and the colours in your tray, or a palette you choose.

| Make colours | Check colours | Blend colours | Play |
|---|---|---|---|
| **Generator.** Whole palettes; pull down or shake for a new one, lock the ones you like | **Contrast grid.** Every pair as text on background, scored by WCAG 2 or APCA; a fix changes only lightness, so the hue stays yours | **Gradients.** CSS gradients, linear, radial or conic, drawn as a browser draws them, with CSS, Tailwind, Compose or SVG to copy | **Games.** Nine small games that train your eye, from putting hues in order to guessing the hex. Each keeps your best score |
| **Harmonies.** Colours that go with the base, found by turning its hue round the wheel | **Colour vision.** Your colours as people with each common kind of colour blindness see them, and the pairs that become hard to tell apart | **Mesh.** A grid of points, each with its own colour; drag one to bend the colours round it, then set it as your wallpaper | **Wallpaper.** Eight kinds of wallpaper drawn from your colours at your screen's size, a new layout at a tap, set on the home or lock screen |
| **Scales.** Lighter and darker steps, 50 to 950 like Tailwind's, tints, shades, tones, or steps that each meet a contrast ratio | **Compare.** Two colours side by side, how different they look in plain words, and in ΔE | **Mixer.** Mixes like paint, so blue and yellow make green, not grey; Match finds the parts for a colour you aim at | **Recolour a photo.** A photo in your colours, its main colours swapped for yours with the shading kept, or as a gradient map, duotone or poster |
| **Material theme.** A whole Material 3 scheme from one seed, in nine styles, light and dark, with the code | **Playground.** Your colours on a sample app screen, so you judge them in use, not as squares | | |
| **Code themes.** Your colours as an editor and terminal theme, every text colour checked to read on the ground, for VS Code, Neovim, Helix, Zed, Sublime Text, Base16, Alacritty, Kitty, WezTerm, Ghostty, Windows Terminal, iTerm2, Termux, Xresources and foot | | | |

### Around your phone

- Home-screen widgets: today's palette, the last colour, a palette you choose, a palette generator that makes a new one at a tap, and Odd one out, the game, played right on the home screen. Tap a colour to copy it.
- Quick Settings tiles to pick from the screen, read the camera, or copy the current colour.
- Select a colour code in any app and "Open in WM Chroma" takes it to Pick. Text, pictures and palette files can be shared to the app.
- Other apps can use WM Chroma as their colour picker, with your saved colours one tab away. See [For app developers](#for-app-developers).

### With Shizuku or root

Nothing here runs until you allow WM Chroma in Shizuku (or Sui), or turn on root, on the Settings › System page.

- Take screen pictures without Android's screen-sharing prompt or the recording chip.
- Give your phone's own system colours the theme you made in the Material theme tool. Restore puts back exactly what was there.
- Show the whole phone through a colour blindness filter, with a notification to turn it off.

## For app developers

Your app can open WM Chroma as its colour picker and get the colour back. Start the activity for a result:

```kotlin
val pick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
    val data = r.data ?: return@registerForActivityResult
    if (r.resultCode == Activity.RESULT_OK) {
        val argb = data.getIntExtra("com.wasimaster.wmchroma.extra.COLOR", 0)
        val oklch = data.getStringExtra("com.wasimaster.wmchroma.extra.OKLCH")
    }
}

pick.launch(
    Intent("com.wasimaster.wmchroma.action.PICK_COLOR")
        .putExtra("com.wasimaster.wmchroma.extra.COLOR", currentArgb) // or extra.COLOR_TEXT: "#3a86ff", "oklch(60% 0.2 260)"
        .putExtra("com.wasimaster.wmchroma.extra.ALPHA", true)        // let the person choose opacity
        .putExtra(Intent.EXTRA_TITLE, "Text colour"),
)
```

The result carries the colour four ways: `extra.COLOR` (ARGB int, in sRGB), `extra.HEX` (`#rrggbb`, or `#rrggbbaa` with opacity), `extra.OKLCH` (keeps a colour wider than sRGB) and `extra.NAME` (the nearest colour name, when names are on). Apps written for the OpenIntents colour picker work too: `org.openintents.action.PICK_COLOR` with `org.openintents.extra.COLOR` in and out. On Android 11 and later, declare the action in your manifest's `<queries>` if you check for a picker before starting one. The contract is in [`bridge/PickContract.kt`](app/src/main/java/com/wasimaster/wmchroma/bridge/PickContract.kt).

## Privacy

WM Chroma has no internet permission, so it cannot send anything anywhere. Each permission it does have is asked for when you first use the thing that needs it, and the app says why in its own words before Android asks.

| Permission | Why |
|---|---|
| Camera | The camera colour meter and the QR scanner. Each explains and waits for your tap before asking |
| Notifications, foreground service (screen capture) | The screen picker below Android 17 and the live loupe. Android requires a visible notification while the screen is captured, and the "Take picture" and "Stop" buttons live there |
| Display over other apps | The live loupe, which floats over whatever app is open. Granted in system settings when you first start the loupe |
| Vibrate | Small taps as the hue slider crosses a mark, at the edge of what hex can hold, and on confirmations |
| Set wallpaper | The wallpaper maker, the mesh tool and Recolour set your wallpaper, only when you tap Set as wallpaper. Android grants it at install and never asks |
| Write secure settings | Never granted on install. Only the System page grants it, through Shizuku or root, for phone colours and the whole-phone filter |

Android's backup, which on most phones keeps app data in a Google account, is off for WM Chroma until you turn on "Include in Android's backup" under Settings › Library. With it on, the library and the settings go; the root switch and the other settings that belong to one phone are reset on the phone that restores them.

CameraX's video module asks for network state through media3; the manifest removes it, since Chroma never records or streams. There is no Google Play Services, ML Kit or tracking library in any build, so the F-Droid and Play builds are the same app.

## Install

- [Google Play](https://play.google.com/store/apps/details?id=com.wasimaster.wmchroma)
- [F-Droid](https://f-droid.org/packages/com.wasimaster.wmchroma/), where it is listed as WM Color Picker
- The APK from [the latest release](https://github.com/wasi-master/wm-chroma/releases/latest)

Android 8.0 or later. On a phone with a wide-colour screen the picker shows Display P3, with the edge of ordinary sRGB drawn on top.

## Build it yourself

```bash
git submodule update --init
```

```bash
./gradlew :app:assembleFast
```

`fast` is the release build without R8, signed with the family key when `local.properties` names it. `./gradlew unitTests` runs every test, including the screenshot stills written to `app/build/outputs/roborazzi`. A few stills are compared with the pictures in `app/src/test/goldens`; after a change you meant, record them again with `./gradlew :app:testDebugUnitTest --tests '*GoldenShots' -Pgoldens=record`. After changing a string, run `python3 tools/gen_en_us.py`, which writes the American spellings. `FEATURES.md` tracks what is built and what has been checked on a phone, and `DESIGN.md` holds the rules every screen follows.

| Path | What it holds |
|---|---|
| `engine/` | Plain Kotlin: colour spaces, conversions, gamut mapping, measures, generators, Material schemes |
| `formats/` | Palette files in and out, code export, share codes |
| `data/` | The store, over a small SQL interface |
| `platform/`, `capture/` | Android: SQLite, clipboard, wallpaper colours, camera, screen capture |
| `shell/` | Shizuku and root: the user service and the commands it runs |
| `prefs/` | The settings registry |
| `ui/kit/`, `ui/pickers/` | Theme, motion, vibration, swatches, the picker planes and sliders |
| `app/` | Screens, navigation, widgets, tiles |
| `vendor/wm-suite/` | The suite's shared theme, settings screens and icons (git submodule) |
| `tools/` | Generators for the launcher icon, the colour-name table, the widget previews and the American spellings |
| `play/` | `slides.py`, which draws the store art |
| `fastlane/` | Store listings: `metadata/` is F-Droid's, `play/metadata/` is Google Play's |
| `packaging/fdroid/` | The F-Droid build recipe |

### Store art

```bash
./gradlew :app:testDebugUnitTest --tests 'com.wasimaster.wmchroma.PlayShots'
```

```bash
python3 play/slides.py
```

The first renders the app's screens to `app/build/play-shots/`; the second frames them, and needs Pillow. Google Play takes at most eight phone screenshots and F-Droid takes any number, so each store gets its own set: eight phone and six tablet slides for Play, sixteen and eight for F-Droid. The script also writes the feature graphics, the store icons, and the banner, social preview and shots in `.github/media/`.

`bundle exec fastlane android listing` uploads Play's text and images. F-Droid reads its tree straight from the repository.

## Licence

MIT. Colour names come from [meodai/color-names](https://github.com/meodai/color-names) (MIT); Material colour from material-color-utilities (Apache 2.0); QR codes are read with ZXing (Apache 2.0); icons are Material Symbols (Apache 2.0), and the export formats' marks come from Simple Icons (CC0).
