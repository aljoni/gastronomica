# Verification and refusals

[Equations, assumptions and commands](README.md) · [Predeclared tests](Plan.md) · [Numerical series](reference)

## What changed

At **120 s** both arms of [Cooling.gmat](../lab/Cooling.gmat) share one calculated 6³ specimen. Its height is 17.562 mm. Its lowest and highest cell temperatures are 21.77 and 33.58 °C. The retained fusible component is 55.46% liquid by the equal-mass cell mean. The body has widened as its base softened.

| At 240 s | Hold the 55 °C bath | Change the bath to 15 °C at 120 s |
|---|---:|---:|
| Peak height, mm | 13.990 | 19.513 |
| Guided footprint, mm² | 716.34 | 413.36 |
| Mean liquid fraction of active component | 1.0000 | 0.3291 |
| Net supplied heat, J | 258.94 | 95.24 |
| Mass, g | 7.2 | 7.2 |

The second arm recovers much of its height while remaining partly liquid. Its equilibrium constitutive law restores stiffness. There is no measured recrystallisation kinetics or permanent damage law. The active fraction is constrained to the material. External geometry and current density both change. No material enters a receiver. See [continuous heating](reference/space6.csv) and [heating then cooling](reference/cooling.csv).

The minimum one-second increase in specimen entropy minus ΣQ/Tᵦ during the heating–cooling arm was 2.48 × 10⁻⁵ J K⁻¹. The diagnostic excludes the external drag sink's additional entropy. The smallest signed base reaction among the vertices sampled at each second stayed positive at 1.45 × 10⁻⁴ N. These are interval observations, with no general entropy or unilateral-contact proof.

## Controlled changes

| 4³ at 240 s, 55 °C | Height, mm | Footprint, mm² | Heat, J |
|---|---:|---:|---:|
| Nominal | 13.930 | 699.63 | 254.71 |
| Contact conductance uses initial patch areas | 15.003 | 690.82 | 219.49 |
| No gravity | 20.000 | 400.00 | 219.49 |
| Half gravity | 16.281 | 554.05 | 239.20 |
| Half drag | 13.859 | 702.40 | 255.67 |
| Twice the drag | 14.060 | 689.15 | 252.82 |

The thermal ablation holds the contact resistance calculation at reference areas while letting the specimen deform. Its final active fraction is 93.21% liquid. The nominal run reaches 100% and accepts an extra 35.22 J. The no-gravity run reaches 93.20% but its external dimensions stay fixed. This isolates why a liquid fraction alone cannot determine a boundary motion. Timing sensitivity to drag includes its effect on the automatic step size. Independent temporal refinement below bounds the scale for the nominal case.

## Numerical checks

* With no gravity, a fixed 15 °C bath, homogeneous top load 80 Pa, and traction-free sides, set F = diag(a,a,b). Zero lateral stress gives b = exp((1−a²)/3)/a². The dead load satisfies 80 = 1600(a²−b²)/b. Scalar bisection gives 19.64192885418722 mm height. Three-dimensional 3³ relaxation gives 19.641928854187217 mm at 60 seconds of loading. Total reaction is within 10⁻¹⁰ N of 0.032 N. Releasing for another 60 s gives 20.000000 mm. External work matches drag loss within 10⁻¹¹ J for the cycle. This verifies a homogeneous special case.
* The dynamic [independent matrix implementation](oracle.py) advances 2³ elements for 130 s under a 55 °C bath and 20 Pa compression. Its 3096 explicit steps assemble in absolute coordinates, use general linear algebra and invert the phase relation by endpoint energies. Maximum differences from Java were 3.13 × 10⁻¹⁷ m in position, 7.11 × 10⁻¹⁴ K in temperature, 4.89 × 10⁻¹⁵ in fraction, 1.70 × 10⁻²¹ m³ in element volume, 1.90 × 10⁻¹² Pa in stress and 8.68 × 10⁻¹⁷ N in reaction. The two solvers implement the same discrete assumptions.
* A separate one-second test removes gravity and load and sets the bath to 19 °C. The bar stays single-phase. Compare the layer averages to the heat equation with a Robin base and an insulated top using 100 terms with roots a tan a = 1. Maximum errors at 2, 4, 8, 16 and 32 layers are 0.00704, 0.00882, 0.01084, 0.00513 and 0.00144 K. **Peak error initially worsens.** Coarse cells average out the thin transient layer. RMS errors fall through 0.00498, 0.00464, 0.00425, 0.00143 and 0.000369 K. This is a linear limit, with no claim of that order of convergence for the nonlinear coupled front.
* [BodyCheck](BodyCheck.java) compares the volume of each hexahedron against four triangles per face and checks total volume within 10⁻¹⁷ m³ on each sampled state. It checks reflection and x/y exchange within 10⁻¹¹ m, mass, phase bounds, temperature and all energy terms. It rejects invalid inputs, checks corruption detection and interruption, then compares the final state bit-for-bit from two JVMs after restoring at 90 s and advancing with changed pressure and heat. The bad-run test also checks exact rollback.

## Time refinement

At fixed 4³ spatial resolution, 240 s of heating, the estimates follow the expected first-order pattern. The drag column is 100(D₁−Dₘ)/Dₘ, using cumulative quantities. Small energy closure alone would obscure this discretisation effect.

| Steps | Height, mm | Footprint, mm² | Heat, J | Drag difference, % |
|---:|---:|---:|---:|---:|
| 23,040 | 13.930001 | 699.63023 | 254.71142 | 0.3985 |
| 45,840 | 13.930040 | 699.62894 | 254.70887 | 0.1981 |
| 91,440 | 13.930060 | 699.62830 | 254.70759 | 0.0988 |
| 182,880 | 13.930070 | 699.62797 | 254.70694 | 0.0493 |

## Preserved failure

The 5³ specimen at 55 °C and continuous 80 Pa top dead load in one-second calls retains a valid record through **259 s**. The next call fails the sufficient injectivity certificate. The retained state is byte-identical after refusal. An exploratory 4³ run accepted all 300 s, whereas 6³ failed between 230 and 240 s and 8³ between 210 and 220 s. These were independent fixed-resolution tests, with only ten-second output sampling for the latter sweeps. Treat the strongly compressed regime as **unqualified**. Loss of the sufficient test may involve shear, severe distortion, rotation or discretisation effects. It establishes neither material failure nor a physical critical time. Further inspection of boundary intersections, element validity, loading and mesh convergence is required before extending this limit. Retain the refusal.

All observations above are numerical tests and sensitivity studies of one deliberately synthetic formulation. No physical sample or independently measured material law was used.

## Independent spatial refinement

Hold the step at 1/858 s for every model, with one-second call boundaries and 205,920 substeps. Compare [matched4](reference/matched4.csv), [matched6](reference/matched6.csv), [matched8](reference/matched8.csv) and [space12](reference/space12.csv).

| Grid | 120 s height, mm | 120 s footprint, mm² | 120 s peak compression, Pa | 240 s height, mm | 240 s footprint, mm² | 240 s heat, J |
|---|---:|---:|---:|---:|---:|---:|
| 4³ | 17.373 | 613.57 | 143.63 | 13.930 | 699.63 | 254.71 |
| 6³ | 17.562 | 591.78 | 151.67 | 13.990 | 716.34 | 258.94 |
| 8³ | 17.170 | 628.03 | 150.85 | 14.011 | 725.47 | 260.99 |
| 12³ | 17.090 | 639.60 | 165.55 | 14.023 | 734.70 | 262.91 |

At 240 s the last comparison changes peak height by 0.0124 mm but changes the footprint by 9.22 mm², about 1.3% of the finer value. At 120 s even the direction of the footprint correction changes under refinement. The cell-average phase variable couples each layer to a rapidly changing modulus. Resolving this transition needs more investigation, for example local material refinement with conservative energy projection and stress checks. The geometry is demonstrably calculated. The transient contact and stress are **not grid independent**. Across all 64 archived observations with an energy residual column, the largest absolute imbalance is 6.09 × 10⁻¹¹ J.

## Cost of a single 240-second history

Apple M2 Max, JDK 21, `java -Xms16m -Xmx256m BodyCheck run n 9.81 1 1 true 0`, one process per row. One timing per configuration, including sampled diagnostics and four in-memory restart serialisations. These elapsed times exclude JVM startup, graphics, journalling and playback. Peak resident set includes the JVM. Other work was running concurrently. The restart column gives the uncompressed byte count for one state, independent of storage for the surrounding project.

| Grid | Steps | Wall seconds | Peak resident bytes | Restart bytes |
|---|---:|---:|---:|---:|
| 4³ | 23,040 | 1.030 | 52,789,248 | 4,154 |
| 6³ | 51,600 | 6.885 | 56,672,256 | 11,818 |
| 8³ | 91,440 | 28.969 | 63,569,920 | 25,818 |
| 10³ | 143,040 | 89.614 | 66,093,056 | 48,074 |
| 12³ | 205,920 | 224.895 | 72,876,032 | 80,506 |

The explicit method visits n³ elements at every step and the chosen step shrinks as n⁻². The steep observed cost is consistent with that scaling. A 12³ pair over 241 saved instants needs about 38.8 MB for raw restarts if no common prefix is shared. Efficient time integration and local refinement may be more valuable than simply raising n. Compare against both bulk height and local stress before accepting an acceleration.
