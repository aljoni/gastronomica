# Gastronomica · Mechanical transformation and stirring

**What changes when the same parcels repeatedly leave the plate and return on their opposite faces?** Two virtual studies compare a still bed, an intermittent sweep and a frequent sweep. The [results](Findings.md) include an egg aggregation comparison whose sign changes over time, a mince temperature contrast whose sign changes with grid depth and a large discrepancy in fat release.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex. This is experimental research software. Reproducibility and software tests cannot establish predictive accuracy, food safety or suitability for consumption.

## Where to start

| Goal | Read or open |
|---|---|
| Investigate the results | Open the accompanying **Explore.html** in a browser with JavaScript enabled. It works offline. The [findings](Findings.md) give the interpretation, numerical sensitivity and discrepancies. |
| Understand the physics | [Study plan](Plan.md) · [Mechanics and balances](Mechanics.md) · [Published evidence and protein probes](science/Literature.md) |
| Inspect the code | [Experimental fixtures](Study.java) · [Moving bed](../engine/core/src/main/java/org/gastronomica/MovingBed.java) · [Controlled interventions](Channels.java) · [Regression tests](../engine/core/src/test/java/org/gastronomica/MovingBedTest.java) |
| Reproduce the evidence | [Recorder](record.sh) · [Replay and sensitivity](verify.sh) · [Accounting audit](audit.py) · [Geometry audit](science/GeometryAudit.py) · [Viewer generator](view.py) |
| Trace a film frame to a measurement | [Visual interpretation](film/Art.md) · [Procedural sound](film/sound/Sound.md) · [Production and verification](score/Production.md) · [Separate edition audio notes](score/Audio.md) |

In the viewer, choose an experiment, drag the time slider or select a point on the graph. Choose a map field, select a parcel in any treatment and use **Plot this parcel** to follow its original material ID in all three runs. For egg, compare aggregation at the planned 120 s endpoint with the exploratory 240 s observation. For mince, inspect group size as connectivity reaches the parcel limit. A connected group can include liquid material. A warm upward face and a lifted downward face describe different cells and boundary conditions.

The Java calculation, numerical checks and browser viewer work independently of the native movie tools. These experimental fixtures live on a research branch. They do not add a released CLI command or an interactive stirring mode to Lab. The original software, the [earlier scientific investigations](../engine/docs/verification.md) and the native renderer retain their own documentation.

## Reproduction

Run the commands below from the **repository root**, in a fresh source checkout. They assume Bash, a JDK 21 on PATH, Python 3 and ordinary Unix tools. The comparison scripts use NumPy (the local geometry audit used 1.26.4). The viewer uses only the Python standard library. Java and Python readers use UTF-8. Use the Gradle Wrapper in `engine/` for JUnit. The wrapper and test dependencies require a first download or a populated cache. The recorder compiles Core directly and needs no additional Java libraries.

Use a new writable output directory. The reference set occupied roughly 400 MiB for the six full runs, another 400 MiB for replays and 91 MiB for sensitivity outputs. Allow extra space for tools, report files and tests. Movie production has separate requirements. The shell scripts change into `stir/`, so supply absolute data paths. Without `STATES` the recorder writes to `stir/film/states`. Keep the recorded inputs and regenerated trials in different directories.

```bash
set -euo pipefail
out=$(mktemp -d)
states="$out/states"
export STATES="$states"
echo "$out"
java -version
javac -version
python3 -c 'import numpy; print(numpy.__version__)'
```

### Inspect the supplied histories without rerunning the solver

Extract **Mechanical-Recordings.zip** into a new directory. Its six full histories are at the archive root, with the 18 additional summaries and companion files in `check/`. Replays are deliberately omitted because the verification compares them byte for byte. Run the following after setting `archive` to the actual ZIP path. Skip this block if generating all data from source.

```bash
unzip -q "$archive" -d "$out/supplied"
python3 stir/view.py "$out/supplied" "$out/supplied.html"
python3 stir/audit.py "$out/supplied" "$out/readback"
python3 stir/science/GeometryAudit.py "$out/supplied" > "$out/readback/GeometryAudit.csv"
```

The viewer reads the six nominal CSV and parcel streams. The balance audit additionally requires nominal depth files and the summary variants. Geometry checks use the full records including the tool and group streams. These steps create new files outside the archive.

### Build and run tests

```bash
(cd engine && bash gradlew --no-daemon build :cli:installDist)
```

The recorded clean build passed 227 Core and 48 CLI tests. See the HTML test reports under `engine/core/build/reports/tests/test/` and `engine/cli/build/reports/tests/test/`. The new moving-bed cases cover equal and reversed heat links, vertical overlap, inversion, damage with byte-preserved parcel inventories, gel junctions, material renaming, public pool parity, a seeded stress run and invalid inputs. They exercise the package-private solver. Run the study scripts separately for the scientific comparisons.

### Generate the six primary histories, replay them and vary the assumptions

```bash
bash stir/record.sh
bash stir/verify.sh
python3 stir/audit.py "$states" "$out"
python3 stir/science/GeometryAudit.py "$states" > "$out/GeometryAudit.csv"
python3 stir/view.py "$states" "$out/Explore.html"
```

The recorder launches two JVMs at a time with 512 MiB maximum heap per JVM. It writes to `STATES` and compiles Java classes under `stir/build`. Complete recording before starting verification. Verification reads each original tool CSV, solves the same initial-value problem into `replay/` and runs `cmp` on all five streams per trial. It then runs depth, pitch and paired time refinements for still and frequent cases, plus motion-only and two strain perturbations for the frequent case. The audit expects exactly 24 summary CSVs across the root and `check/`. Keep other named trials elsewhere. Run Python without optimisation so assertions remain enabled.

Expect six byte-replay confirmations, the message that matched controls, replay and sensitivity completed, and 24 balanced trials with six independent profile reconstructions. Inspect `Comparisons.csv` for observations at 0, 60, 120, 180 s and the final time, with the per-run maximum residual on each row. `GeometryAudit.csv` reports one row per primary run. Compare with the [reference geometry output](science/GeometryAudit.csv) using numerical tolerances for platform-dependent floating-point reductions. The reported differences and uncertainties are in [Findings.md](Findings.md).

### Run the channel interventions and protein checks

Use the compiled Core and Study classes from the recording step. The supplementary drivers are placed in the scratch directory.

```bash
mkdir -p "$out/classes"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror \
  -cp stir/build -d "$out/classes" stir/Channels.java stir/science/ProteinProbe.java
classpath="$out/classes:stir/build:engine/core/src/main/resources"
java -Xmx1g -cp "$classpath" org.gastronomica.Channels "$out/Channels.csv"
java -cp "$classpath" org.gastronomica.ProteinProbe > "$out/ProteinProbe.csv"
cmp stir/science/ProteinProbe.csv "$out/ProteinProbe.csv"
```

`Channels` runs both foods. It recalculates the reference trajectory and thermally replays all six arms, checking that the unmodified arm ends with byte-identical material columns and the same plate input. `Channels.csv` samples every 10 s plus the final endpoint. Its residual fields concern the food columns. Use the primary combined budgets to assess the food and receiver together. `ProteinProbe` evaluates prescribed whole-egg temperatures against independent constant-rate solutions and records a ramp and hold. See the [protocol](science/Literature.md).

On native Windows use a semicolon between Java classpath entries. The shell scripts assume a Unix classpath and Bash environment. The numerical code requires no Metal runtime. The tested movie tools use Apple Silicon and Metal.

### Run a single trial or replay an existing trajectory

```bash
bash stir/record.sh "$out/one" egg-pulse 7 6 1 .20 1 full
bash stir/record.sh "$out/again" egg-pulse 7 6 1 .20 1 full \
  "$out/one/egg-pulse-tool.csv"
cmp "$out/one/egg-pulse.f32" "$out/again/egg-pulse.f32"
```

| Positional argument | Meaning |
|---|---|
| 1–2 | Output directory and trial stem. Combine `egg` or `mince` with `-still`, `-pulse` or `-often`. The first two dash-separated tokens select the fixture and schedule. |
| 3–4 | Integer lattice radius and through-depth cell count. The reference is 7 and 6. |
| 5 | Refinement r = 1 or 2. Thermal interval is 0.1/r seconds. |
| 6 | Fractional break strain. The reference is 0.20. |
| 7 | Motion factor m = 1 or 2. Each thermal interval has 5m motion steps, so halving the thermal step also halves the motion step for fixed m. |
| 8 | `full` for all five files or `summary` for CSVs only. |
| 9 | Optional path to an original trajectory with matching timestamps, length and header. Keep the same trial stem and parameters to reproduce a run. |

## Reading the raw files

All files share a stem. A full mince history runs from 0 through 318 s and a full egg history from 0 through 240 s, including both endpoints. The Java writers use decimal seconds. Binary files have **no header**. Obtain dimensions from `count`, `levels` and the number of rows in the aggregate CSV.

| Suffix | Nominal sampling | Contents |
|---|---:|---|
| `.csv` | 10 Hz | Clock, blade observations in mm and dimensionless direction, thermal and material state, links, area, displacements, mass and energy ledgers. Read the [column writer](Study.java) and [balance definitions](Mechanics.md). |
| `-tool.csv` | 50 Hz | Every motion pose. Columns are seconds, x and z in m, unit direction x and z, clearance, width and length in m. Refinements increase this rate. |
| `-groups.csv` | 1 Hz | One row per component per second. Representative ID, count of member parcels and total grams. Group identity can change. |
| `.f32` | 10 Hz | Little-endian float32, axes [time, persistent parcel ID, 24 fields]. The [renderer contract](film/Art.md) lists every channel. |
| `-depth.f32` | 1 Hz | Little-endian float32, axes [time, persistent parcel ID, world layer from bottom up, 12 fields]. Field order below. |

The twelve depth channels are material layer index, width (mm), total mass (g), water (g), lipid (g), protein (g), temperature (°C), denatured protein fraction, aggregated protein fraction, browning cue, sensible energy (J) and Maillard sugar equivalent (mg). To follow a layer after a turnover, select the stored material layer index rather than the same world height. This example recovers the original bottom cell of the first parcel and prints its final temperature.

```bash
python3 - "$states" <<'PY'
from pathlib import Path
import sys
import numpy as np
path = Path(sys.argv[1]) / "egg-often-depth.f32"
a = np.memmap(path, dtype="<f4", mode="r").reshape(241, 187, 6, 12)
first = a[:, 0]
history = first[first[:, :, 0] == 0]
assert len(history) == 241
print(history[-1, 6])
PY
```

The offline viewer packs 10 Hz aggregate histories in float32 and shows maps, individual traces and group mass histograms at whole seconds. Parcel fields are quantised for size. The nominal grid fits the single-byte IDs used by this viewer. The 301-parcel sensitivity variant is analysed from its CSVs. Use the original files for numerical comparisons. All supplied streams are observations and reproducible inputs. No file is a complete checkpoint of the changing contact graph.
