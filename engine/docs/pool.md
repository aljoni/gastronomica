# Where expelled liquid goes · Core 0.6

The optional receiver collects a slab’s downward liquid water discharge and an estimated outflow of molten tissue lipid. It can receive discharge from many columns and return heat to each of them. Water can boil away. A cold fat-rich charge can share the plate. An optional finite plate responds to the measured heat taken by the food and both films.

**Principal failure.** In a flat 4 mm reconstruction of a published pan-frying protocol, the estimate of fat leaving the sample was **7.56% of raw food mass**. The model lost less than a quarter of the reported lipid fraction. The moisture-loss figures were closer. Thickness, processing history and actual contact are uncertain. The material loss and energy balances are far better determined than the constitutive law. The model supplies no safety assessment.

## Usage and boundaries

```java
var ingredients = Ingredients.builtIn();
var mixture = new Mixture().add(ingredients.get("beef"), .032, 8);
var slab = PorousFood.uniform(mixture, Geometry.slab(.006, .005, 40),
        Transport.defaults(), MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
var pool = PanPool.empty(170).finite(700, 500, 2.5);
var dry = Boundary.contact(170, 310);
var up = Boundary.air(25, 10, .9, .008, 1200);
var patches = java.util.List.of(new PanPool.Patch(slab, dry, up, 0, PanPool.DEFAULT_DRAIN_RATE));
pool = pool.advance(60, 22, true, false, patches);
pool = pool.add(CookingMedium.butter(.015, 4));
pool = pool.advance(60, 22, true, false, patches);
pool = pool.advance(120, 22, true, true, patches); // now original face B is down
var stored = pool.save();
var foodStored = slab.save();
```

`PanPool` is immutable. `advance` works on private copies and adopts each successful slab state in the supplied `PorousFood` objects. Always keep its return value. A failed call changes none of the columns. Each mutable food object must appear once, be owned by one worker and have no simultaneous reader during adoption. Pass a list in stable order to reproduce floating-point sums. The application controls the schedule, gap, patch identity and orientation. A shared turn flag applies to every patch. An empty patch list heats just the plate and any existing media.

* A `Patch` supplies slab, current lower and upper boundaries in the lab frame, normal gap in m and reference release rate in s⁻¹. The caller computes the dry contact coefficient including any air-gap resistance. On the pan, the plate temperature overrides the supplied lower boundary temperature. A lower vapour film is allowed, with its transfer coefficient scaled by the dry fraction. The caller must fold gap radiation into the dry coefficient. A separate flux or radiative source would prevent unique attribution to the plate. The top boundary is unrestricted. Use `pool.contact(dry, gapM, totalFootprintM2)` to reconstruct the instantaneous boundary for a probe.
* Only the original face facing the pan sends its water drip to the receiver. Other water drip and tissue vapour exit the system. The lipid path leads to the lower side. Off-pan, supply both resting boundaries. Both water outlets then export to the environment and lipid collection stops. The plate and pooled media continue their own exchange. Falling liquid is taken to cross a gap instantly. No trajectory, evaporation in flight or splash is represented.
* `PanPool.empty(170)` alone holds a prescribed temperature. `finite` takes J/K, W and W/K, selected before advancing. `setpoint` changes the power controller's goal. In prescribed mode the surface temperature changes immediately. Read `targetC()` and `panC()` separately. Plate and setpoint bounds are 0–280 °C. Ambient range is 0–100 °C.
* Optional `add` accepts one fresh `CookingMedium` for a 0.040 m² pan, including the existing butter preset. The added charge and expelled fluid have distinct ledgers and temperatures. They compete for the same contact fraction, without compositional mixing or exchange directly between the two liquids. Existing simulations using `CookingMedium` alone remain unchanged. Never also apply their historical water capture to these same patches.
* `PorousFood.advance` alone retains the previous treatment. The four fidelity comparisons can therefore isolate deformation and thermal contact before adding collection. An explicit release rate of zero keeps all tissue lipid inside while allowing water capture.

## Tissue model

### Lipid state and loss

The legacy melt relation `clamp(0.5 + (T − Tm)/12, 0, 1)` is the liquid fraction of retained lipid. It has no power to remove mass on its own. [Measurements of pork, beef and lamb adipose tissue](https://doi.org/10.1039/D2FO00581F) demonstrate that a protein matrix surrounds lipid inclusions and that the melting profiles vary. [Olsson and Tornberg](https://digitalcommons.usu.edu/foodmicrostructure/vol10/iss4/7/) found material arrangement important in frying. [Tornberg’s review](https://www.sciencedirect.com/science/article/pii/S0309174013001769) distinguishes pressure-driven exudation and evaporative loss. These findings support separate inventories. They do not identify the rate law below.

For a slab of current thickness L, z is the distance from the current cell centre to the **downward** outlet. Reference coordinates remain fixed across turning. Use the characteristic mobility D* = r₀ × (0.002 m)². Under constant effective diffusivity D the 1D first-arrival time solves D τ″ = −1 with an absorbing outlet τ(0) = 0 and a reflecting reverse face τ′(L) = 0. Integration gives τ(z) = z(L − z/2)/D. The derivation is exact for that mathematical problem. The approximations are the choice of D, a single exponential with that mean, and independent direct paths rather than resolved transport across intervening cells.

```text
D                = D* × fraction of protein denatured
available kg     = molten lipid kg × (1 − dispersed fraction)
removed kg       = min(free kg, available kg × [1 − exp(−Δt D / (z (L − z/2)))])
sensible out J   = removed kg × 2010 J/(kg K) × cell temperature °C
free kg          = max(0, min(lipid kg, lipid kg + protein kg − emulsifier kg))
```

This operation uses the updated temperature and the previous transformation state before the local reactions. The remaining dispersed mass is retained where compatible with the water capacity. Tissue surface drainage depends on outlet distance, distribution and orientation. It does not resolve a transit time distribution, internal barriers, rupture, pressure or shear. There is no contribution from protein-free oil, a fully closed outlet or an untransformed host. The transferable fraction of lipid is likely much more complicated than this proxy. The old bulk skim ledger records the released mass inside each cell. The slab records a separate cumulative lipid transfer, including enthalpy. The atmospheric pressure constraint is rechecked after removal. A loss reduces local mass and capacity and can alter void space, conductivity, activity and subsequent heating. The current collapse law only responds to water volume. It leaves extra void space when fat exits.

### Parameter scale and applicability

[Oroszvári et al.](https://doi.org/10.1016/j.jfoodeng.2005.02.024) reported fat permeabilities of 8.4 × 10⁻¹⁷ to 5.1 × 10⁻¹⁵ m² for specific cooked burgers in centrifugation tests at 50–80 °C. The air-cell experiments measured **water** permeability. These substrates differ from intact tissue and a centrifuge applies a different driving force. Choose 10⁻¹⁵ m² inside the reported interval for an order-of-magnitude test. [Published lard measurements](https://doi.org/10.1155/2012/912581) give 40.87 and 8.46 mm²/s at 40 and 100 °C, respectively. With an assumed density around 900 kg/m³ these correspond roughly to 0.037 and 0.008 Pa s. A hot-liquid viscosity of 0.010 Pa s is an illustrative transfer assumption.

Multiplying permeability by a **hypothetical** 10 kPa pressure scale and dividing by viscosity gives D* = 10⁻⁹ m²/s. That pressure is the scale obtained with the inherited 50 kPa modulus and an assumed 0.2 fractional excess. It is not a solution of the stress field. The [heat and mass transfer literature](https://backend.orbit.dtu.dk/ws/files/219712522/Felix_Rabeler_Afhandling.pdf#page=30) motivates pressure proportional to water-capacity excess, primarily for water. Applying this dimensional scale to fat and using denaturation for accessibility remain hypotheses. The code default r₀ is **0.00025 s⁻¹**. Input validation permits 0–1 s⁻¹ for sensitivity studies. This is an engineering bound. No range has been calibrated for lipid drainage during frying. Temperatures outside the measured permeability interval entail further extrapolation.

## Receiver, contact and plate

All heat balances use 0 °C liquid water and condensed lipid as reference. The pool keeps water W and fat F in kg. The mean sensible energy is (4180 W + 2010 F) T in J. Water and lipid enter at their donor sensible enthalpy. Excess enthalpy flashes water at 100 °C with 2.2564 MJ/kg latent heat. Lipid fusion energy remains excluded from tissue and its collected outflow to match the underlying food model. The optional separate charge accounts for its own fusion energy as described in [Cooking medium](medium.md). Re-solidification and crystallisation of **expelled** lipid are unresolved. A reading of zero temperature in an empty receiver is a sentinel. Its enthalpy and area are zero.

The exudate's nominal footprint and access to a supported face are

```text
V = W / 1000 + F / 925                     m³
A = min(0.040 m², V / 0.0005 m)            m²
d = V / A                                  m when A > 0
f = (A / 0.040 m²) × max(0, 1 − gap/d)    zero for an empty film
```

The 0.5 mm depth is a scenario choice. Uniform statistical overlap and linear loss of coverage across an unresolved gap are hypotheses. They guarantee nonnegative fractions, vanishing contact at large gap and no growth of the supported area from adding patches. At most 0.040 m² of aggregate food footprint is supported. A separately added charge keeps the former preferential overlap rule, limited by its own gap factor and the fraction left after exudate. The dry share completes the partition to one. The two film inventories are independent effective nodes. Their separate plate heat exchange areas can overlap in projection. Treat large overlapping pools with caution, particularly if inferring local flux.

The dry and both wet paths meet at one material surface. Each active wet path uses effective h = 250 / (1 + 250 d / (2 × 0.17)) W/(m² K). The assumed film contact scale matches the charge's nominal pan coupling. The conductivity in W/(m K) is an oil scale, transferred even when the film is water-rich. The [oil-contact comparison](https://doi.org/10.1016/j.jfoodeng.2019.109868) warns that liquid can also improve real contact by filling gaps. No universal sign is established. Prescribing a dry h of zero disables all thermal contact paths. Otherwise apply the sum H of fraction-weighted conductances Hᵢ and their weighted drive temperature T*. The finite-volume boundary accounts for half-cell resistance once. The actual signed heat Q is apportioned exactly under that split,

```text
Qᵢ = (Hᵢ/H) Q + Hᵢ (Tᵢ − T*) ∫ Aface dt .
```

The receiver heats from the plate at 250 W/(m² K) and exchanges sensible heat with air on the uncovered part at 10 W/(m² K). Backward Euler uses the same endpoint temperature in the energy solve and both flux records. Exposed water has unit activity, a 0.005 kg/(m² s) rate per atmosphere deficit and 50% ambient relative humidity, reusing the simple bulk evaporation model. Film humidity is independent of the tissue boundary. No insulating oil skin, solute, spatter or reabsorption is included. The food receives the resulting split contact conditions. Signed heat and the newly released mass and enthalpy are then settled, including any flash. The last reported receiver vapour rate is an average over the public call.

With a finite plate of heat capacity C, loss coefficient U, bound P and interval Δt, Qload is the actual direct plate-to-food heat plus **plate** heat to the two film inventories. It excludes film-to-food heat, which has already been debited from those inventories. The energy-limited thermostat and plate update are

```text
driveJ = clamp(C (target − old) + Qload + U Δt (target − room), 0, P Δt)
new    = old + [driveJ − Qload − U Δt (old − room)] / (C + U Δt).
```

This ideal controller has neither lag nor active refrigeration. It uses the completed substep load. The contact drive is frozen at the old plate temperature. Exchange steps are at most 1 s, subject to the smallest column step and a plate coupling stiffness limit. C is an effective lumped input. The 700 J/K scenario is roughly 1.5 kg at the [illustrative cast-iron value](https://help.cookingforengineers.com/article/120/Common-Materials-of-Cookware) 460 J/(kg K). Power and losses are assumed. There is no resolved local response, burner efficiency, spatial diffusion or edge gradient within the cookware.

## Reconciliation and persistence

* Slab `Balance.dripKg` and `dripJ` remain water-only. `lipidKg` and `lipidJ` refer to distinct outflow. Both are deducted exactly once by the updated residuals. The cell's nested skimmed mass is the same lipid. Avoid adding it again.
* For the exudate alone check `dripKg − evaporatedKg − waterKg` and `dripJ + lipidJ + panJ + airJ − toFoodJ − vaporJ − enthalpyJ`. All captured lipid remains in the receiver. Its mass equals the sum of participating slab lipid losses during their attachment. Positive `toFoodJ` enters the food. Positive `airJ` enters the receiver.
* For the plate check `suppliedJ − lossJ − directJ − panJ − charge.panJ − C (panC − initialC)`. The prescribed mode records the ideal signed reservoir input with C and loss both zero. `medium()` can be null. When present it accounts for its own initial mass and energy, sensible and latent heat, solids, signed transfer to food and outgoing vapour. Include these when summing the whole domain.
* Internal transfers cancel. Count uncaptured drip, vaporisation and gas leaving tissue, plus receiver and charge vapour, as external outflow. Include condensation, exposed-face heat, heater input, plate losses and both air-film energies. Retain the cell conversion heat ledger. `LiquidStudy.java` checks all these balances for its non-fermenting treatments, where gas production is absent.
* `GPOL` version 1 stores 22 binary64 values and an optional `GMED` frame with length and CRC. `GMST` version 3 adds cumulative lipid kg and J after the two face drainage energy fields. The previous versions remain readable and version 2 still writes when the cumulative lipid loss is zero. The version 1 export refuses histories with lipid loss. Checkpoint patch configuration, orientation and all participating columns at the same tick. `StripAssembly` does this for its covered layout.

## Numerical checks and controlled runs

Run from the Core project root on Java 21 after building the library.

```sh
./gradlew :core:test --tests '*PanPoolTest' :core:jar
jar=../labs/macos/lib/gastronomica-0.6.0.jar
mkdir -p core/build/pool
javac -cp "$jar" -d core/build/pool tools/pooling/*.java
java -cp "$jar:core/build/pool" LiquidStudy > core/build/pool/results.csv
java -cp "$jar:core/build/pool" Showell > core/build/pool/showell.csv
java -cp "$jar:core/build/pool" Forecast > core/build/pool/forecasts.csv
shasum -a 256 -c tools/pooling/freeze.sha256
```

[Tests](../core/src/test/java/org/gastronomica/PanPoolTest.java) exercise the closed two-capacity analytical limit, power bounds, melting without release, donor flux at matched depth after inversion, two food columns plus both films, off-pan decoupling, restart, corrupted frames, failed transactions and 7200 simulated seconds of seeded boundary changes.

[LiquidStudy](../tools/pooling/LiquidStudy.java) uses the historical two flat lanes, 4 mm at 8 °C, 170 °C contact, 310 W/(m² K), turns at 120, 240 and 360 s, 480 s endpoint. All use the earlier partial-collapse model. Holding the layout flat isolates the liquids and plate mechanisms. The moving mechanical strip has its own treatments. These are calculations, with no fitted physical endpoints.

| Case | Food g | Rendered lipid g | Water captured g |
|---|---:|---:|---:|
| Open boundary, 40 cells | 24.415 | 0 | 0 |
| Capture water alone | 24.426 | 0 | 0.420 |
| Both liquids, 40 cells, 1 s | 22.458 | 2.085 | 0.435 |
| Drain rate ×0.1 | 24.183 | 0.250 | 0.421 |
| Drain rate ×5 | 18.122 | 6.729 | 0.490 |
| 16 cells | 22.618 | 1.925 | 0.421 |
| 96 cells | 22.415 | 2.125 | 0.444 |
| 40 cells, 0.25 s | 22.449 | 2.086 | 0.452 |
| Finite plate, 700 J/K, 500 W, 2.5 W/K | 22.492 | 2.084 | 0.452 |
| Same, plus 15 g charge at 4 °C after 60 s | 26.069 | 2.049 | 1.136 |

In the [1,089 recorded rows](../tools/pooling/results.csv), combined residual magnitudes were at most 8.57 × 10⁻¹⁷ kg and 5.94 × 10⁻¹⁰ J. Small residuals do not validate the assumed transport. Water captured remains sensitive to interval length. The release rate dominates the variation in lipid loss. Minimum recorded plate temperatures were 167.23 °C for the finite case and 159.93 °C with the cold addition. Both recovered to 170 °C. A sufficiently powerful controller could hide that response by supplying all the required heat.

## Experimental evidence and limits

A [prospective plan](../tools/pooling/plan.md) and [972 predictions](../tools/pooling/forecasts.csv) were recorded for the 175 °C, 210 s per side frying procedure in Olsson and Tornberg. The initial literature search had shown the method and the qualitative difference from a centrifugation test. The [publisher's abstract](https://digitalcommons.usu.edu/foodmicrostructure/vol10/iss4/7/) was available but the article download returned HTTP 403 and the accessible preview omitted numerical results. The prespecified numerical score therefore remains **unavailable**. The published qualitative difference between intact adipose tissue and free added fat exposes a limitation of the homogeneous projection. Equal projected compositions there receive identical kinetics. The [digest file](../tools/pooling/freeze.sha256) identifies inputs, source and predictions, without external preregistration.

For exploratory context use the [USDA Showell, Howe and Buege poster](https://toolbox.foodcomp.info/References/RecipeCalculation/Showell%20et%20al%20%20-%20%20Cooking%20Yields%20and%20nutrient%20retention%20factors%20of%20bacon.pdf). This source previously informed the Lab composition. The treatment was checked against the original poster image. Pan fry at 177 °C for 180, 240 and 240 s with turns between intervals, then cool for one hour. The original comparison used the poster’s loss table without imposing exact closure. Obtain the measured values from the cited source. The following table lists model runs only.

[Showell.java](../tools/pooling/Showell.java) starts the same nominal paired material at 8 °C with 44.13% lipid by mass. It prescribes the reported pan temperature, assumes 310 W/(m² K), partial collapse without bending and two air boundaries at 22 °C during cooling. Native contact pressure, thickness, disposition of drippings, cooling arrangement and replicate variation are uncertain. The entire comparison uses previously inspected development information. No fitting was performed.

| Treatment | Yield, % of raw | Water loss, % of raw | Lipid loss, % of raw |
|---|---:|---:|---:|
| 4 mm, no lipid outlet | 62.21 | 37.79 | 0 |
| 2 mm, lipid outlet | 41.79 | 37.68 | 20.53 |
| 4 mm, lipid outlet | 54.91 | 37.52 | 7.56 |
| 6 mm, lipid outlet | 66.27 | 30.00 | 3.73 |

The model releases too little fat even at 2 mm. At that thickness almost all water initially leaves by the end of frying, then the exposed slab takes water back up from air during the simulated hour. The [full rows](../tools/pooling/showell.csv) keep both endpoints. A matched study would measure the initial size distribution, composition and membrane damage, collect the water and lipid components separately, observe both faces and record contact and pan temperature throughout. A pressure-based model should then estimate local lipid accessibility, transport connectivity and water-lipid competition. Deformation work, drip while resting, dissolved salt or proteins, oxidative losses and lipid migration across explicitly resolved interfaces are deferred.
