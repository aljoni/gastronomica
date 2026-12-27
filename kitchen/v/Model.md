# Mechanical and transport model for a material in a round cup

## Why rings?

A single column makes the whole section share each depth, separation plane and wall history. An exposed wall can vent material right at the axis. Adding more axial cells cannot test that assumption. Keeping independent columns would separate the wall but give zero radial flux. We retain labelled material columns and connect their overlapping faces. This gives a test of wall localisation, area changes and transfer without a three-dimensional mesh or a guessed surface profile. The study compares one column, fixed annuli, deforming annuli, and suppressed radial exchange on the **same** input. See [mechanism comparisons](reference/attribution.csv).

[Coupled transport and large deformation in bread](https://doi.org/10.1002/aic.10518) motivates two-way geometry and transport effects. [Cup-bread transport in an axisymmetric domain](https://doi.org/10.1007/s44522-026-00012-5) provides a precedent for the geometric reduction. Neither supplies the laws of a separating egg batter. [Phase III](../iii/Model.md) and [Phase IV](../iv/Model.md) describe the inherited phase equilibrium, mixture conventions, setting, transport and damage calculations. See also the [evidence review](../iv/Evidence.md) for the large range of permeabilities in different baked materials.

The new [Core body](../../engine/core/src/main/java/org/gastronomica/AnnularBody.java) takes an already prepared mixture, round vessel, metal temperature, resolution, initial gas fraction, network, transport, sorption, failure and coupling laws. No culinary names or schedules enter the operators. [SpatialStudy](SpatialStudy.java) supplies them at the application boundary. This formulation requires an initially homogeneous, unfrozen preparation with positive dry and gas inventories and a permanently covered base. Axisymmetry and material labels prohibit azimuthal cracks, overturning and mixing of dry matrix between rings. The shape cannot leave the bore sideways.

## Material coordinates and split step

With radius R, bore area A and n rings, the initial interfaces are iR/n. Ring i (counted from zero) has an initial area fraction fᵢ = (2i+1)/n². Allocate the same fraction of the material inventory and reference volume to that ring. Divide its dry skeleton into m persistent layers. Reaction history, gas and liquid, stress, fracture work and state travel with those labels. For current area Aᵢ the height increment is current cell volume divided by Aᵢ. Consecutive radii obey r²ᵢ₊₁ = r²ᵢ + Aᵢ/π. Equivalent depth is Σ Aᵢ hᵢ / A for ring heights hᵢ, including their planar openings.

Each trial step runs on an independent branch. The caller receives the replacement only after successful completion and balance checks. SI units apply, including kelvin for gas laws and seconds for time.

1. Freeze the old face geometry. Exchange heat, liquid water, dry air and steam across adjacent rings.
2. Apply the existing axial implicit heat and liquid predictors, gas transport, local phase and stress closure, setting and damage to each ring with the new inventories. The inherited [failure law](../../engine/core/src/main/java/org/gastronomica/Cavities.java) compares releasable tensile energy with the cost of cleavage or peeling. A broken band gains one compliant opening site. Only the outer ring touches the wall. The wall can release by height band. Release disables thermal contact there and provides a gas path. It does not make an explicit radial clearance.
3. Equilibrate the finite metal node and solve a shared area constraint at fixed new cell volumes. Pay for changed distortion energy from sensible heat. Recompute local pressure by the ideal mixture law at fixed gas volume. Updated thicknesses, contact, slit exposure, overlap and radial distances affect the following step.

This is a sequential, generally first-order coupling. Slit geometry for the radial pass and ledges is from the start of the step. Axial coefficients see the transferred state. There is no simultaneous equilibrium iteration.

## Overlap and resistance

[RingExchange](../../engine/core/src/main/java/org/gastronomica/RingExchange.java) sweeps the interfaces outward and back, half a step per pass. At each interface it processes overlaps from bottom to top. This does not undo the within-face ordering. With d the overlap length, the cylindrical face area is 2πrd. Subtract the union of both open slit intervals for solid/liquid conduction. Use each cell's remaining matrix volume after deducting its resolved slit. The gas calculation uses the whole overlap, including openings, with the inherited porous resistance factors. No zero-resistance connection is inferred from coincident gaps.

For a difference of potentials u and v, positive storages C and D, conductance H and duration t the amount sent left to right is

~~~text
b = 1/C + 1/D
transfer = (u − v) [1 − exp(−b H t)] / b
~~~

This solves the isolated linear two-storage problem exactly at frozen coefficients. Use expm1 for small arguments. H is face area divided by the sum of two half-width resistances. Distances are measured between radial midpoints, a local planar approximation. The [rigid-cylinder test](Benchmark.md) checks the continuum limit. It does not settle moving partial overlaps.

* Heat uses temperature, cell heat capacities in J/K and conductivities in W/(m K). Liquid uses water mass per dry mass, dry storage in kg and diffusivity times dry density. Contact between rings is assumed wherever matrix faces overlap.
* Pressure exchange uses gas volume divided by absolute temperature as storage. The transported quantity is the sum of species masses times their specific gas constants, proportional to total moles. Conductance uses mean pressure divided by mean absolute temperature, permeability divided by gas viscosity and the inherited squared void-fraction factors. Upwind composition partitions the advective flux.
* Counterdiffusion uses dry-air mole fraction after advection with the new molar inventories in the same scaled units. Diffusivity is reduced by the void fraction to power 1.5. Opposite molar flows can have unequal masses. Donor enthalpies accompany all transfers. The receivers solve for temperature at their new inventories and recompute pressure. A zero radial scale eliminates this pass. Traffic totals integrate absolute pair exchanges, so repeated passages count repeatedly.
* Above the shorter neighbour, exposed matrix ledges exchange heat and moisture with ambient air. At the rim the original side rule applies. A cell's recorded free area includes its share of the top. Side contact excludes the base. The base always exchanges over Aᵢ. Local basal heat paths include the changing half-cell thickness. External metal area, capacity and total rack conductance are apportioned by initial fᵢ. The interim metal temperatures mix by their heat capacities after each step. The chamber supplies a one-way forcing.

## Compliant separation

Let x be gas volume divided by reference condensed volume and x₀ the void ratio when a plane breaks. A slit has thickness g = max(0,x−x₀) times that reference volume divided by the current area. It occupies part of the existing gas space. Closing the gap leaves the damage and the fracture energy intact. The wall and the interior have distinct histories.

[Unilateral contact theory](https://cmet.yastrebov.fr/Lectures/Yastrebov_NMCM_Wiley_ISTE.pdf#page=143) distinguishes clearance from a compressive reaction. Here a positive part enforces a nonnegative aperture only. The two faces have no independent displacement or contact traction unknown. There is no inertial mode. In [PoreBalance](../../engine/core/src/main/java/org/gastronomica/PoreBalance.java) an optional pressure in Pa resists changes of open aperture,

~~~text
p_extra = K τ [max(0,x_new−x₀) − max(0,x_old−x₀)] / Δt
~~~

K is the cell's current network tangent in Pa. The term adds a positive tangent on the open branch. Its product with the gas volume increment is nonnegative because the positive part is monotone. For always-open linear relaxation under constant forcing the remaining error ratio is τ/(τ+Δt). This provides a [scalar reference test](../../engine/core/src/test/java/org/gastronomica/AnnularBodyTest.java). The 1 s time is an explicit hypothesis. It is independent of the original bulk viscosity.

The zero-width liquid switch is particularly sensitive to a tiny opening. Alternatives are permanent severance, immediate recovery at closure, and a residual liquid bridge. The last multiplies local liquid conductance by max(0,1−g/L)² for L = 0.1 mm. This continuous taper is a hypothetical loss of conducting area. It controls both half-links of the cell. It neither heals the matrix nor resolves liquid menisci, capillary pressure or an evolving film thickness. The length and exponent have no batter calibration.

The additional outlet experiment scales 50/s by the fraction of the slit edge directly exposed above neighbouring material or the rim. Use the sum of exposed lengths weighted by face radii divided by total radius-weighted aperture. Omit this extra route if the wall law already supplies one. The reference retains the old wall outlet without this addition. Both hypotheses leave an unresolved choice of flow resistance and gas connectivity. The [overlap audit](Overlap.md) checks the consequence.

## Area constraint and mechanical work

Let V₀ be total admission volume and Vᵢ the new ring volume. A hypothetical isotropic stretch suggests a free area ratio qᵢ = (Vᵢ/(fᵢ V₀))^(2/3). The actual area ratio aᵢ = Aᵢ/(A fᵢ) must stay positive and satisfy Σ fᵢ aᵢ = 1. Each ring has one area for its full height. Minimise a convex distortion energy plus a rate penalty,

~~~text
yᵢ = aᵢ / qᵢ
U = G V₀ Σ fᵢ (yᵢ − 1 − ln yᵢ)
rate penalty = η V₀ Σ fᵢ (aᵢ − aᵢ_old)² / (2 Δt)
G (1/qᵢ − 1/aᵢ) + η (aᵢ − aᵢ_old) / Δt + λ = 0
~~~

The energy is zero at free area, locally quadratic and grows without bound on compression to zero. Bracket the shared reaction λ from the old areas, use the positive quadratic root per ring and solve the area constraint by bisection. For zero G hold the areas fixed. The single-ring path bypasses the radial solve. The control with U proportional to (aᵢ−qᵢ)²/2 allows finite energy at zero area. Its two failures remain in [step records](reference/steps.csv). No height cap is applied.

G = 500 Pa and η = 10,000 Pa s specify an exploratory distortion scale and 20 s time scale. They are separate from local temperature-dependent axial setting. No measurement identifies these values. The multiplier is a generalised reaction with pressure units. It is not a measured wall traction. Adjacent rings share volume constraints and exchange area through this reaction. They can slip vertically without a resolved tangential force, bending resistance or tissue spanning the step.

At fixed bore the constraint does no net work. Include U once in total storage. At each area step shift all material temperatures by (U_old−U_new)/Σ heat capacities. Reject a correction of magnitude 0.05 K or more. This split pays the net distortion cost without feeding its conjugate pressure back into the local phase equation. The next step re-evaluates equilibrium. This is a global energy closure with an approximate spatial distribution. The radial rate loss η V₀ Σ fᵢ Δaᵢ²/Δt and the aperture and axial viscous losses remain internal. Report them separately from the inherited end-point pressure quadrature defect. Shape loss is included in total dissipation. Do not subtract those terms again.

The external mass residual is initial stock plus imports less exports and final inventory. The energy residual is initial energy plus net boundary heat and incoming enthalpy less outgoing enthalpy, atmospheric work and final storage. The latter includes metal, matrix, gas, spring, interface and distortion energies. Within a ring, internal transfers adjust the component's reference ledger. The whole-body initial stocks remain fixed. [audit.py](audit.py) reconstructs sampled balances, state and geometry. A closed balance cannot detect a wrong boundary coefficient. A separate test isolates subdivision of the rack coupling.

No gravity, inertia, moving liquid pool, surface tension, pressure-driven tearing across multiple rings, contact with a newly exposed bottom or dry crust chemistry is resolved. The dispersed-pore warning at 74% is a geometric diagnostic inherited from earlier work, with no claim of a universal critical fraction. Even an exactly conserved opening may be physically unsupported.
