#!/bin/bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

APP="$PWD/build/Gastronomica Lab.app"
ROOT="${GASTRONOMICA_ROOT:-$PWD/../../engine}"
CORE=gastronomica-0.10.0.jar
CLI=cli-0.10.0.jar
SWIFT=(xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path "$PWD/build/ModuleCache")

select_jdk() {
    local home
    for home in "${JAVA_HOME:-}" /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
        "$(/usr/libexec/java_home -F -v 21 2>/dev/null || true)"; do
        if [[ -x "$home/bin/jlink" && -r "$home/release" ]] &&
            grep -Eq '^JAVA_VERSION="21[."]' "$home/release" &&
            grep -Eq '^OS_ARCH="(aarch64|arm64)"' "$home/release"; then
            export JAVA_HOME="$home"
            return 0
        fi
    done
    echo 'Set JAVA_HOME to the Contents/Home of an Apple Silicon JDK 21 with jlink.' >&2
    return 1
}

build_lab() {
    local core cli app res runtime binary
    select_jdk
    case "$#:${1:-}" in
        0:|1:--source)
            (cd "$ROOT" && ./gradlew -q :core:jar :cli:jar)
            cli="$ROOT/cli/build/libs/$CLI"
            core="$ROOT/core/build/libs/$CORE" ;;
        2:--jar)
            core="$2"
            cli="$(dirname "$core")/$CLI"
            if [[ ! -f "$cli" && "$core" -ef "$ROOT/core/build/libs/$CORE" ]]; then
                cli="$ROOT/cli/build/libs/$CLI"
            fi ;;
        4:--jar)
            [[ "$3" == --cli-jar ]] || { echo 'Use --jar CORE --cli-jar CLI.' >&2; return 2; }
            core="$2"; cli="$4" ;;
        *) echo 'Usage: ./build.sh [--source | --jar CORE [--cli-jar CLI]]' >&2; return 2 ;;
    esac
    [[ -f "$core" ]] || { echo "Missing Gastronomica Core JAR: $core" >&2; return 1; }
    [[ -f "$cli" ]] || { echo "Missing matching $CLI. Supply --cli-jar PATH." >&2; return 1; }

    # Assemble on local storage. Synced folders can inject Finder metadata during signing.
    mkdir -p build/ModuleCache
    STAGE="$(mktemp -d "${TMPDIR:-/tmp}/gastronomica-lab.XXXXXX")"
    trap 'rm -rf -- "$STAGE"' EXIT
    app="$STAGE/Gastronomica Lab.app"
    res="$app/Contents/Resources"
    runtime="$res/runtime"
    mkdir -p "$res" "$app/Contents/MacOS" "$STAGE/classes" "$STAGE/Lab.iconset"
    cp tools/Info.plist "$app/Contents/"
    cp Shaders/Kitchen.metal "$res/"
    python3 -B ../studies/build.py "$res/studies"
    cp "$core" "$res/$CORE"
    cp "$cli" "$res/$CLI"
    (cd "$res" && shasum -a 256 "$CORE" "$CLI")
    "$JAVA_HOME/bin/javac" --release 21 -encoding UTF-8 -cp "$core" -d "$STAGE/classes" Engine/*.java
    "$JAVA_HOME/bin/jar" --create --file "$res/engine.jar" --main-class LabEngine -C "$STAGE/classes" .
    "$JAVA_HOME/bin/jar" tf "$core" > "$STAGE/files"
    for binary in WokExperiment layered/LayeredOven forming/Sheet kettle/Kettle; do
        grep -Fxq "org/gastronomica/$binary.class" "$STAGE/files" || {
            echo "Lab 0.8.0 requires Core 0.10.0 with $binary." >&2
            return 1
        }
    done
    mkdir "$STAGE/wok"
    "$JAVA_HOME/bin/javac" --release 21 -encoding UTF-8 -cp "$core" -d "$STAGE/wok" ../wok/*.java
    "$JAVA_HOME/bin/jar" --create --file "$res/wok.jar" -C "$STAGE/wok" .
    mkdir "$STAGE/layers"
    "$JAVA_HOME/bin/javac" --release 21 -encoding UTF-8 -cp "$res/$CLI:$res/$CORE" -d "$STAGE/layers" ../lasagne/*.java
    "$JAVA_HOME/bin/jar" --create --file "$res/lasagne.jar" -C "$STAGE/layers" .
    "$JAVA_HOME/bin/jlink" --add-modules java.desktop --strip-debug --no-header-files --no-man-pages \
        --compress=zip-6 --output "$runtime"
    test -s "$runtime/legal/java.base/LICENSE"
    test -s "$runtime/legal/java.desktop/LICENSE"
    echo 'Compiling native application and generating icon…'
    "${SWIFT[@]}" Sources/*.swift -o "$app/Contents/MacOS/Lab"
    "${SWIFT[@]}" tools/Icon.swift -o "$STAGE/icon"
    "$STAGE/icon" "$STAGE/Lab.iconset"
    iconutil -c icns "$STAGE/Lab.iconset" -o "$res/Lab.icns"

    # Retain valid JDK signatures. Sign inside-out for local execution.
    for binary in "$runtime"/bin/* "$runtime"/lib/{jspawnhelper,*.dylib,server/*.dylib}; do
        codesign --verify --strict "$binary" 2>/dev/null || codesign --force --sign - --timestamp=none "$binary"
    done
    codesign --force --sign - --timestamp=none "$app"
    codesign --verify --deep --strict "$app"
    "$runtime/bin/java" --list-modules
    "$runtime/bin/java" -cp "$res/$CLI:$res/$CORE" org.gastronomica.cli.Main --layers list > "$STAGE/settings"
    grep -q '^gapMm=' "$STAGE/settings" || { echo 'Lasagne CLI self-test failed' >&2; return 1; }
    printf 'new steak 1 28 8 40 210 22 250\nstep 1\nquit\n' |
        "$runtime/bin/java" -cp "$res/engine.jar:$res/$CORE" LabEngine > "$STAGE/check.jsonl"
    grep -q '"seconds":1.0,' "$STAGE/check.jsonl" || { echo 'Worker self-test failed' >&2; return 1; }
    if [[ -e "$APP" ]]; then mv "$APP" "$STAGE/previous.app"; fi
    mv "$app" "$APP"
    echo "Built $APP"
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then
    build_lab "$@"
fi
