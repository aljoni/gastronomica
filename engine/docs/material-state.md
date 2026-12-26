# Network formation and advanced dry heating · Core 0.5

> **Historical analysis.** This public summary omits the source-derived tables and dependent scoring inputs. See [data availability](history.md).

**Main result.** A yolk can lose flow and acquire a connected matrix in an insulated cell with no evaporation. The predicted onset is much too early in a separate rheometer comparison. A dry, hot, protein-bearing cell can continue accumulating thermal damage after browning substrates run out. That diagnostic is highly uncertain. Neither result establishes a cooking time, safety endpoint or colour.

## Using the observations

```java
MoistureProfile.Cell cell = sample.observe().cells().getFirst();  // sample is PorousFood
MaterialState state = cell.structure();
double network = state.gel();
double damage = state.decomposition();
double maillardSugarEquivalentKg = state.maillardKg();
var alternative = MaterialState.from(cell.food(), cell.mobileKg(), cell.activity(),
        cell.decomposition(), 0.075, 0.010);  // sensitivity to a different starch loading
```

The spatial solver stores one irreversible exposure per material element in either geometry mode and checkpoints it. The rest is derived from immutable observations. Setting transport transformations off stops exposure accumulation. The independent browning multiplier only controls the older surface chemistry. Existing bulk observations and kinetics remain available. Use the porous cell's activity and mobile mass for these calculations. An ingredient's gross water fraction or the simpler bulk activity estimate can give different results.

| Accessor | Interpretation | Important qualification |
|---|---|---|
| `gel()` | connected fraction of model junctions | relative connectivity, can decrease on dilution or damage |
| `stiffness()` | fraction in the multiply linked backbone | structural proxy, no elastic modulus in Pa |
| `mobility()` | opportunity for aqueous flow | no units of viscosity or permeability, excludes oil |
| `crust()` | local dry, set matrix | a crust cue only where the cell is exposed |
| `decomposition()` | accumulated dry-protein exposure | no mass fraction of carbon or volatile yield |
| `maillardKg()`, `caramelKg()` | existing transformed sugar equivalents in kg | already included in food mass |

The five indices are dimensionless in [0, 1]. A tiny mass of protein can have a large exposure. For an extensive comparison weight exposure by local protein mass and report the denominator. Never count the weighted quantity as missing mass. Pure oil has zero aqueous mobility even when completely liquid. Interpret that together with lipid mass and melt state.

## From unfolded protein to a connected matrix

[Existing kinetics](structure.md) track unfolding and then aggregation. Unfolded molecules alone supply no heat-set junctions in this calculation. Small-angle scattering on [heated egg yolk](https://www.nature.com/articles/s41467-023-41202-z) links protein gelation with viscosity and distinguishes higher-temperature lipoprotein aggregation and grain formation. This supports separating the observables. The model omits explicit particle size evolution, lipid-protein interactions, pigment reactions, shear thinning and molecular scattering. Brightness, opacity and specular response remain presentation choices.

For wet cell mass M, total protein P, coagulated fraction q, gluten-forming subset F, gluten development u, hydration h, starch S and gelatinised fraction z, use masses in kg. Define the candidate junction loading

```text
p = P q + F u h (1 − q)
s = S z
λ = [(1 − D) p / cp + s / cs] / M
```

The overlap correction counts developed gluten only among protein outside the coagulated fraction, assuming random overlap. D is the dry exposure below. Here loss of connectivity proportional to D, additive loads and a single mixed network are hypotheses. Nothing is subtracted from the constituent ledger. Empty cells have zero indices.

The effective loadings in kg/kg wet food are adjustable in the observation API. The default cp = 0.075 draws on [RF-heated egg white dispersions](https://doi.org/10.1080/10942910600986970), which reported a critical concentration of 7.5% and heating period of 150 s in that experiment. Applying this dispersion loading to transformed protein alone and to other proteins is a transfer assumption. The default cs = 0.015 uses the corn starch percolation scale in [Kawabata and Otsubo](https://doi.org/10.1271/bbb.60.567). Their cassava result of 0.010 illustrates sensitivity to botanical origin. Neither transfer captures pH, ionic strength, topology or the specific pre-existing structure of muscle. Native tissue, fibre and fat crystal networks need separate models.

Treat effective junctions as a homogeneous Poisson random network of mean degree λ. Following the [network interpretation of gelation](https://pmc.ncbi.nlm.nih.gov/articles/PMC7471966/), the probability a junction has a path to a spanning component is the largest solution g of

```text
g = 1 − exp(−λ g)
stiffness = 1 − (1 + λ g) exp(−λ g)
mobility  = (mobile water kg / M) exp(−λ)
crust     = g (1 − wet-basis moisture) (1 − transport activity)
```

For λ ≤ 1, g = 0. Above this point the nonzero branch rises continuously. Stiffness counts junctions with at least two continuing paths in the tree approximation, related to [random graph cores](https://cs.nyu.edu/~spencer/papers/pittelwormaldpaper.pdf). Rigidity and actual mechanical load paths require more than this topology. The zero-link probability supplies a simple monotone hindrance factor for flow even before percolation. The drying index reflects the separate roles of water content and activity observed in [bread crust](https://doi.org/10.1021/jf800522c). The product law is qualitative and omits glass transition and hysteresis. Wetting can soften a crust and loss of the network can reduce this index while irreversible exposure continues increasing.

These observations inform inspection. They do not feed back into transport, water retention, shrinkage, original texture or fermentation rates. Moisture release follows the separate [moisture model](moisture.md). This separation avoids changing transport based on an unvalidated proxy.

## Advanced thermal exposure

[Existing chemistry](chemistry.md) distinguishes reducing-sugar browning, caramelisation and a broad overheating index. Exhaustion of sugars need not prevent further thermal breakdown of a protein matrix. The new D tracks a *separate* apparent first-order event in the dry limit. For a linear temperature ramp β and first-order loss, differentiation of the rate at its maximum gives k(Tp) = β E / (R Tp²). For local absolute temperature T and transport activity a,

```text
k(T) = k(Tp) exp[(E/R)(1/Tp − 1/T)]              s⁻¹
Dnew = D + (1 − D) [1 − exp(−k(T) (1 − a) Δt)]
```

Use accepted substep endpoint T and a, Δt in seconds, R = 8.314462618 J/(mol K). This is exact for a constant rate during the interval. The linear dry weighting gives zero at unit activity and the reference rate at zero. It is an uncalibrated interpolation. Cells without protein receive no additional dose. There is no colour threshold or clock-based switch.

- [Thermal analysis of ovalbumin](https://www.sciencedirect.com/science/article/pii/S0165237017310598) provides the principal peak near 320 °C under nitrogen with a 20 K/min ramp. Use Tp = 593.15 K and β = 1/3 K/s. One event cannot reproduce the shoulders near 224 and 373 °C.
- The isolated ovalbumin row of [Snyder et al., Table 1](https://doi.org/10.1016/j.tca.2005.06.022) gives an apparent activation energy of 45.30 kcal/mol, here multiplied by 4184 J/kcal. The peak determines the normalization independently. Combining these experiments into a single event is a modelling assumption.
- The porous solver's entire 0–280 °C range lies below this reference peak. Transfer to long isothermal heating, moist mixtures, yolk, muscle and oxygenated surfaces is extrapolation. There is no validated prediction interval. Oxidation, lipid breakdown, carbohydrate pyrolysis, individual volatile products, char yield, reaction heat, char-layer insulation and pigment concentrations are unresolved. D changes no mass, composition or enthalpy. Avoid summing D with the legacy overheating index or with sugar conversion. Physical carbonisation would require a separate conservative reaction network with gas and residual solid measurements.

### Dry limit sensitivity

Constant cell temperature, a = 0, initial D = 0. These are synthetic exposures, independent of the pan experiment. A pan setting is a boundary temperature and cannot be substituted for a cell history.

| Cell °C | 60 s | 600 s | 1800 s | 3600 s | 3600 s with Tp varied ±10 K |
|---:|---:|---:|---:|---:|---:|
| 180 | 0.000009 | 0.000090 | 0.000271 | 0.000542 | 0.000277–0.00108 |
| 220 | 0.000534 | 0.00533 | 0.0159 | 0.0316 | 0.0163–0.0621 |
| 240 | 0.00323 | 0.0319 | 0.0926 | 0.177 | 0.0946–0.322 |
| 260 | 0.0170 | 0.158 | 0.402 | 0.643 | 0.409–0.872 |
| 280 | 0.0773 | 0.553 | 0.911 | 0.992 | 0.915–1.000 |

The ±10 K perturbation is a sensitivity choice. Substituting 70 kJ/mol, near the lower *initiation* value in a [different ovalbumin kinetic analysis](https://doi.org/10.1016/j.renene.2019.07.135), and retaining the same peak gives 0.301 at 180 °C and 0.997 at 260 °C after an hour. Initiation and principal peak are different events. This counterfactual shows why a single peak cannot constrain low-temperature behaviour. See [all scenarios](data/structure/dry.tsv).

## Prospective yolk screen

The [design and frozen hashes](data/structure/design.md) and [temperature grid](data/structure/yolk.tsv) precede the targeted search for numerical yolk gelation times. This is a local sequencing record. No parameter was refitted. At each temperature the built-in yolk starts already at the set point in a uniform insulated slab. The first positive g, first 0.5 coagulated protein and first 0.5 legacy firmness crossings are recorded at 1 s intervals for one hour.

The first accessible comparable series was [Vega and Mercadé-Prieto, Food Biophysics 6, 152–159 (2011)](https://doi.org/10.1007/s11483-010-9200-1), Figure 4. They studied mixed fresh hen yolk in a Couette rheometer under oil at 1 Hz and 0.1% strain. The endpoint was the storage and loss modulus crossover. Use red points with elapsed time to 1 °C below the target removed. Exclude blue total times, the fitted line, shell-egg thermal histories and points below 60 °C as specified. The authors' correction leaves prior heating history in the material and some ramp time in the reported interval. Connectivity and mechanical crossover can also occur at different times. Treat the result as a descriptive external comparison only.

**All three predictions were early at all eleven temperatures.** Zero model events were censored. Some measured times exceed one hour, but each predicted crossing was observed within the simulated hour, so all are comparable. Error is predicted minus observed seconds. Mean absolute log ratio is the average of |log₁₀(predicted / observed)| over temperatures.

| Endpoint | Mean absolute log ratio | Typical factor early | Range using visible extrema | Within factor two |
|---|---:|---:|---:|---:|
| First connected network | 0.7607 | 5.76× | 5.41–6.14× | 0/11 |
| Half coagulated | 0.7022 | 5.04× | 4.73–5.37× | 0/11 |
| Half firmness | 0.7776 | 5.99× | 5.62–6.38× | 0/11 |

At 65 °C predicted onset was 243 s, much earlier than crossover. The half-aggregate comparator performs better. The discrepancy persists across endpoint choices, implicating the transferred unfolding and aggregation kinetics as well as the assumed network threshold. The evidence cannot identify a unique cause. A future study should replicate exact heating ramps and independently measure unfolding, modulus and flow before inferring kinetic changes. No gel-time correction was applied.

**Digitisation.** For a local comparison record the lowest and highest visible red marker centre y per temperature. Overlap precludes reliable counts. The log midrange gives one equal-weight comparison per temperature and both extremes are scored separately. This summarisation was chosen after seeing the plot. These ranges describe graphical spread, with no confidence interpretation. A ±3 pixel reading shift changes time by about 3.4%. At 500 dpi on page 5, crop x = 2500, y = 3320, width = 1100, height = 980 pixels from the top left with pdftoppm. In crop coordinates 60 and 70 °C lie near x = 442 and 1008. The log ordinate spans 1 min at y = 881.5 to 10,000 min at y = 61.5. Seconds equal 60 × 10^((881.5 − y)/205). The published code checks the model events only.

## Verification and reproduction

`MaterialStateTest` checks the exact g = 1/2 solution at λ = 2 ln 2, the near-critical branch, dilution, overlap, starch and oil limits, insulated yolk, the reference ramp peak, fixed-rate subdivision, moisture scaling, hot-cell conservation, checkpoint continuation and invalid inputs. Recovering the input peak verifies the calculation only. It supplies no additional experimental evidence.

Run from the library root with Java 21.

```sh
./gradlew :core:test --tests org.gastronomica.MaterialStateTest
java -cp core/build/classes/java/main:core/build/resources/main:core/build/classes/java/test \
  org.gastronomica.MaterialStateStudy build/structure
for file in yolk dry; do
  diff -u docs/data/structure/$file.tsv build/structure/$file.tsv
done
```
