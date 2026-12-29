# What can change when a block cools?

This is a synthetic test of sufficiency. Does a single internal degree of freedom let stiffness recover while the new shape persists? Can the same apparatus conserve heat, mass and origin if we open an outlet? Independent [evidence](evidence/README.md) motivates the questions. **No constants were calibrated against food.** All specimen, loading, mobility, heat transfer and viscosity values below are chosen inputs for a computational benchmark, without empirical uncertainty bounds. The unchanged [XII control](../lipids-xii/solid/README.md) supplies the starting mesh, mechanics, support and thermal parameters. [Pre-computation decisions](Plan.md) · [Verification](Verification.md)

## A local natural length

[MemoryBody](../../engine/core/src/main/java/org/gastronomica/MemoryBody.java) uses SI units, absolute temperature for equilibrium and °C for the interface. The 20 mm cube starts stress free at 15 °C with bulk density 900 kg/m³, total 7.2 g. Set gravity to 9.81 m/s². Use trilinear material elements with eight Gauss points. The guide fixes basal height and allows sliding. The other boundaries are traction free apart from an optional downward dead load per initial top area. It can be removed. No collision, friction, lift-off or topology change is represented.

The original material coordinates label the mass. The current nodal coordinates give the deformation gradient F with J = det F. Give each element one dimensionless signed variable p for natural log compression **along its original vertical axis**. In the spirit of [multiplicative finite plasticity](https://www.sciencedirect.com/science/article/abs/pii/S0045794999002321), take

    Fp = diag(exp(p/2), exp(p/2), exp(−p)),   Fe = F inverse(Fp)
    ψ = (Fe:Fe − 3)/2 − log J + 1.5 (log J)²
    Uelastic / V0 = μ(f) ⟨ψ⟩,     μ = (1600 − 1550 f) Pa.

Angle brackets average the eight integration points per reference cell. det Fp = 1. This changes local natural lengths without changing their product. Neighbouring stress-free metrics need not fit together. Gravity, residual stress and elastic recovery remain possible. This is an anisotropic single mode, with no isotropic yield surface, bond kinetics, separate damage, delayed recovery spectrum or measured timescale.

Move nodes by overdamped descent under elastic, gravitational and applied forces using drag 1.6×10⁷ N s/m⁴ per unit reference volume. Record exact external load work and gravity change for each displacement. The excess over frozen elastic change leaves through external drag. Require dissipative descent and geometric admissibility, including the inherited sufficient injectivity check. At fixed new geometry and phase use the negative elastic derivative

    a = ½ exp(−p) ⟨|F₁|² + |F₂|²⟩,    b = exp(2p) ⟨|F₃|²⟩
    Y = μ(a − b),    τ = (200 − 180 f) Pa
    dp/dt = sign(Y) max(|Y| − τ, 0) / (30000 Pa s).

Here Fᵢ is a column. Integrate explicitly, reject negative dissipation or a finite reduction below yield work beyond roundoff. Deposit the **actual** energy drop −μ[a expm1(−Δp) + b expm1(2Δp)/2] in the same cell. Do not add this conversion again as external heat. The flow permits both directions. Disabling it gives p = 0 and the XII law. Stress output is current-volume average vertical Cauchy compression. Cold stiffness means the local coefficient μ, distinct from a global force–displacement measurement.

## Ordered phase inventory

Let f be the original transition coordinate, z the portion already extracted, and α = 0.20 the original active mass fraction. Require 0 ≤ z ≤ f ≤ 1. Per unit initial mass the inert, crystalline, mobile and exported shares are 1−α, α(1−f), α(f−z) and αz. The outlet samples the lowest transition thresholds first, an explicit assumption. A depleted cell cools only as far as f=z. Missing reinforcement cannot return on cooling. Reheating cannot recreate a withdrawn fraction. There is no measured crystallisation or fractionation law here.

For specific heat c = 1000 J/(kg K), latent heat 75 kJ/kg active and bulk latent scale L = 15000 J/kg initial, use

    h / ρ₀ = (1−αz)c(T°C−15) + L(f−z)
    U / V₀ = h + μ⟨ψ⟩
    T(K) = [1 − 1550⟨ψ⟩/(ρ₀ L)] (293.15 + 10f)   for z < f < 1.

Use the lower and upper limiting branches below and above the interval. Solve the piecewise linear energy relation after inelastic heating and thermal exchange at fixed shape. Reject nonpositive phase-energy slope. No hysteresis in this local equilibrium law. The assumed dense skeletal and active densities 2400 and 900 kg/m³ require mean J ≥ 0.30 + 0.20(1−z) in each element. Remaining void volume is vented and unresolved. Removing mass updates gravitational forces. There is no simulated pore gas or pore pressure.

Internal reference-grid heat links use k = 2 W/(m K). For cell edge d and current basal area A, basal conductance in W/K is 1/[1/(100 A) + d/(2 k d²)]. The interface coefficient is 100 W/(m² K). The fixed-contact comparison substitutes d² only in this link. The other faces are insulated. This models a prescribed bath and reference conductivity, without a resolved pan, evolving interior conductivity tensor or thermal contact resistance varying with pressure. Each split interval is subdivided by ceiling using the smaller of 0.21 drag d²/(5 μcold) and 0.8 ρ₀ c d²/(7 k), times the refinement factor. Reproduce the requested call boundaries too.

## Where the liquid goes

[MemoryRig](../../engine/core/src/main/java/org/gastronomica/MemoryRig.java) connects every accessible cell through a synthetic ideal manifold to a separate 32 mm square horizontal collector, initially dry, 6 mm below the guide. It distributes uniformly across a 4 × 16 mm inlet along the left rim. The apparatus fixes inlet geometry. It does not specify the evolving depth distribution. The 3D view places the tray at x=32…64, y=−6…26, z=−6 mm relative to the initial cube corner. No connecting stream is simulated.

Advance the body, transfer, then advance the tray for each split (normally ≤0.25 s). With H the cell centre elevation above tray floor, transfer zero if H ≤ peak inlet depth. Otherwise the fraction of currently mobile inventory withdrawn is

    1 − exp[−λ ρ g (H − mean inlet depth) Δt],  λ = 2.5×10⁻⁵ Pa⁻¹ s⁻¹.

λ = 0 seals the outlet. λ is a chosen conductance per unit mobile mass. No intrinsic permeability, internal routing, natural detachment, osmotic effects, capillary barrier or valve opening pressure has been measured. The exponential removal step is exact only for frozen head and availability. Thermal transport carries 60000 + 1000 T°C J/kg, including the phase offset. The source loses exactly that enthalpy and the associated mass and potential energy. Reject flooding of the port above contributing heads and negative head dissipation. The residual gravitational fall goes to an external bath. No momentum storage, surface energy or associated heating is represented.

Label the original lower and upper halves separately. A cell straddling the midplane is split by reference volume assuming uniform contents. Admission mixes origins across the inlet. Adjacent columns exchange the two tracers and thermal inventory by donor composition. Interpret fractions only. The viscous shallow-layer solver uses 1 Pa s viscosity, the same 900 kg/m³ and heat capacity, a 100 W/(m² K) basal exchange coefficient and the same bath schedule. Its [equation, verification and counterexamples](film/README.md) explain why a mass balance does not qualify a contact line. The collector is closed at its edges. **Its contents are kept liquid even below the donor transition.** No model for nucleation in the receiver, reabsorption, evaporation or return path is available. The pool is a calculated gravity current in a separate vessel, not freely melting butter beside a block.

Measure total energy from initial thermal, elastic and gravitational datums. Sum body thermal and elastic energy, body gravity change, tray enthalpy, tray gravitational energy relative to the guide, drag, link and tray dissipation, then subtract applied work and both net supplied heats. Exported enthalpy is internal to this sum. No duplication as input. Failed coupled steps restore both subsystems. See [independent transfer arithmetic](film/HandoffCheck.java) and [independent full-record readback](oracle/decode.md).
