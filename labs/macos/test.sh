#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source ./build.sh
stress=false
if [[ "${1:-}" == --stress ]]; then stress=true; shift; fi
build_lab "$@"
resources="$APP/Contents/Resources"
for study in Cooking Fire Stir Mince Egg; do test -s "$resources/studies/$study.html"; done
classpath="$resources/engine.jar:$resources/$CORE"
java="$resources/runtime/bin/java"
testClasses="$STAGE/test-classes"
mkdir -p "$testClasses"
"$JAVA_HOME/bin/javac" --release 21 -encoding UTF-8 -cp "$classpath" -d "$testClasses" Tests/*.java
check=("$java" -Xmx128m -cp "$testClasses:$classpath")

# The ordinary suite includes the extracted CLI reference. --source also checks live CLI output.
if [[ "${1:-}" == --source ]]; then
    (cd "$ROOT" && ./gradlew -q :cli:installDist)
    # The example resolves external material definitions relative to the Core checkout.
    (cd "$ROOT" && cli/build/install/gastronomica/bin/gastronomica --json \
        examples/moisture/sear-turn-rest.gastro) > build/cli.jsonl
    "${check[@]}" LabEngineTest build/cli.jsonl
    (cd "$ROOT" && cli/build/install/gastronomica/bin/gastronomica --oven examples/loaf.oven) > build/oven.jsonl
    python3 Tests/oven_parity.py build/oven.jsonl "$java" "$classpath"
else
    "${check[@]}" LabEngineTest
fi
test -s "$resources/wok.jar"
"$JAVA_HOME/bin/javac" --release 21 -encoding UTF-8 -cp "$classpath:$resources/wok.jar" -d "$testClasses" ../wok/tests/WokLabTest.java
"$java" -Djava.awt.headless=true -Xmx256m -cp "$testClasses:$classpath:$resources/wok.jar" org.gastronomica.WokLabTest
layers="$resources/lasagne.jar:$resources/$CLI:$resources/$CORE"
"$JAVA_HOME/bin/javac" --release 21 -encoding UTF-8 -cp "$layers" -d "$testClasses" ../lasagne/tests/*.java
"$java" -Djava.awt.headless=true -Xmx512m -cp "$testClasses:$layers" org.gastronomica.lab.layers.LasagneLabTest --bundled --smoke
"${check[@]}" PanSessionTest
"${check[@]}" RefinementTest
if "$stress"; then "${check[@]}" MechanicsTest long; else "${check[@]}" MechanicsTest; fi
"${check[@]}" GridProbe > build/grid.csv
if "$stress"; then "${check[@]}" LabStress; fi
"${SWIFT[@]}" Sources/{LabBridge,StripView}.swift Tests/BridgeTests.swift -o build/bridge-tests
build/bridge-tests "$java" "$classpath"
"${SWIFT[@]}" Sources/FryingAudio.swift Tests/SoundTests.swift -o build/sound-tests
build/sound-tests
"${SWIFT[@]}" Sources/{LabBridge,StripView,Clock}.swift Tests/InteractionTests.swift -o build/interaction-tests
build/interaction-tests
