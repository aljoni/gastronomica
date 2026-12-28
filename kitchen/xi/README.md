# A film, a mist, or both?

**The British Kitchen · Phase XI · One chamber with competing condensation paths**

In a clamped, supersaturated pocket, allocating 45% of a fixed exchange area to hypothetical suspended sites gives **−106 Pa** gauge after 1 ms. Allocating 50% gives **+250 Pa**. Refining the timestep preserves both signs. Even the direction of force therefore depends on unknown partitioning. The experiment does not establish which path would dominate in hot batter.

[Model and evidence](Model.md) · [Trial summaries](reference/summary.csv) · [Control checks](reference/controls.csv) · [Failed ties](reference/failures.csv) · [Area diagnostic](reference/sites.csv) · [Measurement programme](measurement/README.md) · [Phase X parent](https://github.com/aljoni/gastronomica/commit/d2330243053726cbd6b2f20dc264305c0f01f050)

## Reproduce

Use JDK 21 with java and javac on PATH and Python 3.9 or later. From the repository root choose new destinations. The numerical study, audit and inspector generation run offline. Gradle may need network access on first use.

~~~sh
python3 -IB kitchen/xi/run.py ../xi-results
python3 -IB kitchen/xi/compare.py ../xi-results
python3 -IB kitchen/xi/inspect.py ../xi-results ../xi.html
(cd engine && ./gradlew :core:test --tests org.gastronomica.MistChamberTest)
~~~

Open the resulting HTML locally. Select one of twelve comparisons, drag on a plot to inspect a sample, or change a trace to another case on the same time grid. Use the full field table for unrounded values. The inspector first verifies the source files. Keep generated HTML outside the results directory.

[MistChamber](../../engine/core/src/main/java/org/gastronomica/MistChamber.java) is a reusable Core component. [MistStudy](MistStudy.java) defines the experiments. [MistBench](MistBench.java) runs limiting controls and fresh-process continuations. [audit.py](audit.py) independently solves two fixed-volume problems and checks balances. The compact tables are included here. The [manifest](reference/SHA256SUMS) also covers the full trace and continuation records.

## Two clocks

Keep the [Phase X launches](../x/README.md#two-starting-points-two-clocks) from compartment 6 of the 210 °C, four-annulus, 16-cell, 4 Hz parent. [Phase IX reproduction](../ix/README.md#reproduce) covers the thermal projection. Both Phase XI launches start without liquid water in either reservoir.

* **Clamped probe.** The parent advances 1 ms beyond oven removal. Reset both speeds to zero and restart the clock at fixed volume, 19.784 cm³. Initially there are 12.1332 mg vapour and 0.24351 mg dry air at 73.777 °C. Gauge pressure is −1.908 kPa. The backing starts at 110.717 °C. Conductive paths and leakage are disabled for these probes. The interface starts at gas temperature except where specified.
* **Moving release.** At oven removal after 1,200 s, isolate the earlier state at rest with 14.1118 mg vapour, 0.14412 mg dry air, 7.3786 mm initial gap, 110.719 °C gas and backing, +44.286 kPa gauge. The base can leave the floor. There is no rim constraint. The two faces are rigid and can move independently. This study has no feedback into the parent bake.

All times below refer to these new clocks. Each standard trace spans 10 ms with 5 µs timesteps and 50 µs sampling. Separate forced thermal cycles use a longer clock.

## Heat destination and force

Each active path uses a provisional exchange speed of 1 m/s unless varied. One unit of effective area S is 22.633 cm², twice the original pressure area. The two-path case assigns that area **to each path**. The equal split keeps total area at S. These are alternative hypotheses about accessible exchange, without an inferred droplet population.

| Probe at 1 ms | Film area / S | Mist area / S | Gas °C | Interface °C | Film mg | Mist mg | Gauge kPa |
|---|---:|---:|---:|---:|---:|---:|---:|
| Frozen | 0 | 0 | 73.78 | 73.78 | 0 | 0 | −1.908 |
| Surface | 1 | 0 | 68.54 | 93.79 | 0.44392 | 0 | −6.948 |
| Suspended | 0 | 1 | 100.61 | 73.78 | 0 | 0.20136 | +4.026 |
| Equal split | 0.5 | 0.5 | 97.20 | 88.75 | 0.32960 | 0.19753 | +0.250 |
| Both | 1 | 1 | 98.97 | 95.31 | 0.47873 | 0.22231 | −0.775 |

Surface condensation removes vapour enthalpy from the gas, warming a separate finite interface. Suspended condensate shares thermal energy with the gas. A pressure increase is possible despite losing gas molecules. With both paths active, each influences the other's driving force. At 1 ms the film and mist latent terms are −1.098 and −0.508 J respectively, using evaporation-positive signs. Only the former represents latent energy passing between separate thermal nodes. The calculated gauge load is −0.877 N. The fixtures prevent motion.

Time matters. By 10 ms both equal split and full dual exchange give approximately −1.568 kPa. Their opposite early signs would be missed by late sampling. Starting the interface at 60 °C changes the dual 1 ms result to −2.944 kPa. A 110.717 °C interface stays dry in the same probe and gives +4.026 kPa. This changes the starting energy. It is a sensitivity test.

### Which physical interpretation fails?

For the clamped probe, reducing suspended area eightfold and reducing suspended exchange speed eightfold yield identical dynamic samples, including −4.192 kPa at 1 ms. The area and rate enter only through their product. A better pressure trace alone cannot identify either separately.

A stronger problem emerges when treating the prescribed area as literal droplet area. For identical spherical liquid drops with density 1,000 kg/m³, mass D and total area S imply radius 3D/(1,000 S) and count S/(4πr²). [Applying that geometry](reference/sites.csv) to the hot moving trial at 1 ms gives radius 0.198 µm and 4.58 billion drops. In the cooler moving trial at 0.1 ms it gives **0.351 nm** and 1.46 × 10¹⁵ drops. Bulk liquid properties and a planar saturation law have no established application at that molecular scale. At zero liquid the construction itself fails. This rules out reading the prescribed exchange area as a recovered population of pure water drops. The area remains an effective parameter. No radius, count or activation event enters the solver.

## Pressure, leakage and mechanical support

All displacements are from each trial's own start to 10 ms. The pressure column is at **1 ms**. The last column counts failed ideal ties. The moving reference uses 20 mm potential slit width and 1 kPa nominal tensile strength. These are hypotheses inherited from earlier computational tests.

| Trial | Gauge kPa | Base mm | Gap change mm | Upper displacement mm | Failed ties |
|---|---:|---:|---:|---:|---:|
| Phase X hot surface only | +0.512 | 31.391 | 7.543 | 38.934 | 2 |
| Both paths | +2.821 | 29.184 | 11.294 | 40.478 | 2 |
| Both, cold interface | +2.767 | 26.566 | 11.681 | 38.248 | 2 |
| No vent | +17.188 | 44.341 | 5.716 | 50.057 | 2 |
| 120 mm potential slit | −0.122 | 2.920 | 30.705 | 33.626 | 2 |
| Quarter loaded area | +40.637 | 0.176 | 21.012 | 21.189 | 2 |
| Held base | +2.821 | 0 | 38.276 | 38.276 | 2 |
| 30 kPa ties | +17.206 | 44.063 | 5.691 | 49.754 | 0 |

In the dual hot arm the surface stays dry. Disabling surface phase change leaves its trajectory unchanged. Maximum bulk saturation ratio falls from 2.915 in the surface-only arm to 1.314. Of 0.41664 mg entering suspension, 0.01044 mg leaves in the vent and 0.40619 mg remains. Switching off entrainment changes 1 ms pressure by only 1.08 Pa here. This difference is too small to interpret physically given the ignored liquid volume. A surface initially 20 K colder removes 1 J from the initial condition and collects 0.2880 mg before returning all of it to vapour.

Basal translation supplies **72.1%** of the hot dual upper displacement. The remaining change is entirely gap growth. Condensed-solid thickness change is exactly zero by construction. The floor supplies 0.03394 N s of upward impulse. Gauge work is 71.795 mJ, final kinetic energy 68.137 mJ and implicit damping 0.453 mJ. A fixed base instead supplies 0.03025 N s of net fixture impulse. Fixture restraint cannot establish actual cookware adhesion. A wide slit at 30.705 mm gap growth admits 36.85 cm² of potential vent area against 11.32 cm² of loaded area. Treat this run as a stress test of a conductance law.

The three clamped cycles start at the probe snapshot with heat conduction restored. Cooling at −350 W for 0.5 s precedes heating at +350 W for 0.7 s. Net energy input is 70 J. At 100 µs steps, the dual trial condenses 10.231 mg on the surface and 1.124 mg in suspension. Each reservoir re-evaporates its entire inventory. The gross totals cannot be read as simultaneous inventories. These artificial cycles exercise reversibility and limits.

## Numerical sensitivity and failure

| Step µs | Clamped dual gauge at 1 ms, Pa | Moving dual gauge at 1 ms, Pa | Base at 10 ms, mm | Gap gain at 10 ms, mm |
|---:|---:|---:|---:|---:|
| 40 | −740.96 | 2793.12 | 27.6026 | 11.4960 |
| 5 | −775.26 | 2820.96 | 29.1841 | 11.2939 |
| 1.25 | −779.18 | 2829.60 | 29.3679 | 11.2683 |
| 0.625 | −779.84 | 2835.13 | 29.4011 | 11.2658 |
| 0.3125 | −780.17 | 2833.40 | 29.4149 | 11.2614 |

The clamped series approaches a limit more smoothly than moving pressure, which changes non-monotonically as failure timing shifts. With 0.3125 µs steps the fixed-area 45% and 50% suspended trials give −103.86 and +252.61 Pa respectively. The sign bracket survives the tested refinements. It cannot establish a physical partition.

The deliberately near-threshold **9,960 Pa** test was selected from peak extension in the strong-tie series. The first tie's 15 kPa modulus and 10 mm length give 6.640 mm threshold extension. A 1.25 µs step misses failure at 6.639 mm peak. At 0.625 µs it fails at 1.835 ms. At 0.078125 µs it fails at 1.82742 ms. The second tie stays intact. The final gap gain changes from 5.746 to 1.757 mm across these runs. Preserve both outcomes. A stable total elevation could disguise different support histories. There is no spatial mesh to refine in one compartment.

## Verification boundary and recommendation

[117 completed trajectories](reference/summary.csv) span 877,000 solver steps, including 37 detailed histories with 7,437 records. [104 tie failures](reference/failures.csv) crossed their stated loads. The [solver-limit log](reference/limits.csv) is empty for this grid. The separate [oversized cooling step](reference/rejection.txt) is deliberately rejected without mutation. Maximum absolute errors across trajectories were 1.86 × 10⁻¹¹ J in total energy or less, 1.87 × 10⁻¹¹ J per thermal reservoir or less, 4.10 × 10⁻¹⁹ kg water, 3.97 × 10⁻²⁰ kg air and 4.98 × 10⁻¹³ N s in the guided-solid impulse balances. Maximum pressure mismatch stayed below 10⁻⁷ Pa.

Four surface-only controls match Phase X states at every step. The clamped suspended limit recovers Phase IX common-temperature pressure within 10⁻⁶ Pa at the three checked instants. Nine fresh-JVM continuations match terminal state bytes. The Python audit independently solves the isolated film by bisection and the isolated dual case by a two-variable Newton iteration. All twenty dual checkpoints through 1 ms agree within 10⁻⁴ Pa, 10⁻⁷ K and 10⁻¹⁴ kg per liquid store.

These checks verify calculations under specified assumptions. No physical calibration, independent validation or food safety assessment follows. The [earlier expansion mismatch](../viii/measurement/README.md) and [oven-door sensitivity](../ix/README.md#sampling-the-thermal-field) remain open. Retain one chamber. Next constrain the thermal destination and activation history independently of leakage, then test a changing suspended area against the fixed-area hypothesis. There is insufficient evidence for a second chamber or a continuous bake.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
