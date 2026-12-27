# Two sauces, one vessel balance

The question is whether composition, heating and work can produce a transferable filling. Both experiments start with weighed raw ingredients. The same [finite vessel](../engine/core/src/main/java/org/gastronomica/kettle/Kettle.java) surrounds Core's [Mixture](../engine/docs/api.md). The [protocols](../engine/cli/src/main/java/org/gastronomica/cli/Sauces.java) choose the inputs and physical closures. The solver never examines a name. The recorded bulk state and its original mass and energy ledgers leave the kettle in the actual prepared batch.

This is a one-node food model. An open liquid simmer and a vigorously stirred suspension are useful candidates for that reduction. The diced, fatty and still phases are much weaker cases. Neither the single-layer [parcel bed](../stir/Mechanics.md) nor the [thin coating on a shell](../wok/Model.md) provides a wet, well-mixed reservoir with this history. A resolved free surface, knife impacts and phase-specific trajectories would need new measurements and a more detailed solver. Rendered local motion is illustrative.

## Reproduce the independent components

Before any assembly, run the following from the repository root with JDK 21. Use a fresh output filename. Windows uses `engine\gradlew.bat -p engine :cli:installDist :core:test` and the same Java classpath.

```sh
(cd engine && ./gradlew :cli:installDist :core:test)
java -Xmx192m -cp 'engine/cli/build/install/gastronomica/lib/*' org.gastronomica.cli.Sauces > sauces.csv
```

The 13-row CSV contains results for the reference cases at three step lengths, changes of heat and work, two flour substitutions by mass and a change in the milk schedule. Each case runs twice, compares all observations, checks byte equality of final checkpoints, restores the batch and verifies every recorded energy and mass balance. The CSV has no random seed. Trial names identify prescribed treatments. `lowPowerW` applies only to the long reduction interval. `softeningRefPerMin` is a separate reference calculation at 99.5 °C, repeated for convenience. Read a run programmatically as follows.

```java
var run = org.gastronomica.cli.Sauces.white(50, 5, 0.70, 1);
var atMilk = run.series().get(210);
var stored = run.batch().save();
var filling = org.gastronomica.Mixture.restore(stored);
var portion = filling.split(0.2);
```

`ragu(simmerWatts, stirring, stepSeconds)` accepts 150–350 W. `white(flourGrams, milkDoses, stirring, stepSeconds)` accepts 30–70 g and one to five doses. Work intensity ranges from zero to one. Use 1, 0.5 or 0.25 s. These are input guards for this experiment, not ranges of empirical validity. Rows are one second apart, after any additions and before the next interval. Each sample carries the action, power, full observation, vessel temperature and balances. The transfer row has no subsequent heat or work. Keep the original observation series as process history. The subsequent dish receives the food checkpoint, without the metal, the plant softening diagnostic or a frozen value of relative viscosity.

The three-argument `Kettle` constructor disables the optional exposure diagnostic and returns zero for `softening()`. Check `softeningModel()` before interpreting that value. The historical comparison explicitly selects `Kettle.Softening.FIBRE_ARRHENIUS` in both preparations to preserve the recordings. The estimate has meaning only as an illustrative exposure during the vegetable stage. In particular the flour in béchamel contributes fibre, but its recorded exposure has no physical interpretation. This diagnostic never changes the mixture, heat transfer or reaction rates.

## Recipe and boundaries

A [Bologna-inspired assembly](Research.md) uses lean mince and fresh crushed tomatoes. Water stands in for added stock. The simplified formulation omits pancetta, wine and seasoning. In the other vessel we compare equal portions of butter and flour with changing flour mass, keeping total milk fixed.

| Time in s | First vessel, 240 mm diameter, 100 mm high | Absorbed W |
|---|---|---:|
| 0–90 | 20 g vegetable oil representing olive oil, 22 °C | 850 |
| 90–390 | Add 50 g each carrot, onion and celery, 5 mm dice, 20 °C | 470 |
| 390–450 | Add 300 g lean beef in loose 20 mm clumps at 6 °C, press and stir | 600 |
| 450–690 | Continue heating with intermittent stirring | 600 |
| 690–990 | Add 400 g crushed tomato at nominal 2 mm and 150 g water, both 20 °C | 675 |
| 990–6390 | Hold the reduced absorbed power for 90 min | 265 |

The vessel contains oil from the start. From 90 s apply 10 s of stirring in each 30 s cycle, with continuous grinding instead from 390 to 450 s. After 990 s apply 10 s every 120 s. At zero work suppress all pulses and grinding. Core's representative diameter relaxes under grinding toward 10 µm at rate work/25 per second. This population average responds to subsequent blending as well as to fracture. It cannot give a meat fragment count. The working assumption of perfect thermal mixing persists even in the no-work control.

| Time in s | Second vessel, 180 mm diameter, 90 mm high | Absorbed W |
|---|---|---:|
| 0–90 | 50 g butter, 6 °C | 350 |
| 90–210 | Add 50 g flour at 20 °C, stir continuously | 370 |
| 210–360 | Add a total of 500 g milk at 10 °C, keep stirring | 400 |
| 360–540 | Continue stirring and heating | 670 |
| 540–900 | Reduce heat and continue stirring | 180 |

Dose `j` enters at `210 + floor(150 j / n)` seconds for j from 0 to n−1. The reference has five 100 g additions at 210, 240, 270, 300 and 330 s. Both reference treatments use work intensity 0.70. The name of each event labels a human operation. It does not trigger a change in food colour, gelatinisation or a prescribed endpoint.

Material fractions, thermal capacities and reaction traits follow the [unmodified catalogue](../engine/core/src/main/resources/org/gastronomica/ingredients.tsv) and [provenance notes](../engine/docs/ingredients.md) except for the prescribed cut sizes and celery. For the latter we use [USDA SR28 entry 11143](https://www.ars.usda.gov/ARSUserFiles/80400535/Data/SR/SR28/reports/sr28fg11.pdf#page=501), with per-kilogram masses of 954.3 g water, 6.9 g protein, 1.7 g lipid, 7.5 g ash, 16 g fibre, 13.4 g sugars pooled as glucose equivalents and 0.2 g by difference. Its density of 1,000 kg/m³ and plant traits in the source are approximations. Nominal diameters set the thermal areas. Vessel heights give scene dimensions and no extra wet wall area in the calculation.

## Where the heat goes

The model uses constant steel capacities of 700 and 400 J/K, equivalent to 1.4 and 0.8 kg at 500 J/(kg K). This is a rounded low-temperature approximation compared with the [earlier steel law](../engine/core/src/main/java/org/gastronomica/HeatedShell.java). Both walls and ambient air start at 22 °C. Air relative humidity is 50%. Inputs are absorbed power at the metal. Burner efficiency is unknown. Exterior conductance is 1.1 or 0.8 W/K respectively. For base area A in m² use 14 A W/K from food to room and 0.0015 A kg/s at unit atmospheric pressure deficit for evaporation. The mass-transfer scale corresponds roughly to 2.5 mm/s at 0.6 kg/m³ saturated vapour density. These open-vessel boundary estimates need appliance-specific calibration. They lump convection, wall losses and radiation into fixed conductances.

Use 310 A W/K at rest, consistent with the earlier mince fixture. [Heated plate measurements](https://www.sciencedirect.com/science/article/pii/0260877485900020) span 200–1,200 W/(m² K) for contacting products. This provides a scale only. A mixed suspension exchanges heat differently. The illustrative stirring correction multiplies the resting conductance by `1 + (i² / R)^(1/3)`, where i is relative work and R is the relative viscosity estimate below. This follows the *scaling* of a stirred-vessel Nusselt law with Re exponent 2/3 and Pr exponent 1/3 at fixed geometry and properties other than viscosity. [Stirred-vessel correlations](https://kitchingroup.cheme.cmu.edu/differentiable-flowsheets/docs/unit-operations-chemical.html) depend on impeller and flow regime. [Viscous equipment](https://publications.aiche.org/cep/2017/december/optimize-heat-transfer-viscous-fluids-agitated-vessels) can have different exponents. The exponent, unit prefactor and intensity-to-speed mapping are uncalibrated here. The correction alters heat input to the batch. The experimental control also changes grinding, hydration, dispersion and mixing.

For wall conductance G, exposed top H and midpoint wall and room temperatures Tw and Ta, supply the existing [bulk solver](../engine/docs/thermal.md) with `(G Tw + H Ta)/(G+H)`. Use a humidity giving the room vapour pressure, limited to saturation in the effective bath. Bulk heat Q includes both sensible ports. Their individual integrals follow by eliminating the integral of food temperature.

```text
Qwall = G / (G + H) × [Q + H (Tw − Ta) dt]
Qroom = Gexterior (Tw − Ta) dt + Qwall − Q
Cwall ΔTwall = P dt − Gexterior (Tw − Ta) dt − Qwall
error = Cwall (Twall − Tinitial) + Cfood Tfood + ΣQroom + Hvapour − ΣHadded − Σ(P dt)
```

Zero total conductance gives zero transmitted heat. Room heat is positive outward. Added material brings its actual mass times specific heat times temperature relative to 0 °C. Each candidate step starts from the **same** batch until midpoint change is below 10⁻¹⁰ K, with a 16-iteration limit. Reject `dt (G+Gexterior) / Cwall > 0.2`. This reserves substantial damping for the wall. Rates dependent on the incoming material remain explicit. Core resolves sensible exchange, boiling and vapour enthalpy. Sugar-equivalent Maillard conversion preserves specific heat. The kettle excludes yeast, requires zero fermentation scale and rejects sucrose caramelisation because those routes can change sensible capacity without a corresponding energy source. Mechanical heating and reaction enthalpies, including lipid fusion, are outside this budget. `Sample.heatJ` counts absorbed heater energy. `food.ledger().heatJ` counts only heat crossing into the food. When assembly uses the transferred batch, do not add the burner energy again.

## Material changes and flow limits

* [Core structure](../engine/docs/structure.md) tracks temperature-dependent hydration, protein unfolding and aggregation, molten and dispersed lipid proxies and irreversible starch change. Butter fat uses the existing 30 °C midpoint and 12 K transition width. [Dairy processing evidence](https://dairyprocessinghandbook.tetrapak.com/chapter/butter) describes several melting populations and thermal memory, so liquid lipid here is a coarse equilibrium inventory. Wetting is approximated through composition, uniformity, water demand and dispersed fat. There is no measured flour coating thickness, complexation or lump population. [Roux experiments](https://www.sciencedirect.com/science/article/pii/S0023643818300616) show time-dependent changes in crystallinity and starch–lipid complexes.
* A fibre-weighted **plant softening exposure** follows the isolated carrot softening pathway of [Kasai et al. 1994, Table 2](https://www.jstage.jst.go.jp/article/nskkk1962/41/12/41_12_933/_pdf#page=7). Relax toward one at `4.5×10¹¹ exp(−88000/(8.314462618 T))` per minute, T in kelvin. Use the mean bulk temperature for each step, turn the estimate off below 70 °C and hold it at the 99.5 °C rate above that temperature. These are conservative range choices. New fibre dilutes the index. Interpret it only for the diced vegetable stage. Flour also contains fibre, so ignore this diagnostic for the white sauce. It omits enzymatic hardening, calcium bridges, pH effects and cultivar differences. At 99.5 °C the calculation returns 0.2082 min⁻¹. [Kasai et al. 1995, Table 1](https://www.jstage.jst.go.jp/article/nskkk1995/42/8/42_8_594/_pdf#page=5) report an apparent rate of 0.14 min⁻¹ for the untreated carrot control. Our isolated pathway runs about **49% faster** than that effective rate. The studies share authors and use different fits. This comparison tests the scale and illustrates a discrepancy. It does not validate a sauce prediction.
* The **suspension ratio** starts when milk enters. Use a [Krieger–Dougherty approximation](https://www.sciencedirect.com/science/article/pii/S0268005X21003362) for crowded particles, `R60 = (1 − φ/0.637)^(−2.5 × 0.637)`, referenced to the continuous phase at 60 °C. The ideal-sphere values follow [granule suspension analysis](https://doi.org/10.1016/j.carbpol.2006.03.029). Divide the sum of dry starch volume, water associated with transformed starch and dispersed liquid oil volume by bulk volume. Use 1,450, 1,000 and 910 kg/m³ respectively. Associate at most 4.5 g water per gram transformed starch, bounded by the existing water pool. This adds no mass or binding energy. The scale is approximately `6.2 × (1−0.119) − 1` from prime wheat starch at 85 °C in a dilute paste, [Takahashi and Seib 1988, Table I](https://www.cerealsgrains.org/publications/cc/backissues/1988/Documents/65_474.pdf#page=3). A centrifuged sediment is an imperfect analogue for hydrodynamic volume in milk. At φ ≥ 0.637 no ratio is supplied.
* The **concentrate ratio** starts after crushed tomato and water enter. Use `R60 = (x / 0.20)^2.5` for dry mass fraction x clipped to 0.15–0.30. [Tomato concentrates](https://doi.org/10.1111/j.1745-4603.1981.tb00265.x) inform the concentration exponent at 100 s⁻¹ and 25 °C and the activation scale of 2.3 kcal/mol for one cultivar. [A separate concentrate study](https://pubmed.ncbi.nlm.nih.gov/9429626/) supports the direction of the concentration and temperature effects across 15–30% solids and 30–60 °C. Total solids in the present batch include fat and protein. Extending a tomato relationship to this combination and separating its temperature and concentration factors are provisional assumptions.
* For both ratios multiply R60 by `exp[(E/Rgas)(1/T − 1/333.15)]` with T clipped to 30–60 °C for concentrate and 20–60 °C for suspension. Use [Akabane et al. 1979](https://doi.org/10.11428/jhej1951.30.845) for the latter apparent flow activation energy of 4.52 kcal/mol. Use 4,184 J per kcal. Above 60 °C only concentration and structural changes affect the ratio. The zero sentinel means no estimate, including before the aqueous stage or below 50% water. Use a neutral multiplier R = 1 in that case. Ratios across these two preparations have **different references**. Neither measures Pa·s. Actual [milk dispersion and white sauce rheology](https://doi.org/10.11428/jhej1951.28.299) depend on mixing and temperature and include yield stress, shear thinning and thixotropy. The present diagnostic cannot recover these from a single relative shear input.
* A single material temperature, even after adding cold meat or milk, misses local underheating. The [surface estimate](../engine/docs/chemistry.md) is kinetic only. The baseline ragù accumulated 0.043 mg of Maillard sugar equivalent in the whole batch. Such limited reaction provides no basis for a dark sear. The earlier [mince discrepancies](../stir/Findings.md) persist as limitations. Neither this dispersed-fat measure nor the amount of molten fat measures liquid actually draining from meat.

## Component results before assembly

| Low stage, 90 min | Final °C | Water lost across all stages, g | Relative concentrate index |
|---|---:|---:|---:|
| 215 W | 86.94 | 275.40 | 0.95 |
| 265 W | 95.13 | 344.40 | 1.21 |
| 315 W | 99.97 | 429.49 | 1.70 |

The same 1,020 g loading ended at 675.60 g in the reference case. Even 90 minutes at reduced heat need not give a boiling bulk temperature. Removing all work left 679.79 g and changed the final representative diameter from 2.04 to 7.35 mm. Bulk temperature changed by less than 0.01 °C. The heating schedule largely erased the final thermal contrast but retained a mechanical difference.

| Flour, milk schedule | Final °C | Gelatinised starch fraction | Transformed starch, g | Relative suspension index |
|---|---:|---:|---:|---:|
| 35 g, five | 95.00 | 0.565 | 13.64 | 2.32 |
| 50 g, five | 94.84 | 0.556 | 19.19 | 2.96 |
| 65 g, five | 94.65 | 0.549 | 24.64 | 3.86 |
| 50 g, one | 95.41 | 0.575 | 19.84 | 3.04 |
| 50 g, five, no work | 93.65 | 0.359 | 12.39 | 1.49 |

The higher flour loads produced **more transformed starch but a lower fraction transformed**. Adding all milk early modestly increased final transformation. It also changed the load's heat history. The no-work treatment starts without a dispersed lipid inventory because this simple catalogue represents new fat as undispersed. Its zero final dispersion misses pre-existing milk emulsions. Zero stirring is therefore an extreme model control.

At 0.25 s versus 1 s, the reference ragù changed by −0.014 °C and −0.049 g. The white batch changed by −0.0025 °C and −0.0028 g. The latter gelatinised fraction shifted by −0.00047. These endpoint differences do not establish convergence of ill-resolved surface kinetics. There is no spatial grid in this reduction. The layered model has separate resolution tests. Across the 13 controls maximum absolute residuals were below 8 × 10⁻¹⁵ kg and 10⁻⁸ J. [Focused tests](../engine/core/src/test/java/org/gastronomica/kettle/KettleTest.java) also check analytical two-body exchange and its refinement rate, monotonicity, equal opposing fluxes, boiling, label invariance, checkpoint identity, invalid steps and state-dependent heat transfer.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental numerical evidence only. Do not use these calculations to assess food safety or suitability for consumption.
