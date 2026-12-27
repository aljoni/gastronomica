# Lab 0.5.0 · Cross-platform qualification

**Historical report.** For the current downloads see [Lab 0.6.0 qualification](DYNAMIC.md#distribution-and-compatibility).

**Lab 0.5.0 · 26 December 2026 · Core and CLI 0.7.0.** The same experiment runs in two graphical clients. Apple Silicon keeps the original Swift and Metal application. Windows and Linux share one Java client. The earlier [baking release](https://github.com/aljoni/gastronomica/releases/tag/core-v0.7.0) remains available alongside the [Lab 0.5.0 downloads](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.5.0).

[Install and operate the desktop client](../labs/desktop/README.md) · [Native build](../labs/macos/docs/Build.md) · [Compare captures](GALLERY.md#cross-platform-lab) · [Reproduce the comparison](../labs/desktop/Rendering.md)

## What actually ran

| Target and device | Evidence from a fresh extraction | Limits |
|---|---|---|
| Windows 11 x86-64, KVM/QEMU guest, GeForce GTX 670 PCIe passthrough, NVIDIA 475.14, OpenGL 4.6 | ZIP, included JRE, 17 replays, automated checks, 31 rendered scenes, live window and shutdown. The operator used the interactive desktop via Parsec, tested egg and bacon, camera, Space, 12×, T, C, I, watched numerical readouts and charts and heard sizzling. | One GPU and driver. Other foods received automated coverage. No separate installer, publisher signature or measured interactive FPS. |
| **Experimental preview** · Debian 13 x86-64, i7-4790, 16 GB, Mesa 25.0.7, llvmpipe LLVM 19.1.7, OpenGL 4.5 | Tarball, included JRE, 17 replays, 31 rendered scenes, live Swing window under temporary Xvfb, shutdown and isolated shortcut install/remove. The software-only check verified the device before drawing. | Headless host with no accessible render node or desktop. Physical GPU performance, native Wayland, interactive input and audible playback are unverified. Software rendering is too slow for smooth play. |
| macOS 27.2 arm64, M2 Max, Metal | Extracted, verified ad hoc signature and launched the included executable. Two automated window runs produced 43 general and 14 baking/independent-pan images. Source tests separately produced 21 matched Metal renders. | macOS 14 is the deployment target. Earlier systems, Finder download quarantine and notarisation were outside these tests. The launch log included a sandbox-extension warning for the temporary app path. Both runs completed and wrote their expected outputs. |
| Debian 12 arm64, Raspberry Pi 5, 4 GB | The engineering image ran the headless moving-egg replay to 3,601 s and 14.78921 g, including recovery and invalid-input checks. | **Withheld.** No successful graphical frame. No performance test. See the driver finding below. |

The final read-only Linux check identified the Intel HD Graphics 4600 device and i915 driver. The operating system denied the ordinary account access to the render node. No desktop session was available. The application logs identify llvmpipe. No permissions or drivers were changed. Linux x86-64 is an **experimental software-rendered preview** until hardware and manual tests can be performed.

These are local qualification runs. The [hosted checks](https://github.com/aljoni/gastronomica/actions/workflows/verify.yml) exercise separate CI environments. The [public evidence archive](https://github.com/aljoni/gastronomica/releases/download/lab-v0.5.0/Gastronomica-Lab-0.5.0-evidence.zip) includes the application frames, measurements and offline comparison viewer. Extract it completely before opening `index.html`.

## What carries over

| Workflow | Shared behaviour | Presentation or test boundary |
|---|---|---|
| Specimens and environments | Egg, lean and fat lanes, steak, refrigerated butter, proofed wheat dough. Finite pan, prescribed contact, empty oven, insertion, removal, cooling and return. | Header presets replace a session. Use the running environment's insertion control to keep the plate and medium. One active specimen. |
| Geometry and contact | Fixed, moving and mechanical comparisons, strip inversion and support, steam and liquid observations, loaf height. | Both renderers sample the calculated piece geometry. Two rashers repeat one solution. Droplets, lighting, spatial detail and steam are illustrative. |
| Inspection | Natural, temperature, moisture, material or structure, contact, sections, probes, local cell and history views. | The position of a probe and an illustrated section need not be the physical surface temperature. Display interpolation contributes no new simulation cells. |
| Interaction | Seed, resolution, specimen and environmental settings, orbit, zoom, pause, step, 1×/4×/12×/32×, turn, transfer, replay, resume, save, observation and CSV export. | Layout and native dialogs differ. Throughput can limit achieved speed. The production film tools remain macOS-specific. |
| Audio | Stereo synthesis from the same material observations. The desktop uses Java Sound, the Mac uses AVFoundation. | Offline checks cover both. Only the Windows listening check was operator-confirmed during this qualification. No claim of acoustic validation. |

The [Core inventory](BAKING.md#capability-inventory) still applies. Arbitrary mixing, preparation operations and additional materials remain Java or CLI work. This port adds no scientific equations.

## Why one portable client

A second UI is needed because AppKit and Metal belong to the Mac application. Swing with JOGL keeps input, file access, Java Sound and the worker in a single desktop process. OpenGL 3.3 was sufficient for the existing shading and compatible with the observed older NVIDIA hardware. A Vulkan port would add a pipeline, resource management and shader build path. A browser shell would introduce a browser runtime and a separate bridge. No comparative performance claim is implied.

[LabEngine](../labs/macos/Engine/LabEngine.java) stays the sole experiment adapter. Swift uses a Java subprocess. The portable client calls the identical Java sources through [one serial session](../labs/desktop/src/Session.java). The presentation clock cannot mutate Core. A periodic reading may be coalesced behind a slow display. Pausing drains the accepted reading before checking the clock. An early window test sampled a stale reading. The final test synchronises the simulation thread with the event queue before checking for further advancement. Recovery replays a retained origin and accepted actions after a recoverable worker error. A native process crash still requires a saved experiment.

[Shader generation](../labs/desktop/shaders.py) adapts the reference Metal functions at build time. [Mesh and audio ports](../labs/desktop/Presentation.md) retain separate host implementations. Keep matched scenes and recorded inputs stable during visual changes. Update both mesh builders if the model's material coordinates change. Preserve Core's independence from graphics libraries.

## Numerical checks

- A clean Java 21 Gradle build on the Mac passed **205 Core and 48 CLI tests** with zero errors, skips or failures. The rebuilt Core JAR matched the pinned SHA-256 `4aed4e64b98e75308f3e0813160a1e5c6d4549baddb354865b1209e579954b38`. All three packages contained that JAR.
- Both x86 packages and the portable development build on the Mac verified the 17 supplied example endpoints. The suite checks continuation after restoring each checkpoint, rejects a modified history, exercises recovery and compares the repeated step. Example endpoints include 23.07236 g at 480 s for coupled strips and 276.40139 g at 2,460 s for baking and cooling.
- The shared worker tests compared nine CLI sear/turn/rest profiles, **360 cells × 21 fields**, including explicit unit conversion. The oven test compared five CLI inspections, including 160 cells, temperatures, moisture, setting, crust, mass and energy residuals. Both extracted portable runtimes ran the worker against the Mac-built CLI reference. All 25 returned oven observations agreed between Windows and Linux after JSON decoding. The native suite also compared with the CLI. Run [parity.py](../labs/desktop/parity.py) after the [local builds](DEVELOPMENT.md#platform-boundary), optionally passing an extracted client directory.
- The native checks included stop, restart, controlled failures, replay, scheduler, 20 sound checks and offline stereo rendering. The portable tests exercised control wiring, view independence, playback, malformed input, bounds, CSV and replays. The portable 48 kHz offline RMS outputs for dry, warm, active and intense presets were 0.00038, 0.01779, 0.06455 and 0.07676 on the three hosts.
- The window test deliberately mutes audio. It steps once, accelerates, pauses, checks a steady clock, replays the oven to 2,460 s, enters a temperature section and closes. Windows `Verify.cmd` opens the ordinary application after that temporary window closes.

A matching calculation across hosts establishes software reproducibility for those inputs. The [temperature misses in thick bread](../engine/docs/toast-comparison.md), [contraction errors](../engine/docs/strip-comparison.md), assumed lipid mobility, yolk kinetics and incomplete high-temperature decomposition remain. See the [evidence register](EVIDENCE.md). **Never use this software to assess food safety.**

## Render comparisons

The Mac reference and both x86 backends rendered the same 21 named views at 1,050 × 787. The remaining ten desktop scenes extend coverage of independent media, chamber, fields and cooling. All 31 reported times and rounded masses agreed across x86 targets. The [protocol and alarm limits](../labs/desktop/Rendering.md) measure lossless frames rather than whole-window screenshots.

| Target | Median RGB MAE | Highest RGB MAE | Highest centre MAE | Lowest luma correlation | Scenes flagged |
|---|---:|---:|---:|---:|---:|
| [GTX 670, 2× MSAA](../labs/desktop/verification/windows-nvidia.csv) | 0.00265 | 0.01578 | 0.03172 | 0.96459 | 0 / 21 |
| [llvmpipe, 4× MSAA](../labs/desktop/verification/linux-mesa.csv) | 0.00342 | 0.01542 | 0.02796 | 0.96799 | 0 / 21 |

The largest mean errors occurred on the steaming steak after turning. Comparison plates show shifted wisps, small highlight, edge and shadow differences. The aggregate statistics include large areas of unchanged background. Broad visual agreement can miss a small local error. The [cinematic demonstration](https://youtu.be/MLorS1j9eEc) remains a presentation reference. The comparisons use live renderer output.

## Timing and memory

One short run per candidate on the available systems. The following measurements use the portable Java client with a 512 MiB maximum Java heap and 40 cells per column. The clock counts one simulated second per tick. Each scenario received 10 warm-up steps and 90 individually timed steps including observation handling, without painting or audio. Rates are ticks per wall second.

| Runtime | Egg | Coupled strip | Steak | Dough | Replay suite |
|---|---:|---:|---:|---:|---:|
| Windows Temurin 21.0.13.1+2 | 475.8 | 48.4 | 1,153.2 | 887.4 | 19.618 s |
| Debian Temurin 21.0.13.1+2 | 589.3 | 71.8 | 1,824.8 | 1,226.5 | 13.342 s |
| M2 Max desktop development run, Homebrew OpenJDK 21.0.13.1 | 1,234.2 | 140.5 | 3,921.3 | 3,100.6 | 6.316 s |

The offscreen [orbit](../labs/desktop/src/RenderCheck.java) uses a prepared loaf, one warm-up, ten yaw increments and a final synchronisation with `glFinish`. JOGL counted 11 completed frames in each interval. No encoding, readback, solver steps or real-time user interaction run inside the timed loop.

| Device | Economy 735 × 551 | Balanced 1,050 × 787 | Fine 1,050 × 787 |
|---|---:|---:|---:|
| GTX 670 | 68.54 fps · 1× | 81.93 fps · 2× | 75.55 fps · 4× |
| llvmpipe, two threads | 3.11 fps · 1× | 0.79 fps · 4× | 0.80 fps · 4× |

The counterintuitive economy result on Windows is a reason to extend the benchmark before comparing presets. These bursts do not measure interactive frame rates. Linux ran at reduced scheduling priority under Xvfb with software GL. Windows Lab's interactive process reported a peak working set of about 582 MiB. Linux Java high-water readings sampled every second reached 471 MiB for the window test and 635 MiB for the gallery. These counters include native memory.

The extracted Metal application ran coupled bacon at 12× for five seconds, covering 61 ticks at 1,047 × 726 Balanced. There were 65.23 submissions/s, 199 presentation timestamps, 39.33 measured presentations/s and 3.91 ms median GPU time (5.95 ms p95). The application process reached 218 MiB maximum RSS, excluding a separate Java worker. A separate development run had no presentation timestamps and reported only 5.02 submissions/s. Window visibility, display scheduling and other activity affect results. The native and offscreen measurements use different workloads.

## Driver finding and next checks

On the Raspberry Pi 5, the first offscreen GLES draw failed in Mesa Gallium 24.2.8 on V3D 7.1.7.0. The single authorised fallback requested software in the process environment. EGL still selected V3D, and the draw failed again. No software frame was obtained. This does not isolate the fault to the driver, the binding or the shader. No additional board tests followed.

The revised [Linux renderer check](../labs/desktop/src/Scene.java) rejects that V3D/Mesa combination and rejects unexpected renderers on a software-only request before shader creation and drawing. Synthetic strings exercised both failures. The new x86-64 image completed its full suite with llvmpipe selected. The guard has not been tested on the Pi. Reserve further isolation for a spare board with a display.

Next, test a physical Linux GPU, an interactive X11 or XWayland session and speakers. Add a longer presentation-time trace on both x86 systems, exercise high-DPI and mixed-display transitions, then requalify any repacked archive. See the [distribution checklist](RELEASE.md) for the procedure.
