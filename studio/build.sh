#!/bin/bash
# Run in an isolated checkout on an Apple Silicon Mac. The destination must be new.
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ "$#" != 1 || "$1" != /* || -e "$1" ]]; then
    echo "Supply one new absolute output directory" >&2
    exit 2
fi
out=$1
jdk=${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}
test -x "$jdk/bin/jpackage"
[[ "$(uname -sm)" = "Darwin arm64" ]]
mkdir "$out" "$out/core" "$out/client" "$out/input" "$out/tools" "$out/test" "$out/runtime-build"
find engine/core/src/main/java -name '*.java' | LC_ALL=C sort > "$out/sources"
"$jdk/bin/javac" --release 21 -encoding UTF-8 -d "$out/core" @"$out/sources"
"$jdk/bin/jar" --create --file "$out/input/core.jar" -C "$out/core" . -C engine/core/src/main/resources .
"$jdk/bin/javac" --release 21 -encoding UTF-8 -cp "$out/input/core.jar" -d "$out/client" studio/src/org/gastronomica/studio/*.java
cp studio/metal/*.metal "$out/client/"
xcrun clang -arch arm64 -fobjc-arc -O3 -Wall -Wextra -Werror -dynamiclib -install_name @rpath/libGastronomicaMetal.dylib -mmacosx-version-min=13.0 \
    -I"$jdk/include" -I"$jdk/include/darwin" -framework Foundation -framework Metal \
    studio/metal/Native.m -o "$out/input/libGastronomicaMetal.dylib"
codesign --force --sign - "$out/input/libGastronomicaMetal.dylib"
"$jdk/bin/jar" --create --file "$out/input/studio.jar" --main-class org.gastronomica.studio.Studio -C "$out/client" .
"$jdk/bin/javac" --release 21 -encoding UTF-8 -cp "$out/input/*" -d "$out/test" studio/test/*.java
"$jdk/bin/java" -cp "$out/input/*:$out/test" org.gastronomica.studio.SessionCheck "$out/records"
"$jdk/bin/java" -cp "$out/input/*:$out/test" org.gastronomica.studio.SpatialCheck "$out/records"
"$jdk/bin/javac" --release 21 -encoding UTF-8 -d "$out/tools" studio/Icon.java
"$jdk/bin/java" -Djava.awt.headless=true -cp "$out/tools" Icon "$out/Studio.iconset"
iconutil --convert icns -o "$out/Studio.icns" "$out/Studio.iconset"
name='Gastronomica Studio Incorporation Preview'
"$jdk/bin/jpackage" --type app-image --name "$name" --dest "$out" --temp "$out/runtime-build" \
    --input "$out/input" --main-jar studio.jar --main-class org.gastronomica.studio.Studio \
    --vendor 'Gastronomica' --icon "$out/Studio.icns" --app-version 8 \
    --add-modules java.base,java.desktop,java.logging,jdk.crypto.ec,jdk.unsupported \
    --mac-package-identifier org.gastronomica.studio.incorporation --java-options '-Xmx512m'
app="$out/$name.app"
# jpackage requires a positive build number. Keep marketing version separate.
/usr/libexec/PlistBuddy -c "Set :CFBundleShortVersionString 0.1.7" "$app/Contents/Info.plist"
cp LICENSE NOTICE THIRD_PARTY.md studio/*.md "$app/Contents/Resources/"
codesign --force --deep --sign - "$app"
codesign --verify --deep --strict --verbose=2 "$app"
"$app/Contents/MacOS/$name" --verify "$out/records/parallel.gstudio"
"$app/Contents/MacOS/$name" --check-metal
file "$app/Contents/MacOS/$name"
