#!/bin/sh
# Puts together what wmchroma.pages.dev serves, in web/build/site: the web app at /, beside the
# pages the Android app links to (/p, /privacy and /.well-known/assetlinks.json, from site/).
# Build the app first: ./gradlew :web:wasmJsBrowserDistribution
set -eu
cd "$(dirname "$0")/.."
app="${1:-web/build/dist/wasmJs/productionExecutable}"
out=web/build/site

[ -f "$app/index.html" ] || { echo "No web app in $app. Build it first." >&2; exit 1; }
rm -rf "$out"
mkdir -p "$out"
cp -R "$app/." "$out/"
cp -R site/p.html site/privacy site/.well-known "$out/"
cp web/pages/_headers web/pages/404.html "$out/"

for f in index.html wmshell.js wmchroma.js sw.js sql-wasm.js sql-wasm.wasm assets/colornames.bin assets/xkcdnames.txt assets/symbols.ttf p.html privacy/index.html .well-known/assetlinks.json _headers 404.html; do
    [ -f "$out/$f" ] || { echo "Missing from the site: $f" >&2; exit 1; }
done
# Pages refuses a file over 25 MiB.
big=$(find "$out" -type f -size +26214400c)
[ -z "$big" ] || { echo "Over 25 MiB: $big" >&2; exit 1; }
echo "Site ready in $out"
