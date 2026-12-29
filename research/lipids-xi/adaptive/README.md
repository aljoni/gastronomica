# A moving octree for **recording** a volume

The same calculation can be easy to summarise for temperature and difficult to summarise for material provenance. Here an adaptive summary passes four specified RMS tests. Reusing its reconstructed cell means as a new state would still distort the instantaneous face fluxes by **44%** on average. Keep the full checkpoint for branching.

This is a post-processing experiment on recorded [Column](../volume/Column.java) states, independent of the Java implementation. The volume solver stays on its uniform grid. Nothing here accelerates the physical calculation or validates the imposed pore law. Each tree is built from that second's original fine fields. Coarsening never feeds the next numerical step.

## Repeat

Run a Python environment with NumPy (tested on Python 3.12.16 and NumPy 2.3.5). No scientific data downloads or graphics dependencies. From this directory, run the unit tests, then point `CLASSES` to the existing compiled volume benchmark and use fresh paths for the generated records. The raw samples occupy about 28 MiB plus CSV. The Java writer also checks its working reserve.

```sh
python3 -IB test_adaptive.py -v
export OPENBLAS_NUM_THREADS=1
: "${CLASSES:?set CLASSES to the compiled volume classpath}"
for n in 16 32
do
    java -Xmx256m -Djava.awt.headless=true -cp "$CLASSES" \
        org.gastronomica.research.Column "$n" 32 32 16 48 32 0.8 "record$n" > "record$n.csv"
done
python3 -IB test_adaptive.py --records record16 record32
python3 -IB restrict.py record32 --n 32
python3 -IB compare.py record16 record32
python3 -IB restrict.py record32 --n 32 --goals .0075 .0075 .015 .0075
```

Use a fresh working directory or a fresh prefix for both CSV and record directories to avoid replacing old logs. The tests compare every generated metric with [16³](result16.json), [32³](result32.json) and [paired](paired.json) references. File sizes and counts compare exactly. Summary comparisons use 10⁻⁸ relative tolerance or 10⁻¹⁰ absolute for small summary values. The internal conservation tests are tighter. A different floating-point reduction or different tie breaking may change the partition, so investigate any mismatch against the raw inputs.

## What the bytes mean

* This specific experiment is a 32 mm cube of stationary vented scaffold with one oil and two origin labels. Porosity 0.6, density 916.4 kg/m³, specific heat 2179 J/(kg K), matrix heat capacity 800 kJ/(m³ K), bath 48 °C, initial 32 °C. A 32° tilt at heading 32° reverses at 16 s. Samples 0 through 32 s include the changed gravity at t = 16. The permeability and pressure law are research assumptions. See the volume documentation for their limits.
* Input is x fastest, three big-endian binary64 values per cell, fractions a, b and temperature T in °C. Write s = a+b, d = cell pitch, m = ρφd³ and C = matrix capacity per cell + m s cp. Morton order interleaves xyz bits, x least significant. The full logical payload is encoded and read back in memory. Each leaf has a big-endian unsigned 32-bit breadth-first node number (root 0, eight children 8i+1 through 8i+8) and ten big-endian binary64 sums. Leaves are ordered by the start of their Morton interval. These 84-byte records are benchmark payloads, without checksums, frame headers or compression. No standalone container is proposed.
* In order the ten moments are Σma and Σmb in kg, ΣC(T−30 °C) in J, Σ½φd³K s² in J with K = 120 Pa, three Σms **x** components in kg m at actual cell centres, Σd²s and Σd²s(T−30 °C) on the basal layer in m² and m² K, then Σm min(a,b) in kg. The latter is a diagnostic of local overlap of origin fractions. It carries no molecular mixing interpretation. Contact is the model's basal occupancy proxy.
* With these sums we recover gravitational potential for any specified uniform acceleration, including the instantaneous tilt work. We also recover **sampled** wall power as [18 K × area − basal temperature moment] / [1/contact + d/(2 conductivity)], using contact = 120 W/(m² K) and conductivity = 0.16 W/(m K). Cumulative heat between samples and all stepwise histories require the original solver ledger. Reconstructed piecewise constant fields use mean label fractions and capacity-weighted T. The displayed basal field uses an independent basal mean. Global integrals are available directly from the moments.
* The difference between stored pressure energy and that computed at leaf-mean occupancy is ½φd³K Σ(s−mean s)². It is retained in the second moment. Evaluating gravity at leaf centres discards a different term. Distributing the values evenly also usually raises apparent label overlap. These modelling losses do not excuse imbalances. Check coverage, positivity, centroid, overlap, wall and pressure bounds on decode. Compare all ten moment sums with the tree root to 2 × 10⁻¹² relative plus 10⁻²⁶ absolute and check the independent source ledger. On the 32³ run, maximum discrepancies in A, B, sensible, pressure and basal area were respectively 3.91 × 10⁻¹⁷ kg, 5.1 × 10⁻¹⁸ kg, 2.77 × 10⁻¹² J, 4.46 × 10⁻¹⁸ J and 7.59 × 10⁻¹⁹ m² or smaller.

## How the decision is made

Compute four weighted sums of squared deviations in each candidate node, by merging its children. Use unit weights for both origin fractions, C for temperature and unit weights on the bottom plane only for the basal fraction. Divide each sum by its whole-domain weight and squared RMS target. Default targets are 0.015 of the local pore volume for each origin, 0.03 K for T and 0.015 occupancy for the bottom plane. These are **user-selected recording tolerances**, without a physical accuracy guarantee.

Rank by temperature score alone or by sum of all four. A parent contains at least the unresolved error of any child. Stable breadth-first tie breaking gives nested splits. Uniform uses only breadth-first order. A budget of 1 + 7k leaves permits k splits. Target mode stops at the first prefix of the joint ordering meeting **all** limits, then checks them on the decoded approximation. It is a greedy order with no claim of optimality. Cell counts are configurable dyadic for this comparison. The chosen integer encoding bounds this prototype. Computational grids with other dimensions, such as 24³, remain available in the volume study.

### Equal payload on 32³

Means over 33 snapshots. Each TV is half the sum of absolute errors in that origin's mass divided by its own total. RMS values are averaged over snapshots. The restart diagnostic compares every positive-axis interior face evaluated on the reconstructed **fine** field with the original instantaneous flux, including viscosity, gravity and mobility. It reports the sum of absolute errors divided by the sum of absolute original fluxes. No further steps are taken.

| Leaves | Criterion | TV A | TV B | T RMS, K | Basal RMS | Restart flux error |
|---:|---|---:|---:|---:|---:|---:|
| 512 | Uniform | 9.96% | 10.68% | 0.23977 | 0.01895 | 69.6% |
| 512 | Heat | 19.94% | 25.13% | 0.14593 | 0.01373 | 83.4% |
| 512 | Joint | 11.86% | 14.80% | 0.14988 | 0.01397 | 73.9% |
| 4096 | Uniform | 4.69% | 5.02% | 0.13884 | 0.00867 | 46.5% |
| 4096 | Heat | 13.09% | 18.70% | 0.00498 | 0.00008 | 57.1% |
| 4096 | Joint | 4.39% | 5.48% | 0.01310 | 0.00108 | 38.4% |

Uniform beats joint on origin B at both budgets. Heat beats joint on temperature while spending detail away from many material gradients. No single tested partition wins everywhere.

### Changing the tolerances

| Goal setting on 32³ | Leaf range | All payloads, bytes | TV A | TV B | T RMS, K | Restart flux error |
|---|---:|---:|---:|---:|---:|---:|
| Default | 218–5405 | 8,028,972 | 5.61% | 7.25% | 0.01981 | 44.2% |
| Halved targets | 218–11404 | 18,143,160 | 2.78% | 3.73% | 0.00509 | 27.0% |
| Original triples | 32768 | 25,952,256 | 0 | 0 | 0 | 0 |

At default settings 10.3% of leaves on average have a different node identity from the preceding frame. Every frame passes all four limits. The largest measured RMS values are 0.014998, 0.014318, 0.029992 K and 0.009396 respectively. A naive restart from the default reconstructed values loses about 1.14% of pressure energy on average, shifts apparent wall power by up to 0.00594 W and adds up to 12.92 mg apparent overlap. A separate 2³ checkerboard counterexample in the tests has *identical* ten moments up to rounding under rotation but different face fluxes. More integral bookkeeping alone cannot reconstruct face links.

### Check against another calculation

Sum the separately computed 32³ solution into 16³ material blocks, using integrated mass per origin and sensible energy. Reconstruct each block temperature with its own actual capacity. Compared with that reference, the separate 16³ run differs on average by 3.15% TV A, 4.07% TV B and 0.0750 K weighted RMS. Repeating the same aggregation on default **recorded** 32³ means versus the complete 32³ data gives 3.45%, 4.99% and 0.00195 K. Recording error in the source maps can exceed the observed grid difference even though temperature compression contributes very little. Two discretisations cannot establish convergence to physical truth. The volume study assesses timestep and solver sensitivity separately.

### Resource limits

One local verification run took 0.36 s for 16³ and 1.44 s for 32³, including all seven policies, actual round trips in memory, reference comparisons inside the experiment and flux diagnostics. Peak process RSS at those points was about 40.6 and 71.6 MB respectively. These are post-processing measurements. A 32³ snapshot builds 37,449 logical nodes. Building statistics is linear in cell count, ranking at most O(N log N). One full frame and hierarchy must fit in memory. The 16³ 4096-leaf control costs **more** than the raw triples. Use uncompressed original states for restart, or for fields where the recording tolerance visibly affects the question. A future restart scheme needs an independently checked conservative face operator and a transfer test over resumed histories.
