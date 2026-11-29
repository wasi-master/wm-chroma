#!/usr/bin/env bash
# Opens the packaged desktop app on an empty data folder and keeps a picture of the screen.
#
#     ./gradlew :desktop:createDistributable && bash desktop/tools/smoke.sh
#
# Fails if the app closes by itself or makes no library. A start that fails can also leave an error
# window up, so look at desktop/build/smoke/screen.png too. On Linux without a screen, run it
# under xvfb-run. The path to the project may not hold spaces: JAVA_TOOL_OPTIONS splits at them.
set -eu
cd "$(dirname "$0")/../.."
apps="$PWD/desktop/build/compose/binaries/main/app"
out="$PWD/desktop/build/smoke"
rm -rf "$out"
mkdir -p "$out/data"
data="$out/data"
case "$(uname -s)" in
    Darwin) app="$apps/WM Chroma.app/Contents/MacOS/WM Chroma" ;;
    Linux) for app in "$apps"/*/bin/*; do break; done ;;
    *) app="$apps/WM Chroma/WM Chroma.exe"; data="$(cygpath -m "$data")" ;;
esac
[ -f "$app" ] || { echo "No app at $app. Build it first." >&2; exit 1; }

JAVA_TOOL_OPTIONS="-Dwmchroma.dataDir=$data" "$app" > "$out/log.txt" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
sleep 30

case "$(uname -s)" in
    Darwin) screencapture -x "$out/screen.png" || echo "No picture: screencapture failed" ;;
    Linux) import -window root "$out/screen.png" || echo "No picture: ImageMagick's import failed" ;;
    *) powershell -NoProfile -Command "Add-Type -AssemblyName System.Windows.Forms, System.Drawing; \$b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds; \$i = New-Object System.Drawing.Bitmap \$b.Width, \$b.Height; [System.Drawing.Graphics]::FromImage(\$i).CopyFromScreen(\$b.Location, [System.Drawing.Point]::Empty, \$b.Size); \$i.Save('$(cygpath -m "$out")/screen.png')" || echo "No picture: PowerShell failed" ;;
esac

echo "== what the app printed"
cat "$out/log.txt"
echo "== its data folder"
ls -l "$out/data"
kill -0 "$pid" 2>/dev/null || { echo "The app closed by itself" >&2; exit 1; }
[ -s "$out/data/chroma.db" ] || { echo "The app made no library" >&2; exit 1; }
echo "The app is running and has made its library"
