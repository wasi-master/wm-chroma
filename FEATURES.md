# WM Chroma features

Status words: **planned**, **built** (in the code, with its tests passing and, for screens, a still checked by eye), **verified** (seen working on a phone), **deferred** (left out of this release, with the reason).

Everything below marked built compiles in the release build with R8, passes `./gradlew unitTests`, and, where it has a screen, was checked in a Roborazzi still. Rows marked verified were also seen working on an OPPO CPH2481 (Android 15, 1080 by 2400, 60 and 90 Hz) over wireless adb on 24 November 2026. That phone's display offers only the sRGB colour mode. A Redmi Note 13 Pro+ (HyperOS 2, Android 15, 120 Hz, Display P3 colour mode) was used the same day for the rows that note it.

## Foundation

| Feature | Status | Notes |
|---|---|---|
| Gradle build, wm-suite at f6d3e1d, one build plus `fast` | built | Permissions: vibrate, camera (asked when the camera opens), notifications and a media-projection foreground service (screen picker); WRITE_SECURE_SETTINGS is declared but only ever granted from the System page. No INTERNET; ACCESS_NETWORK_STATE from CameraX's video module is removed in the manifest |
| Settings registry, generated pages, search, reset, settings file | built | Copied from WM Calendar |
| Theme that wears the active colour; graphite, wallpaper and accent looks | built | Scheme rebuilt on commit, glides on the `slow` spring. Wallpaper look uses the system's dynamic colour on Android 12 and later, the wallpaper's main colour below that |
| Motion levels and speed, vibration with detent and fence kinds | built | |
| Four tabs, configurable order and start tab | verified | All four open on the phone |
| Session and place kept when Android kills the process | verified | Killed in the background on Harmonies; came back on the same screen, rule and colour |
| Launcher icon, app shortcuts (screen, camera, generator) | built | `tools/gen_icon.py` |
| Wide-gamut window (Auto or Off) and a colour-pipeline diagnostics page | built | On the Redmi the Pick plane draws the P3 region beyond the dashed sRGB edge. The diagnostics page itself is not yet checked |

## Colour engine (`engine/`)

| Feature | Status | Notes |
|---|---|---|
| sRGB, linear sRGB, Display P3, Rec. 2020, HSL, HSV, HWB, XYZ D65/D50, Lab, LCH, OKLab, OKLCH, HCT | built | Round trips at 1e-9, CSS Color 4 reference values, colormath as an oracle |
| CSS Color 4 gamut mapping, gamut edge | built | |
| Material 3 schemes and tonal palettes | built | material-color-utilities 6.0.0, golden master |
| Parsing (hex, CSS functions, names, Android and Compose literals) and 16 output formats plus templates | built | `parse(format(c))` for every format, parser fuzzed |
| ΔE 76, 2000 (Sharma pairs), OK; plain reading of a difference | built | |
| WCAG 2 and APCA contrast, lightness-only fix | built | WCAG ratios round down, so 4.49 never passes |
| Colour-vision simulation (Machado), confusable pairs | built | |
| Harmonies, Tailwind-style scales, tints/shades/tones, scales by contrast, generator with locks, daily palette | built | |
| Image palette (k-means in OKLab) with pins placed inside each colour | built | Pins sit at the point deepest inside their region |
| Camera maths: linear-light window mean, rolling steadiness, white-card gains | built | |
| Paint-like mixing (per-band Kubelka-Munk), gradient sampling in any space and hue path | built | Paint model is labelled approximate |
| Colour names (32,004 from meodai/color-names) and CSS names | built | |

## Library and data

| Feature | Status | Notes |
|---|---|---|
| Store: palettes, tray, swatches, tags, history, gradients, reference libraries, session | built | Framework SQLite; tests on sqlite-jdbc |
| Undo for deletes, reorders, contrast fixes | built | Snackbar with Undo, time from settings |
| Library: palettes, tags, search, pin, sort, reorder, duplicate | built | |
| History by day and source | built | Swipe right to add to the tray, left to remove |
| Tray on every screen; drag swatches between tray, editor, palettes and tools | built | Long-press then move; drop targets in compare, mixer, gradient stops |
| Tray: hold a colour for a menu (edit in Pick, details, copy, move left or right, remove); carry it along the tray to reorder it, or onto the Remove zone that covers the bottom bar while it is carried | built | Not tried on a phone. Reorders and removals can be undone |
| Colour detail sheet: every format, names, reference matches, contrast, scale, harmonies, similar | built | Slides in; the shared-element flight from the swatch is deferred |
| Folders | deferred | Tags cover grouping for now |
| Full-text search table | deferred | Search uses SQL LIKE over names, notes and hex, fast enough at 10,000 swatches |

## Screens

| Feature | Status | Notes |
|---|---|---|
| Pick: split swatch for colours outside sRGB, the right half showing what hex and rgb() will give | built | |
| Pick: hue detents at harmony partners of the colour before the drag and at hues already in the tray; the thumb stops as it crosses one and lets go 3° past, so every hue either side is reachable; none while the finger is held off the track for fine movement | built | Joins the even steps from settings; hues within 2° count once |
| Pick: OKLCH, HSV, HSL and LCH planes with gamut edge, detents, sliders, entry, paste chip, undo/redo | verified | Dragging the plane and hue slider in the release build: 3.7% janky frames, none missing vsync. The screen is a lazy list so rows below the fold are not laid out during a drag |
| Pick: eight ways to pick, chosen from chips above the area: Wheel (the default), Square (HSV), Spectrum, Grid, RGB, HSL, OKLCH and CIE LCH. The sliders below follow the chosen one; other slider sets are opt-in in settings | verified | On the OPPO: Square, Wheel, Spectrum, Grid and OKLCH each drawn and picked from. The Grid rings the cell matching the colour |
| Pick: the plane holds still as a drag crosses the sRGB edge | built | The out-of-sRGB note shows on tapping the gamut tag instead of under it, so the header keeps its height. A test compares the plane's position for colours on both sides of the edge |
| Pick: a swatch of the colour being made floats above the finger on the plane, wheel and sliders | verified | On the OPPO, on the wheel and spectrum during a held drag |
| Pick: old and new colour side by side in the big swatch; tapping the old side goes back to it. On a new pick the old strip slides out left, the last colour shrinks into its place and the new one slides in, in 200 ms | built | The side-by-side swatch seen on the OPPO; the hand-over animation not tried on a phone |
| Pick: fine slider drag; moving the finger up or down away from the track slows the thumb to a half, a quarter and a tenth, with a tick at each step | built | Fixed sliders that would not move: the drag was read after it was consumed, which gives zero. Not tried on a phone since |
| Pick: a row of recent colours under the sliders; tap a slider's number to type a value | built | The lighter-and-darker and vividness strips are gone: the sliders do the same |
| Pick: opacity slider hidden unless turned on in settings or the colour is already see-through | built | |
| Pick: one Aa chip beside the gamut tag with a contrast ratio; tapping it steps through the colour on white, on black, white text on the colour and black text on it, sliding to the next (or the old cards, or off, in settings) | built | A ratio under 4.5 is struck through |
| Shorter bars: tabs' top bars at 52dp, the bottom bar as Material's short bar at 64dp, the tray at 48dp; or a menu button and drawer instead of the bottom bar, in settings | built | Not tried on a phone |
| Chip rows fade at an edge while there is more to scroll that way | built | |
| Code in the Lab and export highlighted, each colour value shown on its own colour, in a box that scrolls instead of cutting off | built | |
| Every menu item has an icon; long menus open their groups in place (the palette menu's Arrange, the Lab's Try in) | built | |
| A bar at the bottom of every tab while the colour-vision preview covers the app, with Turn off | built | |
| Pick: in wide colour, plane and slider tracks drawn as half-float images; diagnostics shows an 8-bit and a half-float ramp side by side | built | Meant for 10-bit and deeper panels such as the Redmi's. Not yet compared on it |
| Capture tab | built | |
| Photo palette: photo picker (no permission), pins on main colours, drag with loupe, save with the photo | built | A slider sets how many colours to find, 3 to 8, and finds them again on release |
| Wallpaper colours: the wallpaper's own colours and, from Android 12, the system palettes made from it, saved as a palette in one tap | verified | On the Redmi: 15 colours, the wallpaper's three and twelve system tones, saved and opened in one tap |
| Colour-vision preview on the camera's live picture | verified | Shader on linear light from Android 13; a matrix on encoded values below that. On the Redmi a purple logo showed blue under the green-weak preview |
| Camera meter: averaged reading, steadiness ring, exposure and white-balance hold, white card, torch, freeze to pins | verified | Reading, name, steadiness ring, exposure hold (reports Held) and freeze with Find palette seen on the phone. White card and torch not tried |
| Live loupe: a magnifier over any app that reads the screen as it moves, Keep and Close on it, fine movement after holding still | verified | On the Redmi, over the home screen: follows a drag at 120 Hz with 1.5% janky frames and no missed vsyncs; its reading matched the real pixel under the crosshair exactly; turns over near the top; Close removes the window and ends the screen share. Keep and fine movement not tried |
| Before Android asks for notifications, screen sharing or drawing over other apps, the app says why in its own words; the camera and QR screens explain and wait for a tap instead of asking on entry | built | Each explanation shows once |
| Screen picker: Android 17 eyedropper from the tile; MediaProjection snapshot below 17; wait-and-notify mode from inside the app | built | Needs the phone: consent flow and protected-content check |
| Lab: works on the app's colours: the base is Pick's colour, the set is the tray or a palette chosen from the set's name. Wallpaper, recent captures, recent colours, today's palette and what the generator, harmonies and gradients hand over are looked at without touching the tray | built | When the tray holds fewer than two colours the set is the base's harmony. Edits to the set are edits to the tray or palette, with undo. Not tried on a phone |
| Lab: one colour chooser everywhere, with the same picker as Pick (wheel, square, spectrum, grid and slider sets), saved colours (Pick, the Lab, the tray, history, palettes) and captures (wallpaper, recent captures, or the camera, a photo or the screen, which send their colour back to the tool) | built | Not tried on a phone, so the send-back from the camera, photo and screen picker is untested on a device |
| Lab tab: the Lab's colours, today's palette, and the tools as cards in four groups, two columns on phones and more on wider screens; a tool's title flies from its card into its top bar. A tool's bar drops the base colour's hex, keeping the swatch, when the title needs the room; the chip moves from the Lab's bar into the tool's | built | |
| Screens open from the right and go back out to the right, the screen under them easing the other way, so a back gesture plays the opening in reverse | built | |
| Lab: a guide for each tool (what it is for, how to read its picture, the steps), shown once on first open and again from the ? in its bar; on first launch a guided tour that dims the screen around one control at a time (picker chips, picking area, swatch, Aa chip, tray, Capture, Lab) with a note on each, and back and forward buttons either side of the count; each Lab tool has its own tour on first open, pointing out three to eight of its controls, then its base colour or colour set and the ? | built | Both can be turned off in settings under Help. A tap anywhere moves the tour on; controls not on screen are passed by; leaving a screen mid-tour brings it back next time |
| Lab: generator, harmonies, scales, contrast grid, colour vision, compare | built | Harmonies seen on the phone before this rework. A shake now buzzes. The generator starts on one hue (monochromatic), listed right after Any; pulling the palette down rolls a new one, like refreshing a page. Its rule is a row that opens a list of rules, each described with a sample palette; changing variety rolls a new palette; Add all to tray adds at the end, at the start or instead of the tray. Try opens the palette in the theme (as primary, secondary and tertiary), contrast, vision or mesh tools; the mesh starts from the palette. Harmony and scale modes are tabs; the harmony wheel shows the whole wheel, dimmed, rings the base and is explained under it. A set a tool's Try hands over lasts for the tools opened from there; a tool opened from the Lab's list works on the tray |
| Lab: CSS gradients: linear, radial (shape and size keywords, centre) and conic (start angle, centre), repeating versions, stops with positions and midpoint hints, mixed in sRGB by default as browsers do, or in OKLab, OKLCH and six other CSS spaces with hue paths; preview drawn by CSS's own geometry; samples on a button, a card and text; CSS, Tailwind, Compose, SVG and PNG | built | Geometry, hints, repeating and the CSS text are unit-tested. Older saved gradients open as they were |
| Lab: mixer, simplified: paints in whole parts with − and +, one large result as paint or as light, and Match, which finds the parts for a chosen colour | built | |
| Lab: mixer recipe, the amounts of the chosen paints that come closest to a colour | verified | Every whole-part combination is tried, up to 10 parts each for four paints |
| Lab: mesh gradient, 3 by 3 or 4 by 4 points to drag and recolour, PNG out; hold a point to pick any colour for it; Shuffle never leaves a colour on its own point | verified | Catmull-Rom through the points, colours in OKLab, drawn as a fine triangle mesh. Dragging on the Redmi at 120 Hz: 5.8% janky frames, one missed vsync. PNG export not yet tried |
| Lab: Material 3 theme (9 variants, 4 contrast levels, Compose, XML, Flutter, JSON); seed and style chips show their colours. Seeded from the base, the wallpaper, or the Lab's set, which gives the primary, secondary and tertiary palettes their own hues | built | From the set: the most colourful colour leads, then the hues farthest from it, weighted by colourfulness |
| Lab: playground (two sample screens, failing text marked in place, light and dark), on the Lab's colours, with a list of which colour plays which part | built | A set of fewer than six colours also offers a pale tint and a deep shade of each, so parts are not left to black. Parts are first given by a search over background, text and primary that favours readable text, a quiet background for the mode and a colourful primary that stands off it |
| Lab: games, hue order and guess the hex, three levels each, best score kept | verified |
| Lab: seven more games: odd one out, guess the RGB, from memory, name it, which is lighter, opposites and guess the mix; the hub is a two-column grid | built | Not tried on a phone. Guess the RGB shows each channel's bar after the answer, with a ring at your value and a dot at the right one | Wrong answers in guess the hex sit about 20, 10 or 5 ΔE 2000 from the right one |
| Import: ASE, ACO, GPL, Procreate, design tokens, CSS and text, share codes; as palettes or as a reference library | built | Readers fuzzed with truncated and corrupted files |
| Export: CSS, CSS OKLCH, SCSS, Tailwind 3 and 4, Compose, Android XML, SwiftUI, Flutter, tokens, SVG, hex list; ASE, ACO, GPL, Procreate; PNG and PDF sheets | built | Colour values are picked out in the code preview. Wide-gamut colours keep their gamut where the target can say it |
| Share: `wmchroma:` code and QR; QR scanner | built | Scanner needs the phone |
| `wmchroma:` links open the app from any QR reader or message, into import, where the palette is shown before it is saved | verified | On the Redmi: a link with three hex colours and one OKLCH token opened in import with its name and all four colours |
| Share one colour as an image card with its name, hex, rgb() and oklch() | built | |
| Backup and restore of the whole library and settings | built | Restore adds, never replaces |
| Copied CSS is comma-separated by default, rgb(255, 0, 0), with the modern space-separated form a setting away | built | |
| A secret behind the version number in settings | built | |

## System entry points

| Feature | Status | Notes |
|---|---|---|
| Quick Settings tiles: pick from screen, camera colour, copy colour | built | Adding a tile needs the system's consent dialog, left to the phone's owner |
| Widgets: today's palette (tap a colour to copy it), last colour (with copy), palette | built | Plain RemoteViews, redrawn when the library or the editor changes. No Glance, so no WorkManager and none of its permissions. Placing one needs the launcher, left to the phone's owner |
| Text selection "Open in WM Chroma", share targets for text, pictures and palette files | verified | Text action checked by sending the selection intent from adb: the colour opens in the editor from any tab. Share targets not tried |
| WM Keyboard link: `com.wasimaster.wmchroma.keyboard` answers the real keyboard (package and signing certificate) with a typed colour named and in the shown formats, the palettes, tray and recent colours, and a screen pick opened from the keyboard with a token. Work with WM Keyboard under Settings › System turns it off | built | The wire is `bridge/ChromaWire.kt`, kept equal to WM Keyboard's copy by one golden test in each repo. A pick from the eyedropper finishes straight back to the app being typed in; a snapshot pick offers its pins to the keyboard and steps back after one is sent |

## System (Shizuku and root)

Nothing here runs until the person allows WM Chroma in Shizuku (or Sui) or turns on Use root on the Settings › System page. Commands run in a Shizuku user service started from the APK as the shell user, or through `su`. Verified on the OPPO (Android 15) in the release build on 25 November 2026, with Shizuku allowed: the user service runs as `com.wasimaster.wmchroma:shell` under uid 2000.

| Feature | Status | Notes |
|---|---|---|
| System settings page: Shizuku state with Allow, Open or Get it; Use root (never taken from a settings file); Check access, which runs `id` | verified | Allow brought up Shizuku's prompt; Check access answered "commands run as the shell user". Root not tried: the phone has none |
| Screen pictures through `screencap`: no consent dialog and no recording chip, from the tile and from inside the app (a notification takes the picture, or a countdown without notifications). Falls back to MediaProjection if the shell fails | verified | The tile's path opened the snapshot in about 1.6 s with no dialog, and the media-projection app-op was not touched. From inside the app the notification was posted and the home screen shown; the notification's intent, sent by adb, opened the snapshot |
| Skip the screen-share prompt: `appops set PROJECT_MEDIA allow`, a switch that can be turned back | verified | Turned on from the switch; with the op allowed, MediaProjection's consent passes straight through |
| Phone colours: the Material theme tool's seed and style written to `theme_customization_overlay_packages`, as the wallpaper picker writes a basic colour, keeping OEM keys; Restore puts back what was there before | verified | Seed #ff567b moved the system accent (system_accent1_500) from #0076e2 to #ab616d; Restore brought back #0076e2 and the setting as it was, bar its timestamp. The change restarts the activity, so its confirmation waits at app level and the new activity shows it again: Restore from that snackbar worked, and so did the "back as they were" notice through the restore's own restart |
| Whole-phone colour-vision filter from the vision tool, through Android's daltonizer simulation (values 0 to 3); an ongoing notification turns it off; the person's own correction setting comes back | verified | Through the direct grant and through the shell: on wrote 1 and 2, the notification and the bar appeared; the bar's Turn off and the switch put back 0 and 0. The notification's own Turn off not tried. Screenshots do not show the filter, so how it looks is unchecked | SurfaceFlinger's colour matrix (call 1015) is refused to the shell on Android 15, so severity cannot reach the phone; the daltonizer always shows full strength |
| Keep working without Shizuku: WRITE_SECURE_SETTINGS granted to WM Chroma itself, so phone colours and the filter work after Shizuku stops | verified | Revoked and granted again from the switch; revoking does not end the app's process |

## Deferred

| Feature | Reason |
|---|---|
| HCT plane | HCT is offered as sliders |
| Okhsv square | The Square uses HSV, which most people know from other apps; OKLCH is there for even perceptual steps |
| Pinch to zoom on the plane | Fine slider drag gives small steps instead |
| Out-of-gamut hatching on slider tracks | The plane shows the gamut edge, and the gamut tag says when a colour is outside sRGB |
| Pantone and RAL data | Licensed; people can import their own lists as reference libraries |
| ICC-accurate CMYK | Needs printer profiles; CMYK is labelled approximate |
| https share links | Need hosting; share codes and QR work offline |
