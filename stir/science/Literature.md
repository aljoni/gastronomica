# What stirring can change

**Scope.** This is a development evidence review and two kinetic checks on the existing model. It does not establish predictive accuracy. The observations below were visible before evaluation. No model coefficient was fitted to them. This work supports virtual comparisons only. It cannot assess food safety or suitability for consumption.

The [study plan](../Plan.md) changes a blade trajectory while holding each initial specimen fixed. There are two competing mechanisms. Turning cool material onto a hot surface can renew its driving temperature difference. Lifting material off that surface or breaking conductive connections can reduce heat input. Both mechanisms can operate while the distribution inside the food becomes more uniform. Temperature variance by itself cannot identify the heat exchanged.

## From blade motion to contact heat

- [Watanabe, Mihori and Sakai (2005)](https://www.jstage.jst.go.jp/article/jsfe2000/6/4/6_4_269/_pdf) examined stir-frying with bean sprouts. Heating was weak in parts of a static bed away from the plate. Their model distinguished layer thickness, contact fraction and redistribution. This is experimental support for tracking **which material visits the hot boundary**. Their effective bed coefficient already includes packing effects. Applying it at each resolved contact and then discounting for area would risk counting those effects twice.
- [Houšová and Topinka (1985)](https://doi.org/10.1016/0260-8774%2885%2990002-0) measured heat flux and temperatures during four minutes of plate heating for four types of minced patties. Their inferred contact coefficients spanned roughly 200–1,200 W/(m² K) across materials, pressures and stages. The inherited dry contact setting of 310 W/(m² K) lies inside that range. Its use for loose clumps, and especially for liquid egg, is an assumption. The 170 °C and 125 °C prescribed reservoirs are experimental controls. The cited measurements do not specify either boundary history.
- [Fischer and colleagues (2023)](https://doi.org/10.1016/j.powtec.2023.118909) compared thermal particle-contact models to measurements in rotating and stirred equipment. With low-conductivity solids, heat transfer through the gas around contacts mattered. Their spheres do not supply coefficients for porous wet food. [Kokavcova and colleagues (2026)](https://doi.org/10.1016/j.powtec.2026.122544) found competing contact renewal and contact loss in simulated granular beds. Their study considered conductive contacts only. It supports checking competing mechanisms, without predicting the direction of change here.

For ideal planar conduction a useful scale check is `Bi = h L / k`. Even a **hypothetical** 2 mm path and 0.5 W/(m K) material give Bi ≈ 1.24 at the study's dry contact setting. A single temperature for each moving piece could therefore miss appreciable gradients. The illustrative conductivity and path in this calculation are not fitted model inputs. Through-depth finite volumes retain some of these gradients. They do not resolve arbitrary internal folds.

For a connected pair, one transferred joule belongs on opposite sides of the two ledgers. At the plate, area, the contact or gap conductance and the local surface temperature all affect heat flow. On a moving bed, compare the area integral over time, heat from the plate, the distribution of individual contact durations and exposed area independently. A snapshot of the blade position explains little about the prior doses. The imposed path can supply mechanical work. A model without a constitutive stress and friction law can check **thermal** energy accounting while having no prediction of blade work, fracture energy, momentum or heat produced by shearing.

## Ground tissue and released liquids

1. **Initial structure matters.** [Dreeling, Allen and Butler (2000)](https://doi.org/10.1006/fstl.2000.0658) varied grinder plates in low-fat beefburgers. Some force and sensory measures changed despite similar proximate composition. [Structural measurements during hamburger processing](https://doi.org/10.3390/app12157377) distinguish grinding damage from subsequent handling. Losing a model bond represents a clump separating. It supplies neither a measured cutting force nor the creation of new intracellular damage. Distinguish grinder orifice, material parcel spacing, connected clump size and the strands drawn in a shader.
2. **Heating affects water retention.** [Tornberg (2005)](https://doi.org/10.1016/j.meatsci.2004.11.021) reviews different responses of sarcoplasmic, myofibrillar and connective proteins. Heat can contract a fibrous matrix while unfolded proteins associate and change cohesion. A single susceptible fraction cannot distinguish those effects. The [existing moisture model](../../engine/docs/moisture.md) reduces matrix storage and pressure-driven release to a tractable law. Grinding changes pore paths, confinement and the initial extracellular liquid fraction. Inheriting intact-muscle parameters introduces structural uncertainty.
3. **Melting, exudation and evaporation differ.** [Kovácsné Oroszvári and colleagues (2006)](https://doi.org/10.1016/j.jfoodeng.2005.05.018) measured water and fat losses, diameter and porosity for multiple ground formulations in a double-sided fryer from frozen. Product and thermal history differ from a stirred single-sided bed. Their findings motivate separate inventories. A warm lipid can remain trapped. An aqueous drip can leave the food but stay in the pan before evaporating. Exclude that drip from food yield, include it in system mass, and debit vapour only when it exits the system.
4. **Transport closure remains uncertain.** [Datta (2007)](https://doi.org/10.1016/j.jfoodeng.2006.05.013) describes the conservation laws and simplifications behind porous food transport. Local equilibrium and lumped drainage require fewer inputs than explicit pore pressure, saturation and phase velocities. They miss local pooling and preferential channels. In the [earlier pool comparison](../../engine/docs/pool.md) one flat 4 mm reconstruction released less than one quarter of the reported lipid loss. This was a different material. A new set of moving boundaries cannot by itself correct that constitutive problem.

### Practical endpoint check for beef

[USDA Agricultural Research Service, Showell et al. (December 2012)](https://www.ars.usda.gov/ARSUserFiles/80400535/Data/retn/USDA_CookingYields_MeatPoultry.pdf) describes a preheated electric skillet and 5.3 minutes of cooking followed by colander drainage in the **Ground Beef Study**. The appropriate contextual category for the nominal 15% lipid specimen is **NDB 23575**. Its mean drained yield was 67% over four observations, spanning 64–72%. The reported moisture and fat changes were −27.8 and −5.3 percent of the **raw total mass**. These are summaries for comparison. The exact beef plate temperature curve, packing history and individual strokes cannot be reconstructed from the report. Its more detailed pork procedure is a separate experiment.

For a 150 g specimen at 318 s the mean scales to approximately 100.5 g retained food, 41.7 g water loss and 8.0 g fat loss. Rounded summary components need not close exactly. Evaluate the model by computing

```text
yield (%)        = 100 × retained food mass / initial food mass
water change (%) = 100 × (retained food water − initial food water) / initial food mass
fat change (%)   = 100 × (retained food lipid − initial food lipid) / initial food mass
```

Exclude the pan receiver in all three. A yield discrepancy can result from either component and an apparently good yield can hide cancelling errors. The sample range is descriptive. It is neither a confidence interval nor a pass condition. This evidence cannot rank stirring schedules or distinguish their effect from heater recovery, drainage and sample variation. A static bed is particularly unlike drained crumbles.

## Whole egg changes its response to shear

**Flow before setting.** [Atılgan and Unluturk (2008), Tables 5–6](https://doi.org/10.1080/10942910701329658) measured liquid whole egg at 4, 25 and 60 °C. Approximate Newtonian fits fell from 37 to 21 mPa·s across those temperatures, while a yield-stress model captured slight shear thinning. The fits refer to a specific shear range (about 8–54 s⁻¹ for whole egg). Applying them to a partially set sheet, boiling interface or slow residual flow would go beyond those tests.

**History matters even at the same temperature.** [Wang, Ma and Chi (2023), §2.2.8 and Fig. 6](https://doi.org/10.3390/foods12071474) measured rheology following different four-minute treatments. Stronger prior heating increased apparent viscosity and shear thinning. A separate [study by Raikos, Campbell and Euston (2007)](https://doi.org/10.1016/j.foodhyd.2006.03.015) shows how pH and formulation shift gelation and texture. These findings are compatible with thinner *initial liquid* at a higher measuring temperature and thicker material after sustained heat exposure. A function of instantaneous temperature alone cannot represent both.

**Aggregation, gelation and visible curds use different denominators.** The [Core protein model](../../engine/docs/structure.md) transfers susceptible protein through unfolded to aggregated states. The aggregated fraction refers to protein mass. Its complement includes native and unfolded protein. It is unsafe to infer a free liquid volume by subtracting this number from one. [MaterialState](../../engine/docs/material-state.md) estimates microscopic network participation from composition. A moving assembly can additionally contain connected groups of parcels, with bonds disrupted by a blade. A group can carry fluid and trapped fat. Its mass or extent is sensitive to spatial resolution, association rules and fracture assumptions. Neither the network index nor the grouping is a rheometer reading.

**Adhesion requires its own evidence.** [Experiments on albumin deposits on stainless steel](https://www.sciencedirect.com/science/article/pii/S0260877405006564) distinguish cohesion inside a deposit from its attachment to the substrate. A resistance measured during cleaning does not specify hot whole-egg release from a lubricated pan. The review located no matched dataset with blade force and position, pan surface condition, full temperature history and a curd-size distribution. Visual separation of a curd cannot establish the value of an adhesion, fracture or yield stress.

## Two reproducible checks of the inherited whole-egg kinetics

[ProteinProbe.java](ProteinProbe.java) runs the same `Structure.step` operation used by the food cells. The [CSV](ProteinProbe.csv) contains only simulation output. Each prescribed history uses 100 g of the unaltered whole-egg definition in the [ingredient catalogue](../../engine/core/src/main/resources/org/gastronomica/ingredients.tsv), at fixed composition and with no utensil, evaporation or heat-transfer solve. The independent variable is the imposed sample temperature. These are constitutive checks. No energy budget is claimed for a thermostat imposed directly on a material state.

### Four-minute holds

For each temperature in the Wang protocol, start a fresh sample at the target and give it 240 s there. This idealises the equilibration period. The material was not subjected to the study's homogenisation or subsequent rheometer shear. At the finest timestep the results are

| °C | Denatured protein (%) | Aggregated protein (%) | Core consistency (0–1) |
|---:|---:|---:|---:|
| 55 | 0.14 | 0.10 | 0.0000024 |
| 58 | 0.55 | 0.41 | 0.000041 |
| 61 | 2.06 | 1.63 | 0.00065 |
| 64 | 7.46 | 6.14 | 0.0092 |
| 67 | 24.58 | 21.02 | 0.102 |

The proxy rises in the reported direction. It has no shear-rate argument. It cannot reproduce the measured flow curves. None of these holds produces a positive thermal network index even though the consistency changes.

**Numerical check.** At constant rates a and b for unfolding and aggregation, the solution from an entirely native population is denatured fraction `1 − exp(−a t)` and aggregated fraction `1 − [b exp(−a t) − a exp(−b t)] / (b − a)` for distinct rates. For each of the five holds and all three step sizes the independently evaluated expressions agree with the iterated result to within an absolute fraction of 10⁻¹¹. The check verifies the update under its rate assumptions. The rate scale comes from [purified ovalbumin data](https://doi.org/10.1110/ps.03242803) shifted by an assumed temperature offset. No fit to whole-egg pan observations was made.

### Temperature ramp

[Xiaoai Guo, NETZSCH Application Note 418, Figs. 3–4](https://analyzing-testing.netzsch.com/_Resources/Persistent/9/6/2/d/962dc6cf807de9b392ef12c33f514d97a30852d4/AN418_~1.pdf) reports a 40 mm plate, 0.5 mm gap, heating from 25 to 95 °C at 5 °C/min and a ten-minute hold. This is an instrument application note, with a whole-egg response showing an early rise near 62 °C, a crossover of storage and loss moduli around 74 °C and marked stiffening near 75 °C. The separate white-only curve represents a different material.

The virtual ramp uses the prescribed temperature at each interval midpoint. The aggregated fraction is approximately 0.12% at 62 °C, 24.5% at 74 °C and 33.9% at 75 °C. The first positive Core thermal network index occurs at **77.25 °C** with 0.5, 0.05 and 0.005 s steps. The sampled event time agrees despite small numerical differences. Across the recorded ramp and hold rows, coarsest versus finest absolute differences are below 4.5 × 10⁻⁶ for denaturation, 3.5 × 10⁻⁶ for aggregation and 1.2 × 10⁻⁵ for network participation. With 12.5% protein and a 7.5% reference loading the proxy only becomes positive when aggregation exceeds 60% of protein. This explains the late response relative to the reported modulus crossover. The approximate three-degree separation compares two different markers. Calling it a calibrated gel-point error would require a physical mapping to storage and loss moduli. A threshold used for joining parcels is a third quantity. The [earlier yolk discrepancy](../../engine/docs/material-state.md) concerned a different formulation and experimental history and remains unresolved.

### Reproduction

From the source root, with JDK 21 and Bash, use a fresh scratch directory. The recorded run used OpenJDK 21.0.13.1. On Windows use the platform classpath separator.

```sh
out=$(mktemp -d)
core=engine/core/src/main
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$out" \
  "$core"/java/org/gastronomica/*.java stir/science/ProteinProbe.java
java -cp "$out:$core/resources" org.gastronomica.ProteinProbe > "$out/ProteinProbe.csv"
cmp "$out/ProteinProbe.csv" stir/science/ProteinProbe.csv
```

The program checks bounds, unchanged mass and the analytical holds on every run. `ramp` rows occur on integer-degree boundaries. `firstNetwork` marks the first positive network for each ramp. `afterRampHold` follows the ten-minute hold. `hold` rows are independent four-minute tests. Times are seconds, temperatures °C and all four response columns are dimensionless fractions or indices.

## Measurements needed for validation

1. Characterise unheated material independently. Record grind distribution, free water, lipid distribution, rheometer shear history and mechanical resistance before cooking.
2. Instrument the contact surface separately. Synchronise local plate temperatures and flux, projected contact, blade pose and torque. Use stationary and heated runs without a blade to separate drying from breakage.
3. Fit parameters only on dedicated trials. Reserve complete independent replicate lots and blade paths. Measure retained food, aqueous and lipid drainage, pan residue and evaporation separately, including losses on the utensil.
4. Define a common resolution and segmentation rule before comparing model clusters to measured clumps or curds. Compare mass-weighted size distributions, contact residence, temperature spreads and component losses over time. Quantify between-lot variation and numerical sensitivity alongside prediction error.

Conceived and directed by Alex Nicholson. Research, implementation and documentation developed with substantial assistance from ChatGPT and OpenAI Codex.
