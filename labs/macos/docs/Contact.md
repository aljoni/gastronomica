# A finite cooking medium in contact with food

For the newer optional exudate receiver with gap feedback and finite cookware see [the 0.3 investigation](Mechanics.md). The following is the preserved 0.2 coupling.

A cold film can **receive** heat from the food even while the pan supplies heat to the same face. In the coupled simulation below the medium first absorbs 123 J from the steak. By ten seconds it has supplied a net 202 J. The model accounts for both directions, including when the total contact heat is almost zero.

This is an experimental boundary model. It does not predict real frying times, oil uptake, actual pan temperature or safety. None of the literature below independently validates this butter and steak combination.

## What the measurements constrain

- [Houšová and Topinka, Journal of Food Engineering, 1985](https://doi.org/10.1016/0260-8774(85)90002-0) found substantial differences in effective contact coefficients in tests with minced meat products. Product, plate temperature, contact pressure and stage of heating all mattered. Contact h is an apparatus and material parameter. The Lab control prescribes it.
- [Rocca-Poliméni et al., Journal of Food Engineering, 2019](https://doi.org/10.1016/j.jfoodeng.2018.08.032) measured contact flux with minced turkey. Their inferred coefficient declined during heating and evaporation of exudate consumed a substantial share of supplied energy. This motivates following expelled water into the medium. It does not establish a collection fraction for a steak.
- [Viné et al., Journal of Food Engineering, 2020](https://doi.org/10.1016/j.jfoodeng.2019.109868) provide a useful counterexample to an extra-resistance-only model. They recorded heating and water loss in potato slices and used a moving boiling front model to infer a higher effective transfer coefficient with oil. The clearest heating benefit was early. Evaporation and conduction through a dried layer became limiting. Liquid can replace air in gaps. Their coefficients represent the whole interface in that experiment. Applying the oiled coefficient as an intrinsic conductance and adding an oil layer to it would risk counting the same resistance twice.
- [Pan and Singh, LWT, 2002](https://doi.org/10.1006/fstl.2001.0881) observed a marked temperature drop when frozen patties were loaded. This Lab protocol prescribes a fixed pan reservoir. Butter has finite heat capacity, while the pan can deliver or absorb heat without a temperature response.
- The [ASHRAE compilation of food thermal properties, Table 5](https://www.kingson-foodtech.com/files/L3.pdf#page=13) gives a conductivity estimate for cold butterfat. [Hoffmann et al., International Journal of Thermal Sciences, 2016](https://doi.org/10.1016/j.ijthermalsci.2016.04.002) found conductivity fell with heating for a balanced fatty acid composition among vegetable oils. Lab uses **0.17 W/(m K)** as a constant order-of-magnitude estimate for a lipid-rich layer. Its transfer to hot, water-bearing, foaming butter is uncertain. Temperatures above the measured range involve further extrapolation.

## How the paths combine

[Experiment.java](../Engine/Experiment.java) couples a Core `CookingMedium` to the same `PorousFood` slab or core and rim pair as the [controlled dry runs](Study.md). A single butter addition to a steak trial uses `butter grams initialC`, with 2–40 g at 1–25 °C. The initial charge is independent of steak mass. The ordinary path without a charge still runs unmodified.

Let `A` be the current sum of the contact areas of the food columns. The medium exposes a remaining block and a spread film. The preset projects film volume at a nominal depth of 1 mm, subject to the space left on a 0.040 m² pan after the block footprint. Effective thickness `δ = Vfilm / Afilm` uses metres. For contact, Lab assumes preferential overlap with the food. The mobile fraction of film lipid reduces the active coverage. With no food contact, film area or film fat, coverage is zero.

```text
f = min(1, Afilm / A) × liquid lipid in film / total lipid in film
```

The same fraction applies to each participating column. This is a homogenised assumption. Pooling along one edge, displacement by food weight, flow under an irregular underside, interactions of separate footprints and local bubbles remain unresolved. Coverage can fall as water leaves or fat solidifies. A rendered patch of film does not locate a solved region of enhanced heat flux.

Core `FilmContact` treats the two portions of a food face as having one common surface temperature `Ts`. The pan is at `Tp` and the film has a single mean temperature `Tb`. Each coefficient has units W/(m² K). `hd` and `hw` are residual contact coefficients per unit path area, before the new film resistance. `kf` is film conductivity. A half-thickness conduction resistance represents the path from the mean film temperature to the food.

```text
D  = (1 − f) hd
W  = f hw / (1 + hw δ / (2 kf))
H  = D + W
T* = (D Tp + W Tb) / H
q  = D (Tp − Ts) + W (Tb − Ts) = H (T* − Ts)       W/m²
```

For `H = 0` the face is insulated against contact heat. `wetH()` returns `W` including coverage. `boundary()` supplies the equivalent contact to the spatial solver. Core applies the food's half-cell resistance once. It continues to resolve the resistance of dry food layers through their local conductivity and evolving thickness. The block and film have a separate conductance to the pan, 250 W/(m² K) in this medium preset, and the air acts on the uncovered area. That pan-to-medium parameter is another effective assumption.

**Important sign limitation.** Core permits independent dry and covered coefficients. Lab deliberately uses the same slider value for both residual coefficients. For equal source temperatures with this choice, the covered branch per unit covered area can only match or lower the dry heat transfer. The model misses improved microscopic contact from displacing air. It therefore cannot reproduce the direction of the potato oil effect under those assumptions. Neither pressure nor the two coefficients can be identified from the existing screenshots. This limitation could materially affect the timing and extent of searing.

One way to see the uncertainty is to hold both sources at the same temperature and isolate resistance. The calculated values below are per **covered** m², before including the food half-cell. They are static examples, independent of the cooking runs.

| Residual hw in W/(m² K) | No layer | 0.1 mm | 0.5 mm | 1.0 mm |
|---:|---:|---:|---:|---:|
| 250 | 250 | 233 | 183 | 144 |
| 410 | 410 | 366 | 256 | 186 |
| 500 | 500 | 436 | 288 | 202 |

Even allowing `hw` to rise from 250 to 500 only increases conductance over a dry value of 250 if the layer is thinner than 0.68 mm at the chosen `kf`. That crossover follows algebraically from the stated resistance. It is no estimate of actual gap thickness.

## Exactly accounting for the accepted contact heat

For each interval with fixed path parameters, difference `PorousFood.traffic(high)` before and after the advance **on the same material face**. Use `false` for A before turning and `true` for B after turning. Take only the new increments. Positive `Q` enters food. The solver sums `I = Σ A_j Δt_j` in m² s over accepted substeps with their actual areas, including after internal time subdivision.

```text
Q      = Δtraffic.heatJ
I      = Δtraffic.areaSecondsM2
Qfilm  = (W / H) Q + W (Tb − T*) I
Qdirect = Q − Qfilm
```

`FilmContact.fromFilmJ(before, after)` implements this identity by eliminating the unobserved integrated surface temperature. It returns zero if `W = 0`. Multiply neither term by area or duration again. A simple fraction of total contact heat would miss counterflow. For example, let dry and wet portions each occupy half the face with effective coefficients 100 and 200 W/(m² K), a 120 °C pan, a 30 °C bath and an isothermal 60 °C surface. Over 0.01 m² and one second the direct path contributes +30 J and the wet path −30 J. Net heat into the food is zero. The medium still gains 30 J.

When the medium is present each one-second tick proceeds through these steps.

1. Advance the medium against pan and air with the current food footprint. Its internal heat steps are at most 0.25 s. Use the resulting intermediate temperature, coverage and thickness for the food boundary.
2. Compare `Δt × A × W` with 0.45 times the medium's current heat capacity in J/K. If the former is greater, retry as two sequential half intervals from the original state. This is an explicit coupling guard. It does not prove temporal accuracy.
3. Advance private copies of the food columns. Sum signed `Qfilm` and changes in `dripKg` and `dripJ` on the contacting face. The outlet energy uses Core's liquid-water sensible enthalpy relative to 0 °C. The opposite outlet stays external. Vapour escaping food is accounted for separately.
4. If the transfer would take the medium outside its admissible enthalpy range, discard the candidate and retry as two halves. A failed guard at 1/1024 s returns an error. The algorithm preserves the requested coverage and never clips a ledger entry. Otherwise `exchange` debits `Qfilm` and receives the captured water and sensible heat. Any flash evaporation leaves through the medium's own ledger.

This sequential coupling introduces a time discretisation error even with exact energy accounting. The instantaneous coverage and thermal face probes in a snapshot may differ from the intermediate values used during the preceding step. On transfer to rest the food contact closes. The pan and medium continue to exchange heat and all further food drainage leaves the system. Adding a charge later does not retroactively collect earlier drip.

### Auditing the two ledgers

The root worker fields describe the food. Nested `medium` fields describe the separate charge. Food mass fields use **g**, while the medium uses **kg**. Both energy ledgers use J. For the steak trial with no fermentation, use cumulative values from sample start and medium addition respectively. Let `F` and `M` refer to these objects.

```text
external drip kg = F.dripG / 1000 − M.dripKg
external drip J  = F.dripJ − M.dripJ

F.massG / 1000 + M.massKg
  = F.initialG / 1000 + M.initialKg
  + (F.condensedG − F.evaporatedG) / 1000
  − M.evaporatedKg − external drip kg

F.storedJ + M.enthalpyJ
  = F.initialJ + M.initialJ
  + (F.heatJ − M.toFoodJ) + M.panJ + M.airJ
  + F.conversionJ − F.gasJ
  − F.vaporJ − M.vaporJ − external drip J
```

`F.heatJ` already includes the contact, free face and any edge contribution. Subtracting `M.toFoodJ` leaves only external food heat. Internal link energy between core and rim cancels. The captured aqueous drip enters the medium with its original enthalpy. If it then evaporates, the external loss occurs once through `M.vaporJ`. The charge receives no fat from the steak. Mobile film lipid remains in the pan and the model includes no uptake by food.

## Paired worker runs

Use the [worker protocol](Science.md) on a fresh sample for each row. Send `new steak 38452 28 8 40 232 22 410 moving`. Add `butter 10 8` immediately for the central comparison. Advance to 260 s in `step` commands of at most 60 s, record the last state, send `turn`, then advance to 400 s. Record the state, send `rest`, and continue to 868 s. For the delayed variant send the addition at 260 s just before turning. For the coupled experiment change the final setup word to `rim`.

| Addition | A cell at 260 s °C | Centre at 400 s °C | Centre at 868 s °C | Food at 868 s g | Heat from medium kJ | Water collected g |
|---|---:|---:|---:|---:|---:|---:|
| None | 173.50 | 28.62 | 39.08 | 269.26 | — | — |
| 2 g at start | 169.27 | 28.38 | 38.89 | 270.33 | 3.72 | 1.20 |
| 10 g at start | 112.04 | 25.96 | 36.62 | 278.98 | 43.15 | 3.55 |
| 40 g at start | 118.54 | 26.03 | 36.71 | 278.18 | 65.22 | 2.98 |
| 10 g at turn | 173.50 | 27.53 | 37.72 | 273.43 | 13.85 | 1.68 |
| 10 g at start, coupled rim | 111.97 | 26.02 | 36.50 | 279.02 | 43.15 | 3.55 |

Values are **simulated**. Cell A is the original lower finite-volume average. Centre is the current depth midpoint. In the rim row both temperatures refer to the inner column. Heat from the medium is only the signed wet branch. A larger value can accompany a smaller direct pan contribution. For 10 g at the start the first cell falls from 47.68 °C at 5 s to 42.60 °C at 10 s as the cool charge spreads. The reported cumulative wet exchange reverses from −122.53 to +202.29 J. By 400 s the 10 g charge has received about 3.547 g of drip and lost 5.337 g as vapour, leaving 8.210 g. The food continues to drain during rest without increasing the amount in the pan.

Both the moving and rim setups were exercised for all five addition schedules. At selected times direct recomputation of the combined identities passed tolerances of 10⁻⁸ g and 10⁻⁵ J. In Core, `FilmContactTest` checks opposing paths, a steady linear solution with different cell counts, a moving-grid retry against explicit halves, turning, outlet enthalpies and rollback. These are numerical checks only.

**Next experiment.** Record actual pan and food interface temperatures, pressure, contact heat flux, coverage, film thickness, expelled liquid and evaporative loss separately. Compare an empty pan, a preheated known film and a cold addition under matched pan histories. Use thin-film and dry contact measurements to estimate separate residual resistances. Reserve another thickness, load or material for predictions before viewing its outcomes. Heating alone cannot identify gap filling, film conduction, crust resistance and pan cooling simultaneously.
