# Qualification • what holds up

**30 December 2026 · R2 · [GS-2026-003](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-003)**
The [original RATE legend](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/lab/LiftView.java#L181) rounded the upper limit to 2 × mean. The colour scale has always saturated at **1.6 × mean**. The calculation, probe values and conclusions are unchanged.

## R2 display regression

The key and probe could overlap. R2 reserves separate space for them, marks the observation tick explicitly and displays the graph duration to 0.01 s so that a final 0.05 s interval remains visible. Historical plates and the [original verification record](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/Verification.md) remain available. Regenerating a plate with R2 changes its typography.

The [desk test](lab/LiftDeskTest.java) checks the actual rendered key and probe against expected text, verifies the colours at the endpoints and tests fractional and integer labels. For initially uniform viscosity and nonzero radial flow, the analytical profile divided by its depth mean is 6z(1−z) for normalised height z. The test integrates this over each layer and checks the displayed field before rounding. At 3.00 s (tick 60), the Return profile at layer 10 reads 1.49 × mean to two decimals in both editions. Use the [reproduction instructions](README.md) and check the unchanged [numerical hashes](results.sha256).

To see this example after the full run, set `out` to its output directory. From this investigation’s directory, use a fresh shot file and output image.

```sh
printf '%s\n' '0 60 PROFILE RATE 0 24 1 10 Radial flow density' '1 60 PROFILE RATE 0 24 1 10 End' > "$out/Rate.mshot"
java -Djava.awt.headless=true -cp "$out/classes" org.gastronomica.research.LiftPlate \
  "$out/Return/history.lift" "$out/Rate.mshot" 1920 0 "$out/Rate.png"
```

[Acceptance checks](Criteria.md) · [Model](Model.md) · [Numerical sweep](Sweep.csv) · [Joint refinement](Response.csv) · [Independent references](Continuous.csv) · [Reproduction hashes](results.sha256)

These are original computed results. No physical apparatus was built, no physical coefficients were calibrated and no real material was validated. Timing is wall time on one Apple Silicon M2 Max during development. Floating-point and rendering differences between machines remain possible. Preserve the original records when investigating a disagreement.

## A pressure measurement changes the answer

Rerunning [XVII](../lipids-xvii/source/README.md) gives two fixed-gap experiments with exactly the same analytical collection history. At 5 s both collect 4.63638 µL. One initially carries 10.116 mN and the other 4.565 mN. The distinction is the pressure map and the effective area. In the new **Small** trial the finite chamber delivers 2.491 µL over 24 s without ever unloading the stops. **Sealed** retains its initial liquid. **Servo** drives the gap from 80 to 83 µm over three seconds, holds it and collects 9.035 µL, leaving the missing volume in the gap and source. Signed net actuator work is −8.33 nJ. **Release** reproduces the full-open constant-viscosity wall but allows motion. Its first return is at 7.205 s on the default grid. The old 4.888 s clamped overload window is not a flight time.

## Checks independent of the moving solver

* [verify.py](verify.py) evaluates XVII's continuous Bessel series, avoiding the annular mesh. At 512 rings the relative errors in fixed force, flow and the impermeable Stefan speed are 4.59, 3.91 and 3.81 parts per million. All reduce by more than 3.5 per doubling over 8–512. Stefan closure is v = −2 F h³/(3π μ R⁴). An initial test mistakenly used 8 instead of 2 and failed. Integrating the parabolic radial pressure gives the coefficient above.
* For the open uniform wall the pressure field is the unit Bessel solution multiplied by (P−v/C). A fourth-order Runge–Kutta integration at 2 and 4 ms plus linear return localization independently yields h(3 s) ≈ 86.34078 µm, P ≈ 45.0094 Pa, return 7.19959 s. The [continuous table](Continuous.csv) has no header. Fixed rows give case, rings, force N, flow m³/s, velocity and Stefan reference in m/s. Moving rows give case, rings, h(3 s) m, P(3 s) Pa and return s. As rings increase 16→256 and dt decreases 6.25→0.390625 ms, absolute return error decreases 52.71→0.179 ms. The last height and pressure errors are 0.257 nm and 0.000135 Pa. This is a check on hydraulics at fixed viscosity.
* At all 481 observations in each of twelve journals, reconstruct cumulative flux from every port and volume change, the pressure integral, total force, inventory, clock, mean temperature and reverse flow. Check work and heat residuals at every substep. Across the [response series](Response.csv), peak sampled absolute residuals were 5.35×10⁻²¹ m³ or less, 1.72×10⁻¹⁹ J mechanical and 3.07×10⁻¹¹ J thermal or less. The default opening run reached a maximum local flux defect 9.73×10⁻²⁴ m³/s and force defect 6.94×10⁻¹⁸ N. Source free energy lost appears as heat or work. Through dissipation included about 375.2 nJ in the wall and 124.8 nJ in the film by the end.
* **Backflow.** A one-way trial rejected closing while the centre exceeded chamber pressure. Near the centre liquid can return through the wall, with greater outward flow elsewhere. Peak observed return in Through was 0.000566 µL/s. [LiftChecks](lab/LiftChecks.java) reconstructs the midstep using a prescribed velocity and checks the **lid alone**. Omitting the return correction would lose 3.37×10⁻¹¹ J in the selected step even if the combined balance passed. Identities of individual parcels are unresolved.
* The former endpoint implementation could reject uniform 35 °C solely through roundoff. The bath-relative solve passes exact uniform 35 and 65 °C in [Core tests](../../engine/core/src/test/java/org/gastronomica/BearingTest.java). The suite refuses zero clearance, temperature outside evidence, excess counterbalance, penetration, starvation and nonfinite inputs. Renaming a calculation changes the journal header only. The label-stripped state sequence is identical.

## Heat feedback, time and resolution

A free and a held lid use the same full wall, 10 µL chamber, initial 38 °C, bath 60 °C, net 5 mN and 300 N/m. Gold stops offer a parallel thermal path while engaged. Area-normalised static conductance at rest is 2352.46 W/(m² K) with stops versus 1875 through the film alone. The measured quantity in a physical fixture should be the heat rate including both routes.

| Through vs Clamp | Free | Fixed |
|---|---:|---:|
| Power at 1 s, W | 8.102 | 9.691 |
| Power at 4 s, W | 2.294 | 1.870 |
| Heat in by 3 s, J | 22.888 | 25.098 |
| Lid at 3 s, °C | 53.812 | 55.411 |
| Phase gate fraction at 3 s | 0.921 | 1 |
| Liquid left in chamber at 3 s, µL | 6.123 | 6.263 |

[feedback.py](feedback.py) derives instantaneous bath power from flux times A plus engaged stop conductance times bath minus lid temperature. At 2.90 s the moving case has higher power and still lags by 2.21 J. A cooler lid maintains a larger gradient despite higher resistance. Smaller gate opening can coexist with more net delivery because chamber backpressure differs. Removing the bypass in **both** arms reduces the 3 s lid difference to 0.141 K. Only the thermal insert transforms. No comparison introduces a moving wet front. The contact switch and chosen bypass remain major unmeasured assumptions.

| Layers / rings / step ms | Departure s | Peak lift µm | First return s | Cooled return s | Lid at 3 s °C | Max sampled return µL/s |
|---|---:|---:|---:|---:|---:|---:|
| 24 / 48 / 2.5 | 0.4950 | 4.1610 | 6.71704 | 7.56744 | 53.8119 | 0.000566 |
| 48 / 96 / 1.25 | 0.49375 | 4.1576 | 6.71318 | 7.56369 | 53.8132 | 0.000575 |
| 96 / 192 / 0.625 | 0.493125 | 4.1568 | 6.71204 | 7.56261 | 53.8138 | 0.000578 |

Cooling at 3 s slows the return despite closing the ports. The branch retains 4.384 µL at 24 s versus 0.0392 µL still hot. Reheating at 7.5 s gives 0.0978 µL and no second departure resolved at 20 Hz. Do not infer absence of all sub-frame events. Safflower, canola and olive viscosity substitutions at the default resolution give peaks 3.092, 3.883 and 4.161 µm, returns 5.817, 6.480 and 6.717 s. They share a hypothetical wall, thermal properties and gate. No measured fat specimen or complete recipe is represented.

**Separate axes.** In Sweep, R8→R512 changes opening 4.315→4.157 µm and return 6.863→6.713 s. T1→T160 changes the step from 50 to 0.3125 ms and return 6.7515→6.7158 s, with onset 0.5000→0.4925 s. At 2→128 depth layers the first cell temperature at 50 ms changes by 5.44 K despite less than 0.001 µm peak difference. The cell centres themselves move. [Response.java](Response.java) therefore also averages the two cells bracketing h/8. At 8→256 layers with 1.25 ms steps this estimate changes 57.2803→57.2812 °C. Do not report first-cell changes as pointwise errors or infer a local physical temperature distribution from this radial mean.

**Sensitivity and failure.** K0→K3000 reduces peak 6.114→1.098 µm. A 50 µm stop gives a 10.234 µm excursion. At 120 and 140 µm there is none. Every change of initial clearance changes prefill. With fixed integrated nominal wall conductance, equalCORE, equalALL and equalRIM give peaks 6.432, 4.161 and 2.506 µm. The separate Core.rig and Rim.rig controls instead hold conductance per open area fixed. Net loads 11–15 mN stay down. A 9 mN run shows only about 11 nm peak. Refinement changes the first return from 2.084 to 1.423 s, just after departure. This apparent repeat contact is unresolved even though peak and final collection look stable.

A short 400 Pa, 32 mN open-wall control originally missed the entire excursion in one 0.1 s step with a passing energy balance. The subdivision guard now detects a 1.436 µm peak, still below 1.660 µm at 2048 steps. Refined return is 0.056103 s versus 0.06294 s with the guard alone. In the 16-corner perturbation of clearance, charge pressure, wall and load, three cases stay down, twelve open and one fails. **Corner9** (82 µm, 95 Pa, 0.8× wall, 7.5 mN) hit repeated subdivisions at all three joint resolutions. The run is refused and logged, omitted from numeric rows. With no parallel thermal path that same control remains down. The discontinuous stop conductance needs assessment. No probability of opening can be inferred. Input scales are in [Evidence](Evidence.csv).

## Reproduction and performance

Twenty-four simulated seconds at 24 layers, 48 rings and 20 substeps per record took 0.048 s in a warm Java process. Varying only rings to 512 took 0.137 s, only layers to 128 took 0.190 s and only substeps to 160 took 0.370 s. Journals were about 158 kB, increasing to 558 kB at 128 layers. These timings exclude export and replay. The separate response sweep took 7.73 s, maximum resident size 379,224,064 bytes using a 512 MiB heap limit. Work per substep scales linearly with rings plus layers in this reduced model, subject to contact splitting. The high-resolution hydraulic fields are recomputed from the state. A timestep is not a video frame.

A fresh process restores tick 119, then compares complete bytes and both exports. A second branch restores tick 60, changes only the bath and matches direct calculation. The desk test also refuses edited history and corrupt records, checks 12×, cancellation and a 153,600-step run. SHA-256 provides corruption detection, not authentication. Byte comparisons and full film recreation are same-environment checks. For a different runtime inspect residuals, flags, convergence and reference errors before deciding whether a difference is acceptable. Do not replace the reference files to make a test pass.
