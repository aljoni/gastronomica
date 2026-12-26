# Native performance measurements

For 0.3 use the [controlled CPU benchmark](../research/mechanics/performance/README.md) and [native frame measurements](Verification.md). Older baseline measurements follow.

See [the window tests](Verification.md) for displayed frame rates. Use these results to pick a rendering tier and a separate simulation resolution. **Throughput measures completed offscreen frames per wall second.** The run excludes display synchronisation, window composition, audio, screen capture and AppKit controls. It cannot demonstrate a sustained display refresh rate or bound input-to-photon latency.

## Reproduce a run

In the Lab source directory on an Apple Silicon Mac with Metal available, close unnecessary GPU workloads and run the following commands.

```sh
./build.sh
./tools/measure.sh
```

[The script](../tools/measure.sh) compiles an optimised arm64 executable from the same Swift geometry, renderer and bridge as the application. It loads the current `Shaders/Kitchen.metal` and uses the built application's Java runtime, worker and Core JAR. For development it can also use staged `build/classes` with a local JDK 21 and the pinned release JAR if the bundle is absent. The report identifies the runtime used. Rebuild after changing source or dependencies.

The script writes `build/performance.json` and `build/performance.md`. Run `./tools/measure.sh --publish` to replace the tables in this file with a fresh local run. This only writes to the checkout. JSON includes raw timings in submission order, configuration, device, software versions and shader and Core digests. GPU and host durations use milliseconds. The median averages the middle pair for even samples. The p95 uses nearest rank.

## Observed run

<!-- measurement:begin -->
Measured on Apple M2 Max, 32 GiB unified memory, 12 logical CPUs.
macOS Version 27.2 (Build 26B123). Apple Swift 6.4.4 (swiftlang-6.4.4.3.6 clang-2100.5.3.3). openjdk version "21.0.13.1" 2026-11-17, bundled runtime.

Shader SHA-256 `4901a8e0fbfc0049cf65c2a34b7bea03feea2334df6449435febf15f45e5d796`.
Core SHA-256 `7e7471e3328cd03c52691efdfb7c2b1943b71d8056966da2e71b9abfd2d057e9`.

| Scene | Pixels | Samples | Food time (s) | GPU median (ms) | GPU p95 (ms) | Encode median (ms) | Throughput (frames/s) | Metal MiB |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| Station | 1120 × 840 | 1 | Paused | 2.28 | 3.30 | 0.015 | 1112.8 | 35.7 |
| Egg | 1120 × 840 | 1 | 46–70 | 2.95 | 5.92 | 0.016 | 597.9 | 35.7 |
| Bacon | 1120 × 840 | 1 | 168–192 | 2.94 | 5.73 | 0.018 | 660.5 | 39.2 |
| Steak | 1120 × 840 | 1 | 300–324 | 2.94 | 5.44 | 0.018 | 721.1 | 38.3 |
| Butter | 1120 × 840 | 1 | 64–88 | 3.93 | 6.97 | 0.019 | 596.6 | 38.3 |
| Rim section | 1120 × 840 | 1 | 300–324 | 2.51 | 4.94 | 0.018 | 705.2 | 39.0 |
| Thermal section | 1120 × 840 | 1 | 300–324 | 2.58 | 4.68 | 0.016 | 828.8 | 39.0 |
| Station | 1664 × 1248 | 2 | Paused | 5.80 | 8.32 | 0.016 | 466.6 | 52.6 |
| Egg | 1664 × 1248 | 2 | 46–70 | 6.96 | 12.91 | 0.024 | 302.3 | 52.6 |
| Bacon | 1664 × 1248 | 2 | 168–192 | 7.17 | 12.77 | 0.023 | 315.0 | 51.9 |
| Steak | 1664 × 1248 | 2 | 300–324 | 7.89 | 14.17 | 0.023 | 300.8 | 51.0 |
| Butter | 1664 × 1248 | 2 | 64–88 | 9.59 | 15.18 | 0.024 | 267.8 | 51.0 |
| Rim section | 1664 × 1248 | 2 | 300–324 | 6.23 | 11.54 | 0.022 | 348.8 | 51.7 |
| Thermal section | 1664 × 1248 | 2 | 300–324 | 6.58 | 11.49 | 0.022 | 354.8 | 51.7 |
| Station | 2400 × 1800 | 4 | Paused | 11.78 | 15.34 | 0.021 | 246.2 | 80.2 |
| Egg | 2400 × 1800 | 4 | 46–70 | 15.88 | 26.38 | 0.021 | 157.3 | 80.2 |
| Bacon | 2400 × 1800 | 4 | 168–192 | 16.75 | 26.90 | 0.021 | 153.9 | 79.6 |
| Steak | 2400 × 1800 | 4 | 300–324 | 19.06 | 28.75 | 0.021 | 141.8 | 78.7 |
| Butter | 2400 × 1800 | 4 | 64–88 | 20.83 | 30.76 | 0.019 | 128.6 | 78.7 |
| Rim section | 2400 × 1800 | 4 | 300–324 | 16.68 | 25.61 | 0.018 | 160.7 | 79.4 |
| Thermal section | 2400 × 1800 | 4 | 300–324 | 15.88 | 24.36 | 0.020 | 170.0 | 79.4 |

### Synchronous tick turnaround

| Food | Cells/column | Columns | Median (ms) | p95 (ms) |
|---|---:|---:|---:|---:|
| steak fixed | 16 | 1 | 0.362 | 0.889 |
| steak fixed | 40 | 1 | 0.634 | 0.701 |
| steak fixed | 96 | 1 | 1.421 | 1.614 |
| steak moving | 16 | 1 | 0.271 | 0.299 |
| steak moving | 40 | 1 | 0.613 | 0.658 |
| steak moving | 96 | 1 | 1.404 | 1.602 |
| steak rim | 16 | 2 | 0.513 | 0.580 |
| steak rim | 40 | 2 | 1.211 | 1.379 |
| steak rim | 96 | 2 | 2.864 | 3.209 |
| bacon moving | 16 | 2 | 0.516 | 0.558 |
| bacon moving | 40 | 2 | 1.243 | 1.333 |
| bacon moving | 96 | 2 | 2.815 | 3.124 |
| egg fixed | 16 | 3 | 0.738 | 0.826 |
| egg fixed | 40 | 3 | 1.730 | 1.959 |
| egg fixed | 96 | 3 | 4.322 | 7.158 |
| egg moving | 16 | 3 | 0.737 | 0.777 |
| egg moving | 40 | 3 | 1.783 | 2.102 |
| egg moving | 96 | 3 | 4.179 | 5.372 |
<!-- measurement:end -->

## What was timed

[Performance.swift](../Tests/Performance.swift) uses real commands through `LabBridge` throughout. The timing loops have no role in the interactive app. The worker always owns scientific time.

**Tick turnaround.** In a single worker session per benchmark, each combination warms up with 60 one-second calls, then starts three fresh samples of 60 calls each. The 180 timings run from immediately before `send("step 1")` through return. This includes JVM work, pipes, JSON, snapshot transfer and trace capture. Initial temperatures are 8 °C food, 185 °C pan and 22 °C ambient with contact h = 250 W/(m² K). Thicknesses are 28 mm steak, 4 mm bacon and the standard egg projection. JVM startup and new-sample construction are excluded. Compare with the independent bridge run in [Reproduction.md](Reproduction.md). Both measure the same type of exchange. The Java-only workload is a subset of the turnaround.

**Frames.** For each row the harness creates three colour targets, renders 20 warm-up frames, then measures 120 full draws. It reuses each target after the corresponding Metal command completes. At most three jobs are in flight. The interval includes all final completions. The first frames populate the mesh and shadow caches before timing. There is no readback or artificial frame pacing. The render sizes are actual pixels, with samples per pixel set by the renderer. The same 40 cells per column feed all three graphics tiers.

The 0.2 frame tests select moving geometry explicitly. **Butter** adds a 15 g charge at 4 °C to the 60 s steak. **Rim section** repeats the section with both radial zones. Worker-only rows also include fixed controls.

- **Station** shows the wide camera and a raw egg, with science and visual phase paused. The renderer still draws each frame.
- **Egg** starts with 12 °C food and a 184 °C pan at h = 250. Live frames start after 42 s.
- **Bacon** starts with 4 mm at 8 °C on a 204 °C pan at h = 310. It turns at 160 s, then runs 4 s more before live frames.
- **Steak** starts with 28 mm at 8 °C on a 232 °C pan at h = 410. It turns at 260 s and heats another 36 s before live frames. **Thermal section** repeats this experiment with a cutaway, temperature field and section camera.

Live rows synchronously advance one simulated second at the start of every fifth frame, including during warm-up. Thus they include 24 new worker snapshots per measured batch and reuse the last reading in between. The table reports the simulated time immediately before and after each batch. This stress pattern exercises real field updates in a reproducible order independent of machine speed. It does not estimate interactive playback speed. The station, egg, bacon and both steak views have fixed camera poses, and all samples use 22 °C ambient air.

### Interpreting the timings

- **GPU** is elapsed time from [Metal's GPU start to end timestamps](https://developer.apple.com/documentation/metal/mtlcommandbuffer/gpustarttime) for each individual command buffer, sampled in the completion callback. GPU intervals can overlap across frames. A single buffer's duration can exceed the average interval between completions. Use wall throughput for capacity and GPU tail times to identify expensive draws.
- **Encode** measures the host call to update GPU resources, encode and commit the renderer. It excludes waiting for the reusable target and waiting for the worker.
- **Throughput** is 120 divided by measured wall seconds. This includes host encoding, waiting for targets, completed GPU draws, live exchanges where applicable and draining the queue. Frame overlap means the separate times cannot simply be added. A 60 Hz display has about 16.7 ms between refreshes. Plenty of offscreen throughput can coexist with multi-frame latency or missed display deadlines.
- **Metal MiB** samples `MTLDevice.currentAllocatedSize` after the batch with three targets. This counter omits JVM and ordinary CPU memory and does not measure peak residency. Cached geometry and previous meshes can affect it. No conclusion about total application memory follows from this figure.

## Choosing settings

Start with the middle graphics tier and 40 cells. Reduce raster resolution or multisampling first to address GPU cost without changing the science. To study fine surface gradients try 96 cells and compare at matched depth, as shown by [the grid study](Study.md). Coarsening the physical grid changes thermal and drying outcomes. Near a drying front, solver retries can make tick time much longer than these early-stage readings. Larger groups reduce transfers but increase the delay before an observation is available.

Treat the results as one short run. GPU clock state, competing work, thermal limits, Java compilation and collection can change the tails. Sustained on-screen frame pacing, camera motion, frequent remeshing, memory pressure and concurrent long experiments need separate measurements.
