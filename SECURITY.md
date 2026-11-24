# Security

Please report a vulnerability privately, through [GitHub's private reporting](https://github.com/wasi-master/wm-chroma/security/advisories/new). Do not open a public issue. You will get an answer within a week, and fixes aim to ship within 90 days, after which the report may be published.

## What there is to protect

WM Chroma asks for no internet permission, so nothing it holds can leave the phone except through a share sheet, a file you save or a backup you write. What it holds is colours, palettes, history and settings.

The parts worth a look are where the app reaches past its own data:

- **Files it reads.** Palette files (ASE, ACO, GPL, Procreate, design tokens, CSS), backups and `wmchroma:` codes come from outside. Every reader is fuzzed with truncated and corrupted input, and a restore adds to the library, never replaces it.
- **The screen.** The screen picker and the live loupe capture the screen only while the system notification is showing, and a picture taken for picking is kept in memory, not on disk.
- **Shizuku and root.** Nothing on the System page runs until you allow WM Chroma in Shizuku or turn on root there. Its commands are a fixed list (`screencap`, `appops` for screen sharing, and the settings behind phone colours and the colour-vision filter), and the root switch is never read from a settings file.
- **Write secure settings.** Declared, and granted only from the System page. It is used for the phone-colours and colour-vision settings, and revoking it from the same page takes it back.
