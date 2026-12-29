# The barrier holds up the centre but sends a narrow stream farther

At 1,200 s the offset square leaves **less** material beyond x = 45 mm and **more** beyond x = 50 mm. The deposit as a whole stays closer to the source. Changing the size of the obstruction can reverse the downstream comparison. These are integrated inventories on a synthetic inclined plate. Neither result establishes a speed law for obstacles.

[Full coupled calculation](tables/Coupled.csv) · [Common supply](tables/Feed.csv) · [Shape and time controls](tables/Replay.csv) · [Repeat all tests](README.md#repeat-the-tests)

## Reproducing XIV

[DiversionCheck](DiversionCheck.java) uses the unchanged [PanRig](../../../engine/core/src/main/java/org/gastronomica/PanRig.java) and the [Diversion plan](../../lipids-xiv/lab/Diversion.gpan). Use the [XIV guide and constitutive laws](../../lipids-xiv/Model.md). The 3³ body supplies the plate along the seam at x = 20 mm, y = 0…20 mm. The receiving square extends over x = 20…60 and y = −10…30 mm. The plate tilts downhill along +x at 3°. The bath target is 55 °C through 1,196 s, then 15 °C for the final four seconds. The thermal and head feedbacks remain active. No frozen mass was found at any four-second sample. Arm A is clear. In B the rectangle x = 40…50 mm, y = 0…10 mm admits no material and blocks every crossing of its boundary.

The [historical observation](../../lipids-xiv/Verification.md) used 32² columns and coupling intervals of 0.25 s. A separate row halves that interval at the original resolution. Each pair below gives **open / blocked** at 1,200 s. The final column is the first four-second sample with at least 1 mg beyond x = 50 mm.

| Grid | Split s | Mean x, mm | Beyond 45 mm, mg | Beyond 50 mm, mg | 1 µm front from seam, mm | First 1 mg, s |
|---:|---:|---:|---:|---:|---:|---:|
| 32² | 0.25 | 33.976 / 33.741 | 29.149 / 26.358 | 3.506 / 6.590 | 33.75 / 35.00 | 1144 / 1072 |
| 32² | 0.125 | 33.972 / 33.737 | 29.106 / 26.318 | 3.489 / 6.572 | 33.75 / 35.00 | 1144 / 1076 |
| 64² | 0.25 | 33.872 / 33.684 | 27.242 / 25.311 | 2.318 / 5.808 | 31.88 / 34.38 | 1168 / 1092 |
| 96² | 0.25 | 33.837 / 33.663 | 26.594 / 24.924 | 1.951 / 5.537 | 31.67 / 33.75 | 1176 / 1096 |

At 96² the total delivered is 254.766 / 254.750 mg, a difference of 0.016 mg. The section effect is much larger. Upstream of the square, x = 35…40 mm holds 46.748 / 55.208 mg. In the strip x = 40…50 mm, the clear plate holds 26.290 mg exactly where the obstruction would be. Exclusion removes all of that inventory and changes the two flanks from 5.856 to 12.266 mg below y = 0, and 32.146 to 38.276 mg above y = 10 mm. Local accumulation and an earlier leading tongue can coexist.

In the obstructed run 4.922 of the 5.537 mg downstream of 50 mm is at y ≥ 10 mm. The maximum depth in the column just upstream of the section is 255.9 / 333.9 µm. For fixed slope the [XIV model](../../lipids-xiv/film/README.md) gives a downhill gravity flux proportional to the cube of liquid thickness. Concentrating the flow can therefore increase transport in the open corridor. Both slopes and thicknesses change. The ratio of the two maxima cannot determine the cross-section flux. Material also moves laterally after passing the section. The side inventories alone cannot establish which route an individual parcel took.

**Detection and resolution.** With a 100 µm detector the 96² front is 31.25 / 33.33 mm. Essentially nothing has reached x = 55 mm in either arm. At 480 s both fronts are still upstream of the obstruction. At 1,080 s, 96², the blocked case already holds 0.641 mg beyond x = 50 mm while the open one holds less than 10⁻²¹ mg there. At 1,200 s changing 64² to 96² reduces the open downstream inventory by 15.8% and the blocked one by 4.7%. The paired difference changes from 3.490 to 3.586 mg. Its sign survives refinement, but neither absolute result is converged to high precision. The body grid stays fixed. The coupled film integrates adaptively and the source also responds to that grid.

## Isolate geometry at common supply

[DiversionReplay](DiversionReplay.java) uses the **total** increase in exported mass in each four-second interval of the original clear 32² calculation. Distribute it evenly in time over the interval and across the 20 mm opening. This deliberately loses row variations, sub-interval fluctuations, temperature, phase and feedback. All masks receive precisely the same schedule, totalling 255.768 mg. Stop injection at 1,200 s and let the plate continue under the same tilt to 1,800 s. No material leaves the outer edges.

A separate isothermal liquid-only calculation uses the same mobility and timestep bound as XIV. For pitch Δ, donor height u, receiver height v and positive potential drop D after orienting the face, set

    s = min(u,v)
    S = (u + s)(u² + s²)/4
    F = D S + max(0, a Δ) (u³ − S)
    δm = Δt ρ² F / (3 μ).

Here a is the tangential acceleration along the oriented face. The correction is zero unless both height and support descend in the flow direction. Hold subnormal trial masses in the donor. The 0.25 s split is a maximum between additions. Adaptive steps can be shorter. [Section](Section.java) measures the same fixed stations on every grid. Every edge of a mask lies on a grid face.

| Mask | Rectangle x, y in mm | Beyond 50 mm at 1,200 s, mg, 64² | Same, 96² | Beyond 50 mm at 1,800 s, mg, 64² |
|---|---|---:|---:|---:|
| Open | none | 2.581 | 2.250 | 53.082 |
| Offset | 40…50, 0…10 | 6.107 | 5.892 | 56.222 |
| Mirror | 40…50, 10…20 | 6.107 | — | 56.222 |
| Centre | 40…50, 5…15 | 4.344 | 4.090 | 56.807 |
| Narrow | 40…50, 5…10 | 5.125 | — | 57.426 |
| Wide | 40…50, 0…20 | 0.071 | 0.031 | 44.297 |
| Near | 35…45, 0…10 | 7.088 | — | 54.670 |
| Wall | 40…50, −10…30 | 0 | — | 0 |

A dash means untested. Reflection about y = 10 mm swaps the dominant side. At 64², reflecting the full mass map back at 1,200 s leaves 2.12 × 10⁻²⁰ kg L1 difference. The full-width wall entirely stops passage. A 20 mm wide barrier leaves space around both sides yet delays arrival relative to a clear plate. The offset square leads the centred square at 1,200 s, then trails it by 1,800 s. A single endpoint obscures this change in ordering.

**Separate the clocks.** With 57,600 equal steps of 1/32 s over 1,800 s, verified at all three meshes, the 1,200 s open / offset readings are 3.632 / 6.717, 2.573 / 6.098 and 2.244 / 5.884 mg at 32², 64² and 96². At fixed 64² the usual split, 0.125 s and 1/32 s give open readings of 2.581, 2.577 and 2.573 mg. The offset readings are 6.107, 6.102 and 6.098 mg. Mesh choice remains consequential when timestep differences are removed.

**Change the law as a stress test.** Rows labelled `cap` multiply F by min(1, (340 µm/u)²) for positive donor height. This exploratory cap weakens transport through deeper cells, including the source region. At 96² the clear / offset pair has less than 10⁻²⁰ / 0.075 mg beyond x = 50 mm at 1,200 s. By 1,440 s it has 9.551 / 9.134 mg, reversing the comparison. The uncapped calculation at that time has 20.388 / 24.046 mg. This intervention changes both gravity and height-gradient transport. It cannot isolate the downslope term or calibrate a viscosity law.

## Diagnostics and limits

* `mean_x_mm` and station coordinates are absolute plate coordinates. `front1_mm`, `front10_mm` and `front100_mm` are distances **from the seam** to the outer edge of the furthest cell meeting the corresponding depth threshold in µm. `area1_mm2` measures the footprint above or at 1 µm. Positive tails remain in mass accounting.
* `approach` is the entire 35…40 mm strip. `box`, `yMinus` and `yPlus` partition x = 40…50 mm into y = 0…10, y < 0 and y ≥ 10 mm respectively. `downMinus`, `downMiddle` and `downPlus` partition the inventory at x ≥ 50 mm into those same y bands. `downMaxLine` is the maximum depth immediately upstream of x = 50 mm. All windows remain fixed even when a mask moves.
* `firstPointOne_s` and `firstOne_s` give first sampled times for ≥0.1 and ≥1 mg beyond 50 mm. −1 means not observed by that row. Times have 4 s sampling granularity. `film_steps` counts actual integration steps. `massResidual_kg` is measured inventory minus cumulative supply.
* The coupled checks retain the full [XIV energy and material audit](../../lipids-xiv/Model.md). In the replay, accumulate signed mass across x = 50 mm independently and compare with direct downstream inventory every four seconds. Maximum discrepancy was 3.52 × 10⁻¹⁸ kg or less. The largest sampled total residual was 1.28 × 10⁻¹⁷ kg or less. Potential plus cumulative mechanical loss minus filling work remained within 1.55 × 10⁻¹⁹ J. Each step verifies nonnegative net loss using the quadratic correction in [XIV](../../lipids-xiv/film/README.md). These checks do not measure physical accuracy.
* The rectangle is an excluded area, without obstacle height, moving contact, overtopping or adhesion. Sharp changes of height can violate the shallow-film approximation. Contact angles, surface tension and inertia are absent. Separate measurements of feed, upstream depth, flank profiles and signed flux at multiple fixed stations would be needed to test the mechanism. A change in the first detected column alone would be insufficient.
