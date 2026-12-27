# What moved above the rim?

**British Kitchen VII · Research checkpoint**

The most dramatic motion in this calculation came from the base lifting. An elevated top by itself tells us very little about expansion or failure. In the reference release **30.14 mm** of the **35.16 mm** increase in area-mean top elevation came from the bottom pieces leaving the floor. Internal gaps contributed **5.02 mm**. The condensed pieces did not thicken.

[Equations and limitations](Model.md) · [Physical evidence](Evidence.md) · [Measurement sheets](measurement/README.md) · [Kitchen checkpoints](Restart.md) · [Reconstruct the images](render/README.md) · [Phase VI](../vi/README.md)

## Read two clocks

The [thermal control](../vi/ConnectedStudy.java) starts with 40 g of flour, egg and milk, uses a 64 mm bore and a 30 mm rim, and bakes under a 210 °C programme. Keep the [ingredient settings](../iii/ExpansionStudy.java), [separation settings](../iv/SeparationStudy.java), [spatial configuration](../v/SpatialStudy.java) and [reference history](../vi/README.md) together. The matched second arm opens the oven from 480 to 500 s. Both cool from 1,200 to 1,500 s. Nothing about the release changes these histories.

At selected ages, launch separate, ten-millisecond experiments. Freeze the thermal state, remove the Phase VI gap restraint and start the condensed pieces from rest. Measure what can carry load, where pressure does work and which pieces lose a continuous bond path. At oven removal the original calculation gives **zero side contact**, 14 pieces with ten internal slits and 12 candidate neighbouring bonds. The highest small piece, body 3, already lacks a bonded path to the base. Body 1, the heaviest central piece, initially has a path to its original basal piece, body 0. Both pieces can move. A bond to a lifting base is different from support by the tin.

The full-area projection gives 96.899 N upwards on the material above the basal slits and 0.298 N weight. The [original conditional calculation](../vi/Support.md) required 167 kPa averaged over a possible 577 mm² bridge. Even the reference 1 kPa trial strength would provide at most 0.577 N through that cut. The reduced spring between neighbouring pieces is initially unloaded. It transfers shear as the pieces slip and carries equal and opposite forces. Only the base stop, gravity and any declared external fixture can change total axial momentum. A pressure pair cannot accelerate the whole assembly in isolation. No axial hold-down or height cap is present.

## Results at removal

All rows start from the same geometry. Heights are measured from the physical floor. Maximum height was 27.63 mm at launch. The times below use the first resolved step with a failed bond or a crossing. The [events](reference/events.csv), [paths to basal material](reference/topology.csv) and raw paths.csv separate these events.

| Test | First failed bond (ms) | First top above rim (ms) | Highest point at 10 ms (mm) | Failed of 12 | Kinetic energy (J) |
|---|---:|---:|---:|---:|---:|
| Sealed to oven, communicating inside | 0.40 | 0.96 | 80.66 | 4 | 0.2694 |
| Only exposed slits vent | 0.40 | 0.96 | 79.54 | 5 | 0.2577 |
| All slits have a vent | 0.61 | 2.64 | 36.75 | 4 | 0.00664 |
| Stiff, high strength | none | 0.97 | 55.04 | 0 | 0.1267 |
| Zero pressure area | none | none | 27.14 | 0 | 0.000051 |
| Isolated gas, no heat supply | 0.40 | 0.97 | 72.66 | 5 | 0.1902 |

The high-strength case keeps the bond path between bodies 1 and 0 while all four basal pieces lift. In the nominal case the path fails by 0.40 ms. The central underside clears the floor by 45.62 mm at 10 ms. The largest individual displacement is 53.56 mm. These are extreme free motions of a constrained mechanical model. Once material leaves the tin, neither the assumed seal nor fixed radial guidance is established. The unmeasured openings may vent much earlier. Only venting after the geometric exposure criterion is met leaves much of the impulse intact. Lowering the pressure area to 25% delays rim crossing to 1.94 ms but still yields 0.283 J kinetic energy at 10 ms. A fixed initial gas inventory can act through a longer stroke. Simply multiplying the force by an area fraction without changing swept volume would give a different energy budget.

## Where did the energy come from?

The active chambers start with 35.17 mL of gas. Using the [per-chamber inventories](reference/availability.csv), separate isothermal reservoirs have 0.29446 J of ideal net work available. The insulated ideal-gas reference is 0.20893 J. These comparisons assume unconstrained approach to ambient pressure without phase change. They are not bounds for all open or heated systems.

In the nominal test the assumed thermal baths supplied 1.928 J and the ambient displacement cost 1.637 J. Endpoint gauge work was 0.28490 J, including 0.26942 J of final kinetic energy. The rest went into gravity, stored deformation and dissipation. The separate work quadrature difference was about 0.00597 J. In the isolated insulated run the bath supplied zero. Endpoint gauge work was 0.20342 J, and the coldest sampled gas reached 68.2 °C. Supersaturation and condensation could matter. The isothermal kinetic energy exceeds the insulated reference. We have demonstrated a consistent **conditional** energy source, without demonstrating that the heat, pressure or seal actually exists. Neither the projected area nor the inherited high pressure is a measured force.

## Numerical limits

The nominal hypothesis uses a 15 kPa modulus scale times local setting, a 1 kPa mean shear limit, a 10 µs step, 500 s⁻¹ paired exchange and no external vent. Vent probes use 5,000 s⁻¹. The stiff challenge uses 300 kPa for both modulus and nominal strength. These are declared challenges. The [protocol](ReleaseStudy.java) also varies strength and modulus independently, isolates chambers and tests zero bonding. The material data cannot identify a hot rupture law.

* The [80 benchmark observations](reference/bench.csv) include analytic free fall and first-order position error, unilateral settlement, a supported weight, piston equilibrium, exponential pressure decay, signed tensile, compressive and shear forces, impulse, pressure-driven failure and energy accounting. The [integrated audit](reference/audit.txt) checks 928 observations from 232 release tests. The ancillary 13 time histories branch separately at removal.
* [Seven matched thermal grids](reference/pairs.csv) vary one of ring count (2, 4, 8), depth cells (8, 16, 32) and thermal Hz (2, 4, 8) around 4 × 16 at 4 Hz. All seven opened arms have lower mean tops at 500 s. Both signs occur at 600 s. At removal, the uninterrupted mean at +10 ms spans 37.55 to 68.07 mm. The door effect then spans −0.620 to +0.056 mm. At 1,500 s the reference pair starts at 10.47 and 10.49 mm. This comparison cannot establish a physical collapse.
* Reducing the release step from 40 to 2.5 µs changes the maximum top at removal +10 ms from 79.65 to 80.94 mm. The first central disconnect stays near 0.40 ms. Failures at 40, 20, 10, 5 and 2.5 µs number 4, 4, 4, 5 and 6. The late sequence and instantaneous support state have **not converged**. Peak slip in the event table is sampled. The 512-sweep budget failed on ten intervals in four cooled cases, all preserved in [limits.csv](reference/limits.csv). Retrying with the same tolerance required up to 1,085 sweeps. A failed advance leaves its input intact.
* The largest applied-versus-recorded pressure residual is below 0.000001 Pa. This checks the discrete endpoint accounting only. The largest fixed-volume exchange change is about 2.39 kPa in this study. It is a different quantity from the historical 2.21 kPa timing discrepancy. No correction to the Phase VI historical record is implied.
* The published water-batter comparison remains unresolved. Phase VI gained 8.15 mm against a figure reading near 43 mm at 600 s. A mechanical release cannot be counted as another prediction of bake expansion. [Apparatus differences, original paper and uncertainty](Evidence.md).

## Reproduce

From the repository root with JDK 21 and Python 3.9+, use new output paths. No downloads or graphical renderer are needed for the numerical study.

~~~sh
python3 -B kitchen/vii/run.py ../vii-results
python3 -B kitchen/vii/compare.py ../vii-results
(cd engine && ./gradlew build :cli:installDist)
python3 -B kitchen/vii/restart_check.py ../vii-results/kitchen --cli engine/cli/build/install/gastronomica/bin/gastronomica
~~~

The first two commands cover the benchmark, sensitivity grid, matched interventions, load paths, budget checks and two-process kitchen study. The Gradle build may fetch its ordinary dependencies. To regenerate the complete diagnostic atlas and offline inspector, also run

~~~sh
python3 -B kitchen/v/run.py ../v-results
python3 -B kitchen/vi/run.py ../vi-results
python3 -B kitchen/v/compare.py ../v-results
python3 -B kitchen/vi/compare.py ../vi-results
python3 -IB kitchen/vii/render/challenge.py ../vi-results ../vii-results
python3 -IB kitchen/vii/render/render.py ../v-results ../vi-results ../vii-results ../vii-stills
python3 -IB kitchen/vii/render/compare.py ../vi-results ../vii-results ../vii-alternatives
~~~

Open ../vii-stills/Inspector.html locally. The images revolve the recorded cylindrical sections without invented texture or smoothing. Compare the alternatives at fixed physical scale. Font and rasterisation differences can change image bytes. The numerical tables and manifests are the primary record. Current verification covers Apple Silicon macOS 27.2, JDK 21.0.13.1 and Python 3.9.6. This is a research branch, with no new cross-platform release.

**Next priority.** Measure simultaneous pressure, actual pressure-bearing area, underside motion, leakage and hot ligament failure. Develop coupled thermal, gas and radial mechanics with an explicit test for losing the seal. A useful next benchmark is the release of a specimen with a measured slit, known stop, instrumented pressure and independently characterised support. The present results support diagnostics and experiment design. A continuous, physically validated rise and collapse trajectory remains unavailable.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Apache 2.0. Experimental research only. Never use this simulation to assess food safety or suitability for consumption.
