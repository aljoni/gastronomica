# Dependencies and attribution

Copyright 2026 Alex Nicholson. The [Apache License 2.0](LICENSE) applies to Gastronomica’s original source code. Keep the [project notice](NOTICE) with redistributions as applicable. The code licence grants no additional rights in third-party publications, data, trademarks or system assets. Original narrative documentation, screenshots and generated observations are presented for inspection and reproducibility. No separate open-content licence is asserted for those materials.

## Files retained in Git

| Input | Reason to retain | Source and terms |
|---|---|---|
| [Gradle wrapper](engine/gradle/wrapper) and launchers | Bootstrap the same build on each system | Gradle 9.5.0. Keep the bundled [licence](third-party/gradle/LICENSE), [notice](third-party/gradle/NOTICE) and launcher headers. Compare the JAR and distribution with the [official checksums](https://gradle.org/release-checksums/). |
| [Core JARs](labs/macos/lib) | Project outputs used as inputs. 0.4.0 reconstructs the initial column study, 0.5.0 the flat and moving controls, 0.6.0 the mechanics runs and 0.7.0 the current Lab baking and pan sessions | First-party. See [reproduction](docs/EVIDENCE.md). Do not replace an old JAR when updating the default. |
| [Material examples](engine/docs/animal-inputs.md) | Demonstrate external tissue definitions | U.S. Department of Agriculture, Agricultural Research Service. FoodData Central, SR Legacy. Six records normalised by row sum, with source identifiers. [USDA terms](https://fdc.nal.usda.gov/api-guide/) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). See the [source register](docs/EVIDENCE.md#source-register-and-limits) for omitted measurements. |
| [Screenshots and animation](docs/GALLERY.md) | Illustrate numerical results and operating controls | Captured from this software and its local reports. The icon, shaders, procedural geometry and synthesis are project work. No photographic food assets, recordings of music or copies of journal figures are required. |

## Baking release downloads

* The standalone JAR, CLI ZIP, experiment archive and Lab ZIP include the applicable project licence and notice. The CLI includes Gradle-generated launcher scripts with their headers and the accompanying Gradle notices. The experiment archive contains project scenarios, native recordings and simulated results only. External measurements are excluded.
* The Apple Silicon Lab ZIP includes a linked `java.base` runtime from Homebrew OpenJDK 21.0.13.1. Its `Contents/Resources/runtime/legal/java.base` contains the OpenJDK GPLv2 terms, exceptions and third-party notices. The [unmodified upstream source](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/jdk-21.0.13.1-ga.tar.gz) accompanies the binary on the same release. Upstream tag `jdk-21.0.13.1-ga`, SHA-256 `222ab0f4f790dc93fc244eca0bafaa60976154141cc77ccbd83e5012c6ce8b8d`.
* The Lab ZIP's `Runtime-source` directory provides the exact Homebrew formula installed with the JDK, including the macOS FreeType configuration change, and its BSD 2-Clause licence. Compare [the formula](https://github.com/Homebrew/homebrew-core/blob/0052b2ccc8540a94e0bd80eb42e9f2d7aeee404a/Formula/o/openjdk%4021.rb) before bottle metadata insertion. [build.sh](labs/macos/build.sh) contains the runtime linking and packaging steps. Third-party terms and attribution travel with their respective components.

## Tools and libraries outside the tree

* **Core and CLI** use the JDK 21 standard library. Tests use the [JUnit 5.14.4](https://junit.org/junit5/docs/5.14.4/user-guide/) BOM, Jupiter and Platform launcher, licensed under EPL-2.0. Gradle resolves test transitive dependencies including [OpenTest4J](https://github.com/ota4j-team/opentest4j) and [API Guardian](https://github.com/apiguardian-team/apiguardian). Inspect the resolved graph with `./gradlew :core:dependencies :cli:dependencies` in `engine`.
* **Lab** builds against the Apple SDK with Swift and system frameworks including AppKit, SwiftUI, Metal and AVFoundation. No Apple SDK is included. The local bundle links a Java runtime with `jlink`. Review its exact vendor, modules, upstream source, legal notices and native dependencies before distributing binaries. The development [OpenJDK licence](https://github.com/openjdk/jdk21u/blob/master/LICENSE) includes GPLv2 and the Classpath Exception for designated code. See [runtime notes](labs/macos/docs/Build.md#components-notices-and-future-ports).
* **Research and capture** use Java, Python 3, system shell tools, Apple WebKit and image utilities. [FFmpeg](https://ffmpeg.org/legal.html) is optional for the short animation. It is executed separately and its licence depends on the selected build. No encoder binary is shipped.
* **Automation** references [checkout](https://github.com/actions/checkout) and [setup-java](https://github.com/actions/setup-java) by commit. The configured CI JDK is [Temurin](https://adoptium.net/temurin/). These tools are not linked into the scientific library.

Before upgrading a tool, check its upstream licence and checksums. Rebuild in a clean directory and rerun the pinned comparisons. Record any change in numerical behaviour separately from changes to the build system.
