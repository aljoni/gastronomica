# Baking study · Core 0.7

**This is a simulation experiment.** In the reference run, a slab gains 31% in volume before settling near 59 mm thickness. While the top dries, its centre initially becomes wetter. The centre warms a little more after the slab leaves the tray. The expanding-column model predicts slow heating of thicker samples and often fails to reach the temperatures sought in the literature comparison. Mass and energy residuals are small for the terms represented. These checks provide no evidence of safety, edibility or predictive accuracy in a real oven.

![Simulated temperature and moisture histories and cross sections over 35 minutes of baking and 20 minutes of cooling](data/baking/profiles.svg)

The right panels use current material coordinates. The moving endpoint is the last cell centre, slightly inside the exposed face. The chart contains only [Gastronomica output](data/baking/profiles.csv). Curves connect sampled observations without fitting.

## Reproduce

Use Java 21 from the `engine` directory. The [Java driver](../tools/baking/BakeStudy.java) consumes the standalone Core JAR through its public API. The optional plotter uses only the Python 3 standard library.

```sh
./gradlew :core:jar :core:test --tests org.gastronomica.OvenTest
sh tools/baking/reproduce.sh
python3 tools/baking/profiles.py
for f in treatments.csv profiles.csv proxy.csv profiles.svg
do
  cmp "docs/data/baking/$f" "core/build/baking-study/$f"
done
# To include a fresh, machine-dependent timing run
sh tools/baking/reproduce.sh core/build/baking-timed --time
```

The [shell wrapper](../tools/baking/reproduce.sh) compiles the driver and writes under the build directory by default. An explicit output directory replaces that destination. The committed numerical CSVs and [plotter](../tools/baking/profiles.py) require no published measurement files or credentials. Exact file checks assume LF and the specified version. The extra digits support numerical regression.

## Controlled design

* [Enclosure and material equations, parameter provenance and limitations](oven.md). Inputs are 300 g total ingredients, 65% added water per flour mass, 2% salt and 1% yeast per flour mass, initially 26 °C. Knead 480 s and rest 3600 s insulated. Project the estimated bulk volume as a 45 mm slab, 40 cells. Initial spatial mass is about 299.935 g after preparation losses.
* Prescribe 210 °C air, walls and impermeable tray for 2100 s, upper face convection 12 W m⁻² K⁻¹, emissivity 0.90, water partial pressure 1200 Pa, vapour film 0.012 m/s, tray contact 35 W m⁻² K⁻¹. Then expose both faces to a 22 °C rack for 1200 s while the oven advances empty. Host calls span 1 s unless specified. There is no prescribed final rise.
* [Treatments](data/baking/treatments.csv) vary one input at a time. At equal mass, varying depth changes the footprint. At fixed depth, changing proof or hydration also changes footprint through the preparation's volume. These comparisons therefore include altered geometry, gas and water inventories.
* `centre_C` interpolates temperature at half of the **current** thickness. Moisture and network quantities near the centre use the closest cell with its index and position recorded. Coordinates start at the tray. Water is wet mass fraction, while bubble and vented CO₂ are grams. Probe temperatures use a one-sided half-cell resistance, distinct from cell averages. At insertion the probes already see the hot films while all cells start at 26 °C.
* `tray_face_J` and `upper_face_J` are cumulative sensible heat through the original material faces, including subsequent rack cooling. Vapour enthalpy is positive outward. The row at 2100 s is the last instant on the tray. The fixed scenario retains the same chemistry and gas transport but lacks mechanical setting history, shown by the empty `centre_set` field. `top_crust`, `top_browning`, `centre_set` and reaction fractions are dimensionless proxies.

### After 35 minutes in the oven

| Single change | Mass g | Height mm | Centre °C | Upper cell °C | Centre water % | Upper browning |
|---|---:|---:|---:|---:|---:|---:|
| Reference | 279.56 | 59.06 | 86.90 | 159.69 | 48.80 | 0.516 |
| 180 °C | 283.14 | 59.35 | 84.66 | 125.40 | 48.71 | 0.093 |
| 240 °C | 275.63 | 58.59 | 88.74 | 189.64 | 48.85 | 0.843 |
| 55% hydration | 279.66 | 58.20 | 88.18 | 160.44 | 45.73 | 0.514 |
| 75% hydration | 279.34 | 59.53 | 85.57 | 156.09 | 51.60 | 0.466 |
| 30 mm initial | 261.59 | 37.80 | 90.78 | 168.51 | 49.16 | 0.721 |
| 60 mm initial | 286.27 | 82.94 | 72.05 | 149.12 | 48.09 | 0.351 |
| No rest after kneading | 283.66 | 72.08 | 54.96 | 112.06 | 46.72 | 0.010 |
| 5400 s proof | 275.19 | 55.79 | 89.41 | 168.81 | 49.35 | 0.661 |
| Fixed dimensions | 276.35 | 45.00 | 88.35 | 158.29 | 48.65 | 0.526 |

**What changes.** The reference expands from 571.94 to 750.59 mL. Undissolved CO₂ increases from 0.592 to 0.798 g through additional fermentation and redistribution of retained gas. About 0.013 g of CO₂ vents after insertion. The centre thermal network proxy reaches 0.948 by 1500 s with only 0.102 of its starch gelatinised. At 2100 s the proxy approaches unity even though the gelatinisation fraction is still just 0.358. This discrepancy is important when interpreting apparent structural setting. The network concentration scales have no independent calibration for loaf mechanics.

**Cooling.** During the first minute off the tray the upper cell cools from 159.7 to 88.7 °C while the interpolated centre climbs from 86.90 to 87.15 °C. After 20 minutes, the centre reaches 60.78 °C and mass falls to 272.58 g. Near-surface moisture rises from 1.03 to 9.75% as water redistributes. The crust index falls from 0.903 to 0.340. The browning index falls slightly too because its normalisation changes with local composition. This does not establish reversal of pigment formation.

**An important counterexample.** The no-rest case finishes *taller* than the reference but at only 388 mL total volume, against 948 mL after the long proof. Holding initial depth fixed gave the denser mixture a much smaller footprint. The cold interior continues fermenting during baking and the slab has no lateral outlet for strain. Treat this strong feedback and its surprisingly low centre temperature as an unresolved model limitation. In particular, footprint changes are constrained and open pores, mechanical collapse, pressure-driven vapour movement and side heating are poorly represented or absent.

### Numerical sensitivity

| Cells | Step s | Mass g | Height mm | Centre °C | Upper cell °C | Upper probe °C | Upper browning |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 20 | 1 | 278.494 | 58.882 | 87.164 | 145.01 | 166.31 | 0.307 |
| 40 | 1 | 279.562 | 59.056 | 86.895 | 159.69 | 170.98 | 0.516 |
| 80 | 1 | 279.764 | 59.017 | 86.988 | 165.71 | 171.37 | 0.636 |
| 40 | 0.5 | 279.565 | 59.060 | 86.897 | 159.70 | 170.99 | 0.517 |
| 40 | 0.25 | 279.567 | 59.062 | 86.897 | 159.70 | 170.99 | 0.517 |

Time refinement changes this endpoint little. Grid refinement moves the sampling depth and the position of the drying layer. The outer cell and reaction proxies remain markedly sensitive, even though the two finer probe values differ by less than 0.4 °C. The centre and height are not strictly monotonic in cell count. These checks do not show an asymptotic convergence rate or bounds on physical prediction error.

Across all 182 recorded treatment rows, the largest absolute spatial ledger residuals were below 5 × 10⁻¹⁵ kg and 1.7 × 10⁻⁸ J. [OvenTest](../core/src/test/java/org/gastronomica/OvenTest.java) separately tests analytical limits, temperature and humidity controls, recovery of a moving grid, inventory preservation, independent loads and name invariance. The calculation omits elastic work and chemical reaction enthalpies.

## Literature protocol proxy

[The Kinner et al. study](https://doi.org/10.1007/s13197-020-04945-x) motivated a separate stress case. [Predictions only](data/baking/proxy.csv) retain the original rounded 700 g **input** mass proxy, water/flour = 1715/2700, the same catalogue and yeast/salt fractions as above, 480 s kneading and 2400 s proof at 30 °C. Keep all film defaults, 40 cells, 1 s steps, and 90 mm or 45 mm starting depths. Record first centre crossings at 90, 95 and 98 °C. Failure to reach the target by 5400 s is right-censored, so `reached=false` reports that final observation, never an inferred crossing time.

| Air, walls, tray | 90 mm centre at 5400 s | 45 mm centre at 5400 s | 45 mm first 90 °C | 45 mm loss at first crossing |
|---:|---:|---:|---:|---:|
| 200 °C | 74.11 °C | 90.17 °C | 4303 s | 12.82% |
| 220 °C | 75.75 °C | 90.93 °C | 2862 s | 10.01% |
| 240 °C | 77.35 °C | 91.69 °C | 2407 s | 9.48% |

See the [retrospective measurement comparison and diagnostic controls](toast-comparison.md).

Only three of eighteen target checks cross the threshold. All 90 mm trials finish below 90 °C. Their simulated heights reach 145–149 mm. The shorter sensitivity cases still miss every 95 and 98 °C target. The prescribed depths are geometric proxies. The nominal total from eight 93 g pieces is 744 g. The earlier 700 g approximation remains in this run to preserve the original predictions. The preparation, reference footprint, measured probe position, air and tray properties and omitted heat transfer through sidewalls prevent a matched-apparatus interpretation. No thermophysical parameter was selected from the final comparison outcomes.

## Computational cost

[Measured elapsed times](data/baking/performance.csv) on Apple M2 Max with 32 GiB, macOS 27.2, Homebrew OpenJDK 21.0.13.1, 256–512 MiB JVM heap. One sequential Java process ran the study, then timed each configuration using `System.nanoTime()`. Each trial covered 2100 explicit 1 s calls with no observation during timing. Preparation, initial copy, rendering, reporting, IPC and startup were excluded. Two warmups preceded five measured trials per configuration. The final CSV check value sums the seven observed terminal masses. Concurrent machine load was uncontrolled.

| Cells | Fixed median ms | Aerated median ms | Aerated range ms |
|---:|---:|---:|---:|
| 20 | 42.43 | 47.27 | 46.92–48.32 |
| 40 | 82.88 | 93.07 | 91.84–94.24 |
| 80 | 159.89 | 179.75 | 179.35–184.00 |

These runs include geometry feedback, so the comparison also reflects differing thermal histories and solver iterations. Use the fixed mode for controlled comparisons and the moving mode for investigating volume and setting. Rendering throughput, scientific accuracy and simulation throughput require separate assessments.
