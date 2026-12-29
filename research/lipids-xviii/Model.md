# A moving lid with a finite charge

[Apparatus and viscosity register](Evidence.csv) · [Core](../../engine/core/src/main/java/org/gastronomica/Bearing.java) · [Depth integration](../../engine/core/src/main/java/org/gastronomica/Bridge.java) · [Checks](Verification.md)

## What the apparatus contains

A rigid guided disk of radius R = 10 mm moves vertically. Stop pads **outside** its wetted footprint enforce h ≥ d = 80 µm. Their reaction is a resultant. The calculated contact state is engaged or clear. Neither pad area nor indentation is solved. At all times the **entire** disk area A is flooded and the rim drains to a wetted receiver at zero gauge pressure. No lateral free boundary, gas, adhesion, capillary traction, tilt or underflow past the disk is represented. The fixed gap needs 25.13274 µL at the start. A further 10 µL cannot prime this disk on its own. Contact loss here means departure from mechanical stops.

The internal chamber contains one mobile liquid. Its volume V above empty is S P. A compliant elastic element initially stores S P²/2, or 500 nJ in the main case. The guide has stiffness k and extension z = h − d. The imposed resultant W = 100 − 95 = 5 mN includes the compensated assembly weight. Assume servo compensation of the changing liquid weight, negligible vertical hydrostatic and kinetic terms and constant projected area. At 900 kg/m³ losing 10 µL would otherwise change weight by about 0.088 mN. Across 80 µm a gravity head of about 0.71 Pa is material to close decisions. The equations are a zero body-force, creeping-flow control. The pressure source requires precharging. Heating modulates conductance only. No chamber pressure comes from melting, expansion, gas, gravity or an infinite pump.

A separate trapped phase-change insert shares the chamber and lid temperature T. Its equilibrium fraction f is 0 below 40 °C, 1 above 55 °C and linear between. Its full transition consumes 3 J. This arbitrary but explicit test interval spans a qualified viscosity window. The insert is never expelled. THERMAL multiplies wall conductance by f, OPEN by 1 and CLOSED by 0. This reversible valve is an assumed mechanism for exposing accessible liquid. No evidence identifies it with a food network. A change of valve state does no independent mechanical work in this limit. No nucleation, damage or crystallisation kinetics. The lid energy includes 1.2 J/K plus the sensible capacity of the remaining charge. Other masses and component geometry stay fixed. A returning stream is instantly mixed with this charge.

## Coupled force and transport

Take positive v = dh/dt upwards and positive q radially outwards per unit circumference. With quasi-steady no-slip flow, depth-averaged radial continuity and local resistive ports,

```text
q = −M ∂p/∂r                    M = h³/(12 μ) for uniform viscosity
(1/r) ∂(r q)/∂r = C(r)(P−p) − v       p(R)=0, q(0)=0
Q = ∫ C(P−p) dA                  S dP/dt = −Q
Qedge = Q − A v                  F = ∫ p dA
F + Fstop + Fact = W + k z       Fstop ≥ 0, z Fstop = 0 in FREE
```

All pressures relative to the wetted receiver. C has units m/(Pa s). A zero C patch stays sealed. In STAGE the signed actuator supplies the entire mechanical constraint in addition to W and k z, with no independent stop attribution. Port regions are selectable by radius. A central disk occupies ¼ of the area and the rim the other ¾. No radial flow in the wall. Reverse local flow is allowed. Net recharge, liquid tension, starvation, too much gross transfer, overspeed, stage penetration and extrapolation outside the input window are refused. Passing the screen ρ max|mean radial velocity| h/min μ < 0.1 is only a conservative inertia check. Small aspect, negligible transient inertia, rigid parallelism, low leakage, lateral thermal homogenisation and instantaneous pressure equilibration also require independent assessment.

Subdivide the disk into annuli. Use exact areas aᵢ, cell-centred pressures and neighbour conductances g = 2πr M/Δr, doubled over the last half interval. The symmetric positive matrix L has these conductances and diagonal additions aᵢ Cᵢ. Two solutions u = L⁻¹(a C) and y = L⁻¹a give p = u P − y v, B = aᵀu, D = aᵀy, G = Σ aᵢ Cᵢ(1−uᵢ). Reciprocity gives Q = G P + B v and F = B P − D v. The pressure and the wall flows are recomputed independently and every ring residual is checked.

Over Δt freeze geometry, temperature and gate at the beginning for the hydraulic operator, centre storage pressure and spring extension, and put δ = Δt/(2 S). Solve

```text
Pmid = (Pold − δ B v)/(1 + δ G)
vfree = [B Pold/(1 + δ G) − W − k zold] /
        [D + δ B²/(1 + δ G) + k Δt/2]
```

On a stop use zero velocity if the trial closes, with the remaining force carried by the stop. Split an arriving step by solving for the interval at which z vanishes, constrain that endpoint and integrate the rest again. If an initially opening velocity would be lost over a single stop step, bisect the interval and recompute, with explicit refusal after ten nested subdivisions or near the step floor. No fixed accuracy follows from detecting an event. Event times are for the split approximation. The first rise is stamped at the beginning of the opening substep. A frozen thermal gate can delay onset and a binary thermal path can switch repeatedly. Refine before claiming separation.

## Heat and work

Report bath heat positive inward and work positive into the device. At midstep the pressure power equals force times opening speed plus two losses, computed directly as Σg(Δp)² and Σa C(P−p)². With no stop displacement during engagement,

```text
Δ(S P²/2 + k z²/2) + Dfilm Δt + Dwall Δt = (Fact − W) Δh
ΔHlid+source + ΔHgap + Hexport = Qbath + (Dfilm + Dwall) Δt
Δ(V + A h) + Qedge Δt = 0
```

Use constant density and sensible heat referenced to 0 °C. Pressure work resides in the mechanical budget, dissipated once as heat. Export is to ambient. The lid receives wall dissipation. Depth layers receive film losses according to the exact integrals for piecewise constant viscosity. In unit depth x, the neutral coordinate b = ∫x/μ dx / ∫1/μ dx. M/h³ = ∫(b−x)²/μ dx. Integrating the velocity proportional to ∫₀ˣ(b−ξ)/μ dξ gives layer shares of outlet flow. This reuses XVII. Temperature varies **only through depth**, with each layer a radially homogenised control volume. Ring pressures and depth temperatures do not form a solved 2D thermal field.

Each layer changes volume by A Δh/n. From zero transport at the bottom, subtract radial export and volume change in each successive layer to obtain the volume transferred upward relative to the moving grid. The top face receives net Q Δt. Debit gross outward and returning wall flows separately at old donor temperatures. The extra heat returned to the chamber over net accounting is ρ c Qback Δt (Ttop−Tlid). Reject gross donor overdraw. Then solve implicit vertical conduction at new h with two half cells at the boundaries. Eliminate liquid temperatures and invert the piecewise linear insert enthalpy in the lid equation. Use temperatures relative to the bath to retain exact endpoint rest. A 0.15 W/K parallel path exists only over steps resting on the stops. This lumped switch has no independently measured pad law.

Pressure, rates and power in [journal exports](lab/Guide.md) are instantaneous at the observation, with the new drive at a switch. Accumulated budgets integrate the substeps. The static series conductance kfilm/h, adjusted for base resistance, is a diagnostic only. It is not the transient heat rate. The thermal gate can change phase at a different rate after departure. There is no generation of new **delivered** liquid by melting.

## Where this fits

The [fixed pressure ambiguity](../lipids-xvii/source/README.md), [static meniscus](edge/README.md), [duct bundle](origin/README.md) and [route ledger](trace/README.md) are separate controls. Their different boundary and material assumptions preclude adding their outputs to this force balance. Chamber pressure versus volume is the only memory of internal accessibility here beyond thermal state and the prescribed gate. Local tracer identity, rupture, rewetting, unprimed motion and the properties of partly molten fat remain open.
