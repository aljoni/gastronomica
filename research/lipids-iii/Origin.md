# Independent check of release by source

Run from the source root with Python 3.9 or newer. Use a complete [JointStudy](JointStudy.java) output directory for version 2. The script reads only `cases.csv`, `histories.csv` and `fields.csv`. Use fresh output paths.

```sh
python3 -IB research/lipids-iii/origin-audit.py "$OUT" > sampled-origins.json
python3 -IB research/lipids-iii/origin-audit.py "$OUT" --full > origins.json
```

**Sampled check.** Verify the design, coordinates, region labels, time and record order, nonnegative inventories, temperature bounds, separate phase and water balances per source, heating curve, cumulative deliveries and bounds on their sensible energy. Recompute mean and centre temperatures, all six varying inventories plus the fixed matrix, specimen heat and lost gravitational potential from the 600 s panels. Check the thermal balance including the plate and both cups every 60 s. Independently evaluate water decay as an exponential. A residual reported by the program is checked separately from these reconstructions.

**Full check.** Solve the same discrete problem again in Python, starting from the specified material charges. Each 10 mm cube initially holds 1 g. Compute both directional thermal sums on each interior face, update stored absolute enthalpy and invert the piecewise affine segments. In g and J, H = C T − (58.79/0.59) S with S the local grams of crystalline lipid. Determine trapped and mobile stocks by survival and the complement of the source charge. Calculate the cumulative energies sent to the receivers and heat exchanged with the plate. This path uses no Java predictions as inputs. Compare all recorded numerical fields, including both energy columns, and all non-residual history columns. The program stops at a disagreement. A successful JSON includes maximum absolute errors per quantity.

An in-memory corruption test illustrates why both checks matter. The sampled check rejected a changed delay, wrong coordinate, wrong origin label, nonfinite crystal mass and changed external heat. Changing one origin's oil delivery energy at 600 s from 0.228213 to 0.1234 J remained within possible delivery temperatures. Only full reconstruction detected the change. Preserve the original file hashes as well.

## Results for the ten nominal studies

All 1,810 histories and 145,920 source rows passed. Python recomputed 41,472,000 cell steps. Comparisons are at recorded times. Maximum absolute differences were 4.27 × 10⁻¹³ K or less in local temperature, 9.27 × 10⁻¹⁴ g or less in local oil sent, 1.93 × 10⁻⁹ J or less in specimen enthalpy and 1.60 × 10⁻⁹ J or less in receiver heat content. The maximum independently summed whole-system thermal imbalance was below 1.70 × 10⁻⁹ J. The mechanical ledger is separate. These differences concern numerical reproduction. The [material hypotheses](Beef.md) remain unvalidated.

| Layout | Deposit origin oil at 3 h, g | Background origin oil at 3 h, g | Deposit share of recovered oil | Peak equivalent area / base | Peak step time, s |
|---|---:|---:|---:|---:|---:|
| Bottom layer | 40.827 | 10.450 | 79.62% | 1.5713 | 6264 |
| Top layer | 8.262 | 14.073 | 36.99% | 0.7427 | 9588 |
| Dispersed | 17.231 | 13.093 | 56.82% | 0.9809 | 8532 |
| Seam | 14.760 | 13.156 | 52.87% | 0.9107 | 8674 |

The first three share the initial charges. The seam uses a different composition. `final_sources` partitions the final fields by the initial region of each parcel. A zero receiver total has an undefined share, stored as null. Delivery energies are cumulative at entry. Later heat exchange belongs to the mixed cup as a whole.

The area ratio sums M/(ρφL) over all origins and divides by the 0.0096 m² base. The 600 s panels alone give 1.5698 at 6000 s for the bottom layer. The finer peak above uses independent 2 s step endpoints, after discharge. A ratio above one rules out interpreting the equivalent paths as non-overlapping straight vertical channels packed under this base. Smaller ratios do not establish physical accessibility either. The [fixture](Spatial.md) has independent ideal outlets. Observing the apparent source split would require independent origin tracers and recovery measurements.
