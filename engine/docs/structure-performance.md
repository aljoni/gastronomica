# Interactive cost of moving slabs and lateral heat exchange

A **40-cell moving slab took 37.71 ms** to simulate 960 seconds of searing, turning and resting, including a full public observation after every simulated second. A disk and rim with 40 cells **each** took 77.70 ms. Most of the added cost came from evolving and observing two columns. The two-column control without radial heat exchange took 75.22 ms.

## Measured timings

The entries are median elapsed milliseconds per preparation, with the observed minimum and maximum in parentheses. The [raw CSV](../tools/structure-benchmark/observed.csv) includes every timed trial, final sample mass and final disk heat-capacity-weighted mean temperature.

| Model | 16 cells per column | 40 cells per column | 96 cells per column |
| --- | ---: | ---: | ---: |
| 0.4.0 fixed | 14.60 (14.42–14.99) | 35.44 (34.83–36.50) | 83.40 (82.81–91.00) |
| 0.5.0 fixed | 15.18 (14.81–15.81) | 36.65 (36.41–37.41) | 86.86 (85.91–89.13) |
| Moving | 15.59 (15.25–18.80) | 37.71 (36.97–39.90) | 89.47 (88.44–161.65) |
| Moving pair, independent | 31.37 (31.06–33.32) | 75.22 (74.62–77.47) | 177.96 (176.62–181.30) |
| Moving pair, coupled rim | 32.61 (31.79–32.84) | 77.70 (76.67–78.90) | 185.78 (182.50–243.08) |

Across these resolutions, moving a single slab added 2.7–3.0% to the 0.5.0 fixed medians. Coupling the pair, including the exposed edge, added 3.3–4.4% to the independent pair medians. Several trial ranges overlap. Integration jobs may have run concurrently during this measurement. All 135 timed preparations were retained, including 96-cell observations of 161.65 ms for the single moving slab and 243.08 ms for the coupled pair. We cannot attribute those delays to a specific process. Small cost differences can vary with JIT compilation, garbage collection, other machine load and scheduling. These are short single-process measurements per version with no CPU affinity control. No concurrent throughput, frame time or worst-case interactive latency is implied.

For this workload, use one moving column to explore dehydration and geometry feedback. Keep fixed mode for the historical reference. Use the pair when the edge is part of the hypothesis. Resolution changes affect both cost and predictions. The 0.5.0 fixed sample ended at 276.56, 278.51 and 278.95 g at the three resolutions. Those mass and mean temperature outputs matched the corresponding 0.4.0 fixed runs exactly. That comparison does not establish convergence or physical accuracy.

## Workload and timing boundaries

The pan is dry throughout this comparison. The optional cooking medium is disabled. The [driver](../tools/structure-benchmark/StructureBenchmark.java) follows the [public moisture scenario](../examples/moisture/sear-turn-rest.gastro) with one-second calls. It uses 296.2064 g beef and 0.5936 g glucose at 8 °C, 28 mm thickness, 0.01 m² face area, default transport, muscle moisture assumptions and two open liquid outlets. Contact at 210 °C and 250 W/(m² K) lasts 180 s on each side. The exposed face sees 25 °C air at 10 W/(m² K) and 0.008 m/s vapour transfer. Both faces rest for 600 s in 22 °C air at 8 W/(m² K) and 0.006 m/s. Air boundaries use emissivity 0.9 and 1200 Pa vapour pressure.

Moving cases use half collapse with isotropic aggregate scaling. Both pairs split the same input by the area of a 5 mm outer annulus and remaining disk. The coupled case exchanges heat laterally and applies side convection at the current air temperature and coefficient. The pair comparison therefore includes changes in thermal history as well as radial assembly.

The machine was an Apple M2 Max with 12 cores and 32 GiB RAM, macOS 27.2 arm64, Homebrew OpenJDK 21.0.13.1. One Java application thread ran each release in its own JVM with a 256 MiB fixed heap. The old jar ran first. Each configuration had one untimed reference preparation, five warmups and nine recorded repetitions. Trial order was shuffled within each round with seed 52519. Every final profile equalled its own reference exactly.

`System.nanoTime()` covered mixture creation, projection, each transactional update and volatile publication of each column's full `observe()` result. It excluded JVM startup, catalogue loading, reference comparison, CSV formatting, lazy structure accessors, Lab's additional copying and rate calculations, native transfer, audio and rendering.

## Reproduction

From the Core project root with JDK 21 on PATH, use the two archived JARs in the native client. Omit the second argument to run only 0.5.0. The same driver compiled against 0.5.0 runs on the historical jar through the fixed-only code path.

```sh
sh tools/structure-benchmark/run.sh ../labs/macos/lib/gastronomica-0.5.0.jar \
    ../labs/macos/lib/gastronomica-0.4.0.jar > /tmp/gastronomica-timing.csv
python3 tools/structure-benchmark/summary.py < /tmp/gastronomica-timing.csv
```

The run script prints jar SHA-256 digests to standard error. The staged benchmark inputs had digests
`df70ba8a2abf13590841d8281173346803809830680fc452f46e95715c3bc4f8` (0.4.0)
and `7e7471e3328cd03c52691efdfb7c2b1943b71d8056966da2e71b9abfd2d057e9` (0.5.0 jar shared with Lab).
