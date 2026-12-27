# Fire and Ice  ·  experimental workbench

This directory belongs to the isolated `experiment/fire-and-ice` branch based on Lab 0.5.0 at `84749a9713bcd67383f48d8b25a41330e69e8fb6`. The experiment adds package-private Java transport code and an offline Metal renderer. It does not update the shipping CLI, file format, desktop app or pinned historical JARs. Never substitute an experimental JAR for the release JAR with the same version string.

Start with the [design](Plan.md), [capability audit and equations](Cold-evidence.md), [numerical tests](verification/test-design.md) and [unaltered release checks](verification/baseline-check.md). All times in this study refer to a virtual model. No nitrogen exposure, microbial process or safety assessment is represented.

## Reproduce the experiment

Use a fresh source tree. Commands start at its root. A JDK 21, Bash and Python are sufficient for the recordings and viewer. The independent read-back audit also uses NumPy. The checked build used macOS arm64, Homebrew JDK 21.0.13.1, Gradle 9.5.0, Python 3.9.6 and NumPy 1.26.4. Do not use Python optimisation flags, since the checks use assertions.

```sh
(cd engine && bash gradlew --offline --no-daemon clean build :cli:installDist)
python3 -B fire/verification/check-baseline.py .
bash fire/record.sh
python3 -B fire/analyse.py
python3 -B fire/graphs.py fire/analysis/Comparison.html
```

Gradle requires a cached distribution and test dependencies for offline operation. Omit `--offline` for a first dependency fetch if needed. The experiment itself compiles the Java source directly and uses no network or third-party solver. `record.sh` writes to `fire/film/states`. Set `STATES` to an absolute scratch path to keep earlier recordings. Pass that directory positionally to `analyse.py` and with `--states` to `graphs.py`. The viewer checks the primary trial's specific findings and is not a general viewer for arbitrary grids or results.

The eleven-trial default includes the matched pair, two cold-start variants, an insulated lateral interface test, a fixed-geometry trial, two combined grid checks, a time refinement and two one-axis refinements. For just the primary pair, use

```sh
bash fire/record.sh control:32:40:0.25:4:1:0.5:1 split:32:40:0.25:-18:1:0.5:1
```

Each argument gives the output stem, lateral count, depth count, maximum step in seconds, right temperature in °C, lateral heat flag, volume-collapse fraction and raw field flag. `analyse.py` expects the complete default set. All Java conditions, including the matched mass, boundary schedule and activation flags, are in [Trial.java](Trial.java). The material-independent extension is implemented in [FreezeCurve](../engine/core/src/main/java/org/gastronomica/FreezeCurve.java), [FreezingPanel](../engine/core/src/main/java/org/gastronomica/FreezingPanel.java) and the opt-in path in [PorousSolver](../engine/core/src/main/java/org/gastronomica/PorousSolver.java). `Thermal` exposes the existing fusion constant to the package. A separate 2D checkpoint format was outside scope. Replay starts from the recorded design.

## Read the evidence

`states/*.csv` uses one-second rows from 0 through 780. `on` and `turned` describe the next interval. Face A touches the pan until 240 s, then face B until 480 s. The turn rotates around the lateral axis, preserving material left and right. `panC` is the prescribed reservoir, unused after removal. `contactC` and `mobile` sample the downward outer layer even off heat. `evapGps` and `dripGps` are positive outgoing grams over the preceding second. `fatG` is retained molten lipid. `lateral` and `collapse` configure the mechanisms. The rate parameter for efflux is Lab's `PanPool.DEFAULT_DRAIN_RATE`, 0.00025 per second at the reference length, giving a model diffusivity scale of 10⁻⁹ m²/s. See [drainage assumptions](../engine/docs/pool.md).

`L_` and `R_` prefix the half inventories. Each starts with 148.4 g. Names ending in G use grams, Mg in `maillardMg` denotes milligrams, C uses degrees Celsius, Mm in `depthMm` denotes millimetres, J uses joules. The stored mass includes ice, which is a subset of total water. `iceShare` divides ice by water, `denatured` weights by protein, `brownA` and `brownB` average the cell concentration index on material faces. `midC` interpolates physical half-depth within each column before averaging laterally. The face readings are cell means. Heat and mass transfers are cumulative.

```text
massG = initial massG + condG − evapG − dripG − lipidG
HJ    = H0J + heatJ + linkJ + conversionJ − vaporJ − dripJ − lipidJ
J     = kg m² / s²
```

`heatJ` is signed boundary input, `linkJ` signed lateral input, `conversionJ` the existing sensible energy correction for chemistry, `vaporJ` net vapour enthalpy out. Gas production is zero in these runs. `latentJ` measures the change in the stored fusion contribution. Metal does not solve or modify any balance. See [analyse.py](analyse.py) for a separate ledger reconstruction and field read-back. It writes the event samples and the sensitivity table. Gaps use left minus right at the time of maximum absolute difference during the ice criterion. Empty cells in the control indicate no qualifying ice interval.

Full recordings for the pair have no header. Read `fields.txt` and use little-endian 32-bit IEEE floats with the last axis varying fastest.

```python
from pathlib import Path
import numpy as np
p = Path("fire/film/states")
names = (p / "fields.txt").read_text().strip().split(",")
cells = np.memmap(p / "split.f32", dtype="<f4", mode="r", shape=(781,32,40,20))
print(cells[780,16:,:,names.index("iceG")].sum(dtype=float))
```

Axes are elapsed second, lateral material column left to right, depth from face A to B, then property. Centre and end positions are fractions of the current column depth. Water and mobile water use total cell mass as denominator. Liquid lipid and ice shares use their respective parent constituents. The dry protein ratio uses dry mass. Gel, crust, browning, degradation, decomposition and activity are model indices. The cold activity and mobile-water readouts use the 0 °C endpoint as a proxy, with transport suppressed. `crust` is a display diagnostic based on gel, solids and estimated activity. Values in the viewer are quantised for compact offline inspection. All one-second traces are present, with 135 selected field cuts. Use the binary field export for quantitative work.

## Recreate the film

Rendering requires a Metal-capable Apple Silicon Mac, Apple command line tools, Swift, FFmpeg and FFprobe with VideoToolbox including ProRes HQ support. This production used an M2 Max, Swift 6.4.4 in Swift 5 language mode and FFmpeg 9.0.2. Start with the two recordings present, use a new output directory and allow space for seven resumable chapters plus the master and delivery. Budget 100 GB to accommodate variations in encoded size. Do not point the rebuild at an existing production archive.

```sh
export LAB="$PWD/labs/macos"
export OUT="/absolute/path/to/new-empty-render-directory"
mkdir -p "$OUT"
cd fire/film
python3 -B timeline.py
bash build.sh
bash sound/render.sh
bash cover.sh "$OUT/Fire-and-Ice-Thumbnail.jpg"
bash master.sh "$OUT"
bash delivery.sh "$OUT"
python3 -B verify.py "$OUT/Fire-and-Ice-4K60-Master.mov" "$OUT/Fire-and-Ice-4K60.mp4"
xcrun swiftc -parse-as-library -target arm64-apple-macos14.0 -module-cache-path cache Playback.swift -o cache/playback
cache/playback "$OUT/Fire-and-Ice-4K60-Master.mov" "$OUT/frames/master"
cache/playback "$OUT/Fire-and-Ice-4K60.mp4" "$OUT/frames/delivery"
```

The camera and chapter tools follow the earlier cinematic workflow. [adapt.py](film/adapt.py) derives a separate renderer from Lab's pinned geometry, renderer and Metal shader into a private cache. Seed 1845 fixes procedural detail. The 130 mm coordinate maps the numerical columns onto the cut's normalised lateral coordinates. Current column depth scales geometry and tilts normals. Material depth is reversed for a turn. The physical experiment uses an equivalent rectangle. The silhouette, marbling, edge rounding, and all variation along the unresolved axis are visual choices. A cutaway hides geometry without exposing new numerical boundaries.

Temperature and local ice divided by water feed separate diagnostic palettes. The natural branch uses the recorded layer fields and an ice-dependent scattering approximation. No ice is added for appearance. Steam intensity responds to evaporative loss. Camera focus, grain, droplets and specular appearance are illustrative. Split-screen shots use centred crops of two independently rendered views at the same tick. A straight edit bridges each change of support. The view dissolves between different field representations of a single state. Each frame selects one recorded second. Holds, time compression and camera motion run independently of transport. The time graph animates recorded values only. The browning card cites the turn explicitly while its macro shot advances.

The full deliverable is 7,200 native UHD frames over 120 s at 60/1, rendered with 4× MSAA. The finish uses a depth-based focus pass, a display look, CoreText titles and a limited-range BT.709 matrix. The intermediate scene and title buffers have finite precision. The ten-bit P210 handoff and ProRes 422 HQ master are SDR. The film is not radiometric evidence. The [procedural soundtrack](film/sound/Sound.md) has no music. GPU, codec, font and OS changes can alter output bytes across machines. Numerical determinism and bit-identical hardware encodes are separate questions.

Conceived and directed by Alex Nicholson. Developed and produced with AI assistance from ChatGPT and Codex. The original release and its validation limitations remain in force.

For the original chapter cache identifier, the recordings archive retains the five byte-exact production source inputs under `verification/production-inputs/`. The source archive trims one empty line at the end of each of these files. Only the cache key depends on the extra LF. A clean rebuild creates a new set of chapters. Use fresh output paths.
