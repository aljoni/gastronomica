# From a guide to four accessible sides

[Question and prior criteria](Plan.md) · [Results and failures](Verification.md) · [Constitutive control](../lipids-xiv/Model.md) · [Mechanical derivation](../lipids-xiii/Model.md) · [Evidence and proposed tests](evidence/Evidence.md)

This is an intentionally constrained numerical apparatus. It tests how geometry and local supply change delivery to a common plate. All parameters below are **synthetic inputs** inherited or varied for comparison. They have no independently measured uncertainty for this apparatus. No calibrated permeability, capillary entry pressure, melting rate or optical law enters the calculation. Ingredient and appliance names do not select equations.

## Coordinates, loads and stored energy

Use SI units with temperatures displayed in °C. [IslandBody](../../engine/core/src/main/java/org/gastronomica/IslandBody.java) retains the three-dimensional, eight-point trilinear elements, ordered equilibrium spectrum, compressible elastic energy and signed axial set from the linked controls. At t = 0 a 20 mm cube occupies x,y,z = 0…20 mm. Its unstressed mass is 7.2 g at 15 °C. The base stays at z = 0. Vertical displacements above it are free. There is one planar degree of freedom d. The x displacement of node i is (2i/n − 1)d and y follows the same law. The footprint is [−d, 20 mm + d]². Project horizontal forces onto this mode and divide by drag times the sum of reference nodal volumes weighted by squared mode components. This permits centred widening and narrowing. There is no rotation, translation, overhang, shear of the base or independent side buckling. The Press comparison integrates 30 Pa normal traction on the eastern half of the reference top. Where the centre cuts a linear element, integrate the two basis functions over the half face.

For reference mass M = 900 V with V in m³, melt coordinate f and withdrawal coordinate w, enforce 0 ≤ w ≤ f ≤ 1.

    matrix = 0.8 M              crystalline = 0.2 M (1 − f)
    available = 0.2 M (f − w)  exported = 0.2 M w
    H = M [1000 (1 − 0.2 w) (T − 15) + 15000 (f − w)] J

An initial 1.44 g is phase active. In the undeformed equilibrium model the spectrum runs from 20 to 30 °C. At finite strain solve the elastic and thermal balance with the XIV equilibrium condition and remaining interval [w,1]. Cooling cannot replace exports. Shear coefficient 1600 − 1550 f Pa, volumetric ratio 3, evolving stress-free map diag(exp(p/2),exp(p/2),exp(−p)), signed overstress yield 200 − 180 f Pa, viscosity 30000 Pa s, exterior drag 1.6 × 10⁷ N s/m⁴. Set dissipates internally and drag externally. A minimum volume constraint and positive Jacobian checks reject geometries outside the model. The remaining matrix can have voids. No water, vapour, momentum inventory, pore-pressure field or damage kinetics are represented.

The plate spans −20…40 mm along both axes. For tangential acceleration a set gₙ = √(9.81² − |a|²) and specific potential φ = gₙ z − a·(x,y). Changes in orientation book signed potential changes at fixed mass and shape. These are quasi-static steps with no rotational inertia. Both axes are accessible in Core. The interactive turns use aₓ = 9.81 sin θ.

## One split of the shared apparatus

[IslandRig](../../engine/core/src/main/java/org/gastronomica/IslandRig.java) advances both clocks, checks the transaction and restores the previous state on failure.

1. Compute tensor-product overlap weights of each basal patch with the plate. Hold these weights and plate temperatures during body substeps. Use each weighted temperature across conductance 100 W/(m² K) in series with a half-cell of conductivity 2 W/(m K). Use current contact area for the former, reference grid for the latter. The Contact control holds the contact factor at reference area. Debit the same weights. This is conservative with a spatial lag during deformation.
2. Update the cut areas and any displaced liquid. Test simultaneous supply from the new configuration. Introduce enthalpy and labels at the new receiving sites.
3. Advance the depth-averaged film including deposition, thermal exchange over open areas and optional equilibrium phase change.
4. Apply opposite contact exchanges to a square insulating-edge sheet with side pitch Δ = 0.060/m, thickness 2 mm, conductivity 8 W/(m K) and **total** heat capacity 12 J/K. Each cell starts at 15 °C. In-plane neighbour conductance is 0.016 W/K. Thermal coupling to the bath is 0.6[1 + b(x − 0.010)/0.030]/(m × m) W/K per cell, where m is the axis count and |b| ≤ 1. Coupling to 15 °C surroundings is 0.02/(m × m) W/K. Explicit substeps limit the worst sum of linear rates times substep to 0.8. A compensation control separately supplies the film's net debit locally. Bath temperature is an intervention. Heater energy and plate temperature are results. Neither an incident flame power nor a circular rim is inferred.

### Eligibility and delivery

CLOSED admits nothing. EAST tests the positive x face alone. OPEN and LIMITED examine the same four straight families of routes, with no sequential preference. In each horizontal row at each material height, look inward up to 5 mm of reference distance from a permitted side. Stop at zero available mass. The fractional reference band overlap wᵦ weights conductance. A partially sampled cell remains well mixed and can eventually drain completely. Corner cells can contribute to two sides. There is no in-transit storage or resistance network.

For mobile donor mass L, tangential fraction bᵣ overlapping an adjacent accessible plate row, open area A, open centroid c and total depth h, compute simultaneously

    D = φ_donor − (gₙ h − a·c)                            [J/kg]
    q = L wᵦ bᵣ [1 − exp(−λ ρ D Δt r²)]                   [kg] if D > 0

Use ρ = 900 kg/m³, λ = 2.5 × 10⁻⁵ Pa⁻¹ s⁻¹ multiplied by 0…4. This relaxation law uses gravitational head and receiving backwater. It is a hypothesis about accessibility, without Darcy calibration. OPEN uses r = 1. LIMITED uses the smallest mobile share of initial active mass along that path. For each destination scale all demands by the lesser of one and min(ρ A D / gₙ) divided by their sum. The lowest eligible head can throttle other donors. Debit each source once and distribute the actual withdrawn parcel in those proportions. Reject excess, uphill transfers and unfunded potential changes. Columns receive 60000 + 1000 T J/kg and labels for the volume originally below or above z = 10 mm. An element crossing the dividing plane is internally mixed. The first event time is the end of the first positive split. Release in a snapshot averages only the last split.

### Contact with occupied columns

[IslandFilm](../../engine/core/src/main/java/org/gastronomica/IslandFilm.java) removes covered area analytically. For axis coverages u,v the open fraction is 1 − uv. Use its first moments for potential. No flow beneath the body, suction or adhesion. Optional excluded patch x = 30…40, y = 10…20 mm blocks the film, leaving the plate thermally connected. The outside is a no-flow numerical boundary.

On expansion, keep the ratio of new to old open area from each mobile column, transferring the rest with heat and origins to outward face neighbours. Divide it in proportion to Δu(v₁+v₀) and Δv(u₁+u₀), a symmetric corner rule. No remote search for free space. Retreat allows the same inventory to occupy the newly open part of its column. The potential change is signed work by an external wall actuator. **There is no reciprocal film traction on the body.** Any positive frozen inventory in a touching column holds the whole planar mode fixed in both directions for the next split. This conservative obstruction assumption can overconstrain recovery and is sensitive to traces of immobilised material. No molecular pinning is implied. Reject unresolved frozen collisions, movement beyond half a pitch, blocked destinations, inadmissible residues and depths over 10 mm.

### Horizontal motion and cooling

Use the [XIV inclined flow law](../lipids-xiv/film/README.md) on open neighbours. The donor is on the higher total potential side. Use the difference of actual column potentials over the **nominal pitch**, multiplying flux by min(common open face fraction, open fraction on either side). This stabilises shrinking volumes and adds grid-dependent resistance. For donor mobile depth u, v = max(0,u − max(0,hᵢ−hⱼ)), the secant factor is (u+v)(u²+v²)/4. For concurrent downhill advection and decreasing depth use u³ for the tangential term. Transfer the upstream mobile fractions and enthalpy. Bound Δt ρ H²(gₙ H + 4 Δ max|aᵢ|)/(3 μ Δ²) by 0.2 using maximum depth H. Viscosity μ is 1 Pa s scaled by 0.5…2. No extrapolation of measured oil properties. There is no physical front criterion. Subnormal demands are counted and stay with the donor where admissible.

Use equal phase densities and c = 1000 J/(kg K). The layer has a single equilibrium transition at 20 °C, latent heat 75 kJ/kg and contact 100 W/(m² K). Frozen labels stay local. Mass changing phase takes the origin shares of the outgoing phase. The held-liquid control suppresses freezing. After discharge the body spectrum is no longer available. A frozen bed alters head, transport, plate exchange and the footprint constraint. Kinetics, polymorphs and mechanical reconstruction remain unresolved.

## Closure and continuation

The signed energy residual in J is

    body thermal + elastic + change of body potential + drag loss
    + film enthalpy + film potential + film dissipation + link loss
    + plate thermal change − top work − net external heat − tilt work − wall work.

Account for the finite quadratic change of column potential in film dissipation. Link loss equals exported potential less receiving potential increment. No interfacial energy is represented. Plastic heating is internal. The diagnostic heat removed with parcels must not be subtracted again from the combined account.

Save the entire binary state for both arms at observations, including displacements, ordered withdrawals, phase, signed set, enthalpies, per-phase origins, plate temperatures, orientation, ledgers, clocks and latest release map. Restore with version, size, checksum and invariant checks. A .gisle plan reruns the solver. A .gisland recording carries restart states. A camera, rendered surface or CSV is insufficient for continuation. This distinction protects against the face-flux information loss seen in XI. Changing observation spacing can change substep partitioning. Changing display frame rate never changes the calculation.
