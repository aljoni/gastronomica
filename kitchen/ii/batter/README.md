# Batter · what fills the space?

**The initial overfill is traceable to two density conventions.** The error exists before heating. In a new open-column calculation, every cell starts with its constituent volume. The coupled transport and shape update preserves that constraint without injecting gas. A separate chamber experiment tests how retained vapour can produce either expansion or pressure. A realistic connection between the two still needs measurements.

[Phase I oven and retained discrepancy](../../Oven.md) · [Evidence and physical controls](../../pudding-evidence.md) · [Column](../../../engine/core/src/main/java/org/gastronomica/BatterColumn.java) · [Pocket](../../../engine/core/src/main/java/org/gastronomica/BatterPocket.java) · [Driver](BatterStudy.java) · [Independent checks](run.py)

## 1. Reconcile volume before inferring a gas inventory

The original study used a 40 g batch at 20 °C, held in a 64 mm footprint. The bulk Mixture combines the ingredients' specific volumes. The thermal conductivity and moisture models use an additive estimate of **condensed** volume. They give different answers even for single ingredients.

| Initial material | Catalogue, mL | Constituents, mL | Excess, mL |
|---|---:|---:|---:|
| 10 g flour | 6.89655 | 7.10493 | +0.20838 |
| 14 g egg | 13.59223 | 13.60173 | +0.00950 |
| 16 g milk | 15.53398 | 15.65831 | +0.12433 |
| Combined | 36.02277 | 36.36497 | +0.34221 |
| After mixing and rest | 36.02277 | 36.36475 | +0.34199 |

The final excess is 0.94936% of the catalogue volume. Hydrolysis during preparation changes the constituent estimate by −0.000224 mL. That change has the wrong sign and is far too small to explain the discrepancy. The legacy aeration update also uses 1,000 kg/m³ for water while the transport model uses 997. A correction at admission alone can leave later local overfill. Both results are retained.

For the new limit case, use C = Σ mᵢ/ρᵢ with densities of 997, 1,330, 925 and 1,550 kg/m³ for water, protein, fat and residual solids. These are the existing [moisture](../../../engine/core/src/main/java/org/gastronomica/MoistureLaw.java) and [conductivity](../../../engine/core/src/main/java/org/gastronomica/Transport.java) conventions. Re-evaluate C for every cell after each transport interval. No change to ingredient data, older checkpoints or released calculations. Choosing a consistent convention resolves this accounting defect. The true volume of a hydrated mixture, its thermal expansion and any entrained gas remain unmeasured.

With independent measurements of bulk, degassed and gas densities at the same temperature, composition and pressure, infer a two-phase void fraction (ρdegassed − ρbulk)/(ρdegassed − ρgas). The Core helper rejects inconsistent density order. Degassing must preserve mass and composition apart from the removed gas. Sample both after mixing and after resting, and record bubble size and location. A negative void fraction from catalogue data cannot furnish an initial air mass.

## 2. Open space, moisture and setting

[BatterColumn](../../../engine/core/src/main/java/org/gastronomica/BatterColumn.java) takes an independent projection of an unfrozen, nonfermenting bulk material onto a slab. All tests start at the **zero entrainment limit**, a mechanistic control. A fixed footprint, open pore space, negligible gas storage and negligible mechanical work follow the legacy porous control volume. The solver retains the material's protein, starch, temperature and moisture histories. Its spatial projection starts a new heat and mass ledger. Existing unsupported extensions and phases are excluded.

Each step advances the porous heat, reaction and water equations on the incoming geometry. Set d = C₁ − C₀ and let U be the previous open volume. For d < 0, U₁ = U − s d. For d ≥ 0 the incoming condensed material first displaces up to U of unconfined space, so U₁ = max(0, U − d). The cell thickness is (C₁ + U₁)/area. The projection moves faces without rescaling any mass. The following step sees the altered diffusion lengths, conductivity and void fraction. A vacated space may persist even though its gaseous content is free to escape. No gas is available to spend in a pressure law.

* **RELAXED** has s = 0. Drying shrinks the cell.
* **LOCKED** has s = 1. Drying opens space while holding the cell envelope. A wetting increment exceeding that space can still expand the cell.
* **HEAT_SET** uses the average of the previous and next peak heat-formed connectivity. The existing [network proxy](../../../engine/core/src/main/java/org/gastronomica/MaterialState.java) uses coagulated protein and gelatinised starch. It gives a sensitivity case between two physical limits. It cannot determine a shear modulus, relaxation time, wall failure stress or extension rate.

All admitted cell geometries are checked before thermal use and the next accepted output is tested against occupied volume. The transport solve still freezes the incoming mesh over a split step. Its intermediate flux evaluations use the existing bounded porosity law. Arithmetic-scale negative voids from face subtraction are tolerated only within 10⁻¹⁰ relative error. Larger incoming conflicts reject. The greatest sampled excess in the nine pairs was 5.56 × 10⁻¹⁵ or less. Local deformation here describes a control, not the shape of a hollow pudding.

### What does the door change?

We reuse the two verified [Phase I](../../Oven.md) tin, air, wall and vapour-pressure histories. Linearly interpolate their 1 s readings to each integration midpoint. Bottom contact is 100 W/(m² K), upper convection 12 W/(m² K), emissivity 0.90 and vapour-film speed 0.012 m/s. The intervention opens the door from 480 s until 500 s. Both arms have identical sampled histories through 480 s. Every altered slab receives the **same arm-specific forcing**. Heat, moisture, chemistry and geometry interact within the slab. The altered slab does not change the archived tin or oven. This separates geometry sensitivity from controller responses. Never combine the new food ledger with the old oven balance.

At 16 cells and 4 steps/s, differences are opened minus closed. The centre is interpolated at half the evolving depth. The deficit is a difference between heating histories, not a temperature drop within either sample.

| Response | Centre at closure, K | Greatest sampled deficit, K | Bake s | Closed end mass, g | Closed depth, mm | Change in end mass, g |
|---|---:|---:|---:|---:|---:|---:|
| Relaxed | −0.0965 | −0.6222 | 539 | 25.9516 | 6.9238 | +0.06676 |
| Heat-set proxy | −0.0740 | −0.5690 | 543 | 28.7054 | 10.8110 | +0.03014 |
| Held volume | −0.0718 | −0.5204 | 543 | 29.0893 | 11.3040 | +0.03055 |

At the time of opening, the mean support proxy in the reference case was already 0.935. By 1,200 s the closed column contained 4.694 g gelatinised starch and 2.891 g coagulated protein. Vented steam was 4.997 g of the 11.295 g evaporated water. The steam is part of the loss. Converting all of it to a retained cavity would spend that water twice.

For the same proxy at 4 Hz, peak deficits at 8, 16, 32 and 64 cells were 0.5964, 0.5690, 0.5597 and 0.5463 K. The last change exceeds the previous one. No asymptotic order or converged real-world value is claimed. At 16 cells the 1, 2, 4 and 8 Hz results were 0.5638, 0.5673, 0.5690 and 0.5699 K. This refines the integration of fixed interpolated inputs. It adds no information to the boundary recordings. Model choice moved the closed end mass by 3.14 g, far more than the door intervention.

## 3. Separate pressure and steam benchmark

[BatterPocket](../../../engine/core/src/main/java/org/gastronomica/BatterPocket.java) is a finite thermodynamic test chamber with pure liquid water behind a vapour connection, a fixed gas volume or a piston, and one temperature. The liquid reservoir stays at ambient pressure, with its own moving boundary. It does not fill part of the specified gas volume. Assume instantaneous phase equilibrium, no dissolved air, no hydrostatic head or capillary pressure and ideal gases. Use 1–95 °C to stay below atmospheric boiling. The small liquid-pressure correction to the saturation condition is neglected.

* At absolute temperature T, equilibrium vapour is the lesser of available total water and pₛₐₜ V/(461.5 T). The remainder is liquid. Dry air obeys pₐ V = 287.05 mₐ T. The [Core Buck correlation](../../../engine/core/src/main/java/org/gastronomica/Thermal.java) gives saturation pressure. At 80 °C the atmospheric piston is checked against the [NIST saturation tables](https://tsapps.nist.gov/publication/get_pdf.cfm?pub_id=906704#page=5), using 2.339 and 47.414 kPa at 20 and 80 °C.
* For a piston with x = V/V₀, P = P₀ + K(x−1), P₀ = 101,325 Pa. Solve the positive quadratic root, switching to a fixed vapour mass if water is exhausted. K = 0 is free atmospheric expansion. The illustrative spring has K = P₀ for a dimensionless stiffness of one. Neither value is a fitted property of batter. A rigid chamber holds V = V₀ and solves pressure.
* With c in °C, fluid storage is 4,180 mₗ c + 1,006 mₐ c + mᵥ (2,500,900 + 1,735 c) − PV in joules. The gas terms convert enthalpy to internal energy. Add P₀(V−V₀) and ½ K V₀(x−1)² for atmospheric work and elastic storage. Backward Euler solves the scalar energy balance with heat input G Δt (cᵣ − c₁), by bisection within the temperatures of the chamber and the reservoir. Net vapour decrease returns latent energy.
* A separate isothermal vent test opens a rigid, saturated overpressured chamber to ambient. Reseal once pressures equalise. For perfectly mixed outflow and continuous saturation, dry air falls from a to b = (P₀ − pₛₐₜ)V/(287.05 T). Constant vapour inventory v requires v ln(a/b) kg replacement vapour. This follows by integrating the instantaneous exhaust mass ratio v/mₐ. Reject inadequate liquid, pressure reversal or nonrigid conditions. Include both outgoing enthalpies and the external heat needed to maintain the prescribed temperature. This ideal protocol does not determine when a real bubble bursts.

Each chamber starts with 1 mL gas at 20 °C, ambient total pressure. Initial vapour is part of the specified water charge. A 0.015 W/K boundary couples to 80 °C for 180 s, then to 20 °C for 180 s. These are test inputs, chosen to separate limiting responses. At 4 Hz just before any vent, dry gas reached 1.205 mL, a 0.1 mg water charge exhausted its liquid and reached 1.338 mL, and a wet piston with 100 mg total water reached 2.192 mL. The same wet charge against the spring gave 1.342 mL at 135.96 kPa absolute. A fixed chamber reached 166.37 kPa. The wet piston and dry piston have different heat capacities. At the heating endpoint the wet piston was still at 79.763 °C.

The metered vent released 0.6419 mg dry air and 0.2284 mg water. The subsequent sealed rigid cool-down reached 47.34 kPa absolute. This extreme pressure deficit is a useful **failure of the rigid sealed analogy** for a compliant, permeable product. The chamber can neither admit room air during cooling nor buckle. Comparing the wet piston at 24 s under 1, 2 and 4 Hz integration gives 53.767, 53.950 and 54.042 °C. The small dry chamber changes much faster. Its first second at the same rates gives 75.52, 78.84 and 79.79 °C. Even a closed energy budget can conceal unresolved fast transients.

## 4. Which measurements would warrant coupling?

[Migliori et al.](https://doi.org/10.1111/j.1745-4530.2009.00410.x) used a different flour and salted egg blend with milk powder. Their [Tables 4, 6 and 7 and ramp test](https://www.academia.edu/16697048/Rheological_Study_of_Batter_Dough_for_Yorkshire_Pudding_Production) distinguish flow from network strengthening. For their standard mixture the power-law fit η = k γ̇ⁿ⁻¹ gives 2.32 Pa s at 10 °C and 1.24 Pa s at 50 °C at 1 s⁻¹. The small-amplitude response stiffens strongly above about 55 °C. These flow data stop below that transition. A 10 °C surface tension of 45.9 mN/m would give a Laplace overpressure of about 918 Pa for a spherical 0.10 mm radius, versus 92 Pa for 1 mm. The two radii illustrate sensitivity. No hot surface tension, initial radius distribution or expansion viscosity follows from these data.

[Experiments with model cake bubbles](https://www.cerealsgrains.org/publications/cc/backissues/1980/Documents/chem57_352.pdf#page=3) challenge freely expanding, saturated gas as a quantitative description. [Chiffon-cake research](https://www.sciencedirect.com/science/article/abs/pii/S0260877424004278) separates pore opening, mobility, heat and vapour transport. [Cupcake modelling](https://www.sciencedirect.com/science/article/abs/pii/S0009250923003585) illustrates the need to compare temperature, mass and rise jointly. Different formulations, leavening and geometries preclude direct parameter transfer.

Measure bulk and degassed densities on one batch, after rest and immediately before pouring. Resolve rim and centre geometry separately. Measure gas escape alongside local thermal history, pressure, viscoelastic creep and tear onset across the actual setting interval. [Combined pressure, volume and rheology measurements](https://link.springer.com/article/10.1007/s11947-015-1669-7) illustrate sensor-displacement effects. Reserve separate batches and intervention times for comparison. Admission of dry air during cooling, nucleation, capillarity, vent permeability, elasticity, strain-rate dependence and irreversible rupture all need constitutive evidence. The two computations here are independent. There is no assigned rise, collapse or prescribed gas-trapping percentage.

## Reproduction

From the research checkout root with Java 21 and Python 3.9+, run the following with a fresh destination and the verified Phase I Results folder. These POSIX commands build only the experiment and referenced Core classes.

~~~sh
workdir=$(mktemp -d)
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$workdir" \
  -sourcepath engine/core/src/main/java kitchen/ii/batter/BatterStudy.java
python3 -B kitchen/ii/batter/run.py "$workdir/results" \
  "$workdir:engine/core/src/main/resources" /path/to/Phase-I/Results
~~~

Four original inputs are pinned by SHA-256. The driver recreates the preparation and checks the incoming observation. Open Batter.html locally. The viewer distinguishes the two sides of the pressure release. Review volume.csv, columns.csv, fields.csv, doors.csv, chambers.csv and audit.txt. Columns are sampled every 5 s and every second from 480 through 600 s. Fields are recorded every 60 s and at closure. Chamber output is every second with two observations at the discharge. The independent Python checks reassemble heat and species totals, material geometry, gas state, piston work and phase inventories. In these controls the largest computed errors were below 4.1 × 10⁻¹⁵ kg and 6.6 × 10⁻⁹ J for the column, and below 5.6 × 10⁻²¹ kg and 2.2 × 10⁻¹⁴ J for independently reconstructed chamber balances. The ten focused [column](../../../engine/core/src/test/java/org/gastronomica/BatterColumnTest.java) and [pocket](../../../engine/core/src/test/java/org/gastronomica/BatterPocketTest.java) tests also include a dry analytical solution, condensation, exhaustion and failure before mutation. No continuation from a saved full-kitchen checkpoint is implied for these stand-alone controls.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental research only. No assessment of food safety or suitability for consumption.
