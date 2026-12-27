# The British Kitchen · Phase III

## Can the model explain the rise of a Yorkshire pudding?

**The proposed mechanism produces measurable expansion and contraction. It falls far short of the observed scale in a related hollow batter.** Water loss can cancel almost all of the calculated gas expansion. One hot preparation concentrates most of the gas in a single moving layer. Conservation survives this failure of spatial resolution. We would use the calculations to plan measurements. We would defer a film presenting the rise, hollow shape or collapse of a Yorkshire pudding.

[Physical model and architecture](Model.md) · [Evidence review and prospective measurements](Measurements.md) · [Input table](reference/inputs.csv) · [Results](reference/summary.csv) · [Mesh and step study](reference/refinement.csv) · [Independent comparison](reference/analogue.csv) · [Contact and hydration](limits/README.md)

### Reproduce offline

Choose a new output directory. Once the source, a full JDK 21 and Python 3.9+ are present, these commands need no dependencies from the network. After cloning, run the scripts at the repository root. On Windows the Python executable may be called python. The calculations use about 40 MiB of result files and two Java processes with 400 MiB heap limits. The reference environment used Apple Silicon, JDK 21.0.13.1 and Python 3.9.6. Byte reproduction on a different runtime is an experiment in itself. Preserve and inspect any mismatch.

~~~sh
git clone --single-branch --branch research/british-kitchen-phase-iii https://github.com/aljoni/gastronomica.git
cd gastronomica
python3 -B kitchen/iii/run.py ../phase-iii
python3 -B kitchen/iii/compare.py ../phase-iii
python3 -B kitchen/iii/damage.py ../phase-iii
~~~

Open the generated **Inspector.html** locally. Compare the same material index at different times. Start with closed and opened, select the door transition and trace the moving top and bottom. Then select popover_240, inspect 60, 80 and 100 s and try gas volume and support. The vertical sections are computed one-dimensional depths at 20 s intervals. Column width, colour scales and chart lines are display choices. The time series uses doubles at 5 s intervals. Local display values use single precision. Gauge pressure subtracts 101325 Pa before packing. For calculations use the full CSV values. The diagrams show no authored inflation or cracking.

The [runner](run.py) compiles Core directly, runs the [22 preparations](ExpansionStudy.java) and [36 refinement trajectories](ResolutionStudy.java), audits their numerical consistency, constructs the viewer and writes a [manifest](reference/SHA256SUMS). The [comparison](compare.py) checks the exact output inventory and all 14 digests against this source tree, plus its compact tables. The [negative controls](damage.py) challenge the auditor and inspector with 18 damaged temporary copies. No full recordings or compiled packages are needed in Git. The manifest deliberately covers the complete regenerated recordings, including files omitted from Git. Use compare.py on the output directory.

### Experimental design

Charge a cylindrical, dry 64 mm cup with 10 g flour, 14 g whole egg and 16 g milk at 20 °C. Use the built-in ingredient definitions, 60 s insulated stirring at model intensity 0.8 and 540 s rest. Mixing speed is not calibrated to a physical mixer. No oil, leavener, stochastic microstructure or assigned final geometry. At admission the weighed water inventory is 25.87337 g. The input gas fraction 3.5% is an assumption independent of the two volume conventions. See [material and numerical assumptions](Model.md).

The [oven design](../../engine/core/src/main/java/org/gastronomica/KitchenOven.java) evolves at 8 Hz. Room is 20 °C with vapour partial pressure 1200 Pa. It uses 52 g effective dry air, wall and rack capacities 10500 and 480 J/K, 2400 W heater and 4 K controller band. Wall–air, wall–rack, rack–air and shell conductances are 12, 5, 2 and 3 W/K. Exchange rates are 0.015/s closed and 0.30/s open with a 0.05 m² opening. Preheat at a nominal 210 °C with an empty tin for 1800 s. Open for 10 s to load, close and start the specimen clock. The tin starts at 213.69 °C and air at 116.80 °C in the reference calculation. The nominal setting is not the instantaneous air temperature.

Transfer the empty tin temperature once to the specimen model. Its capacity is 21 J/K, outside area 0.008 m², rim 30 mm, emissivity 0.85 and rack conductance 0.14 W/K. Base and side coefficients are 100 and 25 W/(m² K). The empty holder in the oven driver is moved outside and excluded from the specimen budget. The oven now supplies unloaded, time-varying air, humidity, wall and rack conditions. It does not receive the new specimen's vapour or heat load. This deliberately one-way boundary isolates the comparison. Convection and film speed are 12 W/(m² K) and 0.012 m/s. The specimen emissivity is 0.9. At 1200 s move the specimen still in its tin to room conditions for 300 s, no rack heat, 8 W/(m² K) and 0.006 m/s. Forcing columns at a switch describe the next interval. Recorded state includes the preceding interval. These are selected laboratory boundary conditions, with no instrumented tin calibration.

| Control | Variation |
|---|---|
| closed, repeat, opened | Independent preparations. Copy each slab in memory at 480 s. Only opened changes the oven door from 480 to 500 s. No mechanical event reaches the slab. |
| low_gas, high_gas | 1% and 5% gas before humidification. Added air mass and initial depth necessarily differ. |
| wetter, colder, cooler | Replace 2 g flour by 2 g milk at fixed total mass, or start the ingredients at 10 °C, or preheat and operate at 180 °C. The wetter case also changes dry composition. |
| stiffer, softer, leaky, tight | Multiply the setting contribution to stiffness or the pressure relief coefficient by four or one quarter, independently. |
| coarse_time, fine_time, coarse_space, fine_space | 2 or 8 Hz at 16 cells, or 8 or 32 cells at 4 Hz. The reference is 16 cells at 4 Hz. |
| plain and popover series | 30 g each, flour/egg/water 35/45/20% or flour/egg/milk 25/25/50%, nominal 150, 200 and 240 °C. Retain the research apparatus. |
| Full numerical challenge | closed, opened and popover_240 each at 8, 16, 32 and 64 cells crossed with 2, 4 and 8 Hz. Seven overlap the main study, checked at all common samples. |

### What happened in the calculations

The control started at 11.714 mm and reached 13.178 mm at the 370 s sample. The same trajectory sampled at 1 s has a maximum of 13.179 mm at 372 s. This shallow maximum predates the extra door opening. A test at 480 s cannot establish vulnerability during earlier inflation.

| Case | 600 s depth, mm | 1200 s depth, mm | 1500 s depth, mm | Mass at 1200 s, g |
|---|---:|---:|---:|---:|
| Uninterrupted | 12.627 | 11.468 | 9.666 | 27.81 |
| Open for 20 s | 12.636 | 11.518 | 9.677 | 27.85 |
| Initial gas 1% | 11.072 | 9.975 | 7.906 | 27.41 |
| Initial gas 5% | 13.471 | 12.212 | 10.616 | 28.02 |
| More milk | 12.993 | 11.875 | 10.105 | 27.82 |
| Ingredients at 10 °C | 12.780 | 11.639 | 9.843 | 28.13 |
| Oven at 180 °C | 12.978 | 11.732 | 10.717 | 31.15 |
| Stronger setting | 12.194 | 10.186 | 9.407 | 27.24 |
| Weaker setting | 13.379 | 13.840 | 10.132 | 28.76 |
| Greater relief | 11.604 | 9.613 | 8.789 | 27.03 |
| Lower relief | 13.866 | 14.168 | 10.449 | 28.90 |

**The volume budget explains the small rise.** In the reference cup, gas volume increases by 11.445 mL by oven removal. Liquid volume decreases by about 12.235 mL. Across the fixed footprint the net loss is 0.246 mm in depth. Only 7.33 mg vapour is stored at that time, against 12.191 g exported, including 5.220 g through the exposed film. Dry air ends baking at 0.416 mg following both export and ingress. Gas volume then drops from 12.764 to 7.616 mL during rest. The model meters only about 0.205 mg of net local recondensation summed over cooling steps. Vent exchange and further liquid loss matter. Calling this contraction shell failure would misidentify the mechanism.

**Setting and surface drying are distinct.** At 1200 s the reference cell temperatures at base, index 7 and top are 134.33, 100.14 and 114.46 °C. Liquid mass fractions on a condensed basis are 6.16%, 63.26% and 1.81%. The bulk fraction of starch gelatinised rises from 80.35% at removal to 82.39% after rest. Aggregated protein stays near 84.32%. The mean support index already exceeds 0.999 at removal. A dry surface and a saturated connectivity index cannot establish crust strength, extensibility, shell continuity or a cavity.

**Door contrast.** On the 5 s record the air difference reaches −96.55 K at 495 s and the centre difference reaches −0.353 K at 550 s. The prespecified opened-minus-closed depth contrast at 600 s is +0.00890 mm. Across all twelve mesh and step pairs it ranges from +0.00494 to +0.01724 mm. At removal it is +0.05007 mm on the main grid and +0.03200 mm on the finest. These remain small positive differences in this design. The largest signed excursion anywhere on the 1 s reference pair is −0.187 mm at 927 s. On eight cells the largest excursion is positive. The model lacks a rupture mechanism. The comparison cannot rule out physical collapse, nor establish protection by opening the door.

**Model and measurement uncertainty.** The two pressure-relief choices alone span 4.56 mm in removal depth. These are deterministic scenarios, with no basis for probabilistic confidence bounds. No parameter has been fitted to the three graph readings. In [Shiratori and Matsumoto's related batter](https://doi.org/10.11428/jhej1951.30.231) the apparent rises read from Fig. 7 are around 10, 43 and 59 mm at 600 s. The three corresponding water preparations give 0.619, 0.228 and 0.734 mm. All fall well outside the ±2 mm graph-reading allowance and the trend is wrong. Vessel, processing, surface definition and gas inventory differ. The hottest setting is 10 K lower than the published designation. These readings challenge the scale. They are not matched Yorkshire validation data. No comparable 600 s milk readings were substituted.

### Numerical findings and how to read the evidence

* **Discrete closure.** [Independent reconstruction](audit.py) checked 6,622 bulk samples and 27,360 cell observations across the 22 preparations. The entire duplicate record agrees and the physical histories match through 480 s before the door intervention. Worst reconstructed discrepancies were 4.08 × 10⁻¹⁶ kg or less and 1.10 × 10⁻⁷ J or less. See [residuals](reference/audit.txt). On all accepted grid steps the largest ledger residuals were below 6.08 × 10⁻¹⁶ kg and 3.00 × 10⁻⁷ J. The specimen plus tin ledger excludes the imposed chamber. A numerical balance cannot validate an empirical law.
* **Refinement.** At 16 cells, closed removal depth is 11.497, 11.468 and 11.450 mm at 2, 4 and 8 Hz. At 4 Hz, peak gauge pressure increases from 6.12 to 8.99, 12.33 and 16.29 kPa with successive spatial refinement. This local observable has not converged. The 16-cell reference differs from the 64-cell 8 Hz trajectory by up to 0.150 mm and 1.52 K centrally. The finest run is a comparator only. The accumulated 0.236 mJ pressure quadrature defect exceeds the 0.189 mJ viscous dissipation on the reference grid. The split into dissipative mechanisms is numerically sensitive despite small absolute energies.
* **Hot milk failure.** At 80 s the basal layer occupies 1.54, 4.64, 4.69 and 3.66 mm as cells increase from 8 to 64 at 4 Hz. At 16 cells it contains 90% of the gas volume at 80 s. At 64 cells and 8 Hz one local void fraction reaches 0.9897 and peak surface speed approaches 1.98 mm/s. The history differs from the 16-cell 4 Hz case by up to 3.41 mm. A vanishing amount of load-bearing solid in one element carries a macroscopic gas space. Local heating, the onset of resistance and gas dilation compete at a scale set by the mesh. This is evidence of localisation. It supplies no resolved bubble or shell shape. Do not use this rise for a cinematic claim.

For each arm **traces.csv** records a 5 s history of temperature, inventories, absolute pressure, material change and cumulative meters. **fields.csv** gives the bottom-up 20 s layer sections. The mean temperature weights condensed mass. Centre temperature interpolates adjacent cell centres at half current depth. Starch and protein fractions weight their respective constituent masses. Mean pressure weights pore volume. Peak pressure in traces is the spatial maximum at that instant. **grid.csv** samples every second and carries all-step running peaks, cumulative absolute surface motion, maximum immediately reversed speed (the smaller of consecutive opposite increments divided by the step) and ledger extrema. **refinement.csv** compares on that common second clock. Times of peak and intervention extrema can differ from 5 s samples. Use the [full input list](reference/inputs.csv) when comparing different formulations.

### What remains to be tested

The [proposed prospective protocol](Measurements.md) separates pilot measurements from independent paired blocks. Measure post-rest entrainment, bubble spectrum, heat flux and temperature at the boundaries, mass and geometry through time, vapour pathways, extensional setting and failure. Freeze predictions before collecting hold-out outcomes. Revisit pressure, permeability and shell mechanics in a spatially resolved, mesh-stable formulation before claiming a quantitative rise or collapse. A defensible next test is whether one common gas path can reproduce both mass loss and depth under a new heat input. The current unlimited access to ambient and the absence of fracture are major uncertainties.

**Other British Kitchen questions.** The [contact and hydration investigation](limits/README.md) retains the contact-dependent melting range of about 257–831 s despite the same 44.05 °C equilibrium. Even forcing the same end time leaves half-melt times between 46 and 121 s. Matched bulk hydration delay can hide over two hours of difference at the seed centre. The independent seed-coat comparison still fails. Neither texture nor sauce chemistry is established. These calculations do not implement the later refried-bean work.

### Regression and scope

The branch builds on [Phase II](https://github.com/aljoni/gastronomica/tree/59b713a601eb1d6a8e6e9d0bef2df43560d872c8) including [its computational checkpoint](https://github.com/aljoni/gastronomica/commit/a569cdb210867d480e32ad21d2ebfda9ce39c59a) and [Phase I](https://github.com/aljoni/gastronomica/commit/e38eed14ae3706c0ec52f0f7c05e0523be84fe63). All 423 existing Java cases remain, alongside [12 additional tests](../../engine/core/src/test/java/org/gastronomica/CellularSlabTest.java). From the root on a POSIX system, use the following for the full Java suite and the two earlier kitchen studies. The first Gradle run can require downloads.

~~~sh
(cd engine && ./gradlew clean build :cli:installDist :core:moistureVerification)
python3 -B kitchen/ii/run.py ../earlier-kitchens
python3 -B kitchen/ii/compare.py ../earlier-kitchens
sh engine/cli/build/install/gastronomica/bin/gastronomica --kitchen continue ../earlier-kitchens/world/reference/at-400.gki 12300 ../continued.gki
cmp ../continued.gki ../earlier-kitchens/world/reference/closed.gki
~~~

The Phase II runner first checks all 338 original outputs. Its own comparator covers 52 outputs. See the [prior study guide](../ii/README.md) and the [project overview](../../README.md) for earlier experiments. Research only. No assessment of safety, suitability for consumption or sensory quality.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Original work under the [Apache License 2.0](../../LICENSE).
