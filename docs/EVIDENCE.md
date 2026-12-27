# Reproducing the science

[The Art of Lasagne](LASAGNE.md) includes transferable preparations, independent mass and energy accounts and 21 paired oven comparisons. [Repeat the calculations](../lasagne/README.md), [compare the dough models](../lasagne/Viscoelasticity.md) and [inspect the spatial limitations](../lasagne/Layers.md).

[Curved-vessel experiments](WOK.md) · [Corrected mass and heat balance, trajectories and sensitivity](../wok/expected/README.md) · [Model assumptions and literature](../wok/Model.md) · [Renderer diagnostics](../wok/film/diagnostics/README.md)

The [Dynamic Food Materials qualification record](DYNAMIC.md) adds the [phase experiment](../fire/Cold-evidence.md), [moving-bed evidence](../stir/science/Literature.md) and [original film schedules](../cinema/experiments.json). Earlier comparisons retain their original evidential status.

Start with one question. **Does allowing a strip to lift change the way it cooks?** Compare the same strip under imposed full thermal contact and under a gap-dependent boundary. Keep the receiver off in both runs. The [eight-minute experiment](../labs/macos/docs/Mechanics.md) also reports the effect of adding a receiver and finite cookware. The source of the baseline was an earlier simulation.

## What a successful check means

| Check | Evidence | Scope |
|---|---|---|
| Software regression | Saved commands, numerical histories and restored state agree. | An earlier release can reproduce a physical error. |
| Numerical verification | Analytical limits, closed ledgers, symmetry, refinement and invariance to material renaming. | The checks cover terms present in the equations. |
| Empirical comparison | Predictions and reported measurements use a specified observable, protocol and score. | Mismatched compositions, geometry, instruments or exposure histories constrain interpretation. |
| Predictive validation | Would require independent measurements representative of the intended use and acceptance criteria fixed in advance. | The release has no matched validation of curl, contact area or cooking outcomes in general. |

Never use these results to assess food safety, microbial risk or suitability for consumption.

## Baking and independent cookware

* [Conservation and boundary rules](../engine/docs/oven.md) · [Experiments and refinement](../engine/docs/baking-study.md) · [Interactive and Java controls](BAKING.md).
* The [toast-bread comparison](../engine/docs/toast-comparison.md) is retrospective. Explicitly censored misses, post-comparison controls and aggregate errors remain visible. External endpoint values must be supplied privately.
* [Pan inventories](../engine/docs/pan-lifecycle.md) include removed specimens. The engine's demonstration prints preheat, charging, insertion and cooling readings.
* The archived Core 0.6.0 pooling [sources](../engine/tools/pooling/frozen) and Lab 0.3.0 [worker](../labs/macos/research/mechanics/frozen/Engine) preserve the prior source bytes. Manifests now resolve those paths, including the dependent digest of the forecast manifest. Original manifests and the original tree remain in commit `544b83c`. The scientific predictions are unchanged.

## Run the current checks

Run the following POSIX shell blocks from the repository root, with JDK 21, Python 3.9 or later, Bash and `shasum` on PATH. The Gradle wrapper may need first-use downloads. Scientific scripts read local inputs. Use a clean checkout for comparisons. Keep any new measurements in a separate working directory.

```sh
(
  set -e
  cd engine
  ./gradlew build :cli:installDist
  mkdir -p build
  cli/build/install/gastronomica/bin/gastronomica --strip examples/laminate.strip > build/laminate.jsonl
  sh tools/reactions/run.sh
  cmp tools/reactions/ramp.tsv build/reactions/ramp.tsv
  cmp tools/reactions/exposure.tsv build/reactions/exposure.tsv
  cmp tools/reactions/sensitivity.tsv build/reactions/sensitivity.tsv
)
```

The [strip CLI](../engine/docs/strip-cli.md) reports material coordinates, strain, gap, support, heat flux and inventory. The [anonymous laminate](../engine/docs/strip-mechanics.md) separately tests the free curvature of equally stiff layers against a closed-form solution. A balanced sandwich cancels the bending moment. The [pool checks](../engine/docs/pool.md) compare sensible heat exchange, drainage, plate energy and recovery. The [reaction audit](../engine/docs/reaction-audit.md) uses the actual local structural step under controlled temperature histories.

```sh
(
  set -e
  cd labs/macos
  ./research/mechanics/reproduce.sh
  shasum -a 256 -c research/mechanics/performance/inputs.sha256
)
```

This calculation uses the pinned Java worker dependency and needs no display. The [driver](../labs/macos/research/mechanics/reproduce.sh) checks the input manifests and compares regenerated outputs under `build/mechanics/` with the following [archived results](../labs/macos/research/mechanics/results). These are project calculations. External loss observations and per-treatment residuals are excluded. To compute scores with your own readings, follow the optional scoring procedure in [Mechanics](../labs/macos/docs/Mechanics.md).

| File | How to use it |
|---|---|
| `trials.csv` | Compare `oneway` and `dry` at 480 s. Expected remaining masses are 24.415 and 25.030 g respectively. The added `coupled` treatment finishes at 23.072 g with 2.072 g lipid transferred. |
| `stations.csv` | Join on trial, seconds, event, station and lane. Each lane repeats its station's mechanical measurements. |
| `transfer.csv` | Immediate and rested predicted yields for six frying conditions at three temperature choices. The [scorer](../labs/macos/research/mechanics/score.py) uses the rested values. |
| `shape.csv` | Additional export of 45 underside points and 11 stations per frame. A turn produces two states at one elapsed time. The flux still describes the last advanced interval. |
| `sensitivity.csv` | Additional stiffness and composition perturbations. A water-for-fat substitution changes multiple properties together. |

The [protocol](../labs/macos/research/mechanics/protocol.md) specifies 36.018 g at 8 °C, 4 mm thickness, 170 °C plate, 22 °C ambient setting, 310 W/(m² K), 40 cells per lane and turns at 120, 240 and 360 s. At the first turn the 45° rotation constraint binds. Peak lift depends strongly on stiffness and spatial resolution. The displayed pair of rashers shares one mechanical solution. Read [the mapping](../labs/macos/docs/StripRendering.md) before interpreting a screenshot.

The [CPU timing study](../labs/macos/research/mechanics/performance/README.md) compares 16, 40 and 96 cells with three warmups and five measurements per configuration on an Apple M2 Max with 32 GiB. The Java loop excludes rendering and transport to the application. The [native measurements](../labs/macos/docs/Verification.md) include short live-window samples. Rerunning the timing driver replaces the recorded CSVs and input digest list. Timing variation is expected.

## Repeat earlier work

```sh
(cd engine && ./gradlew -q :core:moistureVerification)
(cd labs/macos && python3 tools/study.py --out build/study)
(cd labs/macos && python3 tools/medium.py --out build/medium)
```

The [Core history notes](../engine/docs/history.md) describe earlier studies and the limits of the public export. The two Lab scripts retain their original Java adapters. Compare the [controlled column study](../labs/macos/docs/Study.md) and [butter study](../labs/macos/docs/MediumStudy.md) with their own versions. The [initial screen readings](../labs/macos/research/screenshot-notes.csv) lack complete input histories. They are useful diagnostics only.

A frozen manifest records bytes. It cannot establish priority, blinding or independent registration. Keep source observations, selection rules, forecasts and scores separate. A previously inspected comparison becomes development evidence for a later model. Report unsuccessful cases and any post-freeze corrections alongside the original result.

## Source register and limits

**Distribution boundary.** The numerical regressions above use original software outputs. The external validation work below is reported as historical evidence. Source figures, observation series, assay readings, row-level residuals and dependent fixtures are omitted where redistribution has not been established. This includes copies in study scripts and earlier snapshots. The references identify the source and sampling method so an independent researcher can acquire readings under the relevant terms. The catalogue examples sourced from [USDA FoodData Central](https://fdc.nal.usda.gov/api-guide/) use public-domain data (CC0 1.0).

The linked study notes document conversions, sampling points and uncertainties. A digitised point is an estimate from a figure. Several points from one curve or group mean do not provide independent replicates. Errors in fractions expressed as percentages are in percentage points.

| Study and local record | Published source and extraction | Main limitation |
|---|---|---|
| [Catalogue](../engine/docs/ingredients.md) and [external tissue profiles](../engine/docs/animal-inputs.md) | Illustrative constituent splits informed by ASHRAE, USDA and individual sources in the catalogue notes. Six [USDA SR Legacy](https://fdc.nal.usda.gov/download-datasets/) records normalised by row sum, with original identifiers preserved. | Rounded teaching materials and assumed constitutive parameters. |
| [Proofing](../engine/docs/retention.md) | [Salt response](https://www.mdpi.com/2304-8158/9/7/952) informed development. The main three-hour comparisons use [Toumi](https://www.mdpi.com/2304-8158/14/5/860), [Pasqualone](https://doi.org/10.1016/j.foodchem.2019.03.098) and [Šebestíková](https://doi.org/10.1016/j.heliyon.2023.e15118). [Yin](https://academic.oup.com/ijfst/article/59/12/9479/7932997) is a separate sensitivity case. | Retention fractions can improve while gas production remains wrong. |
| [Spatial transport](../engine/docs/spatial-validation.md) | [Moya](https://doi.org/10.1016/j.jfoodeng.2021.110498) and [Chen](https://doi.org/10.1111/1750-3841.17117) means, [Moro Pisco and Salas Valerio](https://doi.org/10.23850/24220582.3164) potato markers, [Royen](https://doi.org/10.3390/pr8121562) apple and [Zheleva and Kambourova](https://doi.org/10.2298/TSCI0502073Z) bread curves. | Too much drying in apples and cookies. Potato and bread interiors heated too slowly. |
| [Porous transfer](../engine/docs/moisture-results.md) | [Sarpong](https://pmc.ncbi.nlm.nih.gov/articles/PMC6365345/#Fig1) carrot markers, [Kurp](https://www.mdpi.com/2076-3417/12/5/2365) pork means and [Roldán](https://doi.org/10.1016/j.fochx.2026.103579) biscuit endpoints. | All 27 carrot moisture ratios and all 12 pork loss estimates were low. A simple empirical comparator performed better on biscuits. |
| [Volume change](../engine/docs/shrinkage-evaluation.md) | [Stamenković](https://doi.org/10.3390/foods8070251) raspberry bars and [Farias](https://doi.org/10.3390/agriculture10100423) banana tables, converted to ratios using measured moisture changes. | Different volume closures performed best on the two materials. |
| [Yolk and dry exposure](../engine/docs/material-state.md) | [Vega and Mercadé-Prieto](https://doi.org/10.1007/s11483-010-9200-1), Figure 4. Corrected crossover times compared with simulated network onset at 60–70 °C. | All eleven onsets were early. A dry-protein exposure index releases neither volatile mass nor heat of decomposition. |
| [Butter phase fraction](../labs/macos/research/medium) | [Piispa et al.](https://patents.google.com/patent/US20210307348A1/en), Example 5, Table 5, five NMR control points. [Keskin Çavdar](https://doi.org/10.15237/gida.GD21121), Table 3, four calorimetric means. | These assays constrain the solid fraction under stated conditions. They cannot establish pan-film flow or contact conductance. |
| [Directional contraction](../engine/docs/strip-comparison.md) | [Vaskoska et al.](https://doi.org/10.1071/AN22389), Figure 1a and Table 1. Conditional on reported mass losses and full protein activation. | Longitudinal error averaged 0.45 points, transverse area 16.87 and volume 17.67. |
| [Frying comparisons](../labs/macos/docs/Mechanics.md) | [Gibis, Burk and Weiss](https://digicomst.ie/wp-content/uploads/2020/05/2013_06_05.pdf#page=2), four rounded and two graphical estimates. A separate flat reconstruction uses [Showell et al.](https://toolbox.foodcomp.info/References/RecipeCalculation/Showell%20et%20al%20%20-%20%20Cooking%20Yields%20and%20nutrient%20retention%20factors%20of%20bacon.pdf). | Yield error fell from 9.49 to 3.00 points in unlike protocols. The flat trial substantially underpredicted fat release. No matched physical curl data. |

## Using independently obtained readings

Keep measurement files outside version control. Use the units, nominal conditions, digitisation uncertainty and exclusions of the cited study. Record any differences before scoring. For the [frying](../labs/macos/docs/Mechanics.md) and [butter](../labs/macos/docs/MediumStudy.md) studies, the optional scorers take locally supplied inputs. Earlier external comparisons that depend on omitted study files cannot be rerun end to end from this repository alone. The [local verification record](VERIFICATION.md) distinguishes the public regression suite from that historical work.
