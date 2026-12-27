# Gastronomica Lab 0.8.0 for Windows and Linux

Choose **Experiment → The Art of Lasagne (research)…** to [run and inspect layered experiments](../lasagne/README.md). **New run…** reads 18 settings from the bundled CLI. Use the defaults for the film protocol. **Open…** selects the extracted recording folder from the separate numerical download. **Verify replay…** recomputes a checked recording and compares all 19 data files. Choose a writable parent each time. The suggested location is the lasagne subdirectory of your experiment folder. The panel starts a new folder for each run, leaving previous studies intact.

A loaded study opens at oven exit. Compare the two oven conditions using the same probe, switch fields and choose **Transfer** for the source of each layer. The silent panel reads a recorded one-dimensional section. No cinematic renderer or separate JDK is required. Pause the main session first if you want its clock to stand still.

Choose **Experiment → Live wok (research)…** for a separate [live diagnostic window](../wok/README.md). Add oil, insert the sample and try **Stir** and **Toss**. Click a parcel to follow its history. Pause and choose **Verify replay** to recompute in memory. The main session runs independently. Pause that clock too if you want to resume it from the same instant.

The wok window shows eight 2D fields. It is silent and closes without saving. For the exact schedules, observations and checksums in *Breath of the Wok*, follow the [film trial guide](../../wok/README.md). Recompute the combined motion case with CLI 0.10.0 in a fresh directory.

```sh
gastronomica --wok toss first-run
gastronomica --wok toss second-run first-run
```

Open **Experiment → Film studies (offline)** and choose a title. [Four interactive reports](../studies/README.md) open in your browser with recorded numerical data. The live workbench keeps its own experiment and continues advancing if you leave it running. Pause before switching views to hold the current time.

This desktop client uses the same Java worker, Core 0.10.0 and [recorded experiments](../macos/examples) as the [native macOS application](../macos). The [qualification report](../../docs/CROSS-PLATFORM.md) distinguishes interactive tests, software rendering and numerical checks. The model is experimental. Its predictions and appearance cannot establish food safety.

## Run a portable build

[Published versions and checksums](https://github.com/aljoni/gastronomica/releases) · [Installation](../../README.md#run-lab)

Historical testing of **Lab 0.5.0** included interactive Windows use on a GeForce GTX 670 and a Linux preview with Mesa llvmpipe on a virtual X11 display. See [build provenance](../../docs/RELEASE.md#lab-050-build-provenance). Check the current release notes for which packages qualified and the coverage of each platform.

Check the archive against the supplied SHA-256 manifest before extraction. Keep the complete folder together. The applications include Java 21 and run offline without administrator access. Both need a local graphical session and a working OpenGL 3.3 driver with at least 2,048-pixel textures and renderbuffers. A 96-cell, 22-column strip needs 2,112 texture rows.

| Platform | Start |
|---|---|
| Windows x86-64 | Extract the ZIP to a writable directory. Double-click `Lab.cmd` or run `.\Lab.cmd` in PowerShell. The ZIP is unsigned. Leave system protections enabled. |
| Linux x86-64 · **experimental preview** | Extract the tarball with `tar -xzf Gastronomica-Lab-0.8.0-linux-x86_64.tar.gz`. Enter the extracted directory and run `./gastronomica-lab`. Use X11 or XWayland, fonts and fontconfig, with ALSA for sound. |
| Linux ARM64 | **No graphical download.** The Pi 5 probe crashed inside Mesa. The Java smoke test covers replay only. |

On Linux, place the directory at its permanent location before running `./desktop-entry install` for an optional per-user application menu entry. Run `./desktop-entry remove` from the same directory before moving or removing the application. On either platform, close Lab and remove only its extracted directory. Keep any experiments or verification captures you chose to store there.

## First experiments

Lab opens paused on an egg. **Save first** for pan and oven sessions before resetting, using a header preset, loading a recording or starting a new sample. These replace the experiment.

1. **Preheat a pan.** Choose **Pan**, set the plate target and press **Space**. Watch the actual plate temperature. Add butter and insert a specimen using **Introduce a specimen** in the sidebar to retain the warmed plate and cooking medium. The header food buttons start separate runs. Lab handles one specimen and one butter portion per run.
2. **Observe changing contact.** Start **Bacon**, select **Low angle** or **Tip** and run at 12×. Toggle **Support map** and turn the sample. Compare with a fresh run under **New sample → Contact model**. In the bend-only comparison, the displayed lift has no effect on thermal contact.
3. **Inspect a loaf.** Select **Oven**, adjust the prescribed air, wall and tray temperature, then set batch mass, hydration, proof and height. Choose **Insert dough**. Combine a section with a moisture or temperature field. Move the specimen to the board to continue cooling. Changing the oven setpoint acts immediately.

| Control | Action |
|---|---|
| Space · period | Play or pause · advance one simulated second while paused |
| 1×, 4×, 12×, 32× buttons | Request playback speed. Slow machines can fall behind. |
| T · R | Turn steak or bacon · transfer to rest or return to heat |
| C · I | Toggle section · switch between controls and scientific inspection |
| Drag · scroll · double-click | Orbit · zoom · restore camera |
| Speaker · Experiment → Rendering quality | Adjust volume · select Eco, Balanced or Fine independently of the solver cell count |
| Ctrl+S · Ctrl+O | Save experiment · open checkpoint |

Use **Inspect** to select a region and cell. Depth is measured from material face A even after turning. The main chart follows the bottom and top **cell averages** and the midplane estimate. In strip mode the chart uses the middle station. Select a material station in the inspector to examine local curvature, gap and heat flux. Film temperature estimates have separate labels. Optical detail, wisps and procedural sound are presentation effects.

## Save, replay and export

The file chooser starts in `%LOCALAPPDATA%\gastronomica-lab\experiments` on Windows and `$XDG_DATA_HOME/gastronomica-lab/experiments` on Linux, defaulting to `~/.local/share/gastronomica-lab/experiments` when the base variable is unset. Choose another directory as needed. Save manually before closing.

- **Experiment → Replay example** offers 17 recordings. Try **Bacon coupled** or **Bake cool**. **Replay and verify** runs the recorded commands from their origin and compares the final checkpoint before replacing the active session. The view opens at the endpoint.
- **Open checkpoint** restores the endpoint directly, without reconstructing the earlier chart. Format 1 requires replay even when opening a checkpoint. The client reads Lab formats 1–4 with their matching solver identifiers and writes format 4 with solver identifier `gastronomica/0.10.0`. Format 4 files from Core 0.7.0, 0.8.0 and 0.9.0 are accepted as well. Older clients can reject new solver identifiers. Recordings omit camera, audio and rendering preferences.
- The recorder rolls to a new checkpoint origin after 10,000 commands or before exceeding 20,000 simulated seconds. Save interim files to retain earlier actions. The JSON experiment limit is 8 MiB.
- Export an observation as JSON or use the cell profile and history CSVs for analysis. History retains up to 4,096 accepted observations and the chart up to 600 points. A command can cover multiple seconds. Only **Save experiment** creates a replay file.

## Build and verify

From this directory use a JDK 21, Python 3.12+ and `curl` on the path. Set `JAVA_HOME` to the JDK if needed. On Windows replace `python3` with `python`.

```sh
python3 build.py --test
python3 build.py --run
python3 build.py --target windows-x86_64
python3 build.py --target linux-x86_64
```

Use `--target candidates` for both x86-64 packages. The `all` option also builds the unsupported ARM64 engineering image. The build compiles Core and CLI from this checkout via the Gradle wrapper in the engine directory. The first build may need network access for Gradle. It downloads pinned desktop dependencies to `build/`. Packaging also downloads the matching Eclipse Temurin JRE and source archive. Keep the source companion alongside the packages in `build/dist/` or the directory selected by `--out`. Retain the licence files, runtime legal directory and [notices](../../THIRD_PARTY.md). The script verifies [dependency](dependencies.sha256), [runtime](runtimes.sha256) digests and prints SHA-256 digests for the freshly built Core and CLI JARs. It can assemble a foreign target on a development machine. Test the extracted package on its target OS separately.

For live CLI comparisons first run `./gradlew :cli:installDist` from `engine`. Return here and run `python3 parity.py` or `python3 parity.py PATH_TO_EXTRACTED_CLIENT` with a local installation for this OS. The [comparison harness](parity.py) uses the JDK for the CLI and the extracted runtime for the packaged worker.

Append these options to either launcher or after `python3 build.py --run`. Use fresh, absolute output directories for graphics tests. The launchers resolve relative paths from the extracted application directory.

| Option | Evidence |
|---|---|
| `--layers [RECORDING]` | Opens the layered study window independently of the GL workbench, optionally with a recording directory. Requires a graphical session. |
| `--layers-check [RECORDING]` | Headless CLI defaults, edited run, replay, checksum rejection, probes and 39 field selections. Supply a whole extracted study directory to verify its manifest, replay it in temporary storage and test controls on it. |
| `--smoke` | Headless moving-egg replay and basic session checks |
| `--test` | All example checkpoints, continuation, recovery, rejection, exports, timing, offline sound synthesis, headless wok controls and a short layered study including CLI replay. The source build's `--test` also runs the Swing control tests. |
| `--probe DIRECTORY` | One small offscreen draw and driver identification |
| `--gallery DIRECTORY` | 31 offscreen views plus a short orbit timing. Follow the [Metal comparison procedure](Rendering.md) for the 21 matched scenes. |
| `--window-test DIRECTORY` | A temporary muted window tests stepping, playback, pause, replay, inspection and the launch and shutdown of the wok and lasagne panels. It writes two application captures and closes. |
| `--wok-test DIRECTORY` | Drives a short session, including heating, oil, probe selection, all eight maps, replay and reset. Captures only the wok panel. The console reports whether a graphics session was available. |

On Windows, `Verify.cmd` runs the gallery, window, wok and short headless lasagne checks, writes logs and captures under `Verification`, then opens the interactive session. Keep or move that directory before repeating. Check the **reported renderer** and test camera movement, controls and audible sound separately. On Linux, `LAB_SOFTWARE=true` requests software rendering. Lab checks the actual renderer and stops before drawing if that request yields anything other than llvmpipe or softpipe. It also blocks V3D on Mesa 24.2.8. The experimental `LAB_GLES=true` path selects OpenGL ES 3. Neither option establishes compatibility with an untested device.

## Architecture and maintenance

[JOGL](https://jogamp.org/jogl/www/) and GlueGen expose OpenGL to a Swing canvas. This keeps the Java worker in process and supports the older desktop GPU target without a browser runtime or a requirement for Vulkan. Apple Silicon keeps the AppKit and Metal frontend. Core has no dependency on either client.

- [Session](src/Session.java) validates commands for the shared [LabEngine](../macos/Engine/LabEngine.java). [Lab](src/Lab.java) schedules integer ticks on a single serial worker thread, caps catch-up and coalesces periodic observations on a slow UI. A pause settles the last accepted reading. Recoverable worker failures can rebuild from the retained origin and action log. A native driver crash can terminate the JVM and lose unsaved work.
- [Studio](src/Studio.java) and [Sidebar](src/Sidebar.java) use read-only observations on the event thread. The GL renderer samples the worker's dimensions, layers and strip knots. The [shader adapter](shaders.py) translates a limited subset of the reference Metal source during the build. Review both geometry implementations when changing shapes and rerun the matched scenes after interface changes.
- Java Sound consumes observation-derived controls on a dedicated thread. If no output line opens, the simulation can continue silently. The [presentation notes](Presentation.md) describe the field layout, colour pipeline, sound model and limitations.
