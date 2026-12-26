# Lab experiment CPU comparison · Core 0.5.0 and 0.6.0

The benchmark uses the [eight-minute protocol](../protocol.md) with 16, 40 and 96 through-thickness cells per column. Initial conditions are 36.018 g, 4 mm, 8 °C, seed 19383, 170 °C plate, 22 °C ambient setting (25 °C exposed air and plate-loss reference while on the pan) and 310 W/(m² K) nominal contact. No butter is added. Finite cookware starts at 170 °C with that temperature as its control target. Each measured run calls the actual Lab `Experiment.step(1)` 480 times and applies `change` for turns at 120, 240 and 360 simulated seconds. Time covers the Java stepping path including allocation, physics, column observation and the three actions. Initialization, endpoint checks, JSON, IPC, application UI, rendering, sound and startup are outside the timing interval.

## Measured results

Apple M2 Max, 32 GiB unified memory, macOS 27.2 build 26B123, arm64 Homebrew OpenJDK 21.0.13.1, `-Xms256m -Xmx512m`. Times are milliseconds for a complete 480 s experiment.

Median thread CPU ms / median wall ms, each from five measured trials

| Core | Lab mode | 16 cells | 40 cells | 96 cells |
|---|---|---:|---:|---:|
| 0.5 | moving | 24.3 / 24.3 | 59.1 / 59.3 | 151.7 / 153.0 |
| 0.6 | fixed | 23.0 / 23.4 | 56.5 / 57.2 | 213.6 / 214.9 |
| 0.6 | moving | 24.9 / 24.9 | 60.6 / 61.0 | 155.4 / 156.9 |
| 0.6 | oneway | 340.5 / 345.3 | 816.9 / 827.6 | 2152.9 / 2210.3 |
| 0.6 | dry | 331.2 / 335.1 | 792.4 / 803.4 | 2030.9 / 2065.2 |
| 0.6 | coupled | 328.4 / 331.7 | 789.0 / 798.9 | 2217.0 / 2249.2 |
| 0.6 | finite | 330.6 / 334.4 | 789.4 / 824.8 | 2249.4 / 2289.1 |

At 40 cells the pooled strip took 13.4 times the median CPU time of the old moving pair. Switching from two to 22 columns accounts for much of the change in workload. At this resolution dry, coupled and finite CPU ranges overlap. At 96 cells, coupled and finite both took longer than dry in every measured trial. Increasing resolution can change the adaptive integration path. Even at fixed geometry, the cost increase to 96 cells was disproportionate.

Historical and current moving produced 24.415385 g at 40 cells and agreed at all three resolutions. The one-way calculation retains full contact, making its final mass a useful check of partition sensitivity. At 16 and 40 cells it agrees with moving at the precision recorded. At 96 cells its endpoint differs by 0.000754 g. Treat partition invariance as approximate. At 40 cells the change from dry to pooled went from 25.030 g to 23.072 g, a much larger effect. This includes lipid leaving the food.

## Interpretation

* Historical moving and new fixed and moving each use one pair of columns. Fixed holds the geometry constant. Moving uses the conservative collapse model.
* Each remaining row resolves 11 axial stations with two material lanes per station. One-way computes deformation and retains the nominal full thermal support. Dry feeds the gap back into the thermal path. Coupled also collects mobile liquid and exchanges heat through a film. Finite adds a controlled plate with 700 J/K heat capacity, 500 W heater limit and 2.5 W/K environmental loss.
* Comparing one-way with moving includes eleven times as many thermochemical columns, the mechanical solve and the extra observation and state handling. Each mode also follows a different physical trajectory. Pairwise timing differences cannot isolate a kernel exactly.
* CPU time is `ThreadMXBean.getCurrentThreadCpuTime()` for the caller, excluding separately running JVM threads. Wall time is `System.nanoTime()` and includes stalls. This was one machine running other development workloads. Trials were interleaved in repeatably shuffled order after three untimed passes per configuration in each JVM. The five timed passes are within-process measurements. Differences of a few percent can easily reflect scheduling, compilation, garbage collection or background activity. No estimate of frame rate or supported simulation count follows from these timings.
* Repeated runs of a given case must finish at the same food mass, exact simulated time and orientation. Final food mass excludes liquid already transferred to the pool. The driver also checks that old and current moving endpoints agree to the recorded precision on every grid. These checks guard the timing workload. They say nothing about the accuracy of the physical laws.

## Reproduction

From the Lab root with Python 3 and a JDK 21 that implements per-thread CPU timing on `PATH`, run

```sh
shasum -a 256 -c research/mechanics/performance/inputs.sha256
python3 research/mechanics/performance/run.py
```

The driver compiles the [legacy worker](../legacy) and [current worker](../../../Engine) in separate temporary directories against their respective pinned JARs. It then replaces [individual observations](observed.csv), [summary](summary.csv) and the [input checksum list](inputs.sha256). The current document records the original run. The full CSV includes each endpoint food mass and CPU and wall durations. The summary gives minimum, median and maximum CPU duration and median wall duration.
