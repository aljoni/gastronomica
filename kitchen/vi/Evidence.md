# Can gas actually cross a visible opening?

**The decisive comparison is between a visible route, a measurable flow and the resulting pressure response.** Any one alone can be misleading. A thin film can block an apparent neck. Permeable material can conduct gas with no resolvable gap. Two regions can reach the same pressure through separate paths to ambient. A connection that equalises total pressure need not instantly equalise humidity, composition or temperature.

This is a targeted evidence review and a prospective test design. No new physical observations were supplied. The [Phase V overlap test](../v/Overlap.md) measured *computed* differences, including 3.496 kPa across the widest sampled overlap at 980 s in the closed arm. It identified a question about connectivity. It did not measure a pressure gradient in batter.

## What published work constrains

| Source and observation | Implication for this experiment |
|---|---|
| [Ohkita, Yamada & Endo](https://doi.org/10.3136/nskkk1962.40.5_370) varied the pressure and duration of mixing cream puff paste. Near 5% air, baked volume still depended on the preparation. | Determine both initial gas inventory and dispersion. A density fit cannot identify film survival, connectivity or a universal gas threshold. This paste was prepared differently. |
| [Turbin-Orger et al.](https://doi.org/10.1039/C5SM00100E) compared 5 and 15 µm voxel tomography of fermenting dough with confocal observations suggesting films between apparently connected cells. [Earlier high-resolution work](https://www.sciencedirect.com/science/article/abs/pii/S0733521012001695) identified the possibility of films thinner than 5 µm. | The segmentation and its resolution can change the gas graph. Test the intact-film and permeable-route alternatives. There is no measured critical overlap for hot egg batter here. |
| [Grenier, Le Ray & Lucas](https://doi.org/10.1016/j.jcs.2009.09.009) found local pressure rises up to 1.1 kPa in bread, pressure changes near −0.15 kPa on cooling and a need for additional thermal calibration to resolve small changes over an 80 K excursion. | Seek spatial pressure *differences*, probe drift and response time. Simultaneous changes deserve investigation. A single local reading cannot establish which cells share gas. A bread measurement places no hard cap on a different material. |
| [Bedre-Dine et al.](https://doi.org/10.1016/j.foodres.2025.116055) measured gas permeabilities of 6 × 10⁻¹⁷ to 3 × 10⁻¹⁵ m² in flatbread layers baked at 300 °C. Their condition below 8 × 10⁻¹³ m² for increases above 10 kPa came from **simulation**. [Prior delamination work](https://doi.org/10.1016/j.foodres.2023.113350) implicated water vapour and edge lifting. | Separate through-material permeability from edge leakage. Neither the measurement nor the simulated threshold calibrates a hot, wet, stressed film or a free opening. The flatbread was heated on a deck. |
| [Cernela, Heyd & Broyart](https://doi.org/10.1016/j.applthermaleng.2013.08.045) measured domestic oven heating including convection, air and equivalent radiation temperatures. Reported convection coefficients ranged from 6 to 16 W/(m² K) across free and forced convection. | The inherited 12 W/(m² K) is a plausible scenario. Record heater phase, radiation and cup exposure independently. A setpoint or an air trace alone leaves the heat flux ambiguous. |
| [Pudding batter rheometry](https://doi.org/10.1111/j.1745-4530.2009.00410.x) included small-strain oscillations at 10–76 °C. [Sponge cake experiments](https://www.sciencedirect.com/science/article/abs/pii/S0260877401000498) recorded temperature, surface and bulk moisture and expansion with different starting thicknesses. That batter had about 50–56% initial porosity. | These motivate a changing resistance and separate skin and bulk assays. Neither provides the large-strain law, fracture energy or hot load-bearing area of the nominal preparation. |
| [Cake release experiments](https://www.repository.cam.ac.uk/handle/1810/262107) measured shear force, work and residue across substrates. Most failures involved cohesive tearing or mixed modes. | Isolate pulling away from the wall, sliding along it, and tearing within the material. Tangential scraping work is a poor substitute for normal separation energy. |

### Keep the original discrepancy visible

[Shiratori & Matsumoto (1979), Fig. 7](https://www.jstage.jst.go.jp/article/jhej1951/30/3/30_3_231/_pdf/-char/en) is a **development comparison**. Their [report](https://doi.org/10.11428/jhej1951.30.231) describes continued internal change after peak external volume. The [original extraction](../iii/Measurements.md) records the graph-reading method and source digest. The 30 g *plain* analogue uses 10.5 g flour, 13.5 g whole egg and 6 g water. The separate milk preparation and the nominal 40 g study must not inherit its measured values.

| Paper / simulated oven (°C) | Approximate gain at 600 s (mm) | Phase III / IV / V computed gain (mm) |
|---|---:|---:|
| 150 / 150 | 10 | 0.619 / 0.808 / 2.359 |
| 200 / 200 | 43 | 0.228 / 0.531 / 8.745 |
| 250 / 240 | 59 | 0.734 / 1.015 / 10.626 |

The [preserved comparison](../v/reference/analogue.csv) misses all three graph readings by more than the analyst's ±2 mm reading allowance. That allowance is neither experimental variability nor a confidence interval. The paper used a tall 100 mL beaker and the midpoint of highest and lowest extents. A fixed circular cup and an area-weighted mean depth impose different confinement and observation rules. Aeration, exposure, mixing and the hottest setpoint also differ.

For every completed repeat retain the original signed residual **1000 × (mean depth at 600 s − mean depth at 0 s) − graph gain**, in mm, and the residual range for graph gain ±2 mm. With ring depths available also report the change in the midrange of the smallest and largest column depths as a separate, descriptive comparison. Never substitute it according to which error is smaller. Preserve stopped trials with reason and last accepted time. Do not fill a missing endpoint. Greater expansion or closer agreement here cannot demonstrate connected cavities or validate a door response. No source above jointly supplies timed intervention, resolved films, local hot permeability, adhesion, pressure and evolving shape for this charge.

## Independent checks before interpreting a specimen

These are reference limits for isolated mechanisms. They are not parameters for batter.

* **Pressure.** In two rigid volumes of a common ideal gas at fixed temperature, isolated from the exterior, the final pressure is Σ(pᵢVᵢ)/ΣVᵢ. In an adiabatic exchange conserve internal energy as well as both gas species. Recompute temperature from the final energy, including phase changes if present. A chamber with no conductive path should retain its independent state. Account separately for work when volumes move.
* **Time scale.** For fixed isothermal volumes and linear conductance G in mol/(s Pa), molar flow G(p₁−p₂) gives a pressure-difference e-fold time 1/[RTG(1/V₁+1/V₂)]. Compare the measured relaxation time with both the opening lifetime and the measurement response. If comparable, instant equalisation is a questionable limit. A common pressure imposed by a numerical projection is an assumption even when all inventories balance.
* **Leakage.** In a uniform dry slab with steady, isothermal, viscous ideal-gas flow, Darcy's law integrated over length L gives k = 2μL pᵣQᵣ / [A(p₁²−p₂²)] in m² for a volumetric rate Qᵣ at absolute pressure pᵣ and the same temperature. Reverse the gradient, check thickness scaling, then compare a sealed fixture and a bypass. Evaporation, cracks, slip, moving boundaries and nonlinear losses invalidate this simple inversion. With rigid parallel walls, no slip and small relative pressure drop, a long slit instead gives Q = w b³ Δp/(12μL) for width w and aperture b ≪ w,L. Doubling the aperture increases this limiting flow eightfold. The cross-section alone supplies neither L nor the narrowest aperture. Do not substitute a drawing's overlap width for b.
* **Loading.** A 40 g charge over a 64 mm bore contributes roughly 122 Pa of initial weight per base area. Pressure relative to ambient acting over projected area, weight, contact forces and resistance can be checked in a stationary force balance. A moving load requires its displacement history and work. Height loss by itself cannot identify fracture, wall slip, cooling, water loss or gas escape. A dissolved or condensed vapour inventory can change pressure without any leak.

### What a 10 µm hydraulic aperture means

An analytical scale check illustrates why the event duration matters. Consider two **hypothetical** equal rigid 1 mL volumes at common temperature, mean pressure 101325 Pa, small pressure difference, μ = 2 × 10⁻⁵ Pa s, a 25 mm wide slit and an 8 mm path. For no slip the volumetric conductance C = w b³/(12μL) gives G = p C/(RT) and a relaxation time V/(2pC). These dimensions are a transparent arithmetic fixture. They do not describe a measured gap or a reconstruction of the changing computational rings.

| Aperture b (µm) | C (m³/(Pa s)) | Pressure difference e-fold time (s) |
|---:|---:|---:|
| 3 | 3.516 × 10⁻¹³ | 14.04 |
| 10 | 1.302 × 10⁻¹¹ | 0.379 |
| 30 | 3.516 × 10⁻¹⁰ | 0.0140 |

A 0.25 s step would exceed the fastest of these idealised times. A bounded update alone cannot establish accuracy during a moving connection. Ten samples per fastest decay in this example would require over 700 Hz with matching transducer bandwidth. A 20 s image series could miss all three transients. Compare [rough-fracture experiments and the smooth parallel-plate limit](https://www.sciencedirect.com/science/article/pii/S1365160914002779) and [micromachined gas-channel experiments](https://doi.org/10.1017/S0022112001004128). Roughness, rarefaction and accommodation at the walls can matter. Neither rock nor silicon identifies conductance through a wet food film. At finite pressure differences, even the ideal isothermal viscous mass flux scales with the difference of squared pressures. Check the actual temperature, gas composition and changing geometry before extrapolating these limits.

## Where to put the next measurement effort

Start with a properly instrumented *empty cup*, then a repeatable loaded input and a visible geometry test. An unknown thermal boundary can mimic a change of permeability. A household series can challenge the scale and timing of expansion, mass loss and contraction if observable. Only a separate instrumented study can discriminate thin films, hot gas conductance and loss of load-bearing support. See [prospective methods and blank forms](measurement/README.md). Preserve competing hypotheses until those measurements distinguish them.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental research only. No assessment of food safety or suitability for consumption.
