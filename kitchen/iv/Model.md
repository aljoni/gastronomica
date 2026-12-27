# A moving column with gas exchange and discrete separation

## Question and scope

Can a material with initially distributed gas develop a distinct opening, lose contact and shrink using its own water and stored energy? We need to distinguish pore volume from a gap and irreversible damage from current aperture. The [evidence review](Evidence.md) explains which observations could discriminate the mechanisms. The [experiments](README.md) show why a successful calculation still leaves the physical question open.

We retain the [Phase III solver](../iii/Model.md) as the control. The original constructor keeps the old vent and contact rules. To enable Phase IV, supply a [Cavities.Law](../../engine/core/src/main/java/org/gastronomica/Cavities.java) as the last argument to [CellularSlab](../../engine/core/src/main/java/org/gastronomica/CellularSlab.java). Both old parallel vent coefficients must be zero. The new API has no ingredient or appliance names. `read()` gives layer states and budgets, `geometry()` gives corresponding sections, and `history()` gives interface energy, damaged-zone counts and cumulative absolute intercell gas traffic. [Kitchen admission and restart](Checkpoint.md) use the same solver. The protocol, graph comparison and inspector are separate clients.

One spatial coordinate keeps labelled dry matter in order. Within a constant footprint A, height is volume divided by A. Each cell has fixed dry mass and reference condensed volume R, time-varying condensed volume C, void ratio x = Vgas/R, gas fraction φ = Rx/(C+Rx), thickness h = (C+Rx)/A and absolute temperature T. The additive constituent-density convention and initial humidification are unchanged. Measured apparent volume alone does not identify the initial gas inventory. The provisional 0.035 fraction sets x = 0.035/0.965 at admission. No gas is seeded later.

A horizontal separation through the footprint is the simplest additional topology that carries a heat resistance and can open without adding volume. It assumes simultaneous separation across the entire plane. It cannot determine lateral shape, wall climbing, individual bubbles, gravity-driven buckling, connected paths in three dimensions, cavity merger, crack fronts or a radial crust. A spatially resolved free boundary would require independent evidence on those features.

## One step, in SI units

**1. Thermal and liquid predictor.** Freeze geometry, diffusivities, sorption parameters, linearised surface exchange and the stiffness used in the step. Retain the implicit dry-basis moisture solve, sensible enthalpy advection, series thermal conductances and finite metal node of Phase III. A full-width gap of aperture g in a cell contributes to areal thermal resistance as

~~~text
h/k_eff = (h − g)/k_dispersed + g/k_gas
k_gas = 0.026 W/(m K)
~~~

Use the dispersed conductivity with the resolved gap removed. The gas constant here is a fixed conduction approximation. There is no buoyant circulation or internal radiation. Liquid resistance becomes infinite in the cell containing a failed plane, blocking both neighbouring liquid links. This coarse barrier removes access to the near face too. In the `instant_rewet` alternative it lasts only while g > 0. There is one temperature and one liquid inventory per cell. Moisture migration uses a temperature capped at 100 °C and condensed conductivity uses property arguments capped at 150 °C. The higher-diffusion trial exceeds those material-property ranges, so its high temperatures supply a numerical warning.

Side area uses the overlap between the moving material interval and the cup below the rim, less the gap in that interval, times perimeter. Detachment turns that zone's side conductance off. Geometric contact can still change in attached zones. Insulate a detached side below the rim, expose the solid side above the rim, and retain the top area and permanent basal contact. A wall fracture neither removes nor relocates any matter. Ignore adhesion to the base, residual heat transfer across the detached side, sliding and gravity. The column has no independent radial force balance. The chamber imposes conditions and does not receive load feedback.

**2. Connected pore gas.** [PoreFlow](../../engine/core/src/main/java/org/gastronomica/PoreFlow.java) uses the previous T, x and volume to exchange gas before local equilibration. The bottom is impermeable. At the top take ambient P₀ = 101325 Pa and the imposed vapour partial pressure, with one half-cell resistance. Define q = Rₐ mₐ + Rᵥ mᵥ = PVgas/T in J/K, with Rₐ = 287.05 and Rᵥ = 461.5 J/(kg K). For each face use arithmetic old mean pressure and absolute temperature. The sum includes the adjoining half cells.

~~~text
B = Δt A mean(P)/mean(T)
F = [B k₀ / (μ Σ(h/2φ²))] (P*left − P*right)
q* = (Vgas/T) P* = q + Σ incoming F
y = Rₐ mₐ / q
Fₐ = F y*upwind + [B D₀ / Σ(h/2φ^1.5)] (y*left − y*right)
q* y* = q y + Σ incoming Fₐ
Fᵥ = F − Fₐ
~~~

Evaluate each sum over half-thickness divided by the indicated power of φ. The stars denote two successive tridiagonal implicit solves, total pressure then dry-air mole fraction. Counterdiffusion conserves total moles while species masses differ. Divide signed species transfers by their respective gas constants and carry upstream enthalpy at the old temperature separately for each species. Post-solve inventories come directly from q* and y*. Compare each to the signed flux budget within 10⁻¹³ kg. Traffic counts absolute transfers across internal faces, including repeat crossings. It is neither a net gain nor a boundary loss.

Take μ = 2 × 10⁻⁵ Pa s as an order-of-magnitude constant. Reference k₀ = 10⁻¹⁶ m² and D₀ = 10⁻⁸ m²/s multiply provisional porosity factors. Fixed-count capillaries with open area proportional to φ motivate a φ² conductance. The φ^1.5 diffusion reduction is a tortuosity hypothesis. Both include the resolved slit in the local φ. This can overstate transport through the intact part. There is no imposed percolation threshold. `fixed_channels` removes both factors. [Published dry-layer measurements](Evidence.md) cannot identify wet batter permeability.

**3. Local phase change and mechanics.** [PoreBalance](../../engine/core/src/main/java/org/gastronomica/PoreBalance.java) now receives redistributed gas masses and the heat target corrected by the signed gas enthalpy transfer. It solves for pressure, saturation subject to local activity, liquid and vapour inventories, displacement and temperature as in Phase III. The exterior film acts on exposed material. Detached bands additionally relieve excess pressure or admit ambient gas under suction. Each species transfers outward mass Δt f (P − P₀) Vgas y_up/(R_species T), with the corresponding upstream mole fraction and the local gas temperature in the conductance. Inflow enthalpy uses ambient temperature. Nominal f = 50/s. The alternative `plane_only` restricts this route to the intersection of detached bands and failed cells. The route persists even after reclosure. `edge_sealed` disables it. Top gas, surface film and edge paths are parallel approximations with possible physical overlap.

Let S be the nondecreasing support proxy from [thermal setting](../iii/Model.md), updated after the phase solve using new moisture and temperature. New set junctions enter stress free. With θ in °C, intact reference properties and the pre-damage update are

~~~text
K = 20 + 15000 S                                 Pa
η = 5 exp(−0.016 (clamp(θ,10,50) − 20)) + 1500 S   Pa s
σ' = σ + K Δx
P − P₀ = σ' + η Δx/Δt
ΔE = R (σ + σ') Δx / 2
~~~

The setting increment is varied independently. These coefficients transfer weak-gel scales into a large-strain scalar model without a multiaxial constitutive measurement. K and η are positive. Drying, starch transformation, protein aggregation and retained gas affect future steps. There is no independent crack test on a measured crust or calibrated plastic flow.

**4. Competing irreversible events.** Use Bz equal bands in the initial material coordinate, each spanning m = N/Bz whole cells. Require divisibility. Four bands fix the number of available sites in the grid comparison. Two and eight bands test this assumption. For each cell with positive spring stress, positive support and pressure above ambient, compute the candidate releasable energy

~~~text
U_i = min(E_i, R_i σ_i²/(2 K_i))
U = Σ U_i within a band
cost_split = A Γ
cost_wall = currently wetted area of band × W
~~~

A closed but previously fractured plane is already paid for. Exclude previous events of the same kind and zero-area wall contact. Admit at most one event per band per step when U covers the cheaper available cost. Break ties in favour of internal separation. Locate that plane in the cell of largest U_i/R_i, first index on a tie. Γ = 0.25 and W = 0.05 J/m² are sensitivity inputs, each the total work per unit original interface. The criterion uses scalar dilation energy as a proxy for separation work. It omits peak traction, detailed stress redistribution and the change of potential energy in a resolved crack field. It is a competition hypothesis, not a measured fracture law.

With β = cost/U, debit β U_i from each eligible spring, multiply its stress by √(1−β), and store the cost once as interface energy. At the selected internal plane divide the setting contributions to K and η by m, retaining native terms. Multiply the remaining site stress by √(K_new/K_old) to conserve its recoverable quadratic energy. This puts the set contribution to compliance on the initial band scale. Native terms, permeability, heat, setting and the liquid barrier retain cell-scale dependence. The stress and interface updates occur at fixed gas volume. The recorded pressure is the local phase solve before this instantaneous unloading. Stress relaxation affects subsequent steps.

On cleavage store the current x as x₀. At that cell only, place a centred slit of aperture g = max(0, x−x₀)R/A. Additional gas volume opens it and contraction can shut it. This partitions existing gas between the original pores and one gap, without prescribing a cavity volume or maintaining a second gas reservoir. The two faces share the cell state. Reopening consumes no new fracture work. No operation changes the reference dry mass, pays a surface twice or supplies extra gas. Band damage and a currently open gap are separate observables.

## Energy accounting and limitations of the tests

Storage adds finite metal sensible heat, condensed enthalpy, gas internal energy (species enthalpy minus PV), spring energy and paid interface work. Imported and exported species carry their upstream enthalpy. The atmosphere receives P₀ times gas displacement. Condensed material uses the ambient-pressure enthalpy convention. Thus

~~~text
mass error = initial + imported − exported − stored
energy error = initial + net heat + imported enthalpy − exported enthalpy
               − atmospheric work − storage
~~~

The viscous term R η Δx²/Δt remains internal. The end-pressure quadrature defect R K Δx²/2 is reported separately. Neither is another boundary flux. The ledger excludes kinetic energy, surface tension of the original bubbles, elevation, transformation enthalpies and chemistry of a dry crust. Geometry, contact and exchange coefficients lag one step. Pressure redistribution, evaporation, stiffness changes and fracture are split. Consequently closure of the first law does not ensure convergence of event timing or stress.

[Manufactured cases](../../engine/core/src/test/java/org/gastronomica/CavityMechanicsTest.java) exercise a sealed base with an open half-cell, the square dependence on gas area, a two-cell counterdiffusion inverse, a uniform equilibrium and a continuous rigid-column diffusion mode. For the latter the exact dry fraction is 0.98 − 0.2 cos(πz/(2L)) exp(−Dπ²t/(4L²)), L = 10 mm and D = 10⁻⁵ m²/s. The run lasts one second. Halving the mesh width and quartering Δt should reduce error approximately fourfold. Other tests check event eligibility, competition, energy remapping and closure without healing. [Independent reconstruction](audit.py) and [grid checks](refinement.py) exercise coupled runs. A negative tiny steam mass in an early flux-subtraction implementation prompted the use of positive implicit inventories checked against the fluxes. Fast-channel guard failures and reclosure instability remain in the published study.

No quantities establish safety, suitability for consumption or sensory quality. Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
