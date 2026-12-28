# Shrinkage, void creation and surface restraint

[Results and reproduction](README.md) · [DryingSlab](../../engine/core/src/main/java/org/gastronomica/DryingSlab.java) · [Control-volume transport](../../engine/docs/moisture.md)

## Audit of earlier mechanisms

* A [bulk mixture](../../engine/core/src/main/java/org/gastronomica/Batch.java) estimates volume from non-gas mass times inherited specific volume plus a bubble estimate. It has no pan outline, solid stress or thickness field. Do not use this estimate to replace a spatial mesh.
* In [fixed and moving porous columns](../../engine/docs/deformation.md), water transport follows the material index. Let V₀ᵢ be original cell volume and Wᵢ the current kg of condensed water. Legacy moving mode sets Vᵢ = V₀ᵢ + η (Wᵢ − W₀ᵢ)/1000. Lab uses η = 0 for fixed and 0.5 for moving. The `ideal` sensitivity uses 1. In the latter two the common face area is A₀ times (V/V₀)^(2/3). Total thickness therefore scales as (V/V₀)^(1/3). Losing 90% of the starting water need not halve thickness. Local widths can even grow when area contracts faster than local volume.
* The [Lab projection](../../labs/macos/Engine/Experiment.java) treats each flat egg column as fully supported on its current footprint. The [Metal adapter](../../labs/macos/Sources/Renderer.swift) takes horizontal scale from the square root of the total area ratio and the three depths from the solver. Its sampled support layer and zone radii describe a visual mesh. They cannot establish actual contact or void geometry. Seed-dependent detail supplies no shrinkage force.
* In the separate Studio spatial preview, PanSheet assigns the same inherited half-collapse law to moving parcels. Depth cells shrink and alter the equivalent lateral pitch. Position, gap, orientation and the utensil network additionally affect contact. Those kinematic operations cannot identify a drying-induced peel force. The Studio implementation and old replays remain unchanged.
* The [mechanical strip model](../../engine/docs/strip-mechanics.md) has directional thermal strains and bending under a different set of assumptions. The [network stiffness diagnostic](../../engine/docs/material-state.md) indicates connectivity of a transformed material. It cannot be treated as an independently measured desiccation modulus. Neither closure is silently imported into this trial.

## The constituent check

[MoistureLaw](../../engine/core/src/main/java/org/gastronomica/MoistureLaw.java) uses additive volumes based on reference densities. With kg of water W, protein P, lipid F and remaining dry matter S, and volumes in m³,

~~~text
Vcond = W/997 + P/1330 + F/925 + S/1550
signed space = V − Vcond
V = Vcond + max(signed space, 0) − max(−signed space, 0)
~~~

The two nonnegative terms are reported separately as `pore_ml` and `deficit_ml`, summed after resolving each cell. A deficit means the additive estimate overfills the geometry. It is an unresolved density conflict. Transport clips the local porosity to [0,1]. The unmodified solver uses its 3/2 power for gas-phase connectivity. A clipped zero hides how large a deficit was present. `transport_pore_fraction` is the volume-weighted mean of those clipped values. `excess_volume_ml` measures total volume above the original envelope minus the net exported water volume at 997 kg/m³. It differs from absolute void volume whenever the original constituent balance is inconsistent.

At 1,040 kg/m³ a 9.360 g initial thin white occupies 9.000 mL by construction. Its estimated constituent volume is **9.0844 mL**. A void measurement cannot be inferred by assigning this residual to gas. The `balanced` sensitivity reruns three thin-white laws at both temperatures, holding composition, mass and area fixed while changing initial thickness from 2.000 to 2.01876 mm to accommodate the additive volume. The legacy 53 °C moving endpoint shifts from 1.635 to 1.654 mm. This correction of the starting convention does little to resolve the thickness question. The competing densities are themselves approximate. The original runs are retained.

## An incremental, testable closure

The new [Core component](../../engine/core/src/main/java/org/gastronomica/DryingSlab.java) takes a fresh fixed slab by copy, with a positive envelope remaining after hypothetical removal of all water. It excludes retained CO₂, active yeast, a hydrolysable starch pool, active aeration, previous porous elapsed time, and other active deformation laws. It accepts no drain or free liquid inventory. All calculations below use SI units. Constitutive ratios are dimensionless.

For each cell define d = (W₀ − W)/(997 V₀), J = V/V₀. A positive increment in d can contract the envelope or leave additional gas-accessible space. Partition that increment by competing incremental penalties. Let c be the fraction contracting and χ the initial matrix resistance divided by the effective drive towards eliminating voids. Assume relative resistance increases in proportion to 1/(1−d), the concentration increase if the initial dry envelope is preserved and there is no creation of new void space. This dependence is a **trial hypothesis**. It is not a measurement of capillary pressure, elasticity or a glass transition.

~~~text
minimise [(1 − c)² + χ c²/(1 − d)] / 2
c(d) = (1 − d)/(1 − d + χ)
dJ/dd = −c(d)
J(d) = 1 − d − χ log(1 − d/(1 + χ))       0 ≤ d < 1
J(d) = 1 − d                                d < 0
~~~

For χ = 0 the full departing liquid volume is lost. For very high resistance J approaches 1 during drying. For χ ≥ 0 and positive d, 1−d ≤ J ≤ 1 and the local response is monotone. A cell receiving more than its original water adds the excess at the full liquid partial volume. Changes are reversible, without plasticity, ageing or hysteresis. The dimensionless minimisation specifies an incremental partition. Its value is **not** an energy in joules. Resistance values 0.01, 0.1 and 1 test decade spacing. No case is privileged by physical evidence.

The trial also separates volume change from its directional allocation. Let eᵢ* = ln(Jᵢ)/3 be a cell's preferred isotropic logarithmic stretch and kᵢ = 1/(1−max(dᵢ,0)) its relative resistance. Every cell shares an equibiaxial in-plane logarithmic stretch e. In all three cases A = A₀ exp(2e) and hᵢ = V₀ᵢ Jᵢ/A.

| Arm | Definition | Assumption |
|---|---|---|
| `free`, `soft`, `resistant` | e = Σ kᵢ V₀ᵢ eᵢ* / Σ kᵢ V₀ᵢ | Minimises a quadratic penalty on in-plane mismatch, with χ = 0.1, 0.01 and 1 respectively. Flat and perfectly bonded across depth, free of imposed in-plane resultant. |
| `similar` | e = ln(V/V₀)/3 | Maintains overall aspect ratio. χ = 0.1. |
| `pinned` | e = 0 | Entire footprint restrained. χ = 0.1. |

The first law has zero weighted mean mismatch. It does **not** ensure moment equilibrium. Define rᵢ = kᵢ (e−eᵢ*) V₀ᵢ / V₀. The trial reports Σrᵢ as `restraint` and Σrᵢ(z₀ᵢ/H₀−1/2) as `bend_index`, using reference depth from the pan. These are dimensionless residuals about a specified plane. The latter changes sign in the thick laminate between slow and rapid endpoints. Neither quantity specifies a stress, curvature, adhesion force or failure threshold. Suppressing bending when this index is nonzero is an implicit kinematic constraint. The extreme dome thickening is a reason to test that constraint experimentally.

The calculation assumes zero separation and full local thermal contact throughout. Real restraint could cause curling, wrinkles, cracking, slipping or local lift-off. Predicting these requires measured adhesion and fracture behaviour, lateral degrees of freedom, and a contact law. This model has none of them. No new gaps or detached geometry should be drawn.

## Coupling and conservation

Every trial step calls the existing implicit [porous solver](../../engine/core/src/main/java/org/gastronomica/PorousSolver.java) on the last accepted geometry. It includes effective water diffusion, internal vapour diffusion, boundary exchange and possible atmospheric steam venting, thermal conduction and existing material transformations. New geometry changes the next step's area, path lengths, conductivity, density and porosity. Internal transport retries in the experimental wrapper keep the previous geometry until the complete outer step succeeds. The legacy moving solver updates its geometry at each accepted subdivision. In the wrapper a rejected call leaves the previously published state intact. There is no regridding of material history or extrapolation into a new layer.

External vapour export E includes steam. C denotes condensation from the surroundings. Internal liquid and vapour traffic sum absolute face transfers. They may greatly exceed specimen mass because each interface is counted and flow can reverse. With no other outlets in these protocols, the independent [audit](audit.py) recomputes

~~~text
mass remaining = initial mass − E + C
water remaining = initial water − E + C
stored sensible energy = initial energy + base heat + air heat + conversion − net vapour enthalpy
~~~

The inherited signed vapour enthalpy is Σ dm (2,500,900 + 1,735 T) J with T in °C. Thus Σ dm T = (net vapour enthalpy − 2,500,900 (E−C))/1,735. At the same temperatures the equivalent liquid sensible energy is 4,180 Σ dm T. The remainder is the model's net latent term. This decomposition adds no new source. For the combined Lab moving egg at 53 °C, 22.176 g left the specimen over three hours. Cumulative internal liquid and vapour traffic were 282.30 and 117.49 g. Exported vapour carried 56.975 kJ including 53.327 kJ latent. No mass transfer was deducted twice.

Conversion accounts only for changes in sensible capacity under chemistry. Mechanical work, fracture, interfacial energy, lipid latent heat, changes in pore gas storage and volatile breakdown beyond the inherited model are absent. An accurately closed ledger verifies this reduced thermal model only.

## Published evidence and measurements needed

[Mayor and Sereno's shrinkage review](https://www.sciencedirect.com/science/article/pii/S0260877403001444) and the [volume-change modelling review](https://pmc.ncbi.nlm.nih.gov/articles/PMC8067021/) motivate separating water removal, volume loss and deformation. [Case-hardening research](https://www.sciencedirect.com/science/article/pii/S0260877415002435) considers drying gradients, crust development and stress. [Non-cellular drying experiments](https://www.sciencedirect.com/science/article/pii/S0963996917306981) caution against assigning shrinkage solely from a glass-transition threshold. [Anisotropic papaya measurements](https://doi.org/10.1021/acsomega.6c00261) demonstrate the importance of tracking more than a single dimension. The [previous Gastronomica plant comparison](../../engine/docs/shrinkage-evaluation.md) found that a partial-collapse assumption outperformed ideal collapse for one dataset and performed worse for another. None of these results supplies χ for egg.

[Kenawi and colleagues](https://www.uaiasi.ro/firaa/Pdf/Pdf_Vol_63/M_Kenawi.pdf) reported egg-white water falling from 88.21% to 2.13% by wet mass over three hours in a forced solar dryer. Their 6–8 mm layers were whipped, the air was 48 ± 2 °C and airflow 1.9–2.4 m/s. With a hypothetical initial density of 1,040 kg/m³ and unchanged solids, this implies a mean removal flux per original footprint of 0.51–0.68 g/(m² s). That estimate uses `ρ H (x₀−x₁)/[(1−x₁)t]` and would change with aeration. The Lab moving 2 mm white reaches 4.15% wet basis after the same duration with the heat supplied through the base. Different loading, boundary conditions and air entrainment prevent direct validation. The study supplies no matched volume, gap or adhesion history for this contact test. No measurements were fitted here.

Prioritise measurements that distinguish the mechanisms.

1. Record specimen mass and initial density independently, projected area and a side profile against calibrated scales. Track tare, pan surface temperature, air temperature, humidity and airflow. Target mass resolution 0.01 g or better for a 9 g region, 1% area repeatability and 0.05 mm height resolution. Measure repeatability from actual standards and repeated images. Do not treat nominal resolution as accuracy.
2. Use at least three independently prepared specimens per condition for an initial variance estimate. Compare the observed volume ratio at matched water loss before comparing at matched times. Use multiple height locations or profilometry because a single height cannot determine volume after curling. Reserve an independent batch and changed boundary condition before estimating parameters. Record failed trials, edge motion and loss of contact.
3. Independent solids assays, void imaging, surface displacement and peel or adhesion tests at controlled moisture and temperature would constrain the volume, lateral and failure laws separately. Measure local lift and contact before using a reduced area in heat transfer. Thin specimens can be perturbed by probes or compression. Establish the thermal protocol and suitable instrumentation in a supervised laboratory before interpreting high-temperature tests.

The immediate next question is whether lateral contraction, real void creation or partial detachment dominates at the same water loss. Do not select the law that looks most like a cooked egg.
