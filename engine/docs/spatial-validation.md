# Independent experimental comparisons for 0.3.0

> **Historical analysis.** This public summary omits the source-derived tables and dependent scoring inputs. See [data availability](history.md).

**The equations passed the numerical tests. Absolute food predictions remain highly material dependent.** The most encouraging temperature comparison was three separate pan contacts with thin beef. Heating was substantially too slow for potatoes and bread. Apples dried too fast. The cookie simulation exhausted all water in every nominal run. No outcome was removed to improve the scores.

## Separation of evidence

1. The [continuum checks](analytical.md) test integration, gradients, time and grid sensitivity for known coefficient problems. Energy and water checks exercise nonlinear boundary exchange, including complete dry-out. They cannot establish the right material properties.
2. **Calibration.** No estimates were fitted to these five response series. Nominal transfer coefficients and diffusivity were fixed as assumptions using the [literature and equations](transport.md). Earlier bulk kinetic calibration is separate. Transformations were disabled in all experimental comparisons to isolate physical transport and avoid pretending to know initial reaction histories.
3. **Historical comparison.** Separate readers supplied protocols, with numerical outcomes held apart. The model developer fixed the [analysis plan](spatial-plan.md), code, predictions and scorer before reading measurements. This internal freeze had no external registration. The five studies contributed 210 points, many from the same curves or treatments.

## Principal results

MAE is mean absolute error. Bias is mean simulation minus observation. Temperature differences are in K, loss in percentage points, X in kg water per kg dry matter. Units are never pooled.

| Study and endpoint | n | MAE | Bias | RMSE | Largest absolute error |
|---|---:|---:|---:|---:|---:|
| M · beef midplane, K | 3 | 3.11 | +2.60 | 3.56 | 4.92 |
| M · beef loss, points | 3 | 1.64 | −1.59 | 2.07 | 3.16 |
| H · immersed potato, K | 150 | 10.44 | −10.44 | 11.87 | 21.58 |
| A · dried apple, X | 30 | 0.839 | −0.839 | 0.888 | 1.291 |
| B · bread, K | 15 | 35.57 | −35.57 | 40.56 | 66.35 |
| K · cookie faces, K | 6 | 20.30 | +19.14 | 25.46 | 42.27 |
| K · cookie, X | 3 | 0.059 | −0.059 | 0.061 | 0.083 |

## Diagnosis

The comparison used three [beef treatments](https://doi.org/10.1016/j.jfoodeng.2021.110498) with independent runs and specified turns. Contact assumptions and thickness can dominate the centre response. The [potato](https://doi.org/10.23850/24220582.3164) comparison depends strongly on probe position, assumed spherical radius and thermal conductivity.

The [apple](https://doi.org/10.3390/pr8121562) drying comparison was sensitive to heat and vapour transfer and the lack of shrinkage. The [bread disk](https://doi.org/10.2298/TSCI0502073Z) had prescribed flux and fixed dimensions. The [cookie](https://doi.org/10.1111/1750-3841.17117) model lost all water. See [subsequent diagnosis](moisture-results.md) for controlled interventions and [the CLI guide](spatial-api.md) for runnable synthetic histories.
