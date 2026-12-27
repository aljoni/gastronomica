# Architecture and development

The Gradle root is [engine](../engine). It has no reference to a native build. The macOS project builds with the checkout or a supplied JAR. A new client is free to use the Java library in process or to introduce a transport adapter. It should consume the same observable state.

```text
engine/
  core/                 Java 21 scientific library
  cli/                  text scenarios, JSON Lines and film study adapter
  examples/             public Java clients and inputs
  docs/   tools/        model notes, archived tables, study drivers
lasagne/                research, model controls, analysis and film sources
wok/                    curved vessel study and offline renderer
fire/  stir/            experimental recorders, protocols, offline renderers
cinema/                 original histories, digest checks and production recipes
labs/
  lasagne/              layered study and replay inspector
  wok/                  curved vessel controls and macOS packaging
  studies/              recorded data and offline inspector packaging
  desktop/
    src/      tests/    Windows and Linux UI, graphics, audio and checks
    launcher/ licenses/ portable entry points and third-party terms
    verification/       paired frame metrics against Metal
  macos/
    Engine/             Java worker and specimen templates
    Sources/  Shaders/  Swift application, Metal and audio
    Tests/    tools/    native checks, capture and measurement
    research/           historical workers, protocols and output
    lib/      examples/ pinned scientific inputs and recordings
docs/                   project guides, evidence and gallery
tools/                  repository checks and media capture
```

## From a mixture to a layered domain

The [Core review](../lasagne/Architecture.md) traces state and dependencies through the public library. [CoreOnly.java](../lasagne/CoreOnly.java) exercises the APIs with only Java base and Core. The CLI specifies ingredient schedules and geometry. Lab delegates runs to that CLI and reads the resulting files. The cinematic workflow consumes the same histories independently.

## Independent environments

The [capability inventory](BAKING.md) identifies which mechanisms the native client calls and which remain available only to programmatic users. The Java [oven](../engine/docs/oven.md) and [pan](../engine/docs/pan-lifecycle.md) APIs own the transport, time evolution and conservation rules. The [portable worker](../labs/macos/docs/Worker.md) maps commands to one interactive history. A new frontend can call Core directly or wrap this Java process. It need not translate the solver into its native graphics language.

## Follow one turn

1. The [material catalogue](../engine/docs/ingredients.md) gives mass fractions and traits. [StripTrial](../labs/macos/Engine/StripTrial.java) places these in an assembly. A preset may choose a named tissue, dimensions, angle and lane fraction. The numerical calculation receives columns, constitutive properties and boundaries.
2. [StripAssembly](../engine/core/src/main/java/org/gastronomica/StripAssembly.java) keeps stable material order and face identity. Its equilibrium solve uses thermal and moisture history to compute section moments. A turn changes orientation and re-solves contact without advancing temperature, mass or time. A subsequent advance couples the new boundary into transport. See [equations](../engine/docs/strip.md).
3. [Snapshot](../labs/macos/Engine/Snapshot.java) presents detached readings. Flux describes the previous accepted interval. Shape describes current equilibrium. Station fields repeat across lane readings. The centre station also appears in the top-level Lab profile. Never sum both copies.
4. [LabBridge](../labs/macos/Sources/LabBridge.swift) serializes commands to a local Java worker. The authoritative clock advances only on successful steps. Playback rate controls scheduling. A versioned recording stores actions and a checkpoint. [Rendering](../labs/macos/docs/StripRendering.md) interpolates in material coordinates. Procedural sound uses the same state. Inspection does not create a new surface.

Mutable mixtures and transport columns need a single owner or external synchronization. Use a separate copy for another branch. A strip captures its input slabs and returns new states. Do not discard the result of `advance` or `change` on that API. Share detached observations across consumers. Ordinary simulation requires no network, UI or background scheduler.

## Local checks

Run from the repository root. The first two groups are independent of the native SDK. JDK 21 must supply `java` and `javac`. Set `JAVA_HOME` and place its bin directory first on PATH when several JDKs coexist.

```sh
python3 tools/check.py
(cd engine && ./gradlew clean build :cli:installDist)
python3 -B tools/layers.py engine/build/layers
python3 -B labs/lasagne/run.py --test --cli-test engine/build/layers/reference
(cd engine && java -cp core/build/libs/gastronomica-0.10.0.jar examples/FirstSlab.java)
(cd engine && java -cp core/build/libs/gastronomica-0.10.0.jar examples/Compare.java)
```

Gradle 9.5.0 uses the wrapper's pinned distribution digest. On first use allow downloads for Gradle and Maven Central. For a prepared cache use `./gradlew --offline build`. On Windows the test command is `.\engine\gradlew.bat -p engine build :cli:installDist` in PowerShell. Do not infer platform support from the presence of a wrapper.

```sh
(cd engine && ./gradlew -q :core:moistureVerification && sh tools/reactions/run.sh)
(cd engine && sh tools/baking/reproduce.sh && python3 tools/baking/profiles.py)
(cd labs/macos && ./research/mechanics/reproduce.sh)
```

See [the evidence register](EVIDENCE.md) for data provenance and score interpretation. Retain the original byte order and line endings of frozen inputs. Keep parallel runs in independent worktrees or directories since some legacy drivers write to their study directory.

```sh
(cd labs/macos && ./test.sh --stress --source)
(cd labs/macos && ./tools/graphics.sh)
```

The native suite needs an Apple Silicon JDK 21, Swift and the macOS SDK. The graphics command requires a logged-in display and opens a window. It exercises the real graphics pipeline, writes only the app's own views and exits. Do not cover or manipulate the test window while measuring. [Build details](../labs/macos/docs/Build.md) · [diagnostics and testing](../labs/macos/docs/Verification.md) · [capture instructions](GALLERY.md).

## Platform boundary

The native Swift application communicates with [LabEngine](../labs/macos/Engine/LabEngine.java) over pipes. The Windows and Linux [desktop application](../labs/desktop/README.md) compiles those same Java files into its own JAR and calls the worker on one serial thread. Both consume the existing versioned observations and recordings. The worker and specimen templates remain at their historical paths to keep the archived scripts reproducible. Neither frontend owns a second solver.

For a material change, review the reference Metal file, generate GLSL, inspect the field packing, and compare both mesh implementations. Follow the [renderer checks](../labs/desktop/Rendering.md) and [qualification matrix](CROSS-PLATFORM.md). Before representing multiple physical fragments, define piece identity, revisions to topology and conservative transfer in the engine. Keep mesh caching and interpolation in the clients. See the [whole, loose and compacted comparison](../engine/docs/fragments.md).

After the Gradle installation step above, check the shared worker and the fresh CLI with the following commands. The desktop build uses a JDK 21 and Python 3.12+. Use the Python launcher available on the host.

```sh
cd labs/desktop
python3 build.py --test
python3 parity.py
python3 build.py --target candidates
```

## Automation boundary

[CI](../.github/workflows/verify.yml) has read-only repository permission. The matrix builds and tests Core and CLI on three OS families, including Linux ARM64. The study matrix compares the 21 summary streams and repeats each schedule. The layered study verifies the single-command, split and replay paths against the same 19 digests and adds a delayed assembly control. Windows and x86-64 Linux check their extracted portable packages and CLI parity. Linux also runs a virtual display with Mesa software rendering, the Java example, reaction and mechanics regressions. macOS exercises native worker, sound and controls alongside portable headless checks. A genuine GPU, audible sound and manual input still need local verification. Inspect the [Actions runs](https://github.com/aljoni/gastronomica/actions/workflows/verify.yml) for the exact commit before citing hosted results.
