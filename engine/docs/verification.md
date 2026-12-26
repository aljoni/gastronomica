# Historical verification of 0.4.0

The figures below describe the earlier research build. This public tree omits five proof study cases and replaces transcribed reference vectors with model checks. For current commands see [data availability](history.md). The counts in the historical table cover only listed groups.

Run `./gradlew clean build :cli:installDist` with Java 21 available to Gradle. The clean build uses `--release 21` and treats Java compiler warnings as errors. The two Gradle reports are `core/build/reports/tests/test/index.html` and `cli/build/reports/tests/test/index.html`. The test suite is deterministic and makes no network calls.

**Observed result** was 175 passed, 0 failed and 0 skipped. Test counts include parameterized rows.

| Class | Tests | What failure would indicate |
|---|---:|---|
| [IngredientsTest](../core/src/test/java/org/gastronomica/IngredientsTest.java) | 7 | Invalid composition accepted, incomplete defensive copying, incorrect units or catalogue errors |
| [ThermalTest](../core/src/test/java/org/gastronomica/ThermalTest.java) | 11 | Water property errors, phase or evaporation imbalance, unstable integration |
| [ThermalIntegrationTest](../core/src/test/java/org/gastronomica/ThermalIntegrationTest.java) | 8 | Broken enthalpy accounting across contact, dry-out, refill, extension or portion boundaries |
| [StructureTest](../core/src/test/java/org/gastronomica/StructureTest.java) | 20 | Incorrect kinetics or trend under changes in water, heat, shear, protein or oil |
| [ChemistryTest](../core/src/test/java/org/gastronomica/ChemistryTest.java) | 8 | Substrate, yield, inhibition or browning regressions |
| [GasRetentionTest](../core/src/test/java/org/gastronomica/GasRetentionTest.java) | 6 | Phase balance, capture, relaxation, splitting or checkpoint regressions |
| [MixtureTest](../core/src/test/java/org/gastronomica/MixtureTest.java) | 9 | Mutability, mass loss, cross-batch contamination, invalid states or nondeterministic concurrent execution |
| [CheckpointTest](../core/src/test/java/org/gastronomica/CheckpointTest.java) | 5 | Failed exact continuation, corruption checks, extension ordering or rollback |
| [ScenarioTest](../core/src/test/java/org/gastronomica/ScenarioTest.java) | 7 | Broken interactions, history dependence or timestep sensitivity |
| [MaterialProfilesTest](../core/src/test/java/org/gastronomica/MaterialProfilesTest.java) | 3 | Silent data fallbacks, unbalanced substitutions, lost provenance or malformed input |
| [TransportAnalyticTest](../core/src/test/java/org/gastronomica/TransportAnalyticTest.java) | 6 | Departures from slab or radial conduction and insulated diffusion series under grid or step refinement |
| [SpatialFoodTest](../core/src/test/java/org/gastronomica/SpatialFoodTest.java) | 13 | Mass, enthalpy, boundary, phase, history, checkpoint and rollback regressions |
| [SpatialScenariosTest](../core/src/test/java/org/gastronomica/SpatialScenariosTest.java) | 3 | Changes in thickness response, turning stability or layered material accounting |
| [PorousFoodTest](../core/src/test/java/org/gastronomica/PorousFoodTest.java) | 12 | Invalid material frames, broken restart, lost history, local transformation or rollback errors |
| [MoistureVerificationTest](../core/src/test/java/org/gastronomica/MoistureVerificationTest.java) | 10 | Analytical limits, phases, conservation, equilibrium, interface and grid or timestep errors |
| [ReactiveSteamTest](../core/src/test/java/org/gastronomica/ReactiveSteamTest.java) | 1 | Overpressure after sugar conversion in hot cells |
| [MainTest](../cli/src/test/java/org/gastronomica/cli/MainTest.java) | 41 | CLI validation, export or scenario execution errors |

## Porous evidence

[Verification and comparison](moisture-results.md) documents the analytical gates, reproducibility checks, legacy ablations, and new study scores. The [measured benchmark](moisture-performance.md) reports the cost of the additional equations.

## Legacy spatial evidence

[Continuum tests](analytical.md) assess mathematical correctness. [Published data](spatial-validation.md) assess transport on five material systems. [Performance and fidelity](spatial-performance.md) compares step sizes and cell counts. None establishes validity for food safety.

The spatial tests check heater input, water enthalpy, actual loss, heat storage and gas release. A constant absorbed flux applied to two initially boiling cells yields the expected vaporised mass from heat divided by latent heat. After dry-out the remaining heat raises dry material temperature. A second test nearly eliminates conduction and checks that moving water warms a cold cell in proportion to its sensible energy. The mixed-cell regression preserves original non-water matter even when more than 15% of one cell's starting mass migrates. Sixty seeded trials combine uneven exposure, cell counts and time steps.

In the 38-cell turning regression with local transforms active, the centre after 420 s changed from 56.222 °C at a 0.25 s step to 56.245 °C at 2 s. Remaining water changed from 27.506 to 27.520 g. These are regression observations, separate from the fixed passive transport evaluation. A 28 mm slab under different forcing in the [turning demo](../examples/spatial/sear.gastro) rose from 25.34 °C at its midplane after pan removal to 36.47 °C six minutes later, while stored sensible heat decreased from 39.2 to 34.9 kJ. The unturned control reached a midplane of 23.39 °C at removal. These are examples of simulated history dependence.

The demo beef contains an explicit 0.2% glucose-equivalent mass replacing an equal amount of the catalogue beef. The catalogue lacks free sugar. [An overview of meat sugars](https://link.springer.com/article/10.1007/s44463-025-00015-y) motivates the order of magnitude. [Conditioning changes the pool](https://pubmed.ncbi.nlm.nih.gov/22062754/). This illustrative scenario does not supply a fitted colour model. The independent steak experiment uses plain catalogue beef and never uses these reaction proxies.

## What the bulk evidence means

| Evidence | Observed agreement or scope | Interpretation |
|---|---|---|
| Saturation pressure and latent heat against [NISTIR 5078](https://doi.org/10.6028/NIST.IR.5078) | Both within 0.2% at six points between 0.01 and 100 °C. Liquid enthalpy difference from 20 to 100 °C within 0.5%. | Reference property checks, including approximation endpoints. See [thermal details](thermal.md). |
| Unfrozen heat capacity | Eight foods within 3% of related ASHRAE values, largest difference about 1.5%. | Shared assumptions and input sources. [Ingredient details](ingredients.md). |
| Milled wheat kinetics | Four measured rate constants differ from the model by up to about 20%. | Within-study comparison using related fitted parameters. [Data and equations](structure.md). |
| Purified ovalbumin | Four measured half-times differ by up to about 48%. | Within-study comparison at neutral pH. Large residuals constrain extrapolation. |
| Glucose conversion | Approximately 0.511 kg ethanol and 0.489 kg CO₂ per kg consumed. | Ideal stoichiometry only. No biomass or additional carbon sinks. |
| Three-hour salt response | Relative production calibrated to two cultivars. Interval retention increased from 42–52% to 76–89%, with lower retention than the historical reference in low-salt cases. | Development evidence. See [salt comparison](chemistry.md). |
| Independent three-hour retention | Across three papers the study-weighted absolute error fell from 44.8 to 15.4 points. A constant historical mean scored 5.59 points. | All four durum rows got worse. See [protocol, errors and limitations](retention.md). |
| Finished foods | Paired computational scenarios plus parameter and intervention tests | Qualitative behavior, without measured kitchen validation. |

The thermal stress test exercises 10,000 fixed-seed conditions. The mixed-material regression uses 50 sequences of 20 additions and processing intervals, including 500 splits and serialized recombinations. It checks finite physical state, nonnegative masses, bounded indices, gas accounting and total mass discrepancy below 10⁻¹¹ kg for those cases. These checks do not establish universal error bounds.

The deterministic checks compare 16 independent preparations on four workers with a serial reference. Another test compares exact checkpoint bytes after the same aligned internal steps grouped into one or 60 API calls. State restoration includes previous drying, denaturation, gas loss, custom memory and model compatibility checks. Invalid extension changes fail atomically.

## Paired scenarios

Use `cli/build/install/gastronomica/bin/gastronomica --json examples/bread.gastro` and compare the corresponding label from the control script. The values below are rounded **simulated** outputs at the default maximum step of 1 s. The measurements are material balances or internal proxies.

| After proof | Generated CO₂ (g) | Retained CO₂ (g) | Estimated gas volume fraction | Consistency index |
|---|---:|---:|---:|---:|
| Kneaded, 0.325 kg added water | 2.48 | 2.26 | 0.619 | 0.871 |
| Same inputs, rest instead of kneading | 2.34 | 0.05 | 0.000 | 0.711 |
| Kneaded, 0.800 kg added water | 2.40 | 0.45 | 0.000 | 0.565 |
| No yeast | 0 | 0 | 0 | 0.873 |

Retained CO₂ includes dissolved mass. The wet and unkneaded batches retain too little for bubbles under the equilibrium approximation. The first three batches ferment similar quantities of substrate. Water dilution or reduced mechanical work leaves less network support, so most gas escapes. At the end of the standard bake the model estimates 96.1 °C bulk, 171.9 °C surface and a gelatinized fraction of 0.676. The hot extension in `overheated.gastro` raises the damage proxy from below 0.001 to 0.994 and almost eliminates retained gas. Those fractions are internal state variables, with no implication of doneness or safety.

* Both milk sauces transform about 94% of their starch. Changing cornstarch from 0.003 to 0.030 kg raises final consistency from 0.028 to 0.719. The wheat kinetic parameters are applied to both because corn-specific rates are unavailable in this model.
* After 1200 s at rest the mixture with yolk retains 0.950 of its lipid in dispersion. The oil and water control retains 0.013 before skimming. These are model fractions, without measured droplet distributions.
* The stew starts at 1.512 kg and ends at 1.100 kg, with 0.412 kg of evaporated water. Its salt pool is unchanged. The single thermal node cannot resolve individual meat or vegetable temperatures.
* Pure water initially at 20 °C reaches a freezing plateau. After 180 s of cooling, about 0.089 kg of the original 0.25 kg is ice. Thawing also passes through 0 °C. The model does not extrapolate this sharp transition accurately to solutions.

## Numerical convergence

Repeat the bread example with `--step` for the indicated maximum interval. Extra digits expose numerical variation.

| Step (s) | Mass (kg) | Bulk °C | Gelatinized | Aeration | Browning |
|---:|---:|---:|---:|---:|---:|
| 0.25 | 0.726196 | 96.0296 | 0.67484 | 0.73891 | 0.63760 |
| 0.5 | 0.726212 | 96.0403 | 0.67510 | 0.73890 | 0.63768 |
| 1 | 0.726243 | 96.0616 | 0.67563 | 0.73888 | 0.63780 |
| 2 | 0.726307 | 96.1041 | 0.67667 | 0.73884 | 0.63804 |
| 5 | 0.726496 | 96.2317 | 0.67980 | 0.73871 | 0.63919 |

The regression compares each coarser result with 0.25 s and allows 0.001 kg, 0.25 K, 0.01 in gelatinization, 0.005 in aeration and 0.01 in browning. These are engineering tolerances for that scenario. The smallest step is a numerical reference and has its own error. Convergence does not establish experimental validity.
