# What changes when butter meets the steak?

In the moving-slab simulation, **the steak with butter weighed 10.45 g more and its centre was 2.75 °C cooler** after 400 simulated seconds on the pan and 468 s of rest. This is a strong effect of the assumed film resistance and overlap. A real butter film could improve effective contact by displacing air. The model does not resolve gaps, local pooling, squeezing or basting. Treat this difference as a testable model prediction. **No safety or consumption assessment is possible.**

![Simulated initial contact temperatures, butter water inventory, centre temperatures and retained steak mass](../research/medium/results/profiles.svg)

[Recorded commands and observations](../research/medium/results/runs.csv) · [Numerical checks](../research/medium/results/summary.json) · [Butter comparison](#does-the-melt-curve-agree-with-measurements)

## Reproduce the runs

From the Lab project root, use Python 3.9+ and a JDK 21 on PATH or in JAVA_HOME.

```sh
python3 tools/medium.py --out build/medium
```

The [driver](../tools/medium.py) compiles the Java station and a [public API probe](../research/medium/ButterProbe.java) into a temporary directory against the shipped Core jar. Use `--jar PATH` to test another compatible build. No native application, rendering, Gradle, network or Python packages are needed. The simulation runs in Java. Python supplies actions, checks outputs and draws the figure. The summary records the jar digest and the digest of the frozen material comparison plan.

Each CSV row contains the worker command and resulting state. Replay the command column in order within any case. Instants such as addition, turn and rest have separate before and after rows at the same time. Observations are every second for the first 40 s and for 40 s after delayed addition. Other intervals are at most 10 s. The figure connects observations directly. The near-face values are averages of material cells A and B, which retain their ordering through a turn. The centre is interpolated at half current thickness in the first column. Only the two-zone model has a separate rim centre. Blank medium fields denote absence. Food masses use grams, medium masses use kilograms, energy uses joules, geometric measures use SI units and temperature uses °C. Values are rounded to 12 significant digits in CSV. Residual checks precede rounding.

## Matched interventions

The dry and 15 g cold-butter pairs share the [steak232 history](../research/protocols.json). Each sample is 28 mm thick and initially 296.8 g at 8 °C, with 40 cells per column, 100 cm² initial contact area and sample seed 38452. The 232 °C pan reservoir uses nominal contact conductance 410 W/(m² K). Ambient temperature is 22 °C. Turn at 260 s, move to the resting board at 400 s and stop at 868 s. The dry control has no resolved pan liquid and exports its drip. The moving and rim cases use half water-volume contraction with isotropic global scaling. Butter added at zero starts at 4 °C except where specified. The delayed case receives cold butter at 180 s.

| Case | Steak mass at 400 s (g) | Centre at 400 s (°C) | Steak mass at 868 s (g) | Centre at 868 s (°C) |
|---|---:|---:|---:|---:|
| Fixed, dry | 278.17 | 28.49 | 275.91 | 38.78 |
| Fixed, butter | 285.64 | 25.87 | 281.21 | 36.39 |
| Moving, dry | 271.38 | 28.62 | 269.26 | 39.08 |
| Moving, butter | 284.65 | 25.62 | 279.71 | 36.32 |
| Moving, butter at 25 °C | 284.68 | 25.52 | 279.73 | 36.25 |
| Moving, delayed addition | 279.37 | 27.25 | 275.07 | 37.46 |
| Disk and rim, dry | 271.42 | 28.67 | 269.33 | 38.90 |
| Disk and rim, butter | 284.69 | 25.69 | 279.74 | 36.21 |

### Where the heat went

The 15 g block starts with 12.165 g fat, 2.685 g water and 0.150 g other solids. At 4 °C the phase law already assigns 4.679 g to liquid fat. Initially this is held within the block. The spread film starts empty. At 5 s the moving case has 2.986 g solid fat and 7.312 g liquid fat in the film. The medium has received 877 J from the pan **and 152 J from the steak**, even with the pan hot. This second term reflects a temporarily hotter food face in contact with the cooler film. Its cumulative sign reverses by 10 s. The reservoir has no finite thermal inertia, so no pan cooling is predicted.

The model first reports zero solid fat at 7 s, compared with 3 s for the initially warmer butter. By 26 s the initially added butter water is gone. Contact drip can still flash into vapour. By removal at 400 s the medium has received 3.878 g of contact water, exported 6.563 g of vapour and delivered a net 54.99 kJ to food. With the steak off the pan, this transfer and collection stop. Butter left in the hot pan reaches 223.9 °C and a degradation index of 0.89 by 868 s. This dimensionless index has no calibration as a measure of carbonisation, oxidation products or lost lipid.

In the moving calculation, the wet path reaches full nominal coverage by 6 s. Its 1 mm assumed layer and 0.17 W/(m K) conductivity give an effective conductance of about 186 W/(m² K) from film midpoint to food surface, before half-cell resistance. This follows from `1/(1/410 + 0.0005/0.17)`. The film can also be much cooler than the pan. Total food boundary input by 400 s falls from 99.97 kJ dry to 56.99 kJ with butter. The initial-contact cell browning index falls from 0.152 to roughly 0.00003. Such pronounced suppression deserves investigation. The full-overlap assumption, well-mixed block, rapid release and the extrapolation of chemistry to very dry surfaces are all uncertain. Steak lipid stays in the tissue. The retained steak mass difference reflects water balance alone.

### Additional controls

* The staged trial applies 20, 60, 110 and 232 °C at 0, 60, 120 and 180 s. At 60 s the butter is 13.72 °C with 5.21 g solid lipid left. At 80 s it is 41.60 °C with all fat molten. It follows the same turn and removal, ending at 500 s.
* The endpoint trials vary nominal contact conductance between 0 and 1200 W/(m² K), turn at 60 s and rest from 120 to 180 s. With contact disabled, no medium heat enters the steak. Air-side exchange and slight condensation remain possible. Final centres are 8.05 and 12.15 °C respectively.
* Contact conductance is a heat flux coefficient. Mechanical pressure, ambient pressure and humidity cannot be varied through these station commands. Food vapour films use 1200 Pa external partial pressure. The medium uses a separate assumed 50% relative humidity in its air-drying calculation. These conventions can imply different atmospheric conditions. A shared vapour boundary and measured contact area are priorities for follow-up.

## Conservation and regression

The driver checks both ledgers and reconstructs the combined balance from distinct terms. For these steak inputs there is no vented fermentation gas. Convert grams to kilograms before combining. Use the cumulative medium inputs starting at the actual addition time. Absent medium terms contribute zero.

```text
uncollected drip = food drip − medium drip
external heat = food heat − medium heat to food + medium pan heat + medium air heat

current food + current medium mass
  = initial food + added butter + food condensation
    − food evaporation − medium evaporation − uncollected drip

food stored energy + medium enthalpy
  = initial food energy + added butter enthalpy + external heat + food conversion
    − food vapour energy − medium vapour energy − food gas energy − uncollected drip energy
```

The captured drip and heat transfer between food and film cancel internally. Across 1,433 snapshots the largest absolute discrepancies were 1.61 × 10⁻¹⁵ kg or less and 1.11 × 10⁻⁸ J or less, within the 10⁻¹¹ kg and 10⁻⁵ J checks. This verifies arithmetic closure under model assumptions. The method omits chemical enthalpies, deformation work and volatile lipid products.

The script compared 261 dry observations against the earlier [station output](../research/results/observations.csv), covering mass, centre temperature, evaporation, drip, stored energy and heat. Each matched within 10⁻⁸ relative or absolute tolerance in the recorded units. It also checks unchanged pre-addition history, liquid and solid subsets, water and lactose inventories, zero coupling during rest, and exact restoration and one-step replay of the complete snapshot at each butter trial's turn. Early testing exposed a floating-point inconsistency between release and temperature in the first second. The release update now tracks the maximum of the intermediate and recovered temperatures. These runs use the corrected build.

## Does the melt curve agree with measurements?

The [local plan](../research/medium/butter-protocol.md) recorded both curves, their conditional predictions, prior source exclusions and the error measure before searching for the comparison. There is no external preregistration. A manual figure lacked numerical measurements, the modified-fat review lacked a directly usable control table and the Gerlei study was already development evidence. The first usable tabulated control was [Piispa, Hornyak and Kozakiewicz, US20210307348A1, Example 5, Table 5](https://patents.google.com/patent/US20210307348A1/en). This is an industrial patent disclosure using NMR on unstabilised fat under ISO 8292-1. No replicate uncertainty was given for the butter control.

The comparison used percentages of **lipid** in the solid phase. The generic 12 K interval belongs to the bulk observer and the 52 K interval to the medium law. The probe initialises both directly at each temperature without simulating storage. Both curves reach zero at 36 °C. The medium reduced the mean absolute deviation in this historical test but overestimated every nonzero NMR measurement.

An exploratory comparison with [Keskin Çavdar (2022), Table 3](https://doi.org/10.15237/gida.GD21121) investigated differential scanning calorimetry on marketed butter oils. Here the medium **underestimated** solid fat at the two coldest test temperatures. The table's mean row differs from a value in the narrative. The original analysis used the mean row for every temperature. Product composition varied substantially and may include atypical formulations. Keep this assay separate from the primary NMR results.

[Panchal et al. (2021), Tables 1–2](https://doi.org/10.3390/foods10051140) also report storage-dependent dry-basis solid-fat estimates. The model lacks this ageing dependence. The dry-basis assay was excluded from scoring. No parameters were fitted to these comparisons. They test only a conditional phase fraction. Heating rates, contact, release, evaporation, browning, steak mass and centre temperatures still require controlled paired experiments.

### Optional local comparison

The external tables and their pointwise errors are excluded. If authorised to use these sources, create separate CSVs outside the checkout with columns `temperatureC,solidFatPercent`. For the five NMR points use the unstabilised butter control. For the four calorimetric temperatures use the mean row. Enter percentages of lipid, with one row per temperature. From the Lab root run

```sh
python3 tools/medium.py --reference /path/to/your/nmr.csv --market /path/to/your/calorimetry.csv --out build/private-comparison
```

Either input can be omitted. The script checks that both predicted curves match the frozen laws at each input temperature. It adds unweighted mean absolute errors in percentage points to the local summary for each supplied assay. Keep this output private. The public summary covers only simulation and conservation.
