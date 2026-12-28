#!/bin/bash
# Build a standalone Apple Silicon release from an existing Studio compilation.
set -euo pipefail
[[ "$(uname -sm)" == 'Darwin arm64' ]]
if [[ $# -ne 4 || "$4" != /* || -e "$4" || -L "$4" ]]; then
  echo 'Usage: bash package.sh PROJECT_ROOT COMPILED_DIRECTORY TEMURIN_ARCHIVE NEW_ABSOLUTE_OUTPUT' >&2
  exit 2
fi
src=$(cd "$1" && pwd -P)
compiled=$(cd "$2" && pwd -P)
here=$(cd "$(dirname "$0")" && pwd -P)
archive=$3
o=$4
name='Gastronomica Studio Incorporation Preview'
folder='Gastronomica Studio 0.1.7'
zip="$o/Gastronomica-Studio-0.1.7-macos-arm64.zip"
umask 022
test -f "$archive"
test "$(shasum -a 256 < "$archive" | awk '{print $1}')" = 48067f2b7c958ed104a9d8a5749be7d25220b0a356b4d2d1bcfaab3e16ad0b14
mkdir "$o" "$o/jdk" "$o/input" "$o/img" "$o/assembled" "$o/$folder" "$o/$folder/Examples"
tar -xzf "$archive" -C "$o/jdk"
jdk="$o/jdk/jdk-21.0.13.1+2/Contents/Home"
"$jdk/bin/java" -version
for f in core.jar studio.jar libGastronomicaMetal.dylib; do
  cp "$compiled/input/$f" "$o/input/$f"
done
# Package only the explicit inputs, never the compilation's records or classes.
if ! "$jdk/bin/jpackage" --type app-image --name "$name" --dest "$o/img" --temp "$o/work" \
    --input "$o/input" --main-jar studio.jar --main-class org.gastronomica.studio.Studio \
    --vendor Gastronomica --icon "$compiled/Studio.icns" --app-version 8 \
    --add-modules java.base,java.desktop,java.logging,jdk.crypto.ec,jdk.unsupported \
    --mac-package-identifier org.gastronomica.studio.incorporation --java-options '-Xmx512m' \
    > "$o/jpackage.log" 2>&1; then
  # A managed directory can apply FinderInfo to a newly named .app before the
  # final ad hoc signature. Recover only this specific packaging failure.
  cat "$o/jpackage.log" >&2
  grep -Fq "Command [/usr/bin/codesign, -s, -, -vvvv, --force, $o/img/$name.app] exited with 1 code" "$o/jpackage.log"
  xattr -p com.apple.FinderInfo "$o/img/$name.app" >/dev/null
fi
# Use a fresh enclosing directory for signing. Keep all module licence links.
app="$o/assembled"
ditto "$o/img/$name.app/Contents" "$app/Contents"
plist="$app/Contents/Info.plist"
/usr/libexec/PlistBuddy -c 'Set :CFBundleShortVersionString 0.1.7' "$plist"
/usr/libexec/PlistBuddy -c 'Set :LSMinimumSystemVersion 13.0' "$plist"
/usr/libexec/PlistBuddy -c 'Delete :NSMicrophoneUsageDescription' "$plist"
cp "$src"/{LICENSE,NOTICE,THIRD_PARTY.md} "$here"/{RUNTIME,USING}.txt "$o/$folder/"
cp "$src/studio/examples"/{Fork,Cream,Control}.tsv "$o/$folder/Examples/"
cp "$o/$folder"/{LICENSE,NOTICE,THIRD_PARTY.md,RUNTIME.txt,USING.txt} "$app/Contents/Resources/"
# Distribute readable documents and executable launchers regardless of caller umask.
find "$app" "$o/$folder" -type d -exec chmod 755 {} +
find "$app" "$o/$folder" -type f -exec chmod u+rw,go+r {} +
find "$app" -type f -perm -100 -exec chmod 755 {} +
codesign --force --deep --sign - "$app"
codesign --verify --deep --strict --verbose=2 "$app"
mv "$app" "$o/$folder/$name.app"
ditto -c -k --norsrc --keepParent "$o/$folder" "$zip"
mkdir "$o/extracted"
ditto -x -k "$zip" "$o/extracted"
extracted="$o/extracted/$folder/$name.app"
codesign --verify --deep --verbose=2 "$extracted"
mkdir "$o/verified"
ditto "$extracted/Contents" "$o/verified/Contents"
codesign --verify --deep --strict --verbose=2 "$o/verified"
python3 -IB "$here/check.py" "$zip" "$o/extracted/$folder" "$compiled"
exe="$extracted/Contents/MacOS/$name"
for example in "$o/extracted/$folder/Examples/"*.tsv; do
  "$exe" --verify "$example"
done
"$exe" --check-metal
shasum -a 256 "$zip"
