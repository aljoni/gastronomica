# What changed when the blade moved?

**A virtual experiment in mechanical redistribution** · Gastronomica research branch

Frequent stirring brought **more heat from the plate** into both systems, even though less food stayed in contact. At 120 s the frequently stirred egg had received 5.29 kJ more from the plate than the still control. It had also lost 6.17 kJ more through net vapour transport and about 1.01 kJ more to the surrounding air. It finished **3.38 °C cooler** on average, with a narrower temperature distribution and less aggregated protein. Extending the same runs to 240 s reversed the aggregation ranking. A final thermometer reading misses much of the history.

For mince, frequent stirring changed mean temperature by just −0.19 °C at 318 s but raised the modelled denatured fraction by 16.18 percentage points. The sign of that small temperature difference changed when the depth grid was refined. The protein contrast persisted. **The model retained substantially too much water and fat against the available beef comparison.**

These findings concern an experimental calculation. The trajectories and ledgers are reproducible. The predicted amount of liquid release, size of fragments, thermal histories and reaction rates lack matched experimental validation. Neither these calculations nor the films can assess food safety or suitability for consumption.

## The comparison

The [study plan](Plan.md) specified 318 s for mince and 120 s for egg. After an exploratory run, the egg histories were extended to **240 s as a secondary analysis**, retaining the original endpoint. An early tool-path error that started the blade immediately was corrected before recording the six matched trials. See the [model description](Mechanics.md), [experimental fixtures](Study.java) and [evidence review](science/Literature.md).

| Initial condition | Mince | Whole egg |
|---|---:|---:|
| Food mass | 150 g | 100 g |
| Water / lipid | 94.70 / 22.50 g | 75.30 / 10.00 g |
| Nominal depth | 8.57 mm | 5.71 mm |
| Prescribed plate | 170 °C | 125 °C |
| Initial junctions | 510 breakable | None, may form upon heating |
| Strokes at planned endpoint, still / intermittent / frequent | 0 / 13 / 78 | 0 / 5 / 29 |

Each bed started at 8 °C over 170 cm², with 187 parcels, six depth cells per parcel, a common assumed bulk density of 1,030 kg/m³, ambient air at 22 °C and dry contact conductance 310 W/(m² K). The mince formulation uses the catalogue beef plus distributed lipid and 0.2% glucose. The glucose content is an assumed substrate level. The egg uses the unchanged whole-egg definition. Within a food, geometry, composition, initial state and heating conditions match across trajectories. Results describe a single arrangement per resolution, with random seed 19383. There are no replicate-based error bars.

At 4 s the blade begins a 120 mm forward sweep over 2 s. The direction changes between strokes. Intermittent and frequent runs repeat at 24 and 4 s intervals. By 240 s the egg runs include 10 and 59 complete strokes. The motions are distinct histories with different numbers, directions and phases of strokes. The egg endpoint at 120 s is at the start of the next frequent sweep. The model prescribes the blade path and calculates which parcels ride, turn and separate. Neither motor work nor frictional heating is in the thermal budget.

## Mince · 318 s

| Treatment | Food (g) | Water (g) | Mean ± spatial SD (°C) | Cell range (°C) | Denatured / aggregated (%) | Plate (kJ) |
|---|---:|---:|---:|---:|---:|---:|
| Still | 130.73 | 75.73 | 73.50 ± 15.28 | 43.3–106.3 | 71.00 / 68.49 | 78.94 |
| Intermittent | 127.53 | 72.54 | 71.70 ± 17.28 | 37.2–104.8 | 81.90 / 81.38 | 85.28 |
| Frequent | 126.95 | 71.95 | 73.31 ± 14.77 | 38.0–103.8 | 87.18 / 86.68 | 88.04 |

Throughout this report temperature moments weight cells by current food mass. SD describes variation across cells. The two protein fractions share a total-protein denominator, with aggregated protein included in the denatured fraction. Plate energy includes the pan receiver. The pan itself is a prescribed reservoir.

| Treatment | Mean support / exposure (cm²) | Mean path / displacement (mm) | Parcel turns | Groups of 1 / 2–4 / ≥5 parcels | Largest group (g) |
|---|---:|---:|---:|---:|---:|
| Still | 166.9 / 218.5 | 1.1 / 1.1 | 0 | 0 / 0 / 1 | 130.73 |
| Intermittent | 164.6 / 449.3 | 155.8 / 22.6 | 506 | 181 / 3 / 0 | 1.39 |
| Frequent | 155.4 / 481.4 | 913.7 / 53.9 | 2,807 | 187 / 0 / 0 | 0.70 |

Support and exposure are time means. Paths and net displacement magnitudes are final parcel-mass-weighted means. Motion without a blade is possible as neighbours accommodate shrinkage. A turn swaps one parcel’s two faces. A group counts as connected only through intact junctions. Touching parcels can exchange heat even after those junctions break.

Separation began by 4.7 s in both stirred runs. By 72.8 s the frequent run had exhausted **all 510 initial links**. The remaining 245.2 s could redistribute and turn pieces, but could never break them any smaller. The 187 final pieces are the numerical resolution floor. Intermittent stirring left three pairs intact. The large increase in exposed area comes from newly open sides and rearrangement, without resolving a three-dimensional pile.

**Where the mass went.** In the frequent run 20.264 g evaporated directly from the food, 0.002 g condensed and 2.486 g drained as water. Of that drainage 1.411 g reached the receiver and evaporated, while 1.075 g left from the other face. Counting receiver evaporation a second time against food yield would overstate loss. The receiver retained only 0.305 g of fat despite 21.68 g of molten lipid still inside the food. Collected fat varied from 0.305 to 0.310 g across schedules. Its spatial distribution in the pan is unresolved.

**Little browning.** Still, intermittent and frequent trials produced 2.09, 0.73 and 0.39 µg of Maillard sugar equivalent across the food. These values are tiny and highly grid-sensitive. They cannot establish a visibly seared exterior. Thermal protein changes, dehydration and procedural shading must be distinguished from chemical browning.

## Whole egg · two observation times

| Time | Treatment | Food (g) | Mean ± spatial SD (°C) | Denatured / aggregated (%) | Thermal network index | Plate (kJ) |
|---|---|---:|---:|---:|---:|---:|
| 120 s | Still | 99.44 | 71.01 ± 15.07 | 35.79 / 24.56 | 0.096 | 24.40 |
| 120 s | Intermittent | 98.30 | 69.28 ± 14.43 | 41.64 / 23.98 | 0.073 | 26.89 |
| 120 s | Frequent | 97.08 | 67.63 ± 9.47 | 32.82 / 16.39 | 0.039 | 29.69 |
| 240 s | Still | 96.18 | 82.09 ± 12.51 | 70.65 / 64.53 | 0.414 | 37.21 |
| 240 s | Intermittent | 93.82 | 77.46 ± 14.19 | 91.49 / 82.95 | 0.540 | 41.96 |
| 240 s | Frequent | 91.02 | 74.36 ± 10.29 | 87.34 / 77.02 | 0.470 | 48.31 |

The frequent trajectory first overtook still in aggregation **after the primary endpoint** at 173.6 s in the 10 Hz records. The later result cannot replace the planned comparison. Denaturation and subsequent aggregation integrate earlier exposure. A hot layer can progress rapidly before the upper layers respond. Repeated inversions distribute that exposure. At 120 s, average downward and upward cell temperatures were 95.1 and 51.4 °C in still egg, compared with 80.5 and 58.2 °C in frequent egg. Water remaining fell from 75.30 g initially to 74.74, 73.60 and 72.38 g respectively at 120 s. Egg lipid drainage was disabled and no liquid drip was calculated.

| Time | Treatment | Mean support / exposure (cm²) | Path / displacement (mm) | Groups of 1 / 2–4 / ≥5 parcels | Largest group (g) |
|---|---|---:|---:|---:|---:|
| 120 s | Still | 169.9 / 204.7 | 0.04 / 0.04 | 0 / 0 / 1 | 99.44 |
| 120 s | Intermittent | 167.9 / 332.9 | 26.1 / 6.3 | 22 / 7 / 1 | 78.99 |
| 120 s | Frequent | 159.2 / 373.3 | 141.7 / 11.5 | 83 / 8 / 7 | 13.01 |
| 240 s | Still | 169.4 / 204.1 | 0.31 / 0.31 | 0 / 0 / 1 | 96.18 |
| 240 s | Intermittent | 166.9 / 347.5 | 63.1 / 10.9 | 103 / 18 / 4 | 12.19 |
| 240 s | Frequent | 157.6 / 380.0 | 332.4 / 22.6 | 135 / 20 / 2 | 2.89 |

**A counterexample to reading groups as curds.** Still egg had 187 components at 78.9 s, 163 at 79.0 s and one 99.86 g component at 79.1 s. At that point only 10.25% of protein had aggregated and the mass-mean thermal network index was 0.00034. Neighbouring parcels become eligible to link when each has some positive network participation, even in a single layer. The two active layers need not align. This threshold can connect a whole sheet across a thin setting base. Spatial grouping therefore measures connectivity, never solid curd yield. Likewise, the complement of aggregated protein includes native and unfolded protein, and cannot measure liquid egg. The simulation lacks a free liquid surface, measured shear rheology and pan adhesion.

## Which parts of the motion matter?

[Channels.java](Channels.java) reuses each frequently stirred horizontal path at every thermal step. Alternative calculations disable selected heat-transfer pathways or suppress lift or inversion while retaining the same plan positions. Each variant evolves its own temperature, moisture and dimensions. These are diagnostic interventions. Their kinematics need not follow from their altered material state. Effects can interact and should not be added together.

| Motion or pathway | Mince 318 s mean / SD (°C) | Plate (kJ) | Egg 120 s mean / SD (°C) | Plate (kJ) | Egg aggregate at 120 / 240 s (%) |
|---|---:|---:|---:|---:|---:|
| Full path | 73.31 / 14.77 | 88.04 | 67.63 / 9.47 | 29.69 | 16.39 / 77.02 |
| Slide only | 68.44 / 18.10 | 79.05 | 68.79 / 16.42 | 24.45 | 24.12 / 54.39 |
| Slide and lift | 68.69 / 18.09 | 76.35 | 67.48 / 16.18 | 23.87 | 21.99 / 52.51 |
| Slide and invert | 73.85 / 14.81 | 91.89 | 68.99 / 9.42 | 30.90 | 18.91 / 83.78 |
| Full, omit extra side exchange with air | 82.77 / 11.30 | 86.22 | 74.39 / 7.96 | 28.82 | 23.67 / 96.01 |
| Full, omit interparcel conduction | 73.28 / 14.81 | 88.04 | 67.62 / 9.49 | 29.69 | 16.42 / 76.96 |

- **Contact renewal competes with lost contact.** In mince, adding inversion to slide raised plate heat by 12.85 kJ. Adding lift to the inverted case reduced it by 3.86 kJ. In egg at 120 s inversion alone narrowed the spatial SD by 7.00 °C relative to slide. These effects depend on the assumed rule for turnover.
- **How the sides cool is critical.** Accessible side area multiplies convection and moisture exchange on the upward boundary. Radiation keeps the original top area. Removing the multiplier increased the frequent-run mean by 9.46 °C in mince and 6.76 °C in egg. The 240 s egg aggregate changed from 77% to 96%. A large share of the result depends on this unresolved spatial approximation.
- **Heat transfer between neighbours has a smaller effect on the mean here.** Suppressing those links changed the planned endpoint means by less than 0.04 °C. The full frequent runs still exchanged about 802 J and 160 J respectively in absolute pairwise transfer. The signed sum cancels. This intervention retains the geometry used to calculate blocked sides.

## Numerical sensitivity

The following values are **frequent minus still**. Aggregation differences are percentage points of total protein. The rightmost column is the absolute largest egg component in the frequent run. The controls for the movement-only and strain perturbations are the nominal still runs. There is no independent intermediate-schedule refinement.

| Variant | Mince Δ°C, 318 s | Mince Δ aggregation | Egg Δ°C, 120 s | Egg Δ aggregation, 120 s | Egg Δ aggregation, 240 s | Largest, 120 s (g) |
|---|---:|---:|---:|---:|---:|---:|
| Nominal 0.1 s thermal, 0.02 s motion | −0.19 | +18.19 | −3.38 | −8.17 | +12.49 | 13.01 |
| Motion 0.01 s | −0.44 | +17.16 | −3.38 | −8.22 | +11.94 | 27.03 |
| Thermal 0.05 s and motion 0.01 s | −0.35 | +17.78 | −3.38 | −8.09 | +12.45 | 24.45 |
| 12 depth cells | +0.83 | +17.28 | −2.24 | −5.82 | +20.03 | 15.63 |
| 301 parcels | −0.66 | +19.15 | −4.55 | −9.52 | +6.77 | 15.45 |
| Break strain 0.10 | −0.40 | +16.91 | −3.38 | −8.17 | +12.51 | 12.49 |
| Break strain 0.40 | −0.30 | +17.97 | −3.35 | −8.17 | +13.39 | 32.22 |

Compare the second and third rows to isolate the thermal interval at fixed movement interval in the frequent runs. Doubling movement frequency alone more than doubled the largest egg group at 120 s, despite a mean temperature change below 0.01 °C. The nominal break strain of 0.20 is provisional. At 0.40 the largest frequent egg group at 240 s rose from 2.89 to 17.52 g. No quantitative curd-size conclusion follows.

Depth refinement changed frequent mince from 73.31 to 77.27 °C and the corresponding still case from 73.50 to 76.44 °C. Maillard equivalents rose to 42.76 and 167.72 µg respectively. Hot near-wall cells sample a different physical depth and strongly nonlinear rates. Neither browning magnitude nor the ordering of the mean mince temperatures has converged. The 301-parcel bed changes initial neighbour count, attainable fragment size, exposed perimeter and spatial sampling of the fat distribution. This tests the representation as well as discretisation. These ranges describe sensitivity to the settings explored.

## Comparison with published observations

**Beef yield fails a useful scale check.** The [USDA ARS cooking-yield report, Showell et al., Ground Beef Study, NDB 23575](https://www.ars.usda.gov/ARSUserFiles/80400535/Data/retn/USDA_CookingYields_MeatPoultry.pdf) reports a 67% mean drained yield, range 64–72%, for four observations. Compare at 318 s and express component changes as percentages of initial total mass, excluding the pan receiver.

| Source | Retained yield (%) | Water change (%) | Fat change (%) |
|---|---:|---:|---:|
| USDA summary | 67 | −27.8 | −5.3 |
| Still | 87.15 | −12.65 | −0.20 |
| Intermittent | 85.02 | −14.77 | −0.21 |
| Frequent | 84.63 | −15.17 | −0.20 |

Even the lowest model yield exceeds the reference mean by 17.63 percentage points. On a 150 g basis, the frequent run lost about 22.75 g water and 0.30 g fat against a scaled 41.7 g and 7.95 g. The published skillet and colander procedure differs in heating, arrangement and post-cook drainage. The comparison cannot establish which schedule works best or identify a unique correction. The inherited drainage rate, intact-muscle moisture assumptions and missing mechanical squeezing all merit separate experiments.

**Egg kinetics show a mismatch too.** On a prescribed 5 °C/min ramp the [independent calculation](science/ProteinProbe.java) first produced a positive thermal network index at 77.25 °C across three timesteps. [Guo, NETZSCH application note 418](https://analyzing-testing.netzsch.com/_Resources/Persistent/9/6/2/d/962dc6cf807de9b392ef12c33f514d97a30852d4/AN418_~1.pdf) shows a whole-egg modulus crossover near 74 °C. These measurements and the model index represent different events. Four-minute holds reproduce the direction of the increased resistance after stronger heating reported by [Wang, Ma and Chi](https://doi.org/10.3390/foods12071474), without predicting measured viscosity. The [constitutive checks](science/Literature.md) give the protocols and limitations. The publications informed development. No blind validation or fitting on these measurements took place.

## Verification and remaining errors

1. **Software.** All 275 tests passed with 227 Core and 48 CLI tests, no skips. This includes the 253 earlier regressions, 11 Fire and Ice tests and 11 new [moving-bed tests](../engine/core/src/test/java/org/gastronomica/MovingBedTest.java). They cover a Fourier pair and its reflection, a raised interface, inversion, a pure mechanical pass with unchanged serialized food states, bond creation and damage, renaming and production-pool equivalence, among other checks. For constant-rate protein holds the analytical two-step solution agreed within 10⁻¹¹ absolute fraction.
2. **Replay.** All six runs reproduced the summary, tool, group, parcel and depth streams byte for byte from the recorded 50 Hz blade histories in this environment. The full-path channel replay also checks terminal serialized columns and plate heat against the live calculation. This tests determinism on the tested stack.
3. **Balances.** Across six nominal and 18 sensitivity trials [the independent ledger reader](audit.py) reconstructed combined food and receiver budgets at every 0.1 s observation. Maximum absolute mass and energy errors were 3.15 × 10⁻¹¹ g and 1.57 × 10⁻⁷ J or less, below the planned 0.001 g and 0.1 J limits. The maximum explicit lateral conductance sum times timestep divided by cell heat capacity was 0.000953 or less against a 0.45 guard. This guard checks only the lateral update. The global thermal balance counts net vapour enthalpy, external drainage, air, plate and conversion terms. It excludes mechanical work. The six full recordings also support independent reconstruction from 1 Hz depth profiles.
4. **Geometry.** The [independent all-pair audit](science/GeometryAudit.py) reads exported coordinates without the simulator’s neighbour cache. It reconstructs pre-shrinkage supported and exposed area within 0.002 and 0.030 mm² respectively and group mass within 3 × 10⁻¹³ g. Area used during the thermal update differs from the post-update snapshot by up to 0.45 mm² for support. The field `contactC` averages pan-facing cell temperatures over **all** parcels, including raised ones. Restricting it to supported parcels changes one frequent mince observation by 3.53 °C.

**Projection leaves real overlap.** The [geometry results](science/GeometryAudit.csv) compare centre spacing to mean pair pitch. At least one supported pair fell below 95% of target spacing in 461 of 3,181 frequent mince frames (14.49%), versus 2.42% intermittent, 1.08% frequent egg and 0.17% intermittent egg. Neither still trial crossed this diagnostic threshold. The minimum supported ratio was 0.842 in frequent mince. Four projection sweeps leave local compression and occasional interpenetration. Summed support measures assigned parcel footprints. Overlap can make this sum exceed the geometric union. The 106 mm motion radius and inherited 400 cm² receiver coverage area are separate approximations.

To repeat the geometry check from the source root with Python and NumPy, pass a complete six-run recording directory. Differences at the last printed digit can arise from platform arithmetic.

```sh
python3 stir/science/GeometryAudit.py "$states" > "$out/GeometryAudit.csv"
```

The most informative follow-up would measure contact area, face orientation, mass losses and heat flow simultaneously. Separate tests of side evaporation and drainage should precede attempts to fit blade entrainment. A mesh-independent rule for connected material and a resolved or measured liquid flow law are needed before comparing visible curds or fragment sizes. The films illustrate the computed trajectories. Surface detail, steam, pooled liquid placement and sound are procedural interpretations.

Conceived and directed by Alex Nicholson. Research, software, verification, documentation and production developed with substantial assistance from ChatGPT and OpenAI Codex.
