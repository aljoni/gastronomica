# Gastronomica Studio · Digital Culinary Workstation

**Studio 0.3.0-alpha** · [Downloads](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.3.0-alpha) · [Install and verify](release/pan/INSTALL.md) · [Frying pan walkthrough](release/pan/Start.md) · [Scientific limits](release/pan/SCOPE.md) · [Corrections](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md)

Choose **Frying pan** to investigate the finite metal pan. Choose **Arrangement → Demo** for the earlier egg and cream experiment. These experiments use different thermal boundaries and separate histories.

## Kitchen and Arrangement

[Arrangement guide](DCW.md) · [Track controls](ScoreTracks.md) · [Camera and rendering](Camera-and-render.md)

**Kitchen** lets you perform an experiment. **Replay** lets you watch it again. **Arrangement** lets you change the conditions, compare the results and decide how to present them. Each workspace uses Gastronomica Core.

Choose the package for your desktop and check its checksum before extraction. The macOS Apple Silicon, Windows x86-64, Linux x86-64 and Linux ARM64 packages include a Java runtime. Keep previous versions and personal projects outside the installation folder. Open trusted files only. Review the [platform notes](release/pan/INSTALL.md) for installation steps, system requirements and the checks performed on each target.

## Start with one decision

Choose **Arrangement → Demo** or open [Cream-timing.dcw](examples/Cream-timing.dcw) in Arrangement. Both runs start with 100 g of egg at 20 °C and a prescribed pan boundary of 145 °C. Both use three spatula strokes. The reference B receives 20 g of double cream at 6 °C after 51 s. The editable run A receives the same addition after 62 s.

1. Choose **A / B** and **Measurements**. Seek to 51 s on the lower ruler. Compare the local probe with the mean temperature. Which reading changes most near the added cream?
2. Seek to 100 s. The supplied model predicts mean temperatures of 91.30 °C in A and 92.13 °C in B. Look at the mass and water traces to see how their histories differ.
3. Select the gold cream event in **Ingredients**. Drag it from 62 s to 60 s, or edit **Simulated second** and choose **Apply**. B stays pinned. If an edit creates a conflict, fix the indicated event or choose **Undo**. Use **Save As** to preserve your version.

![Editable cream event at 62 seconds beside the calculated temperature field in the pan at 51 seconds. The probe and mean temperatures show different readings.](../docs/dcw/pan-temperature.png)

*The inspector describes the selected event. The camera, field and playhead show the current state. Each of the 33 × 33 cells in this example represents a depth average where material is present.*

## Record and replay your own experiment

Start with the [51-second kitchen](examples/Fork.tsv) or perform the [pan experiment below](#at-the-hob). Leave recording set to **Full**. Choose **Replay** to watch the recorded actions on the simulation clock. Pause, seek, inspect or start an independent kitchen from a whole tick. **Arrangement** also accepts a working copy of the current Full recording, including unsaved actions. Pin A as B before editing if you want to retain a comparison.

| File | What you can recover |
|---|---|
| Full `.gstudio` or exported `.tsv` | Experimental actions and timing for verification, Replay and Arrangement |
| Extended `.gstudio` | The current computational state for continuation. Earlier actions are unavailable for Replay and Arrangement. |
| `.dcw` | Experimental inputs, optional pinned comparison, measurement configuration, presentation tracks and verification data. Save before closing. Undo history and unkeyed camera moves are temporary. |

## Direct a shot while time stands still

Open [Tin-section.dcw](examples/Tin-section.dcw). Play through seconds 5–11 on the upper **Show** strip. The camera and section plane move while the lower physical clock stays at 100 s. The changing width is the chord of a circular layer stack. The model calculates variation through depth only.

![Studio on macOS showing a moving cut through the tin at a fixed 100 simulated seconds, alongside a 12-layer thermal section and base and top temperature traces.](../docs/dcw/tin-section.png)

Drag to orbit, Shift-drag to move the target and scroll to dolly. **Key pose** stores a view. Move a green key on the **Views** rail to retime a scientific overlay. **Render** exports A's programmed camera over a chosen presentation interval. PNG needs no external encoder. Silent H.264 video requires a local FFmpeg with libx264.

## Interpret the results

The screenshots show the running application on macOS with Metal. The software renderer uses simpler shading. Graphics settings leave the physical experiment unchanged. The solver's recorded grid and the choice of model can change numerical results. The [calculation notes](ScoreRun.md) explain what is sampled and how changes invalidate earlier work.

The cream comparison changes the timing of an emulsion containing several constituents. It cannot isolate a fat effect. Colour, texture and blade graphics are illustrative. No independent physical measurements are supplied and these predictions cannot determine food safety.

Alex Nicholson conceived and directs Gastronomica. OpenAI Codex and ChatGPT assisted with research and generated substantial parts of the implementation, tests and documentation. See [how the project is developed](../docs/AI-DEVELOPMENT.md).

---

## Kitchen reference inherited from Studio 0.1.7

The following material preserves the original controls and protocols. For earlier versions use the [0.2.0-alpha instructions](release/dcw/INSTALL.md) or the [0.1.7 instructions](INSTALL.md).

**Historical 0.1.7 reference.** Save to a new location outside the application. Preserve previous versions and use copies of older experiments. This application cannot assess food safety.

## At the hob

Open a copy of [Fork.tsv](examples/Fork.tsv) from the examples. The paused kitchen has just completed its first stroke, at 51 s. Choose **Pan → Prepare**, leave **Double cream · left**, **20 g** and **6 °C**, then choose **Pour cream into pan**. The addition takes effect at this simulation time. Only one pour is supported. Choose **Spatula**, drag right to left through the patch inside the ring and release. Each drag takes one simulated second. **Esc** puts the tool down. Advance with **+10 s** or **Run**, pause and try another direction. Choose **Inspect** and click a cell in the emulsion or temperature field. **Kitchen** returns to the pan. **Mesh** toggles the grid. Use **Save As** and **Verify**. Reopening your file preserves both feeds. The spatial portion cools in place if you change the boundary. Remove exports both inventories.

From empty, add 100 g egg at 20 °C to Pan. Select the grid in Prepare, then **Flow pan**. The default is 33 × 33. The grid is recorded. Set the pan to 145 °C and Apply, advance 50 s, then use the spatula. You can also pour immediately after projection, before applying the heat. The older **Spread** and **Layer bowl** operations use a different, 37-parcel model and do not accept this addition.

[Equations, comparisons and replay](Incorporation.md) · [Reading the surface](FlowSurface.md) · [Butter and chicken regressions](Lipids.md)

This shallow horizontal model tracks two sets of constituents and temperatures. The deposited shape is prescribed. Display smoothing is local, optics are illustrative and grid effects remain visible. Individual curds, folding, separate fat melting and tissue drainage are unresolved. Metal quality and the software view do not select the scientific grid.

**Extended** can now retain the interacting oil film or the mobile layer. Save a Full record before switching. Extended verification covers the current checkpoint. TSV replay from admission is available in Full. The 13,897 s residual failure remains a recorded limit for the legacy sheet. Existing supported files through 0.1.6 are read as earlier versions, with a fresh filename required for migration. Older software cannot read new records.

## Earlier controls and protocols

The following notes describe earlier workflows still available in this version. The sections above take precedence for flow, continuation and current limits. See the tagged source for build instructions.

### Earlier experiments

**Layer two materials.** Start a new Full kitchen. Select Pan and add 10 g oil at 20 °C. Select Bowl and add 100 g egg at 20 °C. Stir, advance 10 s and stop stirring. Select Pan and choose **Layer bowl** on the room toolbar. Set Pan to 145 °C and Apply. Try 110 s, then **Spatula** and drag across the pan. The footer shows the separate film. Move & inspect → Details gives both inventories. Change Pan to 20 °C to cool. **Remove both** exports the matrix and film.

**Continue past 900 s.** For example, start with a single wet sheet. In a new Pan add 100 g egg at 20 °C, then choose Spread. Save before selecting **Extend…**. Continue with a fresh filename. A Full dry sheet can branch even at its recording limit. Extended saves support continued experiments and current-state verification without full action replay or TSV export. The tin has an independent 900 s limit. Numerical failures can still stop an experiment. See [recording and drift tests](Extended.md).

[Material and display model](Ingredients.md) describes the earlier preview. The earlier protocol notes describe their original versions. Where the recording, rendering or interaction changed, use Ingredients and Extended first.

## Try the kitchen

[Direct controls](Direct.md) · [Read the reconstructed surface](Materials.md) · [Detailed plan and probes](SpatialCooking.md)

For a depth-resolved trial, follow the steps below. In the pan, choose **Spatula** and drag inside the ring. **Mesh** shows columns and **Inspect** opens depth probes. Select **To board** for resting. Save a branch before changing inputs.

Starting empty, select Bowl, add 80 g of Egg at 20 °C, stir for ten seconds and stop stirring. Move the whole batch into Pan, set the boundary to 145 °C and apply. Choose **Spread** and advance the clock. The initial mixing treatment is homogeneous. A stroke moves every active station forward by one second. In Full, the 900 s session budget applies to the spatial projection, including rest.

Bowl mixing remains homogeneous. The pan adds the optional [moving columns](Bed.md) with [reproducible actions and save protocol](SpatialRecord.md). Its 100 Hz motion and 10 Hz thermal settings remain fixed and explicitly recorded. The tin continues to have independent numerical options.

## Two independent controls

**Graphics** affects the kitchen view only. Select **Approach** to frame cookware or **Reset** for the room. The scene starts without annotations. Click cookware directly or turn **Labels** on. **Inspect** opens the scientific view. The earlier schematic overview is under **Stations**. The selector changes the rendered scene immediately and has no corresponding experiment action.

| Preset | Kitchen image relative to panel width and height | Circular segments | Illumination |
|---|---:|---:|---|
| Software | 1× or 2× per axis before resolve | 160 | Original orthographic room, CPU shadows and analytical highlights |
| Metal Light | 0.70× | 48 | Reduced lighting, no daylight shadow map or textured reflections |
| Metal Standard | 1× | 96 | 2,048² daylight shadow map, material textures and window reflections |
| Metal Fine | 1.55× | 160 | 4,096² shadow map with additional filtering and the same material system |

Metal caps the offscreen image at 3.6 million pixels. The GPU produces colour and station ID attachments from the same geometry. Apple Silicon uses a synchronous readback into Swing. The last scene draw in ms covers geometry, rendering and readback. It excludes physics, application chrome and final screen presentation. When idle the image is cached. This figure is not a sustained monitor frame rate. The controls are cost presets. A lighter preset can run slower on a particular computer. The scientific close-up retains the independent CPU renderer for identical field conventions. If Metal cannot initialise, Studio retains the earlier software room.

**Tin grid** affects the mathematical experiment. Choose 12 cells at 4 Hz or 24 cells at 8 Hz before Fill tin. The choice is saved, checked at replay and locked for this preparation. Save before filling to make a matched comparison. One 840 s case differed by 19.07 K in mean absolute temperature across the shared depth. [Sensitivity and persistence](Numerics.md) describe the trial matrix. No solver or grid changes automatically. In bulk mode the five stations keep their original models. A busy host can run slower than requested. LIVE gives the achieved average simulated seconds per wall second since Run. The scheduler bounds outstanding wall-clock time and advances at most one complete physical second per service interval. This slows presentation without skipping physical steps.

### How to read the image

The [perspective room](natural.md) adapts the Lab skillet, scientific coordinate system and material conventions. The [lighting audit](Finish.md) traces the point of reuse of Lab and Lasagne. Full-scale kitchen architecture and optical finishes are illustrative. Shadows and reflected window cards respond to the camera and scene. The cards do not trace reflections of moving objects. Visible heaters indicate requested boundaries. No recorded footage, decorative bubbles or hidden physical progression are used.

Bulk room visuals are illustrative. Bowl and Pan use a static volume inversion where applicable. Inspect retains a schematic bulk glyph. The pan sheet and the tin resolve depth. Only the tin reports pore pressure. A rim is a reference, never a height constraint.

## Start in the kitchen

You start on an empty worktop. Click cookware or its name and use **Prepare** to add an ingredient or set the pan and oven. **Stir** toggles mixing. **Move & inspect** opens the mass, composition, transfer and division controls. Select an empty destination to divide. To combine, move a compatible batch into an occupied station. Select Prepare to return to the ingredient drawer. All stations advance together when you run the clock.

Double-click a station or use **Inspect**. For the tin, choose a field, switch to Section and probe by cell. **Kitchen** or Escape takes you back. **Stations** opens the optional dashboard and event record. See [room controls](Room.md). Drag to orbit, Shift-drag to pan and scroll to zoom. Labels, furniture and optical finishes carry no physical significance.

Choose **Save As** before changing a boundary. Open a trusted saved kitchen or a Full export to compare alternative interventions.

## Inspect your own experiment

Select a station on the overview, then its **3D** tab. Bulk batches in the pan, bowl, board, worktop and oven use **illustrative volume markers**. Uniform colours show a single Core reading. Switch to Stations to change selection. Drag to orbit, scroll to zoom and double-click to reset. [View and field conventions](Viewport.md) explain the adaptation of Lab's camera, mesh and cookware methods.

For depth data use **3D Tin**. Choose the grid and weigh a fresh mixture, choose Fill tin, set an exposure and Apply. Try +10 s or Run. Select a field, switch between Section and Whole and drag the probe. Its readout always follows the same numbered cell. Tin and bulk preparations share the clock. Age zero starts at admission. At tin age 900 s the whole clock stops. Save a branch before filling if you want a longer bulk run. This single fill has no transfer to or from the other five stations. The tin calculates heat capacity, pressure, layer heights and axial fields. Each cell is uniform across a disc. [Tin protocol](Spatial.md) describes the solver settings and restrictions.

Open a trusted 0.1.0, 0.1.1, 0.1.2, 0.1.3, 0.1.4, 0.1.5 or 0.1.6 kitchen or record to branch from the original alpha. Save into a fresh file. Older builds cannot read 0.1.7 records. An active pan sheet adds a length-prefixed image to GSA2 and each saved record identifies the current Studio build. Camera, field, display speed and probe position are presentation preferences and do not alter experimental data.

## Try an empty kitchen

1. Launch Studio. The kitchen starts paused and empty. Choose **Worktop**, select **Egg**, enter 100 g at 20 °C and click **Add to worktop**. Egg here is homogeneous, already out of the shell.
2. Select **Move & inspect**. In the inspection column select **Pan** as the destination. Click **Move entire batch**. Choose **Prepare**. Set the pan to **160** and click **Apply**. The two heating inputs take whole degrees from 0 to 350 °C. The displayed boundary changes instantly.
3. Choose **Stir**, then **Run** at 1× or 4×. Observe mass, water and protein. While running you can select other stations. For exact timing, pause and step by one or ten seconds. **Details** pauses the whole kitchen and lists every mass pool, history and boundary ledger.
4. In **Bowl**, add water, then flour. Choose **Move & inspect** and use **Divide** to send 50% to an empty **Oven**. Return to **Prepare**. Set an oven boundary and compare hydration and temperature as the original batch continues to heat. Try stirring one portion. These are optional experiments. The kitchen has no recipe sequence.
5. Select **Pan**, choose **Move & inspect** and move its contents to the empty **Board** for room exposure. Stirring is attached to the station and stays there until stopped. The board cannot cut or generate new exposed surfaces.
6. **Save As** a new .gstudio file. Close the app, reopen it and use **Open**. **Verify** replays your actions from empty and compares the full Core image. Save a branch under another name before changing a boundary. Save updates the active file. **Export** writes a TSV that **Open** can independently replay. Use trusted files only. No automatic cloud storage or telemetry.

The bulk stations hold five simultaneous homogeneous batches alongside the optional tin. Add to an occupied station or move into it to combine compatible batches. Dividing a homogeneous mass preserves its allocated history. **Remove** records export from the physical system. The station is then available again. Time covers all five bulk stations and the optional tin, including resting material. Only complete seconds enter the record. The scheduler is independent of repaint and pauses on a long system delay. Mac shortcuts include ⌘N, ⌘O, ⌘S, ⇧⌘S and ⌘Return. Guide and file operations pause the clock. Unsaved changes prompt on replacement or close. A kitchen is limited to 86,400 s and 512 non-clock operations.

## Scope of the five bulk stations

* 20 Core catalogue entries excluding active yeast. Weigh 1–5,000 g at 0–100 °C. These are input limits, not validated ranges. The solver uses prescribed spatially uniform heat and moisture boundaries. Neither cookware thermal inertia nor a finite oven atmosphere is inferred from these controls.
* Mechanical stirring is a treatment index. There is no resolved blade, whisk, foam generation, protein network, contact map or spatial geometry. The tracked material structure consists of reduced model indices. Combining compatible batches assumes immediate bulk combination. It can begin at full uniformity.
* Fat melting and dispersion are outside this bulk kitchen model. Oil and butter remain separate single batches. Heating or cooling some mixtures across a lipid phase change is rejected. For a thermal test use an already warm boundary and, for example, milk at 40 °C or beef at 50 °C. These are computational initial states only. A cool room may take a specimen back across an unsupported transition. The run then pauses, retaining the last complete step. A failed multi-second step rolls back the entire request. Select another boundary or remove the unsupported load before continuing.
* Ignore apparent colour or icon size as a material measurement. No cavity or pressure state is active at these five stations. Scientific results cannot establish sensory quality or safety. See [original alpha protocol](Protocol.md) and the engine documentation in the repository.

## Earlier 0.1.7 source and verification

Start with the [0.1.7 source](https://github.com/aljoni/gastronomica/tree/studio-v0.1.7). Build from the repository root with an arm64 JDK 21 including jpackage, Apple command line tools and iconutil. Use a new absolute target on a volume with space. No third-party UI libraries, assets or downloaded content are required.

~~~sh
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
out="$PWD/../studio-local"
bash studio/build.sh "$out"
app="$out/Gastronomica Studio Incorporation Preview.app"
"$app/Contents/MacOS/Gastronomica Studio Incorporation Preview" --verify "$out/records/parallel.gstudio"
open "$app"
~~~

For the window interaction checks on a graphical desktop, use the same JDK and new sample location. The second command launches a fresh process.

~~~sh
"$JAVA_HOME/bin/java" -cp "$out/input/*:$out/test" org.gastronomica.studio.WindowCheck create "$out/windows"
"$JAVA_HOME/bin/java" -cp "$out/input/*:$out/test" org.gastronomica.studio.WindowCheck resume "$out/windows"
~~~

The same two window commands with ViewCheck in place of WindowCheck and a fresh name in place of windows exercise the spatial station, selected pan, cell probe, replay and restored branch. Use RoomCheck with another unused destination to check selection, simultaneous preparations and replay in the whole kitchen. Run SpatialRange with the same classpath and no arguments for the additional 56 tin tests. These are numerical checks only.

The packaged launcher accepts --check-metal for a runtime compilation, draw and six-ID test. Run org.gastronomica.studio.NaturalCheck with the test classpath and a new directory to reproduce the offscreen camera and equal-kitchen checks. RoomTest targets the preserved software view and writes into the current directory. Run it in an empty scratch directory. The [mesh audit](Finish.md) and [numerical checks](Numerics.md) explain the distinction between hardware performance and scientific evidence.

For a reproducible issue, keep an unchanged copy of the last good .gstudio, its exported TSV if available, the attempted operation, target and simulated time, error message, operating system version and the application checksum. Analysis should distinguish rejected unsupported interactions, numerical warnings and UI failures. Session files include experiment inputs. Review them before sharing.

Studio includes a Java runtime with its own notices. The Mac application is ad hoc signed and unnotarised. Follow the [0.1.7 platform instructions](INSTALL.md) and keep system protections enabled. Save experiments outside the installation directory.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Project source under Apache 2.0. See LICENSE, NOTICE and THIRD_PARTY.md.

[Download the editable Composing a Kitchen projects](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Composing-a-Kitchen-Projects.zip) · [Rebuild and qualify 0.2.0-alpha](release/dcw/README.md)
