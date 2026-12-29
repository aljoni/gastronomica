# What passed, what failed and why

[Prior criteria](Protocol.md) · [Scores](reference/assessment.txt) · [Nested runs](reference/fine/samples.csv) · [Recorded failures](reference/refused.csv) · [Receiver checks](receiver/Checks.txt)

## Baseline and historical protection

Both sealed copies of [Lipids XX](https://github.com/aljoni/gastronomica/tree/70b03454189b5aa9bfc598d3ea28ddb39cdfe367/research/lipids-xx) and their manifests were checked before starting the study. An independent restore passed Git object verification. The public edition carries forward the numerical inputs and reference results. Its commit identifies this publication.

The XX full run repeated its dense column, metered extraction, selection test, old receiver failures, packing sweeps through eight layers per axis and 1,444 archived observations. The optional ten-layer extension remains historical. The following selection tests use different distributions. XX removed 0.360 g at 25 °C, then rejected 44.1, 30.6 or 17.1 J on cooling to 22.5 °C depending on selection. XXI uses different masses and four separate synthetic transitions in its algebraic test.

XIX extended regressions and the complete release reconciliation reproduced the inherited heat, pressure, inventory, geometry, oil, access, branch and timestep checks. These include the 512-resolution 0.082525 s butter control. Direct, Closed and Continue passed independent binary reading and reference CSV checks. The 64 s early intervention and continued heating from the 180 s branch remain different controls. No conclusion about the sign of the small gridded pan comparison has changed. Protected food and chicken logic is unchanged.

Full offline clean build with command-line installation into build output only. 598 Core and 64 CLI tests, all passed, no skips. Includes eight confined-bed tests and five head-receiver tests. No installed application or release package was changed.

## Challenging the new calculation

* The analytical one-sided diffusion check gives U(36 s) = 0.3568234. Four to 128 layers at 2048 steps/s reduce absolute error from 0.01504 to 0.0000130. The final two improvements are close to fourfold. This verifies an elastic limit only.
* The [independent Python calculation](oracle/oracle.py) uses the same declared constitutive hypotheses, a different enthalpy inversion and separate bookkeeping. Six layers at 8 steps/s over 720 s, checked at six times. Max differences 1.78 × 10⁻¹⁴ K, 1.44 × 10⁻¹⁸ kg including phase subsets, 1.08 × 10⁻¹³ J per layer and 4.27 × 10⁻¹⁶ strain. Both implementations can share a modelling error.
* At every step Core checks local volume and enthalpy, global species, space, work and energy, stability, admissibility and bounds. Across completed regular runs and follow-up grids, maxima sampled once per second were 3.58 × 10⁻¹⁸ kg by species, 5.88 × 10⁻²¹ m³ overall geometric discrepancy, 2.12 × 10⁻²¹ m³ per cell, 1.94 × 10⁻¹¹ J energy and 3.81 × 10⁻¹⁷ J mechanical ledger. Figures here round upwards. No precision claim beyond the specified tolerances. The exported profiles, including partial histories, also passed direct volume reconstruction in the main sweep.
* Reversing face application from a common snapshot changed sampled temperatures by ≤ 5.33 × 10⁻¹⁴ K and enthalpy by ≤ 2.67 × 10⁻¹⁴ J. This is different from reversing the heat and mechanics substeps. First-order splitting still requires time refinement.
* At 127.5 s, a fresh process restoring the complete record reproduced the parent byte for byte. Closing the outlet and applying 12 °C and 1 kPa from the same instant independently produced matching changed histories at the terminal checkpoint. Parent 152.915938 mg, fork 71.976982 mg. [State hashes](reference/records.sha256). Altered and truncated states reject. Same-host repeatability covers this toolchain. No claim of cross-platform bit identity.
* Separate review reproduced sub-resolution withdrawals, negative absolute pressure before relaxation and the cold-stroke singularity. The independent script, review and receiver checks used AI assistance. They provide numerical scrutiny only.

## Convergence is observable-specific

Main spatial runs use 512 steps/s over 720 s and independently vary layer count. Temporal runs use eight layers and 2 through 128 steps/s. Compare 15 common observation times. A fine pair of layers is averaged in reference volume before comparison. Convert liquid per current volume to liquid per initial volume by multiplying by 1−e. Pressure is compared to 1% of the largest absolute pressure sampled on the finer grid, about 40 Pa. Liquid tolerance is 0.01 absolute. Endpoint criteria are in [the protocol](Protocol.md).

| Pair | Largest species change at end, mg | Height change mm | Mean T change K | Max pressure difference Pa | Max liquid difference |
|---|---:|---:|---:|---:|---:|
| 64 to 128 steps/s at 8 layers | 0.00209 | 0.0000122 | 0.000171 | 0.483 | 0.000083 |
| 16 to 32 layers | 1.405 | 0.002460 | 0.03736 | 127.80 | 0.02608 |
| 32 to 64 layers | 0.656 | 0.000751 | 0.01098 | 190.29 | 0.03338 |
| 64 to 128 layers | 0.312 | 0.000245 | 0.00239 | 56.69 | 0.01848 |
| 64 to 128 layers at 2048 steps/s | 0.312 | 0.000245 | 0.00239 | 56.85 | 0.01849 |
| 128 to 256 layers at 2048 steps/s | 0.158 | 0.000076 | 0.00077 | 9.76 | 0.02150 |

Two successive main endpoint changes passed for every declared endpoint quantity, including set. The temporal screens passed at eight layers. At fixed 128 layers switching from 512 to 2048 steps/s changed sampled pressure by up to 0.404 Pa and liquid by 0.000160. The finest pair clears the pressure screen once. That is insufficient to claim uniform local convergence. The liquid screen still fails. Its worst spatial mean absolute discrepancy improves from 0.000511 to 0.000330 while the worst single interval worsens.

At 120 s the reference interval indexed 28 of 128 has liquid/reference 0.41467. Its fine children span B’s 30 °C plateau and an entirely crystalline B region at 29.947 °C, averaging 0.43617. Coarse averaging and nonlinear phase inversion need not commute. Sharp transition placement and composition transport both remain candidates. At 64→128, fixing mobility cuts the maximum pressure discrepancy to 2.87 Pa but liquid still misses by 0.02664. Fixing yield leaves 44.92 Pa and 0.01982. Thus resolving pressure alone is insufficient. A finite-width spectrum would change the physics and needs its own evidence. Do not smooth these data.

## Filter, history and receiver

The ideal step suddenly imposes an ambient pressure a half cell from a pressurised sample. The initial flux 2SM P/d scales with N. The 64, 128 and 256 reference peaks are 6.46, 12.93 and 25.85 µL/s. Their growth is consistent with a singular initial boundary, so a largest step rate has no grid-independent interpretation here.

An explicit [filter test](Filter.md) has H/(MR) = 1. At 128 layers U = 0.08040171 versus the separate series 0.08040325. Peak speed 1.32815 µm/s, 99.61% of P/R. Doubling E and R and halving M gave identical pressure fields at 36 s, yet half the collected mass, within 1.70 × 10⁻²¹ kg. Closing the outlet for the next 36 s left collection unchanged while base and top pressures changed from 2906 and 3972 Pa to 3526 and 3825 Pa. [Outcomes](reference/filter.csv). Pressure alone cannot invert these three parameters.

For the early versus late stroke, the difference in final collection is 12.51054, 12.48662 and 12.48512 mg at 1, 16 and 256 steps/s. The exact excess-stress decay over the extra hold is recovered. The 601 s comparison includes the shared sealed second. At 600 s the instantaneous applied loads differ. The two internal states were never identical.

The [rising receiver](receiver/README.md) is another boundary problem. A single empty 0.004 mm² column accepts 11.023741 µg from the high donor alone or with a trace below. The trace changes high delivery by 1.01 × 10⁻²² kg. When both start with 22.5 mg, 0.369798 µg leaves the low outlet before its head vanishes. All 79 trials pass. Maximum two-donor per-origin discrepancy 2.98 × 10⁻²³ kg versus the earlier decimal solution. Multiple-donor numerical integration offers a separate check. Simultaneous routing to several changing receivers remains unsolved.

## Rejections and negative evidence

The [pre-fix record](failure/Before.txt) uses the [preliminary solver](failure/ConfinedBed.java.txt). The diagnostic probes live in [failure](failure/Stress.java). Warnings and rejected states are part of this investigation.

1. A 10⁻¹² Pa load could credit 2.84 × 10⁻²⁴ kg while the stored source appeared unchanged. A near-dry carrier gave 2.84 × 10⁻³³ kg. An abrupt unload could reach −19981 Pa absolute before creep appeared to rescue it. Both reject atomically now. Blanket refusal of every tiny *internal* face increment would reject legitimate early diffusion tails. Internal species transfers retain low-order remainders. Totals and energies are still finite precision.
2. Continuous heating and 4 kPa cross the local strain envelope. Last valid times 497.3125 s at 16 steps/s and 497.441406 s at 512. The local base reaches the guard before the bulk. No continuation was inferred.
3. The cold prescribed stroke demands base pressure proportional to the inverse square of the mobile amount. In the original test final accepted loads rose from 1.138 × 10⁹ to 3.631 × 10¹² Pa at 16 to 512 steps/s. Work changed from 0.0273 to 1.8694 J and the trigger changed from donor exhaustion to strain. Even apparent local melting in a cold bath occurred. The energy balance alone did not make it credible. A deliberately dry single-layer case gave 228.15 J in one step and 31.44 J after subdivision. The new post hoc actuator guard rejects the singular regime without clipping the load. Last accepted cold times at 16 and 512 steps/s are 503.125 and 503.072266 s. These are apparatus stops, not physical failure predictions. [Refined stops](reference/stops.txt).
4. A local admissibility check cannot establish whether actual chemistry, permeability or stress laws apply. Even correctly conserved energy can be transferred using an incorrect physical hypothesis.
