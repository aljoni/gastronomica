# From a blade path to a new thermal history

A parcel carries a column of food through the pan. As the blade passes underneath, its distance from the pan can increase. A parcel may settle on the opposite face, changing which of its existing layers receives heat. Separating two neighbours opens more area to air and weakens their heat link. The next mechanical pass encounters material with different dimensions and consistency.

This is a **reduced-order numerical experiment**. We prescribe the utensil trajectory, solve approximate positional constraints and integrate heat, moisture and reactions. The mechanics do not predict blade force, pressure, microscopic damage or free-surface flow. Read the [evidence review](science/Literature.md) for published measurements, the [study plan](Plan.md) for method selection and the [findings](Findings.md) for failed comparisons and numerical sensitivities.

## Architecture and scope

| Owner | Responsibility |
|---|---|
| [Study](Study.java) | Builds the two material assemblies, prescribes the environment and blade motion, records histories and reads replay input. Food names select fixtures here. |
| [MovingBed](../engine/core/src/main/java/org/gastronomica/MovingBed.java) | Owns parcel positions, the bond graph, orientation, contacts and lateral heat transfer. Receives material state, geometry and constitutive switches. No ingredient ID selects a numerical rule. |
| [PorousFood](../engine/core/src/main/java/org/gastronomica/PorousFood.java) and [PorousSolver](../engine/core/src/main/java/org/gastronomica/PorousSolver.java) | Retain through-depth finite volumes, species inventories, heat and water transport, peak temperature, reactions and changing geometry for each parcel. |
| [PanPool](../engine/core/src/main/java/org/gastronomica/PanPool.java) | Advances a shared receiver once per thermal interval. A package-private entry point accepts one orientation per patch and one array of lateral powers per column. |
| [Channels](Channels.java) | Repeats thermal solves along a reference path with selected couplings disabled. |
| [Viewer](view.py) and [renderer](film/Art.md) | Read recorded files. No rendering clock, interpolation or cosmetic geometry can alter the calculations. |

The [earlier fragmentation proposal](../engine/docs/fragments.md) distinguished spreading, grinding damage and compaction. This study addresses changes in arrangement and connectivity of an already discretised bed. It does not cut an intact parent specimen, model different grinder plates or simulate a compacted patty. The egg fixture begins as a contiguous, shallow array of unbonded parcels. It lacks a liquid pressure solve and the horizontal molecular exchange that would erase initial material boundaries. Bulk `STIR` and `GRIND` would change internal mixture proxies without tracking those boundaries. They are deliberately absent.

The Lagrangian representation keeps identity, heterogeneous composition and previous thermal doses while changing neighbours. A continuum stress solver, material points or particle hydrodynamics would require resolving additional scales and specifying unmeasured constitutive behaviour. The choice of constraints is motivated by tractability and testable balances. It is not evidence that a tensile particle model is a constitutive law for heated egg.

## State, units and preparation

Core uses metres, seconds, kilograms, watts and joules. Temperatures are in °C, with absolute temperature in thermodynamic expressions. Every parcel has a fixed zero-based ID and a slab of material-coordinate cells. Orientation maps world layer `k` to material index `k` or `L−1−k` for `L` layers. Swapping orientation changes boundary assignment, drainage direction, lateral overlap and which layer is observed. There is no copying, averaging or resetting of food state at a turn. The same applies to creating or breaking a graph edge.

For integer site indices i and j the dimensionless planar coordinates are x = i + j/2 and z = √3 j/2. Retain sites within a circle of radius seven site spacings, yielding N = 187 parcels. The nine-spacing variant has N = 301. Multiply by the initial pitch p. Given face area A and column depth H, the nominal regular-hexagon geometry is

```text
A₀ = 0.017 / N                     H₀ = initial mass / (1,030 × 0.017)
p  = √(2 A / √3)                   perimeter = 2 √3 p
```

The geometry uses the same assumed 1,030 kg/m³ bulk density for both fixtures. The loose meat bed has no independently measured packing fraction. Individual cells start at 8 °C with equal thickness in each column. The food mass is equally allocated between columns. The [ingredient catalogue](../engine/core/src/main/resources/org/gastronomica/ingredients.tsv) supplies the following materials.

* **Mince** uses beef, a pure lipid carrying the catalogue beef melting temperature, and 0.002 kg glucose per kg mixture. To obtain 15% total fat with a 4.9% fat beef base, the mean added lipid fraction is `(0.15 − 0.049 × 0.998)/(1 − 0.049)`. Multiply this fraction by each site's weight divided by mean weight. The weight is `0.15 + U + 0.35 cos²(0.7x + z)`, using Java Random seed 19383 and one uniform draw U per site in j-major order. Beef fills the remainder. The weights create reproducible heterogeneity with no claim about real adipose correlation lengths. Each parcel starts uniform through depth.
* **Whole egg** uses the unmodified 75.3% water, 12.5% protein, 10% fat catalogue material. The balance consists of glucose, minerals and other solids. Beating is an initial homogenisation assumption. Entrained air and shell separation are outside the calculation.

The reference controls use a prescribed 170 °C plate for mince and 125 °C for egg. The fixture selects either an initially bonded scaffold or thermally enabled link formation, a moisture profile and a lipid outlet. The implementation can accept either constitutive choice independently of material names. The two fixtures by themselves do not establish generality across tissues.

## One accepted interval

1. Read or generate consecutive blade poses. Perform five 0.02 s mechanical steps per nominal 0.1 s thermal interval. The preceding accepted thermal state supplies pitch, consistency and network participation throughout those five steps.
2. At each substep, move directly engaged parcels, update gap and orientation, test connectivity and project planar constraints. Accumulate path length after projection.
3. Rebuild the nearby pair list. At the end pose calculate vertical overlap, supported footprints, boundary conditions and signed lateral heat powers. These end-pose contacts apply to the entire thermal interval. A very brief lift and return between samples can be missed.
4. Advance the shared receiver and solve each column with its own orientation and lateral forcing. Apply local transformations and update geometry. Refresh parcel mass, conductivity, pitch and state indices. Recheck connectivity, then compute graph components.
5. Record observations on the fixed 10 Hz clock. Boundary areas describe the interval just applied. Recorded radii and thicknesses include the resulting shrinkage. At t = 0 the geometry supplies both observations.

The short-range list includes pairs at planar distance ≤ pᵢ + pⱼ and all live bonds. It is cached between thermal updates, so very fast motion could miss an approaching pair during the substeps. The full pair scan and dense graph cost O(N²) time per rebuild and O(N²) storage. For E nearby pairs and L depth cells, the lateral sweep costs O(E L) and an implicit column iteration costs O(L). The current implementation bounds N at 1,024. This is an input guard, not a benchmark or suggested operating point. The in-place experimental advance assumes a single owner. Discard a failed trial. The existing transactional public pool interface remains separate.

## How a sweep changes the bed

### Blade motion and turnover

The blade leading edge is 64 mm wide, with a 38 mm ramp. Each programmed forward stroke covers 120 mm in 2 s with cosine easing `e(v) = [1 − cos(π clip(v,0,1))]/2`. The first stroke starts at 4 s. Subsequent headings advance by 2.399963229728653 radians, approximately the golden angle, with lateral offset `18 sin(1.5 × heading)` mm. The trajectory lifts to 140 mm, returns above the bed and descends before the next stroke. Only complete strokes including release are requested. [Study.tool](Study.java) defines the transitions. Recorded poses are the authoritative replay input.

Let b be the new edge centre, u its unit forward vector and r a parcel centre in the pan plane. Let a be the previous edge centre. A parcel engages when both pose clearances are exactly zero, the forward increment `s = (b−a)·u` is positive, `back = (b−r)·u` lies in [0, length] and the centre is strictly within the blade width. The rule checks projected centres and ignores friction against the blade's side or handle.

```text
entrained fraction  = (0.50 for scaffold, otherwise 0.28) + 0.22 × body
attempted shift     = u × s × entrained fraction
under-face gap      = 0.0015 + 0.0065 × back / length              m
slip increment      = s × (1 − entrained fraction)                 m
```

Here body is the mass-weighted [Core consistency index](../engine/docs/structure.md). It responds to aggregation, solid fat and other network contributions. Its use in entrainment and the numerical multipliers are **untuned modelling choices**, without measured friction or viscosity units. Heading changes in proportion to attempted travel times signed transverse offset divided by blade width and pitch. Heading can orient cosmetic detail. It does not rotate an anisotropic conductivity tensor.

At release, accumulated slip of at least π p / 2 toggles the face once. This is the path length of a half-turn on a circle of radius p / 2, used as a rolling surrogate. Slip uses attempted motion before neighbour corrections. A whole liquid column can turn in this approximation. No angular momentum, continuous roll, folding flow or partial overturn is resolved. Detached parcels fall from rest at 9.81 m/s² to zero gap, without rebound. Gravity acts only on this vertical coordinate. The velocity diagnostic is accumulated planar travel divided by the last thermal interval.

### Bonds and projection

The pair target separation R is the mean pitch. Initial scaffold links join neighbours closer than 1.02 R. Thereafter the strain test uses three-dimensional distance d between underside centres, including gap difference. If d exceeds `(1 + ε) R`, the junction tears permanently. This distance criterion can respond to lifting alone. The reference ε = 0.20 and alternatives 0.10 and 0.40 are sensitivity settings without a measured tensile-strength mapping.

For the thermal-network option, a previously unlinked and untorn pair can join within 1.02 R when both parcels have positive mean thermal network participation. The inherited [network approximation](../engine/docs/material-state.md) uses the positive solution of

```text
g = 1 − exp(−λ g)              for λ > 1, else g = 0
λ = (aggregated protein mass / 0.075 + gelatinised starch mass / 0.015) / cell mass
```

The calculation uses `MaterialState.thermalGel` and mass-averages g by parcel. It excludes the optional dry-decomposition correction used in other diagnostics. Positive participation in two different layers can create a link between columns. The [observed jump in connectivity](Findings.md) shows why this graph does not measure solid material.

Four alternating passes project neighbouring centres along their planar line of separation. At planar distance D, move them apart by a combined R−D when compressed. For stretched live links multiply the signed correction by `1 − exp(−9 S Δt)` per pass. S is one for the scaffold or the smaller mean network index for a forming bed. The 9 s⁻¹ relaxation scale and four passes are assumptions. Each parcel takes the other parcel's share of pair mass as its displacement weight. Pair correction therefore preserves the mass centre, except for subsequent external constraints. Constrain centres to pan radius 106 mm less half the current pitch. A lifted parcel still contributes to planar exclusion. There is no stacking. Alternation reduces order bias but does not eliminate it or guarantee nonpenetration.

Connected components use the lowest current member ID as representative. A representative can change upon splitting or joining. The persistent parcel ID remains the correct key for matching thermal histories. A severed pair can still conduct when touching. Damage cannot resolve a piece below one parcel or produce a new face within a depth cell.

## Coupled heat, water and structural change

### Heat transfer between parcels

For two columns let h be the height of their overlapping vertical interval, clipped at zero. Assume one shared hexagon side reduced for separation. Each side estimate is provisional. The shared-area cap prevents the summed area from exceeding either parcel's side budget.

```text
rawᵢⱼ   = h min(pᵢ,pⱼ) / √3 × clip((1.1 − D/R) / 0.1, 0, 1)
sideᵢ   = perimeterᵢ Hᵢ
loadᵢ   = Σⱼ rawᵢⱼ / sideᵢ
faceᵢⱼ  = rawᵢⱼ / max(1, loadᵢ, loadⱼ)
exposedᵢ = Aᵢ + max(0, sideᵢ − Σⱼ faceᵢⱼ)
```

For positive face area, sweep both columns' current layer intervals in world height order. With shared sub-height δ, widths represented by the two half-pitches and local conductivities k, the Fourier resistance approximation is

```text
G = (faceᵢⱼ δ / h) / (pᵢ / (2 kᵢ) + pⱼ / (2 kⱼ))      W/K
power into i = G (Tⱼ − Tᵢ)                            W
power into j = −power into i
```

Compute each exchange once. Hold the assembled powers fixed over the next implicit through-depth solve. Abort if any explicit lateral row reaches `Δt ΣG / C ≥ 0.45`, where C is cell heat capacity in J/K. This conservative engineering guard limits the explicit contribution. It does not prove convergence of the coupled, switching system. Lateral heat can cross a partially open gap under the assumed taper. There are no lateral water, lipid or solute fluxes between columns. Redistribution of those constituents occurs through advection with their owners, vertical water transport and release to the common receiver.

### Pan, air and moisture

* **Dry path.** Combine an assumed direct contact h₀ = 310 W/(m² K) and an air layer of conductivity 0.026 W/(m K) in series. Use `h = h₀ / (1 + h₀ gap / 0.026)`. The lower boundary has zero direct vapour transfer even while raised. A lifted piece can still heat across a gap. [Patty measurements](https://doi.org/10.1016/0260-8774%2885%2990002-0) supply scale context only. Pressure, local cookware cooling and conduction through the blade are absent.
* **Receiver path.** The [existing pan model](../engine/docs/pool.md) combines dry and wet conductances before applying half-cell resistance. Film volume comes from water and fat masses at nominal densities of 1,000 and 925 kg/m³. A 0.5 mm characteristic depth and 0.040 m² effective coverage area determine wet fraction, reduced linearly to zero as the gap reaches film depth. The receiver area scale differs from the 0.0353 m² disc used to bound motion. Water reaching the downward face enters the shared pan inventory. Upward drip exits the domain. Heat from the plate and ambient air, water evaporation, sensible enthalpy of incoming liquid and heat delivered to food update that well-mixed inventory. There is no separate butter charge in these trials.
* **Air path.** Apply the ratio exposed/A to the upper-face 10 W/(m² K) convection and 0.008 m/s vapour coefficients. Keep emissivity 0.9 on the upper face only. The air and radiative enclosure are at 22 °C. Food sees 1,200 Pa ambient vapour pressure. The receiver inherits a separate 50% relative humidity assumption. Folding side losses onto the upper cell can make that cell much cooler. Exposed area excludes the underside of raised food. The channel comparisons measure the influence of this approximation.
* **Inside each column.** The [porous model](../engine/docs/moisture.md) solves water mass and temperature together by backward Euler. The pressure potential for vapour allows evaporation and condensation without a separate stored gas mass. Steam vents at atmospheric saturation. Effective liquid diffusion at 60 °C is 10⁻⁹ m²/s with activation energy 25 kJ/mol and a 0–100 °C rate clamp. [Conductivity](../engine/docs/transport.md) uses constituent polynomials over 0–150 °C and a void correction. Air gaps between pieces are excluded from cell porosity. The mince moisture model transfers a muscle retention curve and permeability 3 × 10⁻¹⁷ m² to ground material. Egg uses the default sorption profile with zero pressure permeability. Its absence of pressure-driven drip is an input limitation.
* **Lipid loss.** The mince outlet uses the [inherited drainage assumption](../engine/docs/pool.md) of 0.00025 s⁻¹ at 2 mm. The effective escape rate is proportional to denatured fraction and inversely proportional to `z(H − z/2)` for distance z to the lower face. Only available molten, undispersed fat can drain. The outlet follows orientation. The egg outlet is disabled. Melting changes phase availability and consistency. The tissue and exudate energy models omit lipid fusion enthalpy.

### Reactions and geometry

The [series reaction](../engine/docs/structure.md) unfolds susceptible protein and then aggregates it using an analytical update at the accepted temperature and water availability. The shifted ovalbumin rate law is a proxy for both materials, with catalogue reference temperatures 60 °C in beef and 72 °C in whole egg. Susceptible proportions are 90% and 100% respectively. Both are assumptions. [ProteinProbe](science/ProteinProbe.java) isolates the inherited whole-egg kinetics. Motion acts through exposure, concentration and neighbouring contacts. These trials pass `Action.REST` to local structure evolution. There is no intra-cell shear enhancement of reaction rates or dispersion.

The [existing chemistry](../engine/docs/chemistry.md) runs on each cell's local temperature and composition. It tracks reclassified sugar-equivalent mass. The recorded browning cue is `1 − exp[−(250 m_Maillard + 35 m_caramel)/m_cell]`, before averaging by food mass. Its multipliers are illustrative. Use `maillardMg` for chemical inventory. Neither index predicts pigment concentration, visible darkness or sensory quality.

The [deformation rule](../engine/docs/deformation.md) updates each volume from the signed change in water mass since initialisation. Set `V = V₀ + 0.5 (W − W₀) / 1000` in m³ for kg of water. The new column area is the original area times the column volume ratio to the power 2/3. Divide each cell volume by this common area to get new thickness. These are assumed partial collapse and isotropic scaling. Lost lipid does not drive this contraction. No removed water is counted twice. Material stocks and accumulated state stay in their original cells. The new geometry affects the next mechanical pass, area, resistance and storage per unit volume.

## The ledger to reproduce

Use food plus liquid receiver as the control volume. Start with empty receiver, no charge and a prescribed plate. The fixture rejects a nonzero gas-release path. In the following expressions every symbol matches a column in the summary CSV, except M₀, the initial food mass in grams.

```text
residualG = M₀ + condG − evapG − poolEvapG − externalDripG
            − massG − poolFatG − poolWaterG

residualJ = H0J + plateJ + airJ + conversionJ
            − vaporJ − externalDripJ − foodJ − poolJ
```

The reference is sensible energy at 0 °C with condensed water. Food energy sums cell heat capacity times Celsius temperature. Net vapour export uses donor enthalpy including evaporation. Air heat excludes plate and internal film-to-food exchange. A negative entry means cooling. Conversion records the change in sensible storage from reclassification of constituents at the local temperature. It supplies no measured reaction enthalpy. Signed lateral contributions cancel. `exchangedJ` accumulates absolute pair transfers once and must never be added to the global input. Food drip includes both collected and external water. Collected water and lipid are internal transfers until material leaves the receiver.

## What qualifies a result?

The [predeclared checks](Plan.md) require passing regressions, finite histories with persistent parcel IDs, bounded states, repeatable treatment differences, combined mass error below 1 mg and absolute energy error below 0.1 J. These are numerical criteria. The [independent readback](audit.py) reconstructs budgets and compares depth records with aggregate observations. The [geometry check](science/GeometryAudit.py) tests against all unordered pairs and measures residual overlap. Its 95% spacing diagnostic was added during review, outside the original qualification criteria.

The channel experiment preserves the reference horizontal path, even if another temperature or geometry would generate a different path in the full coupled solve. Use the [quantified interventions and sensitivity study](Findings.md) to interpret results. They show which assumptions dominate within this implementation. Independent tray temperatures, force measurements, rheology and measured fragment distributions would be needed to justify quantitative predictions.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex. Experimental research only. No assessment of food safety or suitability for consumption.
