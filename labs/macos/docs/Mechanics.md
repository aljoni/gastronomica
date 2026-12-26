# Why the strip lifts, and what happens next

**Lab 0.3.0 with Core 0.6.0.** The largest change in contact occurred near the first turn. At eight minutes the strip had nearly settled flat. Preventing the gap from influencing heat transfer changed final mass, even with the same initial inventory and turns. Neither the lift height nor its duration has been validated on a physical sample.

## Repeat the experiment

Use **Bacon** for the reference conditions. Press Space to play or pause and the full stop key to step. Turn with T after 120, 240 and 360 simulated seconds. Pause at 480. At 120 choose **Tip**, turn, compare the support map, then step one second. Inspect a station near an end and one in the middle. Choose C to section the strip lengthwise. The picture shows two projections of one experiment. [Details of the mapping](StripRendering.md) explain which quantities are scientific.

From **Experiment → Replay & verify…** open the [archived recording](../examples/bacon-legacy.json) or any row below. This computes the history and checks the terminal checkpoint. For interactive observation start a new sample. To reproduce the simulation tables, use Bash, shasum and JDK 21 from the Lab source root. The optional report and external scoring commands also require Python 3.9 or later.

```sh
./research/mechanics/reproduce.sh
shasum -a 256 -c research/mechanics/performance/inputs.sha256
# Optional after ./tools/graphics.sh
python3 research/mechanics/report.py build/gallery build/Findings.html
```

The offline report embeds six captures and checks all 1,936 mechanical frames against the recorded spans and lifts. The first command verifies the baseline and forecast files, runs the current Java worker classes against the pinned JAR in a separate output tree, and compares all five numerical exports. The chart of predicted yields uses the simulation exports only. External scoring requires separately obtained measurements as described below. See [timing instructions](../research/mechanics/performance/README.md) before repeating the CPU experiment. The 0.2 adapter is in [legacy](../research/mechanics/legacy) beside the study. Published Lab 0.1 and 0.2 scripts retain separate JARs. The [film](Movie.md) uses the numerical engine with an offline camera and synthesized audio.

## Historical replay

Initial mass was 36.018 g. The display rounded it to 36.0 g. Thickness 4 mm, initial 8 °C, 40 cells per lane, seed 19383, prescribed 170 °C pan, 22 °C ambient setting, 310 W/(m² K) and moving geometry. There was no added medium. Sample before each turn. The [full precision historical run](../research/mechanics/legacy.csv) reproduces every supplied reading at display precision. This checks software behaviour only.

| s | g | Lean bottom °C | Half-depth °C | Lean top °C |
|---:|---:|---:|---:|---:|
|0|36.0|8.0|8.0|8.0|
|120|32.6|121.7|86.6|68.8|
|240|28.6|129.5|90.3|72.4|
|360|26.2|139.5|93.1|75.2|
|480|24.4|144.2|95.6|79.4|

The old columns could lose water and shrink but had neither a bending moment nor an outward path for lipid. The final maximum lane thickness was 3.937 mm. A small change in this dimension alone says little about the change in area.

## Matched interventions

| Recording | 480 s mass g | Lean mid °C | Maximum lift mm | Least support % | Lipid released g |
|---|---:|---:|---:|---:|---:|
| [Fixed](../examples/bacon-fixed.json) |25.213|93.86|—|100 imposed|0|
| [Moving](../examples/bacon-moving.json) |24.415|95.55|—|100 imposed|0|
| [Bend without feedback](../examples/bacon-oneway.json) |24.415|95.55|4.51|52.1|0|
| [Dry gaps](../examples/bacon-dry.json) |25.030|94.50|7.59|50.9|0|
| [Coupled pool](../examples/bacon-coupled.json) |23.072|93.86|7.62|50.5|2.072|
| [Finite pan](../examples/bacon-finite.json) |23.084|93.84|7.63|50.7|2.071|

All six rows start with the same constituent masses. **Dry gaps versus bend without feedback** isolates the consequence of using the support solution. Opening the face to vapour and reducing thermal contact together leave 0.614 g more food at the end. Activating lipid mobility, collection and wet contact together then reduces final mass by 1.957 g. This last difference combines several effects. The 2.072 g of released lipid remains in the receiver. Of 0.450 g of tissue drip, 0.447 g reaches the pan and subsequently evaporates. Upper-side drip exits the domain. The exudate supplies about 650 J net to the food. The prescribed pan supplies heat without changing its temperature.

The coupled strip's peak lift shifts from 1.446 to 7.624 mm on inversion at unchanged clock and mass. Support rises from 51.9% to 56.9% as the distribution changes, then falls to 50.5% one second later. **The 45° constraint binds at the turn and at 121 and 122 s.** Interpret the peak as a limited model result. At 480 s, 99.94% support and 0.0014 mm lift indicate near-flat equilibrium. No viscous set or permanent buckling is fitted. The model predicts an arc length of 118.89 mm from 152 mm. Longitudinal shortening can force transverse widening under the inherited area law.

Temperatures in this table use the current-area-weighted mean of the lean lane half-depth probes. The app initially selects the middle station (94.81 °C at 480 s). End temperatures are cell averages. Avoid pooling high and low face measurements across a turn. Thermal probes, maximum lane thickness, equivalent mechanical thickness, support area and peak lift are distinct quantities.

## Following the physical calculation

[StripTrial.java](../Engine/StripTrial.java) defines a template with 11 equal reference-length stations. Each has a lean and a soft lane. Their combined initial area is 0.009 m² over the assembly. Lean share is the bin mean of 0.55 + 0.20 × [cos(4πx) + 0.5 sin(2πx)] for fractional initial position x. This analytic heterogeneity is a design input with overall share 55%. It does not define curvature or prescribe when it appears. The seed selects procedural detail. Orientation defaults to parallel to the strip. The moving law assigns half of lost water volume to collapse and two thirds as the area exponent. The [Java presets](../Engine/Experiment.java) and [ingredient discussion](Science.md) specify the starting tissues. They are illustrative, without a measured mechanical calibration.

Core projects the cellular volume, temperature history, denaturation, moisture and remaining solid lipid into stress-free strain and elastic rigidity. The first strain moment about the neutral axis produces spontaneous curvature. Each station is subdivided into four mechanical intervals. A gravitational obstacle solve constrains the underside. A proximity estimate at 0.1 mm gives direct support. The remaining fraction exchanges through a gas and radiation resistance and a partially ventilated gap. Local gaps also limit liquid-film contact. The updated temperature and moisture fields feed the next equilibrium. A turn reflects the preferred curvature and reverses the down-facing material face. The board uses air on both sides. A controlled thermal-contact override keeps all nominal contact in the one-way mode.

Lab follows the existing exposed-face air prescription, ambient setting +3 °C on the pan and the setting itself on the board. This also supplies the finite plate and pool loss reference. The 700 J/K plate with 500 W power ceiling and 2.5 W/K ambient loss starts at the target. The bacon run dips to 167.97 °C. The 232 °C steak target cannot be maintained in this example even unloaded (required heat loss already exceeds 500 W). This is a single thermal node. It cannot locate local cold spots.

Core's `docs/strip.md`, `docs/strip-mechanics.md` and `docs/pool.md` contain equations, evidence and API examples. These models omit mechanical work in the heat ledger, pressure-dependent conductance, friction, twisting, self-contact, lateral conduction within the strip, lipid fusion heat inside tissue, separation of solutes, detailed wetting dynamics and interaction between individual rashers. The two-zone steak option remains a separate edge experiment.

## Numerical sensitivity and controls

The default is 11 × 2 × 40 cells, with one second per outer step. The following are [recorded samples](../research/mechanics/results/trials.csv). Refined variants record every ten seconds and on both sides of a turn. Their recorded maxima can miss short excursions.

| Change from coupled | Final g | Largest recorded lift mm |
|---|---:|---:|
| 5 / 21 / 31 axial stations |22.851 / 23.073 / 23.071|8.15 / 6.99 / 6.93|
| 16 / 64 / 96 cells in depth |23.229 / 23.041 / 23.028|7.57 / 7.63 / 7.64|
| 0.50 / 0.25 s coupling |23.066 / 23.063|7.62 / 7.62|
| Uniform lane widths |22.731|6.51|
| Transverse fibres |22.686|1.52|
| 2 / 6 mm initial thickness |7.774 / 41.146|4.25 / 5.95|

Axial resolution matters strongly to peak lift. Fine time stepping changes endpoint mass by approximately 0.01 g but this does not establish convergence in contact, drainage or slope. Thickness trials hold area fixed and change initial inventory. Uniform width retains through-depth gradients. In Core's anonymous symmetric laminate the bending contributions cancel. Moving the active layer to one side at the same thermal history produces 7.5 m⁻¹ free curvature. The theory and checks accompany the Core release.

[Additional post-comparison perturbations](../research/mechanics/results/sensitivity.csv) hold initial geometry and density fixed. Exchanging five mass percentage points of water and lipid in the lean lane gives 7.58 and 7.62 mm peak lifts, both limited. It also changes heat capacity, phase state and transport, so this is not a partial derivative with respect to water alone. Halving and doubling all modulus scales gives 4.15 and 9.46 mm peak lift and 93.8% and 72.0% mean support. Larger stiffness increases the cost of straightening against gravity. Hot modulus measurements are a high priority. No parameters changed after scoring.

## What the experiments can and cannot establish

[The original plan](../research/mechanics/protocol.md) distinguishes the software regression and development data from subsequent comparisons. The [public transfer protocol](../research/mechanics/comparison-plan.md) omits one numerical result exposed by a search snippet before prediction. The six main results were extracted later. This was not strictly blind. The comparison manifest records the public transcription's digest. No manifest establishes an independent timestamp.

[Gibis, Burk and Weiss, ICoMST 2013, pp. 2–3, Fig. 1 and Table 1](https://digicomst.ie/wp-content/uploads/2020/05/2013_06_05.pdf#page=2) report pan-fried 2 mm bacon weighed after an hour. The simulation assumes a single midpoint turn followed by 3600 s off heat. The paper used repeated turning after one minute, leaner bacon and a sunflower-oil wipe on a coated pan. Contact h and starting temperature were assumed. Protocol and composition differences limit the comparison.

In the historical assessment, mean absolute error fell from 9.49 percentage points for moving to 3.00 for coupled at the band midpoints. Some very dry simulations regain mass on the board by vapour uptake. The 160 °C six-minute moving sample goes from 60.26 to 62.52% yield. Final yield alone cannot establish the correct mechanism. [Warm and rested yields](../research/mechanics/results/transfer.csv) in this repository are model predictions.

A separate flat 4 mm reconstruction in Core underestimated fat loss and overestimated yield relative to [Showell et al.](https://toolbox.foodcomp.info/References/RecipeCalculation/Showell%20et%20al%20%20-%20%20Cooking%20Yields%20and%20nutrient%20retention%20factors%20of%20bacon.pdf). In a [pork loin comparison](https://doi.org/10.1071/AN22389) conditioned on measured losses and full protein activation, volume and transverse area errors were much larger than longitudinal errors. No independent matched curvature or contact data were found. All bending and appearance results remain exploratory.

### Optional local comparison

The external observations and individual errors are excluded from the public files. If authorised to use the source, prepare a CSV outside the checkout with columns `nominalC,min,lossPct`. Enter percentage **loss** of initial mass for each of the six nominal conditions in `transfer.csv`. Use the four rounded text endpoints and digitise the two intermediate low-temperature points in Figure 1. Different readings of the plotted points can change the scores. Run from the Lab root.

```sh
python3 research/mechanics/score.py --loss /path/to/your/loss.csv
```

The scorer prints mean signed and mean absolute errors in retained yield, in percentage points, at each temperature offset. It writes no observation files. Its optional `--results build/mechanics` reads regenerated predictions.

## Other samples

The 28 mm steak trial uses 8 °C initial, 232 °C plate, h 410, turn at 260 s and board from 400 to 868 s. With a prescribed pan, dry gaps and pooling end near 37.03 and 37.02 °C at mean half-depth. Adding 15 g of 4 °C butter at the start yields 35.60 °C. The equivalent finite pair finish at 35.98 and 33.90 °C. The [native plate recording](../examples/steak-plate.json) instead adds butter at 60 s. It shows a separate charge alongside the drained-liquid receiver. Its timing differs intentionally. One body under a common support, a single through-depth tissue type and this thickness-to-length ratio limit the bending interpretation.

The egg history was incomplete. The controlled 9600 s stress sequence in the protocol leaves 12.140 g with 0.0086 g water. The dry-protein index changes but has no volatile outlet, char yield or reaction heat. In the earlier comparison with heating ramps, some simulated yolk gel onsets preceded the corrected experimental clock. A constant time multiplier cannot repair the measured temperature sensitivity. Separate protein network, lipoprotein destabilisation and collagen populations need independent measurements. A persistent dry matrix under extreme exposure remains a documented failure.

## Numerical evidence

[Study code](../research/mechanics/MechanicsStudy.java) checks the combined mass and thermal ledgers, cancels internal exchanges and checks total released lipid against receiver lipid. Maximum absolute residuals in the recorded study were 2.71 × 10⁻¹⁵ kg and 1.32 × 10⁻⁸ J or less. These are arithmetic consistency checks. They do not include the unmodelled work of deformation. [Station rows](../research/mechanics/results/stations.csv) use zero-based material station and lane indices. Mechanical and transfer fields repeat across lanes. [Full support coordinates](../research/mechanics/results/shape.csv) are a post-forecast export over 45 knots at every simulated second, including zero-time turns. [Inspection and persistence](Reproduction.md) covers the corresponding application observations.

A decisive next experiment would synchronise side imagery and a calibrated height scale, contact maps, lower and upper temperatures, water and lipid collection, orientation and modulus measurements on matched strips. Reserve entire specimens and all turns from one lot for evaluation. Establish width and irreversible set separately before refining torsion or implementing multi-piece contact networks. Until then no cooking time, safety status or microbiological outcome can be inferred.
