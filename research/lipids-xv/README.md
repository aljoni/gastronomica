# Breaking Free
### Gastronomica · Lipids XV

[**Download the offline laboratory**](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xv/research/lipids-xv/downloads/Breaking-Free.zip) · [Checksum](downloads/SHA256SUMS) · [Open the lab](lab/Start.txt) · [Controls and scales](lab/BreakingFree.md) · [Twenty findings](Verification.md)

![The four-sided source at 210 simulated seconds](plates/Island-5.8.png)

**Can the material surround itself?** On a heated square plate the open specimen supplied all four sides. Its sealed twin held on to its melt. When we allowed supply on one side alone and later closed it, the film moved along the flanks but left the far face effectively dry. Those are two different routes to a similar-looking picture.

This is a synthetic three-dimensional material on a conducting sheet with a depth-averaged receiving layer. The footprint can change. Four families of possible paths are prescribed. Their rates, timing and accumulated inventory are calculated. There is no coupled wetting law, under-body film or validation as real butter. The standalone lab runs independently of the public Studio application.

## At the bench

Extract the complete ZIP. Use a JDK 21 on your path. From that folder run `sh Explore.command` on macOS or Linux, or `Explore.cmd` in Windows Command Prompt. No network or graphics package is required for the calculations. Desktop testing used Apple Silicon.

1. **Open** Island.gisle to calculate the opening pair. Press **Play** at the end to rewind. At 210 s switch between **Release**, **Film depth** and **Open area**. Click a column to compare both histories.
2. Open Turn.gisle. Seek to 250 s, change the second tilt and choose **Branch B here**. Reopen a saved .gisland to inspect full states offline. **CSV** exports histories. **Cells** exports a single comparison with geometry.
3. Use **Camera** with the matching .mshot. **Inspect** returns to the scientific observation. A 60 fps render holds 2 or 4 second observations. The lighting and camera have no effect on the calculation.

| [Access on one or four sides](lab/Gate.gisle) | [Reverse the incline](lab/Turn.gisle) |
|---|---|
| ![Edge access comparison](plates/Gate-2.png) | ![Tilt comparison](plates/Turn-7.png) |
| [Reheat the deposit](lab/Again.gisle) | [Change the plate heating](lab/Gradient.gisle) |
| ![Reheating comparison](plates/Again-7.png) | ![Plate field](plates/Gradient-3.png) |

## Reproduce the research

From the repository root with JDK 21, Python 3.9+ standard library and a POSIX shell, choose a **new** output path for each invocation. The following keeps generated results outside the checkout.

```sh
cd research/lipids-xv
out="$PWD/../../../breaking-free-results"
sh run.sh "$out"
# Alternatively, include the longer tracer, obstacle, passage and refinement studies
sh run.sh "$out-extended" extended
```

The first command checks the kit, compiles with warnings as errors, tests rollback and a fresh-process restart, computes 12 pairs, runs independent reconstruction, checks [24 numerical hashes](results.sha256), reproduces the capillary tables and renders five UHD plates. The second also regenerates [Fronts](Fronts.csv), [Passage](Passage.csv), [Refinement](Refinement.csv) and [seven independent transport tables and a chart](trace/README.md). Allow several minutes. Typical Java heap limit 1 GiB per process. Tables and binary reference bytes were checked on Apple Silicon. Investigate any differences before accepting a new platform. The Core and CLI suites are in the [engine](../../engine) tree.

To change a physical input without replacing the original, copy lab/Island.gisle to the output directory, change the last value to 2 for twice the film viscosity and execute

```sh
java -Xmx1g -cp "$out/classes" org.gastronomica.research.IslandRun "$out/Island.gisle" "$out/Viscous"
```

The input fields are version, comparison, body axis count, observation intervals, duration (s), change index, initial bath (°C), subsequent bath (°C) or tilt (degrees), plate axis count, release factor and viscosity factor. [IslandRun](lab/IslandRun.java) specifies which interventions apply to each pair. [Sweep](Sweep.java) includes a separate twofold viscosity experiment. Compare exported quantities before assigning significance to any picture.

## Reproduce the silent sequence

With the default run above and FFmpeg with libx264 plus ffprobe on the path, use

```sh
for s in Island Gate Turn Again Gradient
do
  java -Djava.awt.headless=true -Xmx1g -cp "$out/classes" org.gastronomica.research.IslandImageCheck "$out/Examples/$s.gisland" "lab/$s.mshot"
done
bash lab/movie.sh "$out/classes" "$out/Examples" lab "$out/Breaking-Free.mp4"
```

This makes a local, editable 36 s presentation. [Shot format and timing](lab/BreakingFree.md) · [Material snapshots](lab/IslandSurface.java) · [Renderer](lab/IslandView.java) · [Frame source](lab/IslandPlate.java). Fonts and encoder versions can change pixels. Compare state identities, physical times and cell geometry independently of appearance. Original project sources and plates only. No encoded film, private Studio source, runtime or third-party data archive is distributed here.

## Read the science

* [Original questions](Plan.md), [equations and parameter provenance](Model.md), [verification, failed attempts and next tests](Verification.md).
* [Leading-label error](trace/README.md) and [why the obstacle can send more material past one section](trace/Diversion.md).
* [Primary literature and evidence limits](evidence/Evidence.md), [capillary checks](evidence/Wetting.md), [physical measurement programme](evidence/Trials.md).
* [XIV guided control](../lipids-xiv/README.md), [XIII memory](../lipids-xiii/README.md), [credits and AI assistance](Credits.txt), [licence](../../LICENSE) and [notices](../../NOTICE).
