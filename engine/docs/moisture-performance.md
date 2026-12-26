# Cost of coupled moisture transport

For 20 simulated minutes with 24 cells and a 2 s maximum step, the porous model took **5.3 ms to dry the potato slab** and **5.9 ms to heat the chicken slab** on one application thread. The corresponding 0.3 spatial model took 3.4 and 3.8 ms. These are medians for two synthetic workloads. They measure computational cost and discretization effects. Neither workload establishes predictive accuracy or food safety.

## Reproduce

Run from the repository root with Java 21. The [benchmark source](../core/src/test/java/org/gastronomica/MoistureBenchmark.java) is test-only. The [recorded TSV](data/moisture/benchmark.tsv) includes host information and run settings on two lines beginning with `#`. Use a separate output file when repeating the measurement.

```sh
./gradlew -q :core:moistureBenchmark > moisture-benchmark.tsv
```

The recorded run used an Apple M2 Max with 12 CPU cores, 32 GiB RAM, macOS 27.2 on arm64 and Homebrew OpenJDK 21.0.13.1. Gradle ran offline with cached dependencies. The two modes shared a single JVM with a fixed 256 MiB heap. CPU scheduling, other applications, JIT compilation and garbage collection can influence the numbers. Concurrent throughput was not measured.

## Workloads

Each run projects a uniform catalogue material onto a full slab with two 0.010 m² faces, both exposed to the same steady air, no radiation and no edge flux. Density sets the initial mass. Both modes use `Transport.defaults()`, active transformations, one 1,200 s call and the same maximum internal step. Conditions are illustrative.

| Input | Potato drying | Chicken heating |
|---|---:|---:|
| Thickness | 8 mm | 20 mm |
| Initial temperature | 20 °C | 10 °C |
| Initial mass | 86.4 g | 208 g |
| Initial water | 68.256 g | 137.28 g |
| Air temperature | 60 °C | 95 °C |
| Heat transfer coefficient | 18 W/(m² K) | 55 W/(m² K) |
| Vapour transfer coefficient | 0.012 m/s | 0.002 m/s |
| External vapour partial pressure | 1,200 Pa | 1,000 Pa |
| Porous material | `defaults()` | `muscle()` |
| Porous liquid outlets | Closed | Both open |

`spatial03` runs the retained 0.3 `SpatialFood` implementation. `porous04` projects a fresh spatial load through `PorousFood.from` and advances only that model. The legacy solver lacks pressure-driven drainage. The chicken comparison includes this extra mechanism along with all the other differences between the models. The difference in final water alone cannot isolate the amount that drained.

## Timings

The two modes alternate which runs first each round. Each configuration has one untimed reference, three warmup rounds and seven measured rounds. A round runs four preparations at 12 cells and 2 s, two at 24 cells and 2 s, and one otherwise. Every result, including all cell readings and the balance, must equal its own reference exactly. All 24 configurations passed. The reference checks repeatability only.

`System.nanoTime()` covers mixture construction, projection, processing, one final full observation and storing that observation. Catalogue loading, boundary and geometry setup, equality checking, formatting and I/O are excluded. Entries are the median round time per preparation. The TSV includes minima and maxima. Ratios divide the porous median by the matching legacy median.

| Workload | Cells | Step (s) | Spatial 0.3 (ms) | Porous 0.4 (ms) | Ratio |
|---|---:|---:|---:|---:|---:|
| Potato | 12 | 2 | 2.15 | 2.81 | 1.31× |
| Potato | 12 | 0.5 | 7.46 | 10.8 | 1.45× |
| Potato | 24 | 2 | 3.40 | 5.31 | 1.56× |
| Potato | 24 | 0.5 | 13.3 | 21.2 | 1.59× |
| Potato | 48 | 2 | 6.19 | 10.5 | 1.70× |
| Potato | 48 | 0.5 | 24.7 | 42.0 | 1.70× |
| Chicken | 12 | 2 | 2.16 | 2.92 | 1.35× |
| Chicken | 12 | 0.5 | 7.56 | 11.6 | 1.54× |
| Chicken | 24 | 2 | 3.78 | 5.92 | 1.57× |
| Chicken | 24 | 0.5 | 15.1 | 23.6 | 1.56× |
| Chicken | 48 | 2 | 7.02 | 11.4 | 1.62× |
| Chicken | 48 | 0.5 | 27.8 | 46.0 | 1.65× |

At 24 cells and 2 s, the seven porous rounds ranged from 5.23 to 5.47 ms per potato and 5.71 to 5.99 ms per chicken preparation. Doubling the grid from 24 to 48 cells approximately doubled the porous cost. Reducing the step from 2 s to 0.5 s roughly quadrupled it. Each iteration of the coupled solver uses linear work and storage in the number of cells. The iteration count varies and failed steps can subdivide, so sharper forcing or drying fronts may cost more.

## What changes with resolution

The midplane (`coreC`) and a point one sixteenth of the thickness from the low face (`nearC`, 0.5 mm for potato and 1.25 mm for chicken) are interpolated linearly between cell centres. `firstCellC` is the outermost cell average, whose sampling depth changes with the grid. `meanC` is weighted by local heat capacities. `boundaryHeatJ` sums the net heat entering the two faces. The energy balance separately tracks enthalpy carried by matter.

| End state at 48 cells, 0.5 s | Core (°C) | Near face (°C) | First cell (°C) | Water (g) | Heat in (kJ) |
|---|---:|---:|---:|---:|---:|
| Potato, spatial | 29.44 | 29.47 | 29.48 | 63.71 | 14.00 |
| Potato, porous | 29.31 | 29.34 | 29.35 | 63.68 | 14.04 |
| Chicken, spatial | 62.99 | 68.02 | 69.46 | 132.56 | 50.44 |
| Chicken, porous | 62.86 | 67.89 | 69.29 | 130.83 | 50.51 |

* At fixed grid, reducing the porous step from 2 to 0.5 s changed the final core by at most about 0.03 K and the water by at most 0.016 g across these cases.
* At 0.5 s, doubling the porous grid from 24 to 48 cells changed the near-face reading by 0.04 K for potato and 0.08 K for chicken. The chicken first-cell reading moved by 0.36 K as the cell centre approached the surface.
* Chicken water in porous mode at 0.5 s was 131.27, 130.80 and 130.83 g at 12, 24 and 48 cells. Refinement was nonmonotonic. A small final difference alone gives no reliable order of convergence.
* Maximum absolute ledger residuals across the recorded endpoints were about 2.6 × 10⁻¹⁵ kg and 8.2 × 10⁻⁹ J for porous mode, 3.9 × 10⁻¹⁶ kg and 6.1 × 10⁻⁸ J for legacy mode. These measure accounting closure only.

Use [bulk or the legacy solver](spatial-performance.md) for cheaper screening when their assumptions suffice. For similar smooth exposures with moisture redistribution or drainage, 24 cells and 2 s provide a useful starting point. Halve the step and double the grid separately, checking the target observable at fixed physical positions. Contact heating, sharply layered materials and very dry surfaces require their own refinement tests.
