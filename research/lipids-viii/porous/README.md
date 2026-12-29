# After the first reversal

[Open the offline instrument](cycles.html) after downloading the folder or the HTML file alone. Select a specimen, a cycle and a model. The two plots link a point in the stress–strain plane to its time. Replay at 12×, rewind, seek or export the displayed points. The instrument needs no installation or connection.

**The measured loop became smaller on the second cycle in all 15 specimens. Both fitted memory laws predicted an increase in all 15.** Choosing the smallest stress error alone would have hidden this failure. This test adds reversals to the one-way holds studied in [Lipids VII](../../lipids-vii/evidence/PVA.md). It tests the force response of compliant cylinders. It cannot establish how much liquid flowed or how much deformation was permanent.

## Evidence and attribution

Jessica Faber, Markus Lorke, Shanice Heidenreich, Anja Bosserhoff, Aldo Boccaccini and Silvia Budday (2026). [Experimental data of OHA-GEL, ADA-GEL and alginate hydrogels for hyperelastic parameter identification](https://doi.org/10.5281/zenodo.18171138). Zenodo, record 18171138, 7 January. [Associated publication](https://doi.org/10.1016/j.bioadv.2026.214983). The data in this folder, including derived traces and score summaries, carry [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changes include subsetting, unit and reference conversion, resampling, segmentation, model comparison and visualisation. No endorsement is implied. No original ZIP, article text, figures or private dependencies are bundled. AI-assisted research software.

The source distinguishes the raw observations from direction-averaged hyperelastic curves. Use only the first three axial cycles in the raw alginate files. The analysis uses directory labels aligned to the deposit, since some filename suffixes use inconsistent decimal conventions. The percentages are group identifiers. Inferring a composition response from comparisons between groups would confound geometry, batch, date and strain rate.

| Register item | Origin and units | Scope and uncertainty |
|---|---|---|
| Protocol | Deposit reports nominal axial ±15% at 40 µm/s | Cylinders, three cycles. Use the actual gap and timestamps including pauses. Other later records and other gel families excluded by design. |
| Inputs | Measured time s, gap µm, encoder rad, signed normal force N, supplied radius m per specimen | Across the 15 files, initial gaps about 1.745–4.578 mm and radii about 3.047–3.991 mm. The 724,605 raw rows include baseline observations through each third return. No independent numerical error bars on these readings used here. |
| Derived | Median gap h₀ and force F₀ over the first second. Engineering strain e = 1 − h/h₀. Stress y = (F − F₀)/(πr²), Pa | Compression positive. Force changes relative to the first reading, conditioned on that specimen's initial force and geometry. Neither local tissue strain nor true stress. Radius errors enter quadratically. Preload, fixture compliance, slip and edge adhesion remain possible confounders. |
| Time and state | Zero initial branch strain at record start. Externally imposed gap. No later retare or reset | Sampling about 4.096 ms. Three 0.516096 s missing intervals affect third cycles in the 0.6% files B1-S3, B1-S5 and B1-S6. An assumed linear input bridges each gap for state propagation only. Do not score the missing interval or quote whole-loop area for that cycle. |
| Fitted | Effective branch stiffnesses in Pa, relaxation time in s or slip limit as strain | Group-specific, no transfer to lipids or foods. Profiles and leave-one-out sensitivity below quantify selection fragility. No parameter confidence intervals or independently known stiffnesses. |
| Unmeasured here | Pore pressure, expelled volume, spatial strain, thermal history, permeability, apparatus calibration, unloading at zero force | No inferred drainage, recovery constant, permanent set, temperature law or physical validation. No calibration of the separate receiver experiment. |

[Zhao et al.](https://doi.org/10.1063/1.3343265) found different size dependence for stress relaxation in ionically and covalently linked alginate. [A separate compression study](https://doi.org/10.1063/1.3517146) inferred hydraulic properties for fully swollen covalent gels under specific boundary conditions, with indentation for comparison. Neither supplies a permeability or a relaxation time for these specimens. A relaxing force is compatible with several mechanisms.

## What was held back

The [test design](PLAN.md) preceded the fits. Sort the five raw file identifiers per group. Estimate separately on the first cycle of the first three units. Test later cycles on those units and all cycles on two additional units. The latter are B1-S4/S5 for 1.2%, B1-S5/S6 for 0.6% and B2-S6/S8 for 0.3%. All eligible units retained. This is a within-deposit predictive assessment. Common batches preclude a claim of independent replication. The per-cycle observations from one specimen are correlated.

Locate the first six alternating excursions beyond absolute strain 0.099. Score from the first compression crossing +0.001. Separate cycles on the first return to nonnegative strain after each of the first two tensile excursions. End at the last return above −0.001 after the third tensile excursion, before subsequent protocols. The angular encoder range must be below 0.0001 rad and the extreme strains within 0.001 of nominal. These are segmentation and quality checks, not inferred material thresholds. The primary analysis uses every 24th raw row plus cut points and gap endpoints. Each cycle receives unit weight, with trapezoidal time weights within a cycle. The calibration, repeat and whole-specimen scores below are square roots of means of the respective cycle mean-square errors.

## Four competing descriptions

The reference spring uses σ = K e. The split spring uses σ = K₊ max(e,0) + K₋ min(e,0). Each memory model adds a parallel stress Kᵦ q to the split spring. Fit nonnegative stiffnesses by least squares at each candidate parameter and select the smallest estimation error. Zero stiffness is allowed as a nested limiting case and reported explicitly. This operational interpretation of the plan's positivity rule prevented a spurious negative tension stiffness.

* **Maxwell branch.** For constant interval slope v = Δe/Δt, solve dq/dt = v − q/τ exactly. Write a = 1 − exp(−Δt/τ). Then q₁ = (1 − a)q₀ + τva. Work per Pa is vτ[q₀a + v(Δt − τa)]. Search τ = 2^(n/2) s for integer n from −6 to 16.
* **Slider.** An elastic element in series with ideal dry slip. Return q₀ + Δe to the admissible interval [−Y,Y] by moving the excess into slip. Dissipation per Pa is Y|Δe − Δq|. This is a constitutive assumption with an explicit slip ledger. No raw observation is bounded. Search Y in 0.005, 0.01, 0.02, 0.04, 0.06, 0.08, 0.10, 0.12, 0.14.
* Stored energy per reference volume is half the stiffness times squared elastic strain in each branch. Work minus storage change gives dissipation. Reject step losses below −10⁻⁹ J/m³ and whole-record imbalance above 10⁻⁷ J/m³. The analytical ramp, hold, reversal, no-slip and partition tests check these bookkeeping laws. Mechanical energy here describes the simplified constitutive response alone.

## Results

| Group | Model | First-cycle fit, Pa | Repeat, Pa | Withheld specimens, Pa | Fit stiffnesses, Pa | Memory parameter |
|---|---|---:|---:|---:|---|---|
| 1.2% | Linear | 348.45 | 303.35 | 338.00 | 8358 | — |
| | Split | 254.92 | 256.74 | 302.78 | 10744, 5970 | — |
| | Maxwell | 187.01 | 283.05 | 324.98 | 6424, **0**, 5992 | 45.25 s |
| | Slider | 188.26 | 226.53 | **280.32** | 10140, 5365, 18636 | 0.010 |
| 0.6% | Linear | 213.41 | 185.42 | 288.43 | 3184 | — |
| | Split | 175.85 | 159.42 | 240.63 | 4358, 2010 | — |
| | Maxwell | 131.50 | 149.79 | 206.91 | 4052, 1658, 4394 | 2.83 s |
| | Slider | 133.63 | 142.00 | **203.27** | 3893, 1545, 12664 | 0.010 |
| 0.3% | Linear | 417.14 | 306.39 | 245.38 | 3830 | — |
| | Split | 360.40 | 263.35 | 246.71 | 5713, 1955 | — |
| | Maxwell | 294.30 | 260.38 | 263.38 | 5370, 1572, 10195 | 1.41 s |
| | Slider | 307.29 | 247.33 | **238.17** | 4764, 1005, 43593 | 0.005 |

The relaxing branch wins the estimation score in all three groups. On withheld specimens it loses even to the split spring at 1.2% and to the linear spring at 0.3%. The slider has the best pooled withheld stress score in each group, but misses important observables. At 1.2% its withheld return error is 261 Pa compared with 384 Pa for the split spring, while outwards it is worse at 283 versus 216 Pa. At 0.3% the selected slip limit is at the search boundary. At 1.2% two relaxation times, 32 and 45.25 s, lie within 1% of the minimum estimation error. At 0.3% this set spans 0.5–2.83 s. These profiles illustrate weak identification. Neither the slider nor its fitted constants are recommended for predictive integration.

### Secondary checks after scoring

Signed loop area integrates nominal stress against strain, adding a straight closing chord between near-zero-strain endpoints. This removes constant tare dependence without inventing a measured connecting path. A change in stored energy, clamp motion and specimen recovery can all contribute. Treat these as diagnostic areas. The table gives **group means** over all five specimens from separately refitted native-cadence analyses, first → second, in J/m³.

| Group | Derived from observations | Maxwell | Slider |
|---|---:|---:|---:|
| 1.2% | 92.4 → 70.0 | 90.7 → 95.8 | 103.7 → 104.5 |
| 0.6% | 85.9 → 57.6 | 78.5 → 84.4 | 69.7 → 70.3 |
| 0.3% | 122.7 → 71.6 | 144.1 → 152.0 | 123.6 → 124.0 |

The measured ratios range from 0.496 to 0.849. The first two cycles are complete throughout. Both fitted alternatives miss the direction on every unit, including the six wholly withheld ones. A reversal loop by itself cannot separate irreversible slip from slow reversible recovery. The closing chord was a post-fit diagnostic. Preserve it as a future target on fresh data.

* Native cadence and, separately, a force baseline taken 1.5–0.5 s before the first +0.001 crossing preserved the model winners and selected parameters. At 0.3% the later tare leaves only 0.20 Pa between slider and linear withheld errors.
* Omitting one calibration unit at a time changes the withheld winner in two groups. At 0.6% without B1-S3, Maxwell beats slider 231.86 to 232.56 Pa. At 0.3% without B2-S1, linear wins with 314.39 Pa against 357.57 Pa for slider. These are sensitivity checks, not independent validations.
* For new evidence, record synchronized load, true specimen dimensions, boundary pressure and fluid balance. Calibrate the fixture independently. Vary specimen size and drainage resistance independently at matched strain rates. Include force-free recovery over multiple rest periods followed by identical reloads. Hold out a batch, loading rate and rest interval before testing any evolving-memory law.

## Reproduction

Use a Python environment with NumPy and SciPy. The tested environment used Python 3.14, NumPy 2.6.0 and SciPy 1.18.1. The full run needs a separate 184,188,599-byte ZIP and a few MB of output. No data download is needed for the seven tests or the HTML viewer. Run in this folder. Pick a new destination because outputs are created exclusively.

```sh
python3 -B -m unittest -v test_cycles
out=$(mktemp -d)
curl --fail --location 'https://zenodo.org/records/18171138/files/data_OHA-GEL_ADA-GEL_Alg.zip?download=1' -o "$out/raw.zip"
python3 -B cycles.py "$out/raw.zip" "$out/primary.json"
python3 -B cycles.py "$out/raw.zip" "$out/native.json" --stride 1
python3 -B cycles.py "$out/raw.zip" "$out/late.json" --late-tare
python3 -B sensitivity.py "$out/raw.zip" "$out/primary.json" "$out/native.json" "$out/late.json" "$out/check.json"
python3 -B gallery.py "$out/raw.zip" "$out/cycles.html"
```

The archive SHA-256 is `640cd0b3745083fe3a3e38f018d1ca448dc479bb6ff8397e1ae5026148b26621`. The scripts check this before reading and never extract archive paths. The sensitivity command compares all archived primary and sensitivity fields, with 10⁻⁸ relative and absolute tolerances for floating point. These tolerances concern numerical reproduction. They do not quantify measurement uncertainty.

[cycles.json](cycles.json) includes source files, per-cycle predictions summarized as errors, parameter profiles and signed open-path work. Per-cycle `mse`, `out`, `back` and `tip` are squared errors in Pa². Outward and return split by change of absolute strain, with intervals of mean absolute strain ≥0.149 counted separately as tips. `complete=false` marks partial work and stress integrals. `modeled_loss` pertains to the whole model cycle including the gap assumption. [sensitivity.json](sensitivity.json) carries the distinct native closed-chord diagnostics and robustness tests.

The gallery generator uses the checked-in fitted coefficients and reads the verified archive again. Its diagrams join a display subset of the primary samples, every fourth plus endpoints adjacent to missing spans. Rounding at four decimal places in s, strain percent and Pa and connecting lines are for display only. There is no model calculation during playback. The optional `node check-viewer.cjs` test requires Playwright and Chromium. It checks all 180 combinations offline, CSV export, playback controls and viewport width. No Studio changes are required.
