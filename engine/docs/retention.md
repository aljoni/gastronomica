# CO₂ retention during long proofs

> **Historical analysis.** This public summary omits the source-derived tables and dependent scoring inputs. See [data availability](history.md).

**Version 0.2.0 improves on 0.1.0, with important remaining errors.** In 20 three-hour treatments from three independent papers, mean absolute error in the gas retention coefficient fell from **44.8 to 15.4 percentage points** with equal weight per paper. Sixteen treatments improved and four deteriorated. The new model still fails to predict absolute gas production on durum wheat and underestimates retention for many flour fractions. Use it for experiments with processing history. Do not use the coefficient as a calibrated instrument reading.

## Why 0.1.0 lost the gas

The engine used a single CO₂ mass as both all retained carbon dioxide and fully expanded, ideal gas. At each step it discarded any volume above `2.8 H V₀`, then leaked gas at `0.02 (1 − H)³ + 0.012 work` per second. H is [matrix strength](structure.md) between zero and one. V₀ is the nominal volume of non-CO₂ material. Even at H = 1 this rule capped aeration at 2.8/3.8 = 73.7%. At H ≈ 0.90 it capped it around 71.6%. Any additional CO₂ went straight to the vent as long as the ceiling stayed fixed. Less developed dough suffered a separate problem. Even with no work or pressure overload, H = 0.7 implied a loss half-time of just 21 minutes.

The following mass ledger reproduces the old [development formulation](../examples/long-proof.gastro) with 500 g flour, 325 g water, 5 g active dry yeast, three salt levels as percentages of flour, 480 s of kneading at intensity 0.9 and 180 min insulated rest at 28 °C. Generated and held include the mixing period. The three loss columns sum to the difference between generated and retained, subject to rounding.

| Salt | Generated g | Lost in mixing g | Hard overflow during rest g | Other leakage during rest g | Held g |
|---|---:|---:|---:|---:|---:|
| 0% | 7.391 | 0.236 | 3.444 | 0.702 | 3.008 |
| 1.5% | 7.011 | 0.219 | 3.079 | 0.687 | 3.025 |
| 3% | 5.992 | 0.180 | 2.130 | 0.637 | 3.044 |

In the unsalted proof, 79% of **all** losses came from hard overflow. Held gas rose from 2.41 g at 60 min to 2.97 g at 90 min, then only to 3.01 g by 180 min despite another 3.34 g of production. Miscounting dissolved gas matters, but equilibrium solubility at 28 °C permits only about 0.31 g in this mixture. That correction alone cannot explain a loss of several grams.

The old comparison also mixed observables. A rheofermentometer follows gas during its test window after mixing. Gas lost while kneading cannot enter that window. Correcting the clock alone increases the unsalted estimate from 40.7% to 41.6%. This is too small to explain the discrepancy.

## Model change

The [new closure](../core/src/main/java/org/gastronomica/GasRetention.java) uses the same fermentation and structure equations as the previous version. No recipe, cultivar, salt series, instrument ID or time threshold selects special behavior. No yield or retention coefficient was optimized against the historical endpoints.

### 1. Partition the material

`Component.CO2` continues to be **total retained mass** M in kg. Let W be liquid water in kg. The [Ben Aissa et al. solubility relation, Eq. 23](https://www.tandfonline.com/doi/pdf/10.1080/10942910903176360#page=9) gives a liquid-phase solubility coefficient. [Article and abstract](https://doi.org/10.1080/10942910903176360).

```text
K = exp(2052.3 / (273.15 + clamp(T, 0, 50)) − 18.541)     kg/(kg liquor kPa)
P = max(0, 101.325 − p_sat(T) / 1000)                     kPa
S = W K P                                                kg, zero for T ≥ 100 °C
D = min(M, S)                                            dissolved CO₂
B = M − D                                                CO₂ in bubbles
v = R (273.15 + T) / (0.04401 × 101325)                   m³/kg CO₂
Vgas = B v
V₀ = (batch mass − M) × specificVolume
aeration = Vgas / (V₀ + Vgas)
```

`p_sat` is the [water vapor estimate](thermal.md) in Pa. The measured range of the fitted relation is roughly 15–35 °C. Values at 0–50 °C include extrapolation. Liquid water substitutes for dough liquor. At higher temperatures we hold K at 50 °C and reduce the available partial pressure as water vapor rises. We neglect seed air, salting out, pressure differences, solute volume and finite transfer time. Using CO₂-rich, water-saturated gas as the limiting pressure delays expansion until the liquid budget fills. This can suppress early bubbles too strongly. On cooling or blending the equilibrium partition updates immediately. The water-only drain leaves solutes behind, including CO₂. The nominal CO₂ specific heat remains unchanged.

Only B inflates cells. Heating can move dissolved CO₂ to bubbles without adding to the production ledger. Removing a portion divides both the water and CO₂ pools proportionally. No persistent gas field or additional mass is introduced. Version 1 checkpoints are readable. Resuming an old checkpoint under 0.2.0 reinterprets the existing pool using this partition. Earlier losses cannot be recovered.

### 2. Allow newly produced gas to escape progressively

[Gas-cell imaging during proofing](https://www.sciencedirect.com/science/article/pii/S0733521012001695) and [the role of cell-wall stability](https://www.sciencedirect.com/science/article/pii/S0377025704002320) motivate increasing escape as bubbles grow and connect. [MRI observations](https://www.sciencedirect.com/science/article/pii/S0730725X03001942) give a background estimate of roughly 0.70–0.78 terminal void fraction based on three- to fourfold expansion from 10% initial gas. This conversion motivates a scale only. Another [MRI experiment](https://pubmed.ncbi.nlm.nih.gov/15884828/) observed expansion down to 0.22 g/cm³ dough density. Relative to the catalogue's approximately 0.81 mL/g nominal gas-free volume, the latter gives a gas-to-matrix volume ratio of approximately `(1/0.22)/0.81 − 1 ≈ 4.6`. [Meerts et al.](https://pure.tue.nl/ws/files/108507785/Meerts_et_al_Final_Author_Version.pdf#page=17) independently observed about 4.4-fold bulk expansion from an already aerated starting dough.

These observations set **scale**, without measuring a universal cell-opening threshold. We choose 0.70 as an illustrative start of progressive loss for full support, and 4.6 as the upper volume ratio. The implied limiting void fraction of 82.1% is near the high end, and can be too large for ordinary proofs. Different geometries, loads and flours limit transfer.

Define `d = (1 − H)³` as the previous defect index. Assume a fraction `1 − d` of the matrix can support bubbles, and let `C = (1 − d) V₀ / v` in kg. Gas starts escaping progressively at `a = (0.70 / 0.30) C` and approaches full bypass at `b = 4.6 C`. Only the bubble portion of newly generated mass is offered for capture. At fixed capacity the retained increment per offered increment is

```text
dB/dQ = 1                                  B ≤ a
dB/dQ = 1 − ((B−a)/(b−a))²                 a < B < b
dB/dQ = 0                                  B ≥ b
```

After filling to a, let `x = (B−a)/(b−a)` and `u = tanh(Qremaining/(b−a))`. Add `(b−a)u(1−x²)/(1+xu)`. This is the integrated middle branch and is invariant to partitioning a dose at fixed support. There is no division when capacity vanishes. The quadratic bypass curve is an assumed interpolation. It does not model individual cells or the measured time of first gas release.

### 3. Let finite rates govern loss of existing gas

* A decrease in support or a temperature increase can put existing bubbles above b. The excess relaxes at 0.02/s. It is never removed instantaneously by reapplying a hard ceiling. During transients the estimate can exceed the nominal limit.
* The background rate becomes `0.02 d² + 0.012 work` per second, applied exponentially to the entire retained pool. Even when all CO₂ is dissolved, this term allows loss to the atmosphere. It approximates desorption and mechanical stripping without resolving transfer at the surface. Squaring the defect index approximates an escape route requiring two connected openings. Independence is an assumption. These rate constants are inherited from 0.1.0. The change slows passive loss in intact networks. At H = 0.7 the implied passive half-time becomes about 13 hours. At H close to one the model can retain almost everything below the opening threshold, as the durum comparison illustrates. Extrapolation to overnight proofing is unwarranted.
* The difference between old mass plus production and new retained mass increments the vent ledger. This includes mechanical losses, overflow relaxation and bypass. Released gas cannot return. A liquid with no network loses unsupportable bubbles and may transiently retain dissolved gas.

The equilibrium split and strength-based closure are low-cost approximations for ordinary yeast dough near atmospheric pressure. They have no claim to predict dough rheology, gas diffusion in a specific geometry, pore-memory effects, fermentation safety or microbial viability.

## What the instrument comparison measures

[Meerts et al., section 2.3](https://pure.tue.nl/ws/files/108507785/Meerts_et_al_Final_Author_Version.pdf#page=8) describe F3 piston displacement and pressure cycles with and without soda lime. The [Chopin F4 method](https://www.iaom.org/wp-content/uploads/09chopin.pdf#page=15) defines retention as retained volume divided by total gas volume. In an isothermal interval at common pressure the volume factors cancel. Our observable is a proxy for the chamber measurement. It omits the pneumatic circuit.

```text
whole-run material fraction = (D + B) / generated since the start of mixing
apparent retained mL        = ΔB × v × 10⁶
apparent total mL           = (ΔB + Δvented) × v × 10⁶
interval coefficient (%)    = 100 ΔB / (ΔB + Δvented)
```

Compute deltas from immediately after mixing, at proof temperature. Use the interval coefficient only for positive production and expansion in a constant-temperature test with no ingredient or portion changes. A change in stored dissolved gas cannot directly inflate the chamber. The proxy neglects air displacement, instrument filters, pressure cycling and the influence of a weighted piston on structure. The old law treated all CO₂ as bubble gas.

### Historical comparison, kept separate

The original [Foods study, Fig. 9](https://www.mdpi.com/2304-8158/9/7/952) informed the salt response in 0.1.0. These development runs used generic materials and did not replicate either cultivar.

The model generated the same 7.391, 7.011 and 5.992 g across the two versions in these isothermal cases. New held masses were 5.530, 5.478 and 5.181 g, including about 0.307 g dissolved each. Low-salt retention remains low. The response to salt remains indirect through substrate use, loading and material composition. Direct ionic effects on gluten are absent.

## Independent evaluation

The [analysis plan](retention-plan.md), model and inputs were fixed before the developer opened the measured outcomes. Other readers selected methods and could see outcomes. This internal separation had no independent registration. The following is a retrospective summary.

### Published data

* **A** uses [Toumi et al. 2025, Tables 3 and 5](https://www.mdpi.com/2304-8158/14/5/860). One common-wheat control with 54% added water and 2% compressed yeast. Dough hook, 10 minutes, 28.5 °C proof. Duplicate measurements, reported SD. Retained mL is total minus released. The ingredient model cannot resolve the added brans in the other formulations.
* **B** uses [Pasqualone et al. 2019, Table 1](https://doi.org/10.1016/j.foodchem.2019.03.098), [author manuscript](https://ricerca.uniba.it/retrieve/4b31be56-a3e9-4659-8035-e0412989da9d/Pasqualone%20et%20al%20Manuscript%20and%20tables%20Food%20chemistry.pdf#page=25). All four remilled durum semolina treatments with 59.5% water, 1% compressed yeast and 0.5–2% salt. Diving arms, 17 minutes, 28.5 °C proof. Triplicates, reported SD. The four retention coefficients share a significance group.
* **D** uses [Šebestíková et al. 2023, Tables 2, 3 and 5](https://doi.org/10.1016/j.heliyon.2023.e15118), [open PDF](https://repozitar.mendelu.cz/server/api/core/bitstreams/936df591-83b0-47b2-9376-4fadc62ee56c/content#page=9). All five wheat varieties × three sieve fractions, 1.2% dry yeast, 2% salt, 6 minutes mixing and 28.5 °C proof. Flour moisture, size distribution, exact protein basis, sugar partition and mixer work remain uncertain.
* **C**, a separate sensitivity case, uses the one enzyme-free control in [Yin et al. 2024, Table 2](https://academic.oup.com/ijfst/article/59/12/9479/7932997). Its repeated appearances are the same control. The yeast form is unspecified. Triplicates use the authors' variance terminology. Total minus retained gives released volume. Additional candidate studies [Belz et al.](https://doi.org/10.3390/foods6080066) and [Beck et al.](https://doi.org/10.1002/jsfa.4575) had inconsistent or incomplete duration information and were excluded before scoring.

All primary tests used 315 g portions, 2 kg loading and 180 min. All ingredient amounts use flour basis for the recipe and wet ingredient basis for the constituent mix. Compressed yeast is mapped to active dry at 0.40 by mass with water replacement, following the [King Arthur professional guide](https://www.kingarthurbaking.com/pro/reference/yeast). Real yeast potency is unknown. Ingredient substitutions and assumptions follow the plan. Use reported coefficients instead of recomputing them after rounding. No raw replicates or covariance are available.

### Results

Mean absolute errors (MAE) and signed errors are in **percentage points**. Positive bias means overprediction. The study-weighted row averages study means, giving each paper one third of the weight. Pooling all rows would give D three quarters of the weight. Treatments from the same study share apparatus and materials.

Across the three studies, the study-weighted mean absolute error of retained volume fell from 776 to 307 mL, while the corresponding error for total volume increased from 444 to 465 mL. In a separate diagnostic we supplied observed gas loads uniformly over the interval, with no dissolution. This requires information unavailable from ingredients alone.

**The main failure is B.** The revised engine retained almost all of an underestimated gas load. Supplying measured totals reduced the retained fraction. This implicates production and loading as well as retention. It does not identify a unique cause. In particular a conversion between fresh and dry masses cannot determine strain activity, accessible sugars or gas production per second. Total apparent gas error increased overall, partly because the new model excludes dissolved mass.

**D remains systematically low.** The largest miss was D4 (KM 111-18, fine). The engine predicted 46.6% and underestimated retention. D varieties and particle sizes are projected into a single wheat network law. The 6-minute mixing protocol, actual work, flour-specific strength and gas release history need separate measurements. A positive average bias across papers masks this negative bias.

**A useful negative control.** After unblinding, we also checked a constant 84.75%, the mean of the six historical reported coefficients. It scored 5.59 points on the same study-weighted endpoint. A 100% rule scored 20.55 points. Neither rule simulates mass or processing. The narrower spread of published endpoints favors the historical mean. The improved engine still cannot claim competitive absolute coefficient prediction, or a reliable ranking of treatments. No parameters were revised to beat these comparisons.

### Which changes mattered?

This **exploratory analysis** was added after inspecting the independent results. It leaves the frozen engine, study and reported primary score unchanged. The historical diagnostic ran each combination of three changes from the beginning of mixing. All other inputs and rates are fixed. The first three numerical columns give the historical interval coefficients at 0%, 1.5% and 3% salt. The last is the same equal-study mean absolute error on the 20 independent treatments.

| Dissolution | Progressive capture | Connected leakage | 0% salt | 1.5% salt | 3% salt | Study MAE, points |
|---|---|---|---:|---:|---:|---:|
| Off | Off | Off | 41.58 | 44.10 | 52.02 | 44.77 |
| On | Off | Off | 43.93 | 46.65 | 55.30 | 46.52 |
| Off | On | Off | 69.18 | 72.08 | 79.14 | 44.49 |
| On | On | Off | 71.36 | 74.18 | 80.73 | 46.29 |
| Off | Off | On | 41.56 | 44.08 | 52.00 | 35.40 |
| On | Off | On | 43.92 | 46.64 | 55.29 | 35.31 |
| Off | On | On | 73.47 | 76.89 | 85.83 | 15.16 |
| On | On | On | 76.27 | 79.72 | 88.53 | 15.39 |

Progressive capture includes the changed expansion scale, strength dependence and finite relaxation of excess. Connected leakage changes only the passive decay term from d to d². With dissolution and the old ceiling, the ceiling applies to bubbles alone. These changes interact. In the unsalted dough the old cap erased almost all benefit of slower passive escape. Conversely, changing capture alone gave a 27.6-point gain on that dough but only a 0.28-point reduction in independent error. Both loss mechanisms had to change to obtain the large improvement across studies.

The phase split alone increased independent error. Even with both loss mechanisms updated, ignoring dissolution would have scored 0.24 point better. We retain the original design to distinguish stored CO₂ from gas volume on physical grounds. This experiment provides no evidence that instantaneous equilibrium improves the endpoint prediction. The factorial contrasts describe this simulator. They cannot identify the true microscopic escape mechanism from three-hour endpoints.

### Sensitivity

| Change from default | New study-weighted interval MAE, points |
|---|---:|
| None | 15.39 |
| 0.25 s step | 15.40 |
| 5 s step | 15.36 |
| Work intensity 0.75 | 17.54 |
| Work intensity 1.00 | 14.63 |
| Fresh conversion 0.33 | 17.84 |
| Catalogue flour throughout | 14.64 |

The assumed mixing conditions matter much more than substep refinement. On C, predictions were 76.6% interpreting yeast as fresh and 68.5% interpreting it as dry. Both were low. None of these alternatives was chosen on performance.

## Repeat the simulated preparation

Build the CLI with `./gradlew :cli:installDist` and run `cli/build/install/gastronomica/bin/gastronomica --json examples/long-proof.gastro`. This demonstrates the current gas ledger without the instrument datasets.
