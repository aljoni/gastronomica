# Lipids VI · Which coordinates follow the specimen?

## Scope and choices

The [previous parameter register](../lipids-v/Formulation.md) fixes the carrier, initial mask, equations of state, densities, conductances, warm exposure variable, ambient temperatures and 150-minute support switch. This study retains them unless explicitly varied. It asks what follows when one admissible mechanical mode couples to those inventories. All measurements in the evidence files retain their original materials and protocols. No release or strain curve has been calibrated to a roast.

[Shehadeh et al.](https://arxiv.org/abs/1908.10787) examine two-dimensional saturated poroelastic cooking with swelling. Their work motivates a distinction between solid motion and flux relative to it. The current fixture has vented void and an imposed relaxed-volume driver. It does not use their swelling law. [Double-sided cooking experiments and modelling](https://www.sciencedirect.com/science/article/pii/S0260877421000236) address contact, deformation and moisture in a different heat source and geometry. Core temperature and weight data alone leave local trajectories uncertain.

A material grid attaches dry stocks and processing history to reference regions and transports liquids relative to them. A fixed laboratory grid would need a conservative moving-interface treatment for even uniform shortening. A body-fitted moving grid permits exact transport of the mesh under this affine hypothesis. It would need quality controls and remapping at large strains. Particle motion could follow dispersed material but would require independent evidence for separation and care with attribution smoothing. No general engine commitment follows from this constrained experiment.

## Mechanics

Let X be a reference position relative to the centre of the base and x=FX its current position. F=diag(√J,√J,1). The constraint permits only −1 < e=J−1 ≤ 0. Every cell of reference volume v has volume Jv. Dry mass moves with it. The density of any constituent per current bulk volume is m/(Jv). Intrinsic phase densities remain fixed. Physical void fraction is 1−(mDry/ρDry+V)/(Jv), for actual liquid volume V. The pressure reference R below can be exceeded elastically. The physical volume cannot.

For mean exposure ᾱ, take a hypothetical free strain e₀=−γ ᾱ. The support and specimen energy summed over n equal cells, plus both well stores, is

    U(e) = nv [ B(e−e₀)² + S e² ] / 2
         + Σᵢ Kᵢ [ Vᵢ−Rᵢ(e) ]₊² / (2 V₀ᵢ)
         + Σw K_w V_w² / (2 V₀w)
    Rᵢ(e) = V₀ᵢ (1−0.12 αᵢ) + v e
    pᵢ = ∂U/∂Vᵢ = Kᵢ [Vᵢ−Rᵢ]₊ / V₀ᵢ

The 0.12 term is an imposed microscopic accommodation change at fixed external dimensions. The v e term couples the constrained external motion to that accommodation. Both can be driven by the same exposure. Their separate physical magnitudes are unknown. Do not fit both from the same bulk shrinkage. All K, B and S are in Pa, volumes in m³, work in J. V₀ᵢ is the initial total liquid volume. Total V includes retained liquid. Mobile shares alone contribute to the conductances.

[AffineSupport](../../engine/core/src/main/java/org/gastronomica/AffineSupport.java) minimises this convex scalar energy. The interior balance is B(e−e₀)+Se−mean(p)=0. At e=0 a nonpositive derivative permits a reaction from the upper stop. A piecewise linear tangent solves the active set to 10⁻⁸ Pa absolute residual, with at most 64 iterations. The water and lipid pressures here are common. The pressure term opposes contraction. For one fully active store at original relaxed charge the closed solution is e=B e₀/(B+S+Kv/V₀). With excess storage the pressure term vanishes. Unit tests cover both limits, mixed active sets, the stop, negative capacity and inverted volumes. An independent bisection uses the saved three-dimensional cells, including the pressure-free branch.

### Per-step work and heat

1. Advance sensible heat and the finite plate at the previous geometry. Under F the horizontal internal area and distance both scale by √J, so their ratio cancels. Vertical conductance scales by J. For side convection use √J times the old area and √J times the old material half-path. Top and basal areas scale by J with unchanged depth. While supported the full footprint contacts the plate with the inherited phenomenological coefficient. At 9000 s the support is removed by prescription. A reported projected area after removal does not imply continuing contact.
2. At fixed geometry and stock, advance the inherited transformation and liquid accessibility. The externally supplied work is the change in total U with the new α and e₀. This exercise cannot identify the biological energy source. Structural state supplies no extra sensible heat.
3. Simultaneously transfer mobile portions, their donor enthalpy and passive origins using [SharedPores](../../engine/core/src/main/java/org/gastronomica/SharedPores.java). Scale vertical specimen conductances including the basal faces by J. Well and collector conductances are independent apparatus properties. Hydraulic loss is the decrease of U at that geometry. Refuse an overfilled cell even before subsequent relaxation.
4. Minimise U at fixed post-transfer inventories. Debit the drop into the mechanical bath. A negative drop larger than 10⁻¹³ J in magnitude is refused. Signed roundoff is retained. Check packing again. No liquid crosses a cell boundary just because its reference region moves. This Lagrangian material update needs no interpolation or mesh remap. The split order is a numerical choice, tested by halving the step.

The spring energy is already part of U. The carrier's inherited net_pore_work_J equals applied_J minus spring_J. It must never be added to applied_J. loss_J includes both hydraulic and relaxation losses. Elastic energy plus these losses equals applied_J. Sensible energy includes plate, wells and exported liquid relative to 0 °C. All specimen and apparatus stocks retain their separate heat and origin balances. The existing 10⁻¹¹ kg, 10⁻⁶ J thermal and 10⁻⁹ J mechanical refusal thresholds remain.

## New input register

| Quantity | Design values and units | Interpretation and uncertainty |
|---|---|---|
| B | 100 kPa | Hypothetical effective stiffness of the one allowed mode, no measured modulus. Sets pressure-to-strain scale with K. |
| S | 0 or 300 kPa | Additional support, selected as a 3B contrast. Fixed controls impose e=0. No unknown support work. |
| γ | 0, 0.0125, 0.025, 0.04 or rejected 0.15 | Dimensionless free volume strain per unit ᾱ. Test magnitudes span weak drive, stronger drive and explicit loss of admissibility. No mapping to protein conversion. |
| v e | unit coupling coefficient | Entire external volume change assigned to relaxed storage. Counterfactual controls hold either thermal or hydraulic geometry fixed at reference independently. |
| Aperture | 20 mm central reference cube | The same material region on all grids. Its current width and length are 20√J mm. Its thickness is 20 mm. The two endpoints are not an identical fixed laboratory probe. |
| Specimen | 768, 6144, 20736 cells | Subdivide fixed initial masks. Axial variant quarters z conductance. No measured fibre map. Constant thickness and no shear. |
| West collector | 0, 10, 50 or 100% | Permanent multiplier from the selected pre-lift sample. No calibrated valve position. The inherited restricted option is instead a temporary 2% gate. |
| Numerics | 4, 2, 1 or 0.5 s | Solver steps. Five-minute display samples, independent minute traces plus crossing. Preserve full states at display boundaries for Moving. Calculations use Java double. |

The stronger 0.15 configuration is an intentionally out-of-domain challenge. No clamp, extrapolation or automatic time-step reduction is used. A rejected step cannot be saved or returned as a solved state. The tabulated min_void_current is the running minimum at accepted states. The instantaneous displayed minimum is void_min. The older carrier min_void uses its reference limit.

## Evidence and validation requirements

[Bouhrara et al.](https://pubmed.ncbi.nlm.nih.gov/22462532/) combined image registration with MRI during heating from 20 to 75 °C. Temperature affects the proton signal and local deformations complicate interpretation. Their [registration study](https://pubmed.ncbi.nlm.nih.gov/22133287/) supports paired landmarks. The [conference methods](https://digicomst.ie/wp-content/uploads/2020/05/2012_02_06.pdf) describe two axially oriented 50 mm diameter, 60 mm long specimens heated at 0.63 °C/min. Do not transfer those boundary conditions to a rectangular air-heated specimen. [Vaskoska et al.](https://www.mdpi.com/2304-8158/9/9/1289) distinguished transverse and longitudinal change by muscle, conditioning and temperature. At 50 °C the 18–22% transverse area change in the [preceding extraction B21](../lipids-v/Evidence.md) greatly exceeds the footprint changes in this already-warm fixture. Different starting states, directions and protocols preclude a quantitative validation. The present fixed-height assumption is a mechanical constraint, not an observation.

First calibrate a compliant porous coupon with known void and free displacement. Measure imposed displacement, recovery, total reaction, opposite-face temperatures, well hold-up and phase-resolved collection with independent apparatus compliance. Vary support stiffness and repeat under drained and closed conditions. Hold out a reversed load and a different support. For intact specimens use synchronized orthogonal silhouettes, internal fiducials where available, specimen and receiver balances, muscle and fibre orientation, conditioning, paired temperature probes and independent vapour measurements. Record uncertainty in specimen dimensions and gauge offsets. Test whether a scalar F can explain the landmark displacements before attributing residuals to local permeability or anisotropic mechanics. A real roasting support may lose local contact, change gap resistance or allow vertical deformation. None is prescribed as an aesthetic effect here.
