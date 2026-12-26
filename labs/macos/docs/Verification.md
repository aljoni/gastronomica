# Verification history

For the current version see the [0.4 development and verification report](../../../docs/BAKING.md). The sections below are the original pre-publication checks. Historical test counts include private comparisons whose source measurements are excluded from this repository. See [mechanics](Mechanics.md) and [phase fractions](MediumStudy.md) for the available numerical checks and optional local scoring.

## Lab 0.3.0 verification

The clean Java 21 build passed 196 Core and 45 CLI tests with zero failures, errors or skips. The historical environment reproduced twelve numeric tables. The current [benchmark](Mechanics.md) regenerated all three forecast exports and two more diagnostic exports byte for byte.

`./test.sh --stress --source` passed including 360-cell CLI parity at 21 fields, fixed and moving references, transfer and replay, wet restoration and the 96-cell strip. Single-second and batched coupled histories matched over 480 ticks despite different observation schedules. Four additional hour-long histories include repeated inversion, 260 °C heating at 1200 W/(m² K) and randomized boundaries. The earlier 144-case sweep ran for 172,800 simulated seconds. Largest absolute column or pool residuals in that sweep were 1.59 × 10⁻¹⁴ kg and 6.06 × 10⁻⁸ J. The 19 sound checks and scheduler checks passed.

`./tools/graphics.sh` exercised Metal shader compilation, knot and field correspondence, view-independent continuation, wet steak and the live app. The installed app recorded 42 views. Seven new recordings matched the staged files byte for byte, including after final inspector wording changes. On the M2 Max at 12× speed the final 5 s window recorded 330 presentation timestamps, 65.17 fps, GPU median 3.651 ms, p95 6.625 ms, Balanced 1047 × 726. Repeated short runs ranged from 47.41 to 65.17 fps. This is not a sustained guarantee. [CPU results](../research/mechanics/performance/README.md) exclude presentation.

The 44 s [native film](Movie.md) contains 1,320 H.264 frames and a procedural stereo AAC track. Readback checked stream durations, nonzero samples and a representative frame. Ad hoc signature verification passed on an extracted copy of the final arm64 archive. No other GPU family or operating system was tested. Numerical consistency does not establish food safety or physical accuracy.

## Lab 0.2.0 verification record

Tested with Core 0.5.0 on Apple M2 Max, 32 GiB, macOS 27.2, arm64 Swift 6.4.4 and OpenJDK 21.0.13.1. The results cover execution and internal consistency. No visual or numerical check determines safety.

* The clean Gradle build completed 175 Core and 42 CLI tests, zero failures, errors or skips. Four of the Core tests exercise the distinction between changing a catalogue name and changing physical inputs. The historical reconstruction checked 101 digest entries and reproduced 12 archived research tables.
* `./test.sh --stress --source` passed ten original and five refinement worker groups, eleven bridge groups, 19 sound checks and the scheduler controls. The live CLI check compared 360 cells at 21 fields per cell and aggregate trajectories. The 144-case sweep covered 172,800 simulated seconds, fixed and moving modes, both grid limits, seeded intermediate conditions, the rim and 36 optional butter cases. Largest absolute per-column or pool errors were 1.59 × 10⁻¹⁴ kg and 6.06 × 10⁻⁸ J. [MediumStudy](MediumStudy.md) independently checks the combined ledgers.
* `./tools/graphics.sh` compiled and executed real Metal shaders. Readbacks verified repeatability, a changed seed at fixed science, turning twice, current layer highlight, contact medium and identical next-step observations with and without rendering. The native application drove its controls and captured 27 views via Metal resolve and AppKit cache display. The gallery replayed both extreme egg variants, rim, dry, early butter and delayed butter trials. Cold and delayed recordings are distinct. It resumed and replayed the 488 s moving steak. The bridge also verified the shipped 0.1 archive.
* In the final 5 s window sample the 40-cell egg at 12× advanced 60 ticks. The 144 Hz display was asked for 80 fps. At 1047 × 726, Balanced, 335 presentation timestamps gave 66.61 fps with GPU median 2.997 ms and p95 5.685 ms. Another earlier window run on a 120 Hz screen returned no valid presentation timestamps. No displayed rate can be inferred from that run. See [performance](Performance.md) for separate offscreen workloads, including larger buffers.
* `LAB_MEDIUM=1 ./tools/movie.sh output.mp4` rendered 930 frames with procedural audio. The 31 s clip uses offline camera shots. Its matched physical history is in `examples/steak-butter.json`. Encoding and selected frames were checked. Audio quality remains subjective.

The following is the historical record for the previous build.

# Lab 0.1.0 verification record

Tested locally on an Apple M2 Max with 32 GiB unified memory, macOS 27.2, Apple Swift 6.4.4 in Swift 5 mode and OpenJDK 21.0.13.1. The distribution is an arm64 development build. The project has no dependence on another running host. The shell tests, graphics tests and movie export are independent workflows.

## What ran

| Check | Result |
|---|---|
| `./test.sh --source` | Passed 10 worker groups including live comparison to the neighbouring CLI, 9 bridge groups, 17 sound checks and scheduler controls. Repeated on the final sources. |
| `./test.sh --stress --source` | Passed an additional 144 Java cases with the same worker and Core, totalling 172,800 simulated seconds. Maximum per-column mass and energy residuals were 1.36 × 10⁻¹⁴ kg and 5.24 × 10⁻⁸ J. |
| `./tools/graphics.sh` | Compiled Metal pipelines on the device, drew the three samples, checked readbacks and opened an actual AppKit window. Exercised one-step, playback, pause, edit, turn, rest, reset, archive export, exact replay and restoration. |
| Release JAR and neighbour | Identical SHA-256 `df70ba8a2abf13590841d8281173346803809830680fc452f46e95715c3bc4f8`. The Java test compared 21 fields for 360 cells across nine CLI profiles and the aggregate ledgers. |
| Package | Strict deep signature verification on the built app and again after ZIP extraction. The extracted runtime listed java.base 21.0.13.1 and performed a worker step. Opened the extracted arm64 app, viewed the Metal surface directly and exercised drag, the steak selector, a 220 °C setpoint, single step, playback, pause, turn, transfer and a fresh 40 mm, 64-cell sample. The fresh sample was 424.0 g versus 296.8 g at 28 mm. |
| Film | Re-rendered all 900 frames from scientific actions and generated stereo sound. Verified the streams, duration and sample frames. See [Movie](Movie.md). |

The Java worker and presentation are tested separately. [Worker tests](../Tests/LabEngineTest.java) cover material separation, heat, turning, degradation, geometry and carryover. [The bridge suite](../Tests/BridgeTests.swift) checks snapshots and data transfer, invalid commands and logs, checkpoint continuity, rollback, deterministic replay and bounded history. [Clock tests](../Tests/InteractionTests.swift) exercise 16 cadence and speed combinations, single-step, explicit pause, backpressure and sleep. [Audio tests](../Tests/SoundTests.swift) include an offline AVAudioEngine graph and a concurrent mailbox test. Real-time playback also started in the packaged application. Listening quality and device latency remain unmeasured.

[Metal tests](../Tests/RenderTests.swift) assert finite indexed geometry, changed dimensions and footprint, stable keys under cooking alone, changed images with different state or seed, identical scientific columns for different seeds, distinct diagnostic maps, face reversal, and same-device repeatability after intervening renders. GPU pixels are not expected to be portable goldens.

## Window observations

[Gallery.swift](../Sources/Gallery.swift) opens the native application with its real controls, drives the same Studio methods and records ten observations. For each PNG the renderer resolves the selected state and camera into an offscreen texture in the window, then AppKit caches the content view. The native titlebar buttons are outside this capture. Particle phases are set explicitly. The screenshots include no other application and require no system-wide screen recording. They are separate from the displayed-frame timings. The actual interactive Metal window was also inspected on screen.

The gallery starts with a cold raw egg at the default settings, then shows the full cooking station, a close-up and a partly opaque egg at 54 s. The bacon is turned at 160 s and observed at 178 s. The 28 mm steak uses 232 °C and 410 W/(m² K), turns at 260 s, is inspected at 314 s and moves to the board at 400 s. The final recording at 488 s accompanies these views. These are **different settings** from the optional movie. Load the example recording with **Experiment → Replay & verify** to rebuild its history or **Open checkpoint** to continue immediately.

The first visual pass washed out meat and lean/fat contrast. Later passes adjusted lighting, reduced plume density, added asymmetric wet highlights and a thin browned lower rim. The raw white still has abrupt changes around column boundaries. Steak sides look cooler and redder than one might expect from a hot pan. The reflected environment is simplified. The board does not draw moisture or heat from the meat. No radial propagation, pigment chemistry, measured opacity, rendered lipid loss or validated texture follows from these pictures.

## Display pacing

Each run used an actual Metal window, a 1047 × 726 px drawable, Balanced graphics, a 40-cell-per-column egg and 12× playback. After a 750 ms warm-up, an approximately five-second sample collected presented drawable timestamps and GPU completion timings. Playback produced 60 simulation ticks in each of the two final runs. The gallery silences audio and leaves its hardware graph stopped. FPS is the number of presentation intervals divided by their timestamp span.

| Screen maximum reported by macOS | Requested fps | Presented frames | Observed fps | GPU median / p95 |
|---:|---:|---:|---:|---:|
| 200 Hz | 60 | 244 | 48.31 | 2.53 / 3.89 ms |
| 144 Hz | 80 | 326 | 64.73 | 2.46 / 3.99 ms |
| 144 Hz, final build | 80 | 323 | 64.22 | 2.87 / 4.42 ms |

The app requests 80 fps on displays reporting above 120 Hz and 60 fps otherwise. [MetalKit can select an available rate](https://developer.apple.com/documentation/metalkit/mtkview/preferredframespersecond) near the request. The display maximum also changed between the initial and later runs. These measurements do not isolate the effect of the requested rate or establish sustained 60 FPS at every resolution. The short runs exclude camera drags and speaker playback. See [Performance](Performance.md) for longer offscreen work at three sizes and separate simulation timings.

## Next experiments

1. **Core** — Compare at fixed physical depths across grids. Measure pan contact histories, edge fluxes and separate water, drip and rendered lipid loss. Use these to test peripheral heating, band exchange and mechanical moisture release before inferring changes from colour. Preserve an independent test set.
2. **Core and Lab** — Add a versioned moving-interface snapshot with body and face IDs, conservative remapping and renewed contact geometry. Validate subdivision and recombination with mass and enthalpy ledgers. [The geometry contract](Rendering.md) describes the boundary.
3. **Lab** — Add simultaneous fixed-depth probe plots and matched experiment playback. Test display pacing and memory during prolonged interactive sessions on additional displays, devices and OS versions. Photograph calibrated samples under controlled light to assess optical choices separately from thermal validation.

**No test here validates real-world food safety, microbiological risk or suitability for consumption.**
