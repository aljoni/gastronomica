# A finite interface and a suspended liquid inventory

[Results and commands](README.md) · [Core](../../engine/core/src/main/java/org/gastronomica/MistChamber.java) · [Unit tests](../../engine/core/src/test/java/org/gastronomica/MistChamberTest.java) · [Experiment definition](MistStudy.java) · [Measurement programme](measurement/README.md)

## Scope and physical motivation

The [Phase X film model](../x/Model.md) can leave the gas at 2.915 times its own saturation pressure without collecting any liquid at the warm interface. This is a reason to test a competing path. Bulk supersaturation alone does not determine whether droplets form. This study introduces a second finite inventory of liquid water at bulk gas temperature. The independent wall inventory remains at surface temperature. The term *mist* labels this assumed suspension.

* [Kawamura and Meister, Jül-Spez-174, section 2](https://juser.fz-juelich.de/record/821183/files/Juel-Spez-0174_Kawamura.pdf#page=11) separate wall and bulk condensation and droplet entrainment. Their steam generator concerns a different carrier gas, geometry, flow and timescale. It motivates distinct reservoirs, without supplying rates for food.
* [Winkelmann et al., Journal of Engineering Mathematics](https://link.springer.com/article/10.1007/s10665-017-9918-6) distinguish nucleation, growth, evaporation and coalescence during rapid cooling. The numerical examples concern multicomponent alcohol vapours. Those population dynamics are omitted here. We therefore test a prescribed effective exchange area, including its failure as a literal area.
* [Pokrifka et al., APS DFD 2025 abstract](https://meetings-archive.aps.org/dfd/2025/t10/3/) discuss expansion experiments with measured saturation, temperature and drop size, including sensitivity to seeding. This is a measurement precedent, with no transferable threshold for a small steam-rich food cavity.
* [IAPWS saturation properties](https://iapws.org/technical-guidance/release/Supp-sat) supply the pure-water equilibrium reference through [WetChamber](../../engine/core/src/main/java/org/gastronomica/WetChamber.java). Finite-rate exchange against a flat pure-liquid reference omits solutes, surface curvature and interfacial kinetics. The inherited constant heat capacities and ideal mixture form an approximation.

The working hypothesis is that available sites can exchange water at finite rate and that their thermal relaxation to the gas is fast compared with the chamber evolution. Neither timescale is known. This is a controlled alternative to the two previous limiting formulations. It has no predicted nucleation delay or number concentration, separate droplet temperature, slip, settling, collision, deposition on the film or runoff. No ambient liquid enters the chamber.

## Inventories and pressure

Use SI units and kelvin internally. Primes denote the end of a backward Euler step of duration Δt. Dry air a, vapour v, surface liquid l and suspended liquid d are masses in kg. Gas and suspension share Tg, the surface and film share Ti and the backing is at Tw. In all trials pressure acts on constant projected area A. The axial gap is g, with non-swept volume Vdead.

    V = Vdead + A g                       p = (a Ra + v Rv) Tg / V
    pv = v Rv Tg / V                      Ra = 287.05, Rv = 461.5 J/(kg K)

For each step b is incoming dry-air mass. q is outward upstream volume flow integrated over the step and divided by V′. At most one of b and q is positive. A dimensionless entrainment factor χ in [0,1] samples suspended water at χ times its mean concentration. m and n are transfers towards vapour from the surface and suspension respectively. Negative values indicate condensation.

    a′ = (a + b)/(1 + q)                  v′ = (v + m + n)/(1 + q)
    l′ = l − m                            d′ = (d − n)/(1 + χ q)
    discharged mass = q (a′ + v′ + χ d′)
    v′ + l′ + d′ + q (v′ + χ d′) = v + l + d

The [inherited port model](../ix/Model.md#leakage) adds a nozzle path and a porous conductance. The aperture uses endpoint opening and the number of ties already broken before the step. For total slit width w, two independent ties and initial gap g₀ it adds ½ w × broken count × max(0,g′−g₀) to the fixed port area. The pressure ratio is evaluated at the endpoint. The nozzle speed on exhaust uses the prior gas composition and temperature. The advected masses and enthalpies use endpoint properties. Droplet loading does not change nozzle speed. The same χ applies to both paths, an uncertain approximation particularly for porous material. Treat 0 and 1 as entrainment bounds for this law.

### Suspended mass loading

Compute d/(a + v) independently on each saved row in trace.csv. The largest recorded ratio is 3.05536 at 636 ms in cycle_mist. Although the liquid volume can be small, this is a large **mass** loading. These three forced thermal cycles have clamped faces. The model includes liquid heat storage but omits liquid displacement, droplet inertia, slip and settling. Do not extrapolate their thermal histories to moving or venting suspensions without a momentum and population model. The pressure calculation is an idealised gas-volume approximation.

## Competition for the same vapour

The rates use separate saturation pressures. The surface law uses the interface reference temperature to convert a pressure difference into kg/m³. The bulk term uses the gas temperature. Areas S and B are effective surface and suspended exchange areas in m². Exchange speeds k are in m/s.

    Di = [psat(Ti′) − pv′] / (Rv Ti′)
    Dg = psat(Tg′) / (Rv Tg′) − v′ / V′
    m = min(l, Δt S ki Di)                ki = kevap if Di > 0, kcond otherwise
    n = min(d, Δt B kg Dg)

Both laws are solved against **the same endpoint vapour inventory**, subject to v + m + n ≥ 0. Evaporation cannot exceed liquid present at the start. No projection to instantaneous saturation is performed. The signs can differ. A unit test demonstrates the simultaneous evaporation of suspended liquid and condensation at a cooler surface. Sites are assumed available even with no liquid yet. B is thus an effective collector area, with no claim that liquid spheres occupy it. The [counterfactual area diagnostic](reference/sites.csv) rejects that interpretation near onset.

Only B kg is identifiable from these equations, even with perfect pressure and mass traces. Analogous ambiguity holds for S and the two surface speeds. Equal fractions in the split sweep mean equal **input areas**. They do not impose equal shares of condensate or latent energy.

## Energy and mechanical balance

Use c = T − 273.15, specific quantities in J/kg, reservoir capacities in J/K and conductances in W/K. The [Phase X conventions](../x/Model.md#the-three-energy-stores) give

    ha = 1006 c                           hv = 2500900 + 1735 c
    hl = 4180 c                           uj = hj − Rj T for either gas
    Eg = a ua(Tg) + v uv(Tg)              Ed = d hl(Tg)
    Ei = (Ci + 4180 l)(Ti − 273.15)       Ew = Cw (Tw − 273.15)

For exterior dry air at Te and prescribed backing power P,

    H = b ha(Te) − q [a′ ha(Tg′) + v′ hv(Tg′) + χ d′ hl(Tg′)]
    Qg = Δt Gg (Ti′ − Tg′)                Qw = Δt Gw (Tw′ − Ti′)
    ΔEw = P Δt − Qw
    ΔEi = Qw − Qg − m hv(Ti′)
    Δ(Eg + Ed) = Qg + m hv(Ti′) + H − p′ ΔV

The film receives the latent component −m [hv(Ti′) − hl(Ti′)] in its temperature equation. The suspension changes the phase partition **inside** Eg + Ed. The term n [hv(Tg′) − hl(Tg′)] is reported as a latent diagnostic only. Adding it as an independent heat source would count the same conversion twice. For a sealed fixed volume with only suspended exchange, gas plus suspended internal energy stays constant and vapour internal energy includes the −Rv T term. No blanket allocation of latent heat to a wall is imposed.

Condensed liquid has negligible pressure energy and volume in this approximation. For scale, 0.406 mg of water at 1,000 kg/m³ in 30 cm³ changes available volume by about 14 parts per million, corresponding to about 1.4 Pa at 100 kPa and fixed gas state. In a cycle with 10 mg in 20 cm³ the corresponding estimate is 50 Pa. These scales qualify small predicted differences.

Keep [Phase X contact and fixture mechanics](../x/Model.md#mechanical-interpretation). With p₀ = 101325 Pa the signed force on the upper face is A(p′−p₀) plus compressive contact reaction minus K(g′−g₀). The lower face receives its opposite. The active tie stiffness K sums EAsection/length before failure. Subtract self-weight from each mass and add the unilateral floor or required fixture reactions. Integrate momentum and both positions implicitly, enforcing nonnegative floor clearance and gap with complementary reactions. Only the ties are elastically deformable. The rigid faces have no thickness change. The pressure-bearing area determines both force and swept volume. It is independent of S, B and port area. No radial guidance reaction does axial work.

    Esolid = kinetic + gravitational + surviving tie energy
    ΔEsolid = (p′−p₀) ΔV − implicit damping − contact loss − rupture loss
    Δ(Eg + Ed + Ei + Ew + Esolid) = P Δt + H − p₀ ΔV
                                     − implicit damping − contact loss − rupture loss

Backward Euler dissipates half the sum of mass-weighted squared velocity changes and K times squared gap change. Contact loss is the closing reaction times old clearance at each stop. Ties transmit force through the step that first exceeds the tensile limit. Their stored endpoint energy is removed and their vents may open next step. No losses are returned as heat. Motion of fluid, its weight, axial jet reaction, fluid inertia and entrained droplet momentum are outside the two-solid momentum ledger. Pressure alone cannot demonstrate the existence or strength of load-bearing material in the original preparation.

## Algorithm and records

For each pressure trial solve mechanical contact and port flux. For trial transfers m,n eliminate the backing and solve a two-by-two linear temperature increment system. Solve n in [−v−m,d] for each m in [−v−d,l]. Both safeguarded numerical tangent iterations test dry-out and fall back to midpoint subdivision after 16 proposals, with 80 trials per root. The outer safeguarded secant has a 0–10 MPa search range and 90 trials. Recheck both transfer residuals within 10⁻¹² of initial step water. Pressure discrepancy must be below both 10⁻⁷ Pa and 10⁻⁹ of applied pressure. Trial evaluations alone may bound saturation arguments. Reject an endpoint outside 273.16–500 K. The method has no general guarantee of uniqueness or stability for untested inputs.

The [input generator](MistStudy.java) derives all body and reservoir constants from [FilmStudy](../x/FilmStudy.java). Default moving capacities are 0.05 J/K for the surface and 2.21346 J/K for the backing. Gas-to-surface and backing-to-surface conductances are 0.22633 and 11.31633 W/K. Nominal moving ties have 15 kPa modulus, sections of 3% and 5% of the original projected area, lengths 10 and 15 mm and a 1 kPa tensile limit. The quarter-area trial preserves initial volume and tie section. All these values are design assumptions. Parameter variations are recorded in [summary.csv](reference/summary.csv).

Trace columns follow the [Phase X record definitions](../x/README.md#reading-the-records). In particular, liquid_kg and latent_J refer to the film only. The mist_ prefix identifies the suspended inventory, positive gross exchanges and outward transfers. mist_J is current liquid energy, mist_phase_J sums n hv(Tg′), and mist_latent_J sums its signed latent component. enthalpy_J already includes negative mist_out_J. fluid_J covers only dry air and vapour. The ms column and first_ms and second_ms are times in milliseconds. Other suffixes such as condense_ms and mist_speed_ms mean metres per second. Absent rupture times are −1. Initial step meters are zero, with thrust shown from initial pressure. Instantaneous forces after a step refer to the solve before newly broken ties are removed.

The immutable MCM1 checkpoint preserves constitutive choices, mechanical and thermal state, damage, vent assumptions and all inventories. Drivers own clocks, power schedules and cumulative diagnostics. The fresh-process experiment restores the checkpoint against the same prescribed input schedule, then compares next and terminal records and complete terminal bytes. Earlier formats and solvers are unchanged.
