# What passes between layers?

The central question is whether a sheet takes up water during heating and during rest. At the same time, the stack can lose water to the room. Heating each layer as a separate exposed sample would miss the exchanges at its two buried faces.

[LayeredOven](../engine/core/src/main/java/org/gastronomica/layered/LayeredOven.java) uses one thermal and water balance for each material volume and a separate thermal balance for a stainless base. Its inputs are prepared mixtures, dimensions, subdivisions, boundary conditions and parameter choices. Layer labels have no role in the equations. Results describe this model only. They cannot establish food safety, flavour or suitability for consumption.

## Why a one-dimensional stack?

[Nicolaï and colleagues](https://doi.org/10.1111/j.1365-2621.1995.tb01383.x) reported similar temperatures from a layered 1D mesh and a homogeneous axisymmetric mesh in their lasagna heating study. They also found that evaporative cooling mattered at elevated surface temperature. Their measurements concern a different product and oven. No matched curves for these preparations, interfaces and boundary conditions were available for quantitative validation.

The working approximation treats horizontal slices as uniform and follows the dry matrix through depth. This preserves the order of thin dissimilar layers, makes interface fluxes auditable and reuses the [existing coupled solver](../engine/docs/moisture.md). Resolving 3D flows would require additional measurements of contact, permeability, shear and edge conditions. Omitted edge heating can be substantial. A 27.46 mm stack in a 300 × 200 mm tray has about 0.0275 m² of side area compared with 0.060 m² on its top. This calculation is most relevant to an interior column. A rendered section extends the column laterally. It does not calculate knife forces, fracture, filling extrusion, corner drying or lateral temperature gradients.

## Transport assumptions and external checks

| Quantity | Model choice | Evidence and limits |
|---|---|---|
| Liquid mobility scale | 1.0 × 10⁻¹⁰ m²/s at 60 °C in every layer. Arrhenius activation 25 kJ/mol, temperature clamped at 0 and 100 °C. | [Maeda et al.](https://doi.org/10.3136/fstr.15.107) obtained 4–7 × 10⁻¹⁰ m²/s for boiling noodles from MRI and a diffusion model. Their [discussion, p. 112](https://www.jstage.jst.go.jp/article/fstr/15/2/15_2_107/_pdf#page=6) cites 2.6–3.1 × 10⁻¹⁰ for lasagna at 100 °C. With the existing activation parameter our selected scale gives 2.63 × 10⁻¹⁰ at 100 °C. This guided the choice. |
| Holding after cooking | Same law throughout the rest. At 22 °C the coefficient is 3.13 × 10⁻¹¹ m²/s. | [McCarthy et al.](https://doi.org/10.1111/j.1365-2621.2002.tb08723.x) report 0.8–1.6 × 10⁻¹¹ m²/s during post-cooking redistribution. Our nominal room-temperature coefficient exceeds that range. The interior here remains much hotter after 900 s, and sauce supplies water across interfaces. The cited effective Fickian coefficients cannot identify these separate pathways. |
| Water association | Protein and fibre sites 0.10 kg/kg each. Starch 0.07 rising to 0.11 with gelatinisation. Affinity 8, matrix solubility 0.02. | [Core sorption assumptions](../engine/docs/moisture.md) are uncalibrated. All layers use the same site coefficients. Composition and state determine the local potential. No pressure-driven liquid or solute transport. Internal vapour transport uses nominal open gas connectivity subject to porosity. Combining this with an effective mobility may double-count part of the physical rate. |
| Conductivity and storage | [Core transport properties](../engine/docs/transport.md) use Choi–Okos constituent polynomials from 0 to 150 °C, clamped outside that interval, with an air correction. [Heat capacities](../engine/core/src/main/java/org/gastronomica/Component.java) are constant per constituent. | No local measurements for the cooked sauces, pasta or grated topping. Each half-cell contributes its own thermal resistance. Perfect wet contact is a limiting case. A configurable extra thermal resistance acts once at each actual layer boundary and does not impede water transport. |
| Exposed face | Air and radiant enclosure 180 or 160 °C. Convection 12 W/(m² K), emissivity 0.90, mass film 0.012 m/s, vapour partial pressure 1200 Pa. | [Prescribed oven](../engine/docs/oven.md) with no preheat lag or humidity feedback. At 180 °C walls and a 100 °C cell the combined convective and radiative coefficient is 26.53 W/(m² K), within the typical apparent range of 15–40 in [Carson et al.](https://www.sciencedirect.com/science/article/abs/pii/S0260877405000130). That comparison gives an order of magnitude only. |
| Lower face | 1 mm stainless base initially at 22 °C. Underside film 35 W/(m² K) to prescribed oven setting, ideal food contact. | [Euro Inox tables for 1.4301 / 304](https://worldstainless.org/Files/issf/non-image-files/PDF/Euro_Inox/Tables_TechnicalProperties_EN.pdf#page=18) motivate 7900 kg/m³, 500 J/(kg K), 15 W/(m K). These approximate room-temperature values remain constant. Film and contact are illustrative. Sidewalls and the rest of the appliance have no inventory here. |
| Rest | Base remains attached. Underside film 8 W/(m² K). Upper face convection 8 W/(m² K), emissivity 0.90, mass film 0.006 m/s and 50% relative humidity. Room and walls at 22 °C. | A ventilated support with no insulation by a counter. Heat and vapour can still leave. Rest continues all local kinetic equations. |

Intrinsic conductivities, exchange coefficients, densities and empirical reaction rates warrant separate calibration. The [cheese rheology review by Lucey et al.](https://doi.org/10.3168/jds.S0022-0302%2803%2973869-7) distinguishes the effects of milk fat and the casein matrix. The recorded `melt` field is only the estimated liquid fraction of lipid, with a nominal 24–36 °C linear band for this grated input. The model omits fat fusion enthalpy, oil drainage and flow of a casein network. With no new coagulable fraction or explicit residual reducing sugar assigned to the aged curd, its zero denaturation and browning indicators cannot predict the actual cheese's appearance.

## How state moves

1. At assembly the client reloads the [recorded loads](Research.md), portions the mixtures and prescribes uniform spreading. The 21 positions start with a base portion, then five repetitions of sheet, meat sauce, white sauce and grated material. The five sheets enter unboiled. The trim stays outside. Thickness is transferred bulk volume divided by footprint. Within a layer, split the actual input evenly by mass. The solver creates an explicit face list including 0 and total depth. A cell never changes its material identity.
2. Each cell retains its elapsed preparation time, scaled component pools and ledger, bulk temperature, transformation fractions, particle scale and mixing history. The old bulk skin and its separate temperature describe a previous exposed face. Spreading resets skin to zero and sets the new local surface temperature equal to bulk, following [the existing projection](../engine/core/src/main/java/org/gastronomica/SpatialFood.java). In the unheld pilot the meat sauce skin index was 0.03571 with a +0.20266 °C offset, white sauce 0.00794 with +0.01255 °C, sheets and cheese zero. These diagnostics carry no independent mass or heat. The original checkpoints preserve them. Spatial peaks, exposure and the spatial balance start at assembly. Use the pre-assembly ledgers separately.
3. [PorousSolver](../engine/core/src/main/java/org/gastronomica/PorousSolver.java) advances water and temperature together by backward Euler. It solves the block tridiagonal Newton system and retries failed steps at half the interval. Conductivities, mobilities, radiation coefficient and geometry are lagged. At the endpoint it evaluates storage, donor enthalpies and activity. Then it applies [structure](../engine/docs/structure.md) and [chemistry](../engine/docs/chemistry.md), including pressure relief after reactions if required. The chemistry activity proxy differs from the exported transport activity. Fermentation and hydrolysis are disabled in this protocol.
4. The pinned [volume law](../engine/docs/deformation.md) updates each cell after the accepted substep. For local water change ΔW kg since assembly, `V = V₀ + collapse × ΔW / 1000` in m³ and `width = V / area`. Setting collapse to 1 assumes a displaced volume of 1 cm³ per gram with an invariant skeleton and void reserve. Setting it to 0 freezes geometry. No extensive inventory is rescaled. The moving case rejects a cell with no remaining volume at zero water. Use the recorded faces for sections. The nested mixture volume does not describe the constrained geometry.

**Check for overpacking.** The independent audit reconstructs a nominal condensed volume from water, fat, protein and residual solids at 997, 925, 1330 and 1550 kg/m³, as in [MoistureLaw](../engine/core/src/main/java/org/gastronomica/MoistureLaw.java). This differs from the bulk ingredient volume convention used for spreading. At assembly its ratio to the geometrical volume reaches 1.0180 in the sheets and 1.0051 in the white sauce. The 180 °C pilot reaches 1.0227 in the lowest sheet. The transport law floors the inferred gas porosity at zero. Thus even moving geometry does not give a self-consistent prediction of pore volume. The effect is far larger in a fixed grid as sheets gain water. Report this discrepancy with any moisture inference. No density was adjusted to eliminate it.

### Interface equations

Write `lᵢ` for the distance from each cell centre to the shared face, `A` for face area, `R` for additional resistance in m² K/W and `Δ` for left minus right. Apply each internal flow with opposite signs to the two balances.

```text
G(y)  = A / (l₁/y₁ + l₂/y₂)               zero if either y vanishes
qcond = A ΔT / (l₁/k₁ + R + l₂/k₂)        W
mL    = G(DL S/V) Δx                        kg/s
mV    = G(DV) Δp / (461.5 Tbar)             kg/s
q     = qcond + mL hL(TL) + mV hV(TV)      W
hL(T) = 4180 T                              J/kg
hV(T) = 2674400 + 1735 (T − 100)            J/kg
```

Here `S` is solution mass scale in kg, `x = activity / (1 − activity)`, `p` is equilibrium vapour partial pressure in Pa and Tbar is the old mean absolute temperature in K. TL and TV are each donor's temperature in °C. Opposing liquid and vapour fluxes are possible. The exposed face exchanges vapour with the room. The [atmospheric vent assumption](../engine/docs/moisture.md) additionally permits local flash escape throughout a specimen with an open film, including across nominally impermeable interior strata. This can overstate deep water loss and evaporative cooling. Gas inventory, pore pressure transients, gravity-driven pooling and lateral steam paths are unresolved.

### Finite base

The 0.060 m² base has capacity `C = 237 J/K`. Let `r = d/(2 k)` be the resistance per area of half the base, `h` the prescribed underside film coefficient, `Tₛ` the prescribed setting, `T₀` the previous base temperature and `Rwet` the additional resistance between base and food. The single unknown base temperature can be eliminated exactly from the backward Euler equations for one step.

```text
u     = h / (1 + h r)
c     = C / (A Δt)
Tref  = T₀ + u (Tₛ − T₀) / (u + c)
heff  = 1 / (Rwet + r + 1 / (u + c))
Tnew  = Tref − Qlow / (C + u A Δt)
Qin   = u A Δt (Tₛ − Tnew)
```

Pass Tref and heff to the lower contact boundary. Core adds the first food half-cell resistance and returns Qlow in J, signed into the food. If the inner nonlinear solver subdivides the step, it holds the equivalent boundary fixed and uses cumulative Qlow for that base update. Temperature continuity within such a retried step is approximate. Food and base changes commit together only after success. Heat exchange with the base cancels from the total energy balance.

```text
M       = M₀ − netEvapKg
Hfood   = Σ cpJPerKᵢ Tᵢ
Hfood   = H₀ + Qlow + Qhigh + conversionJ − vaporJ
C Tdish = C Tinitial + Qin − Qlow
```

All ledger Q values above are cumulative from assembly. Vapour energy includes sensible and latent terms. The conversion term accounts for changes of heat capacity at constant temperature. There is no separate chemical heat, bond energy, heat of mixing or deformation work. The mass equation assumes no other outlet or gas production, as in these runs.

## Interface and restart

From Java 21, supply two or more cells in total, each initially at least 10 µm thick. Every layer needs unfrozen material with a nonvolatile matrix and identical `Parameters`. The study uses `new Parameters(1, 0, 1, .06)`. For an existing pair of prepared mixtures a minimal example is

```java
var layers = java.util.List.of(
    new LayeredOven.Layer("bottom", bottom, .002, 4),
    new LayeredOven.Layer("upper", upper, .001, 2));
var base = new LayeredOven(layers, .060, .5, true);
var run = base.copy().bake(1800, 180).rest(900, 22);
var profile = run.observe();
var ledger = run.ledger();
```

Import `org.gastronomica.layered.LayeredOven`. The three-argument constructor keeps geometry fixed. The fourth argument selects full water displacement. The longer constructor accepts dish, transport, interlayer thermal resistance and continuous collapse fraction. The wrapper supports an in-memory branch with `copy()`. For the complete experiment replay from input checkpoints and settings.

The underlying `PorousFood.layers` accepts a slab with all reference faces supplied. Its `advance` overload takes one thermal resistance for each internal face, supplied on every call. Explicit reference faces use GMST version 5 on save. It inserts N+1 doubles in metres, bottom to top, immediately after cell count in the v3 layout and allows zero lipid loss. [Legacy frames](../engine/docs/state.md) 1–4 retain their old paths and older readers reject the new version. Nonuniform reference slabs reject aeration and legacy downgrades. This checkpoint contains only the food, excluding the dish, boundary schedule, layer labels and external resistance inputs. The bulk preparation checkpoints have their own unchanged format.

## Reproduction and diagnostics

Run from the repository root with JDK 21 and Python 3.9 or later. Substitute the unheld default study recording directory for `RUN`. The independent Python audit runs directly on recorded values. Additional positional trial directories enable comparisons with the first. Use `;` as the Java classpath separator on Windows.

```sh
(cd engine && ./gradlew :core:test --tests org.gastronomica.layered.LayeredOvenTest)
CP=engine/core/build/classes/java/test:engine/core/build/classes/java/main:engine/core/build/resources/main
java -Xmx280m -cp "$CP" org.gastronomica.layered.LayeredDiagnostic > synthetic-diagnostics.csv
java -Xmx280m -cp "$CP" org.gastronomica.layered.LayeredDiagnostic RUN > prepared-diagnostics.csv
python3 lasagne/audit.py RUN > layer-audit.json
```

[Focused tests](../engine/core/src/test/java/org/gastronomica/layered/LayeredOvenTest.java) check an analytical two-cell heat exchange with interface resistance, liquid diffusion with donor energy, finite-base balance and insulated equilibration, inversion, preparation histories, label invariance, replay including malformed checkpoint rejection, transactional failure, moving cell volume and insulated cosine-mode refinement. An early test expected exact isothermality in wet and dry cells at 22 °C. It observed a 1.34 × 10⁻⁵ °C departure. Different activities drive vapour and latent heat even at uniform temperature. Separate tests verify the sign of this effect and exact isothermality in the liquid-only limit.

The [diagnostic driver](../engine/core/src/test/java/org/gastronomica/layered/LayeredDiagnostic.java) first allows a 20-layer independent material test with synthetic wet, worked, gel and cold loads. They start at 1.93 kg and 32 mm. For 100 cells and 0.5 s intervals at 180 °C the fixed case reaches a nominal volume ratio of 1.635 by the end of rest and a mean of 85.606 °C at oven exit. Water displacement gives 0.988 and 89.937 °C respectively. The large discrepancy helped identify fixed geometry as a poor assumption during uptake. Three alternating increments up to 0.01751 °C occurred at a coarser 1 s interval. This trial is independent of the recipe.

With a recording directory the driver reconstructs loads from the default unheld sources and recorded portion masses. Direct splitting can differ by floating-point roundoff from the client’s successive division. It measures every requested solver step, resetting the reversal detector at removal. The table gives capacity-weighted temperature and total mass after 1800 s and a further 900 s at room conditions.

| Setting °C | Cells | Step s | Exit °C | Exit g | After rest °C | After rest g |
|---:|---:|---:|---:|---:|---:|---:|
| 180 | 62 | 0.50 | 99.969 | 1593.094 | 81.788 | 1581.263 |
| 180 | 62 | 0.25 | 99.969 | 1593.084 | 81.787 | 1581.249 |
| 180 | 124 | 0.50 | 99.827 | 1589.745 | 81.495 | 1577.509 |
| 160 | 62 | 0.50 | 98.695 | 1641.361 | 80.806 | 1628.108 |
| 160 | 62 | 0.25 | 98.695 | 1641.352 | 80.806 | 1628.099 |
| 160 | 124 | 0.50 | 97.979 | 1636.180 | 80.147 | 1622.817 |

For these six trials the largest absolute residuals were below 3 × 10⁻¹⁵ kg and 7 × 10⁻⁹ J. No cell had three consecutive temperature or moisture increments alternating in sign above 10⁻⁸ °C or 10⁻¹⁰ wet mass fraction respectively. The 10 s recording does show reversals during early equilibration. Coarse sampling can span several changes of direction. Doubling subdivisions changed exit means by up to 0.7163 °C and exit mass by up to 5.181 g. Halving the time interval had much smaller effects. These observations cannot establish spatial convergence of local peaks or of chemical indicators.

[The independent audit](audit.py) verifies the 21 positions against the transfers, checks available source digests and recomputes temperature, mass, water, enthalpy and base balances from 10 s recordings. It checks moving-face increments, bounds, history monotonicity where required and tracking of the fixed dry constituents. It rejects residuals over 10⁻¹⁰ kg or 10⁻⁵ J and reports the largest alternating three increments and unclamped occupancies. Energy in a sampled interval is checked against the vapour enthalpy envelope for one-directional transfer. Simultaneous condensation and evaporation could leave that envelope, so such intervals are counted for review. The audit cannot reconstruct unresolved fluxes from net transfers. When comparing meshes it uses layer means, weighted by capacity for temperature, mass for moisture and starch for gelatinisation, at common times. RMS gives equal weight to each layer and time. A zero starch inventory carries zero gelatinised starch.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
