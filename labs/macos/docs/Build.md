# Build and run Gastronomica Lab

Lab targets Apple Silicon and macOS 14 or later. The development machine is an M2 Max running macOS 27.2. macOS 14 is the compiler deployment target. Compatibility with every older OS and driver combination remains untested.

See [installation and Gatekeeper guidance](../../../README.md#run-lab) for the prebuilt, ad hoc signed, unnotarised application.

This research branch adds the [live wok window](../../wok/README.md) when the selected JAR includes the experimental `WokExperiment` class. For that variant, `jlink` includes `java.desktop` and its dependencies, and the build includes `Resources/wok.jar`. The original release JAR leaves the new menu out. The rest of the packaging and launch procedure is unchanged.

## Run the application

Open **Gastronomica Lab.app** in Finder or use the following commands from a source checkout.

```sh
./build.sh
./run.sh
```

The result is `build/Gastronomica Lab.app`. The entire directory is the application. It can be moved as a unit and runs without a system JDK, sibling checkout, network or service. The shell launcher runs it in the foreground and builds it only if missing. After editing, close the app and run `./build.sh` again. To launch independently of Terminal, use `open "build/Gastronomica Lab.app"`.

This local development build is ad hoc signed. It has no Developer ID signature, notarization or App Store provisioning. If a transferred copy is blocked, build from trusted sources locally.

## Build prerequisites

- A recent Apple toolchain with `xcrun swiftc`, the macOS SDK, `codesign` and `iconutil`. The tested compiler was Apple Swift 6.4.4 in Swift 5 language mode. No Xcode project or paid developer account is required. The app compiles `Shaders/Kitchen.metal` with Metal at runtime. It does not depend on the optional offline Metal compiler.
- An arm64 JDK 21 including `javac`, `jar`, `jmods` and `jlink`. The scripts check `JAVA_HOME`, the keg-only Homebrew `openjdk@21` installation and a registered JDK found by `/usr/libexec/java_home -F -v 21`, in that order. To select a particular distribution, set `JAVA_HOME` to its `Contents/Home` directory.
- A local, writable checkout. Avoid colons in directory names, which Java interprets as classpath separators. Spaces are supported. Keep the app and build tree outside cloud-synced folders where possible.
- Python 3.10 or later with the standard library for the [offline reports](../../studies/README.md). No Python installation is necessary to run a packaged app.

The default build uses the repository’s Gradle wrapper and may need network access to fill its cache. Use the local JAR option to build offline.

## Select the scientific library

| Command | Input |
|---|---|
| `./build.sh` | Core 0.8.0 built from this checkout |
| `./build.sh --source` | `../../engine` via `./gradlew -q :core:jar` |
| `GASTRONOMICA_ROOT=/path/to/gastronomica ./build.sh --source` | Another local checkout of the 0.8.0 engine |
| `./build.sh --jar /absolute/path/to/release.jar` | A compatible local build of the Core API |

The 0.4.0, 0.5.0 and 0.6.0 JARs support the archived research workers. The archived 0.7.0 JAR in lib/ is `4aed4e64b98e75308f3e0813160a1e5c6d4549baddb354865b1209e579954b38` (SHA-256). Releases may include additional licence and notice entries. Use the applicable release checksum. Each build prints the digest of its selected input. Record this digest with experiments if testing modified Core code. Every variant keeps the same bundle resource name. The scripts leave the included release untouched. Use the **same** Core build and Lab code for checkpoint comparisons. A passing compilation alone cannot establish scientific equivalence between different Core builds.

## Packaging and diagnostics

The script assembles a fresh temporary bundle, checks the nested Java binaries, signs the application and verifies the signature. It then runs a one-second worker experiment before replacing the previous build. [Apple’s signing guide](https://developer.apple.com/library/archive/technotes/tn2206/_index.html) explains signing from the inside out. The application uses these paths under `Contents/`.

| Path | Role |
|---|---|
| `Info.plist` | Bundle ID `org.gastronomica.lab`, executable name, icon and deployment target |
| `MacOS/Lab` | Optimised arm64 Swift executable built from `Sources/*.swift` |
| `Resources/Kitchen.metal` | Source for the GPU pipeline |
| `Resources/Lab.icns` | App icon drawn by `tools/Icon.swift` with Core Graphics and encoded by `iconutil` |
| `Resources/engine.jar` | Java 21 application adapter compiled from `Engine/*.java` |
| `Resources/studies/` | Offline film data and visualisation pages |
| `Resources/gastronomica-0.8.0.jar` | Unmodified selected scientific library |
| `Resources/runtime` | [Custom runtime image](https://docs.oracle.com/en/java/javase/21/docs/specs/man/jlink.html) containing `java.base` and its notices, plus desktop dependencies for the wok window |

To check a build or isolate the worker without starting a graphical session, run these commands.

```sh
app="$PWD/build/Gastronomica Lab.app"
codesign --verify --deep --strict "$app"
r="$app/Contents/Resources"
"$r/runtime/bin/java" --list-modules
printf 'new steak 1 28 8 40 210 22 250\nstep 1\nquit\n' |
  "$r/runtime/bin/java" -cp "$r/engine.jar:$r/gastronomica-0.8.0.jar" LabEngine > build/smoke.jsonl
```

Expect `java.base@21…` and two JSON observations at 0 and 1 s. A new Core dependency on a different JDK module will require updating the `jlink` module list. Rebuild after changing a shader or JAR. Editing the bundle after signing invalidates its resource seal. A cloud file provider can also add Finder metadata after a successful build. This occurred during development inside Documents. See [Apple QA1940](https://developer.apple.com/library/archive/qa/qa1940/_index.html) and rebuild on local storage if strict verification reports resource forks or Finder information.

## Verification

```sh
./test.sh
./test.sh --source
./test.sh --stress --source
```

Each invocation builds the bundle and runs tests against the packaged worker. Choose one command. The default includes the nine-point Core CLI reference trajectory. Source mode also builds `:cli:installDist`, executes the sibling sear, turn and rest example, saves `build/cli.jsonl` and compares 360 cell records plus aggregate ledgers. Source mode also uses Python 3 to compare the oven CLI and worker across five observations and 160 cells. The optional `--stress` flag goes first and runs another 144 experiments over 172,800 simulated seconds. The `--jar` option works as for the build. All modes generate `build/grid.csv` for inspecting sensitivity to the number of cells.

Additional checks exercise the Swift bridge, replay, exports, the scheduler and procedural sound. Audio runs offline with no speaker playback. Restricted environments may skip the AVAudioEngine graph if the system has no audio components available. See [worker checks](Science.md), [replay and benchmarks](Reproduction.md) and [DSP tests](Audio.md). The shell suite does not open a window or assert image quality. Run `./tools/graphics.sh` in a macOS Metal session for window and renderer checks. See [Verification](Verification.md) for the results. These checks establish software behaviour and agreement with the same scientific solver. They cannot determine whether real food is safe to consume.

## Components, notices and future ports

The app uses system Apple frameworks. Its geometry, shaders, icon artwork and sound synthesis are authored for Lab. No commercial asset packs, audio loops, external rendering libraries or downloaded model weights are required. The pinned JARs are project dependencies. Each contains original Core classes and the same built-in ingredient catalogue. Keep the applicable licence and notices with any distribution.

The development runtime was linked from Homebrew OpenJDK 21.0.13.1 for arm64. Homebrew’s installed formula identifies upstream `openjdk/jdk21u` tag `jdk-21.0.13.1-ga`. The [OpenJDK licence](https://github.com/openjdk/jdk21u/blob/master/LICENSE) includes GPLv2 and a Classpath Exception for designated code. The build preserves the selected runtime’s `legal/java.base/` directory, including `LICENSE`, `ADDITIONAL_LICENSE_INFO`, `ASSEMBLY_EXCEPTION` and third-party notices. A different JDK can have different terms and native dependencies. Before redistributing a build, review the selected runtime’s exact licences, matching source and redistribution requirements.

The [Windows and Linux client](../../desktop/README.md) compiles this same Java worker. Its [qualification record](../../../docs/CROSS-PLATFORM.md) separates real GPU and software tests. A future port can reuse the Java library and worker protocol. It needs a replacement for the macOS application lifecycle, UI, Metal pipeline, audio host and packaging, or a native adaptation of each. A GPU port should consume the same snapshots and repeat the CLI parity checks before comparing its visuals.
