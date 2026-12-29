# When almost the same amount of solid holds very different amounts of oil

**At 5 °C storage, two nominal 50% blends with ultrasound had 29.38% and 28.89% solid fat. Their assay losses were 0.118% and 11.927%.** The fast-cooled and slow-cooled groups differed by only 0.50 percentage points of solid fat. Mean loss differed by 11.81 points. The corresponding sample standard deviations of the three replicate loss means are 0.070 and 3.416 points. This is a contrast in reported conditions. It does not identify the cause or demonstrate practically equivalent solid fractions.

## Data and licence

[Marsh, Abigail M. and Martini, Silvana (2022), Ag Data Commons v1, DOI 10.15482/USDA.ADC/1526431](https://doi.org/10.15482/USDA.ADC/1526431) · [University record](https://digitalcommons.usu.edu/all_datasets/194/) · [Journal article](https://doi.org/10.1002/aocs.12578) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). [soy.csv](soy.csv) and associated measurement extracts in this study are adaptations of those authors’ Figure 4 and 9 data under CC BY 4.0. Attribution and licence travel with this material. We selected two assays, renamed fields, recalculated percentages, summarised groups and joined by condition. No figures or original spreadsheet metadata are included. Analysis and software are AI-assisted. No endorsement implied.

The base fat is interesterified soybean oil (EIESOY, reported 45% saturated fatty acids). The 20%, 50% and 100% values are percentages **of this base fat**, with ordinary soybean oil as diluent. Crystallisation temperature also varied by concentration at 22, 27 and 38.5 °C respectively. Thus blend and crystallisation temperature are confounded. The two cooling rates are 7.78 °C/min (FCR) and 0.1 °C/min (SCR). HIU is high-intensity ultrasound at onset of crystallisation (20 kHz, 1 for present, 0 absent). SFC is solid fat content in percent after 90 min of isothermal crystallisation and again after 48 h of storage at 5 or 22 °C. The two storage arms reuse the 90 min group value. This does not double its information.

Oil loss is the Figure 9 before/after assay. Preserve it separately from the day-seven paper response in Figure 10. The dataset refers instrument details to the paper. The spreadsheet identifies the before and after weights. We have not verified the forcing history, extraction efficiency, whether every removed gram was liquid, instrument errors or covariances between groups. No gravity release, sample permeability, pan behaviour, nutritional or safety claim is implied.

## Reproduce offline

Run in this directory with Python 3.9 or newer and the standard library.

```sh
python3 -IB soy.py
```

To independently regenerate the selected data from the [authors’ deposited ZIP](https://ndownloader.figshare.com/files/44531570) (132,124,704 bytes), save it locally as `soy.zip`, then run

```sh
python3 -IB soy.py soy.zip > regenerated.csv
diff -u soy.csv regenerated.csv
```

The extractor requires SHA-256 `69676971baf3492ff75a0d19eae3373e1b71651486b800c0bfb0afbab0ac9413` and reads only selected XML cells. No workbook code is executed. Compare numerically to 10⁻⁸ points across Python versions if last digits differ. With the official archive all **288** loss readings agree with their workbook cells within 10⁻⁹ percentage points under `100 (full − after)/(full − empty)`. All denominators were positive and readings in [0, 100]. The weight unit cancels. Each of the 24 conditions uses four technical readings per replicate and three replicate blocks (R1, R2, R3). Replicate IDs come from labels, including the authors’ redo blocks where supplied. The extracted mean and sample SD refer to three replicate means. For SFC, arithmetic means and sample SDs use all 18 entries at 90 min or 9 at 48 h within each labelled row. Technical and biological replication cannot be separated from these SFC columns. The SDs are descriptive, with no interpretation as measurement accuracy.

## Assessment

[Plan](Soy-plan.md) recorded after reading the published correlations and labels, before reading numerical spreadsheet entries. The 24 condition means reproduce the published negative Pearson correlations of loss with SFC (−0.722 at 90 min, −0.788 at 48 h). This checks the extraction. Given such a strong association, how well can we estimate the loss of an entire unobserved blend **even with** its measured SFC?

Training used the other two blends, weighting conditions equally. Signed errors are predictions minus observations in percentage points. The primary test withholds the entire middle blend. Each end-blend challenge refits on the remaining two, with no selection by test score. [The script](soy.py) includes signed errors ordered fast, slow, then no HIU, HIU within rate, then 5 and 22 °C within treatment. It replaces held responses with zero and checks that predictions are unchanged.

| Rule | 50% RMSE | Bias | Worst absolute | 20% RMSE | 100% RMSE | Outside 0–100 at 100% |
|---|---:|---:|---:|---:|---:|---:|
| Training mean | 19.81 | +6.15 | 31.86 | 45.18 | 34.05 | 0 |
| Matched processing, linear in blend | 12.98 | +12.18 | 17.68 | 20.77 | 34.61 | 7 |
| Linear in SFC at 48 h | 11.79 | +9.57 | 20.72 | 31.54 | 39.39 | 4 |
| Linear in SFC at 90 min | 18.38 | −1.67 | 23.97 | 27.19 | 14.10 | 2 |
| Common share of `100 − SFC48` | 17.76 | +10.85 | 31.11 | 38.78 | 25.15 | 0 |
| Linear in SFC at 48 h by storage | 13.81 | +12.83 | 20.34 | 23.19 | 36.08 | 8 |

The common share uses a least-squares slope through zero. Other linear fits include intercepts. No estimate is clipped. The 20% and 50% tests had no out-of-range predictions. Four of eight predictions of the pooled SFC48 rule on the 100% blend are impossible. The fitted relation for the middle blend beats the mean in aggregate but overshoots seven times and has a worse maximum error than interpolation by preparation. Giving each storage temperature a separate line actually increases middle-blend RMSE.

In the 50% groups, adding HIU raised mean SFC48 for all four rate/storage combinations. At fast cooling the loss fell by 8.57 and 13.09 points (5 and 22 °C). At slow cooling the changes were +1.69 and +7.15. Some shifts are small against the replicate scatter. The opposite directions caution against specifying a release switch by SFC. They cannot resolve network continuity, internal stress, tortuosity or which assay boundary drives release. Compare blind future lots with separate permeability, strength, oil retention and imaging under matched thermal histories. These are within-study tests of simple rules. No independent physical validation of a coupled solver follows.
