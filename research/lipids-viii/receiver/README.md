# Can a collector hide a reversal?

**Yes, in this controlled calculation.** At 165 s the bath gains 0.05871 µL/s while the plug draws 0.08780 µL/s back from the same chamber. At 365 s the signs reverse. The chamber's changing inventory reconciles both observations. Treating its outlet as the specimen flow would get even the direction wrong.

This is a **synthetic** experiment with a saturated, isothermal plug and a continuously wetted return line. No new apparatus or food measurements are claimed. The independently constrained part is the experimental *design*. Fit an empty rig before attaching the specimen, then try to falsify that fit. The calculation extends the [Lipids VII confined column](../../lipids-vii/Column.md) unchanged.

## Reproduce or try a different boundary

Use a JDK 21, Python 3.9+ standard library and a POSIX shell. From the repository root, choose fresh directories.

~~~sh
src=research/lipids-viii/receiver
sh "$src/run.sh" receiver-run
# A separate 720 s history with a narrower inlet, same compliance and outlet
sh "$src/run.sh" another-line 4 2 0.1
# Optional exact fixture comparison for matching environments
(cd receiver-run/series && shasum -a 256 -c "../../$src/reference.sha256")
# Optional extra control checks with Node 18+
node "$src/check-viewer.cjs" receiver-run/series/Receiver.html receiver-run/series/plug.csv
~~~

Open **`receiver-run/series/Receiver.html`** directly in a modern browser. Choose a case, pause or seek in 5 s increments. Try the sealed outlet, then compare either fitted plug with the reference at 160 and 165 s. The dots are selected numerical observations. The playback speed changes only the wait between samples. The CSV download contains all eight histories at full recorded precision. Rewind returns to the first stored sample at 5 s. Initial conditions are given below.

For the optional run, pass positive finite `R C G` in kPa·s/µL, µL/kPa and µL/(s·kPa) respectively. This runs the same solver and balance checks, writing only `series/custom.csv`. Arbitrary inputs can be rejected, including depletion, tension and solver failures. All other inputs are explicit in [Blank.java](Blank.java) and [Transfer.java](Transfer.java). The regression checks refer to the supplied protocol. Keep changed experiments separate. Never fit the inputs to the test hashes.

[reference.json](reference.json) contains compact numerical comparisons. [audit.py](audit.py) checks numerical tolerances, independent analytic superposition, boundary identities, historical anchors, two solver paths, cumulative ledgers, perturbation trials and refinement. The SHA-256 manifest is an additional byte comparison. Different line endings, runtimes or formatting can change hashes. The fixture build used OpenJDK 21.0.13.1 and Python 3.14.9 on arm64 macOS. No browser, Python packages or network access are needed for calculation.

## First remove the specimen

Use a rigid, negligible-storage pressure port to apply known gauge pressure `u` to the inlet of a liquid-filled line. Let `P` be chamber pressure and `q, y` be the signed inlet and outlet flows. The bath stays at zero gauge. In kPa, µL and seconds,

~~~text
q = (u − P)/R          C dP/dt = q − y          y = G P
S = R + 1/G            τ = C/(G + 1/R)          τ dy/dt + y = u/S
~~~

Only **two combinations** of the three unknowns enter the entire outlet response. Starting from zero, every split `0 < R < S` with `G = 1/(S−R)` and `C = τ(G+1/R)` gives the same `y` under *any* prescribed `u(t)`. Integrating to bath volume cannot add information. Inlet volume, chamber pressure or an independently calibrated absolute conductance can. This ambiguity depends on which quantity is imposed. With a prescribed **flow** the inlet resistance is invisible to the chamber equation.

* **Two readings.** Start each trial relaxed. Step to 6 kPa, read instantaneous outlet rates `y₁, y₂` at 2 and 4 s. Then `a = y₂/y₁ − 1`, `τ = −2/log a`, `S = 6(1−a)/y₁`. Require `0 < a < 1`. A saturated transient, a vanishing signal or a split near the limits makes inversion ill-conditioned.
* **One additional observation.** A simultaneous chamber tap at 2 s gives `G = y₁/P₁`. Alternatively change only the outlet valve, relax, repeat, and estimate a second `S, τ` pair. If `R, C` are constant, `τS = RC(S−R)`. Two distinct settings determine the line's slope `RC` and its horizontal intercept `R` without knowing either valve conductance. Reject nonpassive, indistinguishable or inadmissible splits. A first equality-only guard failed because 11 reconstructed as 11.000000000000005. The implementation rejects gaps within 64 representable spacings of the resistance scale. This numerical guard cannot substitute for sensor uncertainty.
* **Challenge.** Neither pressure taps nor a third valve enter the two-valve fit. At a tap compare observed `P` with `y/G_fit`. On a third pulse with measured `S₃` compare observed `τ₃` with `R_fit C_fit (1−R_fit/S₃)`. Each check can refute shared line properties. Neither identifies which component changed. Compensating changes can remain invisible.
* **Different forcing.** The withheld blank uses 3, −0.75, 1.25, 0 kPa over 0–6, 6–12, 12–20, 20–30 s. Exact piecewise pressure integration includes inlet work `∫u q dt`, stored energy `CP²/2` and dissipation `∫(R q² + G P²) dt`. One kPa·µL equals one µJ. Python independently adds delayed step responses and their integrals. The alias `(5.5, 80/121, 2/11)` and reference `(1, 2, 0.1)` agree in outlet flow to 1.4 × 10⁻¹⁶ µL/s and accumulated volume to 1.8 × 10⁻¹⁵ µL while chamber pressure differs by up to 1.182 kPa. More precise downstream sampling alone cannot separate them.

## Sensor sensitivity and a failed assumption

The base pulse has `S = 11` and `τ = 1.81818… s`. A second setting at 4× conductance (0.4) recovers the original rig to roundoff. If the second compliance is **2.10 instead of 2.00** and both are forced to share one value, both outlet curves still fit exactly. The inferred first rig is `(0.83051, 2.36803, 0.098333)`. An excellent fit can be misleading.

[Blank.java](Blank.java) generates synthetic readings using Java Random seed 82041 per design. In each trial all valves share one gain, offset and sampling delay. Normal standard deviations are 0.5% gain, 0.0005 µL/s offset and 0.01 s delay. Independent read noise has standard deviation 0.001 µL/s and 0.010 kPa. Applied pressure is exact. These are **assumed** scales for a design test. The 4,000-trial estimates below use nearest-rank 2.5th and 97.5th percentiles of accepted estimates divided by the actual first-setting parameters. Failed inversions remain counted. Correlation uses accepted R and C.

| Observations | Invalid / 4,000 | R range | C range | Correlation |
|---|---:|---:|---:|---:|
| One tap | 0 | 0.841–1.156 | 0.856–1.199 | −0.990 |
| 0.9× valve | 1,209 | 0.114–4.369 | 0.338–8.112 | −0.059 |
| 0.1× valve | 931 | 0.073–3.510 | 0.378–12.563 | −0.060 |
| 4× valve | 0 | 0.912–1.084 | 0.950–1.065 | −0.957 |
| 4× valve, changed compliance | 0 | 0.735–0.921 | 1.101–1.296 | −0.977 |

A large resistance change can still be a poor choice when the restricted outlet produces very small signals. The near and restricted cases also have severe selection bias. The ranges are conditional simulations, unsuitable as physical confidence intervals.

A separate test fits the first and 4× settings. For each diagnostic use the 95th percentile of **absolute** residuals in 4,000 other stable-line trials (seed 82100) as threshold. Evaluate on independent stable (82101) and changed (82102) sets. All inversions succeeded. Only the 4× setting changes compliance. The two additional settings are separate diagnostics. Rates share synthetic perturbations and must not be multiplied as independent probabilities.

| Withheld channel | Threshold | Stable alarms / 4,000 | Drift alarms / 4,000 |
|---|---:|---:|---:|
| Tap at 1× | 0.08481 kPa | 207 | 1,226 |
| Tap at 4× | 0.11188 kPa | 197 | 3,797 |
| Third valve at 2× | 0.03590 s | 191 | 1,332 |
| Third valve at 10× | 0.05585 s | 198 | 3,996 |

For these settings the 2× check interpolates between the fitted resistances. The 10× setting tests an extrapolation at higher flow. Its leverage is useful here, conditional on linearity, equal compliance at the challenge valve and the declared error law. Real valves may add pressure dependence, bandwidth limits, dead volume, hysteresis or heating.

## Transfer to the column

[ConfinedColumn](../../../engine/core/src/main/java/org/gastronomica/ConfinedColumn.java) supplies the unchanged [Lipids VII law, numerical scheme and energy accounting](../../lipids-vii/Column.md). The specimen starts fully saturated with 376.4 µL of connected pore water, no strain and zero gauge pressure. Compression counts as positive strain. Positive flow points from the sealed end towards the bath. An isolated term for immobile-to-mobile conversion would require new observations. **Here internal redistribution is the volume crossing a midplane fixed to the skeleton.** Gross crossings count repeated transfers. No unique fluid parcels, inaccessible pool, molecular origins, solid damage or evaporation are inferred.

| Parameter | Value | Basis and boundary |
|---|---|---|
| φ₀, α, β, k₀, n | 0.941, 40 kPa, 7, 9.78 × 10⁻¹² m²/(Pa·s), 18.72 | [Kluge et al., equations 9–11 and Table 3](https://pmc.ncbi.nlm.nih.gov/articles/PMC2953276/) and [VII register](../../lipids-vii/evidence/register.json). Inferred fraction and fitted 8% w/v silk-gel coefficients. Mobility includes viscosity. Long, double-drained saline creep and a separate head test cannot validate this fast, single-ended synthetic reversal. No fitted covariance imported. |
| Height, area, grid | 4 mm, 100 mm², 32 equal reference layers, 0.25 s | Synthetic control. Instantaneous force equilibrium, reversible skeleton and one moving permeable piston. End-step stresses with lagged hydraulic resistances. |
| R, C, G, stock | 1 kPa·s/µL, 2 µL/kPa, 0.1 µL/(s·kPa), 30 µL | Hypothetical VII line. Stock remains positive. Absolute initial stock requires weighing or a separate volume measurement. Only changes affect linear response. A detached collection cup would preclude this return route. |
| Load | 0 → 7.5 kPa by 20 s, hold to 160, down to 2.9 by 180, hold to 360. Rise to 5.7 by 390, hold to 480, return to 2.9 by 510, hold to 720 | VII first excursion and an assumed shallower, slower second challenge, linear ramps. Negative gauge readings are allowed. Saturation, no gas and no cavitation are assumptions. |

The piston flux `q` now emerges from the coupled solution. The **surface** liquid pressure equals `P + Rq`, whereas the **sealed-end cell** pressure is the applied stress minus local effective stress. The chamber is external to the specimen. Pressure gradients inside the plug and in the inlet cannot be partitioned by a bath volume alone.

At 160 s the reference has expelled **36.335 µL**, of which **1.726 µL** is stored above the chamber's starting inventory and **34.609 µL** has reached the bath. A sealed outlet stores **12.157 µL** with zero bath flow. In a separate immediate-drain control both storage and resistance vanish.

Force either wrong rig to fit **only** the 160 s bath endpoint. Scale the reference mobility k₀ using 44 bisections over 0.1–10×, retaining all other plug inputs. Bracket and endpoint are checked. No global uniqueness claim follows. Compare the 112 unfit records from 165 through 720 s. Differences are maximum absolute errors against the synthetic reference.

| Assumed rig | Fitted k₀ ratio | Bath µL | Stroke µm | Chamber kPa | Sealed-end cell kPa |
|---|---:|---:|---:|---:|---:|
| One-valve alias | 0.658685 | 1.0517 | 11.358 | 0.492 | 0.540 |
| Hidden compliance change | 1.174783 | 0.1097 | 3.399 | 0.043 | 0.148 |

Despite training errors below 2 × 10⁻¹² µL, the two apparent mobilities move in opposite directions. Correctly transferring the independent two-valve calibration reproduces the complete reference history to roundoff. This is a consistency check within one model family.

## What the measurements miss

At 720 s, **45.059 µL** crossed the piston outwards and **22.304 µL** returned. The chamber lost 0.239 µL relative to its initial stock. The net bath gain is **22.994 µL**, including exchanges in both directions. For 29.50 s overall the two flows have opposite signs, including 1.695 µL returned to the plug during positive bath discharge. The duration includes the converse case too. Signs refer to computed increments. The exact instant of reversal is unresolved.

With calibrated constant C, any interval's signed piston volume is `Δbath + C ΔP`. Summing only negative interval totals in magnitude gives a **lower bound** on gross return, 22.268 µL at 5 s sampling and 19.257 µL at 60 s. Within-bin cancellations survive even perfect volume measurements. This bound assumes exact endpoints. In real data propagate sensor error before interpreting rectified flow.

Every increment checks the lower half volume against the midplane crossing, piston stroke against net expulsion, chamber change against piston minus bath, and applied work against stored elastic and hydraulic energy plus drag and integration defect. Largest recorded discrepancies were 2.35 × 10⁻⁹ µL and 1.24 × 10⁻¹¹ µJ or less. The strict monotonicity audit of cumulative integration defect failed on 14 sealed equilibrium frames. Cancellation in elastic-energy differences gives tiny signed decreases up to 5.56 × 10⁻¹⁶ µJ. The audit preserves and reports those differences and checks against one representable spacing of cumulative work. The solver, raw values and gross-flow checks are unchanged.

For the same 32 layers and 0.25 s, an alternative mixed pressure solve agrees at every recorded time within 10⁻⁸ in each output's displayed units. Refinement uses that solver. Successive maximum changes over matching 5 s records are as follows.

| Refine independently | Bath net µL | Piston return µL | Stroke µm |
|---|---|---|---|
| 16 → 32 → 64 → 128 layers at 1/16 s | 0.002720, 0.000681, 0.000170 | 0.006465, 0.001613, 0.000402 | 0.05968, 0.01494, 0.00374 |
| 0.5 → 0.25 → 0.125 → 0.0625 s at 64 layers | 0.05842, 0.02933, 0.01469 | 0.01354, 0.00667, 0.00330 | 0.6445, 0.3228, 0.1615 |

At 128 layers and 1/16 s the opposed interval is 29.6875 s and return during bath collection is 1.722 µL. Agreement on the sign conflict is stronger than on its exact duration. Neither convergence nor matched balances validate the assumed rig.

## Proposed physical discrimination experiment

1. Calibrate pressure zero and gain, clock alignment, both flow directions, bath weighing, fluid density, temperature, hydrostatic head and independent chamber volume. Use a rigid flow-through substitute at the piston plane. Include the actual filters, fittings, sensor lines and ports. [Ghabezloo and Sulem, section 5](https://arxiv.org/pdf/0903.2748#page=8) separately measured line volume and compressibility in a rock test. The measurement principle is relevant. None of their test coefficients enter this apparatus.
2. Check for leaks, bubbles, pressure-dependent storage and actuator compliance. Block the outlet to measure volume versus pressure. Under controlled steady flow measure inlet and outlet drops separately. Record the **actual** inlet pressure history. A slow actuator requires fitting that history instead of assuming a step. Retain raw signed data with exposure intervals. Do not treat a balance difference as instantaneous flow.
3. Randomise valve order, reset pressure and inventory, repeat both directions, then reserve fresh assemblies, pressure taps and new valve settings for falsification. Characterise drift, lag, within-run correlation and assembly variability before fixing cutoffs. The algebraic two-sample method isolates the information requirement. Use complete traces and instrument response for physical fitting.
4. Measure specimen load and displacement, fluid stock, sealed-end and chamber pressures, surface pressure if feasible, signed bath mass and piston flow. Record return at sufficient bandwidth. Pressure at the chamber alone cannot resolve internal pressure. On the pressure-driven blank, bath flow plus one calibrated pressure tap or a second stable valve setting constrains this particular line. An independent stock observation and a third challenge are important when compliance may change.
5. Hold out complete plugs, return episodes and changed apparatus. Test the balance `area × shortening = bath change + chamber change` against propagated uncertainty. Compare simpler ideal-drain and fixed-mobility controls before attributing delayed recovery to damage. Measure local deformation, saturation and accessible tracer inventory separately to test internal mobilisation. Falsify the model on loss of continuous wetting, bypass, gas ingress or unaccounted storage. See the [VII measurement contract](../../lipids-vii/Validation.md).

All CSV quantities are synthetic inputs, predictions or diagnostics. `blank.csv` is the withheld pressure programme, `calibration.csv` contains pulse and fit parameters, `uncertainty.csv` and `drift.csv` contain simulation summaries. `recovery.csv` records endpoint fits. `plug.csv` and `grid.csv` give cumulative balances and instantaneous end-step quantities. `opposedBack_uL` counts return only during bath collection. `maxErr` fields are running absolute maxima. The console uses ASCII uL and uJ for µL and µJ. Authorship includes AI assistance. No third-party datasets, binaries or remote assets are embedded.
