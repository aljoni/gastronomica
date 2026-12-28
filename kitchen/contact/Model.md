# Heat transfer across a deforming contact

[Findings](README.md) · [Measurement](Measurement.md) · [Inherited equations](../contraction/Mechanics.md) · [ThermalJoint](../../engine/core/src/main/java/org/gastronomica/ThermalJoint.java)

## Boundary of the calculation

The existing [drying slab](../drying/Model.md) transports heat and moisture through depth and changes ply volume and common footprint. The existing [released strip](../contraction/Mechanics.md) calculates an underside profile at selected states. Those two problems answer different questions. A mechanical reaction concentrated along a line carries no area in this continuum representation. A point with positive clearance can still exchange heat. The experiment asks how these conclusions change under explicit alternative heat paths.

The new Core component takes projected patches and independent path parameters. It does not know ingredient names, strip formulas, the kitchen or the viewer. StripContact uses a clearance-weighted contact fraction. MovingBed already places a gas resistance in series with an imposed coefficient. FilmContact treats finite film storage separately. An assumed path through water in this study has no such inventory or storage. No existing solver is switched to the new law.

## Heat paths

Let Aᵢ be non-overlapping projected areas in m² with underside clearance yᵢ ≥ 0 m. The assumed true solid fraction sᵢ vanishes wherever yᵢ > 0. In a flat patch it can range from zero to one. Let wᵢ be the fraction of the **remaining** area bridged by liquid. Represent unresolved physical clearance by δ and a gas temperature-jump resistance by an equivalent length m, both in metres. Neither is a measured roughness statistic. The gas and liquid conductivities are k_g and k_l in W/(m K). The direct solid path coefficient h_s and unresolved series coefficient h_b have units W/(m² K).

~~~text
h_g(y) = 1 / [1/h_b + (y + δ + m)/k_g]
h_l(y) = 1 / [1/h_b + (y + δ)/k_l]
G_s = Σ Aᵢ sᵢ h_s
G_g = Σ Aᵢ (1 − sᵢ)(1 − wᵢ) h_g(yᵢ)
G_l = Σ Aᵢ (1 − sᵢ) wᵢ h_l(yᵢ)
G = G_s + G_g + G_l                      W/K
H = G / Σ Aᵢ                             W/(m² K)
R = 1/H                                  m² K/W
Q̇ = G (T_plate − T_material)              W
V_l = Σ Aᵢ (1 − sᵢ) wᵢ (yᵢ + δ)           m³
V_g = Σ Aᵢ (1 − sᵢ)(1 − wᵢ) (yᵢ + δ)      m³
~~~

The zero h_b limit disables both void paths. At H = 0 the resistance is infinite. The temperature-jump term represents no extra volume. A change to δ changes the implied volume, which provides an independent experimental check. The code reports required fill. It supplies no liquid and moves no mass. A future film model must supply the volume, composition, heat capacity, phase state, capillarity and a separate exchange ledger. Here “wet” and “water” mean alternative conduction calculations, including cases where a water bridge could not persist.

Assume each face is isothermal over the assessed area. The resistances describe steady normal conduction, with simultaneous paths in parallel. A finite h_b stands for unresolved resistances in series with the gap. It is independent of the discretised material's internal half-cell resistance. Reusing an empirically inferred overall coefficient for h_b can count the same resistance twice. The inherited 250 value is a computational comparator only. Where temperatures vary laterally, the average H cannot generally be multiplied by the average temperature difference. Real spots also couple through spreading resistance, finite contact pressure, adhesion and changing roughness. Continuum gas conduction is suspect at very small gaps. Thick openings can require convection, phase transport, transient storage and radiation. No fitted crossover is assumed.

For an optional finite-lump verification with constant capacities C₁, C₂ in J/K and time t, set b = 1/C₁ + 1/C₂ and Q₁₂ = (T₁−T₂)[1−exp(−Gbt)]/b. Subtract Q₁₂/C₁ and add Q₁₂/C₂. This exact subproblem conserves energy, approaches a common temperature without crossing and permits either flux direction. The plate probes below instead use the inherited prescribed-temperature slab boundary.

## Sources and scale choices

* [Bahrami, Culham and Yovanovich](https://www.sfu.ca/~mbahrami/pdf/2004/M.%20Bahrami%2C%20J.%20R.%20Culham%2C%20M.%20M.%20Yovanovich%20-%20Thermal%20resistances%20of%20gaseous%20gap%20for%20conforming%20rough%20contacts.pdf) analyse gaseous gap resistance for conforming rough contacts. A [Waterloo treatment of conforming contacts](https://www.mhtlab.uwaterloo.ca/paperlib/papers/contact/gap_cond/confsurf.pdf) motivates the equivalent gas length. These engineering analyses support the separation of conductive paths. The present calculation does not transfer hard-surface contact mechanics to a deforming wet food.
* Use k_g = 0.026 and k_l = 0.60 W/(m K) as rounded near-ambient air and liquid water scales consistent with [tabulated properties](https://api.mountainscholar.org/server/api/core/bitstreams/e8f5001c-54d3-4e7b-bf0a-35e1fa600612/content#page=129) and the existing engineering conventions in Core. Their constancy across the experimental grid isolates geometric sensitivity. The actual hot mixture, dissolved solutes and vapour content would need their own properties.
* [Double-sided hamburger cooking experiments](https://doi.org/10.1111/j.1745-4549.2001.tb00455.x) report effective coefficients of roughly 250–650 W/(m² K) under controlled plate spacing. [Earlier minced patty experiments](https://www.sciencedirect.com/science/article/pii/0260877485900020) span approximately 200–1,200. These studies motivate changing the heat-transfer scale. Neither measures the microscopic h_s, h_b or medium coverage in this study. No independent thermal-joint measurements from the egg specimen are available here.
* The assumed elastic scales and the gel evidence that motivated them are documented in the [parent mechanics](../contraction/Mechanics.md). No contact parameter was adjusted against a desired contraction, temperature or visual result.

## Experiment definitions

The three-hour experiment uses a 2 mm, 45 cm², 9.36 g white slab starting at 12 °C over a 53 °C plate with full-footprint h = 250 W/(m² K). Ambient air is at 25 °C with h = 10 W/(m² K), emissivity 0.9, vapour transfer speed 0.008 m/s and water partial pressure 1,200 Pa. Reuse the parent free laminate at χ = 0.1 with 20, 40 or 80 cells through depth and 1 or 0.5 s outer steps. Separately run a held footprint at the nominal 40 cells and 1 s. The rapid challenge uses 184 °C for 600 s with a free white slab and a 15 mm, 12 cm² layered specimen consisting of 2 mm white and 13 mm yolk. The rapid cases test numerical limits. All are simulations.

At intervals of 120 s for slow runs and 10 s for rapid runs, extract a nominal 100 mm reference strip scaled by the common in-plane stretch. Resolve a quasi-static, small-slope, symmetric section under its own weight at 9.80665 m/s², with zero separation work in the free cases. The held case enforces the original footprint and zero lift. The reference elastic scale is 20 kPa. At nominal slow free states repeat the release at 2 and 200 kPa on identical thermal histories. Also replace the dry-deficit stiffness weighting by uniform weighting and recompute geometry on the same ply volumes. Neither mechanical variant feeds back. A row is outside the provisional screen if thickness/length exceeds 0.1, maximum absolute mismatch exceeds 0.1 or maximum slope exceeds 0.2. Passing the screen establishes neither solid coherence nor a physically sustained shape.

The half-strip samples use symmetry. The central flat portion is integrated exactly in projected length. The remaining arm uses midpoint quadrature, normally 512 intervals. Test 8, 32, 128, 512 and 2,048 intervals separately at 0, 120, 600 and 10,800 s for slow trials or 0, 10, 120 and 600 s for rapid trials. A profile of 65 uniformly spaced points on the full half-length is for display. A zero-width touching line receives no contact area. No microcontact pressure or release threshold is inferred.

|Law|Closed s|Wet w|h_s|h_b|δ, µm|m, µm|
|---|---:|---:|---:|---:|---:|---:|
|air|1|0|250|250|0|0|
|rough|0.1|0|250|250|20|0|
|wet|0.1|1|250|250|20|0|
|direct|0.1|0|1,000|250|20|0|
|less / more|0.1|0|250|250|2 / 100|0|
|jump|0.1|0|250|250|20|0.2|
|half|0.1|0.5|250|250|20|0|
|spots|0.5|0|250|250|20|0|
|series|0.1|0|250|500|20|0|
|equal|1|0|250|500|52|0|
|waterA|1|1|250|250|0|0|
|waterB|1|1|250|500|52|0|

All fractions, clearance scales and jump lengths are deliberately hypothetical. The 2–100 µm bracket moves from the scale of the final predicted gap towards the air resistance length k_g/250 = 104 µm. The 0.2 µm term probes sensitivity to a small extra resistance. Without accommodation, temperature and gas measurements it cannot serve as a rarefaction correction. The 52 µm case follows algebraically from 1/500 + 52×10⁻⁶/0.026 = 1/250. Thus every air path in “equal” matches “air” for any resolved y. At a different conductivity the degeneracy can be broken if the same δ and h_b apply. The effective coefficient remains a weighted sum, so s and h_s are also difficult to identify from a single heat-rate record.

Binary contact assigns 250 to flat area and zero elsewhere. Under the “air” assumptions, 250 × flat ≤ H ≤ 250. Convexity of 1/(a+by) for positive a,b implies H ≥ h_g(mean y) for this particular law. For a linear ramp from zero to d, integrating yields k_g ln(1+h_b d/k_g)/d. These bounds rely on the chosen path model and cannot be extrapolated to all interfaces.

## Independent short continuations

At the four nominal slow sample times, retain only geometrically screened sections with matching slab areas. Exclude the uniform-weight reinterpretation. For each eligible state copy the entire inherited slab and advance by one second, changing only the lower effective coefficient to parent, binary, air, rough, wet or direct. Repeat with 1, 2, 4 and 8 prescribed subdivisions. Keep H fixed through each pulse. The underlying slab still updates moisture and geometry. Its own finite-volume resistance between face and cell centre remains active. The recorded low temperature is a cell temperature. No profile is reapplied on the next parent step.

Check Δstored = Q_base + Q_other + Q_conversion − Q_vapour. Heat from a boundary into the specimen is positive. The vapour term carries the parent enthalpy including latent heat. Verify that total mass loss equals water loss and cumulative evaporation minus condensation over the pulse. A tiny negative loss indicates net uptake or round-off. The prescribed plate and upper environment are external reservoirs. No unaccounted liquid source, bending work, frictional dissipation or mechanical feedback is inferred. Repeated probes cannot be concatenated into a coupled history.

All fields with suffix H use W/(m² K), R uses m² K/W and WK uses W/K. Water loss is a fraction of initial water. The low and high water fields are cell wet-basis mass fractions. Fractions above 2 and 50 µm are projected areas relative to the whole footprint. A final underscore pair in a case name records the depth cell count and step frequency in Hz. See [ContactStudy.java](ContactStudy.java) for the parameter manifest and [audit.py](audit.py) for independent checks.
