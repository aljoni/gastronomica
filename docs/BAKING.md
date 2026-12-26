# Independent environments and baking

Core and CLI 0.7.0 · Gastronomica Lab 0.4.0 · Local development report

A cooking environment can now run before a specimen arrives and continue after it leaves. The most informative moment in the [oven demonstration](../labs/macos/examples/bake-cool.json) comes just after removal. The outer cells cool quickly while the centre keeps warming briefly. Repeat the run at another thickness and compare the interior before interpreting the crust.

![Installed Lab showing the developing loaf section](media/baking-section-developing.jpg)

## Try it

1. Launch Lab and choose **Oven**. Set 210 °C, press Space and let the empty clock run. The chamber is prescribed. Air, walls and tray reach the requested temperatures immediately. An extra empty minute changes the clock only.
2. Leave the initial batch at 300 g, water/flour at 65%, proof at 60 minutes and height at 45 mm. **Preparation** offers temperature, grid and seed. **Insert dough** prepares the mixture and starts a separate specimen clock. The chamber continues at its current age. The appearance seed has no influence on the equations.
3. Use 1× or accelerate up to 32×. Space pauses and resumes. While paused, a period advances one scientific second. At 15 simulated minutes press C, choose **Temperature**, then **Moisture** and **Material**. Press I to probe a cell. Return to Controls before moving the specimen.
4. At 35 specimen minutes choose **Remove to cool**. Both faces now exchange heat and moisture with room air. The board is a visual location. The oven keeps its own setpoint and clock. **Return to oven** resumes exposure. Environment settings are live. Save the experiment before changing header tabs.
5. For cookware, choose **Pan**. It starts at room temperature. Play to preheat. At 160 s add 15 g of butter at 4 °C. At 178 s use **Steak in the side panel** to keep the vessel. At 228 s move it to the board and watch the plate and butter for another 40 s. The toolbar presets start separate historical experiments. To cool the finite pan passively, lower its target to room temperature.

For exact times open **Experiment → Replay & verify** with [the oven](../labs/macos/examples/bake-cool.json) or [the charged pan](../labs/macos/examples/preheated-pan.json). The [gallery](GALLERY.md#baking-and-cooling) includes the same native views and a capture command. See [building](../labs/macos/docs/Build.md), [film production](../labs/macos/docs/Movie.md) and [the checkpoint and export schema](../labs/macos/docs/Reproduction.md).

## Capability inventory

| Status | Mechanisms and access |
|---|---|
| Existing Core exposed through Lab | Pan heating, room cooling, turning, optional bending/contact, medium heating, evaporation and drainage, moving cells, thermochemical fields, inspection and restart. The wheat preset also exercises existing ingredient addition, kneading, resting, fermentation and CO₂ retention. Only preparation inputs are editable. |
| Existing Core beyond Lab controls | [Mixture](../engine/core/src/main/java/org/gastronomica/Mixture.java) supports split, combinedWith, drain and skim. Stirring, grinding, arbitrary mechanical histories, external ingredient/material profiles, cylinders, spheres, custom layers and process extensions are available programmatically. Lab does not provide a general bench for these operations. |
| Implemented in this milestone | [Oven](../engine/docs/oven.md) advances zero or more separate slabs. Upper convection, radiation and vapour exchange act alongside tray conduction. Rack cooling, [pan attachment, detachment and accounting](../engine/docs/pan-lifecycle.md) keep independent ages. The new optional aeration law changes layer thickness and transport resistance as calculated gas and water volumes change and the matrix sets. |
| Partial or experimental | Thermal setting, gas pressure closure, crust index, yield, liquid accessibility and projected deformation require validation. Lab accepts a single specimen per run and a single butter charge on the independent plate. The CLI and Core permit separately prescribed wall, air and tray temperatures. Lab ties them to one setting. |
| Requires new science | Finite oven thermal inventory and door events, gas-cell vapour pressure, rupture and collapse, lateral fluxes and confinement, air circulation, liquid flow and basting, mechanical subdivision, irreversible deformation and reliable volatile decomposition products. |

### What belongs in a future frontend

A host can place a prepared slab on an existing device by passing it to `Oven.advance` or `PanPool.advance` using a contact patch. Preserve each returned device. The mutable slab must have one owner. Omission removes it from the exposure list. Advance it separately using rack or other boundaries. Multiple slabs in a prescribed oven do not compete for heat. The pan can advance several patches with common orientation and support assumptions. `StripAssembly.attach` and `detach` support a previously prepared mechanical assembly and an existing plate. `PanBalance.of` requires the original plate temperature and each current column once, including removed samples.

All these APIs are Java 21 without a renderer dependency. The [portable Java adapter](../labs/macos/docs/Worker.md) under Lab is a second integration path. It assigns demonstration presets, checks commands, advances the scientific objects in whole-second ticks, emits immutable observations and serialises replay state. Swift schedules actions and selects views. A frame or audio callback cannot change the numerical state. [CLI scenarios](../engine/docs/oven-cli.md) use the same Core methods. The different command grammars serve different callers.

Lab can move its active specimen out and back. It cannot import a second specimen from another running experiment. Future host work should add a specimen registry, explicit placement and ownership transfers, combined session checkpoints and a shared action vocabulary. Those tasks can reuse the existing scientific interfaces. Genuine interactions between pieces, such as occlusion and mechanical contact, need additional equations.

## Observations and evidence

The reference [scientific run](../engine/docs/baking-study.md) and native demonstration use a 40-cell slab, seed 2743 in Lab, 26 °C preparation, 22 °C room, 12 W/(m² K) upper convection, emissivity 0.90, 35 W/(m² K) tray contact, 0.012 m/s transfer and 1200 Pa vapour pressure. The oven is 210 °C. The study uses a specimen time origin. The recording inserts at environment time 60 s.

| Time since loading | Mass g | Height mm | Midplane °C | Upper cell °C | Upper cell water, wet % |
|---|---:|---:|---:|---:|---:|
| Insertion | 299.93 | 45.00 | 26.00 | 26.00 | 46.39 |
| 15 min | 291.16 | 57.88 | 60.35 | 125.13 | 2.27 |
| 35 min, lift | 279.56 | 59.06 | 86.90 | 159.69 | 1.03 |
| 1 min cooling | 278.48 | 59.03 | 87.15 | 88.69 | 3.70 |
| 5 min cooling | 276.40 | 59.02 | 81.34 | 54.97 | 7.16 |

The small pre-insertion loss belongs to the preparation ledger. Centre temperature is interpolated at current half-depth. Centre moisture and setting use a nearby cell. Reconstructed surface estimates differ from cell averages. The crust proxy can decrease during moisture redistribution. An imposed vapour pressure can cause condensation, including unrealistic supersaturation at low settings. There is no atmospheric water inventory or fog model. The tray rejects initial footprints over 0.045 m² in Lab. Core permits a wider mathematical slab.

At 178 s the pan session has reached 183.58 °C and retains 14.39 g of the original 15 g butter. Placement changes the nominal area coverage immediately. Neither the plate state nor the medium mass and enthalpy jumps. After 40 s of separate cooling, the plate is still heating at a target of 232 °C and has reached 221.74 °C. These are illustrative device parameters. This experiment supplies no empirical validation of the film.

**The published comparison failed.** In [Kinner et al.](https://doi.org/10.1007/s13197-020-04945-x) the lidded, steam-treated loaves warmed much faster than either simulated geometry. Nine of nine target temperatures were missed within the 90 minute window with the full tin-height proxy. Even at half depth only three crossed. The [retrospective analysis](../engine/docs/toast-comparison.md) retains the failures, checks the nominal mass, and isolates expansion and external vapour transfer. The recorded predictions were left unchanged. No measurement table is included. The next experiment needs measured footprint, rise, contact, wall temperatures, side heating and humidity together. The discrepancy cannot be uniquely assigned to the gas law.

## Verification on the development Mac

Apple M2 Max, 32 GiB, macOS 27.2, Java 21.0.13.1, Gradle 9.5.0. See [commands](DEVELOPMENT.md#local-checks).

* Clean Gradle build and CLI install passed. JUnit XML recorded 205 Core and 48 CLI successes, zero failures, errors or skips. The resulting JAR equals the bundled pin. Reaction outputs, historical mechanical forecasts, diagnostic exports and the baking study tables and plot reproduced byte for byte. Twelve prior private archive outputs also matched in a separate run. That archive is outside this repository.
* [Oven tests](../engine/core/src/test/java/org/gastronomica/OvenTest.java) include radiation, gas expansion, humidity, multiple loads, replay, grid and time sensitivity and identity invariance. From `engine` run `java -Xmx512m -cp core/build/libs/gastronomica-0.7.0.jar tools/baking/Sweep.java` to repeat the additional 216 combinations of starting conditions with one hour of baking, exact observation restore and 15 minutes of cooling. No combination failed the ledger checks.
* The [CLI and worker comparison](../labs/macos/Tests/oven_parity.py) matched five observations, including 160 cells. The previous 360-cell comparison also passed. The 144-case stress run covered 172800 s with maximum absolute residuals of 6.06 × 10⁻⁸ J and 1.59 × 10⁻¹⁴ kg. The 480-tick replay and four additional hour-long histories passed.
* The installed app generated 14 baking and pan captures, two action histories and profiles, and verified both terminal checkpoints by restart and replay. Metal regression checks exercised the oven, placement, cooling, four section modes and prior sample layouts. Twenty audio checks and scheduler checks passed. The 46 s film contains 1380 native frames and stereo procedural sound. It is an offline render with a telemetry overlay.
* The study's 40-cell, 2100 s bake took a median 93 ms with expansion and 83 ms fixed, excluding display and snapshot transfer. The separate live graphics benchmark measured 64.07 presentations/s at 1047 × 726 pixels, Balanced, in the existing 12× bacon trial over five seconds. That number describes this run of the strip benchmark only.

See the [calibration and evidence policy](EVIDENCE.md), [AI development statement](AI-DEVELOPMENT.md) and [prior verification report](VERIFICATION.md). Gastronomica is experimental and cannot establish food safety, microbiological risk or suitability for consumption.
