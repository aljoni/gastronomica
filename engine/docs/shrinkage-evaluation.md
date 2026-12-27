# How much volume disappears when water leaves?

> **Historical analysis.** This public summary omits the source-derived tables and dependent scoring inputs. See [data availability](history.md).

Two independent plant-drying studies test the [volume law](deformation.md) introduced for 0.5.0. At the published moisture endpoints, half collapse improved on a fixed shape in both studies. **The half-collapse model missed banana volume by 28.4 percentage points on average. A simpler ideal-collapse calculation missed by 7.7 points.** In the raspberry experiment, the same nominal water loss accompanied very different contractions. A constant collapse fraction cannot capture that variation.

This is a conditional comparison. The water-loss coordinate comes from the papers. Time to dry, temperature, surface exposure, directional strains and frying behaviour remain unvalidated here. Neither paper establishes how much an egg or steak should shrink. These calculations provide no food safety assessment.

## Conditional volume check

The [protocol](../tools/shrinkage/plan.md) and [1,001-point prediction table](../tools/shrinkage/predictions.csv) cover three values of the collapse parameter η. Use initial volume V₀ in m³, water mass W in kg and an assumed liquid density of 1,000 kg/m³.

    d = (W₀ − W)/(1000 V₀)
    R = V/V₀ = 1 − η d

The fixed-volume comparator has η = 0. The primary scenario uses η = 0.5, a chosen midpoint without fitted material significance. The ideal comparator has η = 1, removing the entire volume of the lost water while holding other volumes constant. The affine law makes interpolation on the frozen grid exact up to rounding. It also makes the aggregate volume predictable from total water change even with heterogeneous cell moisture, provided all cells share η and stay in the admissible range. No numerical transport result enters the predictions.

The analyst selected publications using their titles, methods and data availability. Both were new to the Gastronomica investigations. Each study's records were locked from the methods or moisture table before extracting its numerical volume outcomes. Some source pages returned methods and results in the same response. During screening a qualitative statement about treatment dependence and a separate dimensional example for one raspberry condition were visible after the general freeze. The raspberry volume results were known before the second study. This is an internal prospective comparison with independently collected measurements, without external preregistration or strict blinding. Digests establish file identity only. No parameters, inclusion criteria or scoring equations were changed based on outcomes.

The comparison uses all fresh, untreated convective endpoints in the selected experiments with paired numerical inputs. No frozen or freeze-dried treatments enter the score. Intermediate plot trajectories in the banana study were outside the tabulated endpoint comparison. The rows are treatment summaries with shared inputs, not ten independently sampled replicates. Equal-weight mean absolute error (MAE) is primary. Signed errors are predicted minus observed volume in percentage points of initial volume. Positive bias means too little shrinkage. Report precision reflects the source quality. Extra decimals in files allow reproduction.

| Experiment | Model | Conditions | MAE | Bias | RMSE | Worst absolute |
|---|---|---:|---:|---:|---:|---:|
| Polana raspberry | Fixed | 6 | 56.2 | +56.2 | 58.4 | 75.8 |
| Polana raspberry | Partial | 6 | 18.0 | +13.4 | 20.8 | 33.1 |
| Polana raspberry | Ideal | 6 | 29.3 | −29.3 | 33.3 | 49.8 |
| Banana | Fixed | 4 | 62.1 | +62.1 | 62.3 | 67.1 |
| Banana | Partial | 4 | 28.4 | +28.4 | 29.2 | 36.1 |
| Banana | Ideal | 4 | 7.7 | −5.2 | 9.7 | 16.7 |

For an independent comparison, obtain Polana raspberry bars from [Stamenković et al.](https://doi.org/10.3390/foods8070251) and banana tables from [Farias et al.](https://doi.org/10.3390/agriculture10100423). Pair the moisture and volume endpoints of untreated samples only. Use the same fresh reference for all temperatures within a series. Convert dry-basis water ratios to water mass with conserved dry solids. Account for plot resolution and published rounding before interpreting residuals.

## Check the model grid

From `engine` with JDK 21, run

```sh
./gradlew :core:jar
cd tools/shrinkage
java -cp ../../core/build/libs/gastronomica-0.10.0.jar VerifyClosure.java
```

This checks 3,002 positive-volume predictions and rejects the ideal zero-volume endpoint. It uses no external measurements.
