# Why the top cooled on a hot pan

[Explore all four comparisons offline](../research/results/index.html) · [Inputs](../research/protocols.json) · [Run the study](../tools/study.py) · [Worker and materials](Science.md)

The old solver reproduces a fall of **22.1 °C in the exposed cell of the thick white** while the pan stays at 260 °C. During that interval the drying column becomes a much stronger thermal insulator. Water still escapes through the upper face. Holding thermal conductivity at its initial wet value eliminates the fall. Suppressing internal vapour diffusion makes it much smaller. The revised moving grid advances the eventual recovery by several minutes. The drop is a property of these coupled simulations. Its size in a real egg remains unknown.

**Scope.** All calculations below are controlled simulations. The [supplied screenshot readings](../research/screenshot-notes.csv) are partial records from a previous interactive run. They have no complete control log. No fit to those readings, food measurements, optical calibration or safety assessment was attempted. These extreme exposures exceed the supporting evidence for many material parameters. The retained failures are useful for research.

## Reproduction

Run from the Lab source root with a JDK 21 on `PATH` or in `JAVA_HOME`, plus Python 3.9 or later. The script needs no graphics, network, Gradle or Python packages.

```sh
python3 tools/study.py --out build/study
# Optional independent baseline with only the original library
python3 tools/study.py --legacy-only --out build/legacy-study
```

Open `build/study/index.html` locally or use the [shipped results](../research/results/). The baseline-only command writes the four CSV files. Keep it in a separate directory. The full run compiles [Lab 0.1.0 sources](../research/legacy/) against Core 0.4.0 and the current [Lab 0.2.0 worker](../Engine/) against Core 0.5.0 in separate class paths. It prints both JAR hashes. The original app's bundled Java worker was also run before making solver changes. The script cross-checks [124 region records captured from that worker](../research/legacy-worker.csv) at shared observation times. This fixture tests a rebuild against a prior executable. It is simulated data throughout.

| Label | Scientific engine | Geometry |
|---|---|---|
| `legacy` | 0.4.0 | Original uniform slab |
| `fixed` | 0.5.0 | Fixed reference slab, new structural observations and heat probes |
| `moving` | 0.5.0 | Material cells with partial water-volume contraction and a changing footprint |
| `rim` | 0.5.0 | Moving central disk and 5 mm initial annulus coupled through sensible heat, `steak232` only |

The moving preset subtracts 500 mm³ from a material cell for each gram of local water loss and adds the same volume for a gain. This represents half of the equivalent liquid volume at 1000 kg/m³. Each column's face area scales as its total volume ratio to the power 2/3. Its cell widths follow from current volume divided by current area. The same coefficient was used for all materials as an explicit sensitivity scenario. There is no estimate here of a cut-specific contraction law or mechanical work. Crucially, the distances, densities and exchange areas change **during transport**. These choices can amplify a drying error.

### Paired histories

Each run starts at second zero, original face A down. A turn changes the active contact face, leaving the material ordering intact. Records at action times precede the action. All use 40 cells per column, 22 °C ambient, a maximum integration step of 1 s and a prescribed pan reservoir. Seeds control the visual sample. Contact h is in W/(m² K).

| Protocol | Seed | Initial °C | Initial depth mm | Pan °C | h | Commands after initialisation |
|---|---:|---:|---|---:|---:|---|
| `egg260` | 1845 | 12 | 2, 5, 15 | 260 | 250 | Hold through 3601 s |
| `egg260d9` and `egg260d21` | 1845 | 12 | 2, 5, 9 or 21 | 260 | 250 | Same hold, Lab 0.2 only |
| `egg184` | 1845 | 12 | 2, 5, 15 | 184 | 250 | Hold through 300 s |
| `steak232` | 38452 | 8 | 28 | 232 | 410 | Turn at 260 s, rest at 400 s, end at 868 s |
| `bacon204` | 19383 | 8 | 4 | 204 | 310 | Turn at 160 s, end at 300 s |

On the pan, the free face sees air and enclosure at 25 °C, h = 10 W/(m² K), emissivity 0.9 and vapour film coefficient 0.008 m/s. At rest both faces see 22 °C, h = 8 W/(m² K), emissivity 0.9 and 0.006 m/s. Water vapour partial pressure is 1200 Pa. Contact has a thermal resistance 1/h and no vapour film. Both drain outlets are enabled. Only muscle material has nonzero liquid permeability. A separate atmospheric steam relief path can export water from hot cells. Only the optional rim experiment exchanges lateral heat. None of these runs models mutual shading, feedback to pan temperature or interaction via released liquid.

## Egg on the 260 °C pan

Numbers within each cell below are whole egg mass in g and thick white temperatures in °C, ordered **bottom / centre / top**. Bottom and top refer to the adjacent cell averages. The centre is interpolated at half the current depth. The original and current fixed-grid results coincide at the reported precision.

| Elapsed s | User's display | Controlled legacy and fixed | Controlled moving |
|---:|---|---|---|
| 102 | 44.0 · 132.5 / 75.6 / 58.9 | 41.9 · 175.6 / 80.1 / 62.4 | 40.2 · 161.2 / 79.3 / 62.2 |
| 185 | 39.3 · 192.3 / 85.4 / 67.3 | 38.1 · 200.1 / 86.3 / 67.9 | 35.6 · 189.6 / 85.9 / 68.3 |
| 585 | 29.9 · 222.8 / 90.1 / 69.4 | 29.6 · 223.7 / 90.3 / 69.5 | 26.4 · 219.1 / 91.4 / 71.3 |
| 1907 | 19.2 · 247.0 / 118.4 / 54.6 | 19.1 · 247.2 / 120.4 / 54.2 | 16.9 · 250.8 / 188.7 / 126.6 |
| 3601 | 16.4 · 252.7 / 177.9 / 102.7 | 16.4 · 252.7 / 177.9 / 102.7 | 14.8 · 250.9 / 188.8 / 126.7 |

The 43.1 °C bottom discrepancy at 102 s rules out assuming this is an exact replay. Matching the final rounded values cannot identify early pan settings or contact history. At 3601 s the reference has lost 32.173 g by evaporation from 48.568 g initially. Of the remaining 4.264 g of water, 4.259 g sits in the yolk column. The moving sample loses 33.779 g and contracts from 47.00 to 30.11 cm³. Its thick white changes from 5.00 to 4.08 mm and from 40.0 to 26.6 cm². The model has no drip from egg and no volatile decomposition products.

### Diagnosing the temperature fall

[ColumnStudy.java](../research/ColumnStudy.java) uses the 0.4.0 public API to run the 5 mm column independently. The direct projection and station agree on temperatures at the shared sample times. Thermal resistance below sums cell thickness divided by conductivity across the column. It is a snapshot diagnostic. Heat storage and internal phase changes prevent treating the slab as a steady series resistor. Powers are integrated over the preceding interval, positive for thermal input or exported vapour as labelled.

| Time s | Top °C | Water g | Resistance m² K/W | Contact in W | Air in W | Vapour out W | Film out mg/s | Top activity |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 585 | 69.50 | 9.149 | 0.0333 | 27.10 | −2.96 | 27.71 | 6.73 | 0.987 |
| 1000 | 72.74 | 5.407 | 0.0453 | 20.58 | −3.19 | 20.33 | 7.74 | 0.983 |
| 1500 | 62.17 | 2.282 | 0.0706 | 13.23 | −2.44 | 12.40 | 4.75 | 0.978 |
| 2110 | 50.69 | 0.127 | 0.1090 | 8.04 | −1.63 | 6.49 | 2.51 | 0.930 |
| 2300 | 102.10 | 0.0045 | 0.1133 | 5.51 | −5.37 | 0.027 | 0.010 | 0.011 |

As void space opens, the assumed effective conductivity falls. Pressure relief still exports 3.74 mg/s at 585 s but is zero in the later intervals shown. Between 1000 and 2110 s the top cell remains wet enough to sustain evaporation while the heat input falls by about 61%. Further drying nearly shuts down that sink and the top reheats. The strong insulation is a model assumption worth testing directly. At 3601 s the top reports about 91% void in the fixed formulation.

The [one-factor runs](../research/results/ablations.csv) measure the largest decline from **any earlier sampled peak** through 3601 s. Output is every 10 s plus the screenshot times. Some perturbations shift the largest decline to another part of the run. They change subsequent fields as well, so the effects cannot be added to assign percentages of causation.

| 0.4.0 column | Decline °C | Peak → low s | Top at 1907 s °C |
|---|---:|---|---:|
| Reference | 22.05 | 1000 → 2110 | 54.25 |
| Conductivity held at initial wet 0.555 W/(m K) | 0.00 | No decline | 206.90 |
| Contact h halved to 125 W/(m² K) | 22.10 | 1080 → 2260 | 56.03 |
| Air and enclosure 45 °C, same vapour pressure conductance | 19.83 | 990 → 1920 | 54.32 |
| Vapour film 0.0008 m/s | 8.57 | 2630 → 3601, still falling | 93.66 |
| Internal gas connectivity zero, film and relief retained | 5.44 | 200 → 720 | 70.26 |
| Transformations disabled | 22.05 | 1000 → 2110 | 54.24 |
| Maximum step 0.25 s | 22.09 | 1000 → 2110 | 54.24 |
| 16 / 64 / 96 cells | 22.10 / 22.04 / 22.05 | Low at 2070 / 2110 / 2120 | 53.94 / 54.31 / 54.34 |

The refinement and shorter step tests weaken a simple numerical explanation. A constant wet conductivity is a deliberately extreme counterfactual. These runs implicate drying-dependent insulation and continued transport of water to the free surface. Neither quantitative agreement with a real egg nor uniqueness of this mechanism follows. In the moving run the sampled maximum decline is 15.37 °C, from 76.79 at 1080 s to 61.41 at 1620 s. Its earlier recovery accounts for the large difference at 1907 s.

## What a glossy cap and a golden rim can hide

At 184 °C and 54 s the fixed run's volume-weighted coagulation indices for thin white, thick white and yolk column are 0.495, 0.110 and 0.045. Moving gives 0.489, 0.107 and 0.044. These are spatial averages of the local coagulated fraction of protein. The supporting albumen is included in the last column. Neither a time sequence nor a colour threshold sets these readings.

At 260 °C and 3601 s, altering total dome thickness while keeping the **2 mm albumen support and 12 cm² initial footprint** changes both path length and initial yolk mass. The old app allowed only 15 mm. The standalone 0.4.0 projection also includes 9 and 21 mm for comparison.

| Initial depth mm | Mode | Current mm | Centre °C | Top cell °C | Top coagulation | Column mean coagulation | Column mean gel |
|---:|---|---:|---:|---:|---:|---:|---:|
| 9 | Fixed | 9.00 | 100.7 | 63.1 | 0.871 | 0.997 | 0.985 |
| 9 | Moving | 8.01 | 173.0 | 117.0 | 1.000 | 1.000 | 0.989 |
| 15 | Fixed | 15.00 | 88.0 | 55.3 | 0.015 | 0.904 | 0.845 |
| 15 | Moving | 13.91 | 95.1 | 61.7 | 0.109 | 0.954 | 0.911 |
| 21 | Fixed | 21.00 | 82.5 | 48.3 | 0.0006 | 0.817 | 0.719 |
| 21 | Moving | 19.95 | 86.8 | 52.0 | 0.0018 | 0.863 | 0.774 |

The original rendering attached strong gloss to low surface coagulation. In the 15 mm fixed case that cue persists over a substantially transformed interior. The cap itself retains just 5.32% water by mass with mobility index 0.026. Moving gives 4.08% and 0.010. Both top gel indices are zero. This combination describes a poorly gelled but dry surface under the new closure. It says little about absolute viscosity. A fluid appearance inferred only from surface coagulation would obscure this discrepancy. Lateral heat transfer, fluid flow, shape changes beyond local water-volume collapse and distinct yolk protein kinetics still need investigation.

**Degradation.** At 3601 s the thin white has strikingly different faces. Fixed gives 249.3 °C at A and 145.8 °C at B, moving 247.1 and 169.1 °C. The legacy high-temperature damage index at B stays zero, while the browning index reaches 0.998 fixed and 1.000 moving when rounded to three decimals. The revised dry decomposition index at A reaches 0.318 fixed and 0.277 moving. The corresponding B values are only 0.000008 and 0.00014. The larger mass loss in the moving case does **not** produce larger damage everywhere. A dark underside and a much less damaged upper face are compatible with one-sided heating. The separate diagnostic does not imply a measured char yield, oxidation rate, mass of gas produced or reaction heat. Uniform blackening of the entire visible rim remains unsupported.

**Liquid cues.** The original droplet cue had a nonzero baseline and a whole-sample evaporation contribution. By 3601 s the two whites together emit less than 0.000003 mg/s of vapour in either mode. The yolk column still emits 1.034 mg/s fixed or 1.020 mg/s moving. Local drip is zero throughout the egg. Applying a common steam or droplet driver would place most of the visible activity on the wrong material. Even a column rate cannot identify a specific emitting face or a condensate pool.

## Turning, resting and retained fat

In `steak232` the centre rises after removal. From 400 s through the sampled peak at 690 s to 868 s the fixed run goes **28.49 → 39.73 → 38.78 °C**. Moving gives **28.62 → 40.05 → 39.08 °C**. The supplied reading at 868 s was 44.2 °C. The controlled histories fall short by 5.42 and 5.12 °C respectively. The original timing of actions is unknown. The simulation comparison cannot identify a measurement error or a model bias from this difference.

At 868 s the fixed steak weighs 275.91 g and the moving one 269.26 g from 296.80 g. Their thicknesses are 28.00 and 27.53 mm. Even this small change accompanies an increase in evaporative loss from 19.90 to 26.59 g. Apparent agreement in centre temperature can hide disagreement in yield. In these one-column cases a red exposed side remains a projection of a depth profile with no perimeter exchange. A next test would use an instrumented cut with logged turning times, face and edge temperatures, measured area and thickness, and separately collected liquid.

### Does an exposed edge get hotter?

The additional `rim` mode repeats `steak232` with **the same original 296.8 g and 100 cm² footprint**. The worker starts with `new steak 38452 28 8 40 232 22 410 rim`. In the interactive study select Steak and then **Beef · core and rim**. The single moving slab is the comparator. A disk of equal area to the original footprint has radius 56.42 mm. The outer 5 mm initially occupies 16.94% of the face area. The two slabs have independent water-volume changes. Core integrates lateral sensible heat over their current physical overlap and aligns them at the supporting plane after turning. The outside of the ring exchanges sensible heat by convection with the same 25 °C air and h = 10 W/(m² K) on the pan, then 22 °C and h = 8 at rest. This reduced model omits side radiation, radial moisture transport, side evaporation, direct side searing and circumferential variation.

Midplanes refer to each slab's own current depth. All energy columns are cumulative, positive for heat entering the named destination. The link cancels across the pair. Edge heat is included once in the sample's `heatJ`.

| Time s | Single moving °C | Coupled core °C | Coupled rim °C | Edge into rim J | Link into core J | Link into rim J |
|---:|---:|---:|---:|---:|---:|---:|
| 120 | 9.31 | 9.33 | 10.23 | 65.34 | 8.88 | -8.88 |
| 260 | 17.65 | 17.70 | 18.74 | -0.05 | 27.60 | -27.60 |
| 400 | 28.62 | 28.67 | 28.95 | -213.19 | 30.34 | -30.34 |
| 488 | 35.35 | 35.38 | 34.85 | -347.33 | 16.62 | -16.62 |
| 690 | 40.05 | 39.98 | 38.10 | -596.35 | -48.09 | 48.09 |
| 868 | 39.08 | 38.90 | 36.55 | -776.41 | -126.05 | 126.05 |

The initially cold rim warms faster than the core because even the air supplies heat. At transfer the rim is only 0.28 °C warmer at mid-depth. Its sampled peak is 38.20 °C at 650 s, preceding the core peak of 39.98 °C at 690 s. By 868 s the rim is **2.35 °C cooler** than the core and the core differs from the single moving slab by only −0.18 °C. The final sample weighs 269.33 g. The initial warm-air gain has reversed into 776 J net side loss. Adding side transfer alone gives little support for a markedly browned perimeter under these conditions. A real edge might contact a hot wall or exposed oil, neither of which is in this protocol.

### Lipid phase and retention

In `bacon204` at 300 s the lean and fatty centres reach 92.3 and 152.8 °C fixed, or 93.9 and 155.5 °C moving. The large gap is suspect in a material with connected bands. Evaporation and water drip are 9.13 and 0.231 g fixed, or 10.15 and 0.267 g moving. All 15.893 g of fat is classified as molten and **retained** in both cases. No lipid outflow is inferred from sheen or sound.

## Comparing the same depth across resolutions

The [refinement cases](../research/results/convergence.csv) reproduce the earlier 28 mm steak probe at 8 °C initial, 210 °C pan, h = 250 W/(m² K), 180 s before turning. For first-cell temperature T, conductivity k and centre distance x in metres the reconstructed contact face is `(T + w × Tpan)/(1 + w)` with `w = h × x / k`. It uses the instantaneous half-cell and contact resistances. It is an estimate at the boundary, independent of a thermocouple measurement. Fixed-depth temperatures linearly interpolate neighbouring centre values at current physical distances from face A. The midplane follows half the current depth. The legacy conductivity is obtained through [LegacyContact.java](../research/LegacyContact.java) with a check against the worker's first-cell temperature.

| Mode | Cells | First centre mm | First °C | Face °C | 1 mm °C | 5 mm °C | Midplane °C |
|---|---:|---:|---:|---:|---:|---:|---:|
| Legacy / fixed | 16 | 0.875 | 100.50 | 149.38 | 98.86 | 56.94 | 13.19 |
| Legacy / fixed | 40 | 0.350 | 121.62 | 167.44 | 98.22 | 54.41 | 12.47 |
| Legacy / fixed | 64 | 0.219 | 131.03 | 163.09 | 96.64 | 55.73 | 12.39 |
| Legacy / fixed | 80 | 0.175 | 135.76 | 162.10 | 95.96 | 55.73 | 12.39 |
| Legacy / fixed | 96 | 0.146 | 142.63 | 163.90 | 96.08 | 55.69 | 12.40 |
| Moving | 16 | 0.697 | 100.55 | 138.36 | 96.73 | 55.86 | 12.86 |
| Moving | 40 | 0.225 | 122.43 | 150.87 | 96.81 | 53.68 | 12.16 |
| Moving | 64 | 0.141 | 130.15 | 148.77 | 94.17 | 53.56 | 12.07 |
| Moving | 80 | 0.112 | 136.75 | 151.16 | 95.26 | 53.58 | 12.06 |
| Moving | 96 | 0.094 | 137.73 | 149.98 | 94.68 | 53.67 | 12.05 |

The old first-cell spread of 42.13 °C between 16 and 96 cells shrinks to 2.78 °C at 1 mm. The reconstructed face difference is still 14.52 °C. Between 80 and 96 cells the moving face shifts by 1.17 °C and the moving 1 mm probe by 0.57 °C. Surface estimates vary non-monotonically with grid size. Resolving the drying front and uncertain contact resistance remains important. A single convergence order or an accuracy bound inferred from successive grids would be misleading here.

## Audit and file conventions

The harness independently recomputes current coordinates and depth from volumes and area, checks local water partition, moving volume, density and face scaling, and compares reported midplanes and contact reconstructions. It checks cell masses against the sample and the column rates against their totals. For the coupled case it checks cancellation of inter-column link energy. Heat, initial energy, conversion, vapour, drip and gas ledgers are also summed independently against stored energy. Across the 3240 station rows the maximum absolute sample ledger residuals were below 1.4 × 10⁻¹² g and 2.8 × 10⁻⁹ J before CSV rounding. Fixed and legacy mass, boundary heat, top, bottom and centre temperatures, midplane coagulation and legacy damage coincide at ten significant figures on paired histories. These tests address reproducibility and numerical accounting. They place no bound on physical prediction errors.

- [Observations](../research/results/observations.csv) contains one row per experiment, mode, time and region. All fields preceding `region` describe the **whole sample** and repeat across regions. Never add those repeated values. In the coupled run, `edgeJ` is the whole-sample external side input and `linkJ` is signed inter-column heat into this region. `regionMassG` and `regionWaterG` are column totals. `localVaporGPS` and `localDripGPS` are gross exported g/s over the last second. A and B always identify the original low and high ends. `A_` and `B_` are adjacent cell fields, `surfaceAC` and `surfaceBC` reconstructed thermal faces. `bottomC` and `topC` follow orientation. `mid_` samples the current midplane. `avgV_` weights local indices by current cell volumes, including both layers in the dome.
- [Profiles](../research/results/profiles.csv) contains 2040 material cell records at selected egg and steak times. `indexA` counts from zero. `centreMm` measures from A even after turning. Water, fat and reaction-equivalent masses are already integrated over the cell. `moisture` is wet-basis mass fraction. Gel, stiffness, mobility, crust and decomposition are dimensionless model indices. Maillard and caramel masses track sugar equivalents in the ledger.
- [Ablations](../research/results/ablations.csv) contains 5124 direct Core observations across 14 cases. Powers and flow rates are interval means over `intervalS`. `vapourOutW` includes signed vapour enthalpy, `filmNetOutMgS` excludes atmospheric relief and `ventOutMgS` records that relief. The reference and grid variants use the 5 mm white. Dome cases contain the albumen support and yolk.
- [Convergence](../research/results/convergence.csv) contains all 24 cases including 24, 32 and 48 cells and additional 2 and 10 mm probes. Blank fields in any CSV mean unavailable. Extra digits support numerical comparisons only.

For further work, prioritise independent measurements of conductivity and porosity during drying, realistic pan contact, cap thickness and water content, and time-resolved contraction. Measuring both faces and the perimeter would help separate a missing lateral heat path from a failure of local protein or damage kinetics. Never use this research to determine whether food is safe to consume.
