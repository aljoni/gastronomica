# Evolving geometry and material interfaces

**Historical research plan after 0.4.0.** See [0.5 moving slabs](deformation.md) and [two radial zones](rim.md) for the implemented subset. The following text records the original proposal.

**0.4 status.** Gastronomica currently advances heat, water and local reactions on a fixed grid. This document proposes a route to changing shape, dividing material and joining pieces. The proposed operations, deformation laws and verification cases have **not been implemented or validated**. They have no food safety interpretation.

## What a change of shape must do

Consider a 20 mm slab with 100 cm² on each broad face. Ignore edges and mechanical heating for this example. These are geometric calculations, independent of any food measurements.

| Operation | Resulting dimensions | Broad area available to surroundings if fully separated | Distance from midplane to a broad face |
|---|---|---|---|
| Original | One 20 mm slab | 200 cm² | 10 mm |
| Roll at constant volume | One 10 mm slab, 200 cm² footprint | 400 cm² | 5 mm |
| Cut parallel to the faces | Two 10 mm slabs, 100 cm² footprint each | 400 cm² | 5 mm |
| Cut across the footprint | Two 20 mm slabs, 50 cm² footprint each | 200 cm² plus newly exposed edges outside the slab model | 10 mm |
| Stack the two thin slices flush | Two 10 mm layers in contact | 200 cm² with a 100 cm² internal interface | 10 mm for the stack |

In a conduction-limited comparison at fixed thermal diffusivity `α`, halving the path reduces the characteristic diffusion time `L²/α` to one quarter. Surface resistance, evaporation, contact and material changes can alter the actual heating time. Rolling transports a continuous depth profile into a thinner sheet. Slicing creates two new faces from the interior. Their thermal and chemical histories generally differ from those of the original faces. A mass fraction alone cannot describe either operation.

## Existing seams and limitations

* [Bulk mixtures](api.md) support homogeneous portioning and recombination. [Spatial projection](spatial-api.md) creates a copy. A copied branch represents a counterfactual and carries a complete inventory. Counting two copies as two portions duplicates matter.
* `Geometry` stores one length, one scale and a uniform cell count. Slabs exchange across their two broad faces. Cylinders omit end caps. Spheres and cylinders require radial symmetry with a closed centre. Turning a slab changes reservoirs while retaining material coordinates.
* `PorousFood.layers` accepts different cell loads and `MoistureMaterial` definitions at projection. Neighbouring cells exchange through their common face. There is no independent interface resistance, partial overlap, detached piece or moving contact patch. A prescribed `Boundary.contact` is an external thermal reservoir.
* `PorousSolver` caches node volumes and uses `areaM2 / spacingM` with harmonic conductances. `MoistureLaw.prepare` estimates void fraction from condensed volumes and the grid volume. Thus drying can increase estimated porosity even when a real sample contracts. The nested bulk `Observation.volumeM3` includes a gas-volume estimate and does not determine spatial dimensions. Equilibrium water partial pressure does not supply total gas pressure or stress.
* The fixed domain has no mechanical degrees of freedom, stored strain energy or work ledger. Updating only a reported thickness would leave the flux calculation unchanged. Re-projecting a warmed sample from a bulk average would erase gradients and spatial history.

## Evidence for separate material laws

The relationships below motivate measurements and model choices. None provides transferable constants for every food.

| Primary evidence | Design consequence |
|---|---|
| [Ratti measured shrinkage of potato, apple and carrot particles](https://doi.org/10.1016/0260-8774(94)90125-2) across shapes and drying conditions. [Porosity measurements in dried plant tissues](https://www.sciencedirect.com/science/article/pii/0260877495000585) show process-dependent pore structure. | Measure dimensions and porosity separately. An evaporated liquid volume can leave pore space, reduce exterior size or contribute to both. |
| [Beef cuboid experiments](https://doi.org/10.3390/foods9091289) distinguish transverse and longitudinal shrinkage across muscles and ageing treatments. [Chicken and salmon experiments](https://www.sciencedirect.com/science/article/pii/S0023643807002733) recorded area shrinkage and cook loss under confined heating. [Blikra et al.](https://doi.org/10.1016/j.jfoodeng.2020.110004) investigated a volume-loss approximation for cod. | Retain fibre direction, processing state and constraints. Test a volume-loss closure against independent dimensional measurements before transferring it to other cuts. Area alone cannot determine thickness. [Anisotropic mechanics in pan frying](https://doi.org/10.1016/j.crfs.2025.101230) illustrates a higher-cost modelling option. |
| [Instrumented dough sheeting](https://doi.org/10.1205/fbp.04184) distinguished detachment thickness and final sheet thickness. [Snapback experiments](https://doi.org/10.1002/jsfa.3378) varied flour properties and processing conditions. | Accept a measured final thickness first. Predicting it from roller gap would require rheology, relaxation time and loading history. |
| [In-oven tomography](https://www.sciencedirect.com/science/article/pii/B9781891127595500316) resolved nonuniform expansion and pan constraint. [Depanning experiments](https://www.sciencedirect.com/science/article/abs/pii/S0260877416300747) examined collapse, internal pressure and pore connectivity. [Coupled baking mechanics](https://doi.org/10.1002/aic.10518) links deformation, gases and transport in a model. | Separate gas production, pore connectivity, support, stiffness and gas escape. Collapse can change void space without a proportional loss of water. Avoid prescribing final height from a reaction index. |
| [Continuous heat-flux measurements during grilling](https://www.sciencedirect.com/science/article/pii/S0260877418303698) followed contact changes over time. [Frozen-muscle slicing experiments](https://pubmed.ncbi.nlm.nih.gov/22062322/) measured cutting work under specified conditions. | Record real contact area and force separately from nominal footprint. Treat work-free cutting as an explicit idealisation. Frozen fracture parameters have no assumed validity for warm tissue. |

## A minimal representation

Keep the existing immutable `Geometry` as a uniform-grid input and fast path. A future evolving simulation could own the following additional state per piece.

1. **Material cells** hold constituent masses in kg, thermal energy in J, material definition, reference volume, orientation and irreversible local state. A stable identity connects a parcel across times. Split children inherit their parent's history.
2. **Current geometry** provides ordered face positions in m, cell volumes in m³, interface areas in m², centre-to-face distances in m and any lateral constraints. Preserve reference coordinates as well. Report whether a probe follows material or samples a fixed physical position.
3. **Surface patches** carry an owning face, area, orientation and either a reservoir, a paired material face or an insulated condition. Keep exposure and contact history distinct from underlying cell composition. Partition a face into disjoint patches. Partial pan contact must leave only the remaining area available for air exchange.
4. **An operation** changes geometry or connectivity at a specified simulation time. Validate on a candidate copy and commit the entire set of affected pieces atomically. Distinguish prescribed dimensions, a measured dimension history used as input, and a model prediction in observations. Store parameter provenance outside the numerical loop.

For a slab of common area `A`, use `Vᵢ = A Δxᵢ`. For a cylinder of height `H`, use `Vᵢ = π H (r₂² − r₁²)` and `A(r) = 2πrH`. For a sphere use `Vᵢ = 4π(r₂³ − r₁³)/3` and `A(r) = 4πr²`. Keep the radial origin fixed. If target cell volumes are prescribed, invert cumulative volume to recover the ordered faces. A single volume ratio does not determine all dimensions. State which directions are constrained or supply directional stretches. For principal stretches `λ₁, λ₂, λ₃`, the volume ratio is their product and area normal to direction 1 scales by `λ₂ λ₃`.

After every accepted shape change recompute bulk density `mᵢ/Vᵢ`, void fraction, conductivity, effective diffusivities, all face distances and boundary areas. Check the condensed volume against available volume **before** clipping porosity. Compression beyond available void space requires an explicit escape path and conserved outflow, a compressibility model or rejection. Thermal capacity in J/K follows retained composition. Reducing volume alone cannot remove heat capacity.

## Processing, segmentation and contact

* **Shaping and rolling.** Start with externally specified, monotone slab deformations. Constant-volume rolling sets the new footprint from total volume divided by target thickness. Keep cell inventories and scale depths consistently. For a constrained footprint, account for the change in pore volume and any measured expelled matter. A turn exchanges exposures. A fold creates a reversing sequence of material layers with an interface. Winding a sheet around a core needs annular shells, an inner boundary and a seam approximation. A solid cylinder with an insulated axis cannot represent an exposed hollow centre.
* **Cutting and portioning.** Split a crossed cell by its actual intercepted volume. Preserve both original exterior faces on the appropriate children. Assign fresh boundary patches to the cut planes, including the local temperature and composition of the former interior. Connect or expose these patches explicitly. For a cut in the footprint, partition each column's area and contents. Require perimeter information to calculate newly exposed side area. Separately book discarded trimming, juice and their enthalpies.
* **Layering and recombination.** Keep layers distinct by default. Intersect their footprints, pair the overlap once and assign conditions to uncovered regions. A true mixing operation can explicitly discard gradients after a conservative merge. Rejoining slices in order should restore the original connectivity in the zero-resistance limit. Never duplicate inherited loss counters.
* **Shrinkage, expansion and collapse.** Begin with prescribed measured shapes. Later test material laws for free strain as a function of moisture, temperature, protein state, gas retention and loading history. Store directional strain, relaxation and irreversible pore damage only when constrained by data. Apply supports and compatibility at bonded interfaces. Differential shrinkage may cause curling, loss of contact or delamination. A single flat column cannot infer these events.

For a plane contact patch between two foods, a first thermal approximation is

```text
G = A_contact / (d_left / k_left + R_contact + d_right / k_right)
Q_left_to_right = Δt G (T_left − T_right)
```

Here `G` is W/K, `d` is the centre-to-interface distance, `k` is W/(m·K) and `R_contact` is area-specific resistance in m²·K/W. Apply one transfer with opposite signs. The equal-spacing, zero-resistance case recovers the existing harmonic conductance. Liquid and vapour require their own open paths, resistances and driving potentials. Two materials at equal water activity and temperature can have different wet fractions. A thermal contact does not automatically pass liquid. Transport upstream enthalpy with each moving phase. Reserve external flux ledgers for exchange with the environment.

## Conservative motion and remeshing

Prefer faces moving with the solid matrix. Without relative transport or reactions, each material cell keeps every constituent mass as it changes volume. A purely numerical change of resolution is a different operation. Perform it on the already deformed domain with no elapsed time or mechanical work.

For old cell `i` and new cell `j`, a first-order conservative remap of any extensive quantity `Q` is

```text
w_ji = volume(old_i ∩ new_j) / volume(old_i)
Q'_j = Σ_i w_ji Q_i
```

Use true shell overlap volumes for radial cells. Require nonnegative weights and unit column sums across all children, including recorded waste. An ordered two-pointer sweep costs O(old cells + new cells) in one dimension. This piecewise-constant approximation follows the integral idea in [Dukowicz and Kodis](https://doi.org/10.1137/0908037). Repeated remapping smears sharp gradients. Keep persistent layer boundaries and remesh only when needed.

* Transfer each `Component` pool, extensive traits and thermal energy. With the current unfrozen sensible-energy convention, `Eᵢ = Cᵢ Tᵢ` relative to 0 °C. Recover temperature from remapped energy and capacity. Re-evaluate associated and mobile water from remapped total water and local state. Never add the diagnostic mobile, excess or associated quantities to the water pool.
* Transfer transformed quantities such as gelatinised starch mass, then divide by the remapped substrate mass. Avoid averaging peak temperatures across a hot and a cold layer. A single average peak would change the nonlinear water-holding law. Retain separate histories or reject that merge. `Batch.scale` illustrates extensive splitting. `Batch.combine` invokes bulk thermal equilibrium and is unsuitable as a general porous remapper.
* Keep cumulative external flows once at system level. Give independent child runs explicit opening inventories at the cut and preserve lineage to the parent balance. Synchronise time before rejoining. Internal transfers must cancel across pieces. A cut, roll or remesh may never appear as evaporation.
* If a mesh moves independently of the matrix, include material motion relative to each face in the flux. Enforce the discrete geometric conservation law by equating cell volume change to signed swept face volumes, including lateral movement when area changes. Verify constant fields on a moving mesh in a stationary uniform medium, following the principle in [Farhat, Geuzaine and Grandmont](https://www.sciencedirect.com/science/article/pii/S0021999101969323). Actual material compression at constant mass changes density.

### Work and numerical coupling

A prescribed shape update can initially neglect mechanical heating and strain storage if reported as a kinematic approximation. Conserve the existing thermal inventory through that idealised event. For a mechanics extension, choose and document one energy convention. With internal energy storage, an external pressure does work `−∫ p_ext dV` on the sample. Compression gives positive work. General rolling needs force integrated through displacement, including shear. Avoid adding pressure work again if already included in applied traction work. Include elastic storage, fracture energy, dissipation and energy removed with tools or discarded matter where modelled. Count flow work in the appropriate stream enthalpies only once. The current `conversionJ` diagnostic covers composition changes and cannot stand in for mechanical power.

Split the step at imposed operations or contact changes. For smooth motion, predict geometry, refresh coefficients, solve the coupled balances with shared face areas over the step and correct geometry until changes converge. Reuse the original step state for corrections to avoid repeating reactions or losses. Reject inverted cells, unresolved contact changes and failed balance checks. Retry at a shorter step or return an actionable error without changing the source. Treat jumps in shape as discrete events.

## Cost and verification roadmap

| Development stage | Scope and proposed checks |
|---|---|
| 1. Fixed-grid adapter | Match 0.4 results for zero motion, including radial geometry, boundary changes, water partition and restart. Retain linear storage and the existing one-dimensional solve. |
| 2. Prescribed deformation and cuts | Verify the slab examples above, exact shell volumes, uniform compression, cut through a cell, reassembly, zero-work remap, unequal heat capacities and labelled waste. Compare every constituent and energy across each event to floating-point summation tolerances. Reject impossible volumes and conflicting patch ownership atomically. |
| 3. Multiple columns and contacts | Use a small set of area-weighted columns for thick centres, thin edges, skin or local pan contact. Independent columns neglect lateral transport. Couple neighbouring segments only over actual overlap when lateral exchange matters. Test two finite bodies against analytical contact resistance, closed-system cancellation and an impermeable barrier. Check uniform columns recover one slab and vary column count independently of depth resolution. |
| 4. Continuous material response | Start with measured geometry histories, then fit constitutive laws separately. Check mesh and time convergence, a prescribed moving-boundary solution, reversible deformation, irreversible collapse and work accounting. Benchmark one column, multiple columns and radial grids at matched error. Use axisymmetric or full spatial mechanics only where symmetry and independent-column assumptions fail. |

**A proposed analytical test for stage 4.** Prescribe a slab that stretches uniformly through its thickness, `L(t) = L₀(1 + at) > 0`, at constant area. Use insulated material faces, constant specific heat, constant thermal diffusivity `α`, no reactions or water transport and the zero-work approximation. For this test alone, adjust conductivity with density to maintain `k = α ρ cₚ`. In the material coordinate `ξ = x/L(t)` the heat equation is `∂T/∂t|ξ = (α/L²) ∂²T/∂ξ²`. Starting with one cosine mode gives

```text
T(ξ,t) = T₀ + B cos(π ξ) exp[−π² α t / (L₀² (1 + at))]
```

This follows by integrating `1/L(t)²` in time. Compare cell averages of the cosine at a common physical time, refine space and time independently and check invariant total thermal energy. The case `a = 0` recovers the fixed slab. This is a mathematical check of moving distances and capacities, independent of whether a proposed food strain law predicts the right dimensions.

Moving geometry needs a new checkpoint contract with reference and current positions, material identities, interface links, mechanical memory and work ledgers. Preserve fixed-grid readers. Include old-format fixtures, deterministic restart through a cut or turn, and bounds on piece count, patch count and memory. Reports must handle changing grids and identify material-following traces separately from probes at fixed positions. The current report correctly expects a static grid.

For experiments, record time-resolved dimensions in multiple directions, mass, separated drip and vapour where measurable, contact footprint and temperature at known positions. Compare fixed geometry, measured geometry and predicted geometry under the same boundary assumptions. Measured shape supplied as input tests transport conditional on shape. Reserve separate specimens or preparations for predicting shape itself. Freeze constitutive laws, priors, evaluation times and error metrics before viewing those outcomes. Report dimensional, mass and temperature errors separately from numerical conservation residuals.
