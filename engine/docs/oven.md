# Baking in a prescribed oven · Core 0.7

A hot enclosure exchanges heat and vapour with an exposed face. A solid tray heats or cools the opposing face. Inside the food, gas changes volume, water moves and the material sets locally. The resulting changes in depth, density and thermal conductivity feed back into the next transport solve. The [numerical study](baking-study.md) tests this limited one-dimensional model. It cannot establish food safety, completion or optimal baking conditions.

## Host contract

Use Java 21 with `import org.gastronomica.*;` and the [Core library](api.md).

```java
Oven oven = Oven.at(22).advance(30);          // empty enclosure
oven = oven.withTemperature(210).advance(180);
Mixture prepared = WheatDough.proofed(.300, .65, 26, 3600);
PorousFood slab = WheatDough.slab(prepared, .045, 40);
oven = oven.advance(2100, slab);
MoistureProfile baked = slab.observe();
double heightM = baked.geometry().lengthM();
double centreC = ThermalProbe.atM(baked, heightM / 2, oven.tray(), oven.exposed());
double set = slab.setFraction(20);
byte[] restart = slab.save();
oven = oven.advance(300);                   // now empty
Oven.cool(22, 300, slab);                   // same time interval, separate control volume
MoistureProfile cooling = slab.observe();
```

* [Oven](../core/src/main/java/org/gastronomica/Oven.java) is an immutable setting and clock. Retain its return value. Temperature changes take effect immediately. Preheating an empty chamber simply establishes a prescribed condition over an interval. There is no measured ramp, heater power, thermostat, wall reservoir, air circulation solution, humidity feedback or tray depletion.
* A caller owns each mutable [PorousFood](../core/src/main/java/org/gastronomica/PorousFood.java) exclusively. Pass any number of distinct slabs to `oven.advance(seconds, a, b)`. Slabs are advanced in place without mutual exchange, shading, competition for space or load-dependent heat depletion. Multiple loads commit together. Omitting one from further calls leaves its state intact. Advance it separately with other [boundaries](moisture-api.md) or on the rack. Empty time never alters an absent sample.
* `observe()` gives an immutable profile. For time series, read `setFraction(i)` on the same single-owner thread as the profile. In this mode it records a local peak, while `cell.structure().gel()` includes hydrated gluten and degradation. Different meanings can yield different numbers. Use `cell.volumeM3()`, `geometry().faceM(i)` and `cell.porosity()` for transport geometry. The nested bulk `food().volumeM3()` and texture aeration are unrestrained estimates, not the current layer dimensions. `geometry().scale()` is one face area in m².
* Projecting a mixture starts a **new spatial ledger**. Its initial mass and sensible enthalpy are those remaining after preparation. Keep the mixture ledger for pre-insertion losses. Face heat, outlets and time on a slab are cumulative from projection, including after removal. Difference them over an interval to allocate transfers to each environment. Store the [GMST 4 checkpoint](state.md) and the external oven settings, time and event schedule separately.

## Enclosure and boundary assumptions

The public record accepts the following independent inputs. The bounds are software guards. They do not define validated ranges.

| Field | Unit | Allowed | Default with `Oven.at(T)` |
|---|---|---|---|
| `seconds` | s | 0–10¹² | 0 |
| `airC`, `wallC`, `trayC` | °C | 0–260 | T |
| `convectionWPerM2K` | W m⁻² K⁻¹ | 0–200 | 12 |
| `emissivity` | fraction | 0–1 | 0.90 |
| `transferMPerS` | m s⁻¹ | 0–0.2 | 0.012 |
| `vaporPa` | Pa | 0–101325 | 1200 |
| `trayWPerM2K` | W m⁻² K⁻¹ | 0–2000 | 35 |

Temperatures for radiation and gas laws are in kelvin. For the upper face in a large diffuse grey enclosure, define the secant conductance `hr = εσ(Twall + T₀)(Twall² + T₀²)`, with σ = 5.670374419 × 10⁻⁸ W m⁻² K⁻⁴. Freezing this coefficient at the previous outer **cell** temperature T₀ gives the heat flux into a cell of width Δx and conductivity k at its new temperature T.

```text
q = [h(Tair − T) + hr(Twall − T)] / [1 + (h + hr) Δx/(2 k)]
```

This is a half-cell resistance in series with the two parallel films. The lower face has only a contact coefficient and tray temperature. A zero tray coefficient insulates that face. `ThermalProbe.surface` reconstructs an instantaneous sensible flux and surface temperature. The outer cell temperature is a distinct spatial average. Latent flux acts on the cell separately.

The upper vapour film carries signed outward mass flux `hm (pcell − pair)/(Rv Tair)` in kg m⁻² s⁻¹. `vaporPa` is the *absolute water partial pressure*. At temperatures below boiling, choose it no higher than saturation for an ordinary gas. Hot-air settings can retain a fixed water partial pressure as the air heats. The code permits imposed supersaturation and does not precipitate mist. A nonzero film opens the [existing atmospheric steam path](moisture.md), including bulk venting. A closed hot specimen can be rejected if its state requires a pressure model. No liquid drains through the tray. `Oven.cooling(roomC)` is a ventilated rack boundary with h = 8, ε = 0.90, hm = 0.006 and 50% relative humidity, for 0–60 °C. `Oven.cool` applies it to both faces. Edges are always omitted.

**How the illustrative coefficients were selected.** [Carson and colleagues](https://www.sciencedirect.com/science/article/pii/S0260877405000130) measured apparent oven coefficients including radiation. Their main range of 15–40 W m⁻² K⁻¹ is useful as an order check. At 210 °C walls and a 100 °C cell, the default combined external coefficient is about 28 W m⁻² K⁻¹ before the half-cell resistance. Using an apparent coefficient directly as h would count radiation twice. [Andresen's DTU baking thesis](https://www.food.dtu.dk/-/media/institutter/foedevareinstituttet/publikationer/pub-2013/phd-afhandling-mette_stenby_andresen.pdf) discusses convection, radiant exchange and surface emissivity. The oven film speed has the order of h/(ρ cp) under a heat and mass transfer analogy with air volumetric heat capacity near 10³ J m⁻³ K⁻¹ and Lewis number near unity. The contact value represents imperfect support, deliberately of comparable order to the air and radiation path. Tray resistance, actual airflow, humidity, rack coefficients and emissivity are scenario assumptions with substantial uncertainty. None were inferred from a measured loaf temperature or mass curve.

## Preparation and local chemistry

[WheatDough](../core/src/main/java/org/gastronomica/WheatDough.java) builds one reproducible sample using the [catalogue](ingredients.md). Total **input** mass (0.01–10 kg) divided by (1.03 + hydration) gives flour mass. Added water is 40–120% of that flour mass, dry yeast 1%, salt 2%. This baker's hydration excludes the flour's inherent moisture. The preparation starts at 0–40 °C and uses 480 s of maximal kneading and 0–43200 s of insulated rest. The end of kneading may already contain CO₂. Neither gas content nor final volume is prescribed. No proof box temperature ramp, shaping degassing or starter ecology is implied.

The slab uses the pre-projection bulk volume divided by the input thickness (1–300 mm) for its footprint. Use 2–512 cells with initial width at least 10 µm. Arbitrary unlabelled mixtures and layers may instead use `PorousFood.uniform(...).aerate()` or `PorousFood.layers(...).aerate()`. The volume law requires a fresh, unfrozen slab with positive matrix reserve in every layer. It is an alternative to the [dehydration law](deformation.md). Comparing to a fixed slab requires omitting `aerate()` on the same initial projection.

The spatial solver continues [fermentation and chemistry](chemistry.md), [gas retention](retention.md), [starch and protein transformation](structure.md) and [dry-surface diagnostics](material-state.md) in each cell. Yeast has a temperature-dependent production rate, thermal loss of activity and finite substrate, including limited starch hydrolysis. CO₂ can escape when the evolving network fails to retain it. Heating can also liberate dissolved CO₂ into bubbles without generating new CO₂. The drying exterior can heat above the wet interior and brown as local reducing sugar reacts. Crust is the existing local dry-network index. There is no prescribed crust thickness or transition time. The model does not predict fracture, sensory quality, pore size distribution, ethanol evaporation or high-temperature volatile decomposition yields.

## Geometry model and provenance

[Baking as a moving boundary problem](https://doi.org/10.1016/j.jfoodeng.2008.09.037) describes the importance of internal moisture transfer and a drying exterior. [A model for the oven rise of dough](https://www.sciencedirect.com/science/article/pii/S0260877499000709) relates gas-cell growth to CO₂ and water vapour release and matrix rheology. [Zhang and Datta](https://doi.org/10.1016/j.jfoodeng.2005.03.058) couple baking transport and volume change. [Purlis et al.](https://doi.org/10.3390/foods10040778) survey the different levels of mechanical detail available. The following [reduced law](../core/src/main/java/org/gastronomica/Aeration.java) is a new, **unvalidated constitutive hypothesis** informed by those mechanisms. It does not implement those papers' fitted laws.

At each accepted thermal and chemical substep form a cell's free-volume contribution M in m³ from total condensed water W and its undissolved CO₂ B, both in kg. Water is assigned 1000 kg m⁻³ and bubble gas is treated as ideal, dry and atmospheric.

```text
B = max(0, CO₂ − dissolved capacity(W,T))
M = W / 1000 + B R T / (0.04401 × 101325)
L = (m_protein × coagulated / 0.075 + m_starch × gelatinized / 0.015) / m_food
g = 0 for L ≤ 1, otherwise the positive root of g = 1 − exp(−L g)
s_new = max(s_old, g)
V_new = V_old + [1 − (s_old + s_new)/2] (M_new − M_old)
```

* R = 8.314462618 J mol⁻¹ K⁻¹. [GasRetention](../core/src/main/java/org/gastronomica/GasRetention.java) uses the existing Ben Aissa approximation for dissolved capacity, capping the solubility coefficient's temperature at 50 °C and reducing the CO₂ partial pressure toward zero at boiling. This partition is instantaneous. The separate ideal volume ignores water vapour and trapped air in the bubble, and therefore misses steam-driven inflation. There is no new reservoir of gas or water.
* The dimensionless thermal connectivity g uses the earlier model's inferred protein and starch scales in wet mass fractions. Excluding hydrated native gluten lets a worked matrix support bubbles before the heat-formed network immobilises them. Setting s starts at g and never falls on cooling. Treating 1 − s as the still-compliant fraction with a trapezoidal increment is a modelling choice. Water loss then reduces free volume before setting and mostly leaves voids afterwards. No fitted expansion ratio, molecular cross-link estimate, explicit gas pressure, rupture, collapse, staling or mechanical equilibrium is claimed.
* For positive initial reserve `V − (1 − s) M`, its increment is `(s_new − s_old)(M_old + M_new)/2 ≥ 0`. Thus nonnegative mass and nondecreasing connectivity preserve a positive skeleton volume without introducing a moisture floor. Cell widths are V divided by constant footprint. No dry layer crosses another. After each accepted substep, thermal and moisture resistances use the new half-widths and properties use the new local volumes. Constituent masses and sensible energy are never scaled by the volume ratio.
* The [existing energy balance](moisture.md) includes sensible storage and transfer, latent transport, vented gas and changes in heat capacity from constituent conversion. It neglects pressure work, elastic energy, reaction heat and heat of dissolution. For scale, 0.18 L change against one atmosphere corresponds to about 18 J of displaced-volume work. A small ledger residual only verifies the terms represented. It does not establish accuracy of the geometry, crust, history of gas pressure or material temperature.

## Verification and next experiments

Run `./gradlew :core:test --tests org.gastronomica.OvenTest` from the engine directory. [The tests](../core/src/test/java/org/gastronomica/OvenTest.java) check an independently evaluated radiative flux, opposite humidity fluxes, passive ideal-gas expansion, ingredient identity invariance, proof and projection inventories, multiple-load transactions, cooling, ledger balance, deterministic restart, grid and interval sensitivity and three simulated hours of severe heating. [The reproducible study](baking-study.md) separates these checks from predictions.

The footprint constraint is closer to a laterally confined slab than a free-standing loaf. Increasing input mass at fixed initial thickness scales area, so the model omits the influence of aspect ratio and side heating. Next priorities are measured tray and chamber conditions, simultaneous height and internal temperature histories, temperature-dependent gas-cell opening under steam pressure, and a lateral transport comparison before fitting mechanics. Re-examine the proof and thermal setting kinetics independently before extrapolating this model to other flour systems.
