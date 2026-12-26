# Atmospheric heat and moisture transport in 0.4.0

**Use this for mechanism comparisons.** The same equations run on all materials. Fixed geometry, an exploratory sorption relation, uncertain flow paths and unmeasured film resistances can dominate the results. See [numerical tests and experimental errors](moisture-results.md), [API](moisture-api.md), [material evidence](materials.md) and [the original solver](transport.md). No food safety, microbial, shelf-life or consumption interpretation is supported.

## Choice of state

Track conserved mass and sensible energy in each fixed volume. W is the kg of **all condensed water** in that cell. D is kg of everything except W and CO₂, including ethanol treated as a non-migrating constituent. This calculation needs a nonvolatile matrix. There is one temperature T in °C. Use kelvin in thermodynamic functions.

* Associated A and mobile L are an instantaneous partition of W. They can exchange reversibly. Both contribute the same heat capacity. Neither is an extra ingredient or an experimentally identified NMR population.
* The optional mechanical excess is part of L. Loss of holding capacity makes water available for redistribution or exit. No mass disappears when capacity changes.
* The equilibrium water partial pressure p is a potential. A vapour flux removes liquid and its evaporation energy from the donor, then condenses at the destination. The model neglects the vapour inventory and gas relaxation time. For scale, an ideal saturated pore at 60 °C holds about 0.13 kg/m³ of gas-phase water, against roughly 1,000 kg/m³ in liquid. Neglecting gas storage is least defensible for a very dry, very porous region, a pressure transient or an evacuated chamber. Reported internal kg are cumulative gross face crossings.
* Escape to the exterior, steam venting, incoming condensation, external liquid and gas losses have separate ledger terms. The food alone is the control volume. A pan, chamber or liquid in a pouch is outside. Reactions can reclassify water by hydrolysis, so the **whole-material** balance is the general invariant.

A three-phase non-equilibrium porous model can resolve additional physics. It needs gas storage, gas mixture pressure, relative permeability, phase exchange area and evaporation kinetics, none identifiable from a few final weights. The present local-equilibrium reduction allows a two-variable implicit solve with strong latent coupling. [Water transport in bread during baking](https://www.sciencedirect.com/science/article/pii/S0260877406000276) motivates inward migration and condensation. [A recent comparison of phase-change models](https://doi.org/10.3390/foods14091649) illustrates the importance of closed versus open pores. This implementation does not resolve individual gas cells.

## Sorption and water availability

[Food sorption models separating adsorption and solution](https://www.sciencedirect.com/science/article/abs/pii/S0023643809001467), [flour adsorption and desorption](https://www.sciencedirect.com/science/article/abs/pii/S0926669010001123) and [starch sorption](https://www.sciencedirect.com/science/article/pii/S026087740300133X) motivate this **reduced equilibrium hypothesis**. A single GAB fit would require material, temperature and history-specific measurements. The following law combines Langmuir site occupancy with a solution term. It is neither a GAB fit nor a measured multicomponent isotherm.

```text
M = m_protein proteinSites + m_fibre fibreSites
    + m_starch [(1 - g) starchSites + g gelSites]
S = D matrixSolubility + 0.018015 [1.8 m_salt / 0.05844 + m_hexose / 0.18016
    + (m_sucrose + m_lactose) / 0.3423 + m_ethanol / 0.04607]
x = a / (1 - a)
A = M B a / (1 + B a)       L = S x        W = A + L
p = a p_sat(T)
```

All m are in kg, molecular masses in kg/mol. g is local starch gelatinisation, a is transport water activity and B is affinity. The solution term follows the ideal mole fraction for a pool of dissolved osmoles with effective salt dissociation. The positive matrix contribution to S is an empirical background uptake per dry mass, also regularising materials without specified solutes. This can give spurious uptake in oils. Do not apply to a neat fat or a separated liquid. [MoistureLaw](../core/src/main/java/org/gastronomica/MoistureLaw.java) solves a quadratic in x using its stable nonnegative root. Since dW/dx = S + M B / [1 + (1+B)x]² is positive, the inverse is unique. At zero W, a and both pools vanish. At fixed temperature and matching ambient pressure the surface flux vanishes. There is no moisture floor.

The saturation relation and its derivative use the [Wagner–Pruss formulation, eq. 3](https://met.nps.edu/~bcreasey/mr3222/files/helpful/Humidity_Conversion_Formulas_B210973EN-F.pdf#page=4), critical temperature 647.096 K and pressure 22.064 MPa. The 0 °C endpoint extends it slightly below the triple point. Solute activities, crystallisation, hysteresis, desorption heat and direct temperature dependence of site parameters are absent. [High-temperature desorption measurements](https://www.sciencedirect.com/science/article/abs/pii/S0023643820317382) would be valuable here. The remaining water in a hot cell is especially uncertain above 100 °C.

## Local water-holding capacity

The measured processes include protein denaturation, contraction and release into extracellular space. [Van der Sman](https://pubmed.ncbi.nlm.nih.gov/23618650/) relates swelling pressure to network thermodynamics. [Rabeler, thesis, embedded chicken roasting study, equations 4–7 and parameter table](https://backend.orbit.dtu.dk/ws/files/219712522/Felix_Rabeler_Afhandling.pdf) gives a reduced equilibrium curve, modulus and permeability. [Datta](https://doi.org/10.1080/10942910600596167) reports hydraulic permeability measurements. [Cod loin experiments and modelling](https://www.sciencedirect.com/science/article/pii/S0956713519301008) illustrate the need for independent material measurements across tissues.

When permeability is positive, the effective matrix has wet-basis capacity c* and dimensionless pressure head u. Use the highest temperature since projection through the preceding step, including peaks during heating before subsequent cooling. This irreversible history proxy avoids instantaneous recovery on cooling. It introduces a one-step lag and ignores time-dependent molecular kinetics.

```text
c* = wetCapacity - capacityDrop / [1 + exp(-slopePerK (peakC - midpointC))]
W* = D c* / (1 - c*)
E = min(L, max(0, W - W*))
u = (1 - c*) E / (D + W)
```

Usually u equals max(0, W/(D+W) − c*). The mobile limit prevents association being counted as free exudate. Only positive excess builds pressure. This omits suction below capacity. Pressure-driven liquid exits only at designated drains to zero head, half a cell away. Volume loss does not move the mesh. The network is an external material assumption. The law has no species checks and does not derive permeability from protein concentration. A low-protein cut with the same settings has the same wet-basis threshold. Fat dilution, pH, salt, collagen, fibre orientation, evolving elasticity, deformation, gravity, contact pressure, reabsorption of purge and loss of solutes or fat need new data. See [animal evidence](animal-evidence.md) and [further tissue mechanisms](meat-research.md).

## Face fluxes and heat

Define H as the harmonic mean with a zero result for a blocked path. For adjacent cells i,j let G be area divided by centre distance, and Δ denote the value in i minus that in j. Positive flux goes from i to j. The [legacy property model](transport.md) supplies k and the Arrhenius liquid scale Dₗ, default 10⁻⁹ m²/s at 60 °C with 25 kJ/mol and temperature clamped to 0–100 °C. Properties and peak memory are lagged one interval. Capacities and sorption respond to endpoint water. Use average absolute initial temperature T̄ for gas conversion.

```text
liquid kg/s = G H(Dₗ S/V) Δx + G H(997 κ G′ / μ) Δu
vapour kg/s = G H(Dᵥ) Δp / (461.5 T̄)
Dᵥ = gasConnectivity × 2.5e−5 [(T + 273.15)/298.15]^1.8 × ε^1.5
ε = clamp(1 − [W/997 + protein/1330 + fat/925 + remaining_D/1550]/V, 0, 1)
heat W = G H(k) ΔT + liquid × hₗ(T_liquid donor) + vapour × hᵥ(T_vapour donor)
hₗ = 4180 T          hᵥ = 2674400 + 1735 (T − 100)       J/kg
```

* The first liquid term reduces to ordinary Fick diffusion of mobile concentration in a uniform matrix. Its driving variable x is monotone in activity. Equal a across different materials means no diffusive liquid flow. This is a **phenomenological mobility**. It cannot resolve capillary pressure curves, membranes, osmosis through selective barriers or thermodiffusion. The second is a Darcy reduction with permeability κ, modulus G′ and viscosity μ. A constant common G′ reduces to a pressure gradient. With different moduli H averages the mobility against a common dimensionless head. Discontinuous stresses and interfacial resistance are unresolved. Opposing liquid terms are summed before upwinding.
* Vapour pressure diffusion approximates Fick transport in dilute air. See [ASHRAE mass transfer](https://handbook.ashrae.org/Handbooks/F25/SI/F25_Ch06/F25_Ch06_si.aspx) and [a water–air diffusivity compilation, appendix A3](https://researchers-admin.westernsydney.edu.au/ws/portalfiles/portal/94791368/uws_4.pdf#page=187). The air scale is rounded, exponent 1.8 approximate, ε^1.5 a Bruggeman-type engineering closure. Neither gas connectivity nor tortuosity was measured. The geometric void estimate treats all lost liquid volume as void, even where a fruit would shrink or a network collapse. [Fruit microtomography](https://pmc.ncbi.nlm.nih.gov/articles/PMC9062507/) and [potato permeability and porosity](https://www.sciencedirect.com/science/article/abs/pii/S026087742030011X) motivate distinguishing accessible and trapped pores. A fitted effective diffusivity may already include vapour or pressure transport. Combining it with these paths risks double counting transport **rates**, even when the ledger closes.
* The latent difference hᵥ−hₗ equals 2,256,400 J/kg at 100 °C. This linearised [bulk relation](thermal.md) is a practical enthalpy approximation, extrapolated for hot sorbed water. Internal vapour carries sensible plus latent heat away and releases it in the neighbour. No additional latent source is applied. Ignored terms include gas heat capacity in empty pores, sorption energy, mechanical work and chemical reaction enthalpy.
* Surface heat uses the [same half-cell resistance and linearised enclosure radiation](transport.md) as 0.3. The film removes β A_face (p−p_air)/(461.5 T_air,K) kg/s. Negative flux deposits liquid at the cell with incoming hᵥ evaluated at the air temperature. For humid air set p_air = RH p_sat(T_air) in Pa where that mixture is possible. Film uses surface-cell pressure, without a subcell moisture resistance. Condensation persists while the boundary supplies vapour. No reservoir depletion, runoff from a water film or external heat feedback.
* **Atmospheric constraint.** An open film anywhere allows local flash escape throughout the domain. Solve steam ≥ 0, p ≤ 101325 Pa, steam × (101325 − p) = 0. This ideal global relief path bypasses even a zero internal vapour mobility. A very small positive film can therefore still allow substantial steam loss. Never use it to infer permeability through a coating or sealed skin. With both films closed the solver rejects overpressure. There is no pressure vessel or vacuum calculation. At an activity below one the boiling temperature rises. The old all-water cap at 100 °C remains specific to the legacy solver.

## Parameter provenance

[MoistureMaterial](../core/src/main/java/org/gastronomica/MoistureMaterial.java) accepts a UTF-8 key=value file. Missing keys take the following defaults. Unknown and duplicate keys, nonfinite and out-of-range values are rejected. Bounds are computational guardrails, **not** empirical validity intervals.

| Input | Default and accepted range | Basis |
|---|---|---|
| proteinSites, fibreSites | 0.10 each, 0–2 kg/kg | round proxies guided by the original activity law |
| starchSites, gelSites | 0.07, 0.11, each 0–2 kg/kg | exploratory loading scale, increase after gelatinisation uncalibrated |
| affinity | 8, 0–100 | dimensionless, assumed |
| matrixSolubility | 0.02, 0.0001–1 kg equivalent/kg dry | unmeasured tail of sorption curve |
| gasConnectivity | 1, 0–1 | nominal open pathway above void correction, zero disables internal vapour diffusion |
| permeabilityM2 | 0, 0–10⁻¹⁴ m² | `muscle()` selects 3×10⁻¹⁷ m² from the chicken transport study |
| modulusPa | 50,000, 1–10⁶ Pa | constant approximation between the study's 13.5 and 92 kPa limits, μ fixed to 0.0005 Pa s as warm-water scale |
| wetCapacity, capacityDrop | 0.77, 0.31, first 0.01–0.99, drop 0 through wetCapacity−0.001 | wet-basis fractions from the chicken model, inactive at zero permeability |
| midpointC, slopePerK | about 61.86 °C, 0.17 K⁻¹, ranges 0–120 and 0–2 | equivalent midpoint 315−273.15+ln(30)/0.17 from that model |

The mechanical curve is an exploratory transfer for heated muscle near 40–90 °C. Above that the sigmoid simply saturates. The constitutive laws are exemplary priors, not universal constants. Bread, tissue, fruit and baked goods share balance equations. They need independent desorption, permeability and porosity data. No parameter is inferred from an ingredient's name.

## Numerical implementation

[PorousSolver](../core/src/main/java/org/gastronomica/PorousSolver.java) assembles backward Euler residuals in W and T. Each internal face contributes equal and opposite transported mass and energy. The storage increment is C_old ΔT + 4180 T_new ΔW. Iterate a block-tridiagonal Newton system with two unknowns per cell. Select donor and pressure branches each iteration. In an active steam cell eliminate the required steam mass via its mass row and replace that row by the pressure constraint. Dampen steps to retain nonnegative water. A failed solve retries two half steps down to a small-step guard, then raises an exception. Each public advance operates on a copy and commits only on success. Cost per iteration and storage are O(cells). Implicit integration avoids the explicit gas diffusion step limit but does not ensure accurate large steps.

After transport, optional local structure, fermentation, sugar conversion and CO₂ release use the original [kinetics](chemistry.md) and [structure](structure.md). They see updated water and temperature. Gelatinisation changes next-step sites. The legacy activity proxy still drives inherited reaction rates, deliberately distinct from transport a. Generic shifted protein kinetics do not calibrate muscle WHC. Heat capacity changes at fixed T enter conversionJ. Escaping CO₂ carries its sensible heat. For hot reacting cells the released version rechecks the pressure constraint and, if needed, solves a scalar adiabatic flash after conversion. Details and the archived before-fix implementation are in [the evidence report](moisture-results.md).

For all times since projection, M = M₀ + condensation − evaporation − drip − CO₂. Stored sensible energy equals initial sensible energy plus both boundary heat inputs plus conversionJ minus net outgoing vaporJ, dripJ and gasJ. Steam is included in evaporation. The spatial balance excludes losses during previous bulk operations. Use the whole profile ledger for conservation. The per-cell bulk ledger counts **net** internal inflow as input and outflow as drainage.
