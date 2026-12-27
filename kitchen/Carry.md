# What does the next load inherit?

**Baseline control, Core 0.10.0.** Reusing a hot, coated plate changed how much heat a second specimen received. At the same steel temperature, the effect was substantial with an added fat-rich charge and small with only tissue liquid. The second specimen acquired zero fat in every run. This distinguishes thermal contact from material uptake.

## Reproduce

Use Java 21 and the [released Core JAR](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/gastronomica-0.10.0.jar) with SHA-256 `228d83e6546a74bcfe06cbf545d223d609acf106a1892d384dd28b7e1ff6db1e`. From this directory, with the JAR in the current directory, run [Carry.java](Carry.java) as a Java source file.

```sh
java -cp gastronomica-0.10.0.jar Carry.java > carry.csv
shasum -a 256 carry.csv
```

Two runs on Apple Silicon with Homebrew OpenJDK 21.0.13.1 produced the same 36-row CSV, SHA-256 `bced7c0afd545986bd5a5df079797acc36b555391aa191c40f18e892b13bb196` (UTF-8, LF). Compare numerical fields on platforms with different line endings. The driver coordinates released objects at common elapsed times. Its explicit branches do not implement a general kitchen scheduler.

## Protocol

Use the [finite pan scenario](../engine/docs/pan-lifecycle.md) with three independent plates, each 0.040 m², 700 J/K, 900 W power limit, 2.5 W/K loss. All start at 22 °C. The room remains at 22 °C. Exposed slab faces use 10 W/(m² K), emissivity 0.9, mass exchange speed 0.008 m/s and water vapour pressure 1,200 Pa. The [receiver](../engine/docs/pool.md) and [added film](../engine/docs/medium.md) keep their own prescribed humidity assumptions. Fixed geometry, zero gap, dry contact 310 W/(m² K), default transport. All quantities are prescribed model inputs.

| Clock | Operation |
|---|---|
| 0 s | Heat A and B toward 180 °C. Hold unused C at 22 °C. |
| 180 s | In one series add 15 g of the Core butter charge at 4 °C to A. Omit it in a second series. |
| 225 s | Introduce a 40 g catalogue beef slab at 8 °C to A. Use the muscle moisture law and default lipid outlet. |
| 345 s | Lift the slab. Continue cooling it in air on both faces with liquid outlets closed for the remaining 90 s. Keep all plates running. |
| 375 s | Set C to 180 °C. Restore separate snapshots of all plates and both loads for each arm. Place a new 40 g probe at 8 °C on A, B or C. |
| 435 s | Compare contact heat, heat-capacity-weighted mean temperature and remaining mass of the probe after 60 s. |

Both slabs are 4 mm thick with area 0.010 m². The synthetic probe contains 80% water and 20% starch by mass. Its default moisture law has zero liquid permeability. The probe tests the boundary without a lipid outlet or a claim to reproduce a specific vegetable. The CSV columns beginning with `A_` always describe plate A at 375 s, including runs in which the probe goes elsewhere.

## Results and limitations

At 0.125 s and 64 cells through each slab, both preheated plates began the second exposure at 180 °C and finished there. The initially cold plate finished at 86.25 °C. The dry controls gave identical displayed probe results in both series.

| Receiving surface | Contact heat (J) | Probe mean (°C) | Probe mass (g) |
|---|---:|---:|---:|
| A with charge and exudate | 7,237.19 | 56.293 | 39.931 |
| A with exudate alone | 15,123.02 | 76.734 | 37.892 |
| B hot and dry | 15,141.35 | 76.746 | 37.885 |
| C initially cold and dry | 3,966.00 | 35.322 | 39.984 |

A retained 12.315 g of added medium, 0.044879 g of drained lipid and 0.436274 g of receiver water in the charged series. Without a charge, it retained 0.065070 g lipid and 0.013923 g water. Compare A against B **within each series**. Adding fat before the first exposure changes that exposure as well. The model replaces part of the dry contact path with a film path whose conductance decreases with film thickness. The large difference cannot be ascribed to rendered tissue fat alone. This experiment includes no absorption from the film, transfer of adhering solids, scraping, dissolution or flavour calculation.

**Sensitivity.** At 16 cells, decreasing the interval from 1 to 0.5, 0.25 and 0.125 s gave charged A means of 56.555, 56.336, 56.226 and 56.239 °C. The change reversed sign at the last refinement. At 0.125 s, increasing the cell count from 16 to 32 to 64 moved the uncharged receiver water from 0.05223 to 0.02921 to 0.01392 g. The exudate-only A minus B temperature contrast was −0.00655, −0.01145 and −0.01203 °C. The weak effect is smaller than the changes in the individual temperatures under refinement. The drainage prediction remains sensitive to resolution. Neither physical accuracy nor convergence has been established.

**Checks.** Every time step checks plate and load ages, input masses, tissue lipid recovery, zero fat in the probe and the released whole-plate balance including removed loads. Each load remains assigned to one plate ledger. The largest absolute residuals across all steps and plates were 1.29 × 10⁻¹⁵ kg and 4.94 × 10⁻⁹ J at reported precision, below 10⁻¹¹ kg and 10⁻⁵ J limits. The removed load's final checkpoint was byte-identical across the three receiving-plate choices for each common history. There were no rejected runs. These checks cannot establish the accuracy of film coverage, drainage or heat transfer. The next physical comparison needs independently measured residual water and lipid, footprint, plate and film temperature, and probe temperature history.

Experimental research software. No food safety or suitability for consumption assessment.
