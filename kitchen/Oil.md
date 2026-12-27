# Oil on the plate, on the surface and inside the material

**A second load can carry away part of a previous load's rendered lipid. How much reaches the interior remains unresolved.** In the connected-pore scenario the egg leaves the used plate with 0.8484 g of its 2.0740 g donor. Blocking entry while retaining an exterior coat gives 0.0938 g. These are alternative model outcomes. No egg permeability or adhesion data select between them.

## Paired experiment

[EggStudy](EggStudy.java) starts four independent histories and a supplementary 1:10 mass-ratio comparison from the [same fixture](EggFixture.md). At kitchen time 720 s each finite plate has reached 184 °C. The **same initial 48.568 g egg at 12 °C** enters each arm. Its thin white, thick white and white-supported yolk are three deforming thermal columns. The columns share the plate and donor without lateral diffusion. Native yolk lipid (4.916808 g) stays in the egg matrix, separate from all acquired oil.

Elapsed times 0–200 s use the powered plate, 25 °C exposed air and a 22 °C room. Two rows at 200 s record the instant before and after lift. The plate then cools without power while the specimen rests for 60 s in 22 °C air. The detached bacon continues to cool independently in the reference history. Each control reuses its arm's admission state. No other arm receives that inventory.

## What Core calculates

* [OilPan](../engine/core/src/main/java/org/gastronomica/OilPan.java) takes over the finite plate and one fully liquid, water-free donor. Preconditioning uses 917 kg/m³ for added oil and 925 kg/m³ for the receiver. On takeover the mass, temperature and sensible enthalpy persist. **Both** donors now use a common hot canola proxy of 829.1 kg/m³, 3.7 mPa s and 24.6 mN/m at 160 °C ([Sahasrabudhe et al.](https://doi.org/10.1080/10942912.2017.1360905)). Properties stay fixed even during cooling. Uniform random overlap means every region receives the expected wet fraction min(1, donor volume / (0.040 m² × 0.10 mm)). There is no random draw or local flow field. Changing the density and spreading convention changes the inferred geometry.
* Heat crosses dry and wet fractions in parallel. The wet path adds half a film thickness divided by 0.17 W/(m K) to the dry contact resistance of 1/250 m² K/W. The oil also exchanges heat with the plate at 250 W/(m² K). These are scenario values. Added oil carries 2010 J/(kg K) of heat capacity and equilibrates with the contact cell. Its energy enters the thermal balance even though its mass is tracked separately.
* [OilTransfer.poreKg](../engine/core/src/main/java/org/gastronomica/oil/OilTransfer.java) advances an equivalent gas-vented skin. From the pan face, sum positive local water loss divided by 997 kg/m³, less contraction, capped by current pore volume. Stop at the first closed cell or 0.50 mm depth and scale by wet fraction. This assumes newly available space is connected. For skin length L, wet area A, accessible volume V and viscosity μ, the increment to squared internal mass is 2 Δp K Δt A V ρ²/(μ L). Limit the result by donor supply and ρV. K is the lesser of 2 × 10⁻¹⁵ m² and the parallel tube limit (V/AL) r²/8. The [permeability scale](lipid-evidence.md) derives from pressurised potato tests. A hypothetical 10 µm throat and 60° through-oil angle give 2460 Pa suction.
* At lift, wetted exterior recesses (50 µm radius, 150 µm pitch, 60 µm depth, 60° angle) retain a finite coat. Their 492 Pa suction opposes further entry. Only this coat can feed subsequent uptake. Contracting capacity returns excess oil to the donor during contact or to the surface after lift. No dripping, splatter, wet-pore displacement, resolved steam pressure or chemical exchange is simulated. The [separate layered displacement test](Pickup.md) and [smooth withdrawal limit](adhesion-evidence.md) explore different boundary conditions. The [failed fried-shell comparison](Crust.md) remains relevant evidence against generalising a fixed hydraulic model.

## Results

Reference `open`, 40 cells per column, 0.125 s coupling. Donor mass and wet coverage are at admission. Matrix temperature is the heat-capacity-weighted mean just **before** lift. All remaining columns refer to 260 s. Net water loss includes cooling. Acquired oil equals exterior plus pore oil. Rounding can affect sums.

| History | Donor g | Wet % | Mean °C | Water lost g | On plate g | Exterior g | Pore g | Acquired g |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Dry | 0 | 0 | 70.35 | 10.8324 | 0 | 0 | 0 | 0 |
| Thin | 1.0000 | 30.15 | 70.39 | 10.4554 | 0.5775 | 0.0626 | 0.3600 | 0.4225 |
| Deep | 8.0000 | 100 | 70.95 | 8.0399 | 6.4012 | 0.1701 | 1.4288 | 1.5988 |
| Prior bacon | 2.0740 | 62.54 | 70.43 | 9.9384 | 1.2256 | 0.1208 | 0.7276 | 0.8484 |
| Ratio | 4.8568 | 100 | 70.79 | 8.5193 | 3.1241 | 0.2013 | 1.5314 | 1.7327 |

The larger dose did not always yield greater pickup. The ratio arm lost more water and carried more oil than the 8 g arm. Its 35.68% of supplied oil falls below the **conditional** 64–73% comparison in [the egg evidence review](egg-evidence.md). The study's denominator and drainage protocol remain unconfirmed. No coefficients were fitted to close this gap.

On the used plate, pore oil dropped from 0.7905 g at lift to 0.7276 g on the rack while the surface gained the difference. At 200 s the dome's five pure support cells averaged 99.58% set by coagulable protein, versus 11.23% in its 34 pure yolk cells. The mixed interface is excluded from both. Oil assigned to that column enters from the white side. The model cannot locate it in yolk.

### What changes the answer?

* On the used plate, heat transfer alone (`contact`) transfers no oil. Blocking pores (`pinned`) or setting a 105° throat (`nonwet`) leaves 93.84 mg outside. Suppressing entry until lift (`cool`) or imposing 5 kPa opposing pressure in contact (`pressure`) leaves the same total almost entirely inside after 60 s. Those endpoint masses cannot identify the mechanism.
* The same arm carries 0.1988 g at K = 10⁻¹⁷ m², 0.8484 g at 1.2 × 10⁻¹⁴ m², 0.3809 g with 0.10 mm access, 1.0220 g with 240 µm pits and 0.6375 g at 20 mPa s. Each change is independent. This spread is a sensitivity test, without probabilistic bounds.
* Holding preconditioning fixed, the 8 g arm carries 1.5218, 1.5988 and 1.6392 g at 20, 40 and 80 cells. At 40 cells, coupling intervals of 0.125, 0.0625 and 0.03125 s give 1.59885, 1.59919 and 1.59936 g. Depth resolution matters more here. These runs do not establish grid convergence.

## Reproduce and audit

Use JDK 21, Python 3 and the [released Core JAR](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/gastronomica-0.10.0.jar) identified in [Crust](Crust.md#reproduce). From the research source root in Bash, set `JAR` to its local path. Research classes must precede the JAR. Windows Java uses a semicolon between classpath entries.

```bash
SRC=engine/core/src/main/java/org/gastronomica
OUT=$(mktemp -d)
javac --release 21 -Xlint:all -Werror -cp "$JAR" -d "$OUT/classes" \
  "$SRC"/oil/{OilTransfer,Withdrawal}.java "$SRC/OilPan.java" \
  labs/macos/Engine/*.java kitchen/EggFixture.java kitchen/EggStudy.java
java -Xmx512m -cp "$OUT/classes:$JAR" EggStudy "$OUT/egg"
python3 -B kitchen/check_eggs.py "$OUT/egg"
(cd "$OUT/egg" && shasum -a 256 admission.csv balance.csv columns.csv earlier.csv profiles.csv summary.csv | shasum -a 256)
```

The independent rebuild with OpenJDK 21.0.13.1 reproduced all six files byte-for-byte. SHA-256 of the ordered LF checksum list above is `3ae2dffec5666c96d20a40cafa4f10f1dbd632e54adaf733d9d29b61f2ab797b`.

[The Python audit](check_eggs.py) reconstructs storage and fluxes. It subtracts the admission plate and donor from the earlier ledger once, retains the cooling bacon and adds the current plate, oil and egg. Across 3,930 one-second and lift records (`open`, `contact`, `pinned`), maximum combined errors were 3.89 × 10⁻¹⁶ kg and 1.87 × 10⁻⁹ J. Sampled donor error peaked at 1.69 × 10⁻¹⁷ kg. Only `open` exports cell profiles every 10 s and at lift. All 67 runs report three endpoints. Java's maximum substep errors were 1.13 × 10⁻¹⁵ kg, 3.13 × 10⁻⁹ J and 4.32 × 10⁻¹⁷ kg of oil or less. The CSVs allow bounds checks on all reported maxima, without full substep reconstruction.

This numerical experiment cannot assess food safety, nutrition, flavour or suitability for consumption.
