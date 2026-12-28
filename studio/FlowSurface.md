# 0.1.7 · Reading the flow pan

The desktop kitchen asks Core for a single immutable `FlowLayer.Reading`. The ordinary surface, visible mesh and local probes all read that same state. No render pass advances time or writes an ingredient, geometry or intervention back to Core.

## What to inspect

* **Kitchen** shows an interpolated top surface in a 106 mm radius working disk. In this mode both Metal and the software renderer use a flat pan floor to that radius. The outer metal, reflections, light sources and spatula target are visual references. Historical experiments retain the earlier floor profile.
* **Mesh** shows occupied squares at their calculated depths, with dark borders for orientation. Every top spans its original cell. The borders do not remove volume. Cell edges and the staircase at the masked edge of the pan are numerical features.
* **Inspect** opens the plan. Click or drag to sample a cell. Its coordinates are in millimetres from the pan centre, positive x to the right and positive z down the plan. The chart shows the whole pan, even when Kitchen is zoomed. Only cells whose four corners lie within the modelled disk are active.
* The chart offers appearance, retained emulsion mass fraction, combined temperature, depth, water fraction, fat fraction and matrix setting. Colour ranges end at 120 °C for temperature, 12 mm for depth and 100% for fractions. Read the figures below the plan for values beyond the colour scale.
* Water, fat and protein fractions use the current mass of both feeds. Emulsion means the remaining mass from the second feed divided by the current local mass. Matrix setting uses only the coagulable protein from the original feed. Combined temperature is weighted by heat capacity. The two temperatures belong to the inventories in a shared cell. A dash indicates an unavailable quantity. A physical temperature of zero is never substituted for an absent feed.

The cells are horizontal finite volumes. Each reading integrates across the film's depth. There is no profile through the thickness, optically resolved droplet phase, falling stream, fracture field or directly measured curd structure. The surface can show where an admission occurred and where its material moved. The probe distinguishes temperature exchange from compositional redistribution.

## Reconstructing the surface

`FlowSurface` converts lengths in metres to millimetres for the common Studio mesh. Any cell with positive calculated depth contributes a patch, including trace inventories. Cells sharing faces form one region. A dry square contributes no triangles. Touching a wet corner diagonally does not join two regions. Geometric adjacency does not establish mechanical attachment.

Each wet square contributes a triangle fan about its centre. The centre retains the computed cell depth. Shared edge and corner nodes average the depths of their incident wet cells. Each free convex corner has an inscribed quadratic arc. Its endpoints lie 0.33 of a pitch from the corner on an edge with two free convex ends, or 0.98 on an edge with just one. The control point moves 35% of each endpoint's coordinate displacement from the original corner. Four chords represent each arc in the kitchen. These are display choices. The curve stays inside the wet cell. Shared faces keep their full extent, including around holes. Concave steps and grid alignment can remain conspicuous. Vertical skirts close the visible edges to the floor. This is an open display mesh without a bottom.

For each face-connected wet region let V = Σ hᵢ Δx² be Core's total volume. For the reconstructed triangles, C = Σ Aₜ hᵢ / 3 and E = Σ Aₜ (hₐ + hᵦ) / 3, using projected triangle areas and the two uncorrected ring heights. Multiply ring heights by (V − C) / E. Linear triangle integration then gives C + (V − C) = V. Centres remain fixed and shared edges retain one height on both sides. The volume guarantee applies to a connected region. The apparent integral over any one cell may change. Neither rendered area nor the area of all positive-depth squares equals Core's fractional thermal contact proxy in general. Use the original mesh and local probes for quantitative work.

The optical mapping uses local water, fat, protein, setting, emulsion fraction and path length. It blends a pigment proxy with a setting-dependent lighter tint, adds scattering associated with the pre-existing dispersion, and approximates transmission against dark cookware by exponential extinction. The shared material shader supplies moisture-dependent gloss, lighting and surface finish. The free edge has blended normals only. Pigment, scattering, extinction, roughness and reflections are illustrative choices without optical calibration. Temperature affects appearance through simulated evolution. There is no elapsed-time colour schedule, species-name override, artificial curd surface or interpolated movement between physical states.

## Reproducing the reconstruction checks

After building Studio with JDK 21, set `out` to its build output directory and use a fresh results location.

```sh
java -Xmx512m -cp "$out/input/*:$out/test" org.gastronomica.studio.FlowSurfaceCheck > surface-audit.csv
```

Optional positional arguments are additional active flow-pan `.gstudio` files. Use the no-argument form for the reference counts.

The audit exercises all 511 nonempty binary occupancy masks on a 3 × 3 stencil at 1, 4 and 8 chords. It checks upward top orientation, finite unit normals, triangle containment, sampled centre depth, connectivity and independently integrated regional volumes. The CSV gives three rows for a larger synthetic fixture with a dry hole and diagonal neighbours, then 81 rows for real solver states. The artificial fixtures test the display algorithm only.

The solver study uses 100 g egg at 20 °C and a 145 °C prescribed boundary. Strokes run from (−83, 10) to (83, −6) mm at 76–77 and 80–81 seconds. A 20 g emulsion at 6 °C enters at 79 seconds in a 43 mm radius footprint centred on (−28, 0) mm. Sample times are 0, 30, 76, 77, 79, 80, 81, 101 and 151 seconds. This independent geometry study has a different schedule from the viewer's matched 51, 52 and 100 second application captures.

In the JDK 21 development run, all 84 CSV rows had relative total-volume discrepancies below 4 × 10⁻¹³ and the serialized solver state stayed byte-identical after sampling. The four-chord kitchen reconstruction produced the following maxima over the nine samples per resolution.

| Grid | Projected area reduction | Largest single-cell volume difference | Half the sum of absolute volume differences divided by V | Largest change in ring scale |
|---|---:|---:|---:|---:|
| 21 × 21 | 3.56% | 394.27 mm³ | 3.20% | 5.16% |
| 33 × 33 | 2.55% | 93.09 mm³ | 1.83% | 2.75% |
| 49 × 49 | 1.80% | 37.86 mm³ | 1.25% | 1.86% |

The synthetic fixture required a 32.25% ring adjustment at four chords, illustrating the limitation for isolated cells. A more aggressive 0.46-pitch corner treatment failed the one-chord isolated-region adjustment guard of 50% and was discarded. The original 0.28-pitch corner treatment retained pronounced steps. Both were display experiments. The reported differences measure projection error, without establishing convergence of the underlying fluid calculation or independent physical validation.
