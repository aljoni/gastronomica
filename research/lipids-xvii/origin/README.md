# One thermometer reading, two different specimens

After the same final 25 °C hold, one cocoa butter preparation still absorbed **129.5 J/g** on melting. Another absorbed **54.7 J/g**. A model given only the material name and the current temperature cannot return both. Even a perfect match to one reading would leave a 74.8 J/g error on the other. These are measurements from a small calorimeter. They do not set a heating time in a pan.

[Evidence and selected inputs](register.json) · [Reproduce](compare.py) · [Calculated quantities](Reference.csv)

This is an exploratory analysis of published summaries. All outcomes were visible during study design. There is no new physical test, independent validation, transfer of coefficients into the bearing solver or extension of historical evidence limits. The 82.525 ms butter stop and chicken safeguards stand.

## Reproduce offline

From this directory, with Python 3.9 or newer and its standard library, run

```sh
python3 -IB compare.py --check
python3 -IB compare.py
python3 -IB compare.py --lipid-g 12
```

The first command checks the register structure, known synthetic exponential recovery, excluded cases and agreement with the default CSV to eight printed decimals. The second prints the CSV. The third changes only the isolated lipid mass for the survey conversion. Extra digits are for regression testing. In the CSV, pp means percentage points. Cases index sample pairs, product classes, hold temperatures in °C, or gel content in percent as described below. Scripts require no article downloads.

## How much does preparation matter?

[Declerck et al. (2021), Tables 4–5 and §2.3.1](https://www.mdpi.com/2304-8158/10/3/520) studied West African prime press cocoa butter. Their tempering protocol included a 40 h hold at 26 °C. Their two preparations differed in handling and cycling as well. Following cooling, the samples stepped through successive hour-long holds before reheating at 5 K/min. The two 25 °C groups had different crystal structures by X-ray diffraction. The authors identified β₂ in the tempered group and a mixture including β′ in the other. The measurements do not isolate which part of the history caused the difference.

An observable y depending only on present temperature and nominal material must return one number for each pair a,b. By the triangle inequality, max(|y−a|,|y−b|) ≥ |b−a|/2. The midpoint attains this lower bound. Widening the measurements by one reported ± term each gives a second floor of half the remaining distance between the intervals, or zero where they overlap. This is a sensitivity check. The intervals carry no assigned coverage probability.

| Hold | Difference in subsequent melting heat | Smallest possible worst error | Floor after widening | Difference in melting offset |
|---|---:|---:|---:|---:|
| 15 °C | 32.3 J/g | 16.15 J/g | 13.20 J/g | 8.2 K |
| 25 °C | 74.8 J/g | 37.40 J/g | 35.65 J/g | 3.5 K |

The larger heat contrast has the smaller offset contrast. The offset is an extrapolated peak metric. It cannot replace the heat integral. Different crystal forms can have different specific melting enthalpies, so a ratio of heats would also be a poor estimate of the relative crystalline mass without further evidence. Store the conditioning history, structural measurements and phase state alongside composition.

## Can measured release identify mobile liquid?

[Alvarez et al. (2021), §§2.2–2.3, 2.7 and Table 5](https://www.mdpi.com/2304-8158/10/4/793) used a dried hydroxypropyl methylcellulose network with high-oleic sunflower oil. The paper reports binding percentages from filter weight change. Define apparent loss L as 100 minus that value. Use the published percent scale, as the printed mass-ratio expression does not explicitly show the conversion. The two observations are after 2 and 24 h at room temperature. The exact temperature and relation of the weighing baseline to preceding refrigeration are unresolved. The assay includes both donor and receiver effects.

First try release of the full nominal pool at one constant rate from zero initial uptake. Fitting L(2) alone gives L(24) = 100 × [1 − (1 − L(2)/100)¹²]. The one-rate hypothesis misses in the same direction in two selected formulations.

| Gel by mass, balance cocoa butter | Reported loss at 2 h | Reported loss at 24 h | Full pool at 24 h | Smallest excess in stress test |
|---|---:|---:|---:|---:|
| 80% | 1.0% | 5.4% | 11.36% | 2.95 pp |
| 100% | 1.6% | 6.6% | 17.60% | 9.68 pp |

The stress test reduces L(2) and increases L(24) by one reported standard deviation plus half the last printed decimal on each mean. The expression increases with L(2), so this minimises the residual over that rectangle. This is a deliberately adverse variation of the inputs, without independent random sampling or a significance claim. There were just two batches and replicates within each. The 50% formulation reports 100% binding at both times with nonzero spreads. No rate is inferred from those rounded values.

Three different hypotheses reproduce both end measurements. With time t in hours, L and C on a 0–100 scale, and rates in inverse hours, they are

* **Limited accessible amount.** L(t) = C [1 − exp(−kt)]. Set x = exp(−2k). The measured ratio L(24)/L(2) fixes 1 + x + … + x¹¹, strictly increasing for 0 < x < 1. Bisection gives x, then C = L(2)/(1−x).
* **Slowing uptake.** L(t) = 100 [1 − exp(−a(t/2)ⁿ)]. Take a = −ln(1−L(2)/100). The ratio of cumulative hazards at 24 and 2 h fixes n through 12ⁿ. This empirical curve is used only between observations. With n < 1 its initial derivative would be singular.
* **Unknown prior uptake.** L(t) = 100 − (100−L₀)exp(−rt). The decline in measured retention from 2 to 24 h fixes r. Back-extrapolation gives the apparent L₀ needed to explain the pair. This tests clock sensitivity. It does not establish that uptake occurred before the clock started.

| Gel | Fitted C | Fitted L₀ | At 8 h, limited | At 8 h, slowing | At 8 h, prior uptake |
|---|---:|---:|---:|---:|---:|
| 80% | 6.12% | 0.59% | 3.12% | 2.57% | 2.22% |
| 100% | 6.89% | 1.13% | 4.50% | 3.54% | 2.99% |

**The 8 h values are competing fitted interpolations.** No 8 h observation was used. Each model spends two parameters on two means. The data alone cannot identify a releasable fraction. The CSV also checks all four mean ± SD corners for how far the first two fitted interpolations diverge. Corner values do not establish an interval for the nonlinear fits. No transfer from this paper assay to gravity flow, an intact crystal network, or a confined film is justified.

A separate [palm-kernel and soybean study by Marsh et al.](https://doi.org/10.1002/aocs.12911) found high rank association between solid fat content (SFC) and binding. Spearman r was 0.912 for centrifugation and 0.777 for paper. The assays have different eligible samples, forcing and duration. At 50% hydrogenated palm-kernel fat the authors reported no significant processing effect on SFC after 48 h, yet faster and slower cooling gave different paper retention at 22 °C. This is compatible with the earlier [Lipids XII soybean comparison](https://github.com/aljoni/gastronomica/blob/9f60cf78fa13ed436189a267385394c759fec810/research/lipids-xii/evidence/Soy.md). Bulk phase inventory alone cannot resolve network access or receiver uptake.

## How large is variation within a category?

**Same starting material, different processing.** [Sevmiş, Andiç and Oğuz (2020), Table 1](https://dergipark.org.tr/en/pub/yyutbd/article/717665) report ten household butters paired with their derived butter oils. Fat percentages span 19.76 pp across butters and 6.54 pp across oils. The paired enrichment averages 17.66 pp, with median 16.11 pp and range 12.07–31.78 pp. In every pair the contrast remains positive after shifting each mean adversely by one reported SD. Do not compare the ranges to the average as a variance decomposition. These compounds of production, composition and sampling effects cannot identify biological spread alone.

For input and output fat mass fractions b and o, with no added or newly generated fat, at most 100 b/o grams of product could be recovered per 100 g input. The ten sample-specific ceilings span **67.94–87.83 g**. Actual yields require measured losses. Equal sample masses sent for assays cannot establish those yields. Pair 5 remains in the calculation despite a dry-matter discrepancy between table and narrative. No water inventory is inferred from it. [Yokogawa et al. (2020), abstract](https://doi.org/10.11465/milk.69.146) also report different peroxide responses under continued heating and reheating of clarified material after protein removal. Preparations called ghee should carry measured composition and processing history rather than inherit an anhydrous milk-fat curve by name.

**Different products, common calorimeter programme.** For [Lapčíková et al. (2022), Table 2](https://www.mdpi.com/2304-8158/11/21/3437), take each product's highest-temperature listed heating peak. B denotes five butters, S three spreads and H two shortenings. Within-group spans are 3.14, 6.54 and 15.89 K respectively. The closest butter and spread are 10.19 K apart, but the closest butter and shortening differ by only 0.08 K, less than either reported SD. The latter depends on shortening 10, declared to contain 15% milk fat. Its tabulated peak differs from the approximate description in the text. Omit it and the closest butter-to-shortening difference becomes **15.63 K**. Keep both analyses. Product selection matters. The negative-temperature cooling peak was excluded because the authors discuss supercooled water. No universal ranking of fat categories follows.

**Animal fractions.** [Lessona et al. (2026), Table 1 and Fig. 1](https://doi.org/10.1002/mnfr.70485) measured two chicken fractions and a beef fat. The two chicken fractions differ by 2.0 pp in saturated fatty acids and 3.2 pp in tri-unsaturated triacylglycerols. The nearest chicken-to-beef gaps are 21.7 and 29.2 pp respectively. The denominators are different. The fatty-acid percentages describe individual chains while the triacylglycerol classes depend on how those chains occur together. The reported beef SFC is generally higher. The paper's caption and discussion disagree on the direction of a separate palm-blend effect. No palm correction is used. These are selected fractions, without independent population replication, tissue geometry or rendering histories.

**Milk-fat population.** [Versteeg, Logan and Müller (2016)](https://doi.org/10.3168/jds.2015-10146) report fat-basis SFC ranging from 49.9 to 66.1% at 5 °C and 14.6 to 29.6% at 20 °C. This analysis uses the aggregate results and excludes [the corrected figure](https://doi.org/10.3168/jds.2016-99-6-4997). Under the conditional interpretation of SFC as a mass fraction, 20 g of isolated lipid would give **6.78–10.02 g** and **14.08–17.08 g** respectively as liquid proxies. These endpoints belong to a survey. Joining the lowest values across temperatures could invent a sample. At 20 °C the specific site assignment for the minimum even differs within the text. No normal distribution or universal seasonal correction is inferred.

For a single instantaneous withdrawal without phase change or replenishment, use 0 ≤ escaped ≤ accessible ≤ total liquid. For cumulative histories, debit withdrawals and resolve phase change and inflows separately. The aqueous inventory of butter cannot be included in the lipid denominator. [Rønholt et al. (2012), §3.1 and Tables 2 and 4](https://doi.org/10.1016/j.foodchem.2012.05.087) report that maturing slow-cooled cream raised subsequent storage modulus from 0.30 to 0.38 MPa, while the reported SFC means shifted from 50.19 to 47.75% without significant separation. These lab emulsions contained over 26% water. Equal SFC was never established. The modulus result concerns small oscillations and does not set a drainage threshold. The earlier [non-additive blend result](https://github.com/aljoni/gastronomica/blob/9f60cf78fa13ed436189a267385394c759fec810/research/lipids-viii/phase/README.md) also precludes simple inheritance of every isolated phase curve after mixing.

## A discriminating physical comparison

Record batch and parent preparation identity with every aliquot. Keep conditioning records, phase assays, destructive tests and receiver histories linked. Future variability studies should resample complete, jointly observed batches or use an assessed joint model. Retain separately the within-batch repeatability, instrument calibration, between-batch dispersion, processing contrasts and numerical error. A new label conveys none of these.

Start with the same loaded composition on blank-corrected paper and on a separately characterised nonporous receiver. Record mass immediately before and after cold storage, at the room-temperature transfer, and during the following 24 h. Include independent samples at 8 h. The apparent prior uptake for neat gel amounts to about 11 mg per gram of fat. At 8 h the closest pair of mean hypotheses differs by about 5.5 mg per gram of fat. Establish combined blank, handling, temperature and between-batch uncertainty before selecting a discrimination threshold. If the protocol changes materially, refit on the new calibration arm before testing a withheld arm.

Use sacrificial duplicates for independent SFC, phase composition, microscopy, rheology and residual liquid. Close a balance over initial specimen, residue, collection surface and tool losses. Distinguish oil from aqueous mass and measure evaporation. Measure the splitter and actual delivered liquid at the entrance to the transparent clearance separately. Even a closed balance on a filter cannot establish source pressure, inlet access, load support or the ability to lift a specimen. Reserve new batches, new loading histories and a changed receiver for assessment before fitting. Equal responses remain informative.

## Attribution and reuse

This AI-assisted analysis selects and re-expresses small published numerical summaries in a machine-readable register. It adds paired contrasts, derived bounds, explicit alternative hypotheses and sensitivity calculations. No third-party figures, full source tables, raw experiment records or publisher files are included. Credit the original authors separately from the code. No author endorsement is implied.

The following article pages indicate [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Preserve attribution, the links, the licence and the description of changes when redistributing those extracts.

* E. Sevmiş, S. Andiç and Ş. Oğuz (2020), [Hakkari butter and butter oil comparison](https://doi.org/10.29133/yyutbd.717665), selected fat summaries from Table 1.
* A. Declerck, V. Nelis, S. Danthine, K. Dewettinck and P. Van der Meeren (2021), [cocoa butter polymorphism](https://doi.org/10.3390/foods10030520), selected heat and offset results from Tables 4 and 5.
* M. D. Alvarez, S. Cofrades, M. Espert, A. Salvador and T. Sanz (2021), [structured sunflower oil and cocoa butter](https://doi.org/10.3390/foods10040793), selected binding means and SDs from Table 5.
* B. Lapčíková, L. Lapčík, T. Valenta and T. Kučerová (2022), [Czech market fats](https://doi.org/10.3390/foods11213437), highest heating peaks selected from Table 2.

For the other studies only a few attributed facts are discussed. No underlying redistribution rights are assumed. Links, conditions, measurement methods and limits are recorded in the [register](register.json). No food-safety, nutritional or clinical inference.
