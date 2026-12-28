#!/bin/bash
# Apple Silicon DCW alpha. Only the Studio classes are rebuilt.
set -euo pipefail
umask 022
if [[ $# -ne 2 || ! -d "$1" || -L "$2" || ( -e "$2" && ! -d "$2" ) ]]; then
  echo 'Usage: bash dcw-local.sh EXTRACTED_STUDIO_0.1.7_FOLDER NEW_OR_EMPTY_DESTINATION' >&2
  exit 2
fi
[[ "$(uname -sm)" == 'Darwin arm64' ]]
src=$(cd "$(dirname "$0")/../../.." && pwd -P)
dist=$(cd "$1" && pwd -P)
old='Gastronomica Studio Incorporation Preview'
name='Gastronomica Studio DCW Alpha'
base="$dist/$old.app/Contents"
jdk=${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}
[[ -x "$jdk/bin/javac" && -x "$jdk/bin/jar" ]]
parent=$(cd "$(dirname "$2")" && pwd -P)
dest="$parent/$(basename "$2")"
case "$dest/" in "$dist/"*) echo 'Choose a destination outside the original distribution.' >&2; exit 2;; esac
[[ -d "$dest" ]] || mkdir "$dest"
if [[ -n "$(ls -A "$dest")" ]]; then
  echo 'Destination must be empty.' >&2
  exit 2
fi

# Pin the published input before repackaging. Managed .app folders may gain
# FinderInfo on the wrapper. Check the signed contents in a fresh directory.
pin() { [[ "$(shasum -a 256 < "$1" | awk '{print $1}')" == "$2" ]] || { echo "Unexpected input: $1" >&2; exit 1; }; }
pin "$base/MacOS/$old" 83604d29f4bb26cbc5c6ad882cc93c0513b15d23af6c720fbb12bd1bd3f0d0b9
pin "$base/app/core.jar" 46ca090534e1d061d2e05158d457f3bbafdf5a6121a80d91f2d222626d9aacad
pin "$base/app/libGastronomicaMetal.dylib" 9ab87605d7027b25d94f71da7f76d15c8032f89e83a5dc550c47b27b437f19c1
pin "$base/Resources/$old.icns" c54e57e8ce92ea57a94bd6a7184b8505e417bf5ff78429a201e1ade99bf0b76a
codesign --verify --deep "$dist/$old.app"

# Keep the compiler and native launcher independent. Never use a system Java
# runtime in place of the complete linked Temurin image from the distribution.
work="$dest/.build"
app="$work/stage"
c="$app/Contents"
mkdir -p "$app" "$work/classes" "$dest/Examples"
ditto --norsrc --noextattr "$base" "$c"
codesign --verify --deep --strict "$app"
"$jdk/bin/javac" --release 21 -encoding UTF-8 -cp "$base/app/core.jar" -d "$work/classes" "$src"/studio/src/org/gastronomica/studio/*.java
cp "$src"/studio/metal/*.metal "$work/classes/"
cp "$src"/studio/examples/*.dcw "$work/classes/"
cp "$src"/studio/examples/*.dcw "$dest/Examples/"
"$jdk/bin/jar" --create --file "$work/studio.jar" --main-class org.gastronomica.studio.Studio -C "$work/classes" .
mv "$work/studio.jar" "$c/app/studio.jar"

mv "$c/MacOS/$old" "$c/MacOS/$name"
mv "$c/Resources/$old.icns" "$c/Resources/$name.icns"
mv "$c/app/$old.cfg" "$c/app/$name.cfg"
sed -i '' -e 's/-Xmx512m/-Xmx1024m/' -e 's/jpackage\.app-version=8$/jpackage.app-version=10/' "$c/app/$name.cfg"
sed -i '' -e "s/$old/$name/" -e 's|<app-version>8</app-version>|<app-version>10</app-version>|' "$c/app/.jpackage.xml"
plist="$c/Info.plist"
/usr/libexec/PlistBuddy -c "Set :CFBundleName $name" -c "Set :CFBundleExecutable $name" \
  -c "Set :CFBundleIconFile $name.icns" -c 'Set :CFBundleIdentifier org.gastronomica.studio.dcw' \
  -c 'Set :CFBundleShortVersionString 0.2.0' -c 'Set :CFBundleVersion 10' "$plist"
for doc in RUNTIME USING; do
  sed -e '1s/0\.1\.7/0.2.0 DCW experimental alpha/' -e "s/$old/$name/g" \
      -e 's/^Extract the ZIP into a local folder\. //' -e 's/from the extracted folder/from this folder/' \
      -e 's/^Studio source and packaging recipe$/Original 0.1.7 source and packaging recipe/' \
      -e 's/^Project source, controls and model notes$/Original 0.1.7 source, controls and model notes/' \
      "$base/Resources/$doc.txt" > "$c/Resources/$doc.txt"
done
printf '%s\n' '' 'DCW source and build instructions' 'https://github.com/aljoni/gastronomica/tree/studio-v0.2.0-alpha/studio/release/dcw' >> "$c/Resources/RUNTIME.txt"
printf '%s\n' 'Digital Culinary Workstation · Start in Kitchen and choose Arrangement, then Demo. See DCW.md.' '' > "$work/Intro"
cat "$work/Intro" "$c/Resources/USING.txt" > "$work/Guide"
mv "$work/Guide" "$c/Resources/USING.txt"
cp "$src/studio"/{DCW,Replay,ScoreTracks,ScoreRun,Camera-and-render}.md "$c/Resources/"
cp "$c/Resources"/{LICENSE,NOTICE,THIRD_PARTY.md,RUNTIME.txt,USING.txt,DCW.md,Replay.md,ScoreTracks.md,ScoreRun.md,Camera-and-render.md} "$dest/"
cp "$dist/Examples"/{Fork,Cream,Control}.tsv "$dest/Examples/"

# Sign only the new outer bundle. The nested runtime and native library
# already carry their own signatures and must remain byte-identical.
codesign --force --sign - "$app"
codesign --verify --deep --strict --verbose=1 "$app"
diff -qr "$base/runtime" "$c/runtime"
for file in app/core.jar app/libGastronomicaMetal.dylib Resources/{LICENSE,NOTICE,THIRD_PARTY.md}; do
  cmp "$base/$file" "$c/$file"
done
cmp "$base/Resources/$old.icns" "$c/Resources/$name.icns"
mv "$app" "$dest/$name.app"
codesign --verify --deep --verbose=1 "$dest/$name.app"
for f in "$dest/Examples/"*.tsv; do
  env -u JAVA_HOME "$dest/$name.app/Contents/MacOS/$name" --verify "$f"
done
shasum -a 256 "$dest/$name.app/Contents/app/"{core.jar,studio.jar,libGastronomicaMetal.dylib}
for f in "$dest/Examples/"*.dcw; do
  env -u JAVA_HOME "$dest/$name.app/Contents/MacOS/$name" --verify-dcw "$f"
done
