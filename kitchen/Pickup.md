# Does retained fat enter the second load?

**A weight gain alone cannot answer this question.** In the blocked and connected trials, the second load carries exactly the same total oil. Its location differs. These are alternative hydraulic scenarios at separation from a simulated plate. No food measurements establish which one applies.

## Branch point

[Pickup.java](Pickup.java) replays the retained plate from [Carry](Carry.md) at 0.125 s steps, including the checkpoint at 375 s. The second specimen starts at 8 °C, 40 g, 80% water and 20% starch. At 435 s it leaves the plate after 60 s of contact. Its native and acquired fat inventories are both zero at this instant. The other plates are independent. At 16, 32 and 64 cells the probe mass, mean temperature and cumulative contact heat agree with all six retained-plate rows at Carry's printed precision. No changes to Carry or its recording are needed.

Use the initial and final probe profiles and the actual **simulated** lipid mass, temperature and modelled area at separation. Two different heating histories give two different donors.

* **Rendered** uses only the receiver. Its residual water has evaporated. The oil area is the 0.010 m² slab footprint times the pool's zero-gap wet fraction.
* **Butter** uses the fully liquid fat in the added charge. The receiver still contains water and rendered fat. Leave both on the pan and subtract their overlap from the combined wet area. The butter solids also remain. Fat enthalpy per kilogram includes 2010 T J/kg at T in °C and the charge's fusion increment of 75,000 × 36/52 J/kg relative to 0 °C. The driver checks this split against the charge energy.

| Selected donor, 64 cells | Donor mg | Donor °C | Wet mm² | Probe g | Mean °C | Contact J |
|---|---:|---:|---:|---:|---:|---:|
| Rendered | 65.070 | 165.99 | 35.17 | 37.8924 | 76.734 | 15123.02 |
| Butter | 12165 | 148.72 | 9905.53 | 39.9307 | 56.293 | 7237.19 |

## Test assumptions

[OilTransfer.Patch](../engine/core/src/main/java/org/gastronomica/oil/OilTransfer.java) treats the separated oil inventory as a finite supply. Use common hydraulic properties to isolate the effects of the two histories. At 160 °C [Sahasrabudhe et al.](https://doi.org/10.1080/10942912.2017.1360905) measured canola oil density 829.1 kg/m³, viscosity 3.7 mPa s and oil–air tension 24.6 mN/m. These serve as fixed analogues for both fats. Carry supplies the wet footprint under its own density conventions. The new density converts the retained and pore volumes to mass. No refitting was performed.

Assume fully filled, vented exterior pits of radius 100 µm and depth 100 µm on a square 400 µm pitch. At a through-oil angle of 60°, suction exceeds the gravitational head, giving an equivalent coating depth of π/16 × 100 µm. At lift, debit this coat from the donor once. Only the coat feeds subsequent entry. No replenishment, drainage or cooling occurs. The oil retains its source enthalpy. The rest clock advances hydraulics alone. It omits heat equilibration, surface energy, mechanical dissipation and changing material properties.

Estimate each pan-facing cell's available volume from positive water loss divided by 997 kg/m³, less any shrinkage, capped at final pore volume. Stop at the first closed cell. The CSV gives this geometric capacity as `space_mg` even for a blocked path. Assume this space is connected to vented gas for the connected case. Neither local water loss nor porosity proves that assumption. A common 10 µm inlet radius and 60° angle give 2460 Pa suction, reduced by 246 Pa of pit retention. The Darcy permeability scenarios of 2 and 12 × 10⁻¹⁵ m² draw their scale from [pressurised potato discs](https://experts.illinois.edu/en/publications/water-and-oil-permeability-of-poroelastic-potato-discs/) under very different conditions. Pit geometry, throat size, angles and connectivity are hypothetical. See [experimental evidence and outstanding uncertainty](lipid-evidence.md).

## Observations

Connected paths at 2 × 10⁻¹⁵ m², 64 cells. Entries are milligrams of the selected donor.

| Donor | Surface at lift | Internal at 0.1 s | Internal at 60 s | Surface at 60 s | Space capacity |
|---|---:|---:|---:|---:|---:|
| Rendered | 0.573 | 0.398 | 0.573 | 0 | 5.738 |
| Butter | 161.256 | 16.151 | 23.405 | 137.851 | 23.405 |

The first case exhausts its coating. The second fills its assumed accessible space. Both reach these limits by the 1 s sample. Increasing permeability sixfold reaches the same endpoints by 0.1 s. A zero permeability or a 105° inlet angle leaves the whole coat outside. Removing all pits eliminates pickup in this pinning-only model. Reducing pit depth tenfold limits internal oil to 0.0573 and 16.126 mg respectively. A smooth plate could also entrain liquid by other mechanisms.

With 16, 32 and 64 cells the connected 60 s internal masses are 0.483, 0.536 and 0.573 mg from rendered fat and 22.201, 23.297 and 23.405 mg from butter. Rendered front depths shift from 36 to 27 to 25 µm. These lie **within the first cell**, whose finest thickness is 62.5 µm. The analytical hydraulic front traverses a spatially averaged layer. Its depth is sensitive to unresolved surface gradients. These runs establish neither convergence nor physical validation.

## Checks and replay

The whole-plate ledger removes the taken lipid and credits the coat and interior separately. Each row represents one branch state. Never append its oil to an unchanged plate inventory. `probe_g` excludes branch oil, and `carried_J` is the associated enthalpy. Across 112 rows the maximum absolute residuals were 1.10 × 10⁻¹⁵ kg and 2.91 × 10⁻⁹ J. Additional checks compare divided and uninterrupted steps, the pit inventory, final capacity and control outcomes.

A separate synthetic water-saturated test runs silently before the probe. A 1 mm layer with area 100 mm², connected fraction 0.2 and permeability 10⁻¹³ m² holds 20 mg mobile water with a downstream outlet. Oil and water densities are 900 and 1000 kg/m³, viscosities 40 and 1 mPa s. At 20 °C a 50 mg donor faces 20 mN/m oil–water tension, radius 10 µm and angle 120°. Entry requires 2 kPa. Zero applied pressure gives no flow. Applying 4 kPa gives net drive 2 kPa. Integrating the two liquid resistances in series gives breakthrough time φ L² (μoil + μwater)/(2 k Δp) = 20.5 s. The test checks the front at 1, 10, 20.5 and 60 s, equal displaced and invaded volume, and thermal inventories. At breakthrough 18 mg of oil replaces 20 mg of discharged water. This artificial fixture tests the equation independently of the food geometry.

Run from the source root with JDK 21 and the [released JAR identified by Carry](Carry.md#reproduce) in the parent directory.

```sh
base=../gastronomica-0.10.0.jar
oil=engine/core/src/main/java/org/gastronomica/oil
mkdir -p ../pickup-bin
javac --release 21 -Xlint:all -cp "$base" -d ../pickup-bin \
  "$oil/OilTransfer.java" "$oil/Withdrawal.java" kitchen/Carry.java kitchen/Pickup.java
java -cp "../pickup-bin:$base" Pickup > ../pickup.csv
shasum -a 256 ../pickup.csv
```

On Apple Silicon, Homebrew OpenJDK 21.0.13.1, the release and local build JARs produced identical LF output with SHA-256 `3b261326eb258c76a55acce52bacd35e22e17c7c8638e16689efc4bcea9885d1`. On Windows use a semicolon classpath separator and compare parsed numbers across line endings.

Experimental research software. No food safety, consumption or nutritional assessment.
