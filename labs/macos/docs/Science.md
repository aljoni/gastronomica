# What Lab computes

Use [the 0.4 worker guide](Worker.md) for independent environments and the [oven formulation](../../../engine/docs/oven.md) for gas, setting and rack boundaries.

The [0.3 strip demonstration](Mechanics.md) uses new mechanical boundaries, pooled liquids and optional finite heat capacity. Its cells, coverage and exports are described in [Reproduction](Reproduction.md). The following describes historical projections and boundary choices.

**This page describes the 0.1 reference protocol.** For the archived 0.2 worker, geometry, expanded observations and GLAB format, start with [Refinement](Refinement.md), [Contact](Contact.md) and [Reproduction](Reproduction.md). The earlier 0.1 worker and library remain available in `research/legacy/` and `lib/` for comparison. The test commands below use the current Lab worker with Core 0.6.0. They include the fixed reference mode.

Lab 0.1 used Gastronomica 0.4.0. **Never use its temperatures, colours, timers or other indicators to decide whether food is safe to consume.** No microbiological, safety or nutritional assessment is available.

[Experiment.java](../Engine/Experiment.java) makes ordinary `Mixture` objects, projects them onto `PorousFood` slabs and supplies external conditions. All heat, water, reaction and energy calculations occur in the unmodified Java library. The application cannot write back a colour, a visual deformation, an estimated degree of cooking or a sound into a cell. The sample name chooses a projection and materials at setup. Once created, all columns follow the same solver path.

## Interpreting a reading

The food is a collection of adjacent columns. Each column is one through-thickness calculation. Heat and water cross interfaces **within** a column. Columns exchange nothing with one another. Area determines total mass and the face exposed to a boundary. The edges of the footprint are excluded. A 3D cutaway displays a projection of these data. Marbling, irregular edges, particle placement and variations within a given depth and region have no additional solved lateral field.

- Cells stay in their original material order. In a region of depth L with N cells, cell i is centred at `(i + 0.5) L / N` from the original lower face. After turning it is this far from the top. Turning changes exposure and preserves the profile. A surface reading is an average over the adjacent finite cell. The displayed centre interpolates between adjacent cells when N is even.
- `depthMm` and one-face area `faceMm2` prescribe the slab. `volumeMm3` is the individual transport volume. Summing it gives the original slab volume even after drying. Local apparent density in kg/m³ is `1e6 × massG / volumeMm3`. Thickness at setup changes mass, transport distance and discretisation. Changing the seed affects the appearance only.
- `bulkVolumeMm3` is a **different estimate** from the nested bulk observation. It uses mass excluding CO₂ times an inherited specific volume plus an ideal-gas estimate for CO₂ in bubbles. `aeration` is bubble volume divided by that bulk volume. These preparations contain no yeast or injected CO₂, so aeration remains zero. Steam is outside that estimate. `porosity` instead estimates the spatial cell fraction unfilled by water, fat, protein and other matrix material at assumed component densities. It affects vapour mobility. A fall in bulk volume or a rise in porosity does not establish shrinkage. The transport grid remains fixed. Neither estimate determines a new thickness, area or contact pressure.
- `temperatureC` and `peakC` give the computed temperature and maximum temperature history. `massG`, `waterG`, `proteinG` and `fatG` are current ledger masses. The displayed components are a subset of total mass. `moisture` is wet-basis `waterG / massG`. These preparations have no ice.
- `associatedG + mobileG = waterG` is the instant sorption partition. The associated term estimates uptake at sites in the matrix. `excessG` is the mechanically releasable **subset** of mobile liquid. `activity` is the transport water activity estimate. `pressurePa` is equilibrium **water vapour partial pressure**, the product of that activity and saturation pressure. Core transports vapour with latent heat but neglects vapour storage. Gas-phase water mass, bubble size and local steam escape rates are unavailable.
- `denatured` and `coagulated` approximate fractions of local total protein under the generic kinetic model. The coagulated share is included in the denatured share. `browning` combines the local concentration of sugar-equivalent Maillard and caramel products. It may fall as water returns. `degradation` is a separate high-temperature damage proxy. All these fields are dimensionless. Neither browning nor damage quantifies pigment, crust thickness, measured crispness, char mass or combustion. Reaction rates in this Core version use their own legacy water activity proxy, distinct from `activity` above.
- `liquidFatG` is a **subset** of `fatG`, using the library's reversible melt fraction `clamp(0.5 + (T − Tm)/12, 0, 1)` with T in °C. Core does not model the latent heat of fat melting, oil transport or rendered-fat loss. The visible sheen and sound response cannot establish how much fat entered the pan. `dripG` accounts only for expelled liquid water.

### Column budgets

The whole sample has the sum of the region ledgers. The cell masses already include the region area weighting. All three samples have zero CO₂ release. For these inputs the following accounting identities apply within numerical tolerances.

```text
massG   = initialG + condensedG − evaporatedG − dripG
storedJ = initialJ + heatJ + conversionJ − vaporJ − dripJ − gasJ
```

`evaporatedG` includes atmospheric steam relief. `condensedG` counts incoming exterior vapour. Internal phase transfers cancel. `evaporationGPS` and `dripGPS` are gross outgoing g/s over the last completed simulated second, initially zero. An instantaneous boundary action leaves these historical values unchanged until a step occurs. `heatJ` is signed net energy supplied by both thermal boundaries. `vaporJ` is signed net exported vapour enthalpy including evaporation energy. `dripJ` and `gasJ` carry outgoing sensible heat. `storedJ` is sensible energy with the Core 0 °C datum. `conversionJ` corrects the ledger when local composition changes heat capacity at fixed temperature. The solver omits chemical reaction enthalpies. `residualJ` and `residualG` report whole-sample discrepancies. Conservation is a numerical requirement independent of experimental accuracy.

## Samples and evidence

The following effective projected areas and depths are design choices. They approximate familiar portions and keep the mass budget explicit. The images do not establish the exact shape or mass of a real specimen.

| Column | Face area | Depth | Initial material | Mechanical liquid law |
|---|---:|---:|---|---|
| Thin white | 45 cm² | 2 mm | Albumen | Off |
| Thick white | 40 cm² | 5 mm | Albumen | Off |
| Yolk | 12 cm² | 15 mm | 2 mm lower albumen, 13 mm upper yolk | Off |
| Lean | 49.5 cm² | 2–7 mm | Lean bacon proxy | Muscle |
| Fat | 40.5 cm² | Same as lean | Adipose proxy | Off |
| Beef | 100 cm² | 12–50 mm | Beef with 0.2% glucose by mass | Muscle |

**Egg.** The [USDA Egg Grading Manual, structure and composition](https://www.ams.usda.gov/sites/default/files/media/Egg%20Grading%20Manual.pdf#page=15) describes distinct white layers and gives approximate egg and component masses. Lab reduces the white to two thicknesses plus the support layer. A cell crossing the albumen–yolk interface gets the occupied volume of each component times its density. The built-in `egg_white` and `yolk` definitions give densities 1040 and 1020 kg/m³, water fractions 0.878 and 0.488, protein fractions 0.105 and 0.168, and denaturation reference temperatures 75 and 68 °C. The resulting 32.656 g white and 15.912 g yolk share a 47 cm³ grid. Spreading, buoyancy, membrane rupture and protein-specific rates are omitted. [Measurements on heated egg proteins](https://www.sciencedirect.com/science/article/pii/030881469500032E) show that turbidity also depends on pH and salt. Rendering opacity from protein transformations is a visual approximation without optical calibration.

**Bacon.** The [USDA raw bacon composition table](https://www.ars.usda.gov/ARSUserFiles/80400525/Articles/IFDC5_YldRetn.pdf#page=1) gives a scale for the whole sample. That evidence cannot identify individual bands. Lab assumes the following percentages by raw mass. The final row weights each band by area times density. Its water, protein and fat fractions approximate the whole-sample composition. This comparison motivated the inputs and supplies no independent validation of the cooking process.

| Band | Water | Protein | Fat | Salt | Glucose | Other minerals | Density kg/m³ |
|---|---:|---:|---:|---:|---:|---:|---:|
| Lean | 62.0 | 18.0 | 14.7 | 2.7 | 0.9 | 1.7 | 1050 |
| Fat | 10.3 | 2.9 | 84.3 | 1.3 | 0.3 | 0.9 | 940 |
| Whole | 40.14 | 11.62 | 44.13 | 2.11 | 0.65 | 1.36 | 1000.5 |

At 3 mm both bands together weigh 27.0135 g. Both use pH 5.8, denaturation reference 60 °C and melt midpoint 35 °C. The assumed coagulable shares of protein are 0.90 and 0.80. [Zhang et al.](https://doi.org/10.1016/j.jfca.2022.105021) measured different melting points across extracted lards. The single midpoint is illustrative. Composition split, tissue densities, curing chemistry and effective material parameters are uncertain. There is no exchange across the bands, no curl mechanics and no rendering. This can leave a nearly dry fat band much hotter than adjacent lean tissue.

**Steak.** The neighbouring library's `examples/moisture/sear-turn-rest.gastro` sets the 28 mm reference. It uses 296.2064 g built-in `beef` and 0.5936 g `glucose`. Total mass scales with thickness at nominal 1060 kg/m³. The small reducing-sugar pool is an explicit assumption inherited from the example. This cut is uniform at setup. Marbling in the image has no distinct transport properties. The role of turning is directly testable by changing which material face sees contact.

**Muscle.** `MoistureMaterial.muscle()` transfers a chicken-breast holding-capacity model to the beef and lean bacon columns, with permeability 3 × 10⁻¹⁷ m². The sigmoid follows peak temperature, losing capacity around 62 °C. This assumption is most relevant to heated muscle around 40–90 °C. It saturates above that interval. [Rabeler's DTU thesis](https://backend.orbit.dtu.dk/ws/files/219712522/Felix_Rabeler_Afhandling.pdf) motivates the parameters. There is no cut-specific calibration. An earlier comparison underestimated cooking loss across the [pork bath treatments](https://doi.org/10.3390/app12052365). These were separate tests of Core. They establish no pan-frying or bacon accuracy. A wet-basis threshold alone cannot capture salt, fibre orientation, contraction, fat dilution or connective tissue.

## Boundary experiment

All regions receive identical external conditions independently. `Transport.defaults()` enables local transformations, composition-dependent conductivity and the default liquid diffusivity scale 10⁻⁹ m²/s at 60 °C. The fixed local-equilibrium model couples conduction to water migration, vapour flux and latent energy. Each internal flux enters adjacent balances with opposite signs. The implicit solve can retry smaller steps at sharp fronts. Read the library's `docs/moisture.md`, `docs/transport.md`, `docs/structure.md` and `docs/chemistry.md` for equations and assumptions. The bridge adds no heat or material to improve the picture.

| Condition | Thermal model | Vapour boundary |
|---|---|---|
| Contact | Prescribed pan °C with contact h in W/(m² K) and Core half-cell resistance | No local film |
| Other face on pan | Ambient + 3 °C for air and enclosure, h = 10 W/(m² K), emissivity 0.9 | β = 0.008 m/s, 1200 Pa |
| Both faces resting | Ambient °C for air and enclosure, h = 8 W/(m² K), emissivity 0.9 | β = 0.006 m/s, 1200 Pa |

These are the CLI steak example conditions at ambient 22 °C. Lab retains the 3 K air offset when changing ambient. The pan setpoint is a prescribed reservoir. No burner response, pan thermal inertia, local oil film or board conduction is simulated. The film pressure stays fixed when ambient changes. Very cool settings can be supersaturated. A cold sample may gain water by condensation. Both liquid drains stay enabled, including on the contact face, but only muscle columns have nonzero permeability. Core allows atmospheric steam relief from **any** cell when an external film is open. That bypass can overstate drying. No vacuum, freezing or pressurised enclosure is supported.

## Worker protocol and restart

The single-owner worker `LabEngine` takes one UTF-8 command per line. One compact JSON line follows each command except `quit`. Local trusted input only. The Swift bridge handles scheduling, timeouts, snapshots and recordings as described in [Reproduction.md](Reproduction.md).

| Request | Meaning |
|---|---|
| `new steak 72 28 8 40 210 22 250` | Food (`egg`, `bacon`, `steak`), unsigned 32-bit seed, thickness mm, initial °C, cells per column, pan °C, ambient °C, contact h |
| `heat 230 22 400` | Replace pan, ambient and h without heating for a tick |
| `turn` | Toggle which face is physically down |
| `rest` or `pan` | Select free-air rest or contact on the current underside |
| `step N` | Advance 1 through 60 simulated seconds in one request |
| `save` or `load BASE64` | Return `{"checkpoint":"…"}` or restore and return the observation |
| `quit` | End the worker |

The worker accepts initial 1–60 °C, 8–96 cells per column, pan 5–260 °C, ambient 5–50 °C and h from 0 to 1200 W/(m² K). Egg thickness is always 15 mm at its highest column. These bounds control numerical experiments. They exceed the empirical range of many approximations, especially the damage indicator above about 220 °C. Controls in the native application may expose narrower choices.

A new sample starts at time zero on the low face. Only steps advance time. Core's maximum interval is one second. For a grouped step the final second is advanced separately to difference the outgoing ledgers. All other successful updates return full observations with input settings, time, orientation and local and global fields. The worker builds candidate columns on copies, obtains immutable observations and serialises the reply before committing. A rejected action returns `{"error":"…"}` and leaves the previous state in place. If the transport itself fails, recover from a saved recording.

A checkpoint is a Base64-encoded big-endian envelope. `GLAB`, 32-bit version 1, Java `writeUTF` sample key, seed bits, depth and initial °C, 32-bit cell count, pan °C, ambient °C, h, on-pan and turned flags, and last two rates precede each region's length-prefixed public Core `GMST` body in table order. Real numbers are binary64, flags one byte, lengths 32-bit. A final CRC32 covers all preceding bytes. Restore checks version, sizes, geometry, clocks, material and settings. The checksum only detects accidental damage. Use trusted recordings with the same library and application versions.

## Reproduce the integration checks

With a JDK 21 shell in the Lab source root, the following commands use the release JAR and write only to a temporary directory. The last two commands also need the CLI installation in `../../engine`, generated there with `./gradlew :cli:installDist`.

```sh
scratch=$(mktemp -d)
jar_path="$PWD/lib/gastronomica-0.7.0.jar"
javac --release 21 -Xlint:all -Werror -cp "$jar_path" -d "$scratch" Engine/*.java Tests/*.java
lab_cp="$scratch:$jar_path"
java -Xmx128m -cp "$lab_cp" LabEngineTest
java -Xmx128m -cp "$lab_cp" GridProbe > "$scratch/grid.csv"
java -Xmx128m -cp "$lab_cp" LabStress
(cd ../../engine && cli/build/install/gastronomica/bin/gastronomica --json examples/moisture/sear-turn-rest.gastro) > "$scratch/cli.jsonl"
java -Xmx128m -cp "$lab_cp" LabEngineTest "$scratch/cli.jsonl"
```

[Worker tests](../Tests/LabEngineTest.java) passed nine groups with embedded CLI reference values and ten with the live CLI export. Tests cover initialisation, changes to geometry and exposure, turning, tick grouping, conservation, checkpoint continuation and rollback, local egg and bacon response, hot operation for 1800 s followed by cooling, and steak carryover. The complete CLI check compares 21 fields in each of 360 cell readings after the same unit conversions, plus the area and sample ledgers. It matched all nine profiles exactly on the development runtime. This checks integration against the same solver.

[LabStress](../Tests/LabStress.java) is optional. It ran 144 cases of 1200 simulated seconds each, turning at 480 s and resting at 1020 s. The first 36 cases combine 260 °C pan, 5 °C ambient, h = 1200 and 8 or 96 cells. The rest sample ranges with a fixed random seed. Every case started at 8 °C. Across the 172,800 simulated seconds, checks at one-minute intervals found maximum absolute per-column residuals 5.24 × 10⁻⁸ J and 1.36 × 10⁻¹⁴ kg. The sweep took about 93 s on the development M2 Max with a 128 MiB maximum Java heap. This finite sweep cannot exclude solver failures in other histories. Large steps requested from the UI can take longer than typical at sharp drying fronts.

### Examples and a discrepancy worth keeping

All results below are simulated. Use 8 °C initial, ambient 22 °C, 40 cells per column and h = 250 W/(m² K) unless indicated. No fit to experimental frying data was performed.

- At 60 s on a 180 °C pan the thin white's exposed cell reaches 78.8 °C with estimated denaturation 0.62. Thick white reaches 43.1 °C on top and its underside reaches 100.1 °C. The yolk column's top remains at 9.8 °C. A very cool cap is plausible in a conduction-only column but ignores lateral transfer, flow and deformation.
- At 180 s on a 210 °C pan, 3 mm bacon has lost 5.49 g to evaporation and 0.36 g to drip, with less than 0.001 g incoming condensation. All 11.92 g of fat is classified as liquid and remains inside. The lean centre is 94.1 °C while the fatty centre is 148.5 °C. Whether a physical sample could sustain this contrast with inter-band transfer and oil drainage is untested.
- The 28 mm steak at 210 °C turns at 180 s and starts resting at 360 s. Cell 20 of 40, zero-based, warms from 25.63 °C at removal to 36.94 °C at 720 s while total stored energy falls from 40.57 to 34.64 kJ. At 960 s this cell has cooled to 35.22 °C. This illustrates inward heat flow during rest. The UI centre is the mean of cells 19 and 20.

[GridProbe](../Tests/GridProbe.java) compares the same first 180 s of steak heating before turning. Its CSV repeats whole-sample mass and losses for each region. Here the contact h is given in W/(m² K). Moisture and browning refer to the first cell.

| Pan °C / h | Cells | First centre mm | First °C | Middle °C | Wet fraction | Browning index | Sample g |
|---|---:|---:|---:|---:|---:|---:|---:|
| 210 / 250 | 16 | 0.875 | 100.50 | 13.19 | 0.535 | <0.001 | 289.76 |
| 210 / 250 | 40 | 0.350 | 121.62 | 12.47 | 0.073 | 0.003 | 289.89 |
| 210 / 250 | 96 | 0.146 | 142.63 | 12.40 | 0.055 | 0.021 | 290.34 |
| 230 / 400 | 16 | 0.875 | 101.60 | 13.43 | 0.293 | <0.001 | 285.36 |
| 230 / 400 | 40 | 0.350 | 145.26 | 12.66 | 0.053 | 0.033 | 288.65 |
| 230 / 400 | 96 | 0.146 | 175.89 | 12.70 | 0.036 | 0.149 | 288.84 |

**Surface behaviour is strongly grid-sensitive.** The first-cell sampling depth moves and coarser cells average over more of the drying front. Near-surface temperatures and the reaction index change substantially even when centre temperature barely shifts. Neither the tabulated cell averages nor the displayed browning establish the true interface temperature or validate crust appearance. Compare conditions at the same grid first. For subsequent work, test fixed-depth interpolated probes, near-surface refinement and measured pan contact histories together. A moving grid should transfer extensive mass and energy conservatively, recompute exposed areas, and account for mechanical work where significant. Measuring deformation and collecting liquid, vapour and oil separately would constrain that extension better than matching photographs.
