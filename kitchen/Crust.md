# Capillary entry into a fried shell

**Result.** A connected, wetting path can draw oil into a gas-filled structure. A fixed shell with constant oil properties fails to account for the observed differences between frying histories. Even the direction of a change in oil volume fraction can be misleading when the sample shrinks. Keep the failed comparison as a test for candidate extensions.

## Independent comparison

[Crust.java](Crust.java) runs the experimental Core [OilTransfer](../engine/core/src/main/java/org/gastronomica/oil/OilTransfer.java) against the [18 external observations](observations.csv). The measurements are from Ujjwal Verma with Isabella Riley, [Source data v3](https://doi.org/10.5281/zenodo.14900225), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), recalculated as replicate summaries. See [evidence, extraction and parameter sources](lipid-evidence.md). Keep this credit with derived results.

No parameter was estimated by minimising errors. The observations were visible when designing the test. This is a retrospective challenge using other researchers' data. It does not validate a kitchen, an egg, a potato or a Yorkshire pudding.

### What is being tested

Assume an initially oil-free, rigid, gas-vented cylindrical shell after removal from the bath. Its outer radius R = 2.75 mm comes from the inside of the experimental holder. Its nominal thickness d = 0.50 mm follows the authors' image-analysis region. Use H = 1 mm as a reporting length along the cylinder. End faces are omitted. For a wetted fraction f use a planar slab with area A = f π (2R − d) H. Its volume equals the wetted fraction of the annulus. This preserves storage, while replacing the variation in resistance with radius by a constant-area approximation. An external supply of volume A h is available locally. The Core donor account represents this reservoir. Neither the supplied depth h nor its access to the specimen was measured. This test isolates entry and excludes drainage and film deposition.

For connected storage fraction φ and penetration x, the predicted CT observable is 100 φ A x / (π R² H). This counts intruded oil alone. Do not count the remaining donor as specimen volume. Neither the observed oil fraction nor total observed porosity enters the flow solve. The [experimental protocol](https://pmc.ncbi.nlm.nih.gov/articles/PMC11911452/) used deformable wheat dough in a perforated holder. Initial filling, oil in the first 8 s, pressure and wetted area remain uncertain.

For the single layer with zero external pressure difference, use the following independent integration check, in SI units.

```text
pressure = max(0, 2 γ cos(θ) / r)
x(t) = min(d, h/φ, sqrt(2 K pressure t / (φ μ)))
```

The contact angle is taken through the oil. Gas can leave freely. The pressure formula neglects liquid backpressure, changing pore pressure, viscous gas resistance and gravity. The analytical test checks front position, mass and volume fraction at every sampling time. The isothermal experiment has zero enthalpy datum and makes no thermal prediction.

### Declared tests

All three prior bath temperatures receive the same hydraulic scenario. This is a null test for the missing dependence on prior processing. The labels 180, 150 and 120 °C refer to earlier frying, not measured oil temperatures during cooling.

* `lowK` uses K = 2 × 10⁻¹⁵ m², φ = 0.30, f = 1, d = 0.50 mm, h = 0.50 mm, r = 10 µm, θ = 60°. The permeability scale comes from high-pressure potato measurements. Storage, coverage, supply, throat radius and contact angle are sensitivity assumptions. The chosen radius falls within a size class of measured potato pores, which does not identify a wheat throat.
* Hold sunflower viscosity at 6.57 mPa s and use canola oil–air tension of 26.5 mN/m, both at 120 °C. A canola reference density of 854 kg/m³ converts volumes to masses and cancels from volume fractions. The 80 and 140 °C property alternatives vary viscosity and tension together at fixed reference density. The alternate instrument gives 25.3 mN/m at 120 °C.
* `blocked` has zero permeability. `straight` has perfect wetting and K = φ r²/8 (parallel circular tubes). `highK` tests 12 × 10⁻¹⁵ m². Other perturbations restrict coverage to 20% or supply to 50 µm, vary shell thickness from 0.25 to 1.00 mm or storage from 0.10 to 0.60, or change the throat radius (5, 50 µm) or angle (0°, 85°, 105°). Varying radius at fixed K tests entry pressure alone. No setting is a fitted material coefficient or confidence interval.

## Results

Scores use unweighted errors against six time-point means per temperature. The signed changes are in percentage points of sample volume from 8 to 63 s after removal. The low-permeability scenario goes from 4.11% to 9.92% in every group. The ideal straight tubes fill in 0.0124 s, giving 9.92% even at the first measurement. Report all cases together, including the blocked limit.

| Earlier bath | Observed change | lowK change | lowK bias | lowK RMSE | Straight RMSE | Blocked RMSE |
|---|---:|---:|---:|---:|---:|---:|
| 180 °C | +9.95 | +5.80 | −0.97 | 2.33 | 3.86 | 9.64 |
| 150 °C | +4.08 | +5.80 | −3.04 | 3.15 | 1.77 | 11.06 |
| 120 °C | +0.13 | +5.80 | +6.75 | 7.06 | 8.74 | 1.18 |

**A useful failure independent of the chosen permeability.** For any fixed, initially empty, uniform patch above with positive entry, the ratio of oil shares at 63 and 8 s cannot exceed √(63/8) = 2.81. Finite supply and finite thickness can only reduce the ratio. The ratio of observed means after the 180 °C fry is 3.22. That discrepancy warrants a test of changing access or a delayed start. It cannot establish either mechanism because early dispersion was large, there were just three replicates and volume was not fixed. The small decreases in mean share between some consecutive observations are also beyond this irreversible model.

At 63 s, exposure only at the openings predicts 1.98%, a 50 µm source gives 3.31%, and the more porous shell reaches 16.33%. Uncertain access and capacity therefore overwhelm fine distinctions between surface-tension instruments. The low permeability and non-wetting limits are distinct mechanisms even when little oil is observed. Separately measure donor-to-surface transfer, permeability, pressure, changing volume and connectivity before interpreting any one curve mechanistically.

## Reproduce

From this research checkout with JDK 21 and a local copy of the released Core 0.10.0 JAR, run in a POSIX shell. The source classes come first on the class path. Output stays outside the source tree.

```sh
BASE=/path/to/gastronomica-0.10.0.jar
OUT=$(mktemp -d)
javac --release 21 -cp "$BASE" -d "$OUT" \
  engine/core/src/main/java/org/gastronomica/oil/OilTransfer.java \
  engine/core/src/main/java/org/gastronomica/oil/Withdrawal.java kitchen/Crust.java
java -cp "$OUT:$BASE" Crust kitchen/observations.csv > "$OUT/traces.csv" 2> "$OUT/summary.csv"
wc -l "$OUT"/*.csv
```

Expect 325 trace lines and 55 summary lines including headers. For Windows use a semicolon between the two class path entries. The client checks the observation digest at startup. The inspected Core JAR SHA-256 was `228d83e6546a74bcfe06cbf545d223d609acf106a1892d384dd28b7e1ff6db1e`. Local reference digests are `990ef8e8336ff6eb5da0c3a2636b483f4e04fa906e58d7218923bf09956d5b47` for traces and `f993acffd89ac514257d671c7a7a5472b5c50e4a60d76043c64bb07881be9c1e` for the summary. This test is experimental and cannot assess food safety.
