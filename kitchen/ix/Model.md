# One moving chamber with a finite water inventory

[Results and commands](README.md) · [Core](../../engine/core/src/main/java/org/gastronomica/WetChamber.java) · [Tests](../../engine/core/src/test/java/org/gastronomica/WetChamberTest.java) · [Inputs](ChamberStudy.java)

## What is being isolated?

The retained [Phase VIII model](../viii/Model.md) uses fixed gas species during each insulated mechanical stroke. Its separate [equilibrium calculation](../viii/phase_probe.py) leaves motion unchanged. Here phase change, heat exchange, flow and movement affect one another over consecutive steps. The gas, condensate and thermal wall have finite inventories. The two walls can move independently along one axis. A nominally stronger or weaker connection can alter an escape route. These mechanisms can be exercised with arbitrary compatible chambers.

This calculation removes adjacent chambers and replaces neighbouring pieces with two explicitly defined ties **between the opposing pieces**. No material connects either face to a fixed point in a moving trial. The floor resists penetration. It cannot pull the base down. The frame is inertial. All quantities below are SI. Temperatures are in K internally, °C in the output. A prime means the end of a time step of length Δt.

## Inventory and energy

Let a, v and l denote dry air, water vapour and liquid condensate in kg. They share the fluid temperature T. The finite wall is at Tw. Zero liquid inventory still permits condensation on assumed available sites. Re-evaporation uses only the tracked condensate. The solids provide sensible heat through the wall. Water in the adjacent solids cannot enter this chamber. Neither air nor condensate is created by thermal expansion.

    c = T − 273.15
    ha = 1006 c                             hv = 2674400 + 1735 (c − 100)
    Ra = 287.05                             Rv = 461.5
    U = a (ha − Ra T) + v (hv − Rv T) + l 4180 c
    p = (a Ra + v Rv) T / V                pa = 101325 Pa
    Sw = 2 S                               V = Vdead + A g
    Cw (Tw′ − Tw) = P Δt − Q               Q = h Sw Δt (Tw′ − T′)
    U′ − U = Q + Hin − p′ (V′ − V)

Here g is the positive gap, S the projected area of the parent annulus and A its hypothesised loaded portion. For an A change between trials, adjust Vdead so the initial V stays identical. Positive P heats the wall from an external source. Positive Q heats the fluid. Hin is net enthalpy crossing the control surface. Wall capacity Cw is the split cell’s initial heat capacity. Both faces draw from that single amount. Gap change alters volume and load work, while heat exchange uses the initial Sw throughout. The [source convention](../viii/Model.md#gas-state-and-timing) puts latent energy into the species enthalpies. Adding another latent source would count it twice.

The saturation reference is the [IAPWS supplementary correlation](https://iapws.org/technical-guidance/release/Supp-sat) for pure water. Combining it with constant heat capacities and ideal-gas vapour is approximate. At 373.15 K a centred difference of ln psat over ±0.001 K gives Rv T² d ln psat/dT ≈ 2.293 MJ/kg under the ideal Clausius–Clapeyron approximation. The chosen hv − 4180 c is 2.2564 MJ/kg, about 1.6% lower. The difference includes the ideal-gas approximation. Discrete balance cannot establish thermodynamic accuracy.

## Phase exchange at finite rate

The effective film law uses vapour density relative to saturation. [Falling-film modelling in a convection chamber](https://doi.org/10.1088/1361-6501/ae2986) illustrates this driving variable. [Persad and Ward](https://doi.org/10.1021/acs.chemrev.5b00511) discuss why interfacial transfer coefficients and temperature assumptions merit independent scrutiny. No rate for batter follows from either study. Here k in m/s includes the unknown ratio of active area to Sw. It cannot identify a molecular accommodation coefficient. A single temperature ignores interfacial thermal resistance, transient droplets and nucleation delay. The calculation omits dissolved solutes, curvature, surface energy, steam diffusion through food and finite liquid volume.

Define q as outgoing gas divided by the remaining gas mass and i as dry-air inflow. For one signed flow direction at a time, incoming air excludes water and outgoing gas carries the endpoint mass fractions. The prescribed phase source is positive toward vapour.

    a′ = (a + i)/(1 + q)
    vs = V′ psat(T′)/(Rv T′)                λ = k Sw Δt / V′
    (1 + q) v′ − v = λ (vs − v′)            if liquid remains
    v′ = min[(v + l)/(1 + q), (v + λ vs)/(1 + q + λ)]
    l′ = v + l − (1 + q) v′
    Hin = i ha(Te) − q [a′ ha(T′) + v′ hv(T′)]

The first bound is exhaustion of the finite water supply. The frozen arm takes λ = 0. The equilibrium arm replaces the second candidate by vs and solves the **same** energy and motion equations for the resulting temperature and pressure. It allows unsaturated gas on dry-out. Condensation can raise total pressure when the energy released heats the gas enough. The finite law can retain supersaturation.

For a displacement scale, taking condensate density as 1,000 kg/m³ gives max l/(1000 V) of 1.39 × 10⁻⁵ in the nominal moving trace and 4.85 × 10⁻⁴ in the cooling cycle. A 10⁻⁵ volume correction corresponds to roughly 1 Pa at atmospheric pressure. Even this omission matters for some final gauge pressures.

## Leakage

The gas passes through two possible paths in parallel. The film exchange area Sw, the pressure derivative A, the open slit area Ao and the porous cross-section Sp are independent inputs or state functions. Let pu and pd be the larger and smaller of p′ and pa. Let r = pd / pu. For an ideal converging nozzle with adiabatic index γ and gas constant R, the upstream volumetric rate is

    y = max[2/(γ+1), r^((γ−1)/γ)]
    Qn = Cd Ao y^(1/(γ−1)) sqrt[2 R Tu γ (1−y)/(γ−1)]
    Ao = Afixed + ½ Nbroken w max(0, g′ − g0)

The bound is the sonic limit in the [NASA isentropic relations](https://www.grc.nasa.gov/WWW/K-12/airplane/isentrop.html) and [compressible mass-flow equation](https://www1.grc.nasa.gov/beginners-guide-to-aeronautics/mass-flow-rate-equations/). On outflow use the **previous** gas temperature and gas mass fractions to compute Tu, R and γ = 1 + R/cv for the speed factor only. Pressures, opening and upstream density are evaluated at the new endpoint. On intake use dry air at Te. This semi-implicit approximation requires refinement. Treating a short wet crack as an ideal nozzle with Cd = 0.7 is a sensitivity assumption. Condensation in the jet and flow residence time are omitted.

The optional porous branch follows isothermal compressible [Darcy flow](https://tsapps.nist.gov/publication/get_pdf.cfm?pub_id=918509). Integrate the steady equation for a uniform upstream gas along length L to obtain volumetric flow at the upstream density.

    Qp = Sp κ (pu² − pd²) / (2 μ L pu)
    q = Δt (Qn + Qp) / V′                  discharge only
    i = Δt (Qn + Qp) pa / (Ra Te)           intake only

Here μ = 2 × 10⁻⁵ Pa s and L = 1 mm are illustrative. The permeating area is S. The nominal κ = 0. The 10⁻¹⁵ m² test is of the order of the [flatbread measurements](https://doi.org/10.1016/j.foodres.2025.116055) made in a different material. The 10⁻¹² m² challenge extrapolates beyond those data. No independent support is available for either value in this preparation. The high-conductance test may violate negligible pore inertia. The two paths use well-mixed enthalpy and no independent jet energy storage.

## Mechanics, damage and the discrete balance

Each tie j has a hypothetical section Bj, length Lj, stiffness Kj = E Bj/Lj in N/m and tensile capacity σ Bj in N. The total K includes ties intact at the start of the step. It can carry tension or compression. The rest opening is g0. The transmitted force acts down on the upper piece for positive extension. The assumed extension is uniform across the tie. Loss of one opens half the effective width in the next step. Slit closure can block the exit without healing the tie. Nbroken refers to the previous endpoint so pressure and flow discontinuities can differ by one step from the first observed failure.

    F = A (p′ − pa) − K (g′ − g0) + N
    ml (ul′ − ul) = Δt (B − ml G − F)       mu (uu′ − uu) = Δt (F − mu G)
    b′ = b + Δt ul′                          g′ = g + Δt (uu′ − ul′)
    b′ ≥ 0, B ≥ 0, B b′ = 0                  g′ ≥ 0, N ≥ 0, N g′ = 0

G = 9.80665 m/s². b is the elevation of the base, ul and uu are the two upward speeds, B is floor reaction and N is contact. The solver first tests free basal motion, resolving gap contact. A negative base activates the floor constraint and a second gap solve. In clamped tests both speeds remain zero, with net fixture impulse equal to weight times Δt. No clamp is present in the moving cases.

A tie fails irreversibly when Kj (g′ − g0) exceeds its capacity. Its force acts through the current step. Store its full endpoint spring energy as a loss. The [failure log](reference/failures.csv) records the preceding and final demands. For energy Emech comprising both kinetic and gravitational energies and surviving elastic storage,

    W = (p′ − pa) ΔV
    ΔEmech = W − D − I − Fbreak
    D = ½ ml (Δul)² + ½ mu (Δuu)² + ½ K (Δg)²
    I = B b + N g
    Fbreak = ½ Σ newly failed Kj (g′ − g0)²
    Δ(U + Cw Tw + Emech) = P Δt + Hin − pa ΔV − D − I − Fbreak

D is backward Euler dissipation and I is work lost on crossing an initial clearance. These losses are metered separately from heat. Position-level contact can leave a closing speed at the first contact endpoint. The following update can still supply a large impulse. Do not infer physical peak impact forces from this discrete collision.

The axial momentum ledger covers the two solids. Fluid weight, internal fluid inertia and axial jet momentum are excluded. Per recorded frame compare (a + v + l) max(|ul|, |uu|) to nonzero accumulated floor impulse. This scale reaches 0.27% nominally and 0.60% across moving traces. Fluid mass reaches 6.38% and 13.57% of the lower mass respectively. These ratios do not bound recoil from an asymmetric jet. There is no radial freedom, resolved bending or azimuthal stress. The separate [radial work benchmark](../viii/Model.md#an-independent-test-of-changing-radius) still applies.

## Acceptance and failed probes

For each pressure trial, solve motion and transport, then the scalar fluid energy residual with the finite wall eliminated. A safeguarded tangent iteration uses at most 70 temperature trials inside 273.16–500 K. The outer pressure iteration uses secants and interval subdivision within 0–10 MPa, at most 90 evaluations. Require an equation-of-state residual smaller than both 10⁻⁷ Pa and 10⁻⁹ p, a thermal sign bracket and an energy residual no greater than min(10⁻¹⁰ J, 10⁻⁵ J/kg × (a′ + v + l)). This is an experimental local solve with no uniqueness proof around discontinuities. There is no silent time subdivision or fallback to a different phase law. The caller supplies the timestep, external power and elapsed clock. The WCH1 record saves all constitutive and dynamic state. Cumulative meters and the intervention schedule belong to the study.

- A first contact test incorrectly expected a 9 mg dry-air charge at 350 K in a 10 cm³ residual volume to reopen after impact. Its pressure at closure was only 90.46 kPa absolute. The [retained comparison](reference/impact.csv) keeps suction and adds 12 mg under identical impact conditions. The latter reaches 120.61 kPa and reopens on the third step.
- A small-inventory test exposed an actual solver defect. An absolute energy tolerance alone allowed evaporation of 10⁻¹⁷ kg against 10⁻¹⁶ kg dry air at 273.16 K in 10⁻¹² m³, leaving an unaccounted 2.37 × 10⁻¹¹ J. The initial energy was only −7.84 × 10⁻¹² J. The corrected solve requires a thermal bracket and scales tolerance with inventory. The original case and a 300 K repeat require temperatures below the liquid model domain and now reject. A 300 K test with 10⁻¹⁹ kg water dries and cools within the domain. The isolated [test suite](../../engine/core/src/test/java/org/gastronomica/WetChamberTest.java) retains these cases.
- A deliberate [one-second overcooling probe](reference/rejection.txt) exceeds the liquid-temperature interval. The caller retains the original state. The standard [limit log](reference/limits.csv) contains its header only. No main trajectory required a retry.

The solver has no physical calibration or independent validation in batter. See the [measurement programme](measurement/README.md).
