# Lipids VI · Transport, pressure and material coordinates

**A small nonzero computed arrival can be numerical mixing.** A second interpretation of the same face fluxes places the source out of reach of its destination under an explicit zero-dispersion assumption. Separately, a compliant specimen heated to a matched central reading retained different internal histories. These are testable model results. No test establishes validated beef roasting, reliable food safety or an individual molecular path.

[Methods and inputs](Mechanics.md) · [Tracer tests](tracer/README.md) · [Pressure experiment](pressure/README.md) · [Evidence and validation design](pressure/Evidence.md) · [Phase ledger](phase/README.md) · [Surface study](Surface.md) · [Notebook](Notebook.md) · [135 reconstruction hashes](reference.sha256)

## Material and apparatus

The 120 × 80 × 80 mm reference specimen starts at 55 °C with 691.2 g total mass and the lipid already liquid. A hypothetical thermal history drives change in relaxed storage and a separate free-strain input. The mechanical solver computes one allowed horizontal deformation against pressure and support. Reference height remains fixed. The 3D heat and two-liquid network updates its metric and stocks. A finite plate and connected wells receive heat or liquid. The air step reaches 90 °C immediately, the ramp after 75 min. At 150 min the model changes support and enters a warm hold without further basal drainage. No evaporation or cold phase change is embedded in this experiment.

### First reading at or above 70 °C

All runs use a 0.5 s step in this table. The probe follows the same initial 20 mm central **material** cube in every run. Values are cumulative collection in the two cups. In-transit liquid is excluded. The model records accepted steps without interpolating a crossing.

| Cells | Step / ramp, s | Step / ramp water, g | Step / ramp lipid, g |
|---:|---:|---:|---:|
| 768 | 4433 / 6808.5 | 3.67446 / 3.50188 | 0.28477 / 0.25985 |
| 6144 | 4385.5 / 6765 | 3.73044 / 3.55496 | 0.33927 / 0.30931 |
| 20736 | 4374 / 6754.5 | 3.72357 / 3.54833 | 0.35049 / 0.31966 |

At the finest grid the central temperatures were 70.00028 and 70.00095 °C. The earlier [fixed comparison](../lipids-v/README.md) gave 3.41932 / 3.25340 g and 0.30496 / 0.27640 g. The direction survived the permitted change of shape. The two programmes have different exposure and duration. The result cannot identify heating rate alone. The increasing resolution materially changes the predicted amount of lipid. There is no certified continuum estimate.

### At equal elapsed time

In the three-hour, 768-cell reference (4 s), projected area fell from 96 to 94.8503 cm². Fixed and moving cases delivered 2.4801 and 2.9143 g lipid respectively. The extra support spring reduced the latter to 2.5981 g. Holding the heat metric at its original values alone gave 2.9158 g. Holding the flow metric alone gave 2.9262 g. These two controls keep the imposed storage and force feedback. The two metric effects need not add. The small footprint correction alone cannot account for the change. Reducing the assumed contact coefficient instead gave 2.4334 g with motion. A top and bottom enriched layer gave 0.8256 and 13.9839 g. This is sensitivity to the path relative to the basal outlets, without gravity. The fixed step, ramp, top and bottom cases matched all 41 original terminal fields after mapping the net work column.

At 20,736 cells and 0.5 s, the moving step case delivered 15.57737 g water and 2.95635 g lipid at 10800 s. Its area was 94.8563 cm². The ramp gave 9.38545 and 1.62820 g and 95.1135 cm². Reducing dt from 1 to 0.5 s at 6144 cells changed moving step lipid by roughly 0.00048 g, much smaller than the change between the last two spatial grids. Unequal resolution errors in global and local observables are expected.

### Interpretation

* In the inherited V fixed grid, even a bounded slope correction left spurious early arrival relative to the specified continuous reconstruction. The [tracer report](tracer/README.md) states the exact assumptions and counterexamples. Numerical precision cannot establish which subcell model applies to food.
* For an apparatus with two linear stores, volume-only observations at a single setting leave two degrees of parameter ambiguity. Even the downstream gauge leaves one. An independently calibrated series element gives a second informative experiment. A change of unknown loading can masquerade as a change in storage. The [evidence register](pressure/Evidence.md) distinguishes pressure measurement, model identifiability and calibration.
* The isolated film test can increase internal water and total evaporation together. Neither phenomenon was added to the bulk 3D experiment. A bulk lipid enthalpy and a phase fraction cannot uniquely assign energy to selectively extracted oil. The 35 °C dairy boundary and the historical refusal at about 83 ms are unchanged. No cold-to-hot claim is supported.

## Explore and branch

[Open the VI study offline](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-VI.zip) · [Branch Lab source kit](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Branch-Lab-Source.zip) · [SHA-256](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/SHA256SUMS)

[Inspect the six histories and calculate an intervention](desk/Workspace.md) · [All research inspectors](../Inspectors.md)

The HTML viewer uses the recorded grid. The optional local Branch Lab restores a Moving checkpoint and changes the West outlet conductance. A 100% control must reproduce the parent. At 90 minutes choose 10%, calculate, then step forward to 95 minutes. The predicted West well pressure rises from 132.376 Pa in the control to 177.050 Pa in the alternative. A higher well pressure can accompany **less** material in the cup. Compare those two readings before inferring how much moved through the material. Imported histories stay labelled unverified.

## Run and inspect

Use a POSIX shell, Java 21 with javac, Python 3.9+ standard library and shasum. Run at the repository root with fresh absolute paths. Keep room for the checkout, class directories, 37 checkpoint generations and raw recordings. The full recipe creates a new directory and refuses reuse.

~~~sh
sh research/lipids-vi/reproduce.sh /absolute/new-study
~~~

The shorter verify.sh runs the moving grid, phase, pressure, exposure and branch tests. The full command adds the binary ledger audit, tracer matrix, independent crossing audit and verification of the final manifest. Machine timings and ordinary operational logs are excluded. The expected volume refusal and its partial record are included. The study can run headlessly. No application installation is required. The optional GASTRONOMICA_GUARD variable points to a preconfigured local volume supervisor. Leave it unset on other machines. Run only on adequate storage. The guard checks capacity around the major matrix and tracer jobs. It does not make arbitrary external jobs restartable.

The binary and data hashes refer to the original Apple Silicon run using Homebrew OpenJDK 21.0.13.1 and Python 3.9.6. The class digest deliberately detects a different build. Compiler, compression library and runtime differences can affect raw bytes and floating-point roundoff. Do not silently ignore a failed comparison. Retain logs and compare quantities and input versions individually.

The experiment itself can be recalculated without a browser. For example use the new study's Classes directory as the classpath.

~~~sh
java -cp /absolute/new-study/Classes SeriesVI moving 1 4 /absolute/new-history.csv
java -cp /absolute/new-study/Classes ForkVI fork /absolute/new-study/Parent/5400 5400 10 10800 /absolute/new-terminal
~~~

The second command writes the post-fork frame array to stdout and saves a new state. Choose new destinations. Only complete paired generations are valid. Main/view.json contains the six recorded histories. The complete field validation runs independently of presentation. No scripts change a Studio project.

## Verification and next experiment

The study checked 37 completed cases, 222 spatial samples, 160 surface configurations, 48 instrument designs, analytical pulse and channel controls, 37 cold restart generations and 13 phase refusals. Largest sampled errors across the 3D matrix were below 2.08×10⁻¹³ kg for mass, 4.19×10⁻¹⁵ kg for pooled tags, 1.00×10⁻⁷ J thermal and 6.12×10⁻¹⁴ J mechanical. Independent bisection matched the displayed moving determinants within 5.56×10⁻¹⁶. Independent binary reconstruction includes the well temperatures omitted from the displayed cells. These are numerical checks.

The next discriminating experiment is a compliant coupon with a known marked pulse, a calibrated absolute outlet resistance and independent pressure, displacement, composition and hold-up readings. Compare actual breakthrough against both the mixed-cell and continuum alternatives before interpreting weak paths. Use held-out pulses and support conditions before transferring results to a heated specimen.
