# Pressure paths and opposing faces

## Scope and choice

Phase V could assign separate gas pressures across apparently coincident openings. Three idealisations are useful. Impermeable separator films bound the case without extra paths. A single well-mixed reservoir presupposes instantaneous equilibration, a common thermodynamic prescription and a rule for partitioning species on reclosure. Here we test a finite-conductance network instead, keeping each material cell, its species, temperature and internal energy. This permits a pressure discontinuity across a narrow route and supports conservative splitting. It cannot identify the actual film state or predict topological tearing. See [evidence](Evidence.md) and [the shear and weight test](Support.md).

[AnnularBody](../../engine/core/src/main/java/org/gastronomica/AnnularBody.java) retains its original constructor and GRA1 continuation. The additional constructor accepts [CavitySystem.Law](../../engine/core/src/main/java/org/gastronomica/CavitySystem.java) for two or more rings. No named ingredient enters either law. Four rings and sixteen axial cells are a study choice. The [previous equations](../v/Model.md) for the fixed circular bore, moving radial interfaces, finite metal, ledges, through-matrix exchange and [irreversible fracture](../iv/Model.md) still apply except for the following extensions. The fixed base and constant total footprint do not permit whole-specimen lift. The kitchen supplies an imposed environment.

## Geometric hypotheses

Each band can activate one slit at a selected material cell using the previous tensile release and interface-energy test. Matrix material occupies equal axial portions below and above the slit. Dry air and water vapour share a uniform host-cell pressure across dispersed pores and the opening. Gap volume is a subset of the cell's gas volume. A graph node exists only for a positive gap. For adjacent rings with open vertical intervals [l,u] and [L,U], compute

~~~text
d = min(u,U) − max(l,L)
b = max(0, min(bmax, d − s))
~~~

The selected hypothesis postulates that only a **positive hydraulic throat** b communicates. The seal allowance s stands for obstruction, residual liquid or a finite unresolved barrier. Geometric overlap does not establish rupture. Zero bmax blocks this additional mode even with overlapping slits. Smaller openings reclose transport and have zero contact-free flux on this route. No measured film thickness, capillary meniscus motion or liquid drainage law is implied. The original wetted matrix and permeation paths remain active. Possible parallel conductance is uncertain.

Optional exterior routes use the exposed interval above the neighbouring top or the outer rim and the same allowance. No path crosses the axis. Exterior labels −1 and −2 refer to inward and outward exposure. A finite exterior flux can reverse. The existing damaged-wall relief persists independently. A connected component joins open sites reachable through internal routes only. Merging or splitting recomputes the graph without moving any material. Component names are minimum linear indices, never material IDs. A graph join models communication, not disappearance of the physical separating membrane.

## Flow and work

For widths much greater than aperture, ideal laminar flow through a rigid slit gives Q = w b³ Δp/(12 μ L) at small relative pressure drop. See [parallel plate tests](https://doi.org/10.1029/WR016i006p01016) for a hydraulic idealisation in a different material and [microchannel gas flow](https://www.mdpi.com/2076-3417/11/8/3602) for rarefaction and geometry limitations. Use shared circumference w and radial midpoint distance L, half the donor ring width for an exterior route. Approximate the radial path locally as planar. The ring width is not a measured neck length. Assume μ = 0.000020 Pa s as in the inherited pore law. Total absolute pressure p is in Pa, T in kelvin. Set q = Rₐmₐ + Rᵥmᵥ (J/K), C = Vgas/T, so p = q/C. Freeze the endpoint averages for a pair sweep.

~~~text
H = w b³ mean(p) / (12 μ L mean(T))
B = 1/Cleft + 1/Cright
δq = (pleft − pright) [1 − exp(−B H Δt)] / B
~~~

This integrates the frozen isothermal two-capacity pressure difference with positive storage. For ambient set 1/Cright = 0, p = 101325 Pa with specified vapour pressure. Split δq by upwind partial pressure fraction and divide each part by its gas constant. Remove dry-air and steam enthalpy at donor temperature and credit the neighbour or external ledger. [RingExchange](../../engine/core/src/main/java/org/gastronomica/RingExchange.java) recomputes temperature from internal energy and pressure from updated inventories at fixed volume. The transfer already includes flow work. No additional port heat source is added. Viscous conversion and mixing are implicit in the energy closure. No resolved jet, kinetic energy storage or separate entropy production is inferred.

The frozen law is approximate for a hot, deforming, compressible mixture. For example a 30 µm slit, 4 mm path and 50 kPa drop imply a nominal mean velocity of 46.9 m/s from that small-drop law. This hypothetical extrapolation signals a need for loss and compressibility checks. Atmospheric slip, liquid obstruction, tortuosity, asymmetric partial circumferences and changing viscosity are unresolved. Full circumference, 10 µm aperture cap and 100 µm seal are sensitivity inputs, without a fitted hot-batter flow coefficient. The characteristic example in [the evidence plan](Evidence.md) relaxes faster than a time step at the widest cap. Exact pair integration cannot resolve the intervening geometry or simultaneous network dynamics.

## Normal mechanics

Use reference condensed cell volume R (m³), instantaneous annulus area A and total gas ratio x = Vgas/R. After rupture, the new formulation has two positive-volume modes in series. Dispersed volume is Rz with z > 0. The free opening is Ry with y ≥ 0 and x = z+y. Its bounding coordinates are the cell midpoint ± Ry/(2A). The historical onset field stores z for these sites in GRA2. At breakage y = 0. A closed damaged site keeps its memory. The inherited mode instead keeps the phase V onset rule and aperture-rate penalty. Its damping input is inactive in the new paired solve.

Let K and η be the damaged matrix tangent and viscosity at the prior thermal support fraction S and temperature T in °C. With band span N cells, the nominal site uses K = 20 + 15000 S/N Pa and η = 5 exp[−0.016(clamp(T,10,50)−20)] + 1500 S/N Pa s. Setting follows inherited local protein and starch history. The plateau is deliberate and provisional. Face quantities are multiplied by the study's normal scale c. These are incremental spring stresses, retaining history as moduli grow. Viscosity is resistance to change of volume ratio. No measured extensional law or independent fracture traction has been identified.

~~~text
B = K + η/Δt                     k = c K            D = c η/Δt
p − p₀ = σm,old + B (Δx − Δy)
p − p₀ = σf,old + (k+D) Δy + W + E + L y − λ
y ≥ 0,  λ ≥ 0,  y λ = 0
y = max(0, yold + (σm,old + B Δx − σf,old − W − E − L yold)/(B+k+D+L))
~~~

W = g M₀/A₀ × (m−j−½)/m is an assigned pressure from the **initial** total mass and bore area, with m equal-mass cells per column and j counted from the bottom. It acts on added gap volume only. It omits the evolving vertical gravitational potential of the remaining matrix. For a contacting solution the reaction λ equals the positive excess resisting pressure over gas gauge pressure at zero clearance. The local Newton tangent in Δx is B for contact and B(k+D+L)/(B+k+D+L) otherwise. Pore mass, phase and energy roots use this pressure. The method has no inertia or genuine oscillatory normal mode.

For neighbouring homologous bands with reference volumes Vᵢ = RᵢN and strains εᵢ = yᵢ/N, the assigned energy is J(εᵢ−εⱼ)²/2, J = 2 Klat/(1/Vᵢ+1/Vⱼ). An unbroken neighbour has zero gap strain. Differentiating with respect to gap volume gives E = −Σ J εⱼ,old/Vᵢ and L = Σ J/(Vᵢ N). Klat = 500 Pa is provisional. Neighbour strain stays frozen through the local solves. This is elastic coupling between openings rather than shear traction on a resolved ligament. No independent tensile strength, fatigue or bending model exists. The surviving springs can sustain mathematically finite openings even where a literal cut would require an absent attachment.

## Accounting and operator order

1. Fork the input. Exchange through current ports over Δt/2, with forward and reverse half sweeps. Then apply inherited radial exchange.
2. Solve axial heat, water, gas and local mechanics, with frozen face coefficients. Pay atmospheric work p₀ R Δx, trapezoidal increments in matrix and face elastic storage using Δz and Δy, dead potential W R Δy and local coupling work. Pay fracture and detachment costs under inherited release rules. Local pressure is not reimposed after transport.
3. Reconcile the sum of frozen neighbour work with the actual change in joint energy. Pay its difference and the change in radial distortion from sensible heat using cell heat capacities. Redistribute area under the bore constraint and equilibrate the common finite metal. Rebuild geometry, exchange through the resulting paths over Δt/2 and record endpoint fields.
4. Commit only on success. Internal mass and enthalpy transfers cancel in the system. Net external heat + incoming enthalpy − outgoing enthalpy − atmospheric work equals the change in total stores within numerical error. Stores include sensible, gas internal, matrix and face elastic, coupling, assigned dead potential, surface cost, metal and radial energy. Face storage already includes coupling. Viscous losses and discrete work defects are thermalised implicitly. Subtracting them again would remove energy twice.

The [step audit](Restart.md#pressure-at-the-mechanical-solve-and-at-the-recorded-endpoint) separates spring quadrature, closure and neighbour terms. The largest final versus mechanical pressure difference reaches 2.212 kPa in the nominal run and 5.961 kPa in the wide case. A good energy balance leaves this split error intact. Mechanical multipliers belong to the solve before the last exchange. The recorded pressure belongs to the completed step.

## Independent limits

[Bench](Bench.java) imposes fixed 350 K, 1 and 1 or 3 mL volumes, 150 and 100 kPa, 25 mm width, 10 µm aperture and 8 mm path. With constant capacities and temperatures, δ = p₁−p₂, conserved equilibrium p* = Σ Cp / Σ C, β = (C₂−C₁)/(2 Σ C), k = w b³ B/(12 μ L T), solve δ′ = −k δ(p*+βδ). The exact difference is δ₀e/(1+βδ₀(1−e)/p*) for e = exp(−kp*t). At 0.3 s equal capacities agree within 3 × 10⁻¹⁰ Pa. For unequal capacities, the frozen-mean error falls from 447.36 to about 0.386 Pa with 1 to 1,024 steps. This tests the flow kernel only.

A second manufactured problem holds x increment at 0.1, y(0) = 0, matrix and face moduli 2000 and 1000 Pa, viscosities 20 and 40 Pa s, and load 20 Pa. The exact y at 0.02 s is 0.06(1−exp(−1)). The implicit approximation converges with a final absolute error 1.08 × 10⁻⁵. [The plate controls](Support.md#controls-and-decision) test free and supported equilibria independently. These checks isolate operators. They cannot validate the full batter trajectory.
