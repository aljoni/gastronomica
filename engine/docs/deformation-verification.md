# Moving-slab numerical verification

Reproduce on JDK 21 from the Core project root with
`./gradlew --offline :core:test --tests '*DeformationTest'` after populating the build cache.
The [nine tests](../core/src/test/java/org/gastronomica/DeformationTest.java) passed on the staged development build.
The JUnit XML in `core/build/test-results/test` includes the refinement errors under standard output.
These are checks of the implemented equations. The [independent volume comparison](shrinkage-evaluation.md)
addresses a different question about measured shrinkage.

## Thermal checks

* Both thermal contacts have conductance 100 W/(m² K), held at 75 and 15 °C. For a sealed 10 mm
  slab with conductivity 0.5 W/(m K), series resistance gives 1500 W/m², surface temperatures
  of 60 and 30 °C and a gradient of −3000 K/m. Starting at the exact steady profile with
  moisture mobility disabled, grids of 2, 7 and 40 cells retained this solution at both
  reconstructed faces and three prescribed depths within 10⁻⁹ K. Heat flowed through
  each 0.01 m² contact at 300 J in 20 s with opposite signs. This verifies the probe on
  a linear profile only.
* After one-sided drying for 60 s, a two-cell slab has unequal widths and different conductivities.
  For the next sealed step with no moisture mobility, resistance in K/W is
  `R = (w₁/k₁ + w₂/k₂)/(2A)` using current widths, conductivities and common face area.
  The backward Euler exchange into cell one is
  `Q = (T₂ − T₁)/(R/Δt + 1/C₁ + 1/C₂)`, with heat capacities in J/K.
  Both temperatures agreed within 10⁻⁹ K. A subsequent imposed flux checked the new boundary area.
  A separate matched first step showed lower porosity and gas diffusivity and higher conductivity
  for the contracting sample. Subsequent water loss differed from the fixed case.

## Time refinement

A 64 g, 8 mm potato slab starts at 20 °C, with 12 cells, 0.01 m² face area, half collapse and
isotropic aggregate scaling. The low face contacts an 80 °C reservoir at 100 W/(m² K).
The high face sees 50 °C air at 15 W/(m² K), zero external vapour pressure, 0.004 m/s
transfer and no radiation. The passive model uses constant liquid diffusivity 10⁻⁸ m²/s.
At 120 s, absolute differences from a 1/64 s run were as follows.

| Step (s) | Heat-capacity weighted mean (K) | Slab thickness (m) |
| ---: | ---: | ---: |
| 1 | 0.02801 | 5.030 × 10⁻⁹ |
| 0.25 | 0.006678 | 1.200 × 10⁻⁹ |
| 0.0625 | 0.001336 | 2.400 × 10⁻¹⁰ |

Both differences decreased on refinement. The small length differences describe this mild
drying case at fixed spatial resolution. They provide no bound on physical accuracy or
on errors during searing.

## Conservation and reproducibility

An insulated potato–flour pair exchanged water, moving the internal face while preserving
total water within 10⁻¹³ kg, initial sensible energy within 10⁻⁶ J and all dry constituents
per cell. Symmetric condensation expanded a pinned slab without changing area. Twenty
seeded chicken and beef trials included a turn, drainage, air exposure and a rest.
Checks after heating and resting required positive cell widths, bounded activity and porosity,
nonnegative water pools, local and global volume closure and residuals within 10⁻¹¹ kg and
10⁻⁵ J. Restoring at the turn and splitting the second exposure at an integer step yielded
identical final checkpoint bytes. Separate tests check legacy history flags, fixed-grid
continuation, invalid geometry and reference volumes, depth bounds and immutable faces.
These checks cover the model energy ledger, which omits mechanical work.
