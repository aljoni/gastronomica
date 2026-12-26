# Why the centre heats too slowly

**Retrospective comparison, Core 0.7.0.** The experimental timings were visible during development. No coefficient was fitted, no blind evaluation is claimed, and even the direction of an individual discrepancy should be interpreted in light of the apparatus. The model fails to reproduce the reported heating times.

## Test and provenance

[Kinner et al., Journal of Food Science and Technology 58, 4578–4586 (2021)](https://doi.org/10.1007/s13197-020-04945-x) describe constant-temperature bakes before vacuum cooling. Use the methods subsection *Preparation of vacuum cooled toast bread*, specifically the average times to reach three core-temperature targets at each of three oven settings. Exclude the multistep standard process and all subsequent cooling observations. The endpoints concern heat transfer only.

The paper describes an industrial-style formulation, eight portions, a lidded 300 × 90 × 90 mm tin, steam at loading and again at 17 min, and a probe in one loaf per batch. A 90 mm slab approximates the tin height, **not** a measurement of proofed height. A 45 mm sensitivity halves that path. Both use two faces, no lid, a fixed footprint and a constant 1.2 kPa water vapour partial pressure. Setting all three temperatures equal to the oven reading neglects tray lag and actual wall temperature. The model starts the entire preparation at proof temperature, omits oil, improver, mixing ice and the separate shaping operation, and uses the ordinary dry yeast preset. The initial water ratio approximates the total added liquid and ice relative to flour.

## Results and censoring

Use the [frozen project predictions](data/baking/proxy.csv) from the [study](baking-study.md). Take the interpolated centre at the **current** half-height after each 1 s tick. Record the first crossing or censor at 5400 s. These are two sensitivity cases sharing one set of nine measured endpoints. They are not eighteen independent observations.

| Initial thickness | Crossings before stop | Misses | Mean absolute timing error, lower bound over all nine |
|---|---:|---:|---:|
| 90 mm | 0 | 9 | 65.72 min |
| 45 mm | 3 | 6 | 53.45 min |

At 45 mm only the lowest target was reached. The mean signed error on those three was **+31.84 minutes**. Reporting that number alone would drop the more severe misses. For an uncrossed endpoint observed at time t, its absolute error, if it ever crosses, is bounded below by max(0, 90 min − t). The table uses this bound and the actual absolute errors for crossings. No extrapolation of a terminal plateau. Neither reported mean has a supported confidence interval.

## Diagnostic controls

These are **post-comparison** calculations. [Diagnostics.java](../tools/baking/Diagnostics.java) and [results](data/baking/diagnostics.csv) preserve both the original rounded 700 g proxy and the corrected nominal load of 744 g. At fixed thickness, changing mass changes footprint in proportion. All temperatures, first crossings, heights and percentage losses agree to printed precision between those two masses. The model has no lateral path.

| 220 °C, 744 g | Centre at 30 min, 90 mm | Centre at 30 min, 45 mm | First 90 °C, 45 mm |
|---|---:|---:|---:|
| Setting and expansion | 36.88 °C | 85.10 °C | 47.70 min |
| Fixed geometry | 44.61 °C | 86.97 °C | 40.27 min |
| Fixed, half the external vapour transfer coefficient | 45.74 °C | 89.79 °C | 30.45 min |

Shorter paths, suppressing expansion and reducing evaporative cooling all accelerate heating in this comparison. Even the third 90 mm control remains below target after 90 min. In the 90 mm expanding run the slab grows beyond the available tin height. The model has no lid constraint. A sealed zero-transfer trial was rejected at supersaturation because the atmospheric solver requires a steam outlet. Halving the flux coefficient retains that outlet. None of these controls represents a parameter correction or uniquely identifies a cause.

Next measure the initial footprint and height, lateral heat input, humidity and tray temperature in the same experiment. Track height, total water loss and interior probes together. Compare a laterally heated geometry and a lid constraint before calibrating any expansion or transfer coefficient. Colour and crust here are proxies. This comparison does not validate colour, volume, flavour or food safety.

## Repeat

From the engine directory, generate the simulations and compare them with the recorded results. For scoring, supply a CSV outside the repository with columns `oven_C,target_C,minutes` and one row per setting (200, 220, 240 °C) and target (90, 95, 98 °C). Obtain the nine average times independently from the paper. The [scorer](../tools/baking/compare.py) reads standard input and emits aggregates only. No third-party table, extract or figure is included.

```sh
./gradlew :core:jar
sh tools/baking/reproduce.sh
cmp docs/data/baking/diagnostics.csv core/build/baking-study/diagnostics.csv
cmp docs/data/baking/proxy.csv core/build/baking-study/proxy.csv
python3 tools/baking/compare.py < "$PRIVATE_TOAST_TIMES"
```
