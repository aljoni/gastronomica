# Beneath the Surface

**Gastronomica · Scientific Visualisation Studies · Volume I**

A gap smaller than two micrometres. Two readings that agree to a hundredth of a degree. A trace of liquid that crosses a piston only in the numerical approximation. Eight still studies and two controls explore what a calculation lets us see, and where it can mislead us.

[Download the full print collection](https://github.com/aljoni/gastronomica/archive/refs/tags/beneath-i-plates.zip) · [Silent 4K film][film] · [File checksums][sums] · [Run the experiments](REPRODUCE.md) · [Methods and limits](METHODS.md)

These are model results with **no independent physical validation**. Geometry includes analytical profiles, interpolated isotherms and abstract diagrams. Light and reflections are artistic. The work is an offline research pipeline, separate from the released Studio application. Open a scientific plate for units and interpretation before reusing a clean image.

## 01 · The hidden heat

[![Cut and separated temperature surfaces, from an icy blue core to a warm outer edge](previews/heat.jpg)][heat-p]

After 30 minutes the central mean is 58.03 °C. Eleven isotherms open around the coolest region. Each successive shell adds one degree. Only the diagram pulls them apart.

[6K artwork][heat] · [Scientific plate][heat-p] · [From grid to surface](geometry.py)

## 02 · Where fat moves

[![A lattice of amber and teal spheres and luminous edges in three basal layers](previews/graph.jpg)][graph-p]

At the central threshold, the lowest three layers contain 4.373 g of mobile lipid. Each sphere is a cell inventory. The rods encode magnitudes of exchanges during the last half second. They neither trace droplets nor show direction. Signed transfers are in the [numerical records](fields/README.md).

[4K artwork][graph] · [Scientific plate][graph-p]

## 03 · Two histories

[![Matched temperature sections shown as two reliefs on ivory paper](previews/histories.jpg)][histories-p]

The left sample reaches a central mean of 70 °C after 4,399.5 seconds. The gradual ramp on the right takes 6,781.5 seconds. The sections differ by less than 0.38 °C at every sampled location, yet the cups contain different amounts of water and lipid. The relief rises towards lower temperature.

[4K artwork][histories] · [Scientific plate][histories-p] · [Section registration](histories/README.md)

## 04 · Under pressure

[![Two exploded columns, blue for lower and amber for higher pressure](previews/column.jpg)][column-p]

Same synthetic material, same mechanical load. Reducing the right collector’s outlet conductance leaves more pressure in the column. The fixture alone can make the specimen appear stiffer. Circular hardware and gaps illustrate a one-dimensional model.

[4K artwork][column] · [Scientific plate][column-p] · [Mechanical experiment](../../research/lipids-vii/Column.md)

## 05 · The invisible error

[![Six banks of tracer-fraction profiles receding from coarse to fine resolution](previews/tracer.jpg)][tracer-p]

Each wire is a spatial snapshot. The tagged volume crossing the piston falls from 1.148550 to 0.005451 µL between 640 and 20,480 layers. The ordered control gives zero. Resolving this difference matters before drawing conclusions about where material came from.

[4K artwork][tracer] · [Scientific plate][tracer-p] · [Reproduce all six grids](tracer/README.md)

## 06 · The vanishing surface

| Reference | Half the transfer coefficient |
|---|---|
| [![Amber height field of cumulative evaporation at lift](previews/surface.jpg)][surface-p] | [![The same plot after a second solver run at half the coefficient](previews/half.jpg)][half-p] |
| **3.354 g** · [Artwork][surface] · [Plate][surface-p] | **1.975 g** · [Artwork][half] · [Plate][half-p] |

Each post sums the predicted loss of one moving top face over 9,000 seconds. The two calculations share their camera and scales. Lower height means less water left through that face. The model does not resolve surface cavities or a vapour plume.

## 07 · The last two micrometres

[![A fine gold and cyan ridge of 166 computed clearance profiles](previews/contact.jpg)][contact-p]

A thin egg-white strip dries for three hours on a 53 °C plate. For one calculated state, changing the assumed stiffness changes flat contact from 94.4% to 44.1%. The greatest opening is under 2 µm. Vertical magnification is **9,000×**. Compare the same view at true scale.

[6K artwork][contact] · [Plate][contact-p] · [True scale][control] · [True-scale plate][control-p] · [19 s silent camera study][film] · [Compute the profiles](contact/README.md)

## 08 · The butter clock

[![An ivory and amber clock plotting solid fat as 32 nested rings](previews/butter.jpg)][butter-p]

The clock starts at the left lip and reads clockwise. Its inner ring touches the heated plate. The outer ring represents the insulated top. Opposite faces have markedly different predicted solid fractions after five minutes. No liquid escapes in this model.

[4K artwork][butter] · [Scientific plate][butter-p] · [Thermal evidence](../../research/lipids/Butter-evidence.md)

---

[Source and regeneration](REPRODUCE.md) · [Verification](CHECKS.md) · [All files](https://github.com/aljoni/gastronomica/tree/beneath-i-plates) · [Original Lipids VII instruments](../../research/lipids-vii/README.md)

Gastronomica · Alex Nicholson · AI-assisted research, programming, design and review.

[heat]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/heat.png
[heat-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/heat-plate.png
[graph]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/graph.png
[graph-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/graph-plate.png
[histories]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/histories.png
[histories-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/histories-plate.png
[column]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/column.png
[column-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/column-plate.png
[tracer]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/tracer.png
[tracer-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/tracer-plate.png
[surface]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/surface.png
[surface-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/surface-plate.png
[half]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/half.png
[half-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/half-plate.png
[contact]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/contact.png
[contact-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/contact-plate.png
[control]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/control.png
[control-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/control-plate.png
[butter]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/butter.png
[butter-p]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/butter-plate.png
[film]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/Beneath-the-Surface.mp4
[sums]: https://raw.githubusercontent.com/aljoni/gastronomica/eabf78a459996e6f41de27b303b25ec3b527e849/SHA256SUMS
