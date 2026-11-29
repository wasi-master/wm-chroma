#!/bin/sh
# Puts together what wmchroma.pages.dev serves, in web/build/site: the homepage and the pages the
# Android app links to (/p, /privacy and /.well-known/assetlinks.json), all from site/ as they
# are, and the web app at /app/.
# Build the app first: ./gradlew :web:wasmJsBrowserDistribution
set -eu
cd "$(dirname "$0")/.."
app="${1:-web/build/dist/wasmJs/productionExecutable}"
out=web/build/site

[ -f "$app/index.html" ] || { echo "No web app in $app. Build it first." >&2; exit 1; }
rm -rf "$out"
mkdir -p "$out/app"
cp -R site/. "$out/"
cp -R "$app/." "$out/app/"
cat site/_headers web/pages/_headers > "$out/_headers"
cp web/pages/sw.js "$out/"
find "$out" -name .DS_Store -delete

for f in index.html icon.svg p.html privacy/index.html .well-known/assetlinks.json _headers sw.js \
    app/index.html app/wmshell.js app/wmchroma.js app/sw.js app/sql-wasm.js app/sql-wasm.wasm \
    app/assets/colornames.bin app/assets/xkcdnames.txt app/assets/symbols.ttf; do
    [ -f "$out/$f" ] || { echo "Missing from the site: $f" >&2; exit 1; }
done
# Pages refuses a file over 25 MiB.
big=$(find "$out" -type f -size +26214400c)
[ -z "$big" ] || { echo "Over 25 MiB: $big" >&2; exit 1; }
echo "Site ready in $out"
