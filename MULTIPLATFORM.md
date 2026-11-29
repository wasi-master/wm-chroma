# WM Chroma off the phone

Besides Android, WM Chroma runs as a desktop app (macOS, Windows, Linux) and as a web app at wmchroma.pages.dev/app/. Both use the phone's colour maths, file formats, database code and screens.

| App | Built with | Where the palettes are kept |
|---|---|---|
| Android | Jetpack Compose (`:app`) | The phone's SQLite |
| Desktop | Compose Multiplatform on the JVM (`:desktop`, screens in `:shared`) | An SQLite file in the app's data folder |
| Web | Compose Multiplatform on Kotlin/Wasm (`:web`, screens in `:shared`) | sql.js (SQLite in WebAssembly), saved to the browser's storage |

## Modules

| Path | What it holds | Targets |
|---|---|---|
| `engine/`, `formats/`, `data/` | Colour maths, palette files and the store | jvm, wasmJs |
| `shared/` | The screens, and `Platform`, the interface each app implements | jvm ("desktop"), wasmJs |
| `desktop/` | The window, menus, file dialogs, screen capture, data files and packaging | jvm |
| `web/` | The page, sql.js storage, the service worker, and the script that assembles the site | wasmJs |

The Android modules use the JVM build of the core. In the core modules, common code stays in `src/main/kotlin` and the tests in `src/test/kotlin`. Code for one target is in `src/jvmMain` or `src/wasmJsMain`. The JVM keeps Java's own formatting, zip and threads, and the browser has portable versions that the tests compare with Java's.

## Copied screens

The phone's screens are the source. Two scripts copy them, and CI fails when a copy is out of date:

```bash
python3 shared/tools/port_ui.py
```

```bash
python3 shared/tools/gen_strings.py
```

- `port_ui.py` writes `shared/src/ported`. It replaces each Android call, either with an edit listed for that file or with a stand-in from `shared/src/commonMain` (`compat/` holds most of them). Every edit must match the phone's source the number of times it says, so a change there stops the script until the edit is updated. The script also stops if a known Android or JVM-only call is left in a copy.
- `gen_strings.py` writes the phone's strings as Kotlin, in British and American spelling. Strings that mention the phone, its camera or its sensors are reworded in `OFF_PHONE`, near the top of the script.

Never edit the copies. Change the phone's file, the script or the stand-in, then run both scripts.

`desktop/src/test` has a test that opens the desktop app's screens over a real database, in a wide window and a narrow one, and saves a picture of each in `desktop/build/screens`. It skips the photo screen, which opens a file dialog. Run it after changing a screen: some mistakes, such as an array Skia refuses, show up only when the screen is drawn.

`desktop/tools/smoke.sh` opens the packaged desktop app on an empty data folder and saves a picture of the screen. Starting CI by hand builds the installers and runs this script on macOS, Windows and Linux. The script opens the app itself, not the installers.

## Building

The desktop and web modules are part of the build by default. `-Pwm.kmp.targets=jvm` leaves them out, so Node.js and npm are not downloaded. The F-Droid recipe sets it.

```bash
./gradlew :desktop:run
```

```bash
./gradlew :desktop:packageDistributionForCurrentOS
```

```bash
./gradlew :web:wasmJsBrowserDistribution
```

```bash
sh web/assemble-site.sh
```

The last command needs the web build. It makes `web/build/site`, the folder to deploy to the Cloudflare Pages project `wmchroma`. The homepage, share page (`/p`), privacy page and `.well-known/assetlinks.json` are copied from `site/` unchanged, and the web app goes in `/app/`. It stops if a required file is missing or a file is over Pages' 25 MiB limit. `web/pages/sw.js` goes at the root. It removes the service worker left from the few minutes when the app was at `/`.

`desktop/tools/make_icons.py` makes the desktop icons from the phone's store icon and needs Pillow.

## Desktop data

| System | Folder |
|---|---|
| macOS | `~/Library/Application Support/WM Chroma/` |
| Linux | `$XDG_DATA_HOME/wm-chroma/` (`~/.local/share/wm-chroma/`) |
| Windows | `%APPDATA%\WM Chroma\` |

- `chroma.db`: the palettes, tray and history.
- `settings.json`: the settings, as text under the phone's key names. If the file can't be read, the app renames it and starts with the default settings.
- `desktop.json`: the window's size and place.
- `printer.icc`: the printer profile, if one was chosen.

For a development run on separate data, start the app's JVM with `-Dwmchroma.dataDir=/some/folder`.

## Web data

- The database is kept in the browser's private file system, or in IndexedDB where the browser can't write files there. It is saved at most 3 seconds after a change, and again when the page is hidden. Settings are in `localStorage`.
- The app runs in one tab at a time, and a second tab offers to take over. Browsers without Web Locks run it in every tab.
- Clearing the site's data deletes the palettes. Back up library, on the Import screen, saves them to a file.
- A service worker keeps the app's files for offline use. It only handles files in `/app/`, so the homepage, `/p`, `/privacy` and `/.well-known` never go through it. A missing file gets the homepage with status 200, so the worker keeps an HTML response only for the app's own page.
- `site/_headers` sets a strict content security policy for the whole site. `web/pages/_headers` is added after it, with a looser policy for the app and another for its service worker. Cloudflare Pages joins the values when several rules set the same header, so the narrower rules remove the header before setting it again. Keep them below `/*`.
- For a character its built-in font lacks, Compose tries to download a font from Google Fonts. The content security policy blocks that, so the character shows as a box. `web/tools/make_symbols.py` draws `symbols.ttf`, a small font with the symbols the app's own text uses, and the app loads it before its first screen. If you add a symbol to the app's text, add it there too. Emoji, and scripts such as Chinese, still show as boxes in palette names.
- The web build turns on Kotlin's array range checks. Without them, reading past the end of an array stops the app and can't be caught, so a damaged file could crash the app instead of being rejected.

## What only the phone has

- The live camera, and scanning QR codes
- Vibration, and shaking to generate a palette
- Reading or setting the system's wallpaper and colours
- The colour-vision filter over the whole system
- Widgets, tiles, the live loupe and the System settings page
- Wide-colour output: the desktop and web apps draw in sRGB, though they still work out and export Display P3 values

Wallpapers are made at a phone's shape and saved as pictures. Colour planes are drawn on the processor instead of the graphics chip, and text uses the default font instead of Inter and Manrope.

Pick from screen works differently in each app:

- **Desktop:** the app hides its window, then takes a picture of the screen the window was on. macOS asks for permission to record the screen. It isn't offered on Wayland, and the colours are the ones the system reports after the display's colour profile, so on a wide-colour screen they may differ from the original.
- **Web:** it uses the browser's own colour picker, so it's offered only in browsers with the EyeDropper API.
