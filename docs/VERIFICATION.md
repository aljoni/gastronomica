# Local verification of the public source tree

See the [wok qualification and replication guide](WOK.md) and the [0.8.0 / 0.6.0 qualification record](DYNAMIC.md#qualification-record). Earlier results follow.

For Core and CLI 0.7.0 and Lab 0.4.0 see the [development report and checks](BAKING.md). The results below refer to the initial public tree.

**Core and CLI 0.6.0 · Lab 0.3.0**

Apple M2 Max, 32 GiB, arm64 macOS 27.2 build 26B123, Homebrew OpenJDK 21.0.13.1, Gradle 9.5.0 and Apple Swift 6.4.4. See [commands](DEVELOPMENT.md#local-checks) and [study protocols](EVIDENCE.md).

## Clean builds and scientific checks

Local checks used clean directories with an installed JDK, SDK and dependency caches. The production engine and Lab sources match the earlier local release. A separate review removed five fixture-dependent proofing tests and replaced literature table checks with numerical controls. The earlier, larger counts in the native release history apply to that archived development environment.

| Exercise | Local outcome |
|---|---|
| Gradle clean build, CLI installation, JUnit XML | 191 Core and 45 CLI tests passed. Zero failures, errors or skips |
| Core and CLI packaging | Built the standalone JAR and CLI tar and ZIP distributions. The library matched the Lab release byte for byte, SHA-256 `50535c6572c10a7fadb3f7785d99c9c1715a1efd201361719e6f54d066e65c61` |
| Independent Java clients and CLI | [FirstSlab](../engine/examples/FirstSlab.java) gave 31.40 g and 56.38 °C mean. [Compare](../engine/examples/Compare.java) ran against the JAR. The laminate JSON Lines output was identical across builds |
| Current diagnostics | Three simulation-only reaction tables, three mechanics forecast tables and two additional traces matched exactly. The largest absolute combined residuals reported by the mechanics study were 2.71 × 10⁻¹⁵ kg or less and 1.32 × 10⁻⁸ J or less |
| Lab against current source | Ten worker groups, five refinement groups, bridge and scheduler checks, 19 audio checks and replay passed. Live CLI parity covered nine profiles, 360 cells and 21 fields per cell |
| Stress | Four hour-long mechanics histories plus 144 cases spanning 172,800 simulated seconds. In the latter sweep absolute column or pool residuals stayed below 1.59 × 10⁻¹⁴ kg and 6.06 × 10⁻⁸ J |
| Graphics | Metal checks passed for geometry, contact, sections, medium and display-independent continuation. Both live windows exercised control edits, step, play, pause, reset, restore, replay and export |
| Repository controls | Wrapper and release JAR pins, six research manifests, local Markdown destinations, gallery files, CFF schema and workflow lint passed. Automated secret scanning found no matches. It cannot prove absence of secrets or establish redistribution rights |

## Two short window observations from the initial local import

The [capture workflow](GALLERY.md#capture-provenance) drove the installed 0.3.0 window and a clean build with one extra raw-steak capture. Both sampled the coupled 11 × 2 × 40 strip at 12× playback for five seconds, requesting 80 fps at Balanced 1047 × 726. These samples had different display conditions.

| Window | Captures | Simulated ticks | Submissions/s | Presentation timestamps | Displayed fps | Median / p95 GPU ms |
|---|---:|---:|---:|---:|---:|---:|
| Installation, reported screen maximum 200 Hz | 42 | 61 | 6.76 | 0 | Unavailable | 19.216 / 48.544 |
| Source build, reported screen maximum 144 Hz | 43 | 60 | 65.78 | 332 | 65.74 | 8.404 / 15.438 |

The slow installed run had no observable presentation timings. Submission rate alone cannot establish displayed frame rate. The discrepancy remains unexplained. Neither run isolates a code change or establishes sustained performance. The [original release observations](../labs/macos/docs/Verification.md) and [CPU benchmark](../labs/macos/research/mechanics/performance/README.md) remain separate.

These measurements cover this Mac. Consult the [workflow](https://github.com/aljoni/gastronomica/actions/workflows/verify.yml) for separate CI results. Agreement with the earlier software and the closed ledgers leaves [physical discrepancies](EVIDENCE.md#source-register-and-limits) unresolved. No output establishes real-world food safety.
