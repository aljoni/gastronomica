# Reproduce Studio 0.3.0-alpha

[Install](INSTALL.md) · [First experiment](Start.md) · [Model scope](SCOPE.md) · [Platform evidence](QA.md) · [Native checks](ci/README.md) · [Release notes](RELEASE.md)

Start from a clean checkout of this revision at the repository root. The reference assembly environment is Apple Silicon, Apple Python 3.9 with zlib 1.2.12, a JDK 21 on PATH and curl. Use fresh output directories. Set JAVA_HOME to the JDK for the checks.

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
