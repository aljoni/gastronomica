# Dynamic Food Materials

**Core and CLI 0.8.0 · Lab 0.6.0** · [Download](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.6.0) · [Install and run](../README.md#run-lab) · [Reproduce the films](../cinema/README.md)

What happens to a piece of material when it loses contact with a hot plate? In one experiment its orientation changes while the same depth cells keep their temperatures, water and reaction history. In another, a cold region draws energy from its neighbour and consumes heat as ice melts. Neither a material name nor a frame number determines the result.

## Choose a path

- **Inspect immediately** in Lab via **Experiment → Film studies (offline)**. Four local reports open in a browser. The [offline studies](../labs/studies/README.md) are navigable observations of the published runs. The live pan and oven workbench still supports its established recordings. The new panels and beds do not support live mouse-driven manipulation.
- **Recompute** with [CLI 0.8.0](https://github.com/aljoni/gastronomica/releases/download/lab-v0.6.0/Gastronomica-CLI-0.8.0.zip) and Java 21. See the [Windows and POSIX commands](../engine/docs/studies.md), file formats, reference hashes, viewer instructions and disk sizes. Use a new directory on each invocation. No film or GPU is needed.
- **Reproduce all four** from the [tagged source](https://github.com/aljoni/gastronomica/releases/download/lab-v0.6.0/Gastronomica-0.8.0-source.zip) with a JDK 21 and Python 3.9+. From its root in a POSIX shell run the commands below. In PowerShell use `.\engine\gradlew.bat -p engine build :cli:installDist` and substitute `py -3` for `python3`. The first Gradle run requires network access or a populated cache.

```sh
(cd engine && ./gradlew build :cli:installDist)
python3 fire/verification/check-baseline.py .
python3 cinema/reproduce.py results/cooking
python3 tools/studies.py results/dynamic
```

The original worker records five histories, hashes all 4,993 one-second samples, preserves eleven additional pre-action observations, repeats the commands with different step grouping and restores each endpoint. Use `--frames` to retain the full render caches. [Twenty-two digests](../cinema/expected.sha256) are compared, including the replay files. The historical solver label in those files preserves the original recording identity.

The second driver needs about 1.2 GiB for primary and repeat fields. It independently hashes every result, checks all [35 film references](expected), then checks that the repeat agrees. Use `--summary` to verify only the 21 text streams. The moving bed consumes the original 50 Hz tool trace on replay. The panel repeats its initial-value problem. These are research fixtures with package-private solver classes. The versioned CLI is the supported reproduction interface. The [evidence ZIP](https://github.com/aljoni/gastronomica/releases/download/lab-v0.6.0/Gastronomica-Dynamic-evidence.zip) supplies offline reports, CSV observations, replay inputs and expected digests. Regenerate the large binary fields with the commands above.

## What the experiments establish

| Recording and inputs | Result to inspect | Limits |
|---|---|---|
| [The Science of Cooking](../cinema/experiments.json) | Trace the two faces through bacon inversions, compare a dry steak and added butter, and inspect a proofed slab during heating and cooling. | Presentation interpolates one-dimensional states. Volumes, crust and contact are approximate. The [90 mm comparison](../engine/docs/toast-comparison.md) still misses all nine published targets within 90 minutes. |
| [Fire and Ice](../fire/Trial.java) | In a 32 × 40 panel on a 220 °C plate, the half initialised at −18 °C still has 52.43 g of ice at the 240 s turn. About 2.62 g remains at 780 s, after five minutes off heat. | [Fusion and lateral conduction](../fire/Cold-evidence.md) are an idealised two-dimensional calculation. The −35 °C sensitivity case is the lower limit explored. No liquid nitrogen process, −196 °C properties or measured freezing history. Local refreezing is grid sensitive. |
| [Breaking Apart](../stir/Study.java) | At 318 s still and frequent treatments retain 130.73 and 126.95 g respectively. Doubling depth resolution reverses the sign of the small mean temperature contrast. | The receiver collects only about 0.31 g fat. The [published drained comparison](../stir/Findings.md#comparison-with-published-observations) corresponds to about 7.95 g for the same starting mass. Protocols differ. The discrepancy is large. |
| [The Art of Scrambling](../stir/Study.java) | At 120 s the still and frequent treatments aggregate about 24.6% and 16.4% of protein. At the exploratory 240 s endpoint the order reverses, to 64.5% and 77.0%. | These are protein fractions. [Connectivity](../stir/Mechanics.md) is a model proxy, without quantitative validation of curd dimensions or rheology. |

On Windows and Debian x86-64, the extracted CLI launcher repeated all 21 text streams with the Lab JRE. Their SHA-256 values match the original Mac records. The Mac stress suite also ran 144 scenarios spanning 172,800 simulated seconds.

The [motion model](../stir/Mechanics.md) combines moving parcels with persistent depth columns, a prescribed blade, projected contact, local heat exchange and an evolving graph of links. Link loss separates groups without creating or deleting constituents. Lifting can change which face contacts the pan. The calculations do not resolve continuum fluid flow, individual fibres, fracture work or the full mechanical energy of a utensil. Overlap remains observable. Some frequent mince frames contain pairs spaced below 95% of the model pitch. Read the [sensitivity study](../stir/Findings.md) before interpreting rankings.

## Qualification record

The local release check used fresh source clones on an Apple M2 Max with OpenJDK 21.0.13.1. Gradle ran 227 Core and 53 CLI cases with no skips, including all 253 pre-freezing cases, eleven freezing cases, eleven mechanical cases and five additional CLI tests. The original reaction tables, baking profiles and pinned strip forecasts and diagnostics matched. All 22 original film checks and 35 additional streams matched the pre-release recordings in this environment. Byte identity describes a particular numerical implementation and configuration. Report any JVM or architecture mismatch with the digest and environment.

| Check | Independent observation |
|---|---|
| [Phase audit](../fire/analyse.py) | 11 cases, 17,182 half-panel balances and 1,999,360 field cells. Maximum absolute residuals 2.19 × 10⁻¹² g and 4.78 × 10⁻⁹ J. Float32 mass readback differed by up to 3.11 × 10⁻⁶ g. |
| [Mechanical audit](../stir/audit.py) | Six original histories repeated byte for byte. Six nominal plus eighteen sensitivity runs, including changes to motion, link strain, depth, pitch and timing. Maximum absolute residuals below 3.15 × 10⁻¹¹ g and 1.57 × 10⁻⁷ J. Separate checks reconstruct depth profiles, receiver inventories, contact and connectivity. |
| [Historical checks](EVIDENCE.md) | Published comparisons remain separate from the generated public data. Source-specific restrictions on external measurements still apply. |

For the full sensitivity work use the [panel procedure](../fire/README.md) and [bed procedure](../stir/README.md), with Bash and NumPy. The offline viewer comparison in [Lab studies](../labs/studies/README.md) checks the packaged datasets against generated output. CI checks the original test catalogue and summary replays. See [the workflow](../.github/workflows/verify.yml) for the exact scope on each host.

**Portability finding.** The first macOS CI check of the original film reported a single file mismatch. With Python 3.14 versus 3.9, 1,133 of the 5,004 rows differed only in the derived body volume ratio, by at most 4.45 × 10⁻¹⁶. Python changed how `sum` accumulates floats. The recorder now adds the volume terms in the original order explicitly. The worker responses, checkpoints, reference digests and numerical tolerances were unchanged. The workflow checks these original film streams on all four runners.

## Distribution and compatibility

Core is a standalone JAR and the CLI has POSIX and Windows launchers. Supply Java 21 for both. Lab includes its own Java runtime. Keep prior experiments and use a new extraction directory. Uninstall by removing the extracted directory after saving your own data elsewhere. Remove an optional Linux launcher with `./desktop-entry remove` first. Retain normal OS security protections.

| Platform | Application evidence and limits |
|---|---|
| Apple Silicon, macOS 14+ target | Native Swift and Metal. Ad hoc signature, no Developer ID or notarisation. M2 Max, clean extraction, launch, 17 historical replays, five film endpoint checks, 57 window captures, 21 render checks and four local WebKit studies. Audio tested offline. Two window-move diagnostics during automation did not prevent successful exit. |
| Windows 11 x86-64 | Unsigned portable ZIP. Physical GeForce GTX 670 passed through to a VM, NVIDIA 475.14, OpenGL 4.6. 17 historical replays, 31 gallery views, live window automation, pause, replay, camera, inspection and procedural audio synthesis. |
| Linux x86-64 | **Experimental Lab preview** for X11 or XWayland, OpenGL 3.3, fonts, fontconfig and ALSA for audio. Debian 13, Xvfb and Mesa 25.0.7 llvmpipe, OpenGL 4.5. 17 historical replays, 31 views, live window automation and isolated desktop shortcut installation and removal. Physical GPU, manual desktop operation and speaker output unverified. |
| Linux ARM64 | Java Core and CLI. Raspberry Pi 5 tested with the new CLI catalogue and five oven observations in a low-priority Java process. No GUI package or new graphics test. [Earlier driver failure](CROSS-PLATFORM.md#driver-finding-and-next-checks) remains unresolved. |

The 11-frame diagnostic orbit at 1050 × 787 with 4× MSAA measured 75.25 fps on Windows and 0.64 fps with software GL. The Mac live 1664 × 1154 window at 12× ran 60 simulation ticks in five seconds at 48.6 presented fps during concurrent tests. These are different short workloads. They do not establish sustained performance or equivalent driver quality.

## Cinema and attribution

The [production guide](../cinema/README.md) separates Java experiments from the Apple Silicon Metal camera, editorial, graphics, sound and export paths. The [original recording](../cinema/cooking/README.md), [Fire and Ice catalogue discrepancy](../cinema/ice/README.md) and [mechanical film recordings](../stir/score/Audio.md) have separate sources and rights. No third-party music or rendered films are included. See [runtime and dependency notices](../THIRD_PARTY.md) and [release provenance](RELEASE.md).

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex. Numerical checks and faithful replay do not validate physical accuracy. Never use Gastronomica to assess food safety or suitability for consumption.
