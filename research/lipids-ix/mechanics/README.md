# After the first load

Open §conditioning.html§ in the extracted [offline package](../downloads/Lipids-IX.zip). Pick two laws, an observable, a cycle or change, and a sample cadence. The values come from precomputed fits. Change **Loop area** to **Compression pause** and **Cycle 2 − 1** to **Cycle 1** to see a different test of the same models. Export the five displayed comparisons as CSV. The raw traces of the original 15 specimens remain available through the [Lipids VIII instrument](../../lipids-viii/porous/README.md).

**A weakening slider gets the direction of the loop change right on all 15 alginate cylinders. It still fails another test.** During brief pauses near maximum compression, measured stress typically fell by around 100 Pa while this model barely changed. Adding a time-dependent arm helped, yet the simplest relaxing model was more accurate there. A decline in loop area alone is weak evidence for a particular mechanism.

![Loop change and compression pauses on the six withheld alginate cylinders](comparison.svg)

**Plate.** The left-hand dots show signed differences of two integrals. Each right-hand dot averages the stress changes of three near-holds on one cylinder. Squares and diamonds give the corresponding predictions. The two axes scale independently. Marker size, vertical separation and colour identify the series only. The pale vertical rule is zero. Teal lines connect displayed observations to zero. No interpolation between specimens. Labels round to 0.1 in the plotted units.

## Scope and evidence

[Protocol](PLAN.md) · [Follow-up after seeing outcomes](Posthoc.md) · [Primary fits](primary.json) · [Native refits](native.json) · [Slip profiles](slip.json) · [Parallel models and near-holds](coupled.json).

Jessica Faber, Markus Lorke, Shanice Heidenreich, Anja Bosserhoff, Aldo Boccaccini and Silvia Budday (2026). [Experimental data of OHA-GEL, ADA-GEL and alginate hydrogels for hyperelastic parameter identification](https://doi.org/10.5281/zenodo.18171138). Zenodo, record 18171138. [Associated article](https://doi.org/10.1016/j.bioadv.2026.214983). Numerical summaries and derived data in the viewer carry [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Gastronomica selected, referenced, resampled, fitted, scored and visualised the axial records. No endorsement implied. AI-assisted research software. The original archive, source papers and third-party artwork are excluded.

| Evidence | Conditions and quantity | Limits |
|---|---|---|
| Faber et al. | Raw cylinders, nominal ±15% axial cycling at 40 µm/s. Use measured gap and time, normal force and encoder, supplied reference radii. The 20 eligible records span 1,013,078 rows through the third return. | Only three cycles. Each specimen contributes repeated observations. No independent measurement uncertainty, pore pressures, drainage or free recovery data used. Directory labels follow the deposit. Some file names encode alginate percentages differently. No concentration law inferred. |
| [Zhao et al.](https://doi.org/10.1063/1.3343265) | Alginate relaxation under compression changed with crosslink mechanism. Size dependence helped distinguish migration of water from exchange of ionic links. | Motivation for varying dimensions and boundary conditions. No transferred time or permeability constant. |
| [Webber et al.](https://doi.org/10.1021/ma062924y) | Large-deformation tension and compression of tough double-network gels showed large first-cycle hysteresis related to deformation amplitude. | Motivates peak conditioning as a hypothesis. Neither the law below nor covalent bond rupture on this protocol follows from that study. |
| [Vining, Luo and Makkar](https://doi.org/10.5061/dryad.zs7h44jnj), [article](https://doi.org/10.1021/acsmaterialslett.5c00817) | Independent Dryad deposit. Figure 3 reports dry collagen cryogels with and without 0.15% GA, 201 cycles up to 90% compression. | Public catalogue and paper examined. Direct access to the two cyclic CSV files was unavailable here. Dry, strongly densifying specimens warrant a different protocol. No fit or validation. |
| [Gravelle and Marangoni](https://doi.org/10.17632/mzky273yy9.1) | Independent food-gel study. Emulsion-filled gelatin, 2–8 wt% protein, pH 4 or 6, 10 mm tall specimens compressed at 1 mm/s to 85%. | Useful for large deformation in composites. No corresponding three reversed cycles established here. |
| [Zenodo 21701484](https://zenodo.org/records/21701484) | Alginate rheometer relaxation at several amplitudes including 15%. | File access restricted at review. Distinct loading geometry. No numerical use. |

**Eligibility.** Before opening the 21 additional companion histories, the plan fixed the [VIII criteria](../../lipids-viii/porous/README.md). Of six 3.75/3.75 OHA-GEL D0 records, five passed. The other OHA-GEL groups and all five ADA-GEL records failed. All 16 excluded records exceeded the angular range criterion of 0.0001 rad over the analysed interval (0.0001603–0.0019934 rad). The filenames and ranges are in `exclusions`. Failure indicates a mismatch with the axial benchmark. It does not show specimen damage. Selection may favour particular fixtures or materials.

**Partition.** For each group, sort eligible paths. Fit the first cycle of the first three cylinders. Evaluate later cycles on those three and all cycles on the other two. The withheld pairs are B1-S4/S5 for 1.2%, B1-S5/S6 for 0.6%, B2-S6/S8 for 0.3% and B1-S5/S6 for OHA-GEL. Alginate outcomes were already known. Only the primary comparison on the eligible OHA-GEL group used newly examined observations. They share the deposit. The follow-up models are exploratory throughout. No external predictive validation is claimed.

**Observations.** Engineering strain e = 1 − h/h₀, nominal stress σ = (F − F₀)/(πr²), compression positive. Use the first second's median gap h₀ and normal force F₀ in each specimen, including withheld specimens. The raw gap is in µm, force in N, reference radius in m, stress in Pa and time in seconds. A fractional radius error appears roughly doubled in the stress. The extra OHA-GEL records have r = 4 mm and initial gaps 3.253–4.076 mm. Force changes can include tare, specimen, fixture and adhesion effects.

**Numerical protocol.** The original parser identifies three alternating cycles, applies the same angular and amplitude checks, and retains every 24th sample plus endpoints of cycles and gaps. Native refits use all samples. The three 0.516096 s gaps in cycle 3 of the 0.6% group are bridged linearly for state propagation only. Exclude the interval from stress scores and the entire affected loop from area scores. Both withheld 0.6% cylinders lack complete third loops. No restart or retare between cycles. Each fit minimises the mean of time-weighted squared stress errors with equal first-cycle weight per training unit. Stiffnesses are nonnegative. A zero stiffness removes a mechanism. Evaluate each law with recorded input histories using the same normalised time weights per cycle. Report the square root of the mean cycle error squared in Pa. Directional diagnostics at extreme strain use the stress at the first sampled extremum of each sign, which makes them particularly sensitive to cadence.

## Models and energy checks

[Original laws](../../lipids-viii/porous/README.md) include a single spring, separate compression and tension stiffnesses, and the latter pair with either a relaxing Maxwell arm or an ideal dry slider. At each candidate grid point fit stiffnesses in Pa by nonnegative least squares on the designated first cycles. No cycle index enters any model. New mechanisms below are phenomenological controls. Assume uniform nominal strain. Work and stored energy refer to the imposed axial path per original volume in J/m³. They do not include hydraulic or thermal balances.

* **Peak.** Add a parallel arm of stiffness K. Write p = max so far of |e|, d = √(a²+p²) and g = a/d. Stress is Kge, storage is Kge²/2. On increasing p, dD = −Kp² dg/2 ≥ 0 integrates from the virgin state to D = Ka(d−a)²/(2d). Off the peak, g stays constant. This idealises irreversible loss with no recovery on the experimental timescale. At repeated identical peaks its stress cannot change further. The paired reversible spring takes p = |e| and storage Ka(d−a) with zero loss. Its virgin curve matches. Test each alongside both original memory laws.
* **Weakening.** A possible alternative is loss with accumulated travel through a yield mechanism. Retain the original dry slider as a floor. Add a second slider with the same strain limit Y, elastic strain q starting at zero, cumulative absolute slip p starting at zero and g = exp(−p/λ). For a linear strain increment the trial elastic strain is qᵢ + Δe. Excess magnitude beyond Y goes to Δp and the signed excess is removed from the trial strain. The new arm has stress Kgq and storage Kgq²/2. A segment begins elastically and may then slide at |q| = Y. Exact integral work is K[gᵢ Δ(q²)/2 + Y λ(gᵢ − g𝒇)]. Loss is KY(λ + Y/2)(gᵢ − g𝒇) ≥ 0. The branch can never recover strength during a hold. Setting its stiffness to zero recovers the fixed slider.
* **Dual and combined.** Add one parallel Maxwell arm with relaxation time τ to the fixed slider or to its weakening extension. Its state satisfies dq/dt = de/dt − q/τ. Use the VIII exact ramp update and sum work, storage changes and losses. Orthogonal reduction of the augmented weighted design and target before least squares preserves residual norms. Recheck the selected error against the uncompressed histories.

| Fitted quantity | Search specification | Interpretation |
|---|---|---|
| K, Pa | Nonnegative, including zero | Effective group-specific. Coefficient order follows compression, tension, baseline memory, optional extra arm. For dual and combined the order is compression, tension, fixed slider, weakening slider, Maxwell. |
| τ, s | 2^(n/2), integer n from −6 to 16 | Relaxation candidate as in VIII. No independent time calibration. |
| Y, strain | 0.005, 0.01, 0.02, 0.04, 0.06, 0.08, 0.10, 0.12, 0.14 | Slider grid as in VIII. A boundary optimum is weak evidence for a particular limit. |
| a, strain | 0.005 × 2ⁿ, n from 0 to 6 | Peak scale. Covers both sides of the imposed amplitude. |
| λ, accumulated strain | 0.03 × 2ⁿ, n from 0 to 7 | Covers short to multi-cycle slip histories. Profiles are sensitivity tests, without sampling confidence intervals. |

## What failed and what improved

All table entries below use the two withheld cylinders per group, at the primary cadence. The slider and Maxwell columns refer to their original VIII forms. **Stress RMSE across three cycles** in Pa follows.

| Group | Slider | Maxwell | Slider + peak | Weakening | Dual | Combined |
|---|---:|---:|---:|---:|---:|---:|
| 1.2% | 280.32 | 324.98 | 280.32 | 255.08 | 295.25 | 273.24 |
| 0.6% | 203.27 | 206.91 | 203.27 | 224.14 | 199.91 | 210.85 |
| 0.3% | 238.17 | 263.38 | 234.28 | 174.18 | 261.23 | 212.33 |
| OHA-GEL | 165.16 | 158.93 | 165.16 | 165.16 | 160.49 | 160.49 |

**Signed loop area change** from first to second cycle, J/m³. Integrate stress against strain, closing with a straight chord to remove constant preload sensitivity. This diagnostic includes storage changes and fixture effects. It cannot identify dissipation.

| Group | Observed mean | Slider | Slider + peak | Weakening | Dual | Combined |
|---|---:|---:|---:|---:|---:|---:|
| 1.2% | −18.76 | +0.83 | +0.83 | −42.29 | +1.12 | −44.08 |
| 0.6% | −40.94 | +0.55 | +0.55 | −49.81 | +0.63 | −36.93 |
| 0.3% | −46.73 | +0.42 | −3.85 | −92.76 | +7.22 | −43.03 |
| OHA-GEL | +1.65 | +0.46 | +0.46 | +0.46 | +3.19 | +3.19 |

1. **Peak memory has little support.** The peak stiffness vanished except at 0.3%. Even here the slider + peak recovers only 8.2% of the observed mean decline. The matching reversible slider-spring predicts +0.42 J/m³ and Maxwell + peak predicts +7.04. In the new OHA-GEL pair the observed changes have opposite signs (+5.63 and −2.34). All OHA-GEL fits remove their proposed weakening or peak component.
2. **A better stress score can hide worse mechanisms.** The weakening law predicts smaller loops on all 15 alginates. It gives almost the same change to all five members of a group despite substantial observed differences. For 1.2%, its absolute error in area change averages 23.53 J/m³ against 19.59 for the original slider. For 0.3%, its second-to-third change is −27.96 against −5.61 observed. Combined gives −5.27 there but −14.01 against −5.71 at 1.2%. No reliable control of later-cycle magnitude follows from the first direction.
3. **A second independent observable matters.** For 0.3%, weakening raises the average absolute error in first-to-second compression stress change from 98.53 to 105.12 Pa. Combined reduces that error to 46.60 Pa. The tension counterpart changes from 82.01 to 193.31 and 115.01 Pa, respectively. The measured mean tension change itself switches from −82.02 to +28.82 Pa at native sampling, so that single instant is an unstable discriminator. For OHA-GEL B1-S1, area change switches from +1.83 to −0.18 J/m³. Keep both cadences.
4. **First-cycle data constrain little about later weakening.** At 0.3%, λ = 0.24, 0.48 and 0.96 lie within 1% of the optimal calibration error after refitting other coefficients. Mean predicted changes span −92.76 to −60.08 J/m³, all more negative than the measured mean. The winning Y = 0.005 is the smallest trial limit. The parameter search should not be interpreted as identifying molecular yield.

### What happens while the gap hardly changes?

For each compression maximum and tension minimum, take the contiguous interval within 0.0002 strain of that sampled extremum. Require ≥1 s and no missing interval. Subtract the first 0.25 s mean stress from the last 0.25 s mean, integrating piecewise linearly at the measured cadence. Drive the laws with the actual small gap changes. `dwells` in [coupled.json](coupled.json) stores start, duration, strain change, observed stress change and predictions. Suffixes 1, 2 and 4 are strain tolerances in units of 0.0001. This separate diagnostic was introduced after the first fits.

All 18 compression windows on the six withheld alginates showed falling nominal stress at the central tolerance, at both cadences. They are repeated observations on six specimens. Primary windows lasted 2.75–3.93 s. Absolute mean-to-mean strain drift stayed below 0.00019. Mean changes were −87.45, −125.82 and −106.63 Pa by group. Compare **mean absolute errors** in the same change, pooled over these 18 windows.

| Cadence and window | Measured mean, Pa | Slider | Weakening | Maxwell | Dual | Combined |
|---|---:|---:|---:|---:|---:|---:|
| Primary, 0.0001 | −81.79 | 83.09 | 83.10 | 57.04 | 68.56 | 64.70 |
| Primary, 0.0002 | −106.63 | 107.38 | 107.41 | 67.93 | 86.06 | 82.54 |
| Primary, 0.0004 | −138.68 | 140.06 | 140.06 | 86.14 | 111.17 | 106.43 |
| Native, 0.0002 | −110.66 | 111.19 | 111.27 | 70.71 | 89.23 | 83.67 |

One primary compression window changes direction at the tightest tolerance. Widening the window also changes its duration and proximity to moving actuator segments. No pure stress relaxation constant is identified. The irreversible branch is rate-independent and cannot change stress during a perfectly fixed gap. A parallel relaxing branch helps, but the simpler Maxwell law still wins this diagnostic at every tested width and both cadences.

**Next independent experiment.** Predeclare axial rates, amplitudes, true constant-gap holds, free recovery durations and drainage conditions. Measure fixture compliance with a separate standard. Observe optical strain, force, pore pressure and exchanged fluid mass together. At matched nominal strain rate vary specimen radius, then vary rate at fixed radius. Compare one high excursion against repeated smaller excursions with similar total path length and challenge both histories at a common amplitude. Vary rest time before the same challenge. Peak-only and cumulative weakening give different dependence on the path. Neither predicts time-dependent restoration of strength by itself. Hold back a complete batch, rate and rest duration. No current fit warrants Studio integration as material physics.

## Reproduce

Run here in a checkout retaining `../../lipids-viii/porous`. The full run requires NumPy and SciPy. Tested with Python 3.14, NumPy 2.6.0 and SciPy 1.18.1. The gallery generator alone needs only Python's standard library and the four JSON files. The reference checks require the original 184,188,599-byte ZIP, verified before reading by SHA-256 `640cd0b3745083fe3a3e38f018d1ca448dc479bb6ff8397e1ae5026148b26621`. No archive paths are extracted. Choose fresh output locations.

```sh
python3 -B -m unittest -v test_conditioning
out=$(mktemp -d)
curl --fail --location 'https://zenodo.org/records/18171138/files/data_OHA-GEL_ADA-GEL_Alg.zip?download=1' -o "$out/raw.zip"
python3 -B run.py "$out/raw.zip" "$out/scores"
python3 -B coupled.py "$out/raw.zip" "$out/scores/coupled.json"
python3 -B gallery.py "$out/conditioning.html"
python3 -B plate.py "$out/comparison.svg"
```

The first analysis recomputes eight primary laws and the weakening follow-up, checking historical VIII controls and the complete references at both cadences. The second recomputes the parallel arms and near-holds, using the referenced fits for earlier controls. Individual `mse` entries are in Pa². Signed stresses at the sampled extrema are in Pa. `area`, `work_J_m3` and `loss_J_m3` are in J/m³. Model work and loss integrate the entire retained input including the pre-cycle segment. A score ending `21` concerns cycle 2 minus 1 and `32` concerns cycle 3 minus 2. Sign scores count the fraction agreeing in sign, without a deadband, so roundoff-sized changes have no mechanistic significance.

On one local verification run the two commands took 25.48 s and 18.75 s respectively, with a maximum process footprint by resident set size of about 665 MiB. All four JSON outputs matched byte for byte. The portable comparator uses 10⁻⁸ absolute and relative tolerances on floating values. A different selected grid optimum or inactive arm warrants investigation. These tolerances describe computational reproduction only. Ten archive-free tests include work quadrature, reversal and partition invariance, invalid states, gap exclusion, known-parameter recovery and contamination of held responses to test the split. The weakening arm had whole-record absolute work imbalance below 6 × 10⁻¹⁴ J/m³ in the reported fits. Optional `node check-viewer.cjs` with Playwright and Chromium checks the offline controls, CSV, gaps and mobile width. No Studio application dependency.
