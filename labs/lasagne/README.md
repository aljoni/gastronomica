# Gastronomica Lab · The Art of Lasagne

Explore the numerical recordings, follow one material cell from assembly through cooling and inspect the transfer that supplied its layer. Lab 0.8.0 includes this Java 21 research panel. Core computes material and vessel evolution. The CLI supplies the protocol and writes observations. Playback reads recorded states. The offline cinematic renderer has no role in either calculation or inspection.

**Experimental research software.** The results cannot establish food safety, suitability for consumption or sensory quality. See the [component evidence](../../lasagne/Sauces.md), [layer assumptions and sensitivity](../../lasagne/Layers.md) and [research record](../../lasagne/Research.md).

## Start from an extracted Lab 0.8.0 package

Choose **Experiment → The Art of Lasagne (research)…**. Choose **New run…** and accept the 18 CLI defaults to recreate the film protocol or choose **Open…** and select the extracted study folder that contains the manifest. The numerical recording is a separate download. No Python installation, external CLI or JDK is needed for the packaged panel. Lab starts the included CLI with its private Java runtime. Neither the executable nor its class path comes from a recording.

The suggested output parent is created on the first request to save a run. You can choose another writable directory. Opening a recording requires only read access. After a replay, the panel shows the newly generated recording.

| Platform | Suggested parent |
|---|---|
| Windows | `%LOCALAPPDATA%\gastronomica-lab\experiments\lasagne` |
| Linux | `$XDG_DATA_HOME/gastronomica-lab/experiments/lasagne`, defaulting to `~/.local/share/gastronomica-lab/experiments/lasagne` |
| macOS | `~/Library/Application Support/Gastronomica/Lasagne` |

For [Windows and Linux](../desktop/README.md), use the launcher with `--layers` to open this window separately. Append an absolute recording directory to inspect a study immediately. Use `--layers-check` for headless checks of the bundled CLI, a shortened oven experiment, replay and controls. An optional recording directory adds manifest verification, full CLI replay and off-screen inspection of your recording. The check uses a new temporary directory and removes only that directory on exit. A desktop application can still require fonts and fontconfig even when tested off screen.

## Start from this checkout

Use a desktop JDK 21 and Python 3.9 or newer. Set `JAVA_HOME` to the JDK or make `java` and `javac` available on the same path. The launcher uses only the standard libraries, compiles in a temporary directory and removes those classes on exit. For recording and replay, first build the matching CLI. From the repository root on macOS or Linux, run

```sh
(cd engine && ./gradlew :cli:installDist)
python3 labs/lasagne/run.py
```

In Windows PowerShell use

```powershell
Push-Location engine
.\gradlew.bat :cli:installDist
Pop-Location
python labs\lasagne\run.py
```

The first Gradle build can require network access. Keep the installed CLI's `bin` and `lib` directories together. To use another **trusted build of this branch**, pass `--cli PATH` pointing to its installed `bin/gastronomica` or `bin\gastronomica.bat`. On Unix, Lab invokes the installed launcher through `sh`. On Windows it uses the installation's Java entry point and adjacent jars directly to keep path characters out of the command interpreter. An existing complete experiment can be inspected without the CLI.

For a worked example use a previously unused output name.

```sh
sh engine/cli/build/install/gastronomica/bin/gastronomica --layers run study-01
python3 labs/lasagne/run.py study-01
```

## Inspect an experiment

1. Use **Open** to choose the whole study folder. It needs both oven runs, both balance files, all three preparation histories, the cuts, transfer register and configuration. A preparation-only folder needs a subsequent CLI bake. The viewer checks a present SHA-256 manifest for all 19 files. It rejects mismatches. A legacy folder without a manifest carries an unverified label and cannot be replayed through the panel. A manifest tests local integrity, without authenticating the source.
2. **Layers** opens at oven exit. Time runs left to right. Height runs upwards from the steel base in millimetres. The top boundary follows the recorded geometry. Select a time and height in the map or click a material in the narrow strip. The strip shows the composition order at the cursor time. Its colours identify material. They do not encode the selected scalar. The white trace follows the cell centre through its changing height. This is a one-dimensional diagnostic section with uniform lateral spread.
3. The two oven buttons select which recording drives the map and readouts. The second is the fixed 160 °C reference, even if the first is also 160 °C. The bottom traces follow the **same material cell number** in both calculations. The grey band denotes rest. The comparison temperature axis can start above zero. Read its ticks. The field menu selects temperature, peak since assembly, moisture, fat, starch conversion, denaturation, molten share of fat or the browning index. Missing substrate appears grey or as a dash. The heatmap uses the nearest recorded time and the containing cell. Thin cells can be narrower than one screen pixel. Use **Up** and **Down** for exact cell selection.
4. Select **Transfer** to see the source checkpoint name, source age, transferred mass, assembly temperature and water change of the **entire layer**. The upper readout still refers to one cell. The lower water change sums the current cell masses times their wet-basis moisture fractions within that layer, then subtracts its assembly water inventory. It is a net change, without identifying a particular transfer route. Source ages and preparation clocks are independent. A sauce hold can advance a material after the preparation chart ends.
5. The other views open at the end of each preparation. **Ragù** shows mass additions and reduction. Try the particle proxy during grinding. **Béchamel** shows a material-specific viscosity ratio. The two sauces use different reference models. Neither ratio is an absolute viscosity. Gaps indicate unavailable estimates. **Pasta** magnifies the forming interval above the complete preparation timeline. Rolling history refers to the single ribbon immediately before separation. The cut inventory includes the retained trim. The stress proxy is dimensionless.
6. Click a chart, drag the time control, use **Stage** to jump between operations or press **Space** to play or pause. **Home**, **End**, **Left**, **Right** and the minus and plus buttons navigate recorded samples. The speed button cycles through 1×, 12×, 60× and 240×. Times use elapsed minutes and seconds. Samples are 1 s apart in preparation and 10 s apart in the oven and rest. Display lines connect these observations. Playback can skip samples at high speed and never alters the numerical step.

## Run and compare

**New run** reads the CLI defaults and starts with the open study's settings if present. Choose **Use CLI defaults** to reset. Enter finite numbers with a decimal point. The CLI validates the physical and numerical ranges and can reject a configuration that cannot produce five sheets. Baking and rest times use 10 s increments. Choose a parent directory for the new timestamped folder. Existing destinations are refused. The panel remains available during computation. It keeps the earlier study visible until all new files pass the reader's checks.

**Verify replay** launches `--layers replay PREVIOUS OUTPUT` with a fresh destination and loads the result only after the CLI's byte comparison and the reader's manifest verification succeed. Incomplete runs remain on disk for diagnosis. This workbench does not modify existing recordings, install a service or write preferences. Close the window after any active operation finishes. To remove the workbench, no operating-system uninstaller is needed.

The [independent numerical audit](../../lasagne/audit.py) checks additional physical and conservation constraints. The reader checks structure, finite values, time alignment, cell geometry, identities and total mass agreement. Replay verifies reproducibility. Neither establishes experimental accuracy. Water uptake is sensitive to transport and pore assumptions. Some nominal condensed volumes exceed the available cell volume. The model floors gas porosity at zero. See [overpacking and grid effects](../../lasagne/Layers.md) before interpreting an interface or a surface peak.

## Verification from the source tree

Use the study from the example. Choose a new directory for any captures.

```sh
python3 labs/lasagne/run.py study-01 --test --cli-test
python3 labs/lasagne/run.py study-01 --window-test --capture lab-panels
```

The first command exercises the actual Swing panels off screen, probe lookup, timeline controls, 39 field selections and mass units. The optional CLI check executes a short edited experiment, rejects destination reuse, reproduces the recording, checks manifest equality and deliberately damages only a temporary test copy to verify rejection. An early panel incorrectly scaled the already gram-valued evaporation column by 1,000. The corrected test checks displayed mass plus evaporated grams against every cumulative input sample in both saucepan histories.

The second command opens a temporary desktop window, exercises its controls, writes six panel-only PNGs and checks disposal. These are Swing component captures. No desktop contents are collected. A development window test ran on Apple Silicon macOS with JDK 21. The viewer also read the earlier unverified pilot off screen. See the [platform qualification report](../../docs/CROSS-PLATFORM.md) for the release checks. Off-screen tests cannot establish GPU performance or manual cross-platform usability.

Conceived and directed by Alex Nicholson.

Developed with substantial AI assistance from OpenAI Codex and ChatGPT. This work follows the repository's [Apache 2.0 licence](../../LICENSE).
