# Spatial cooking on a prescribed surface

## First experiment

In the Bowl add 80 g of whole egg at 20 °C. Stir for a few kitchen seconds, stop stirring and move the batch to an empty Pan. Select the spatial projection. Apply a moderate thermal boundary such as 125 °C. Save this kitchen before the first stroke. Advance in known intervals, drag the spatula through the centre, then inspect a column. Try a second copy with the same elapsed time and no blade. A stroke itself advances **one simulated second** for every active station. For precise event timing use Pause and explicit steps. Move the complete preparation to the empty Board to observe cooling. The saved original remains a separate experiment when you branch with Save As.

This workflow tests a homogeneous mixing treatment followed by a spatial material projection. In the Bowl, stirring affects such properties as fat dispersion. No bubbles, resolved whisk path or fluid circulation are added. Visual appearance and computed temperature cannot establish food safety.

## What is spatial

Core's `PanSheet` owns a single mobile layer of **37 material columns, each with four depth cells**. It builds on `MovingBed`, `PorousFood`, `PanPool` and the network model from The Art of Scrambling. The implementation is in `engine/core/src/main/java/org/gastronomica`. The checkout's `stir/Mechanics.md`, `stir/science/Literature.md`, `stir/Findings.md` and `engine/docs/structure.md` explain the prior method, provisional material laws and unsuccessful comparisons. The new copy constructor leaves the previous study's integration path unchanged.

A bulk source can be projected once, including a supported combination with no recipe name. The current trial accepts 40–150 g of unfrozen mixture at 0–100 °C, at least 20% water and at least 1% combined protein and starch by mass. Active yeast, retained CO₂, extension models and incompatible solver steps are unsupported. These limits screen inputs for this test domain. They do not establish that the same mechanical law is appropriate for every accepted mixture.

1. The host transfers the source through a Kitchen export receipt. Core splits that exact checkpoint into equal portions. The initial total footprint is prescribed at 0.017 m², following the earlier experiment. Depth equals source volume divided by footprint. Flat-to-flat pitch is the square root of twice the parcel area divided by √3. The model begins with a triangular lattice and no bonds.
2. Species, heat capacity, enthalpy, composition, reaction indices, bulk age and allocated ledgers follow each portion. The input bytes remain in the spatial checkpoint. Projection interprets the batch as homogeneous. The old bulk surface temperature and drying proxy have no spatial distribution to transfer. New exposed faces start at the bulk temperature. The porous columns carry local moisture and peak temperature. Their bulk skin proxy stays zero. Existing hot surface detail cannot be recovered by spreading.
3. The simulation tracks the evolving coordinate and thickness of each cell. Half the local water-volume loss contributes to shrinkage with an isotropic area exponent of 2/3. This is a provisional deformation assumption. No independent in-plane water transport or inter-column composition blending occurs. Vertical water transport and heat transport use the porous solver. Neighbouring columns exchange equal and opposite lateral heat according to overlapping vertical intervals, separation, thermal resistance and exposed area.
4. The prescribed pan has radius 106 mm, boundary temperature 0–220 °C and nominal dry contact coefficient 310 W/(m² K). A gap adds thermal resistance equal to gap divided by 0.026 W/(m K). The Board uses an illustrative lower contact coefficient of 25 W/(m² K) and 20 °C. There is no heat capacity for these two boundaries. Transfer preserves planar coordinates and the radial constraint, a limitation on the Board. Air is 20 °C with 1,200 Pa vapour pressure. Exposed perimeter augments the top convection and vapour exchange. The default moisture material has zero hydraulic permeability and lipid drainage is disabled. Neither a cooking-oil film nor fat uptake is resolved here.
5. Motion advances at 100 Hz. Heat advances at 10 Hz from the end pose of each ten motion samples. The porous solver may subdivide a rejected nonlinear step. This does not depend on graphics settings. Very short changes of contact between thermal samples can be missed. A one-second trial is accepted only after validation of the columns, release of the blade and a successful balance check.

## Blade and network

The saved stroke gives the initial and final centres of the leading edge in millimetres relative to the pan centre. Core converts the coordinates to metres. Endpoints lie within a radius of 100 mm and the stroke spans at least 5 mm. The path is linear over 0.9 s, followed by 0.1 s of clearance. The blade spans 64 mm across the motion with a 38 mm ramp behind the edge. Its orientation follows the displacement. The centre test ignores contact of the tool edges and handle with the cookware.

The inherited law entrains centres under the ramp. Attempted planar displacement is 0.28 plus 0.22 times the consistency index, times blade travel. The imposed underside gap increases from 1.5 to 8 mm along the ramp. On release, slip of at least π/2 times current pitch toggles orientation. A turn reverses the order of boundary assignment while retaining all depth histories. Settling uses gravity without rebound. The unique engaged count and peak gap describe the last second's 100 motion samples. Mean contact covers the ten thermal updates, while endpoint contact describes only the last update. Every supported stroke ends with the blade raised and the parcels settled.

The network is enabled by local protein coagulation and starch gelatinisation. Previously unbroken neighbours with positive network participation on both sides can attach within 1.02 times their mean pitch. A junction fails irreversibly beyond 1.20 times this pitch. Four alternating mass-weighted constraint sweeps approximate separation and cohesion. The linked groups are graph components, including isolated liquid elements. They cannot identify actual curds. Geometric and kinetic thresholds, gap law and slip are uncalibrated assumptions. There is no resolved blade force, tensile stress, momentum balance, folding flow, stacking, adhesive work or fracture energy. Hexagons depict equivalent footprints. The collision approximation uses scalar pitch, so drawn corners can overlap or leave gaps. No droplet or microscopic pore geometry is implied.

## What can be conserved and replayed

The spatial account starts at projection. Stored energy sums cell heat capacity times Celsius temperature. The balance adds net boundary heat and the explicit change in sensible energy due to constituent conversion. It subtracts net exported vapour and gas enthalpy. Internal heat links cancel in the global sum. Condensation counts as a negative net outlet. The existing solver does not supply the mechanical energies listed above or a lipid fusion enthalpy. Conservation of this ledger cannot establish conservation of all physical energy.

The Studio host cancels the internal transfer against the earlier Kitchen export for both mass and enthalpy. The spatial summary excludes matched internal water transfers from bulk drainage. Mean temperature uses heat capacity weights, surface temperature uses upper-face area weights, path uses current mass weights, and coagulation and gelatinisation use their respective constituent weights. A zero fraction for an absent constituent has no interpretation. Summary consistency and water activity derive from an equivalent bulk composition. Probes show actual cells.

The GPS1 record includes the input checkpoint, time-ordered boundaries and strokes, terminal porous columns, pool, graph, orientation, motion history and diagnostic integrals. Core restores through replay and checks every byte of the resulting record, including the terminal state. The checksum is a corruption check. Use trusted input only. The graphical clock, camera and rendering presets are absent from the record. The supported horizon is 900 spatial seconds. A computational branch retains independent copies of all live material. It does not create additional physical mass within a kitchen.

## Matched numerical comparisons

The Java fixture uses 80 g at 20 °C after 6 s of insulated bulk stirring at intensity 0.75. Heating lasts 180 s at 125 °C, followed by 30 s on the Board. The initial mixing boundary is insulated to isolate the subsequent spatula treatment. Studio's ordinary Bowl has air exchange, so a hand-prepared batch can differ slightly. Each stroke sweeps between opposite points 70 mm from centre. Starting along positive X, successive headings increment by 2.399963229728653 radians. Six early and six late strokes use the same ordered paths with different start times, 8 or 104 s after projection, spaced at 8 s intervals. The 22-stroke series begins at 8 s. A second composition uses 20 g flour and 60 g water.

| Condition at 180 s | Mean °C | Food g | Protein coagulated | Bonds formed / torn | Connected groups | Mean path mm | After 30 s rest °C |
|---|---:|---:|---:|---:|---:|---:|---:|
| Undisturbed | 84.736 | 76.764 | 67.30% | 90 / 0 | 1 | 0.33 | 73.11 |
| Six early strokes | 82.045 | 76.341 | 59.07% | 22 / 0 | 17 | 31.71 | 69.50 |
| Six late strokes | 83.650 | 76.651 | 65.36% | 90 / 41 | 4 | 61.38 | 71.51 |
| 22 regular strokes | 82.483 | 76.429 | 61.64% | 81 / 56 | 12 | 148.77 | 70.21 |
| Flour and water, 22 strokes | 82.560 | 76.010 | 21.69% | 44 / 15 | 11 | 117.44 | 69.70 |

Early strokes reduced opportunities to form junctions. Late strokes encountered an existing network. The first late stroke tore twelve bonds while the graph still had one connected group. Group count alone therefore misses material history. The flour mixture had a starch transformation index of 0.03284 at 180 s. No measurements validate the connectivity, colour, kinetics or final texture. This is a coarse trial for interactive use. Changing pitch also changes the slip threshold and neighbour graph. No grid-converged curd prediction is established.

### Limits and numerical residuals

Twelve undisturbed runs varied initial egg mass (40, 80, 150 g) and boundary temperature (0, 20, 125, 220 °C) through 900 s. All reached the horizon and rejected one extra second without mutation. The extreme 40 g, 220 °C case reached 179.75 °C mean temperature with only 0.00554 g water remaining. Dry high-temperature decomposition and volatile loss are insufficiently modelled. The 80 g, 0 °C case reached 80.27 g by net condensation from the prescribed atmosphere.

The largest absolute energy residual sampled every 100 s was 3.93 × 10⁻⁶ J rounded upward. For 80 g at 20 °C the signed residual changed from roughly 10⁻¹¹ J at 500 s to −3.26 × 10⁻⁶ J at 900 s. Reaction conversion was zero. A separate solver copy with the local energy residual criterion tightened by a factor of 100 gave +9.09 × 10⁻¹³ J at 900 s and the same reported mean of 18.995760 °C. This supports accumulated nonlinear stopping error as an explanation. It provides no spatial convergence test. Production tolerances were preserved.

## Reproduce

From the repository root use the guide's JDK 21 build and its absolute output directory in `out`. Write results into an unused directory. The default check includes 109 s save and restore, continuation through cooling and exact terminal comparisons.

~~~sh
cp="$out/input/*:$out/test"
java -Xmx512m -cp "$cp" org.gastronomica.studio.BedCheck > bed.csv
java -Xmx512m -cp "$cp" org.gastronomica.studio.BedCheck --limits > limits.csv
shasum -a 256 bed.csv limits.csv
(cd engine && ./gradlew :core:test --tests org.gastronomica.PanSheetTest --tests org.gastronomica.MovingBedTest)
~~~

Apple Silicon verification used Java 21 and LF-terminated CSV. The expected SHA-256 digests are

~~~text
6b799192e97232dd64a4f86559d1b8547d5af68b5c8be35cc27283b842b40851  bed.csv
5a51299622a8d8d156f6b92a45cc140a571ac1e2f8a8c453d3b492ef652818d0  limits.csv
~~~

The optional residual control compiles a single source copy ahead of the preserved Core on the class path. Use an unused scratch path, with the same working directory and class path as above.

~~~sh
scratch=$(mktemp -d)
sed 's/2e-11 \* s.c/2e-13 * s.c/' engine/core/src/main/java/org/gastronomica/PorousSolver.java > "$scratch/PorousSolver.java"
javac --release 21 -cp "$cp" -d "$scratch" "$scratch/PorousSolver.java"
java -Xmx512m -cp "$scratch:$cp" org.gastronomica.studio.BedCheck --quiet > quiet-tight.csv
shasum -a 256 quiet-tight.csv
~~~

The reference digest is `51919c5eee38bd4530655a59353e8aecb53cf30bf59df25785c08e9981ee2ad1`.
