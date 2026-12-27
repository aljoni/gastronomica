#!/bin/bash
# Create the versioned Lab archive for local qualification. No publication operations.
# Invoke after building with the verified Apple Silicon Temurin JDK noted below.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
top=$(cd "$here/../.." && pwd)
app="$top/labs/macos/build/Gastronomica Lab.app"
name=Gastronomica-Lab-0.8.0-macos-arm64
zip="${1:?Supply a new .zip path}"
test ! -e "$zip"
staging=$(mktemp -d "${TMPDIR:-/tmp}/lab-wok.XXXXXXXX")
trap 'rm -rf -- "$staging"' EXIT
dest="$staging/$name"
copy="$dest/Gastronomica Lab 0.8.0.app"
mkdir "$dest"
ditto --norsrc --noextattr "$app" "$copy"
codesign --verify --deep --strict "$copy"
test "$(plutil -extract CFBundleIdentifier raw "$copy/Contents/Info.plist")" = org.gastronomica.lab
test "$(plutil -extract CFBundleShortVersionString raw "$copy/Contents/Info.plist")" = 0.8.0
res="$copy/Contents/Resources"
test -s "$res/wok.jar"
test -s "$res/lasagne.jar"
test -s "$res/engine.jar"
(cd "$res" && shasum -a 256 -c <<'PINS'
228d83e6546a74bcfe06cbf545d223d609acf106a1892d384dd28b7e1ff6db1e  gastronomica-0.10.0.jar
321a4009af0d061fec9542ed75da847b6a57b3818ece7e7b76fe9efd2aae6fe6  cli-0.10.0.jar
PINS
)
test -f "$res/runtime/legal/java.desktop/LICENSE"
"$res/runtime/bin/java" -version > "$staging/runtime.log" 2>&1
grep -F 'Temurin-21.0.13.1+2' "$staging/runtime.log" >/dev/null
"$res/runtime/bin/java" --list-modules > "$dest/JAVA-MODULES.txt"
"$res/runtime/bin/java" -cp "$res/cli-0.10.0.jar:$res/gastronomica-0.10.0.jar" \
    org.gastronomica.cli.Main --layers list > "$staging/settings"
grep -q '^gapMm=' "$staging/settings"
otool -L "$copy/Contents/MacOS/Lab" "$res"/runtime/bin/* "$res"/runtime/lib/{jspawnhelper,*.dylib,server/*.dylib} > "$staging/dependencies.txt"
if grep -E '^[[:space:]]+/(opt|Users|usr/local)/' "$staging/dependencies.txt"; then
    echo "Runtime depends on external libraries. Aborting." >&2
    exit 1
fi
cp "$top/LICENSE" "$top/NOTICE" "$top/THIRD_PARTY.md" "$dest/"
mkdir "$dest/examples"
cp "$top"/labs/macos/examples/*.json "$dest/examples/"
cp "$here/Runtime.txt" "$dest/"
cp "$top/labs/macos/build.sh" "$dest/build-recipe.sh"
cp "$here/README.md" "$dest/Wok-guide.md"
cp "$top/labs/lasagne/README.md" "$dest/Lasagne-guide.md"
cat > "$dest/INSTALL.txt" <<'GUIDE'
Gastronomica Lab 0.8.0
Apple Silicon and macOS 14+ with Metal. Includes Core and CLI 0.10.0 and Java 21.
Ad hoc signed, no Developer ID or notarisation. Respect Gatekeeper prompts.
Verify the archive checksum. Extract into a fresh folder with Finder.

Open Gastronomica Lab 0.8.0.app in this folder. Choose
Experiment → The Art of Lasagne (research)… to open the layered food panel.
Choose New run and retain the CLI defaults for the reference study. Use Open
to select a complete recording folder extracted from the separate evidence
archive. Choose Verify replay to recompute and compare the files. The panel
shows calculated histories and scientific maps. It does not play a film.
Wait for the computation to finish before closing the panel or quitting Lab.

Choose
Experiment → Live wok (research)… to open a separate scientific window.
Pan and oven sessions keep their own clocks. Pause them if desired.

Select Add oil, Insert sample, Contact, and Toss. Press Space to play or pause.
Try ¼× and Elevation. While paused, press . to advance a single 1/60 s step.
Verify replay repeats the inputs in memory and checks the terminal observation.
The new window uses diagnostic projections. Film rendering and sound are offline.

In the main Lab, choose Experiment → Replay & verify and select a JSON in
examples. Space runs or pauses, period steps, T turns, C sections, I inspects
and R transfers. Experiment → Film studies (offline) opens an earlier study
in the browser. For the exact wok film schedule use wok/README.md in source.

Lasagne-guide.md and Wok-guide.md contain the controls and limits. Their
development paths refer to the source tree. The build recipe is supplied for reference. The runtime,
application and studies work without Internet access or an installed JDK.
To uninstall, close Lab and remove the extracted folder. Keep your recording
folders separately. Removing the app leaves those recordings intact.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance
from ChatGPT and OpenAI Codex. Original code under Apache 2.0. See Runtime.txt.
This experimental model cannot assess food safety or suitability for consumption.
GUIDE
ditto -c -k --norsrc --noextattr --keepParent "$dest" "$zip"
shasum -a 256 "$zip"
