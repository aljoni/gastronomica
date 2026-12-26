# Longitudinal contraction of a heated muscle

> **Historical analysis.** This public summary omits the source-derived tables and dependent scoring inputs. See [data availability](history.md).

**Independent conditional comparison for Core 0.6.0.** The nominal directional law performed better on four longitudinal measurements than either fixed geometry or isotropic partial collapse. It simultaneously failed to reproduce the measured **volume** and **transverse area** losses. At 80 °C it even implied a small increase in cross-sectional area where the experimental summary reported a decrease.

The experimental measurements are from [Vaskoska et al., Animal Production Science, DOI 10.1071/AN22389](https://doi.org/10.1071/AN22389), [public manuscript, Figure 1a and Table 1](https://minerva-access.unimelb.edu.au/server/api/core/bitstreams/f647d6a2-b13c-436b-9383-9458770d50d9/content#page=5). This comparison uses reported mean temperature treatments and observed mass loss. It does **not** predict cooking time, mass loss, bacon curling, contact resistance, pressure, safety, or temperature history.

## What was fixed

Before a targeted search for independent measurements we recorded the [comparison protocol](../tools/beam/protocol.md), [prediction code](../tools/beam/predict.py), [response grid](../tools/beam/predictions.csv) and [their digests](../tools/beam/freeze.sha256). The 3,721 grid points cover 40–100 °C and initial mass losses of 0–60% at integer increments. For intermediate losses the comparison evaluates the same expression directly. A Java test compares the material law against this expression on the integer grid. The implementation and screening were internal. No external preregistration, timestamp authority or strict blinding was used. Search snippets revealed some outcomes. Results did not change the chosen law, amplitudes or scoring criteria.

Development used directional evidence for beef, including a paper by several of the same investigators. The comparison uses a distinct set of animals, another species and another experiment. It is independent of the numerical inputs used to formulate the law, with related research methods. The earlier [chicken block study](https://doi.org/10.1080/10942912.2019.1696361) indicated freezing at −18 °C. Frozen material was excluded by protocol. Several other screened summaries described qualitative shrinkage, microscopy, or fluid loss without paired longitudinal specimen dimensions. The Australian pork article was the first admissible paired series extracted. This was a pragmatic search, not a systematic review.

## Conditioning and extraction

The paper reports pork loin cuboids (50 × 30 × 30 mm) from 12 carcasses, six each aged at 4 °C for three or fifteen days. Each group contributed four temperatures. Bagged specimens were heated to the reported water-bath target for a 30-minute treatment and cooled in ice water for fifteen minutes. A pin marked one corner for consistent measurement. The paper describes longitudinal as parallel to the fibres. The precise fibre angle in each cuboid was unavailable. We take the stated temperatures as peak values, ignore swelling on cooling, and use the fully activated protein limit p = 1. No trial-specific kinetic parameters enter.

The temperature means of longitudinal, transverse and volume loss come from Table 1. The authors did not tabulate a separate length loss for each ageing-by-temperature combination. Accordingly there are four paired temperature means. Figure 1a shows cooking losses by ageing and temperature. We placed equal weight on the two age groups within each temperature. We used their mean loss in the prediction before rounding. These are matched summary values, not paired individual measurements. The paper's cooking loss label and discussion indicate positive percentage loss, despite ambiguous wording of its ratio in the methods.

Use Figure 1a for mass loss, averaging both ageing groups by temperature. Use Table 1 for the corresponding length response. Retain chart-reading uncertainty separately from biological variation.

## Calculation

For fractional observed mass loss m, assumed initial density ρ, fixed liquid density 1000 kg/m³ and a collapse fraction of one half, define the volume ratio J = 1 − 0.5 m ρ / 1000. This attributes the measured loss to water. Solids and lipids in real exudate are a bias source. The reference density is 1000 kg/m³. The two alternative densities were selected before scoring.

The fixed length ratio is one. The isotropic ratio is J raised to 1/3. The directional ratio follows [the free-strain law](strip-mechanics.md) for zero angle and p = 1, giving

```text
x = clamp((peakC − 60) / 25, 0, 1)
length ratio R = J^(1/3) [1 − 0.15 x² (3 − 2x)]
longitudinal shrinkage = 100 (1 − R)
```

| Predicted length loss | Mean absolute error | Mean signed error | Worst absolute error |
|---|---:|---:|---:|
| Fixed | 8.55 | −8.55 | 18.83 |
| Isotropic | 4.77 | −4.77 | 12.40 |
| Directional | 0.45 | −0.37 | 0.63 |

Errors are in percentage points of initial length, calculated as predicted minus measured shrinkage. The added directional term is zero at 50 and 60 °C. Its advantage comes entirely from two hotter conditions. At 950 and 1100 kg/m³ mean absolute error is 0.55 and 0.39 points for the directional law, compared with 4.97 and 4.37 isotropic. A close fit on four means is compatible with much poorer results for different muscles, alignment, heating rates or mechanical loads. No uncertainty band has been fitted.

## Exploratory checks that weaken the result

The following checks were added after reading the paper. They were not the prespecified score.

* Holding the total volume law fixed implies the ratio of cross-sectional area normal to the fibres is J/R. This is distinct from the broad pan footprint. Mean absolute error is **16.87 points** for this transverse quantity. At 80 °C the model predicts −1.15% shrinkage. Consequently an apparently good length match cannot support a claim of accurate overall dimensions or contact area.
* Modelled volume loss averages **17.67 points too low**. The authors measure volume using dimensions on one side and transverse shrinkage using averaged dimensions. Different aggregation methods help explain why their measured ratios do not exactly multiply. Forcing a common determinant in our model highlights a conflict with the shared water-volume law.
* The model has no age-specific mechanics. Any age effect in this comparison comes solely from the observed fluid loss.

A stronger test needs measured strains along three principal directions, actual water and lipid outflows, the time history of temperature and independently measured elastic or bending properties. Contact should be assessed using gap and force measurements while the material is hot. These endpoints alone cannot determine the constitutive parameters.
