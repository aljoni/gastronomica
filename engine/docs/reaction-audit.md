# Reaction audit · Core 0.6

> **Historical analysis.** This public summary omits the source-derived tables and dependent scoring inputs. See [data availability](history.md).

**Replaying the published heating ramps makes the early yolk prediction worse.** On six of eleven ramps the existing network connects before the experiment's corrected time origin. The dry-protein index can approach one without releasing a single gram. These findings constrain how to interpret Lab. The production reaction laws and [original negative result](material-state.md) remain unchanged.

This is retrospective analysis of previously examined data. It provides neither independent validation nor a cooking or safety endpoint. All temperatures in the diagnostics are imposed material temperatures.

## How steep is the temperature response?

Use the 60–70 °C portion of the [archived predictions](data/structure/yolk.tsv) and, for the earlier external comparison only, crossover times from [Vega and Mercadé-Prieto, Fig. 4](https://doi.org/10.1007/s11483-010-9200-1). At each integer temperature use the geometric midrange of visible times. For each series regress ln(seconds) on 1/T in kelvin with one equal weight per temperature. Multiply the fitted slope by R to describe the apparent temperature dependence of that *event*. This diagnostic includes every rate contributing to an event.

| Event | Apparent slope × R, kJ/mol | Time at 60 °C / time at 70 °C |
|---|---:|---:|
| Measured oscillatory modulus crossover | 456 | 114 |
| Model connectivity onset | 345 | 36 |
| Model half coagulation | 351 | 38 |
| Model half firmness | 344 | 36 |

Choosing each graphical extreme to minimise or maximise the observed slope gives 446–466 kJ/mol. For each point the sign of its centred reciprocal temperature determines which extreme increases the slope. This is a range over the archived marker intervals only. It excludes plot calibration errors, overlapping points and sampling variation. The [authors](https://doi.org/10.1007/s11483-010-9200-1) obtained 469 ± 13 kJ/mol (95% CI) using their broader dataset. Differences in coverage and weighting preclude direct reproduction from our subset.

The onset is about 9.4 times early at 60 °C and 3.0 times early at 70 °C. Multiplying all predicted times by a constant preserves the slope and cannot reconcile both. [Structure](../core/src/main/java/org/gastronomica/Structure.java) treats all protein in this yolk definition as susceptible, shifts an [ovalbumin unfolding law](https://pmc.ncbi.nlm.nih.gov/articles/PMC2366979/) by 12 °C, then applies a concentration-dependent aggregation step. From 60 to 70 °C the unfolding rate increases by roughly 68× while the aggregation rate increases by only 1.36×. The network threshold here requires 0.075 / 0.168 ≈ 45% aggregation at constant wet mass. Alternative readouts of that same trajectory remain too early and too shallow. These data alone cannot isolate the error in each step.

## Does warm-up explain the discrepancy?

The published experiment used mixed fresh yolk, an oil cover and a rheometer at 1 Hz and 0.1% strain. It subtracted the time needed to reach **one degree below** the target. To test the direction of the discrepancy, impose their nominal programs from [pp. 153–154](https://doi.org/10.1007/s11483-010-9200-1) on the unmodified Core reaction step, starting at 25 °C.

| Target °C | Up to 60 °C, K/min | Then to target, K/min |
|---|---:|---:|
| 60–62 | 2.0 | 2.0 |
| 63–66 | 2.3 | 0.32 |
| 67–70 | 2.9 | 0.69 |

Hold at the target when reached. Assume uniform temperature, unchanged composition, no evaporation, no dry dose and perfect tracking of the commanded ramp. This isolates temperature history from heat transport. The script uses midpoint temperatures and takes the first positive connectivity at a step end. Each fresh isothermal 1 s test reproduces its archived integer onset exactly. On the ramps, reducing the step from 0.25 to 0.0625 s shifts reported events by at most 0.125 s.

Negative entries in the simulated ramp table are lead times. At 65 °C the specimen connects about 1,647 s after heating begins. Its clock origin is about 1,663 s. The jump at 67 °C coincides with the change of ramp schedule. No logarithm or absolute value was applied to the signed ramp onsets. [All eleven points](../tools/reactions/ramp.tsv) and [isothermal slopes](../tools/reactions/sensitivity.tsv) retain extra digits for software comparison.

Connectivity and modulus crossover are different observables. The [2023 X-ray study](https://pmc.ncbi.nlm.nih.gov/articles/PMC10495384/) separates plasma protein network formation from higher-temperature lipoprotein aggregation and grain formation. A useful next experiment would pair calorimetry with crossover, viscosity and scattering on the same formulation and ramp. Resolve susceptible populations by constituent and matrix, estimate rates on one set of histories, then freeze predictions for other ramps and batches. A universal adjustment to protein kinetics would also disturb muscle and other systems without evidence.

## What can prolonged dry heating remove?

The script also applies [MaterialState.advance](../core/src/main/java/org/gastronomica/MaterialState.java) to one kilogram of dry protein for 9,000 s at a constant cell temperature. Water activity here is a prescribed sensitivity input to the rate law. The 0.5 case is an algebraic attenuation test, with no implied equilibrium moisture content.

| Cell °C | Index at activity 0 | Index at activity 0.5 |
|---|---:|---:|
| 184 | 0.0021 | 0.0011 |
| 220 | 0.0771 | 0.0393 |
| 240 | 0.385 | 0.216 |
| 260 | 0.924 | 0.724 |

The [exposure test](../tools/reactions/exposure.tsv) checks for unchanged mass and enthalpy in every case. The index attenuates network connectivity and supplies an optical cue. It carries no chemical yield, reaction enthalpy or oxygen balance. Once water removal slows, nonvolatile constituents can therefore approach a plateau even at high exposure. Pan temperatures and an incomplete history cannot establish local cell temperatures, reconstruct the reported 12.2 g endpoint or quantify missing volatile mass.

[Analytical pyrolysis of ovalbumin](https://www.sciencedirect.com/science/article/pii/S0165237017310598) identifies multiple products under a nitrogen ramp. [Heated yolk experiments](https://pubmed.ncbi.nlm.nih.gov/35337580/) identify lipid and protein oxidation and volatile odour compounds at much lower temperatures. These experiments do not determine mass yields or heats for prolonged mixed-material heating in air. A defensible extension needs water-corrected mass curves, oxygen uptake, gas and condensate yields, residual solids and calorimetry across atmospheres, heating rates and isothermal holds. Preserve total mass including incoming oxygen, carry vented enthalpy and reaction heat separately, and test residue conductivity before coupling back to the surface. Treat the current index as an extrapolated diagnostic throughout.

## Reproduce

From the project root with JDK 21. The package-local [audit driver](../tools/reactions/ReactionAudit.java) is compiled separately from the library. The input supplies only simulated isothermal events. The public comparison tables exclude measurement columns and measurement-derived ratios. No source files or saved results are modified by the default invocation.

```sh
./gradlew :core:classes
sh tools/reactions/run.sh
for name in ramp sensitivity exposure; do
  diff -u "tools/reactions/$name.tsv" "build/reactions/$name.tsv"
done
```
