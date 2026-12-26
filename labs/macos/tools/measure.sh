#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
source ./build.sh

publish=false
if [[ "${1:-}" == --publish ]]; then publish=true; shift; fi
if [[ $# != 0 ]]; then
    echo 'Usage: ./tools/measure.sh [--publish]' >&2
    exit 2
fi

res="$APP/Contents/Resources"
java="$res/runtime/bin/java"
core="$res/$CORE"
classpath="$res/engine.jar:$core"
runtime='bundled runtime'
if [[ ! -x "$java" || ! -f "$core" || ! -f "$res/engine.jar" ]]; then
    if [[ ! -f build/classes/LabEngine.class || ! -f "lib/$CORE" ]]; then
        echo 'Run ./build.sh before measuring.' >&2
        exit 1
    fi
    select_jdk
    java="$JAVA_HOME/bin/java"
    core="$PWD/lib/$CORE"
    classpath="$PWD/build/classes:$core"
    runtime='development classes and JDK'
    echo 'Bundle unavailable. Using staged build/classes and the local JDK.' >&2
elif ! cmp -s Shaders/Kitchen.metal "$res/Kitchen.metal"; then
    echo 'Current shader differs from the bundle. Measuring the source shader.' >&2
    if "$publish"; then
        echo 'Rebuild the bundle before publishing.' >&2
        exit 1
    fi
fi

mkdir -p build/ModuleCache
"${SWIFT[@]}" Sources/{StripView,LabBridge,Geometry,Renderer}.swift Tests/Performance.swift -o build/measure
build/measure "$java" "$classpath" \
    "$(shasum -a 256 Shaders/Kitchen.metal | awk '{print $1}')" \
    "$(shasum -a 256 "$core" | awk '{print $1}')" \
    "$("$java" -version 2>&1 | sed -n '1p')" \
    "$(xcrun swiftc --version 2>&1 | sed -n '1s/.*Apple Swift version /Apple Swift /p')" "$runtime"

if "$publish"; then
    doc=docs/Performance.md
    awk '
        $0 == "<!-- measurement:begin -->" {
            print
            while ((getline line < "build/performance.md") > 0) print line
            close("build/performance.md")
            skipping = 1
            next
        }
        $0 == "<!-- measurement:end -->" { skipping = 0; done = 1 }
        !skipping { print }
        END { if (skipping || !done) exit 1 }
    ' "$doc" > build/Performance.new
    mv build/Performance.new "$doc"
    echo 'Refreshed measurement tables in docs/Performance.md'
fi
echo 'Wrote build/performance.json and build/performance.md'
