# The finite bridge laboratory

**30 December 2026 · R2 · [GS-2026-003](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-003)**
The [original RATE legend](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/lab/DoseView.java#L167) rounded the upper limit to 2 × mean. The colour scale has always saturated at **1.6 × mean**. The calculation, probe values and conclusions are unchanged.

RATE compares each equal-thickness layer’s radial flow density with the depth mean. Halfway along the scale means 0.8 × mean. Read the probe for values at or beyond saturation. The display shows zero when the gap stops closing. The number after the time is the observation tick, starting at zero. One tick spans 0.05 s.

Open the extracted directory with a desktop JDK 21 on the path. Use `sh Explore.command` on macOS or Linux or `Explore.cmd` on Windows. The launchers compile the included Java sources into a new temporary directory. This is a separate offline research instrument. The calculation and software were developed with AI assistance. Verification on Apple Silicon. Other platforms still need interaction checks.

### First five minutes

1. Watch the opening section. A 39 µL liquid bridge touches both plates. Its centre supports the highest gauge pressure. The front expands as the plate descends. Only after the front reaches the edge does the weighed collector receive anything.
2. Choose **Cool at 3 s** and press **Play**. At 15 s the current, cooler branch is still closing. The previous one rests on stops. **Previous** toggles the second view. Tick 300 is the same physical instant in each. Use ¼× to 12×, Rewind or the timeline. Screen updates can lag on slower systems.
3. **Safflower preset** starts a new standard warm run. For an isolated comparison open Olive.dose first. Tick **Previous** after the substitution. Both must share observation count and depth resolution. These are *viscosity substitutions*, with common synthetic density, conductivity, heat capacity, geometry and thermal history. No brand, phase, flavour, culinary suitability or safety inference.
4. **Experiment** edits a fresh run. **Branch** reuses a complete earlier state at the cursor. Keep the apparatus and all earlier interventions identical. New input takes effect from that tick. The last two runs stay in memory. Save important histories to new files before proceeding. Cancel leaves the completed history available.
5. Save creates a .bridge binary with checksum, inputs, event marks, budgets and complete states at 20 Hz. Open verifies a full replay before accepting it. Inputs exports .dose, Balance exports totals and Slices exports fields. Choose new names. Opening a text experiment calculates it. A checksum detects accidental changes and does not authenticate the sender. Use trusted files.

### Units and limits

The first row is DOSE1, a label (1–24 letters, digits, hyphen or underscore), layer count, stop height m, initial height m, liquid volume m³, initial temperature °C, lower thermal resistance m² K/W, lid capacity J/K, three dynamic viscosities in Pa s, and substeps per 50 ms. Following rows give increasing absolute end ticks, closing force N, and base °C. Avoid exact domain edges when adding heat. Try replacing 3.9e-8 by 3.0e-8. A dry test requires the stops already engaged.

Olive, Canola and Safflower use selected stress slope values converted to Pa s from [Fasina & Colley (2008), Table 1](https://doi.org/10.1080/10942910701586273) at 35, 50 and 65 °C. Concentric cylinders, supermarket samples, duplicate sweeps, 1–100 per second. No sample-specific uncertainty transferred. Piecewise log interpolation between these temperatures is an assumption. The Newtonian law extends down to zero shear. Values above 100 per second are sensitivity only. A triple of **equal** entries declares a synthetic constant law with 0–80 °C test domain. No handling of emulsions, freezing, interfacial tension or local provenance. A stop is an ideal mechanical rail at positive gap. Elsewhere gas is vented. No force-driven separation. Any other label is metadata, never a source lookup.

### Reading the instrument

Section shows a diametric cut with an upper half-disc indicating pressure or the top layer. Profile shows the cut alone. Below projects the selected layer or the radial pressure through the base. Drag to adjust inclination and angular marks, scroll to magnify, reset to fit. Only the below view rotates the probe ray. The analytical field is axisymmetric. A white line or ring selects the zero-based index. Slice rows pair **two independent coordinates** at the same normalised index. Pressure samples radius from axis to wet edge. The other layer variables run from base to lid. Pressure and heat flux at each observation use the *next* intervention, with the last retained at the terminal tick. Face temperature gradients at an abrupt jump are resolution sensitive. Dry control has no liquid samples.

Pressure (Pa) uses radial samples. HEAT shows temperature in °C. VISCOSITY shows mPa s. FLUX shows bath input per wetted area in kW/m². LOSS and RATE show dimensionless through-depth distributions of viscous work and radial flow divided by their depth means, zero during rest. CSV potential shares are still computable at rest. Colours saturate at the labelled endpoints without changing numerical data. Gap, temperature, load and radius are computed. Projection, stops, diagnostic colours and vertical ×55 magnification are illustrative. No predicted optics. A finer image adds no layers.

**Shot** edits frame, tick, SECTION/BELOW/PROFILE, field, angular marks, inclination, zoom, index and caption. Use at least two increasing keys starting at frame zero. Final frame exclusive. Save and reopen .mshot against the matching history. Preview samples every third frame. Integer ticks are held, camera only interpolates between like views. Keep captions short.

### Recalculate independently

From the kit on a POSIX system with JDK 21, use new output names.

```sh
mkdir classes
javac -encoding UTF-8 --release 21 -d classes source/*.java
java -cp classes org.gastronomica.research.DoseRun Olive.dose Warm
java -cp classes org.gastronomica.research.DoseRun Cool.dose Cold Warm/history.bridge 60
java -cp classes org.gastronomica.research.DoseRun Cool.dose Direct
cmp Cold/history.bridge Direct/history.bridge
java -Xmx768m -Djava.awt.headless=true -cp classes org.gastronomica.research.DoseDeskTest Test
java -cp classes org.gastronomica.research.DosePlate Cold/history.bridge Probe.mshot 3840 120 Probe.png
```

For full comparisons see the [research branch](https://github.com/aljoni/gastronomica/tree/research/lipids-xvii/research/lipids-xvii). Exact binary comparison applies to the tested runtime. Transcendental library, fonts and rasterisation may differ. Keep the source version alongside each saved history.
