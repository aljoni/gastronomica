# Spatial cost and numerical fidelity

Run the [benchmark](../cli/src/main/java/org/gastronomica/cli/SpatialBenchmark.java) with Java 21.

```sh
./gradlew -q :cli:spatialBenchmark > spatial-benchmark.tsv
```

The first two lines, prefixed with `#`, record host and run details. The remaining lines are tab-separated. The command uses one application thread, a single JVM and a fixed 256 MiB heap.

## Matched workload

Each preparation begins with 0.324 kg of the catalogue potato at 20 °C, including 0.25596 kg of water. A 30 mm full slab with two faces of 0.010 m² each gives 1080 kg/m³ initial density. Both faces see 85 °C air, 15 W/(m² K) convection, 0.012 m/s vapour transfer, 1000 Pa ambient vapour partial pressure and zero radiation. The four edges exchange nothing. Each run advances 1200 simulated seconds in a single call with default transformation settings.

For the bulk comparison, total exposed area A = 0.020 m² gives conductance 15 A = 0.30 W/K and an evaporation coefficient of `0.012 A × 101325 / (461.5 × 358.15)` kg/s per atmosphere of pressure deficit. Relative humidity is `1000 / p_sat(85 °C)` with the same saturation relation as the [bulk solver](thermal.md). This matches nominal forcing. Surface activity, evaporative cooling and the temperature driving convection can differ between the two formulations.

## Reading the comparison

* Compare the 8-, 24- and 48-cell solutions at fixed maximum interval (0.5 or 2 s) to study grid dependence. At fixed cell count compare the two intervals to study time dependence. Both coarse interval choices divide the duration evenly.
* Signed differences are the reported result minus the 96-cell, 0.25 s spatial reference. This finer solution still has discretization and model error. Agreement with it is a numerical comparison only.
* `centerC` samples 15 mm depth. `nearC` samples a fixed depth of 1.875 mm from the low face. Both use linear interpolation of neighboring cell averages at their centers. The near reading therefore measures the same physical location on each grid and never represents the exact boundary. `meanC` is the mean weighted by current local heat capacities. `waterG` is all remaining water, in grams. Signed temperature differences are in K.
* For bulk, both probes and the mean use the single bulk temperature. Its surface reaction estimate is unsuitable as a temperature at a specified depth. Bulk discrepancies include model differences as well as discretization effects.

## Timing and repeatability

Every configuration has one initial reference preparation, three warmup rounds and five timed rounds. Each bulk round runs 16 batches. Each spatial round runs `max(1, floor(24000 × stepSeconds / (1200 × cells)))` batches. Batching reduces timing noise for the cheaper runs. The TSV reports this count, the median and range of round time per batch in milliseconds, and the reciprocal median rate in preparations per second.

Timing with `System.nanoTime()` includes mixture construction, spatial initialization when applicable, integration, collection of one complete final observation and storing it. Catalogue lookup, fixed geometry and boundary construction, equality checks, printing, process startup and file I/O are outside the timer. Every warmup and timed observation must exactly equal its configuration's reference observation, including every spatial cell and the balance. The benchmark makes no timing assertions. Other machine load, garbage collection, processor power limits and JIT compilation can affect results. The [multi-worker bulk harness](performance.md) measures different workloads and should be interpreted separately.

## Observed 0.3.0 performance

The [recorded run](data/benchmark.tsv) used an Apple M2 Max, 12 CPU cores, 32 GB physical memory, macOS 27.2 arm64 and Homebrew OpenJDK 21.0.13.1 in the staging directory. Differences are signed relative to the 96-cell reference. These numbers compare an implementation on one machine and one smooth exposure.

| Model | Step s | Median ms/batch | Range ms | Batches/s | Centre difference K | Water difference g |
|---|---:|---:|---:|---:|---:|---:|
| Bulk | 2 | 0.216 | 0.215–0.231 | 4621 | +3.30 | +0.647 |
| 8 cells | 2 | 1.37 | 1.32–1.41 | 732 | +0.223 | +0.315 |
| 24 cells | 2 | 3.47 | 3.38–3.58 | 288 | +0.049 | +0.087 |
| 48 cells | 2 | 6.45 | 6.34–6.82 | 155 | +0.012 | +0.029 |
| Bulk | 0.5 | 0.943 | 0.901–0.975 | 1060 | +3.30 | +0.646 |
| 8 cells | 0.5 | 5.42 | 5.15–5.52 | 184 | +0.226 | +0.316 |
| 24 cells | 0.5 | 12.13 | 11.92–12.28 | 82 | +0.051 | +0.088 |
| 48 cells | 0.5 | 24.79 | 24.16–24.99 | 40 | +0.015 | +0.030 |
| 96 cells | 0.25 | 91.91 | 90.98–93.51 | 11 | 0 | 0 |

Prefer bulk for stirring, frequent material changes or cases where gradients do not matter. For a smooth one-dimensional exposure start at 16–32 cells and 1–2 s. For contact, dehydration and turns, start closer to 0.5 mm spacing and 0.5–1 s. Double the spatial count and halve the step independently to check the actual outputs of interest. Sample at the same physical position. The first-cell temperature of a 40 mm loaf at 1800 s rose from 140.0 °C at 16 cells to 157.1 at 32, 164.8 at 64 and 169.0 at 128 (2 s steps). The corresponding sample depth moved from 1.25 to 0.156 mm, and the centre changed by less than 1 K. Crust and local browning demand separate convergence checks. Material-model errors can be much larger than numerical ones.
