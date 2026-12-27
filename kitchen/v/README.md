# The British Kitchen · Phase V

**A regional calculation produces greater apparent expansion. Its dependence on resolution and gas connectivity prevents a physical prediction of rise or collapse.** In the principal calculation the centre becomes higher than the wall. The code contains no target profile, rise time or door-triggered failure. A neighbouring pair of apparently joined openings can still differ in pressure by 90 kPa.

[Model](Model.md) · [Heat benchmark](Benchmark.md) · [Are the gaps connected?](Overlap.md) · [Kitchen continuation](Restart.md) · [Measurement protocol and blank forms](measurement/README.md) · [Compact data](reference) · [Prior work](../iv/README.md)

## Reproduce without a graphical application

Use a JDK 21 with java and javac on PATH, Python 3.9 or later and about 200 MB for new recordings. No packages, GPU, network or culinary assets are required after checkout. Use a fresh destination for every run. From the repository root run

~~~sh
python3 -B kitchen/v/run.py ../phase-v
python3 -B kitchen/v/compare.py ../phase-v
python3 -B kitchen/v/measurement/challenge.py ../phase-v/predictions.csv
~~~

The first command compiles Core and study drivers in temporary storage. It reuses the Phase III and IV material, apparatus and operator definitions. It runs the trials, grid, benchmark, fresh-process kitchen continuations and independent numerical checks, including 14 altered data prefixes and 31 inspector challenges. The comparison checks the exact inventory, all 27 hashes and the compact files including the manifest. The last command reports the forecast without supplying observations. Byte reproducibility is a claim about the tested environment. Preserve a mismatch for diagnosis when changing JDK or platform.

For the Java regression suite run `cd engine` then `./gradlew clean build :cli:installDist :core:moistureVerification` with the original Gradle dependencies. For all older British Kitchen controls, repeat the first two commands with v replaced by iv, iii and ii in both paths. Phase II invokes the Phase I checks. The inherited 338, 52, 14 and 20 outputs include failed comparisons and solver limits. Existing formats and study commands remain available. The [kitchen guide](Restart.md) covers the GRA1 envelope, saved branches and CLI. A prior binary cannot read a new spatial state.

### Inspect the data

Open the generated **Inspector.html** directly in a modern browser. Two views share one clock, physical scale and field range. Try these comparisons.

1. Select uninterrupted and door intervention, visit 480, 500 and 600 s and inspect pressures. The 480 s state precedes the first affected heat interval. Compare the removal at 1,200 s and the rest through 1,500 s.
2. Compare uninterrupted with the exposed slit outlet at 1,140 s. Probe ring 2, layer 15 in the interface. The aperture changes from 4.442 to 0.063 mm. The [independent overlap test](Overlap.md) explains the narrow drawing and the large opening elsewhere.
3. Inspect higher diffusion and jump to the highest dispersed gas fraction. A hatched cell marks a geometric concern. Preserve the entire trajectory, including excursions outside credible dispersed-pore behaviour.

The section mirrors computed annuli about the axis. Rectangular bands are the spatial discretisation. Their widths, heights and gap intervals come from the recorded state. Cell colours and wall marks encode estimates. The drawing cannot establish that adjacent apertures form a single cavity. Ring and layer controls start at one, CSV indices at zero. Section sampling is every 20 s and bulk traces every 5 s. Thin gaps can be subpixel and short events can fall between frames. Use the full-step counts for events.

| Data | Scope |
|---|---|
| [inputs](reference/inputs.csv), [summary](reference/summary.csv), traces.csv and fields.csv | 30 runs, 9,030 trace samples, 2,280 sections, 138,624 material cells. Summary peaks use the 5 s observations. |
| [mechanism controls](reference/attribution.csv), [analogue](reference/analogue.csv) | 40 independent 600 s integrations. Each preparation has the same admission within its own comparison. Mode column means the inherited no-bridge, no-damping law. Only its one-ring case reproduces Phase IV. |
| [steps](reference/steps.csv), grid.csv, [refinement](reference/refinement.csv), [door comparison](reference/door-grid.csv) | 128 integrations, 190,797 whole-second states. The steps table includes every accepted step in extrema, event counts and residuals, including partial runs. |
| [audit](reference/audit.txt), [grid audit](reference/grid-audit.txt), [overlap](reference/overlap.csv), [heat benchmark](reference/benchmark.csv) | Sampled field reconstruction, admission and volume tests, grid checks, geometric intersections and isolated diffusion. |
| kitchen, [restart audit](reference/kitchen/audit.txt) | Five whole-kitchen frames and three time series. Fresh-process restart at 480 s and 700 s on the same configured clock. |
| [predictions](reference/predictions.csv), [hashes](reference/SHA256SUMS) | Purely numerical predictions for two oven histories. Nine blank worksheets in the measurement directory are separate from all simulated results. |

## Principal experiment

Use 10 g wheat flour, 14 g whole egg and 16 g whole milk at 20 °C. Stir under the inherited insulated effort input for 60 s and rest for 540 s. Impose 3.5% gas by volume as an unmeasured input. No inferred aeration from the historical constituent volume discrepancy. A cylindrical tin has a 64 mm internal diameter, 30 mm rim and 21 J/K capacity. After 1,800 s preheat at a 210 °C target and a 10 s loading interval the computed tin starts at 213.694 °C and chamber air at 116.801 °C. The occupied cup follows that simulated climate. The door intervention lasts from 480 to 500 s. At 1,200 s change exposure to 20 °C room air, retaining the tin and its contents. The main grid uses four rings, 16 layers each, four damage bands per ring and 0.25 s steps.

Equivalent depth is volume divided by the original bore area, including the computed gaps. A height against the wall, a camera silhouette and this area mean are different observables.

| Model and intervention | 600 s (mm) | Sampled peak (mm) | 1,200 s (mm) | 1,500 s (mm) |
|---|---:|---:|---:|---:|
| [III, uninterrupted](../iii/reference/summary.csv) | 12.627 | 13.178 | 11.468 | 9.666 |
| [IV, uninterrupted](../iv/reference/summary.csv) | 12.511 | 12.745 | 11.811 | 10.180 |
| V, uninterrupted | 20.028 | 24.027 | 21.651 | 10.422 |
| V, oven opened | 19.924 | 23.855 | 21.795 | 10.468 |
| V, fixed ring areas | 18.317 | 19.244 | 17.693 | 9.943 |
| V, no radial transfer | 21.975 | 24.633 | 23.504 | 10.562 |
| V, extra exposed outlet | 20.028 | 21.756 | 21.113 | 10.224 |

**What moved?** At removal, the uninterrupted axis is at 28.261 mm and the wall at 15.443 mm. The largest sampled interface displacement is 2.176 mm. About 31.665 g remains including pore gases. The reference loses all active side contact by removal. Basal contact remains imposed. All four wall bands release and eight internal bands break over the recorded run. These are model events. Subsequent contraction of computed void space is not evidence of mechanical buckling.

**What changed relative to the column?** At 600 s depth gains above the 11.714 mm start are 0.797 mm under Phase IV, 0.793 with the new bridge and damping alone, 6.603 with four fixed rings and 8.314 with moving rings. Four moving rings with Phase IV liquid and drag settings give 8.315 mm. With radial transport disabled the gain becomes 10.261 mm. Wall heating and vent access now belong to the outer region. Interior material can retain pressure while wall bands release. The wall ring's reference fraction changes from 75% to 43.75% to 23.44% at two, four and eight rings. Detachment costs scale with wall area while releasable energy depends on material volume. Partitioning therefore also changes the active damage and vent volumes. These conditional contrasts cannot identify a unique causal coefficient.

### Published comparison and uncertainty

[Shiratori and Matsumoto, Fig. 7](https://doi.org/10.11428/jhej1951.30.231) is a development comparison with a related batter. We preserve the [earlier reading and caveats](../iii/Measurements.md). The closer analogue uses 10.5 g flour, 13.5 g egg and 6 g water. Compare the gain at 600 s in mm. The last row deliberately retains a different setpoint. Differences in apparatus, preparation, density and the observed height statistic remain unresolved. The graph-reading allowance of ±2 mm excludes biological and experimental variation.

| Model / graph °C | Graph | III | IV | V 4 × 16, 4 Hz | V 8 × 32, 8 Hz | V nominal minus graph |
|---|---:|---:|---:|---:|---:|---:|
| 150 / 150 | 10 | 0.62 | 0.81 | 2.36 | 5.44 | −7.64 |
| 200 / 200 | 43 | 0.23 | 0.53 | 8.75 | 12.49 | −34.25 |
| 240 / 250 | 59 | 0.73 | 1.02 | 10.63 | 14.16 | −48.37 |

The discrepancy narrows for all three readings, but remains large even on the finer grid. At 200 °C the fixed-area gain is 5.65 mm. The extra outlet gives 7.89 mm. A simulated increase in effective vapour diffusivity in the principal milk run gives a striking 53.01 mm depth at removal and a peak dispersed fraction of 98.84%. The remaining porous skeleton is implausibly sparse for this approximation. Retain this run as a warning. No fit, matched validation or confidence interval for real batter is available.

## Is the calculation resolved?

* **Thermal reference.** On a rigid insulated cylinder the smooth radial mode has a known solution. Joint refinement reduces RMS temperature error from 0.09655 to 0.001573 K. A fixed count of 16 steps gives 0.490 K at 32 rings. A uniform field remains unchanged. This qualifies an isolated operator along the tested refinement path.
* **Opening cycles.** At 16 layers and 2, 4 and 8 Hz the inherited single column registers 4, 13 and 2 openings. Damping alone gives 3, 11 and 2. A graded liquid bridge gives 3, 3 and 3 with or without damping. Immediate rewetting with damping gives 47, 138 and 182. In four rings the nominal counts are 8, 8 and 9, but adding proportional escape at exposed gaps gives 34, 65 and 45. At 4 Hz only 5 of those 61 closures follow an excursion reaching 0.1 mm. Every positive crossing is counted. The 0.1 mm diagnostic is applied afterwards. The sensitivity and absence of inertia argue against interpreting rapid switching as measured vibration.
* **Structural and gas assumptions.** Reducing the setting parameter from 15 to 3.75 kPa raises sampled peak depth to 26.51 mm. Increasing it to 60 kPa reduces the peak to 17.67 mm. Increasing the permeability coefficient from 10⁻¹⁶ to 10⁻¹³ m² reduces the peak to 16.15 mm. These are scenario contrasts with no probability weights. Additional outlet sensitivity and pressure jumps remain [substantial](Overlap.md).
* **Resolution.** The uninterrupted and opened arms each cover 2/4/8 rings × 8/16/32 layers × 2/4/8 Hz. Compare all common whole seconds including cooling. In refinement.csv the first three distances hold two coordinates fixed and change the third to its finest value. Joint columns compare all three against 8 × 32 at 8 Hz. For the nominal control, maximum depth differences are 3.940 mm radial, 4.470 mm axial, 0.189 mm temporal and 7.159 mm joint. No grid is treated as truth.
* **Intervention.** The 27 paired differences at 500 s are all negative, from −0.773 to −0.045 mm. At 600 s they span −0.107 to +0.396 mm. At removal they span −0.144 to +0.143 mm and after resting −0.082 to +0.110 mm. The nominal forecast for future registration at 600 s is −0.103975 mm. Neither the direction after recovery nor a collapse claim is supported.
* **Conservation.** Across the 128 integrations the maximum recorded absolute whole-body residuals are 3.93 × 10⁻¹⁶ kg or less and 8.07 × 10⁻⁷ J or less. Independent reconstruction of the 30 principal trials gives maxima of 1.775 × 10⁻¹⁶ kg and 1.591 × 10⁻⁷ J. Recorded heat enters that audit as a boundary input. Balances do not verify the forcing, deformation law or spatial convergence.
* **Failures retained.** The alternative quadratic area energy permits severe pinching. The last accepted states were 833.25 and 836 s, with local maxima of 4.316 and 3.302 **metres** before the cross-sectional area guard rejected further steps. Retrying gives the same error and unchanged saved bytes. These partial trajectories are invalid for inference. During development an earlier trial multiplied the whole rack conductance by ring count and included the slit twice in the radial thermal resistance. Those calculations were excluded and repeated after partitioning conductance and using matrix-only volume. The rack now has a separate subdivision check.

## Research decision

The current calculation can illustrate competing mechanisms, their sensitivities, and the distinction between a visible gap and a shared cavity. **It cannot yet support a predictive film of Yorkshire pudding formation.** No physical observations were supplied. No change was fitted to a target height. No final cinematic production is included.

First run the [visibility, density and boundary pilot](measurement/README.md). Later reserve independent pairs for the prospective comparison. Measure permeability and hot separation work independently if feasible. In parallel, test explicit opposing faces and connected slit control volumes against pressure equalisation, known leak and recontact problems. Use a physical length or surface-based transfer law for the released wall path. Verify convergence under nonmatching faces before inferring support, increasing dimensionality or adding new materials. A finer image cannot resolve these scientific ambiguities.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental research software under the [Apache License 2.0](../../LICENSE). No assessment of food safety or suitability for consumption.
