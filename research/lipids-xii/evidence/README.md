# What governs release from real fats?

Use three separate questions. **Can the network carry a load? Can liquid move through it? What reaches a particular collector?** The same observations rarely identify all three. The evidence below rules out some shortcuts. It supplies **no** release switch, constitutive constants or hot-pan validation for the synthetic demonstration.

[Reserved soybean blend](Soy.md) · [Surface tension and wetting](Wetting.md) · [Proposed physical validation](Validation.md) · [Assessment plan](PLAN.md)

## Read this first

* A new [open-data comparison](Soy.md) reproduces the association between solid fat content (SFC) and oil loss in an interesterified blend study. However, a fitted line in 48-hour SFC missed the reserved middle blend by **11.79 percentage points RMSE**. In two groups at nearly matched SFC, loss was 0.118% versus 11.927%. These measurements concern an oil-loss assay. No comparable load or drainage boundary has been demonstrated for a hot plate.
* A separate test on whole butter finds that specimen height and even the grade and diameter of paper beneath the specimen alter the measured oiling-off fraction. A porous collector can change the experiment.
* A [static shape study](Wetting.md) reproduces two published Young–Laplace calculations. A deliberately faulty curvature treatment in an independent pressure test produces **larger** local parasitic accelerations with refinement even as global errors diminish. Gravity-only liquid occupancy cannot establish where a thin oil deposit will stop.

## Repeat

From this directory use Python 3.9 or newer. No network or additional modules are needed.

```sh
python3 -IB check.py
python3 -IB soy.py
python3 -IB assays.py texture
python3 -IB sessile.py
python3 -IB spurious.py
```

The first command checks the included experimental and numerical comparisons plus synthetic tests for the optional readers. It uses the [XI butter CSV](../../lipids-xi/contact/texture.csv) already in the repository. The following four analyses require local readings from the papers. The redistribution package excludes those third-party figures and tables. Create CSVs using the headers and instructions below.

```sh
python3 -IB assays.py plug < plugs.csv
python3 -IB assays.py paper < paper.csv
python3 -IB assays.py permeability < marks.csv
python3 -IB assays.py network < globules.csv
```

## Whole butter and the receiving surface

[De Man and Wood, Journal of Dairy Science 41, 369–374 (1958)](https://www.sciencedirect.com/science/article/pii/S0022030258909299), Tables 2 and 3. Butter on a stack of ten filter papers for 48 h at 25 °C. The authors weighed the paper and controlled moisture pickup. Oiling-off is paper weight gain as a percentage of the **original butter mass**. This is an operational collection measurement, with possible residue, removal and wetting effects. It does not directly measure liquid fraction or mass dissolved in an emulsion. Replicate uncertainty in the selected tables was unavailable. We used legible numbers in the publisher text extraction. The authors’ directions were known from [II](../../lipids-ii/Structure.md) and the study summary. [Plan](PLAN.md) preceded numerical analysis. No raw table or table image is included.

**Geometry.** For Table 2 enter `series,area_cm2,h_cm,pct` in published order. Series is the numbered butter, with 3, 2 and 3 rows respectively. If each gram yields the same fraction, predicted percent is the series’ first value. If equal mass reaches the collector per unit base area under constant-density and full-footprint assumptions, predicted percent scales as reciprocal height. Each first value fixes the comparison at 2.5 cm. Signed errors are estimate minus observation in percentage points.

| Rule | Signed errors in remaining print order | All five RMSE | Changed height only, RMSE |
|---|---|---:|---:|
| Fixed proportion of mass | +5.1, +0.4, −0.1, +4.8, +0.3 | 3.140 | 4.952 |
| Fixed collection per base area | −1.25, +0.4, −0.1, −1.05, +0.3 | 0.765 | 1.154 |

Doubling height at constant cross-section lowered percentage loss. Yet height × collected fraction **increased** by 19.7% and 17.9% in the two challenges. At constant height the same proxy changed by −3.1%, +0.8% and −2.6% with different footprints. This proxy has units of length. Converting to mass per area needs density. No inference of a sharp drained depth. Only two changed-height tests, with possible self-weight, temperature lag, path length and accessibility changes. No estimate exceeded 100%.

**Collector.** For Table 3 use `group,grade,diameter_cm,conventional_pct,continuous_pct`. First three rows are `grade` with fine, medium and coarse at 12.5 cm. Last four are `size`, all medium at 9, 11, 12.5 and 15 cm. Keep the two 12.5 cm medium rows in separate subseries. The diameter list in the prose resolves the OCR fractions. Use diameter squared to represent area ratio. The last printed/extracted circle area (141 cm²) is inconsistent with a 15 cm diameter (176.7 cm²). We use the diameter, flag the discrepancy and make no claim as to its origin.

The grade spans at 12.5 cm were 1.1 and 3.2 percentage points for conventional and continuous butter. At fixed grade, assuming constant loss calibrated at 9 cm underpredicted all six larger-paper values. The RMSE was 1.392 points. Proportionality to paper area overpredicted all six, with RMSE 11.127 points. Doubling sample area and enlarging the external sink are different interventions. Nothing establishes a universal permeability from the endpoint. A different area in the last row would affect the second RMSE but cannot resolve the positive area-rule residuals at 11 and 12.5 cm.

## Earlier failures, revisited

**Assay transfer.** Preserve [XI's reserved butter errors](../../lipids-xi/contact/Evidence.md), including all six underestimates after 30 min. We have now examined every product, so the following rotating leave-one-code-out analysis is exploratory. For each response fit either the destination mean, the mean absolute-unit change from 4 °C, or the geometric mean of the destination/cold ratios to seven codes. Apply the latter two to the omitted code’s own cold measurement. Eight errors per condition.

| RMSE | Mean | Add change | Multiply by ratio |
|---|---:|---:|---:|
| Penetration, 30 min (N) | 1.028 | 2.444 | 0.845 |
| Penetration, 20 °C (N) | 1.182 | 2.452 | 0.926 |
| Cone, 30 min (N s) | 6.625 | 11.899 | 5.267 |
| Cone, 20 °C (N s) | 6.442 | 11.516 | 5.134 |

Reject the additive transfer here. It produces two negative estimates in **each** 20 °C assay. The time endpoint is time out of refrigeration, with unknown internal temperature. A force peak is protocol-specific. The cone force–time product is not a measurement of work. Data adapted in XI from [Ziarno, Derewiaka, Florowska and Szymańska (2023), Table 4](https://doi.org/10.3390/app13042600), © authors, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). [Conditions, spreads and transformations](../../lipids-xi/contact/Evidence.md).

**Permeability.** Re-read [Boode, 1992, ch. 4, Fig. 4-3](https://edepot.wur.nl/201260#page=82), DOI [10.18174/201260](https://doi.org/10.18174/201260), using the [XI axis calibration and CSV format](../../lipids-xi/mechanics/README.md#local-reanalysis), header `material,x,y`. Maintain two lower-SFC marks per formulation as calibration, remaining four as challenges. Milk fat and two blends have separate coefficients. Stored 72 h at 4 °C with transfer to 20 °C 16 h before testing. B in nm² is inferred from forced flow with an oil supply. The different SFC values reflect separate preparations. They do not trace the compression of a single specimen.

Fit a straight line through the first two `log10 B` values in each transformed coordinate. Assess higher solids. These diagnostic variants follow inspection of XI residuals.

| Horizontal coordinate (fraction s) | Signed log10 errors, M, M, A, B | RMSE in decades | Reading corner range |
|---|---|---:|---:|
| log10 s (power) | +0.441, +0.128, +0.192, +0.366 | 0.309 | 0.161–0.460 |
| s (exponential) | +0.370, −0.044, +0.091, +0.312 | 0.247 | 0.136–0.397 |
| log10[s/(1−s)] (odds) | +0.430, +0.101, +0.174, +0.339 | 0.291 | 0.145–0.446 |

The old power-law overestimate persists. The repeat differs slightly from XI’s 0.305 decades because plot marks were read again. Here the exponential law makes the log–log slope proportional to s. It improves nominal RMSE. **That ranking can reverse** under the same ±6 pixel x and y reading shifts applied to both fits at the 7.8 px/pt crop. The range of paired mean square error difference (exponential minus power) is −0.0577 to +0.0161 decades². This enumerates corners, keeping shared marks, without assigning probabilities. Fit uncertainty and batch variability are unresolved. No new constitutive law selected.

**Network.** For [Table 4-1, p. 83](https://edepot.wur.nl/201260#page=85) use `material,s,network,bulk_Pa` with M, A or B, fraction 0–1, 0 for absent or 1 for present and yield in Pa. Enter every value marked well above 642 as `>642` without assigning a stress. A single nondecreasing threshold on SFC still misses at least two of twelve network outcomes. The order inversion spans 0.123 of total fat. An exploratory diagnostic simply asking whether the **separate bulk yield reading is high-censored** separates all twelve labels. This is an instrument category observed after inspection. Many large stresses are unresolved. The result does not establish a transition at 642 Pa or predict aspiration pressure. Milk fat and blend A in this same high category span reported expression pressures of <0.5 kPa and about 30 kPa. The small globules, tips, bulk cylinder and loaded pan have different boundaries.

**Still unresolved.** [Acevedo et al., Figs 5B and 6B](https://doi.org/10.1039/C6RA24829B) were available as text and captions but the individual plot readings could not be recovered in this investigation. The [XI plan](../../lipids-xi/mechanics/PLAN.md) and local reader remain available. No imputed measurements, substitution of the above assays or use of an effective diffusivity reconstructed from the target.

This research and software used AI assistance. Reproduce the checks before using the conclusions. No independent validation of a coupled cooking calculation or food-safety inference.
