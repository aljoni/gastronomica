# Lipids VI · Branch Lab and offline inspector

**Quick comparison.** Open VI-Inspector.html in the offline download, or Inspector.html in a local build, for the six built-in histories. The initial display shows the same reference cell in a horizontally moving specimen and a fixed control at minute 90. Drag either grid to rotate both. Click an exposed face or a section square. The two selected cells follow the same material coordinates through time. Switch **Field** to **Displacement**. A small movement may be easier to read as millimetres in the probe or as a change in the volume ratio J than by eye.

## Start the calculator from source

Use a trusted checkout or extract the Branch Lab source package. From its root choose a **new** output folder. The examples use `MyLab`. Keep the source and output in a writable, trusted local directory. Install Python 3.9 or newer and an OpenJDK 21 installation with both `java` and `javac` on PATH. The code uses only the standard libraries. No external service, runtime download or Studio installation is required.

On macOS or Linux run

~~~sh
python3 -IB research/lipids-vi/desk/install_lab.py --generate MyLab
python3 -IB MyLab/lab.py --open
~~~

On Windows run

~~~powershell
py -3 -IB research/lipids-vi/desk/install_lab.py --generate MyLab
py -3 -IB MyLab/lab.py --open
~~~

If your Python installation uses a different launcher, substitute its command. To select your own browser, omit `--open` and open the printed loopback URL. Keep the terminal open to calculate new histories. Stop the calculator with Control-C. The server accepts one request at a time. It binds exclusively to 127.0.0.1 on an automatically assigned port and accepts only a branch time and outlet setting for calculations. Do not expose it through a proxy or on a shared host. Host and Origin checks limit browser access. They do not authenticate other local programs.

The installer compiles seven Java files, generates six histories and 37 paired Moving checkpoints, validates the record against the public field checks and tests a complete 100% control. The short calculation does not reproduce the full scientific matrix. Review the printed SHA-256 comparison with the recorded reference. Investigate any discrepancy before claiming equivalent results. A full study can be inspected using the procedure below. For an interrupted or damaged installation, use a fresh destination. A local inventory detects accidental changes at startup. It cannot authenticate code or replace a trusted source.

## Make an alternative history

1. Start the optional calculator as shown above. Its local page enables the outlet controls. Opening the HTML file directly supports playback and reopening saved branches without any server.
2. Pause at 90 minutes. Set the West outlet to 10% and press **Calculate branch**. The intervention always uses the latest displayed five-minute sample of **Moving**, regardless of the active comparison. The percent multiplies the external West collector conductance for both liquids. The East outlet retains its original setting.
3. The local solver loads a complete checkpoint, advances from it and sends back the new history. Only this operation recomputes physical states. A is the unaltered Moving history, B the alternative. At the chosen sample the two histories still agree. Advance one sample and compare **West well pressure**. In the 90-minute intervention test, at 95 minutes A read 132.376 Pa and B read 177.050 Pa. The well can store liquid and return pressure to the specimen. The cup is downstream of that well.
4. Try the 100% control at 100 minutes. This matches the unmodified conductance and all moving-reference readings must agree. At 150 minutes the specimen loses plate contact and stops discharging into the wells. Outlet changes persist to the end of the history, including while stored liquid drains. The last available branch point is 145 minutes. The precomputed West restriction case instead uses 2% for the second hour only.
5. Use **Save B** to download an inspectable branch. After swapping, use **Save A**. Each tab holds up to six additional histories. Save those you need before closing the tab. **Open branch** can read a downloaded file into either the local tool or the offline viewer. Imported histories are labelled. No file is sent to the solver. Branches do not modify any original record. A saved branch contains sampled observations and its intervention, without the full internal state needed to resume arbitrary calculations.

Branch files carry the parent study SHA-256, branch history SHA-256, model sample times and the intervention. The browser checks the same parent digest, intervention ID, unchanged prefix, array sizes, finite values, stock and geometry constraints, combined mechanical work and reported centre readings. A 100% branch is checked at every sample. An imported digest checks consistency only. It cannot authenticate the producer or independently confirm the calculation. Use original build-bound checkpoints to reproduce a result. A branch cannot be chained from an imported file.

## Inspect the numerical representation

* All volumes begin at 55 °C, with lipid already liquid. Moving and Fixed use dispersed enriched cells under a step to 90 °C. Gradual heat reaches 90 °C over 75 minutes. The upper and lower layer experiments move the entire enriched class. Initial material masks therefore change even when selected indices agree.
* The reference box is 120 × 80 × 80 mm. It has 12 × 8 × 8 elements, indexed from zero with X fastest. Z increases upwards. The origin is the reference corner at the base. The admitted deformation is a single global horizontal stretch. About (60, 40) mm, X and Y distances scale by √J and Z stays fixed. J is current volume divided by original volume. The moving solver predicts that one mode under prescribed driving and constraints. **Shape** changes the displayed map only. **Outline** marks the original box. **Current probe** and the three displacement fields use the calculated map in both viewing modes. The projected footprint remains defined when the specimen is off the plate.
* The signed axis legend under a block names the visible sides. **Plane** specifies the cut normal and two section axes. With Cut checked, rotation selects the nearer side for removal. The highlighted slider chooses the section layer. Arrow keys also rotate when a block has focus. The flat section exposes the selected probe even when an outer face hides it. Colours represent cell values without interpolated surfaces. Both sides use one scale. **This sample** rescales at each five-minute boundary. Net flows and signed displacement use a symmetric scale.
* The centre temperature uses eight central material cells. Change α is a hypothetical irreversible exposure variable. Cell pressure is gauge pressure relative to the collector. Retained and mobile aqueous and lipid inventories are in mg per element. Net outward flows in mg/s sum all faces on the last four-second solver step. Negative means net inflow. There is no flux step at time zero. Neither velocities nor individual pathways can be recovered from net flow.
* Enriched labels pool the initial enriched class. In the grid each is a subset of retained plus mobile material. In a cup each is a subset of delivered mass. Never add these again. Local attribution is sensitive to numerical mixing. Tiny contributions do not resolve a physical path. Cup percentages refer to each phase separately and a dash means nothing has been collected. Storage in each upstream well is the combined mass of both liquids.
* Both charts hold samples as steps. Click a trace or scrub the clock to pause and seek. The comparison is B minus A, computed before rounding. Space toggles play when the page body has focus. At the default 300×, one five-minute record passes each second. At 12× it takes 25 seconds. The clock may move between samples while data remain at the displayed sample. The server's calculation speed is independent of playback.
* **Cell CSV** and **System CSV** cover both selected histories at all 37 samples. **Grid CSV** includes all 768 cells per arm at the current sample. Each export identifies the history, recorded time in seconds and whether the case was recorded, computed locally or imported. Cell exports include reference and current centre coordinates and derived displacement in mm. Original view.json exports the entire embedded record, unchanged by branch creation.

## Rebuild and scope

A browser with JavaScript, Canvas, DecompressionStream and Web Crypto is recommended. No server is needed for standalone playback. The optional calculator and offline viewer share the same sampled histories. The script checks all 222 grid records, including central probes, current dimensions, bulk density, minimum void fraction, stored energy plus dissipation against applied work, and combined liquid conservation. The full numerical study separately audits individual phase and origin closure.

If you already generated the full study, use a new destination and substitute its output directory for `Study`. From the source root, run either of these commands. The first needs only Python. The second recompiles locally, compares the supplied record and every paired checkpoint byte for byte with the new calculations, and refuses a mismatch. It does not execute classes from the study. Checkpoint bytes can depend on the compiler. On Windows substitute `py -3` for `python3`.

~~~sh
python3 -IB research/lipids-vi/desk/build.py Study/Main/view.json Inspector.html
python3 -IB research/lipids-vi/desk/install_lab.py Study NewLab
~~~

These are controlled computational experiments. No calibrated tissue constitutive law, evaporation, explicit phase change, unconstrained deformation, validated physical predictions or food-safety assessments are presented.

Copyright 2026 Alex Nicholson. Original software is distributed under the [Apache License 2.0](../../../LICENSE). Preserve the [project notice](../../../NOTICE). The [attribution guide](../../../THIRD_PARTY.md) distinguishes software licensing from terms for scientific observations and source materials. A locally installed kit includes these project files. No Java or Python runtime is bundled.
