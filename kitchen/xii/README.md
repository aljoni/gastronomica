# Where does the heat go?

**The British Kitchen · Phase XII · One chamber, two routes for water**

At 1 ms a seeded, stationary chamber gives **−4.187 kPa** gauge with finite conduction from droplets to gas and **+0.468 kPa** when they share a temperature in the exchange step. Same initial water, geometry and exchange speeds. Both calculations conserve energy and both signs survive timestep refinement. The critical uncertainty is how rapidly the released heat can enter the gas.

[Model and evidence](Model.md) · [Measurements needed](measurement/README.md) · [Trial summaries](reference/summary.csv) · [Solver stops](reference/limits.csv) · [Sensor comparison](reference/design.csv) · [Phase XI parent](https://github.com/aljoni/gastronomica/commit/55ab1d8da7695171827e7c5f7bc6d184b8eb97cb)

## Reproduce

From the repository root with Python 3.9+, JDK 21 and unused destinations, run the following. The first three commands work offline. Gradle may need a download on first use.

~~~sh
python3 -IB kitchen/xii/run.py ../xii-results
python3 -IB kitchen/xii/compare.py ../xii-results
python3 -IB kitchen/xii/inspect.py ../xii-results ../xii.html
(cd engine && ./gradlew :core:test --tests org.gastronomica.SeededChamberTest)
~~~

Open the HTML locally. Select one of 17 comparisons, seven sets of channels and three time windows. Check the inverse example below the cursor table. The inspector verifies the full manifest before embedding the samples at ten significant digits. Traces connect 50 µs observations. Use the full precision CSVs for numerical work.

[SeededChamber](../../engine/core/src/main/java/org/gastronomica/SeededChamber.java) holds the reusable law. [SeedStudy](SeedStudy.java) defines the experiments, [SeedBench](SeedBench.java) runs limiting cases, inverse matches and fresh JVM continuations. [audit.py](audit.py) checks balances, failure events and an independent transfer solution. [SHA256SUMS](reference/SHA256SUMS) covers all 16 generated outputs. Compact evidence accompanies this branch.

## An alternative to instantaneous heat sharing

Retain the two distinct [Phase XI starting clocks](../xi/README.md#two-clocks) from compartment 6 of the 210 °C, four-annulus, 16-cell, 4 Hz parent. A clamped probe begins 1 ms after oven removal, with motion reset. Initially it contains 12.1332 mg vapour and 0.24351 mg air at 73.777 °C in 19.784 cm³. Gauge pressure is −1.908 kPa. No conductive heat crosses the film boundaries in this diagnostic. Gas and film exchange water and its associated enthalpy.

Phase XI began without liquid and prescribed exchange area. Allocating 45% to suspended sites gave −106 Pa and 50% gave +250 Pa after 1 ms. Phase XII asks a different question. **Add** 0.20 mg of hypothetical water seeds to the starting inventory. Give them a finite heat capacity and track their own temperature. Let their surface area evolve as they gain and lose water. Retain common-temperature and fixed-area limits. The percentages now partition the initial area-speed product. The models have different initial water masses. The within-XII contrasts below isolate the thermal effect.

| Clamped after 1 ms at 2.5 µs steps | Gauge kPa | Gas °C | Drops °C | Film °C | Drops mg | Film mg |
|---|---:|---:|---:|---:|---:|---:|
| Frozen species | −1.908 | 73.78 | 73.78 | 73.78 | 0.200 | 0 |
| Film mass exchange only | −5.356 | 70.42 | 70.93 | 87.88 | 0.200 | 0.310 |
| Drop mass exchange only | −0.741 | 79.34 | 97.92 | 73.78 | 0.252 | 0 |
| 45%, finite | −4.419 | 75.99 | 96.49 | 88.89 | 0.253 | 0.333 |
| 45%, common | +0.177 | 98.21 | 98.22 | 89.70 | 0.417 | 0.351 |
| 50%, finite | −4.187 | 76.26 | 96.76 | 88.01 | 0.254 | 0.313 |
| 50%, common | +0.468 | 98.73 | 98.73 | 88.82 | 0.419 | 0.331 |
| 50%, finite, fixed area | −4.246 | 75.98 | 96.59 | 88.01 | 0.252 | 0.313 |
| 50%, common, fixed area | +0.112 | 96.90 | 96.91 | 88.73 | 0.404 | 0.329 |

The 50% finite trial reaches a peak droplet-to-gas temperature difference of 23.16 K. At 1 ms the droplets have conducted 102.18 mJ back to the gas. The common limit requires 469.83 mJ of inferred heat exchange. Droplet temperature also changes the vapour pressure driving condensation. The thermal assumption changes both gas energy and the water partition.

With zero droplet conduction the finite gauge result is −5.496 kPa. Even eight times nominal conductivity gives −0.918 kPa. Changing the seed inventory from 0.025 to 1.6 mg gives −5.229 to −0.945 kPa, including changes in initial energy and available area. Changing only the fixed leak aperture from 0.75 to 12 mm² gives −3.928 to −1.132 kPa. Incoming dry air raises pressure. No parameter has been estimated from physical observations.

## Two kinds of ambiguity

**An isolated pressure match can be misleading.** Use the clamped 3 mm² leak trial as a synthetic target. Disable droplet mass transfer while retaining thermal exchange. Fit only the film speed by 36 bisections on a multiplier between zero and one. With 0.625 µs steps the multiplier 0.56733162 matches gauge pressure −3205.220 Pa at 1 ms within 0.00001 Pa. The two [calculated histories](reference/alias.csv) differ by 4.57 K in gas temperature, 4.89 K at the film and 24.44 K in droplets. By 2 ms the gauge predictions are −2620 and −3600 Pa. These are held-out calculations in a synthetic inverse problem. No experiment has been fitted or validated.

**Some ambiguities remain even with complete histories.** Dividing the active fraction or its speed by eight produces identical dynamics, separately for both paths. Doubling seed radius and mass transfer speed while quadrupling gas conductivity leaves all thermal histories, masses and pressures identical. Yet geometric area halves and number falls eightfold. [Exact controls](reference/controls.csv) exercise these symmetries. [Sensor design](measurement/README.md) shows which observations could break them. Visible area alone would leave the mass-active fraction unknown.

## Axial motion is a different experiment

At oven removal after 1,200 s, isolate a chamber at rest with 14.1118 mg vapour, 0.14412 mg air, 7.3786 mm gap, 110.719 °C gas and backing, and +44.286 kPa gauge. Add the same seeds. Start the film 20 K below gas, except in the hot comparison. Unlike the clamped probes, conduction to gas and backing is enabled. The default assumes a unilateral floor, a potential 20 mm slit and two 1 kPa ties.

| Moving trial, 2.5 µs steps | Gauge at 1 ms, kPa | Base at 10 ms, mm | Gap gain, mm | Upper displacement, mm | Broken ties |
|---|---:|---:|---:|---:|---:|
| Finite exchange | +0.486 | 28.207 | 9.390 | 37.597 | 2 |
| Common limit | +2.202 | 26.991 | 11.760 | 38.751 | 2 |
| Hot film | +0.738 | 30.113 | 9.127 | 39.240 | 2 |
| No slit | +13.245 | 39.396 | 5.479 | 44.875 | 2 |
| 120 mm potential slit | −0.161 | 3.998 | 28.169 | 32.167 | 2 |
| Held base | +0.486 | 0 | 34.863 | 34.863 | 2 |
| 9.96 or 30 kPa ties | +13.264 | 39.501 | 5.129 | 44.630 | 0 |

In the finite trial **75.0%** of upper displacement is basal movement. The floor contributes 0.03154 N s. Gauge work is 61.795 mJ, kinetic energy 58.604 mJ and vented vapour 1.255 mg. The original 9.96 kPa [Phase XI near-threshold comparison](../xi/README.md#numerical-sensitivity-and-failure) changed failure outcome with step size. In this alternative the same ties survive all tested steps and both orders. This does not resolve the prior failure or establish actual strength. [All 46 failures](reference/failures.csv) in the wider grid crossed their prescribed thresholds. There is no internal solid strain, rim constraint or feedback into a continuous bake.

## Numerical boundaries

| Step µs, suspension first | Closed finite gauge at 1 ms, Pa | Closed common gauge at 1 ms, Pa | Moving finite gauge at 1 ms, Pa | Moving base at 10 ms, mm | Gap gain, mm |
|---|---:|---:|---:|---:|---:|
| 40 | −4168.13 | +435.80 | +850.86 | 26.492 | 9.891 |
| 2.5 | −4187.46 | +467.92 | +485.79 | 28.207 | 9.390 |
| 0.3125 | −4188.64 | +469.63 | +474.73 | 28.323 | 9.363 |
| 0.15625 | −4188.72 | +469.75 | +474.72 | 28.332 | 9.362 |

At 0.15625 µs with reversed order the same pressures become −4188.69, +469.85 and +474.92 Pa. In the common probe the maximum difference between force-stage and end pressure falls from 486.46 Pa at 40 µs to 2.02 Pa. The moving finite case falls from 50.50 to 0.20 Pa. First-order splitting, failure at step endpoints and delayed changes to vent area still limit motion timing.

The [conduction-only sphere benchmark](reference/radial.csv) gives volume mean 0.371111 and surface 0.367853 in normalised units at one lumped relaxation time, 185.78 µs nominal. The lumped solution gives 0.367879. With 2,048 time intervals the mean error against the radial series falls from 3.33 × 10⁻⁴ at four shells to 3.42 × 10⁻⁷ at 128. At eightfold conductivity the series mean rises to 0.392868. This check excludes latent flux. Spatial gradients during condensation remain unresolved.

**Ten integrations stopped.** The frozen-species leak pressure tends towards ambient, where the square-root flow law has a singular slope. At 40 through 2.5 µs in both orders the inherited root finder exceeded 90 trials with last accepted pressure within 0.000042 Pa of ambient. The last 2.5 µs step completed at 5.9825 ms. Finer runs complete. The near-zero pressure record suggests conditioning trouble and does not establish the exact cause. Preserve [the incomplete results](reference/limits.csv) and [deliberately rejected cooling step](reference/rejection.txt). No guard was relaxed.

## Verification and recommendation

The 177-case grid has 167 completions and 2,169,702 accepted steps including partial runs. The [audit](reference/audit.txt) covers 9,687 frames in 49 detailed histories. Across the grid the largest absolute discrepancies stay below 2 × 10⁻¹¹ J in total energy and each thermal node, 2.21 × 10⁻¹⁸ kg water, 1.40 × 10⁻¹⁹ kg dry air and 2.29 × 10⁻¹⁵ N s in guided-body momentum. Independent bisection of 21 isolated transfers agrees within 1.5 × 10⁻¹² K and 6.4 × 10⁻²² kg. Sixteen fresh-process continuations match byte for byte. Removing seeds recovers Phase X. Disabling film exchange in the clamped fixed-area common limit recovers seeded Phase XI pressure within 10⁻⁵ Pa over 2,000 steps.

**Keep one chamber.** First measure whether a suspended population exists, its initial distribution, time-resolved temperature relative to the gas, and the dry leakage curve. Then test the approximation of uniform droplet temperature with latent boundary flux and investigate vent entrainment. Resolve near-ambient solver behaviour independently of the thermal model. The earlier [expansion mismatch](../viii/measurement/README.md), [door sensitivity](../ix/README.md#sampling-the-thermal-field) and unknown hot material strength remain. There is no independent physical validation, food safety assessment or release qualification.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
