# Lipids I • Heating an intact, confined layer

**Decision before implementation.** Investigate two independently testable questions. Can a recorded heat input traverse several solid-fat measurements and close the energy ledger? Does the resulting through-thickness gradient make a lumped model misleading? No extension to ordinary kitchen actions in this checkpoint. Read [the source audit](Architecture.md), [butter sources](Butter-evidence.md) and [tissue and cheese evidence](Rendering-and-cheese.md) alongside this design.

## Path and limits

Gerlei et al. [§§2.5–2.6 and Tables 3–4](https://www.mdpi.com/2304-8158/13/20/3305) give different observables for the same industrial anhydrous milk fat (AMF column). Let s(T) be the indirect p-NMR crystalline mass proxy and d(T) the DSC-derived apparent remaining fraction. Interpolate each separately, linearly between 10, 20, 30 and 35 °C, inclusive. Residual mass at 35 °C stays in the result. Do not extend to the fridge or replace the last point by zero. No intermediate peaks resolved. Use the catalogue butter composition as a *transfer scenario*. It is neither their AMF nor a characterised retail lot.

For mass fractions wᵢ and sensible capacities cᵢ from Core, define c = Σ wᵢ cᵢ and

    q(T) = L [d(10) − d(T)]                        J/kg lipid
    h(T) = c (T − 10) + w_fat q(T)                 J/kg food
    m_s = m w_fat s(T)          m_l = m w_fat − m_s

Use a single, piecewise linear h with strictly positive slope, so inversion is algebraic in each interval. The datum is 10 °C for both terms. Each process uses differences. No extra heat source for the change of s, no apparent cp containing the same transition. The phase populations describe retained lipid only. Total water, salt, protein, lactose and other declared pools remain fixed. The dispersed-water topology is assumed intact. No ice, evaporation, oil drainage, mass input or work.

**Identifiability warning.** The authors say only peaks of maximum enthalpy are shown. Their 61.96 kJ/kg is a scale for an assumed closure. A tabulated DSC SFC is insufficient to recover a signed raw heat-flow trace or separate polymorphic reorganisation. Test an independently integrated 77.44 kJ/kg at nominally 5 K/min from [extracted butterfat](https://doi.org/10.1007/s10973-013-3087-2) with the same shape. Include zero excess heat as a counterfactual and substitution of s for d as an alternative. These are structural sensitivities. A 5 K/min reconstruction is a consistency check against input knots. Constant-flux and pan runs assume the same path at other rates, deliberately exposing that uncertainty. Neither p-NMR conditioning nor DSC reproduces the pan history.

Reject cooling. The crystallisation and melting peaks differ and processing affects crystal connectivity and modulus even at similar SFC [Rønholt et al.](https://doi.org/10.1016/j.foodchem.2012.05.087). Inferring shear resistance, reversible solidification or deposited film from s alone is unsupported. A second branch would need cooling and interrupted heating scans, induction times, isothermal holds and a common energy datum for liquid and polymorph populations.

## Space, time and failure

Use an independent one-dimensional heat balance with fixed thickness D, footprint A = m/(ρD), equal cells of mass m/N, insulated sides and full support. This describes a confined layer or guarded interior patch, not the moving edge of a free pat. Interior heat flux per area is k(Tᵢ − Tᵢ₊₁)/Δz. A reservoir at Tᵦ supplies (Tᵦ − Tcell)/(1/b + Δz/(2k)) for contact conductance b > 0. Zero b means insulated. The reconstructed surface temperature is Tcell plus inward flux times Δz/(2k). Check both faces and every centre, including at admission. The plate can be hotter than the property domain. Stop before accepting an out-of-range state. A one-cell control still includes half-layer resistance.

Forward Euler, simultaneous face fluxes and equal/opposite internal transfers. Require Δt Σ Gᵢ ≤ ρ Δz c for every cell using the sensible baseline, where G is a face conductance per area. This convexity bound holds even across knots because Δh/ΔT ≥ c. Reject any step that cools a cell. Preserve the last complete state and report the attempted step. Accumulate signed external heat and compare to separately reconstructed sensible and transition increments. Inspect both grid and step dependence against a linear Robin slab and the nonlinear surrogate. A real moving boundary would require evolving contact, a mechanical law, local heat and mass carried with released material and a receiver. Existing porous release carries the wrong energy for this law.

## Integration rule

Keep the library headless, no implicit dispatch by ingredient name. Opt in using a versioned curve, composition and conditions. Record exact numerical inputs, model identity and implementation in a separate research notebook. Existing catalogue, material packets, CLI commands, Studio, Lab and DCW files retain their contracts. Revisit interactive use only after robust extrapolation or a compatible restricted operation, bounded save/restore, thermal-history control and tests permitting safe coexistence with existing phases. The 20 g, 30 °C on 90 °C butter and chicken refusals remain regression cases.
