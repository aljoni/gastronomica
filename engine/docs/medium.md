# Fat-rich cooking media · Core 0.5

`CookingMedium` represents an added fat-rich charge in thermal contact with a prescribed pan, exposed air and an optional food footprint. It keeps separate accounts for fat, non-fat solids and water. The medium has a **single bulk temperature**. A block and spreading film share this temperature. The model does not resolve local milk-solid temperatures, flow, pan heat capacity, oxygen uptake or smoke chemistry. It cannot assess food safety.

## API and coupling

```java
var bath = CookingMedium.butter(.010, 4);      // kg, °C
bath = bath.advance(1, 200, 23, 0);           // s, pan °C, air °C, food area m²
double fraction = bath.coverage(.010);         // contact opportunity on a 100 cm² food
var loaded = CookingMedium.restore(bath.save());
```

Objects are immutable. Retain the returned state. For another fat-rich material, pass a `CookingMedium.Charge.from(ingredient, kg, temperatureC, onsetC, clearC, fusionJPerKg, panAreaM2, depthM, panH)` to `CookingMedium.start`. The ingredient supplies mass fractions, initial density, nominal pH and specific heat. Only protein and lactose enter the reduced solids chemistry. Other non-fat solids remain inert with their initial heat capacity. For a fully liquid oil in the operating range, use a melt interval entirely below 0 °C. This API is for a single charge and subsequent water inflows. It does not merge multiple added fats.

For a coupled interval, use these steps.

1. Set `provisional = bath.advance(dt, panC, airC, foodAreaM2)`. Use zero area when the food is off the pan. This integrates heat and water exchange with the environment. It makes no debit for the food yet.
2. Use the provisional temperature, film depth and coverage in a contact law. Advance the food over the same interval. Determine the **actual integrated heat from the film** in J. Count any remaining direct pan-to-food transfer separately. Only drainage reaching the medium contributes to this coupling.
3. Call `provisional.exchange(foodJ, incomingKg, incomingJ)` with signed film-to-food heat, liquid water mass and sensible enthalpy referenced to liquid water at 0 °C. The new state handles any flash evaporation. It advances no additional time. Positive foodJ cools the film. Negative foodJ heats it. Use increments of the food ledger, never cumulative totals.
4. If the requested debit exceeds `availableJ()` or a credit exceeds `maxEnthalpyJ() − enthalpyJ()`, retry both advances from the originals at smaller dt. The latter limit includes the energy of escaping steam. Inputs outside these limits fail rather than silently changing the food transfer. Limit explicit contact conductance × dt relative to `capacityJPerK()`. Split contact remains timestep dependent.

`panJ` and `airJ` are signed inward. Ledger residuals since addition are

```text
residualKg = initialKg + dripKg − evaporatedKg − massKg
residualJ  = initialJ + panJ + airJ + dripJ − toFoodJ − vaporJ − enthalpyJ
```

For a joint balance, food and medium exchange terms cancel, including captured drip. The pan is a prescribed thermal reservoir. Its heat supply must include both direct food heat and `panJ`. GMED version 1 stores the complete charge and dynamic state as 31 big-endian doubles in record order after the magic and version integers, followed by CRC32, 260 bytes total. Restore checks the length, version, checksum, validated ranges and balances. Checkpoints have no dependency on the current ingredient catalogue. Keep the food's matching frame and boundary history separately.

## Phase and energy model

The butter preset uses the [catalogue](ingredients.md) fractions by mass of 0.811 fat, 0.179 water, 0.009 protein and 0.001 lactose, density 920 kg/m³. It describes one illustrative formulation. The independently configurable lipid melt law in this module leaves the legacy bulk fat-state estimate unchanged.

For lipid mass F, water W, dry capacity C in J/K, heat of fusion L in J/kg fat and liquid fraction φ, compute stored energy relative to the material's state at 0 °C,

```text
φ(T) = clip((T − onset) / (clear − onset), 0, 1)
H(T,W) = (C + 4180 W) T + F L [φ(T) − φ(0)]
```

T is in °C. Between melt endpoints, capacity increases by F L / (clear − onset). The inversion is piecewise linear. It permits re-crystallisation with no hysteresis. A specimen can start with substantial liquid lipid trapped in its crystal network.

- [Milk-fat calorimetry, Table 1](https://doi.org/10.1007/s10973-013-3087-2) gives end temperatures around 36 °C at 2–20 K/min and integrated melt enthalpies around 68–77 J/g. The scenario uses 36 °C and 75 kJ/kg. The full latent enthalpy is distributed linearly over the assumed melt interval. Only the increment above the initial liquid fraction is charged. Crystal polymorphism and the multiple calorimetry peaks are unresolved.
- The [control butter oil measurements](https://www.journalofdairyscience.org/article/S0022-0302%2807%2971970-7/fulltext) give about 31% solid fat at 20 °C. Drawing a line to zero at 36 °C gives an effective onset near −16 °C. This extrapolated intercept supplies the slope. The solver itself operates at 0–280 °C. The same control at 5 °C measured 70.4% solids against 59.6% predicted. This is a discrepancy in *development evidence*. The study also shows material variation. The Lab companion report `docs/MediumStudy.md` evaluates other sources separately.
- A review of [ghee processing](https://pmc.ncbi.nlm.nih.gov/articles/PMC9813307/) describes melting, separation of phases, loss of water and browning of non-fat solids. It motivates keeping these processes distinct. It supplies no kinetic calibration for thin pan films.

Each environmental substep is at most 0.25 s. For a fixed area, solve the heat balance by backward Euler, adding Δt ΣG to apparent capacity and Δt Σ(G Tsource) to starting energy. Record each heat term as Δt G (Tsource − Tend). At 100 °C, [Core's atmospheric equilibrium](thermal.md) uses excess energy first for boiling at 2,256,400 J/kg. Steam removes 2,674,400 J/kg including sensible heat. Air-exposed surface evaporation is a separate step using Core's pressure-deficit solver, current soluble and associated water proxy and variable latent heat, followed by inversion of the full stored energy. There is no water floor. Temperature above 100 °C requires a dry charge in this lumped representation. This may postpone browning of local solids or quench an entire pool when only a droplet was supplied.

`vaporKgPerS` includes surface evaporation and bulk boiling over the last advance plus any subsequent flash assigned to that interval. `boilingKgPerS` excludes ordinary surface evaporation. `foam()` compares the ideal-gas steam volume produced by boiling in one second with the film volume, as Vsteam/(Vsteam + Vfilm). It returns zero without retained water, film or boiling. This is an observation proxy for relative bubble activity. It omits gas retention, bubble size, lifetimes, surfactant chemistry and liquid entrainment. A dry charge accepting a small drip may generate a steam pulse without a persistent foam signal.

## Geometry and release assumptions

The unmeasured release closure retains initially liquid fat in the virgin block. The irreversible released fraction is the maximum so far of clip((φ − φinitial)/(1 − φinitial), 0, 1), or unity when initially fully liquid. `filmFatKg` equals released × F. The dispersed film can solidify on cooling without reassembling a block. Allocate remaining liquid to the film first, giving `filmLiquidFatKg = min(filmFatKg, liquidFatKg)`. These are overlapping views of the same mass. Fat never evaporates, leaves by drainage or enters the food in this model.

For initial volume V₀ = initialKg / density and ΔW = current water minus initial water, compute

```text
Vtotal = V₀ + ΔW / 1000
Vblock = (1 − released) [V₀ + min(ΔW, 0) / 1000]
Vfilm = Vtotal − Vblock
Ablock = Vblock^(2/3)
Afilm = min(Vfilm / depth, Apan − Ablock)
```

The block is a cube-equivalent volume. Any net extra water belongs to the film. Density change on fusion is neglected. The preset assumes a level 0.040 m² pan and a 1 mm film until space is exhausted. Further liquid increases film depth. `coverage(Afood)` is min(1, Afilm/Afood) times the fraction of film lipid that is liquid. It is zero when the footprint or film lipid vanishes. Assuming preferential overlap gives an upper geometric opportunity for wet contact. Position, channels, contact pressure, adhesion and capillary flow remain unresolved.

Pan conductance uses 250 W/(m² K) times the combined footprint. The value is a scenario assumption near the low end of [reported hot-plate food contact coefficients](https://www.sciencedirect.com/science/article/pii/0260877485900020). Those experiments studied patties and cannot calibrate a butter film. Sensible air exchange uses 10 W/(m² K) over the block and uncovered film. Surface evaporation assumes a capacity of 0.005 kg/(m² s) per atmosphere of deficit and 50% ambient relative humidity. These are explicit working assumptions for open-pan experiments. Boiling steam can escape even from the covered film. The preset ignores film pressure, spatter, stratification and radiative exchange.

## Solids and limits

The existing [surface chemistry](chemistry.md) runs on the local bulk temperature with lactose and protein available. `maillardKg` is transformed lactose equivalent within the solids ledger. `browning` divides this pool by starting lactose. `degradation` is the inherited high-heat severity proxy gated by the presence of protein-bearing solids. It cannot predict char yield, lipid oxidation, smoke, odour, nutritional change or pigment spectra. No mass or heat is assigned to unmodelled chemical products. A pure oil therefore has no solids colour or damage signal here.

Prescribed pan temperatures are limited to 0–280 °C and air to 0–100 °C. The Lab trials use 2–40 g at 1–25 °C. Larger cold blocks are especially poorly represented by a single internal temperature. A useful next test would measure block height, mobile oil area, pool temperature and water mass simultaneously, then independently measure flux partition under food.

## Numerical verification

Run `./gradlew :core:test --tests org.gastronomica.MediumTest`. Tests check reversible fusion and irreversible spread, dry oil heating, atmospheric boiling, flash and quench, moisture-limited foam, one hour at 260 °C for three charge masses, 400 seeded exchange and restoration cycles, bounds and malformed frames. An isolated 12 g oil film under a constant pan with no exposed air admits Newton's exponential solution. At 10 s the errors are 0.582, 0.292 and 0.146 K for 0.25, 0.125 and 0.0625 s steps, as expected for first-order integration.

For a nonlinear sensitivity check, initialise `CookingMedium.butter(.010, 4)` and repeat `bath = bath.advance(dt, 200, 23, 0)`. These are simulated values, with no experimental comparison implied.

| Step s | T at 10 s, °C | Water at 20 s, g | T at 30 s, °C | T at 60 s, °C |
|---:|---:|---:|---:|---:|
| 0.25 | 71.75 | 0.883 | 115.02 | 192.04 |
| 0.125 | 74.53 | 0.864 | 117.70 | 192.12 |
| 0.0625 | 75.91 | 0.854 | 119.04 | 192.16 |
| 0.03125 | 76.60 | 0.849 | 119.71 | 192.18 |

The default substep can differ by several degrees during spreading or dry-out even when the final temperature and ledger balances agree. Use smaller explicit intervals for numerical investigations and record the external coupling cadence.
