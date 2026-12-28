# A wet interface in one guided chamber

[Results and reproduction](README.md) · [Core component](../../engine/core/src/main/java/org/gastronomica/FilmChamber.java) · [Tests](../../engine/core/src/test/java/org/gastronomica/FilmChamberTest.java) · [Inputs](FilmStudy.java) · [Measurement programme](measurement/README.md)

## Physical question

[Phase IX](../ix/Model.md) places condensate and gas at a common temperature. What changes if water condenses on a surface with its own heat capacity and temperature? A gas parcel expanding rapidly can be colder than every available wall. Even when bulk vapour pressure exceeds saturation at the **gas** temperature, the gas can still be undersaturated relative to the **wall**. A surface-only pathway may then do nothing. Supersaturation in a volume with no fog model is a warning about omitted physics.

The distinction between bulk and interface states, partial pressure at the interface, transport through a gas containing non-condensables, and latent heat delivery to the surface is motivated by [Baldwin et al., modelling condensation in GFSSP](https://ntrs.nasa.gov/api/citations/20230009829/downloads/Condensation_Noncondensables_Final_Paper.pdf), [Vijaya Kumar et al., wall condensation](https://juser.fz-juelich.de/record/894830/files/ATE_WallCondensationPaper_Review_1_Full_Manuscript.pdf) and the [ASHRAE two-phase flow treatment](https://handbook.ashrae.org/Handbooks/F25/IP/F25_Ch05/F25_Ch05_ip.aspx). Those studies concern different apparatus and scales. Their rates cannot be assigned to a moving food cavity. The following three thermal nodes and linear pressure driving law are experimental simplifications. There is no resolved diffusion layer, interface-temperature measurement or rate calibration.

## The three energy stores

Use SI units and kelvin internally. A prime denotes the endpoint of an interval Δt. Subscripts g, i and w denote gas, interface and backing wall. T is absolute temperature and c = T − 273.15. The interface represents a finite surface layer of the solid plus liquid water. The backing represents the rest of the allocated wall. The two face areas are combined. No mass other than chamber condensate supplies water. Air mass is a, vapour v and condensed water l, all in kg.

    Ra = 287.05 J/(kg K)                Rv = 461.5 J/(kg K)
    ha(T) = 1006 c                      hv(T) = 2674400 + 1735 (c − 100)
    hl(T) = 4180 c                      Uj(T) = hj(T) − Rj T  for either gas
    Eg = a Ua(Tg) + v Uv(Tg)            Ei = Ci ci + l hl(Ti)
    Ew = Cw cw                          p = (a Ra + v Rv) Tg / V
    pv = v Rv Tg / V                    V = Vdead + A g

Here g is the nonnegative axial gap and A the constant pressure-bearing area in the trial. Uj is specific internal energy in J/kg. All enthalpies use the [inherited reference convention](../ix/Model.md#inventory-and-energy). Condensed water is stationary in the thermal accounting with negligible displacement and pressure energy. For example, 0.896 mg occupies about 0.000896 cm³ at 1,000 kg/m³. In a 20 cm³ pocket that offset alone would change a 100 kPa pressure by about 4.5 Pa. Avoid interpreting final loads of this size. The opposing solids' inertial masses are fixed. The equation of state, constant heat capacities and [IAPWS saturation correlation](https://iapws.org/technical-guidance/release/Supp-sat) remain an approximate combination.

Let m be mass transferred **towards vapour** in this step. Let r be the ratio of outgoing gas to final gas mass and b the incoming mass of dry air. Only one direction conducts in an interval.

    a′ = (a + b)/(1 + r)                 v′ = (v + m)/(1 + r)
    l′ = l − m                           −v ≤ m ≤ l
    H = b ha(Te) − r [a′ ha(Tg′) + v′ hv(Tg′)]
    Qg = Δt Gg (Ti′ − Tg′)               Qw = Δt Gw (Tw′ − Ti′)
    Ew′ − Ew = P Δt − Qw
    Ei′ − Ei = Qw − Qg − m hv(Ti′)
    Eg′ − Eg = Qg + m hv(Ti′) + H − p′ (V′ − V)

H is the port enthalpy, Te the exterior dry-air temperature and P the power input to the backing. Gg and Gw are conductances in W/K. The gas boundary transmits vapour enthalpy at the **interface** temperature in either direction. The implied heat exchange between gas and that boundary remains a lumped assumption. An equivalent surface balance illustrates why condensing water warms the surface.

    (Ci + 4180 l) (Ti′ − Ti) = Qw − Qg − m [hv(Ti′) − hl(Ti′)]

The prefactor on the left uses the initial l. For condensation m is negative. The latent term is separately metered, already included in the control-volume equations. The accumulated latent and total transferred enthalpies can each be nonzero after exactly as much water evaporates as condenses, because the temperatures differ between the two processes.

## Active area, phase rate and leakage

Use a linear interface law with concentration units obtained by dividing a pressure difference by Rv Ti′. This is a choice of interfacial reference temperature. It gives zero driving force at a common vapour pressure even if the gas and film have different temperatures. With D in kg/m³ and effective speeds k in m/s,

    D = [psat(Ti′) − pv′] / (Rv Ti′)
    m = min(l, Δt S k D)                 k = ke for D > 0, kc otherwise

Condensation can begin on an initially dry surface. The upper bound limits evaporation to water present. The implicit root keeps vapour nonnegative. Only the active area S multiplies the speeds. There is no predicted wet area, droplet population, nucleation delay, dissolved solute, fog, local film thickness, runoff, evaporation from the original solid, or condensation in escaping jets. This closure omits non-condensable accumulation and diffusion resistance close to the surface. An observed pressure history cannot separate S, kc and ke if S is rescaled and both speeds inversely rescaled. Keeping Gg and Gw independent of S makes the ambiguity testable. It does not establish physical independence.

The [Phase IX leakage equations](../ix/Model.md#leakage) apply unchanged. For r > 0 the upstream volume flow times Δt is divided by V′. For intake it is multiplied by the exterior air density. The aperture and pressure ratio use the same endpoint pressure and gap as the mechanical solve. The nozzle speed on outflow uses the previous gas temperature and mixture. The outflow composition, density and enthalpy use the endpoint. A gate triggered by a tie breaking starts conducting on the next step. Its area is one half of the total width times the number of broken ties times positive gap growth. Each tie accounts for one half irrespective of its cross-section. The porous path uses the parent annulus area. The two pathways add volumetric conductances. The aperture, active surface, tie section and loaded area therefore serve distinct purposes. In the cold 120 mm width trial the two open gates at 27.426 mm growth imply about 32.91 cm² of flow area, compared with 11.316 cm² of loaded area. Treat that aperture as a conductance stress test. It has no established correspondence to a physical tear.

## Mechanical interpretation

Keep [Phase IX dual-contact mechanics](../ix/Model.md#mechanics-damage-and-the-discrete-balance) and add separately measured ideal fixture reactions. Let u be the vertical speed of each rigid face, z the basal elevation, N the unilateral gap reaction, B the unilateral floor reaction, L and U the signed lower and upper fixture forces, M the corresponding mass and g₀ the initial clearance. Let G = 9.80665 m/s² and p₀ = 101325 Pa. A spring stiffness K in N/m sums only the two still intact ties at the beginning of this step.

    F = A (p′ − p₀) + N − K (g′ − g₀)
    Ml (ul′ − ul) = Δt (B + L − F − Ml G)
    Mu (uu′ − uu) = Δt (U + F − Mu G)
    z′ = z + Δt ul′                      g′ = g + Δt (uu′ − ul′)
    z′ ≥ 0, B ≥ 0, z′ B = 0              g′ ≥ 0, N ≥ 0, g′ N = 0

In FLOOR mode L = U = 0. BASE_HELD imposes ul = 0, B = U = 0 and solves for L, including required tension. CLAMPED fixes both faces, sets B = N = 0 and reports L and U independently. Neither fixture does work. A small initial floor clearance tests the effect of losing immediate support. It changes initial potential energy and the origin of the basal displacement. The diagnostic reference for the moving upper face is always its own initial position.

    Δupper = Δz + Δg + Δsolid             Δsolid = 0 here

The face thicknesses are fixed by construction. The only compliant solids are hypothetical ties. Their extension changes elastic storage and can trigger failure, with no separate continuum deformation of a lid or base. A pressure differential acts on **both** faces. Internal impulses cancel in the two-solid momentum ledger. It excludes fluid inertia, weight, co-motion of condensed water, and axial exhaust momentum. A directed jet would require additional momentum terms. There is no independent radial or azimuthal mechanics.

Set W = (p′ − p₀) ΔV. Let Em be the sum of gravitational, kinetic and surviving elastic energy. A broken tie transmits force through its final step, then loses all its endpoint elastic energy. There is no recovery. Define

    D = ½ [Ml (Δul)² + Mu (Δuu)² + K (Δg)²]
    I = B z + N g                         R = ½ Σnewly broken Kj (g′ − g₀)²
    ΔEm = W − D − I − R
    Δ(Eg + Ei + Ew + Em) = P Δt + H − p₀ ΔV − D − I − R

D is numerical damping from backward Euler. I is contact work lost on closing an existing clearance. R is a rupture sink. They are excluded from the thermal nodes. Position-level contact leaves velocity projection sensitive to the step. A peak impact force is not a material strength measurement.

## Computation and limits

For each trial pressure, solve the two mechanical coordinates and determine the port flux. Given a trial m the species masses are known. Eliminate the backing analytically and solve the two linear energy increments for Tg′ and Ti′. For example, the backing responds as

    Tw′ = Tw + [P Δt + Δt Gw (Ti′ − Tw)] / (Cw + Δt Gw)

Find m with a bracketed numerical tangent inside [−v,l]. Dry-out has an exact endpoint test. After 16 iterations only midpoint subdivision is used, with an 80-trial limit. The final mass-law check requires an error at most 10⁻¹² of total initial water for that interval. An outer safeguarded secant seeks the gas pressure within 0–10 MPa, at most 90 trials. Endpoint discrepancy must be below both 10⁻⁷ Pa and 10⁻⁹ of applied pressure. Only trial evaluations may bound saturation arguments to the 273.16–500 K interval. Final temperatures outside that interval reject the step. No uniqueness guarantee applies to arbitrary closures or large steps. All state is immutable. Checkpoints with schema FCM1 encode the selected law and dynamical state. Clock, cumulative meters and future power schedules are the caller's responsibility.

Two implementation findings affected the method.

1. In a dry-out test with 10⁻¹² kg of liquid and 10⁻⁶ kg of vapour, a tolerance-only exit left 4.44 × 10⁻²⁷ kg of liquid. The test still requires zero. The solver now checks full exhaustion directly when evaporation is demanded.
2. Eleven [small-capacity trials](history/iteration.csv) failed before the first step. The initial mass iteration allowed proposals equal to the ends of the bracket. A dry-out kink could send the iteration back to an endpoint. To reproduce the earlier iteration in an isolated source copy, replace the tangent difference interval by 10⁻⁸ times total water and accept proposals in the **closed** bracket whenever unequal to the current guess, with no forced bisection after trial 16. The current iteration also restricts the difference interval to one quarter of the remaining bracket. All eleven cases now finish with the original 80-trial budget. The [tiny-surface test](../../engine/core/src/test/java/org/gastronomica/FilmChamberTest.java) and the [independent audit](audit.py) retain this challenge. A separate [cooling rejection](reference/rejection.txt) confirms that one oversized step outside the thermal range leaves the original state intact.
