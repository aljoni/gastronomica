# Studio 0.3.0-alpha · Source corrections and original build

## Check the corrections

**30 December 2026.** This maintenance branch contains revised labels and documentation. The original downloads retain the old wording. No binaries, historical digests, signed resources or experiment inputs have been replaced. These checks cover source changes only. The existing [qualification record](QA.md) applies to the tagged packages.

- [GS-2026-004](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-004) clarifies that **Frying pan → Liquid** shows each cell’s current liquid mass fraction. Use **Inventory** for the whole specimen. See [Start.md](Start.md).
- [GS-2026-003](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-003) also applies under **Explore → Apparatus → Liquid bridge** and **Breaking contact**. The **RATE** key ends at 1.6 × mean. The number after elapsed seconds is the observation tick (20 ticks per second).
- [Arrangement](../../DCW.md) shows calculated fields. [Composing a Kitchen](../dcw/Projects/README.md) identifies the film sequences separately from the editing controls.
- For older downloads, read the original [0.1.7 installation guide](https://github.com/aljoni/gastronomica/blob/studio-v0.1.7/studio/INSTALL.md) and [0.2.0-alpha Extended notes](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/Extended.md) in the tagged source tree. Some links expect files outside the extracted package.

From a full clone with the three Studio tags, Python 3.9+ and JDK 21 on PATH, run the following commands from the repository root. Use two new output directories.

```sh
python3 -IB studio/test/check_editorial.py ../studio-checks
python3 -IB studio/release/guides.py ../studio-guides
```

The [headless checks](../../test/check_editorial.py) compile the Mac and portable source sets separately. Each must reproduce the 15 [preset histories](../alpha/cross/HOB1-reference.txt), check the displayed fraction against phase and withdrawal at every cell at 266 s in Direct, and pass the pan, Director and Arrangement checks. Inspect the liquid screenshots at 1024 × 768 and 1300 × 800. This exercise does not test native graphics hardware, desktop shortcuts, signed packages or execution on other operating systems.

The [guide staging tool](../guides.py) prepares only affected documents and notices, with source-only links pinned to each release. It resolves the shared Windows and Linux guides into package-relative links. For a **future unsigned Mac staging tree**, it selects the reviewed outer [RUNTIME.txt](resources/macos-arm64/RUNTIME.txt) and [USING.txt](resources/macos-arm64/USING.txt) for both copies. The archived signed inputs retain “local candidate” as historical evidence. Keep these guide previews separate from installed applications. Any future package requires current metadata, regenerated manifests, fresh signing where applicable and platform qualification.

## Reproduce the original release

[Install](INSTALL.md) · [First experiment](Start.md) · [Model scope](SCOPE.md) · [Platform evidence](QA.md) · [Native checks](ci/README.md) · [Release notes](RELEASE.md)

Use a clean checkout of [studio-v0.3.0-alpha](https://github.com/aljoni/gastronomica/tree/studio-v0.3.0-alpha). The pinned recipe below deliberately rejects edited application bytes. Run it from the tagged repository root. The reference assembly environment is Apple Silicon, Apple Python 3.9 with zlib 1.2.12, a JDK 21 on PATH and curl. Use fresh output directories. Set JAVA_HOME to the JDK for the checks.

```sh
/usr/bin/python3 -IB studio/release/pan/rebuild.py ../assembly
```

The script builds Core, Studio for Metal and Studio with the portable software renderer. It computes the Direct tutorial anew and retrieves four upstream inputs by HTTPS. For an offline rebuild supply a directory with exactly the files identified by [inputs.json](inputs.json) using the additional option `--offline /path/to/inputs`. The `--classes-only` option stops after generating the three JARs and Direct.

The resulting four distribution archives are in `../assembly/packages`. The companion OpenJDK source is obtained separately from the [previous distribution](https://github.com/aljoni/gastronomica/releases/download/studio-v0.1.7/OpenJDK21U-jdk-sources_21.0.13.1_2.tar.gz) and verified against [SHA256SUMS](SHA256SUMS). See [the native runner instructions](ci/README.md) for testing on each target. Keep line endings and symlinks intact. Do not regenerate the expected hashes after a failure.

## What is rebuilt

The build takes the common Java sources from Studio and substitutes four files in studio/portable/src for the software build. Java bytecode, JAR layout and compression are checked together. Other compiler, Python or zlib versions can change the resulting bytes. The exact assembly check can fail even when numerical histories agree.

This is an archive reproduction recipe. It reuses the reviewed native Metal bridge, wrapper resources and ad hoc seal. The [Objective-C source](../../metal/Native.m) and accompanying Metal programs are available for inspection. The Mac launcher body and linked runtime come from the pinned earlier Mac ZIP. The packaging script retains the launcher body and uses the seal for this build. The portable runtimes come from Eclipse Temurin. Archive metadata and expected payloads are in the platform JSON files. The resource tree stores each distinct support file once. Some platform-neutral guides therefore appear under only one target. Two embedded candidate notices in the ad hoc signed Mac bundle describe the build stage. Read the external guides for this release.

Original software is subject to the project [licence](../../../LICENSE) and [notices](../../../THIRD_PARTY.md). Preserve all runtime licences, notices and applicable source distribution obligations. The [scientific release](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix) describes the research inputs. No soundtrack or demonstration video is included.

## Release integrity

The [workflow](../../../.github/workflows/studio-pan.yml) requires a successful assembly and four native jobs at the exact tagged revision. The annotated tag identifies the run and SHA-256 of the five-file manifest. The publishing job takes those same archives, checks all digests including the runtime source, and creates a prerelease. It does not rebuild the assets during publication.
