# The last two micrometres

Two calculations for the same drying slab differ by 50 percentage points in flat contact. Can they still predict almost the same heat transfer? The answer depends on what fills the gap.

**Reading the print**

Follow the bright foreground line from the left towards the lower right. It is the calculated underside of a narrow strip, from 21 mm inside its edge to the tip. It lifts off, reaches a peak, then touches the plane again. The next line repeats the calculation with a slightly smaller assumed elastic scale. The nearest line uses 200 kPa, the furthest 2 kPa, in 1.2 kPa steps. The three emphasized lines are the original 200, 20 and 2 kPa cases. All 166 profiles share **one instant**. The receding axis is stiffness, with no interpretation as specimen width or elapsed time.

The main print magnifies only the vertical clearance **9,000×** before orthographic projection. The companion uses **1×** in the same framing. Its highest separation projects to less than one pixel. Separate curves appear to cross in projection. Gold, teal, glow, soft focus and the subdued reflection on a virtual plane are artistic lighting. No colour indicates temperature or a change of phase.

## Numerical anchors

| Reference scale | Suspended arm | Maximum gap | Flat fraction | Insulating gaps | Air-filled gaps |
|---:|---:|---:|---:|---:|---:|
| 2 kPa | 1.796 mm | 0.01925 µm | 94.41% | 236.02 | 250.00 |
| 20 kPa | 5.680 mm | 0.19253 µm | 82.32% | 205.80 | 249.96 |
| 200 kPa | 17.963 mm | 1.92535 µm | 44.09% | 110.22 | 248.79 |

The last two columns are effective conductances per footprint area in W/(m² K). If each opening is insulating, the two extreme predictions differ by **125.80 W/(m² K)**. In the idealised air law the difference is **1.21 W/(m² K)**. All cases share the same drying history. These are conditional comparisons of the resulting geometry. The alternative heat paths never fed back into the drying calculation.

## Scientific source

[Contact study, frozen revision](https://github.com/aljoni/gastronomica/tree/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contact) · [strip equation](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/contraction/Mechanics.md) · [initial material](https://github.com/aljoni/gastronomica/blob/74bc2f57c8a5fbae1402706e59738beb573e02dc/kitchen/drying/DryingStudy.java)

* Thin egg white starts at 9.36 g, 12 °C, 2 mm depth, 45 cm² area, 100 mm reference length. The plate stays at 53 °C with an inherited contact coefficient of 250 W/(m² K). Air and radiant temperatures are 25 °C. Convection is 10 W/(m² K), emissivity 0.9, vapour transfer coefficient 0.008 m/s and ambient vapour partial pressure 1,200 Pa. The free-contraction model uses 40 depth cells, a nominal 1 s step and 120 s sample spacing. Material definitions, exchange settings and geometry update rules remain in the fixed source above.
* At 10,800 s the flat slab solution gives 1.18912 g mass, 1.28514 mm thickness and 64.25715 mm strip length. One-dimensional heat and moisture transport determine the through-thickness state. A separate, quasi-static, slender strip model uses this frozen state to predict a mechanical profile. The common mass and through-depth state are computed quantities. No measured stiffness is available here.
* `reference/summary.csv` is an unmodified copy of the published numerical fixture. We read only the final rows named `thin_53_weak`, `thin_53_free` and `thin_53_stiff`. All three pass the study's provisional geometric screen. The 163 extra profiles are new analytical evaluations between the three reference scales. No image smoothing creates the geometry.
* The strip is assumed coherent, perfectly bonded through depth and supported without adhesion. There is no resolved contact roughness, transverse bending or adhesion law. The very smallest openings could lie below the physical surface roughness. The reference elastic scales are hypotheses, without any confidence interval. This finding has **no independent physical validation**.

At a fixed state, each ply stiffness scales with the same factor, so rigidity D is proportional to reference scale E, while natural curvature k stays fixed. With load q in Pa and rigidity D in N m, let p = q/D and K = −k. All evaluations satisfy 0 < 2√(K/p) < R with R the current half-length. The analytical shoulder solution, written entirely in SI units, is

~~~text
a = 2√(K/p)                           suspended arm length
d = distance inward from tip
u = max(0, a − d)
gap(d) = p u³ d / 24
peak = gap(a / 4)
flat fraction = 1 − a / R
~~~

The idealised air law uses h = 1 / (1/250 + gap/0.026), with thermal conductivity 0.026 W/(m K). The renderer audits the footprint mean with 32-point Gauss–Legendre integration on the suspended arm and exact flat length. It compares the result with the historical 512-panel midpoint calculation at the three anchor scales. The simpler insulating law gives 250 times the flat fraction.

## Reproduce

Run from this folder with unused output paths. The rendering pass is headless. The reference build used Python 3.14.9, NumPy 2.6.0, SciPy 1.18.1 and Pillow 13.0.0.

~~~sh
python3 atlas.py contact.png --table sweep.csv
python3 atlas.py contact-6k.png --width 6144
python3 atlas.py contact-true.png --true-scale
~~~

For an independent recalculation, use JDK 21 with `java` and `javac` on your path. Keep the historical source in a separate directory. The audit needs the earlier contraction reference as well as the thermal-contact code. A partial checkout omitting that reference fails the audit.

~~~sh
git clone --single-branch --branch research/dehydration-contact https://github.com/aljoni/gastronomica.git historical
git -C historical checkout --detach 74bc2f57c8a5fbae1402706e59738beb573e02dc
python3 -IB historical/kitchen/contact/run.py fresh-results
python3 -IB historical/kitchen/contact/compare.py fresh-results
python3 atlas.py fresh.png --contact fresh-results --check-profiles
~~~

The check requires pinned digests for summary and profile data. It compares gap values at 65 positions on each of three full half-strips, including outside the print. The local reconstruction matched all nine historical file digests. The largest absolute discrepancy in the 195 positions was 7.67 × 10⁻¹⁵ µm or less, against an acceptance bound of 2 × 10⁻⁹ µm. Independent air-path quadrature must agree to 4 × 10⁻⁶ W/(m² K). Those tolerances concern the arithmetic only.

## Rendering and comparison

`atlas.py` projects the analytical curves orthographically at 33° azimuth and 14° elevation. It evaluates the height directly at max(1,800, image width) positions per section and interpolates for raster coverage. Gaussian line profiles include local slope, subpixel filtering and endpoint coverage. A linear-light working image receives two scales of bloom and a blurred mirror pass. The final exponential tone curve, sRGB transfer and seed 431 dither feed a lossless RGB PNG. The unexaggerated control uses the same projection, magnified reference framing and world-space axes, with a vertical factor of one.

| Render | Dimensions | Wall time | Peak process memory |
|---|---:|---:|---:|
| Magnified | 3840 × 2160 | 6.73 s | 805 MiB |
| Magnified | 6144 × 3456 | 18.50 s | 1,982 MiB |
| True scale | 3840 × 2160 | 5.24 s | 747 MiB |

Individual runs on Apple Silicon include image writing. They exclude historical solver regeneration. The 4K magnified output matched byte for byte between a fresh run against the regenerated data and one against the embedded fixture on the same host. The reference PNG SHA-256 is `a440bbee232b9eea3d4f70cdb0952e810ae290be2de1d4a4dc812c61d4ac0223`. With different libraries first require the numerical checks above. Compare decoded RGB at equal dimensions. Investigate mean absolute error above 1 code value per channel or any visibly shifted contour. Compression, numerical libraries and dither implementations can cause encoding differences.
