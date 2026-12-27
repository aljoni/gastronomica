# Fire and Ice · Unmodified software baseline

27 December 2026 UTC · macOS 27.2 arm64 · Homebrew OpenJDK 21.0.13.1 · Gradle 9.5.0 · offline

A detached copy of the annotated Lab tag `lab-v0.5.0` at commit `84749a9713bcd67383f48d8b25a41330e69e8fb6` supplied Core and CLI 0.7.0. The copy had a clean working tree before and after testing.

| Check | Result |
|---|---|
| Core JUnit | 205 passed in 27 suites |
| CLI JUnit | 48 passed in two suites |
| Combined failures, errors and skips | Zero for each |
| Repository checks | Five JAR pins, Gradle distribution pin, 37 research entries, 93 documents, 1,009 local references, 39 gallery assets and Java example checked |
| FirstSlab example | 31.40 g, mean 56.38 °C |
| Oven CLI | Five JSONL records |
| Reaction diagnostics | Three regenerated TSVs matched the checked-in ramp, sensitivity and exposure tables byte for byte |
| Historical mechanics | Three forecast exports plus shape and sensitivity traces matched all five pinned CSVs exactly |

The rebuilt Core JAR matched the Lab copy. Its SHA-256 was `4aed4e64b98e75308f3e0813160a1e5c6d4549baddb354865b1209e579954b38`. The 253-row test inventory `baseline-cases.tsv` has SHA-256 `2e68a3d61559deeaf8f7e04f71ffdcc4b0404dc824655a960dc37759209cb7a7`.

## Reproduction

Start at the unmodified tag in a fresh checkout, with Java 21 on PATH and JAVA_HOME set to its JDK. The Gradle distribution and test dependencies must already be cached for offline operation. The build writes to the checkout's ignored build directories.

```sh
set -eu
python3 -B tools/check.py
(
  cd engine
  ./gradlew --offline --no-daemon clean build :cli:installDist
  shasum -a 256 core/build/libs/gastronomica-0.7.0.jar
  java -cp core/build/libs/gastronomica-0.7.0.jar examples/FirstSlab.java
  mkdir -p build
  cli/build/install/gastronomica/bin/gastronomica --oven examples/loaf.oven > build/loaf.jsonl
  wc -l build/loaf.jsonl
  sh tools/reactions/run.sh
  for table in ramp sensitivity exposure
  do
    cmp "tools/reactions/$table.tsv" "build/reactions/$table.tsv"
  done
)
(cd labs/macos && ./research/mechanics/reproduce.sh)
```

For the experimental checkout, repeat the clean Gradle build. From the folder containing the test inventory, run `python3 -B check-baseline.py /path/to/experimental-checkout`. This compares the original module, class and test identifiers with the newly generated XML and flags missing or unsuccessful cases. A changed experimental Core JAR should have its own hash. Do not replace the release JAR or update old pins to make this check pass.

## Scope

These checks establish reproducibility on the tested machine. The mechanics script intentionally runs a pinned historical Core 0.6.0 JAR. Its success verifies historical records only. The public spatial solvers reject frozen cells. The bulk pure-water phase closure excludes unfrozen water below zero. Neither baseline provides experimental validation of a two-dimensional thawing model, freezing history, optical appearance or food safety. This baseline run included no graphical or hardware tests.
