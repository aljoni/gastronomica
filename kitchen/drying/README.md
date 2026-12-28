# How much thickness should disappear when food dries?

**Experimental Core study · one-dimensional contact drying**

In a reconstruction of the 53 °C Lab scenario, the 2 mm white loses **99.398% of its initial water in three hours**. It still measures **1.635 mm** in the moving model. The explanation is in the geometry law. The model allows only half of the departing water volume to reduce the envelope. It spreads that contraction across all three dimensions equally. Even removing every last molecule of water in this model would leave **1.632 mm**. A longer wait cannot fix this discrepancy.

The experiment below tests what changes if a matrix resists collapse more strongly as it dries, or the cookware pins its footprint. Neither mechanism has been calibrated for egg. One version even makes the upper surface move upwards during dehydration. That failure is informative. Keep these scenarios separate from interactive kitchens and historical recordings. No food safety assessment follows.

[Core implementation](../../engine/core/src/main/java/org/gastronomica/DryingSlab.java) · [Model, evidence and open questions](Model.md) · [Tests](../../engine/core/src/test/java/org/gastronomica/DryingSlabTest.java) · [Driver](DryingStudy.java) · [Whole egg totals](reference/egg.csv) · [All trial endpoints](reference/summary.csv) · [Audit](reference/audit.txt)

## Reproduce

From the repository root, with JDK 21 on PATH and Python 3.9 or later, use a fresh destination. The numerical run has no network dependencies. Gradle may need its usual cached dependencies or network access.

~~~sh
python3 -IB kitchen/drying/run.py ../drying-results
python3 -IB kitchen/drying/compare.py ../drying-results
(cd engine && ./gradlew :core:test --tests org.gastronomica.DryingSlabTest)
~~~

The runner compiles Core and the two Java files needed for Lab parity into a temporary directory. It preserves the full time series and depth profiles locally and creates SHA-256 entries for all nine output files. The comparator requires the exact output inventory, [digests](reference/SHA256SUMS), manifest and compact references. Verification covers numerical reproducibility on the tested environment. It does not qualify a platform or establish agreement with food measurements.

## What was reproduced

The original operator's exact history was unavailable. The controlled adaptation uses [Lab's own sample and exposure classes](../../labs/macos/Engine/Experiment.java) and setup defaults, with a 53 °C prescribed pan for 10,800 s or the 184 °C default for 600 s. Both use 12 °C material, 22 °C room, contact coefficient 250 W/(m² K), top air and radiation at 25 °C, convection 10 W/(m² K), emissivity 0.9, transfer coefficient 0.008 m/s and ambient vapour 1,200 Pa. No oil, turning, tool, finite-plate warmup or independent pan control. The descriptive seed 1845 enters Lab's appearance. The column calculations have no random inputs.

| Independent region | Initial depth | Footprint | Load | Initial water |
|---|---:|---:|---:|---:|
| Thin white | 2 mm | 45 cm² | 9.360 g | 8.218 g |
| Thick white | 5 mm | 40 cm² | 20.800 g | 18.262 g |
| Yolk on 2 mm white | 15 mm | 12 cm² | 18.408 g | 9.957 g |
| Combined egg | — | 97 cm² | 48.568 g | 36.437 g |
| Carrot control | 5 mm | 40 cm² | 20.800 g | 18.262 g |

The three egg regions exchange no material, traction or heat with one another. The mixed cell at the support interface is loaded by occupied volume. Forty cells per region and one-second steps are the nominal discretisation. The [parity control](reference/lab.csv) uses successive 60 s Lab commands and a separate fresh projection advanced in one request. The twelve terminal GMST records match byte for byte across both temperatures, both inherited geometry modes and all three regions. No existing checkpoint or application needs conversion.

## What controls the final result?

The table compares **within each exposure**. The two final times differ. For equal elapsed time use the 600 s rows in the [combined record](reference/egg.csv). Area is the sum of modelled footprints in full thermal contact. No contact gaps are computed.

| Pan and time | Law | Mass g | Water g | Volume mL | Area cm² | Thin mm | Thick mm | Dome mm |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| 53 °C, 3 h | fixed | 25.90 | 13.77 | 47.00 | 97.00 | 2.00 | 5.00 | 15.00 |
| | half · Lab moving | 26.39 | 14.26 | 35.91 | 73.05 | 1.63 | 4.43 | 14.74 |
| | ideal | 26.80 | 14.67 | 25.23 | 42.58 | 0.91 | 3.72 | 14.47 |
| | free | 27.81 | 15.68 | 29.63 | 51.91 | 1.29 | 4.55 | 16.47 |
| | similar | 26.68 | 14.55 | 28.67 | 54.69 | 1.29 | 3.93 | 14.58 |
| | pinned | 22.43 | 10.30 | 25.41 | 97.00 | 0.53 | 1.64 | 13.73 |
| 184 °C, 10 min | fixed | 31.50 | 19.37 | 47.00 | 97.00 | 2.00 | 5.00 | 15.00 |
| | half · Lab moving | 29.11 | 16.98 | 37.27 | 75.04 | 1.63 | 4.58 | 14.73 |
| | ideal | 24.08 | 11.95 | 22.52 | 39.57 | 0.90 | 3.53 | 14.00 |
| | free | 29.16 | 17.03 | 30.96 | 46.03 | 1.28 | 6.05 | 22.85 |
| | similar | 26.05 | 13.92 | 28.27 | 54.99 | 1.28 | 4.00 | 14.32 |
| | pinned | 22.42 | 10.29 | 25.29 | 97.00 | 0.53 | 1.84 | 12.96 |

**Separating mechanisms.** In the slow thin white the half-collapse model leaves 4.916 mL, including 4.024 mL of estimated void. Its apparent density is only 242 kg/m³. In the trial laminate (`free`) and its pinned counterpart the final volumes are almost identical at 2.388 and 2.387 mL. Yet depths are 1.285 and 0.530 mm. A measured mass or total volume alone cannot choose between these cases. Across resistance ratios 0.01, 0.1 and 1, this thin region finishes at 0.966, 1.285 and 1.773 mm with the laminate law. These are scenario inputs, not an uncertainty interval.

**Two heating rates.** After exactly ten minutes, the thin laminate has lost 12.7% of its water at 53 °C and 99.98% at 184 °C. The three-hour white is nearly dry while its inherited coagulation index remains near zero. The rapid trial reaches roughly 160 °C mean temperature in the thin region. Neither the behaviour of the dry protein nor volatile loss at these extremes has been validated. For the thick laminate the contact, middle and upper cell volume ratios at three hours are 0.752, 0.507 and 0.311. Rapid heating gives 0.267, 0.850 and 0.458 after ten minutes. Which surface dries most is conditional on the boundary and internal transport.

**A failed interpretation.** Rapid exposure of the laminate dome reduces its volume from 18.00 to 16.22 mL while its common area falls from 12.00 to 7.10 cm². The wet middle layer keeps almost all its volume and becomes 1.69 times thicker. The resulting 22.85 mm height is a consequence of enforcing a shared flat area under differential contraction. It supplies no evidence for lifting, gas production or a real 7.85 mm rise. With the same local volume law but enforced overall geometric similarity, final depth is 14.32 mm. Changing geometry also changes subsequent heat and water loss. It would be misleading to correct this by capping the thickness on screen.

**A second composition.** The built-in carrot and white happen to start at the same 87.8% water and 1,040 kg/m³. Under the same 5 mm laminate protocol the carrot finishes at 4.523 mm slowly and 6.029 mm rapidly, close to the corresponding white results. The experiment shares transport priors, geometry assumptions and a moisture response. The small differences demonstrate limited material discrimination. No cellular collapse, membranes, pectin or fracture model was measured here.

## Verification and evidence

The [independent audit](audit.py) checks 90 completed trajectories, 6,840 samples and 9,360 cells from 234 depth profiles. Recomputed maximum absolute mass and water errors are each below 8.36 × 10⁻¹⁴ kg. The reduced thermal error stays below 7.16 × 10⁻⁹ J. The [limits file](reference/limits.csv) has no rejected trajectories in this matrix. The implausible thickening, dimensional sensitivity and constituent-volume conflicts remain scientific failures, irrespective of convergence.

[Refinement](reference/refinement.csv) compares 32 alternative runs to the 40-cell, 1 s laminate control at each recorded time. For the thin layer we cross 20, 40 and 80 cells with 1, 0.5 and 0.25 s. The thick white and dome add 20 and 80 cells at 1 and 0.5 s. Suffixes give cells and reciprocal timestep in Hz. These are the largest absolute differences over the sampled trajectories.

| Exposure | Region | Water g | Depth mm | Mean K | Top cell K |
|---|---|---:|---:|---:|---:|
| 53 °C | Thin | 0.0105 | 0.0012 | 0.209 | 0.281 |
| | Thick | 0.0253 | 0.0033 | 0.032 | 0.078 |
| | Dome | 0.0694 | 0.2084 | 0.198 | 0.222 |
| 184 °C | Thin | 0.0178 | 0.0140 | 0.853 | 1.309 |
| | Thick | 0.0598 | 0.0855 | 0.687 | 0.740 |
| | Dome | 0.0776 | 0.6684 | 1.057 | 1.113 |

Top-cell centres move on refinement. These differences are neither face-temperature errors nor bounds on unsampled events. The rapid dome ends at 22.36, 22.85 and 22.89 mm for 20, 40 and 80 cells at 1 s. Halving the step at 80 cells leaves the rounded answer at 22.89 mm. Refinement alone does not repair the constitutive assumption. Full grid convergence is unestablished.

## File guide

* `trace.csv` contains every region and law at 120 s intervals for slow drying or 10 s for rapid heating. [summary.csv](reference/summary.csv) has one terminal row per trial. The suffix `balanced` denotes a changed initial thickness described in [Model.md](Model.md).
* `low`, `mid` and `high` refer to material indices 0, floor(N/2) and N−1. The `low_J`, `mid_J` and `high_J` fields are dimensionless local volume ratios. The heat, enthalpy and energy fields ending in `_J` use joules. `water_loss` is net external water loss divided by initial water. The three local water fields are wet-basis fractions. `coagulated` is weighted by protein mass.
* `profiles.csv` contains complete through-depth states for the nominal arms at launch, first sample, midpoint, 600 s and endpoint where distinct. All positions are current coordinates. Dry weights in this file are dimensionless relative mechanical weights. Missing fields mark mechanisms absent from a control.
* [conditional.csv](reference/conditional.csv) applies prescribed homogeneous water deficits to geometry alone. [egg.csv](reference/egg.csv) sums the three egg columns and separates the net sensible and latent terms. [lab.csv](reference/lab.csv) contains the digests of the matched Lab records. The large trace and profile files are regenerated from source.
