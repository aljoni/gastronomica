# What moved the upper surface?

The [offline plate](plates.py) compares three water phase-change laws in one moving chamber. Each starts at the same oven-removal state. At 10 ms the finite-rate case has the **largest gap growth**, yet the equilibrium case has the **greatest upper rise**. The lower mass travels farther in the latter case. Inspecting only the upper face would hide that difference.

## Regenerate the plate

Use Python 3.9 or later from the project root with a complete [Phase IX run](README.md) in `../ix-results`. Choose a new filename in an existing directory.

```sh
python3 -IB kitchen/ix/compare.py ../ix-results
python3 -IB kitchen/ix/plates.py ../ix-results ../plate.svg
```

Open the SVG directly in a browser. All lines, shading and text are vector elements. No network access, fonts bundled with the project, image files or Python dependencies are needed. Font metrics and rasterisation can vary by viewer. Compare the SVG bytes for regeneration checks on the same system.

The plate carries the SHA-256 of the full input trace. The generator checks it against the local run manifest, requires 201 ordered samples per displayed arm, and checks common launch state, physical inventory signs, pressure area and volume consistency. The separate comparison command checks the run against the published reference. Neither check establishes physical accuracy.

## Reading the cutaway

The [study driver](ChamberStudy.java) identifies pocket 6 at 1,200 s in the uninterrupted 4-ring, 16-cell, 4 Hz control. The drawing uses pieces 8 and 9 from the Phase VIII coupled geometry at release. Inner and outer radii are 17.69301446 and 25.94711238 mm. The lower body is 4.22331136 mm thick and the upper body 10.84704762 mm thick. These dimensions provide a fixed axisymmetric reconstruction for the two guided masses. Only their axial positions evolve.

With lengths in mm, let `b = 1000 base_m` and `g = 1000 gap_m`. The floor lies at zero and its projected footprint remains dashed. The lower body starts at `b`. The upper body starts at `b + lower thickness + g`. The gold bracket spans the full current gap. The table gives its change from 7.37859649 mm. Upper rise is `b + (g − initial gap)`. Values are rounded separately.

The solver gas volume includes a residual 8.92809699 cm³ in addition to `π (outer² − inner²) × gap` in consistent units. The drawing omits the residual volume because the chamber calculation supplies no spatial distribution for it. The area and volume checks use absolute tolerances of 10⁻¹⁶ m² and 10⁻¹⁶ m³ respectively. The omitted front quadrant is a viewing cut. It has no effect on pressure or transport. The two tie laws and the exit path are lumped model terms with no resolved crack geometry. Shading distinguishes the bodies and carries no temperature or composition information.

All views use the same orthographic camera, elevated 15° at six drawing units per mm on a 2,200 × 1,580 canvas. For angle θ measured around the axis from the near meridian, projected coordinates are `x = centre + 6 r sin θ` and `y = 711 − 6 h cos 15° + 6 r cos θ sin 15°`. Read axial heights on the rightmost meridian where the last term vanishes. Arc endpoints and radii are rounded to 0.001 drawing unit.

## Reading the time series

* Frozen species disables liquid–vapour exchange. Advective losses and wall heat transfer remain active. The finite-rate arm assumes an exchange coefficient of 1 m/s. Equilibrium uses the instantaneous phase limit. All three allow the same failure-dependent vent law.
* Pressure is shown for the first 2 ms to make the sign change visible. Fluid temperature spans the full 10 ms release. Lines connect observations every 50 µs, ten solver steps apart. See the [stepwise pressure extrema](reference/summary.csv) and [failure times](reference/failures.csv) for events between displayed samples. Wall heat into the fluid and gauge work are cumulative. Liquid is the retained inventory at the displayed instant.
* The last graph has a **different time origin and constraint**. The sealed, fixed-volume `cold_hot` control takes the Phase VIII 1 ms snapshot, then starts a new clock. Wall power changes from −350 to +350 W at 500 ms. The experiment runs for 1,200 ms with a 0.1 ms step and a 6 ms recording interval. The traces are liquid and vapour masses in that separate chamber.

These short experiments test [model assumptions](Model.md). They cannot establish whole-preparation height, continuous baking behaviour or physical validation.
