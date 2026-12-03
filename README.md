<div align="center">

<img alt="WM Chroma. Pick, build and check colours." src=".github/media/banner.png" width="1000">

### Every colour, on your phone.

A colour picker and colour toolbox for Android, from the WM Suite. Pick a colour from anywhere,
keep it, build palettes and themes from it, check that it reads, and take it into your code.
No ads, no account, and no internet permission. The same app also runs on a computer and
[in a browser](https://wmchroma.pages.dev/app/).

<a href="https://github.com/wasi-master/wm-chroma/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/wasi-master/wm-chroma/ci.yml?style=flat-square&label=CI&logo=githubactions&logoColor=white" alt="CI"></a>
<a href="#install"><img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0 or later"></a>
<a href="https://supportkori.com/wasimaster"><img src="https://img.shields.io/badge/SupportKori-Sponsor-FFDD00?style=flat-square&labelColor=101828" alt="Sponsor on SupportKori"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-1f6feb?style=flat-square&logo=spdx&logoColor=white" alt="MIT license"></a>

<a href="#install">Install</a> · <a href="#the-tour">Tour</a> · <a href="#for-app-developers">For developers</a> · <a href="#privacy">Privacy</a> · <a href="#faq">FAQ</a> · <a href="#build-it-yourself">Build</a> · <a href="FEATURES.md"><b>Every feature</b></a>

</div>

## Why it exists

Picking a colour is the start of the job. After that you need colours that go with it, text that
reads on it, a check for people who see colour differently, and the result in a form your code or
drawing app accepts. WM Chroma does all of that on the phone, and tries to stay out of the way of
the colour you are judging.

**The app wears your colour.** Its bars and buttons take on a theme made from the colour you are
working on, and change when you let go of a drag, not during it. The pages themselves stay grey,
because a tinted page changes how the colour on it looks. Large swatches and comparisons always sit
on the same fixed grey. Graphite, your wallpaper's colours or a fixed accent are a setting away.

**Lightness you can trust.** The picker works in OKLCH, a colour space built around how bright
colours look to people, not how a screen stores them. Move the hue and the lightness holds: a
yellow does not glare beside a blue of the same lightness. Every palette, scale and ramp in the app
is built the same way.

**Honest values.** Some colours cannot be written as hex. When yours is one of them, the swatch
splits in two and the right half shows what hex and `rgb()` would give; `oklch()` keeps the whole
colour. Numbers line up in fixed-width figures, and a contrast ratio of 4.49 never rounds up to a
pass.

**It explains itself.** A short tour on first launch points at the controls that matter. Every Lab
tool has its own tour the first time you open it, and a ? in its bar that says what the tool is for,
how to read it and what to try.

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

The app has four tabs, and a tray of kept colours that follows you across all of them. Tap + on the
tray to keep the colour you are on, tap a kept colour to edit it, hold it to move or remove it, or
drag it into a tool.

### Pick

- **Ways to pick.** A wheel, a square, a spectrum, a grid of ready colours, RGB sliders, or a plane
  in HSL, Okhsv, Okhsl, OKLCH or CIE LCH. OKLCH can also be laid out as hue by chroma or hue by
  lightness. The Okhsv square keeps its hue as you see it, and the HCT plane lays out Material's own
  space, tone down the side.
- **Small steps.** Pinch a plane to zoom in. Turn on fine drag in Settings, and a slider slows to
  a half, a quarter, then a tenth as your finger moves up or down off it. Tap any number to type it.
- **Hue stops.** The hue slider pauses at even steps (every 30° unless you change it), at colours
  that go with the one you started from, and at hues already in your tray, then lets go a few
  degrees past. Where a slider's track runs past what your
  screen can show, that stretch is hatched.
- **Before and after.** The big swatch keeps the old colour beside the new one; tap the old side to
  go back. Undo and Redo walk back through what you picked.
- **Every detail.** Tap the swatch to copy. Hold it for each format, the nearest of about 32,000
  colour names, contrast and harmonies. An Aa chip tells you how text reads in and on your colour.

### Capture

- **Camera.** Point at a surface; the reading settles over a few frames and a ring fills as it
  steadies. Hold exposure and white balance, read a white card to correct for the light, turn on
  the torch, or freeze the frame and drop pins on it.
- **Photo.** Choose a photo (no permission needed) and pins land on its main colours, one to eight
  of them. Drag a pin, with a loupe, to wherever you like.
- **Screen.** Open what you want to pick from, then take a picture from the notification or a
  floating button. The Quick Settings tile takes one straight away, and from Android 17 it opens
  the system eyedropper instead. The live loupe floats over any app and reads the pixel under its
  crosshair as you move it.
- **Wallpaper.** Your wallpaper's own colours and, from Android 12, the system palettes made from
  it, saved as a palette in one tap.

### Library

- **Palettes and history.** Palettes in folders, with tags, search, pins and your own order, and a
  history of every colour by day and by where it came from. Deleting, reordering and contrast fixes
  can all be undone.
- **Sharing.** A palette goes out as a link or QR code. The page at wmchroma.pages.dev shows it to
  anyone without the app, and the colours stay in the link. Scan a palette's QR code from Import to
  bring it in.
- **Export** to CSS (with `oklch()` if you like), SCSS, Tailwind 3 and 4, Jetpack Compose, Android
  XML, SwiftUI, Flutter, design tokens, SVG and a plain hex list, or as ASE, ACO, GPL and Procreate
  swatch files, or a PNG or PDF sheet.
- **Import** palette files, or CSS and plain text with colours in it, as palettes or as a reference
  library to match against.
- **Backups** are one file with everything in it. Restoring one adds to what you have.

### Lab

The Lab works on your colour from Pick and the colours in your tray, or a palette you choose. Above
its tools sits Today's palette: five colours from the day's mood, the same on every phone, with a
strip of the days before it.

| | |
|---|---|
| **Make** | **Generator:** whole palettes; pull down or shake for a new one, and lock the ones you like. Ramp and Path modes lay colours out by lightness or along a line across the OKLCH wheel. **Harmonies:** colours that go with the base, found by turning its hue round the wheel. **Scales:** steps from 50 to 950 like Tailwind's, tints, shades, tones, steps that each meet a contrast ratio, or twelve steps named for their job in an interface. **Chart colours:** ordered, two-sided and category palettes for charts, kept apart for colour-blind readers, and ColorBrewer's schemes. **Material theme:** a whole Material 3 scheme from one seed, in nine styles and four contrast levels, light and dark, with the code. **Code themes:** your colours as an editor and terminal theme, every text colour checked to read on the ground, for VS Code, Neovim, Helix, Zed, Sublime Text, Base16, Alacritty, Kitty, WezTerm, Ghostty, Windows Terminal, iTerm2, Termux, Xresources and foot. |
| **Check** | **Contrast grid:** every pair as text on background, scored by WCAG 2 or APCA; a fix changes only lightness, so the hue stays yours. System builds hues that meet set contrast targets on one background, and Find partners lists colours that pass beside one you keep. **Colour vision:** your colours as people with each common kind of colour blindness see them, and the pairs that become hard to tell apart; Fix clashes pulls those pairs apart and keeps the colours you lock. **Compare:** two colours side by side, how different they look in plain words, and in ΔE. **Gamut:** OKLCH or CIE LCH cut three ways through your colour, with the edges of sRGB, Display P3 and Rec. 2020, and a 3D model to turn. |
| **Blend** | **Gradients:** linear, radial or conic, drawn as a browser draws them, with CSS, Tailwind, Compose or SVG to copy. **Mesh:** a grid of points, each with its own colour; drag one to bend the colours round it. **Mixer:** mixes like paint, so blue and yellow make green, not grey; Match finds the parts for a colour you aim at. |
| **Try them out** | **Playground:** your colours on ten sample app screens, with text that fails marked in place. **Wallpaper:** fourteen kinds drawn from your colours at your screen's size, or at another shape and resolution, set on the home or lock screen. **Recolour a photo:** grade it in your colours, swap its main colours for yours with the shading kept, or make a gradient map, duotone or poster. **Games:** seventeen small games that train your eye, from putting hues in order to a daily hex puzzle that is the same for everyone. Each keeps your best score. |

### Around your phone

- **Home-screen widgets:** today's palette, the last colour, a palette you choose, a palette
  generator that makes a new one at a tap, and Odd one out, the game, played on the home screen.
  Tap a colour to copy it.
- **Quick Settings tiles** to pick from the screen, read the camera, or copy the current colour.
- **App shortcuts:** hold the icon to pick from the screen, open the camera or make a palette.
- **From other apps:** select a colour code anywhere and "Open in WM Chroma" takes it to Pick. Text,
  pictures and palette files can be shared to the app.
- **WM Keyboard** can type a colour by name or in your chosen formats, offer your palettes, tray and
  recent colours, and start a screen pick. Turn it off under Settings › System.

### With Shizuku or root

Nothing here runs until you allow WM Chroma in Shizuku (or Sui), or turn on root, on the
Settings › System page.

- Take screen pictures without Android's screen-sharing prompt or the recording chip.
- Give your phone's own system colours the theme you made in the Material theme tool. Restore puts
  back exactly what was there.
- Show the whole phone through a colour blindness filter, with a notification to turn it off.
- Keep changing the phone colours and the filter when Shizuku is not running.

[`FEATURES.md`](FEATURES.md) lists every feature, with what is built and what has been checked on a phone.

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

WM Chroma has no internet permission in any build, so it cannot send anything anywhere. A colour or
palette leaves the phone only when you share it, save a file or write a backup. There is no Google
Play Services, ML Kit or tracking library in the app.

Each permission is explained in the app's own words when you first use the thing that needs it,
before Android asks.

| Permission | Why |
|---|---|
| Camera | The camera colour meter and the QR scanner. Each explains and waits for your tap before asking |
| Notifications, foreground service (screen capture) | The screen picker and the live loupe. Android requires a visible notification while the screen is captured, and the "Take picture" and "Stop" buttons live there |
| Display over other apps | The live loupe, which floats over whatever app is open. Granted in system settings when you first start the loupe |
| Vibrate | Small taps as the hue slider crosses a mark, at the edge of what hex can hold, and on confirmations |
| Set wallpaper | The wallpaper maker, the mesh tool and Recolour set your wallpaper, only when you tap Set as wallpaper. Android grants it at install and never asks |
| Write secure settings | Never granted on install. Only the System page grants it, through Shizuku or root, for phone colours and the whole-phone filter |
| Shizuku | Asked for only when you turn on Shizuku on the System page |

Android's backup, which on most phones keeps app data in a Google account, is off for WM Chroma
until you turn on "Include in Android's backup" under Settings › Library. With it on, the library
and the settings go; the root switch and the other settings that belong to one phone are reset on
the phone that restores them.

CameraX's video module asks for network state through media3. The manifest removes it, since Chroma
never records or streams.

The desktop app has no network code. The web app loads its own files from wmchroma.pages.dev and
nothing else; a content security policy blocks every other address. It then keeps working offline,
and its palettes stay in the browser's storage, so clearing the site's data deletes them.

## Install

WM Chroma is at 0.1.0 and has no packaged release yet. Until the first one, [build it from
source](#build-it-yourself). Release APKs will be on the
[GitHub releases page](https://github.com/wasi-master/wm-chroma/releases), and Google Play and
F-Droid listings will follow. F-Droid will list it as WM Color Picker.

The web app needs no install: open [wmchroma.pages.dev/app](https://wmchroma.pages.dev/app/) in a
browser. The desktop app for macOS, Windows and Linux has no download yet; run it from source with
`./gradlew :desktop:run`. Both lack the phone-only parts: the camera, widgets, tiles, the live loupe
and the Shizuku features.

Needs Android 8.0 or later. On a phone with a wide-colour screen the picker shows Display P3, with
the edge of ordinary sRGB drawn on top.

## FAQ

<details>
<summary><b>Why is my swatch split in two?</b></summary>
<br>
Your colour is outside sRGB, so hex and <code>rgb()</code> cannot hold it. The right half shows what
they would give. Copy it as <code>oklch()</code> to keep the whole colour.
</details>

<details>
<summary><b>Why is CMYK marked approximate?</b></summary>
<br>
Without your printer's profile it comes from a plain formula. Add the printer's ICC profile in
Settings › Colour values, and CMYK goes through that profile from then on.
</details>

<details>
<summary><b>Why is there a notification while I pick from the screen?</b></summary>
<br>
Android requires a visible one while the screen is captured. The "Take picture" and "Stop" buttons
live there. A picture taken for picking is kept in memory, not on disk.
</details>

<details>
<summary><b>Do I need Shizuku or root?</b></summary>
<br>
No. They add the three things listed under <a href="#with-shizuku-or-root">With Shizuku or root</a>,
and everything else works without them.
</details>

<details>
<summary><b>How do I move my library to another phone?</b></summary>
<br>
Write a backup on the old phone, move the file across and restore it on the new one. Restoring adds
to what is already there.
</details>

## Build it yourself

You need the Android SDK and a JDK. CI builds with JDK 21.

```bash
git submodule update --init
```

```bash
./gradlew :app:assembleFast
```

```bash
./gradlew unitTests
```

`fast` is the release build without R8, signed with the family key when `local.properties` names
it. `unitTests` runs the tests of the phone app and the core modules, including the screenshot
stills written to `app/build/outputs/roborazzi`. The desktop and web apps' tests run with
`./gradlew :shared:desktopTest :desktop:test`.

The desktop and web apps are part of the build by default, so the first build downloads Node.js
for the web target. Add `-Pwm.kmp.targets=jvm` to leave them out, as the F-Droid recipe does.
`./gradlew :desktop:run` starts the desktop app. [`MULTIPLATFORM.md`](MULTIPLATFORM.md) covers
both apps: building and packaging them, where they keep their data, and what only the phone can do.

A few stills are compared with the pictures in `app/src/test/goldens`. After a change you meant,
record them again with
`./gradlew :app:testDebugUnitTest --tests '*GoldenShots' -Pgoldens=record`. After changing a string,
run `python3 tools/gen_en_us.py`, which writes the American spellings. [`DESIGN.md`](DESIGN.md)
holds the rules every screen follows.

<details>
<summary><b>Store art</b></summary>

<br>

```bash
./gradlew :app:testDebugUnitTest --tests 'com.wasimaster.wmchroma.PlayShots'
```

```bash
python3 play/slides.py
```

The first renders the app's screens to `app/build/play-shots/`; the second frames them, and needs Pillow. Google Play takes at most eight phone screenshots and F-Droid takes any number, so each store gets its own set: eight phone and six tablet slides for Play, sixteen and eight for F-Droid. The script also writes the feature graphics, the store icons, and the banner, social preview and shots in `.github/media/`.

`bundle exec fastlane android listing` uploads Play's text and images. F-Droid reads its tree straight from the repository.

</details>

<details>
<summary><b>Project layout</b></summary>

<br>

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
| `shared/` | The desktop and web apps' screens, copied from `app/` by `shared/tools/port_ui.py` |
| `desktop/` | The desktop app: window, menus, file dialogs, screen capture and installers |
| `web/` | The web app: the page, sql.js storage, the service worker and the script that assembles the site |
| `site/` | wmchroma.pages.dev: the homepage, the shared-palette page and the privacy page |
| `vendor/wm-suite/` | The suite's shared theme, settings screens and icons (git submodule) |
| `tools/` | Generators for the launcher icon, the colour-name tables, the widget previews and the American spellings, and the font subsetter |
| `play/` | `slides.py`, which draws the store art |
| `fastlane/` | Store listings: `metadata/` is F-Droid's, `play/metadata/` is Google Play's |
| `packaging/fdroid/` | The F-Droid build recipe |

</details>

## Contributing

Bug reports and feature requests go to [GitHub issues](https://github.com/wasi-master/wm-chroma/issues).
Commits follow Conventional Commits, `type(scope): summary`. Run `./gradlew unitTests` and
`./gradlew :app:lintRelease` before you open a pull request; CI runs both. Open an issue first for
anything larger than a fix so we can agree on its shape.

## Security

Report a vulnerability privately through [GitHub's private reporting](https://github.com/wasi-master/wm-chroma/security/advisories/new),
not a public issue. [SECURITY.md](SECURITY.md) has the response times and the parts of the app most
worth a look.

## Credits

- [meodai/color-names](https://github.com/meodai/color-names) (MIT) for colour names.
- The [xkcd colour survey](https://xkcd.com/color/rgb/) (CC0) for everyday colour names.
- [spectral.js](https://github.com/rvanwijnen/spectral.js) (MIT) for paint mixing.
- [ColorBrewer](https://colorbrewer2.org/) (Apache 2.0) for chart schemes: this product includes color specifications and designs developed by Cynthia Brewer (http://colorbrewer.org/).
- material-color-utilities (Apache 2.0) for Material colour.
- ZXing (Apache 2.0) for reading QR codes.
- Material Symbols (Apache 2.0) for icons, and Simple Icons (CC0) for the export formats' marks.
- Inter and Manrope (SIL Open Font License) for the phone app's text.
- [sql.js](https://github.com/sql-js/sql.js) (MIT) for the web app's database.

## License

MIT. See [LICENSE](LICENSE).
