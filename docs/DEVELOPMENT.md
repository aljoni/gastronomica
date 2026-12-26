# Architecture and development

The Gradle root is [engine](../engine). It has no reference to a native build. The macOS project builds with a pinned library, a checkout or a supplied JAR. A new client is free to use the Java library in process or to introduce a transport adapter. It should consume the same observable state.

```text
engine/
  core/                 Java 21 scientific library
  cli/                  text scenarios and JSON Lines
  examples/             public Java clients and inputs
  docs/   tools/        model notes, archived tables, study drivers
labs/
  macos/
    Engine/             Java worker and specimen templates
    Sources/  Shaders/  Swift application, Metal and audio
    Tests/    tools/    native checks, capture and measurement
    research/           historical workers, protocols and output
    lib/      examples/ pinned scientific inputs and recordings
docs/                   project guides, evidence and gallery
tools/                  repository checks and media capture
```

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
(cd engine && java -cp core/build/libs/gastronomica-0.7.0.jar examples/FirstSlab.java)
(cd engine && java -cp core/build/libs/gastronomica-0.7.0.jar examples/Compare.java)
```

Gradle 9.5.0 uses the wrapper's pinned distribution digest. On first use allow downloads for Gradle and Maven Central. For a prepared cache use `./gradlew --offline build`. On Windows the planned test command is `.\engine\gradlew.bat -p engine build :cli:installDist` in PowerShell. Do not infer platform support from the presence of a wrapper.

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

| Component | Verified in this preparation | Work before claiming support elsewhere |
|---|---|---|
| Core and CLI | arm64 macOS, Java 21 | Run the prepared Linux and Windows CI jobs, check classpaths, case sensitivity, UTF-8, line endings, checkpoint interoperability and reference tolerances |
| Lab | SwiftUI, Metal and AVFoundation on M2 Max, macOS 27.2 | macOS 14 is the deployment target. Older systems remain untested |
| Scientific drivers | Local Java and Python, some POSIX shell | Check shell assumptions, JDK maths and input manifests independently on each platform |
| Windows and Linux Lab | Planned | Use separate directories under `labs/` once work starts. No non-Mac graphical implementation is present |

Run the first Windows qualification on the GPU-passthrough machine with its real driver and the first Linux qualification on native hardware. Capture OS, JDK vendor, CPU, GPU, driver, screen mode and timer source. Verify saved commands and cell arrays against the CLI **before** comparing shading. Report timing, selected physical-depth values and conservation tolerances separately. Byte-identical video is not an appropriate portability test.

The current worker, protocol, piece IDs and observations are useful reference points. The Swift lifecycle, Metal buffer layout and coordinate conventions are client details. Before sharing a cross-platform wire format, specify version negotiation, units, matrix orientation, error handling, event ordering and limits. Add golden commands, host-independent decode checks and a deterministic replay test. Define topology revisions before attempting a bed of fragments. See the [whole, loose and compacted comparison](../engine/docs/fragments.md).

## Automation boundary

[CI](../.github/workflows/verify.yml) has read-only repository permission. Its matrix configures the Java build for three OS families. Linux also exercises the Java example and the reaction and mechanics regressions. macOS runs native tests against the source engine. The live GPU and performance checks remain local. Check the [Actions page](https://github.com/aljoni/gastronomica/actions/workflows/verify.yml) for the status of each hosted job. Verify the commit and runner before citing a result.
