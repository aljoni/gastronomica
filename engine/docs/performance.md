# Throughput study

The benchmark measures **independent complete preparations**. It is a reproducible workload check for this implementation. It supplies neither a real-time guarantee nor a statistically controlled comparison against other engines.

## Reproduce

```sh
./gradlew -q :cli:benchmark
```

[Benchmark.java](../cli/src/main/java/org/gastronomica/cli/Benchmark.java) constructs each batch from the immutable catalogue, applies the same operations as the bread and stew examples and records the final observation. The benchmark combines consecutive identical rest commands, omits intermediate reporting, and uses the 1 s default maximum substep. All results must equal the serial reference. No shared mutable simulation state is used.

The harness runs one JVM, with a fixed platform thread pool per workload, 256 MiB initial and maximum heap, 96 batches per round, three warmups and seven timed rounds. The second pool uses up to eight available processors. Each round times submission through completion with `System.nanoTime()`. Time includes task submission, allocations, all model work, final observation and collection of completed futures. It excludes setup of the task list, catalogue loading, result comparisons, printing, disk I/O, checkpoints and JVM startup. There are no performance assertions in the correctness suite.

## Observed run of 0.1.0

The clean Gradle build and benchmark ran on an Apple M2 Max with 12 CPU cores (8 performance, 4 efficiency), 32 GB memory, macOS 27.2 arm64, Homebrew OpenJDK 21.0.13.1 and Gradle Wrapper 9.5.0. The JVM reported 12 available processors. Results below are from one execution in the requested project directory.

| Scenario | Internal steps per batch | Workers | Median batches/s | Observed range, batches/s | Median steps/s |
|---|---:|---:|---:|---:|---:|
| Bread | 5,940 | 1 | 420.1 | 411.2–421.9 | 2,495,456 |
| Stew | 3,072 | 1 | 640.8 | 484.7–666.1 | 1,968,404 |
| Bread | 5,940 | 8 | 2,754.1 | 2,555.3–2,812.8 | 16,359,177 |
| Stew | 3,072 | 8 | 4,404.6 | 3,526.4–4,643.2 | 13,530,866 |

Each bread batch represents 99 minutes of simulated time and each stew 51.2 minutes. The stew spends a higher fraction of its steps with evaporative exchange enabled. The rows are whole-batch throughput. Their reciprocals in multi-worker runs are not individual request latencies. The eight-worker median was around 6.6 times the one-worker median for bread and 6.9 times for stew. Hardware load, thermal throttling, GC and JIT compilation may affect these numbers. The study did not fix CPU affinities, repeat JVM forks or measure tail latency.

## Repeat with 0.2.0

With the same machine, harness and JVM, the updated source tree was tested in a staging directory. These timings cover the default bread and stew preparations above. The separate three-hour experiment has a different duration. A single run does not resolve small performance changes.

| Scenario | Workers | Median batches/s | Observed range, batches/s | Median steps/s |
|---|---:|---:|---:|---:|
| Bread | 1 | 394.8 | 391.4–402.1 | 2,345,023 |
| Stew | 1 | 677.2 | 671.6–682.0 | 2,080,325 |
| Bread | 8 | 2,736.5 | 2,663.3–2,912.9 | 16,254,876 |
| Stew | 8 | 4,554.3 | 4,477.9–4,838.7 | 13,990,769 |

For a host application, reuse ingredient definitions, advance by whole periods of constant forcing and request immutable observations only as frequently as needed. In particular, many calls to `advance(1, ...)` have the same physical work as one longer call with aligned steps but incur more state copies. Evaluate timestep changes against [convergence checks](verification.md) before choosing a coarser step. Custom processes that inspect full state every step and frequently exported JSON have different costs from the workloads here.

See the [0.3.0 spatial benchmark](spatial-performance.md) for matched bulk and spatial exposures at several resolutions.
