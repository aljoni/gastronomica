# Ingredient and material interaction preview

Historical Studio 0.1.6 tests on Apple Silicon

The kitchen advances on the original Phase VII family of Core models. Start with [the operator guide](README.md) and [the two recording modes](Extended.md). Older design notes in this directory retain their original scope, particularly [the 0.1.5 cap experiment](Materials.md).

## Which quantities come from the experiment?

| Display | Computed input | Interpretation |
|---|---|---|
| Bowl or Pan liquid | Volume, liquid fraction, composition | Static full-wetting level from the vessel profile. No spreading kinetics or thermal feedback. |
| White or mixed egg | Local water, protein, fat, thermal transformation, brown index and depth | Optical estimate over a dark substrate. No separate membrane, settled yolk or bubbles. |
| Lobe, portion, block or mound | Bulk volume, composition and particle scale | Illustrative cap, block or repose shape. A separate yolk ingredient has its own bulk state. Whole egg is homogeneous. |
| Tissue | Bulk water, protein, fat, particle size, denaturation and browning | Rounded cut with optical grain, branching fat lines and one margin. No recorded microstructure or local fat conduction. |
| Spatial preparation | 37 moving columns with four depth cells each | Display-only reconstruction. Mesh retains the original hexagons. Inspect opens probes and the direct stroke plan. |
| Separate film | Liquid volume, area, temperature and integrated heat | One mobile charge with a nominal circular footprint indicator. The indicator is drawn just above the pan to avoid coplanar surfaces. It does not resolve coverage or lift the food. |

A name appears on the label and selects a catalogue entry during admission. Subsequent optical classification uses fractions and measured-in-model scales. The tissue proxy, for example, needs over 15% protein, over 35% moisture and at least 5 mm characteristic size. The approximate fraction (fat/917)/(fat/917 + other/1060) scales the width of the illustrative veins. Their painted area is not a constituent inventory. The outline, surface grain and margin are illustrative. No resolved marbling, connective tissue mechanics or arbitrary species prediction is claimed. The classification thresholds never trigger physics.

## Fill geometry and surface optics

[LevelSurface](../engine/core/src/main/java/org/gastronomica/LevelSurface.java) integrates each linear-radius interval of height h and radii a,b in metres as πh(a² + ab + b²)/3. Bisection inverts total volume. The static equipotential is a limiting case for a freely settling liquid subject to gravity with negligible capillarity and a completely wetted bottom. It is particularly uncertain for thin films. The [wetting review](https://electronicsandbooks.com/edt/manual/Magazine/J/Journal%20of%20Physics%20Condensed%20Matter/2005%20Volume%2017/0953-8984_17_9_001.pdf) discusses competition between wetting forces and gravity. A contact angle, tilt, yield stress, viscous flow timescale, dewetting and dynamic meniscus remain unmeasured. The room uses the same profile dimensions as its cookware. Outside profile capacity the display reverts to a portion marker. **Inspect** keeps a schematic bulk marker.

For 10 g of catalogue oil at 20 °C, 917 kg/m³ implies 10.9051 mL. The calculated bowl level is 0.560616 mm above its flat floor at a radius of 80.3637 mm. This illustrates an assumed boundary condition. Neither a real footprint measurement nor a spill calculation follows.

[IngredientSurface](src/org/gastronomica/studio/IngredientSurface.java) applies the optical coating before rasterisation. For each cell from base to top blend the underlying colour toward its state tint by 1 − exp(−κd), with d in mm. κ is a display coefficient in inverse mm comprising a 0.025 baseline, 0.48 times solids fraction, 0.50 times a protein and lipid pigment proxy and 2.35 times a setting response. Setting uses 1 − (1 − max(coagulated, gelatinised))^1.75. This approximates the opacity transition with an opaque render pass. There is no true refraction or measured light scattering. The [egg gel literature](https://ift.onlinelibrary.wiley.com/doi/10.1111/j.1365-2621.1986.tb11123.x) motivates keeping composition and processing separate. [Transparent heated gels](https://pubs.acs.org/doi/10.1021/jf960492s) are a warning against treating the mapping as universal. All optical coefficients are illustrative. Reflectance, spatially filtered detail and wetness shading adapt the Lab and film work described in [Finish](Finish.md).

## Reconstruction without a new solver

[Continuum](src/org/gastronomica/studio/Continuum.java) admits only the close-packed arrangement with all 90 immediate optical neighbours, unchanged orientation through depth, no tears or lift and centres within 0.08 pitches of their scaled reference lattice. The angular boundary is a smooth eighth-power mean of positive projected support distances. A common factor rescales the polygon to the sum of the footprint areas. At each sample, compact inverse-distance weights interpolate depth and optical fields within 1.5 mean pitches. Integrate each projected triangle's area times its mean vertex height and renormalise to the recorded total volume. The angular profile follows only the sample cloud. No azimuthal noise is added. A symmetric state can still look regular. No prescribed rim-height reduction remains.

[MaterialSurface](src/org/gastronomica/studio/MaterialSurface.java) falls back to local patches when the close-packed assumptions fail. Same-level direct attachments qualify within 1.04 pitches. An unbroken, ungelled pair can share a boundary within the inherited optical tolerance of 1.002 pitches. Farther out, the new test requires overlapping oriented hexagonal footprints on the six face axes and distance below the thermal stencil limit of 1.10 pitches. It never interprets an indirect graph path as a direct bond. The wet overlap rule is a display assumption, not evidence of mixing. A rupture blocks that seam. A collapsed or invalid construction falls back to the raw elements.

The enlarged support radius of 0.683 pitches determines common chords only. The free radius is still bounded by 0.58 pitches. Clip each footprint against the other power cells and the pan limit. Solve the local volume integral with the centre fixed at its depth sample. At fractional radius f = 0.61 the centre, inner ring and boundary carry integration weights f²/3, (1 + f)/3 and (2 − f − f²)/3. The inner ring absorbs the residual. The free lip and normals are optical rounding. Every local wall descends to the support, including paired faces. A three-site test caught a partial wall opening when a third cell truncated opposite faces at different positions. This is a display mesh with coincident internal faces, not a watertight exchange product.

**Switching reconstruction methods can change the silhouette abruptly.** No real rupture is inferred. In particular, repeated cap edges after a stroke can reflect sparse support. The method does not resolve fluid velocity, folded thickness, overturning beyond the column flip rule or curds. Use Mesh and the recorded contact and bond data. Higher mesh density cannot supply missing material mechanics.

## Thermal interaction

Layer bowl consumes two distinct packet owners transactionally. Both thermal inventories are exported into one PanSheet with independently recorded sources. The wet matrix must satisfy the original spread limits. The second source must be a pure liquid lipid charge of 5–25 g at 0–100 °C. Its measured-in-model heat capacity, density and initial enthalpy enter the existing CookingMedium and PanPool laws. The pure-liquid projection assumes no further phase transition at the supported temperatures. No oil crosses into the preparation.

The prescribed thermal plate is 0.040 m². The inherited film covers min(volume/0.0005 m, plate area), with preferential overlap of the food footprint. Gap discounts contact linearly to zero at the film depth. Where wet, contact conductance starts at 250 W/(m² K) with a series half-film resistance d/(2 × 0.17 W/(m K)). Dry contact retains the previous 310 W/(m² K) at zero gap. Pan to oil uses 250 W/(m² K). The bath takes a finite heat step before debiting heat delivered to the matrix at 10 Hz. These are provisional model choices. [Shallow frying heat transfer](https://arquivos.ufrrj.br/arquivos/202306814924e437030207de806caa67f/Arun_S._Mujumdar_-_Handbook_of_Industrial_Drying-CRC_Press_2006.pdf#page=1247) motivates a conductive oil path, without calibrating these coefficients.

Combined boundary heat equals matrix boundary heat plus film pan and air heat minus film-to-matrix heat already counted by the matrix. Include remaining film enthalpy and mass exactly once. No work estimate follows from kinematic blade movement. Details gives separate quantities. Transfer to Board with an active film is rejected. Remove both exports all remaining inventories. A film history requires Full, including after export. A kitchen containing an unsupported phase change rejects the whole proposed step. The visual full-wetting fill and the thermal film are distinct assumptions. The tool does not solve oil advection, melting, emulsification, uptake or displacement.

## Repeat the investigations

After building as described in README.md, run in a new working directory using absolute paths. The GUI checks require this Mac's graphical session and Metal device.

~~~sh
cp="$out/input/*:$out/test"
pkg=org.gastronomica.studio
java -Xmx512m -cp "$cp" "$pkg.IngredientCheck" create visuals
java -Xmx512m -cp "$cp" "$pkg.IngredientCheck" resume visuals
java -Xmx512m -cp "$cp" "$pkg.DirectCheck" create direct
java -Xmx512m -cp "$cp" "$pkg.DirectCheck" resume direct
java -Xmx512m -cp "$cp" "$pkg.SurfaceCheck" > surface.csv
java -Xmx512m -cp "$cp" "$pkg.ReconstructionCheck" > resolution.csv
java -Xmx512m -cp "$cp" "$pkg.InteractionStudy" > interaction.csv
~~~

The controlled study varies 0, 5, 10 and 25 g oil at equal matrix state and applies no stroke or one at spatial time 6 or 110 s. At 150 s the prescribed boundary changes from 145 to 20 °C. Separate long comparisons use alternative operator timings. These illustrate sensitivity. No experimental log was inferred from screenshots. No thermal, mechanical, optical or food-safety validation is implied.
