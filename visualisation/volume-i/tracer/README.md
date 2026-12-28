# The Invisible Error

Six discretisations of one isothermal compression share a striking property. They agree to within 0.000002 µL on **total expelled liquid**, yet the amount they attribute to a buried label changes more than two hundredfold. The tiny attribution that survives at 20,480 layers is still at odds with the ordered limit. A conserved label can reach the wrong place.

## Read the print

Each set of wires is a different resolution, from 640 layers at the front left to 20,480 at the back right. A wire is a spatial profile from a **single recorded state**. Within a set the first wire is at 80 s and the bright front edge is at 160 s. Wires are spaced every 2 s, with 10 s accents. There is no temporal interpolation.

* Across each wire, increasing reference position points towards the piston. The view includes cell centres from 3.56 mm through the last cell of a 4 mm specimen. The front ruler runs from 3.60 to 4.00 mm with 0.01 mm ticks and 0.05 mm accents.
* Height above each local baseline is tagged liquid volume divided by the current liquid volume in that cell. One full vertical scale spans 0 to 1. Ticks are 0.1 apart. The top right scale is complete. The others stop before crossing the next plot.
* Small circles mark the **last-cell average at 160 s**. That cell becomes narrower with refinement. Its centre is at 4 − 2/N mm. The circles indicate neither face flux nor cumulative export. The latter requires the history of the face transfers, including the first 80 s.
* Copper emphasises fractional mixtures via 4c(1−c), where c is the tagged fraction. Cyan favours the nearly fully tagged region. The glow, intensity, vertical offsets and occlusion are presentation choices. The calibrated variable is height. The curves depict no trajectories, physical ridges or liquid surfaces.

| Layers | Last-cell fraction | Cumulative label across piston (µL) |
| ---: | ---: | ---: |
| 640 | 0.395719 | 1.148550 |
| 1,280 | 0.343873 | 0.671156 |
| 2,560 | 0.276819 | 0.352723 |
| 5,120 | 0.192996 | 0.153735 |
| 10,240 | 0.099361 | 0.046125 |
| 20,480 | 0.023023 | 0.005451 |

## Scientific basis and limits

The synthetic [Lipids VII column](../../../research/lipids-vii/Column.md) is compressed from 0 to 7.5 kPa over 20 s and then held to 160 s. Cross section 100 mm², height 4 mm, initial liquid fraction 0.941, initially tagged band 3.4–3.6 mm in reference coordinates. The initial 18.82 µL label has 37.64 µL of clear liquid in front of it. The six cases each expel about 36.33441 µL. If source order is preserved in this one-dimensional no-dispersion control, zero label can cross.

The image plots the alternative donor calculation. It treats each cell as mixed, carrying a fraction of its label across a face with the liquid transfer. Repeated averaging spreads the leading edge. Even the finest grid assigns about 0.00545 µL of label to the piston crossing, of which only 0.0000480 µL reaches the bath. These are different boundaries. No physical bypass, physical dispersivity, detection limit or experimentally validated food behaviour follows. Other mixing laws and time steps would constitute different tests. See the [resolution study, numerical failures and timestep controls](../../../research/lipids-vii/Resolution.md) and [published values](../../../research/lipids-vii/scale-reference.csv).

All six use the original base column with mixed-stress updates, fraction-first donor arithmetic and a 1/64 s step. The [case setup](../../../research/lipids-vii/Column.java), [tag calculation](../../../research/lipids-vii/Crossing.java) and [Core column](../../../engine/core/src/main/java/org/gastronomica/ConfinedColumn.java) are pinned by digest in extract.py. The extractor adds only a passive observer and entry point in a temporary copy. Each accepted state at a multiple of 2 s is recorded. The calculation keeps its original checks, including its limits on donor availability, balance and sign.

## Rebuild the clean image

Use a JDK 21 on PATH and a Python environment with NumPy, SciPy and Pillow. Reference run used OpenJDK 21.0.13.1, Python 3.14.9, NumPy 2.6.0, SciPy 1.18.1 and Pillow 13.0.0. From this directory, use a new scratch directory outside source control.

~~~sh
out="$(mktemp -d)"
python3 -IB extract.py "$out/data"
python3 -IB render.py "$out/data" "$out/the-invisible-error.png"
python3 -IB verify.py "$out/data" "$out/the-invisible-error.png"
~~~

The six cases require 412,876,800 layer steps in total and around 12.5 MiB of binary data. Allow several minutes for Java. The default clean print is 3840 × 2160. It needs approximately 700 MiB of RAM, plus the operating environment. On one Apple M2 Max a repeat render took 14.63 s with 608.7 MiB peak resident memory. Java extraction is separate. Use one writer. Repeating extraction checks and skips each completed grid. A failure within one grid requires a rerun of that grid. Rendering requires a fresh output filename. For a different native pixel count, pass e.g. `--width 6144` to render.py. Memory grows roughly with pixel count.

## Inspect and verify

* Each N/N.bin is 81 rows of big-endian binary64 values with no header. A row begins with seconds, cumulative ordered and mixed label crossing in m³, followed by pairs of tag volume and liquid volume in m³ for cells 3N/4 to N−1 inclusive. Cells are zero based. This stores the final millimetre in reference space. At all 486 sampled times across the six runs, captured tag plus cumulative crossing agrees with the initial tag within 2.32 × 10⁻²³ m³ on the reference machine.
* Extraction checks the five published observables at full recorded precision and the six complete binary field digests against reference.sha256. Use render.py with the data argument only to rerun numerical checks. These include the initial pulse, capacity, sample times, monotonic crossing and recorded inventory. The maximum computed fraction exceeds 1 by 2.45 × 10⁻¹⁵ or less in these fixtures. The renderer rejects excesses of 10⁻¹³ or larger and bounds only the display value to 1. Scientific records remain intact.
* render.py specifies the entire oblique projection and material palette. In normalised frame coordinates the position is (0.063 + 0.477d + 0.061j + 0.095t, 0.682 + 0.045d − 0.076j + 0.089t − 0.227c), with d = (X in mm − 3.56)/0.44, t = (seconds − 80)/80 and j = log₂(N/640). The renderer linearly connects neighbouring cell centres within each profile. It uses four arc samples per pixel, tent splatting, linear RGB blur and exposure, and sRGB encoding to 16 bits per channel. No stochastic samples or external assets are used.
* verify.py independently decodes the clean 4K PNG, checks its container, colour space and all six endpoint rings, and compares 12 regional RGB means with the reference to within two 8-bit levels. It reports byte identity separately. Two local encodes matched exactly. Compression libraries or floating-point implementations may differ. Passing these image checks cannot substitute for the numerical fixtures or visual review.
