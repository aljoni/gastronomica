# What survived the checks?

These are synthetic numerical results. The aim is to separate four questions. Does an outlet transfer the right inventory? Does an inclined layer move in the right direction? Which quantities survive changes of discretisation? Can measurements distinguish this law from competing laws? Only the first three have computational answers. See the [evidence register](evidence/README.md) for the experimental comparisons, [measurement design](evidence/Experiment.md) and [model and parameters](Model.md).

## Paired observations

Each new arm starts with the same 7.200 g at 15 °C, including 1.440 g in the active population. A closed gate is a control for melting without release. In the original XIII *Outflow* reproduction 0.513637 g reached a separate, lower tray by 420 s. Its apparatus, source, area of access and heating history differ. Comparing that mass with a new result cannot isolate the effect of coplanarity.

| Pair | Simulated s | Plate deposit A / B, mg | Intervention and consequence |
|---|---:|---:|---|
| First | 480 | 0 / 101.796 | Sealed versus prescribed open guide. First positive sampled deposit at 28 s in B. |
| Cold | 360 | 0 / 75.430 | Bath held at 15 versus warmed. The unheated body also settles under gravity to 19.670 mm. |
| Tilt | 400 | 87.308 / 92.796 | Level versus +3° after 200 s. Deposit centre x moves from 23.695 to 25.066 mm. |
| Turn | 400 | 87.281 / 77.942 | Keep +3° versus reverse to −3° at 200 s. Centre x is 24.906 versus 22.768 mm. |
| Branch | 540 | 123.913 / 117.702 | Maintain 55 °C versus change the bath to 15 °C at 240 s. Height ends at 12.861 versus 18.136 mm. |
| Again | 1080 | 141.149 / 213.909 | Heat, cool at 300 s, reheat B at 600 s. A ends immobilised, B fully mobile on the plate. |
| Cool | 720 | 109.166 / 107.467 | Same bath. A remains liquid, B freezes in place. Detectable areas 472.22 and 188.89 mm². |
| Contact | 540 | 102.315 / 106.393 | Fixed versus computed contact in the heat law. Final body footprints 485.26 and 500.97 mm². |
| Gate | 540 | 31.950 / 106.393 | Restrict the guide to the centre 5 mm versus open the full 20 mm. |
| Barrier | 480 | 117.768 / 117.768 | Both detectable fronts stop 16.67 mm from the seam, short of the obstacle. |
| Diversion | 1200 | 255.768 / 255.766 | Longer inclined exposure, 32² columns. Area above detection drops from 1065.63 to 1007.81 mm². |

All front distances measure from the seam x = 20 mm to the outer edge of the furthest detected column. All areas in this table use total height ≥1 µm, including frozen material. These are numerical detectors. The tables also include a 10 µm detector. Traces outside those footprints remain in the balance.

**What remains in the first block?** In B the body reaches a sampled minimum height of 14.950 mm and a peak basal area of 677.93 mm². It recovers to 18.043 mm and 503.09 mm², with final volume 7.928 mL. Final mean axial set is 0.12906. Cell temperatures span 23.077–26.403 °C. Of the active 1.440 g, 0.718469 g remains crystalline, 0.619735 g remains mobile inside, 0.095324 g is immobilised on the plate and 0.006472 g is mobile there. Of the deposit 28.287 mg came from the initial lower half and 73.509 mg from the upper half. High positions can have greater driving head. This is neither a prediction of where butter drains first nor a molecular path.

**What did turning change?** At 400 s the 1 µm front is 13.33 versus 8.33 mm in Turn. Inclination affects the whole specimen and the outlet as well as the flow. Isolate post-deposition transport with the [reversal, freezing and rotated-grid test](film/Cycle.md). Its 160² grid kept identical column masses during an eight-second reversed hold after freezing. Remelting allowed further motion.

**Does an obstacle always slow the front?** In Diversion B no mass occupies the barred cells. At the end 6.590 mg lies beyond x = 50 mm versus 3.506 mg without the obstruction. Peak depth rises from 0.362 to 0.547 mm. The nearest detectable front limit downstream moves from 33.75 to 35.00 mm from the seam. These are endpoint inventories in a particular discretisation. The rectangular blockage is laterally offset. No general acceleration law, moving utensil or measured wetting follows. [Probe calculation](Feedback.java) · [readings](Feedback.txt)

## Error and sensitivity

[Sweep](Sweep.java) changes one input at a time around a 4³ body, 24² layer, +3° tilt, 55 °C bath until 180 s then 15 °C until 300 s. [Full results](Refinement.csv) include pitch-sensitive front, depth, centre, geometry, stress, axial set, energy and closure columns. [Reduction](scales.py) integrates each origin on a common 12² grid. Report the sum of absolute bin differences divided by that origin's reference mass. Different total masses contribute to the error. The finest tested member is a comparator, not truth.

| Body n at m=24 | Release mg | Height mm | Contact mm² | Mean p | Lower / upper L1 against n=8 |
|---:|---:|---:|---:|---:|---:|
| 2 | 63.757 | 18.988 | 434.80 | .02933 | 34.54% / 6.92% |
| 3 | 57.989 | 18.922 | 449.30 | .04283 | 16.68% / 3.43% |
| 4 | 55.309 | 18.899 | 456.67 | .04925 | 4.93% / 1.22% |
| 5 | 56.754 | 18.872 | 462.28 | .05467 | 6.58% / 1.95% |
| 6 | 56.537 | 18.862 | 466.23 | .05759 | 3.45% / 2.96% |
| 8 | 54.823 | 18.844 | 470.83 | .06120 | reference |

Body grid refinement also reduces the stability-limited substep. The 5 mm accessible band cuts cells differently on different meshes. Release does not converge monotonically. Refining from 5 to 6 improves one origin and worsens the other. The single-layer alternative is especially misleading. It releases 115.64, 55.31, 36.60 and 27.49 mg at n = 2, 4, 6 and 8 because the accessible depth shrinks. It coincides exactly with the fixed-width test at n = 4. A single mesh would miss that ambiguity.

| Film m at n=4 | Release mg | Centre x mm | Peak depth mm | Area mm² | Lower / upper L1 against m=96 |
|---:|---:|---:|---:|---:|---:|
| 12 | 56.046 | 22.806 | .598 | 222.22 | 13.45% / 24.37% |
| 24 | 55.309 | 22.418 | .648 | 155.56 | 5.11% / 11.93% |
| 48 | 54.935 | 22.260 | .681 | 131.94 | 1.66% / 4.35% |
| 96 | 54.736 | 22.187 | .715 | 125.00 | reference |

From 48 to 96 the mass changes by about 0.36%, peak depth by about 5%, and upper-origin bin error remains 4.35%. Body time refinement by 8 at fixed split changes 55.30874 to 55.30757 mg. Halving the coupling interval from 1 s through 1/16 s gives 55.4647, 55.3612, 55.3087, 55.2825 and 55.2694 mg. The coupling order and transient near the seam matter. Halving and doubling λ instead yield 30.380 and 93.887 mg. The limited-access law yields 20.914 mg. These are scenario sensitivities, without experimental probabilities.

**Is feedback from the deposit detectable?** Compare normal to compensated runs on each identical grid and step using [Feedback](Feedback.java). At 96² and 1/16 s the largest sampled plate difference is 0.06566 K. The final arithmetic mean body temperature is higher by 0.00679 K with feedback, release by 0.00610 mg and contact area by 0.02944 mm². The compensating actuator removed 3.145 J net. Differences in release keep the same sign for all 12 pairs. This effect is tiny compared with absolute grid and access-law sensitivity. Matched discretisation is essential. The test isolates the effect of returning film heat through the shared plate including its consequences for later mass flow. It cannot separately infer a pressure-dependent contact law.

## Verification and negative results

* [Independent readback](oracle/decode.md) checked all 4,962 arm observations including common prefixes. Largest reconstructed mass or origin discrepancy 2.17 × 10⁻¹⁸ kg and combined energy residual 2.24 × 10⁻¹¹ J. These are budgets for the represented terms. No physical heat-loss calibration or accuracy follows. Checkpoint replay after interrupting Turn at record 131 matches the uninterrupted binary and CSV in a fresh JVM. The branch test changes both time and inclination, confirms the A history byte for byte and rejects incompatible plans and damaged data.
* [Single-split test](lab/Checks.java) checks that material exits only accessible cells at a centred slot and moves by at most one film face in one explicit flux sweep. Floating-point intersection previously gave a spurious width of about 1.73 × 10⁻¹⁸ m between touching rows. Version 2 uses integer endpoints. [Core tests](../../engine/core/src/test/java/org/gastronomica/PanRigTest.java) exercise the exact seam, disjoint rows, restart, failure rollback and cold/closed restrictions.
* The rejected inclined flux produced a crest 11.3% too high at 40² with 512 splits. A revised downhill flux passes this check. At 320², the inclined wave at 20 mm travel gives **0.674% depth error and 29.21% tip tracer error**. See [equations and reproducible failure](film/README.md). Up to 333,433 transfer trials per saved arm were too small for normal binary64 mass. The donor retains them. Positive numerical tails do not measure a contact line.
* On one Apple M2 Max with 32 GB shared memory, 300 s at 4³ + 24² required 28,800 mechanical steps and 1,200 layer updates. At 8³ + 24² it required 115,200 and 1,200. Elapsed compute including audits was 3.06 and 86.13 s in the same sweep. At 4³ + 96² it was 3.17 s with 2,669 film updates. The four concurrently run sweep JVMs individually peaked at roughly 124–135 MiB resident. Timings include warm-up and contention. No speed guarantee. A full First observation of one arm has 28,470 state bytes, the complete compressed pair 1,863,744 bytes. Preserve full histories for restart. Parallelise independent pairs before changing solver order. Adaptive work should monitor contact, thermal fronts and both labels. Sparse dry regions need tests for traces, phase memory and exact reactivation.

The original 82.525 ms butter boundary, historical chicken refusal, XII reversible specimen and XIII manifold remain separate. No historical model selection changes. Core and CLI regression suites completed with 562 and 64 passing checks on the research branch. This verifies computation and continuity only.
