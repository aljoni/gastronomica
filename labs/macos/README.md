# Gastronomica Lab 0.8.0 · Apple Silicon

Choose **Experiment → The Art of Lasagne (research)…** for the [layered food panel](../lasagne/README.md). Use **New run** with the default settings to calculate two oven histories. The bundled CLI prepares the sauces and egg pasta, assembles the recorded materials and computes both oven settings and the subsequent rest. Select **Transfer** for a layer’s source and water inventory. **Open** accepts a complete recording folder, including one extracted from the separate evidence archive. **Verify replay** repeats its calculation into a new folder and compares the original files. The maps show recorded material states. Cinematic rendering is a separate offline process.

Choose **Experiment → Live wok (research)…** for the curved vessel. The [shared diagnostic window](../wok/README.md) advances the curved vessel and persistent parcels in real time. Published 0.6.0 downloads predate this work.

Open **Experiment → Film studies (offline)** and choose a title. [Four interactive reports](../studies/README.md) open in your browser with recorded numerical data. The live workbench keeps its own experiment and continues advancing if you leave it running. Pause before switching views to hold the current time.

[Previous 0.7.0 release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.7.0) · [Installation](../../README.md#run-lab)

The native Metal application retains the 0.4 controls, renderer and version 4 experiments. Windows and Linux use the [portable application](../desktop/README.md) and the same Java worker.

A native Apple Silicon cooking station for **Gastronomica Core 0.10.0**. SwiftUI and Metal display the state calculated by the Java library. A synthesiser responds to the same observations. All work is local.

**Experimental software. Never use these readings, images, sounds or times to decide whether real food is safe to eat.**

## Run

From the repository root, build and launch the native app with the commands below. The launcher builds it on first use using the repository’s Gradle wrapper for Core and CLI and Python 3 for the offline reports. The resulting `build/Gastronomica Lab.app` contains a private Java 21 runtime, worker, CLI and research panels.

```sh
cd labs/macos
./run.sh
```

To rebuild, run `./build.sh`. The equivalent explicit source command is `./build.sh --source`. To use an external compatible release, use `./build.sh --jar /path/to/gastronomica-0.10.0.jar --cli-jar /path/to/cli-0.10.0.jar`. See [build instructions, prerequisites and licences](docs/Build.md). Target macOS 14+ arm64 with Metal. The app is locally ad hoc signed.

## Start with an empty environment

**Oven** starts a prescribed chamber. Set the temperature and press Space to start its clock. Loading is independent of playback. Set the initial dough mass, height, proof time and hydration. Choose **Insert dough**, then watch the separate specimen clock. Use **Section**, switch fields and press **I** for a depth probe. **Remove to cool** exposes both faces to room air. **Return to oven** preserves the slab's history.

**Pan** starts a finite plate at room temperature. Set the target, play, add butter and choose a specimen **inside the panel**. The top Egg, Bacon and Steak buttons still start separate experiments. **R** moves food to the board while the plate and its liquids continue. Reset starts the chosen environment empty again.

[Native gallery](../../docs/GALLERY.md) · [Oven recording](examples/bake-cool.json) · [Preheated pan recording](examples/preheated-pan.json) · [Portable worker](docs/Worker.md) · [Equations](../../engine/docs/oven.md) · [Published comparison](../../engine/docs/toast-comparison.md)

## Eight minutes on the pan

Select **Bacon**. The default is the 170 °C coupled experiment. Turn at 120, 240 and 360 seconds. At the first turn, pause, press **Tip**, look at the ends, then try **Support map** and **Inspect**. Switch on **Section** and select Temperature. For exact histories, **Experiment → Replay & verify…** opens [the recorded trial](examples/bacon-coupled.json) or [the 0.2 control](examples/bacon-legacy.json). Verification ends at the last recorded tick.

Use **New sample → Moving → Contact** to compare shrinkage alone, bending without feedback, dry gaps, pooling and finite cookware. Apply with **Start fresh sample**. Select **Fixed** for the historical rigid comparison. The two rendered strips share one mechanical assembly. The support geometry comes from Core. Texture and liquid outlines are illustrative.

[Findings and reproduction](docs/Mechanics.md) · [Metal geometry and fields](docs/StripRendering.md) · [Measurements](research/mechanics/performance/README.md) · [Film workflow](docs/Movie.md) · [Interactive report generator](research/mechanics/report.py)

## Research quick start

The [mechanical forecast](docs/Mechanics.md) and [butter study](docs/MediumStudy.md) regenerate the simulated results locally. Third-party observations and row-level errors are excluded. Each guide describes optional scoring with independently obtained data. Open HTML reports in a local browser after checkout.

* Choose **Steak** and leave it dry or press **Add butter** while paused or running. The adjacent settings control changes the default 15 g at 4 °C. Use 1× or pause and press **.** to see the initial change in the block. **Inspect** shows a separate balance for the pan. On transfer the steak rests while the butter stays in the heated pan. Reset to compare against a dry trial.
* Under **New sample**, choose **Fixed** for the reference or **Moving** for partial collapse. Shrinkage alone is the default for egg and steak. Steak offers an additional **Two zones** trial. Egg exposes dome height from 9 to 21 mm. **Underside** maps the pan-facing cells onto a flattened inspection view without turning the egg.
* Choose **Experiment → Replay & verify…** with [the dry run](examples/steak-dry.json) and [cold butter](examples/steak-cold.json). Both turn at 260 s and rest from 400 s. [Delayed butter](examples/steak-butter.json) adds at 60 s in the recorded demonstration. Compare [disk and rim](examples/steak-rim.json), [fixed egg](examples/egg-fixed.json) and [moving egg](examples/egg-moving.json).
* [Research guide](docs/Refinement.md) · [Interactive profiles](research/results/index.html) · [Temperature dip and refinement](docs/Study.md) · [Butter experiments](docs/MediumStudy.md) · [Thermal contact](docs/Contact.md).

[Geometry and rendering assessment](docs/GeometryReview.md) traces each visible change to Core, interpolation or a procedural choice. It identifies what adding a fourth layout entails and how fragmented samples could use the same rendering pipeline. The accompanying Core reports cover [material definitions](../../engine/docs/general-materials.md) and [fragmented assemblies](../../engine/docs/fragments.md).

## First session

The egg starts cold on a preheated surface, with the clock stopped. Press **Space** to play. Look for a change at the edge first. Select **Thick white** or **Yolk** in the temperature panel to compare centre readings. Drag the pan to orbit, scroll or pinch to move closer, double-click to reset. The three buttons in the viewport show the station, overhead and default views. Dragging moves the camera only.

Choose **Bacon** or **Steak** to start a fresh, paused experiment. **Save before switching** to keep a preparation. Change the live pan setpoint with the slider or a preset. **Environment** changes air temperature and contact conductance. Only the finite pan has an independently changing temperature. Its slider sets the controller target. Expand **New sample** and scroll down to adjust initial temperature, seed, cells and thickness where available. Commit typed seed edits with Return. **Start fresh sample** applies the draft. **Reset** repeats the current sample and environmental settings with no elapsed processing. The seed controls cosmetic detail and the sound generator.

| Key | Action |
|---|---|
| Space | Play or pause |
| . | Step one simulated second while paused |
| T | Turn steak or bacon, swapping the two exposures |
| R | Move to board or return to pan. Rest keeps the simulation running if it was playing |
| C | Reveal or hide a cross-section |
| I | Switch between controls and scientific inspection |
| ⌘S, ⌘O | Save experiment or open checkpoint |

To load a recorded run, choose **Experiment → Replay & verify…** and open [examples/turn-rest.json](examples/turn-rest.json). Use **Experiment** in the menu bar or the ellipsis menu for replay and data exports. The latter also sets graphics quality. The speaker popover changes application gain. A stopped clock silences cooking. Audio availability never gates progression.

## Experiments to try

These are suggestions for exploring the numerical model. No prescribed sequence runs during interactive use.

- **Above and below an egg.** Step to about 54 simulated seconds. Compare the thin and thick whites and the yolk column in Section with Temperature and Material views. The lowered opacity in the centre can coexist with an opaque outer region. Raise the setpoint to study the thin browned rim.
- **Bands of bacon.** Compare Lean and Fat. At 160 s turn the strips. Inspect moisture, molten fat and browning near face A. Compare molten fat inside the sample with the amount in the pan. Dry modes keep lipid inside the food.
- **Carryover.** Start with 28 mm steak. Turn after 260 s. Move to the board at 400 s. Let another 240 s elapse. Compare the centre reading with the two surfaces. Repeat with thinner meat or a different contact coefficient. For exact increments pause near a target and single-step. The [movie](docs/Movie.md) gives one exact protocol with its own specified settings.
- **Test a limitation.** Try 16, 40 and 96 cells. The first cell samples a different depth on each grid. The hot drying front is especially sensitive. See the [grid comparison](docs/Science.md) before interpreting surface colour as physical evidence.

## What the displays mean

**Bottom** is currently down, even on the board. **Top** faces up. The centre is interpolated when necessary. The graph shows the recent trace, with the actual time interval on the horizontal axis. The underlying profiles always run from original face A to original face B. **Inspect** lets you select a region, step through all its cells and highlight the selected cell on diagnostic maps. Scroll down for composition, porosity, transformation proxies and whole-sample balances. Thermal and water palettes saturate at their labelled endpoints. Use data exports for exact numbers.

The optional two-zone steak trial exchanges heat laterally and with the edge. All moisture transport is through depth. A visible section is an inspection cut. No extra material is lost or exposed by viewing it. The irregular shapes, area masks, marbling, droplets, lighting, steam and sound are presentation choices. The moving grid updates dimensions after each accepted step. Colour and appearance are uncalibrated. A greyed or unavailable quantity must not be inferred from a nearby measurement.

## Developer map

| Topic | Guide |
|---|---|
| Build, dependency modes, testing and distribution | [Build](docs/Build.md) |
| Solver, sample inputs, assumptions, comparisons, discrepancies | [Science](docs/Science.md) |
| Threading, renderer, field mapping, future geometry contract | [Rendering](docs/Rendering.md) |
| Process protocol, checkpoints, replay and exports | [Reproduction](docs/Reproduction.md) |
| Sound design, controls, limits and tests | [Audio](docs/Audio.md) |
| GPU, bridge and resolution trade-offs | [Performance](docs/Performance.md) |
| Run verification, visual observations and future priorities | [Verification](docs/Verification.md) |
| Recreate the optional films | [Movie](docs/Movie.md) |

```sh
./test.sh                    # build, embedded references, Swift and Java tests
./test.sh --stress --source  # add the live CLI comparison and extended sweep
./tools/graphics.sh          # real Metal and window run, writes build/frames and build/gallery
./tools/measure.sh           # JSON and Markdown benchmarks
LAB_STRIP=1 ./tools/movie.sh demo.mp4    # optional, requires FFmpeg
```

The graphical tests require a logged-in session with an available display. During the test the app drives its own controls, writes 43 views, replayable experiments and a short performance report, then quits. Let the window remain visible and untouched for the measurement. Rebuild after editing source.
