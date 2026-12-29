# Beneath the Surface · Lipids XVI

**Who carries the weight when the pump stops?**

![Pressure from below during closure](plates/Pulse-601.png)

At 13.05 seconds both ports read zero gauge pressure. The centre of the channel still supports the guided body. The gap is closing and viscous liquid must escape. Wait a little longer and the rails carry the load, even though the slit remains full.

[**Download the standalone laboratory**](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xvi/research/lipids-xvi/downloads/Beneath-the-Surface.zip) · [Instructions](lab/Start.txt) · [Checksum](downloads/SHA256SUMS) · [Experiment and shot editor](lab/Guide.md) · [Core](../../engine/core/src/main/java/org/gastronomica/Clearance.java)

Extract the source kit. Use a desktop JDK 21. Run `sh Explore.command` from the extracted folder on macOS or Linux, or Explore.cmd on Windows. The calculations and playback run locally. No Studio installation is needed. For separate scientific studies and full qualification use this repository branch.

## A controlled comparison

The guided body weighs 70.632 mN. The pump raises the inlet pressure at 2 s. Select **Keep feed** to return to 12 s and cool the base with the pressure still applied. Compare the two histories at 15 s. The base temperature is the same. The lift differs by 140 µm. The white probe selects an axial cell. Choose BELOW to look up through a diagnostic surface, SECTION for a cutaway, or OUTSIDE for the guided body.

| [Section through the fed slit](plates/Pulse-418.png) | [After continued supply during cooling](plates/Keep-180.png) | [Origin during reversal](plates/Reverse-150.png) |
|---|---|---|
| ![Pressure](plates/Pulse-418.png) | ![Liquid temperature](plates/Keep-180.png) | ![Left-feed mass fraction](plates/Reverse-150.png) |

These are orthographic projections of one-dimensional synthetic calculations. The gap and stops are shown at 22× vertical scale in section and exterior views. The horizontal footprint is fixed here. Hardware and lighting are illustrative. Local origin fractions are grid-sensitive. Neither a physical validation of this apparatus nor a free-melting culinary material is claimed.

## Evidence and counterexamples

* [Equations, parameters and validity](Model.md) · [Qualification and negative results](Verification.md) · [Analytical load and drainage checks](References.md).
* [Independent measurements](evidence/Evidence.md) · [Transparent-plate validation proposal](evidence/Protocol.md) · [Wetting, pinning, entry and film tests](evidence/README.md).
* [Thermal paths and through-depth error](thermal/README.md) · [Separate elastic shape and sliding tests](mechanics/README.md) · [Two finite reservoirs](Headers.csv).
* [Why a smaller detector saw enclosure sooner](enclosure/README.md) · [What the sharp and smooth tracer tests missed](trace/README.md) · [XV exclusion control](../lipids-xv/README.md).

## Calculate from source

From this directory supply a **new** output directory. JDK 21 and Python 3.9+ standard library suffice. The extended option adds the XV-based resolution and tracer studies.

```sh
sh run.sh output extended
(cd output && shasum -a 256 -c ../results.sha256)
java -Xmx1g -cp output/classes org.gastronomica.research.GapLab
```

To make a new intervention, edit a copy of [Pulse](lab/Pulse.slit). The following example restores tick 240 from the original binary journal and computes the new future. Its output matches a fresh calculation from [Keep](lab/Keep.slit). The full script also tests a restart between interventions.

```sh
java -Xmx1g -cp output/classes org.gastronomica.research.GapRun lab/Keep.slit alternative output/Examples/Pulse.gap 240
cmp output/Examples/Keep.gap alternative/history.gap
```

## Reproduce the silent sequence

```sh
bash lab/movie.sh output/classes output/Examples lab Beneath.mp4
```

Use a local FFmpeg with libx264 and ffprobe. This writes a new silent 3840 × 2160 movie at 60 fps. The [Pulse](lab/Pulse.mshot), [Reverse](lab/Reverse.mshot) and [Keep](lab/Keep.mshot) projects contribute 840, 420 and 360 frames respectively. [Mapping and reproducibility](lab/Guide.md) describe the camera, diagnostic colours, projection and held scientific samples. Only source, inputs and stills are distributed here.

[Credits and AI assistance](Credits.txt) · [Licence](../../LICENSE) · [Notices](../../NOTICE)
