# Coupled heat and water transport

## Scope

Use [SpatialFood](../core/src/main/java/org/gastronomica/SpatialFood.java) for a fixed solid or porous body with predominantly one-dimensional transport, negligible stirring and no ice. The model resolves local gradients. It cannot assess food safety. For stirred systems or freeze–thaw experiments use the [bulk solver](thermal.md). The two solvers never exchange heat with a boundary during the same step.

* Established balances include conservation of mass and sensible energy, Fourier conduction, Newton cooling and Stefan–Boltzmann radiation for an idealised enclosure. Fick diffusion is a constitutive choice. The transported concentration is liquid water on a dry basis.
* Empirical inputs include constituent conductivity correlations, saturation pressure and latent heat. Effective water diffusivity, gas-filled geometry, water activity, band-averaged heat capacities and transfer coefficients have substantial uncertainty.
* The closure assumes an immobile matrix, fixed volume, local atmospheric boiling, instantaneous escape of generated steam if a path is open, no condensation and no resolved gas flow. Below 100 °C only an exposed cell can lose water to the surroundings.
* [Porous baking models](https://www.sciencedirect.com/science/article/pii/S0260877414000338) and [evaporation-front models](https://www.sciencedirect.com/science/article/abs/pii/S0260877408004780) motivate tracking dehydration and phase change. They contain mechanisms absent here, especially deformation and evaporation–condensation transport. [Muscle swelling pressure](https://www.sciencedirect.com/science/article/pii/S0309174007000691) can expel liquid even in an impermeable bag. The present model has no pathway for such exudate. See [experimental failures](spatial-validation.md).

## Geometry and constitutive properties

[Geometry](../core/src/main/java/org/gastronomica/Geometry.java) uses equally spaced faces. Slabs span full thickness L with face area A. Cylinders span radius L with height H and insulated ends. Spheres span the radius. At coordinate x the enclosed volumes are Ax, πHx² and 4πx³/3 respectively. Each volume Vᵢ is a difference of enclosed volumes. Its bounding areas are their derivatives. The axis has zero area, so no singular radial coefficient is needed. Cell unknowns represent volume averages stored at coordinate midpoints. A probe on a face and the average of the adjacent cell can differ appreciably.

The host chooses actual mass and geometry. Local bulk density is mass/Vᵢ. The [catalogue density](ingredients.md) estimates ingredient volume in the bulk model and does not override these spacings. Use measured dimensions and loading where possible. Specific heat is the [existing pool sum](../core/src/main/java/org/gastronomica/Component.java). For an unfrozen cell of heat capacity Cᵢ in J/K and temperature Tᵢ in °C, Uᵢ = CᵢTᵢ relative to 0 °C. Local thermal diffusivity is kᵢ Vᵢ / Cᵢ in m²/s.

[Transport](../core/src/main/java/org/gastronomica/Transport.java) uses the Choi–Okos polynomials reproduced in [Table 2 of this thermal-property study](https://www.jstage.jst.go.jp/article/jafps/38/1/38_11/_pdf#page=4), evaluated at temperature clipped to 0–150 °C. Conductivity in W/(m K) is a + bT + cT².

| Pool | a | b | c | Assumed constituent density kg/m³ |
|---|---:|---:|---:|---:|
| Water | 0.57109 | 0.0017625 | −6.7036×10⁻⁶ | 997 |
| Protein | 0.17881 | 0.0011958 | −2.7178×10⁻⁶ | 1330 |
| Fat | 0.18071 | −0.00027604 | −1.7749×10⁻⁷ | 925 |
| Remaining condensed pools, carbohydrate proxy | 0.20141 | 0.0013874 | −4.3312×10⁻⁶ | 1550 |

Estimate each condensed volume as m/ρ. Average k weighted by these volumes to obtain kₘ. CO₂ is excluded. Salt, ethanol, ash and fibre use the last row for lack of a material-specific composite law. Approximate void fraction ε = max(0, 1 − Σ(m/ρ)/Vᵢ). With kₐ = 0.026 and Δ = ε(kₐ − kₘ), use k = kₘ(kₐ + 2kₘ + 2Δ)/(kₐ + 2kₘ − Δ). The [Maxwell–Eucken approximation](https://handbook.ashrae.org/Handbooks/R26/SI/R26_Ch19/R26_ch19_si.aspx) presumes dispersed inclusions. Highly porous, connected or anisotropic tissues and extremely dry layers violate that picture. The estimate can impede heat transfer too strongly in bread. A positive fixed k replaces both mixing steps. Specific heats remain constant per constituent. No thermal expansion, fat transition enthalpy or sorption heat is implied.

## Water step

Let W be water kg, S be total kg less W and retained CO₂, and X = W/S. Assume all this water participates in a single effective diffusion process. Within a step freeze dry loading ρₛ = S/V and D evaluated at the old local temperature. The Arrhenius form and scale come from the broad context of [convective drying studies](https://doi.org/10.1080/10942910500267737) and [reported fruit drying activation energies](https://pmc.ncbi.nlm.nih.gov/articles/PMC10336512/). The defaults D₆₀ = 10⁻⁹ m²/s and E = 25,000 J/mol are illustrative choices. In particular D is not a species-independent measurement. Published fitted values can absorb geometry, shrinkage and boundary resistance.

```text
D(T) = D₆₀ exp[(E / 8.314462618) (1/333.15 − 1/(273.15 + clamp(T,0,100)))]
harm(a,b) = 2ab/(a+b), zero for zero sum
Gᵢⱼ = Δt Aᵢⱼ harm(ρₛᵢ Dᵢ, ρₛⱼ Dⱼ) / Δx
Sᵢ Xᵢ* + Σ Gᵢⱼ (Xᵢ* − Xⱼ*) = Wᵢ old
Δmᵢ→ⱼ = Gᵢⱼ (Xᵢ* − Xⱼ*)
Wᵢ* = Sᵢ Xᵢ*
```

This symmetric exchange cancels across a shared interface. Nonnegative S, D and the implicit diagonal keep X bounded for the passive closed problem. The two half-cell resistances are in series. D = 0 suppresses migration. Equal X gives no flux even at different temperatures. It cannot describe thermodiffusion, capillary suction, osmotic equilibrium, pressure flow or an oil barrier. Sharp changes in dry loading make a single concentration law especially questionable.

## Heat, evaporation and moving liquid enthalpy

For neighbours define Kᵢⱼ = Δt Aᵢⱼ harm(kᵢ,kⱼ)/Δx in J/K. Water travels with the upstream endpoint sensible enthalpy c𝑤T, c𝑤 = 4180 J/(kg K). With incoming mass mⱼ→ᵢ ≥ 0, the heat equation after cancelling the outgoing sensible term is

```text
Cᵢ old (Tᵢ' − Tᵢ old)
   = Σ [Kᵢⱼ + c𝑤 mⱼ→ᵢ] (Tⱼ' − Tᵢ') + Qᵢ − Pᵢ
Uᵢ' = [Cᵢ old + c𝑤 (Wᵢ* − Wᵢ old − eᵢ)] Tᵢ'
```

Here e is all evaporated water, P the phase sink in this rearranged equation and Q the external input. Internal conduction cancels. Outgoing sensible energy of transported liquid reappears in the receiving cell. The sum of U changes equals external heat less vapour enthalpy before reaction accounting.

### Boundary heat

For each end let Tₐ be the air or contact reservoir, Tᵣ the radiative enclosure, h the heat transfer coefficient and q the specified absorbed flux. Form a lagged radiation coefficient using **kelvin** for R = Tᵣ + 273.15 and B = Tᵢ old + 273.15. The coefficient εᵣ includes the effective view factor.

```text
hᵣ = εᵣ × 5.670374419×10⁻⁸ (R + B)(R² + B²)
Qᵢ = Δt A [h(Tₐ − Tᵢ') + hᵣ(Tᵣ − Tᵢ') + q] / [1 + (h + hᵣ) Δx/(2kᵢ)]
```

The denominator accounts for half-cell conduction from the physical interface. This is exact for a steady linear resistance approximation with h and hᵣ frozen. Use net q or grey radiation. Contact uses an effective h, including any gap or film resistance. Changes in pan power, temperature and contact area must come from the host. Turning a sample exchanges the applied boundary conditions. The cells retain their history.

### Surface loss and steam

The [Lewis analogy](https://handbook.ashrae.org/Handbooks/F25/SI/F25_Ch06/F25_Ch06_si.aspx) can motivate approximating the mass-transfer velocity β as h/(ρ_air cp_air) for dilute air–water exchange. It is unreliable for intense vaporisation. β is independently configurable. The evaporative film uses cell-centre temperature as a surface approximation, with activity a from [the existing estimator](chemistry.md) evaluated at W*. Vapour density differences use a common air temperature in the ideal-gas conversion. There is no incoming vapour, oil uptake or sublimation.

```text
e_f(T) = min(W*, β A Δt max(0, a p_sat(T) − p_air) / (461.5 (273.15 + Tₐ)))
L(T) = 2256400 + 2445 (100 − T)                                  J/kg
P = e_f L(T)                                                       below 100 °C
U_vapour = e [L(T_exit) + c𝑤 T_exit]                              J
```

* Below boiling, solve for T and the sink together. At the 0 °C endpoint limit evaporation to the available sensible heat. There is no freezing in this solver.
* At 100 °C, the film demand is met first. Remaining energy evaporates additional water at the boiling latent heat, pinning the cell at 100 °C while liquid remains. The extra loss is recorded in `boilingKg`. A nonzero β at either external face is required for this additional steam release. Otherwise the transaction fails because pressure buildup is unsupported.
* If all W* has vaporised, T_exit = 100 °C for a boiling crossing and P = W* [L(100) − c𝑤(T' − 100)] in the rearranged balance. Only dry capacity heats above boiling. Already dry cells can heat or cool freely. Water arriving later can cool or rewet them.
* Steam from internal boiling is assumed to exit through connected pores without exchanging heat on its path. Its enthalpy is charged once. The ledger identifies where surface evaporation occurs and records steam separately because its path to a particular face is unresolved. There is no steam condensation, delay or local pressure. Contact blocks the film term but a cell against the pan can boil and vent through the open side. Complete dehydration above 100 °C is a serious simplification for bound water and solute-rich materials.

## Numerical method and coupling

[SpatialSolver](../core/src/main/java/org/gastronomica/SpatialSolver.java) uses [cell-centred finite volumes](https://pages.nist.gov/fipy/en/latest/numerical/discret.html). Explicit differencing would require steps scaling with Δx² near a thin crust. Backward Euler permits larger steps for stiff conduction and damps oscillations at sharp fronts. It is first order in time and can smear rapid events. A higher-order centred scheme without damping may oscillate near discontinuities. One-dimensional tridiagonal work is linear in cells per iteration and scratch memory is linear. No matrix library is required.

1. Solve the moisture system by Thomas elimination. Keep internal water fluxes for the sensible energy terms.
2. For a trial vector of neighbouring temperatures, divide the heat equation by its diagonal weight d = C_old + Σ(K + c𝑤 m_in) + external conductance × Δt. The no-phase local temperature y is the weighted right-hand side divided by d. Invert T + P(T)/d = y. Film inversion uses bracketed Newton iteration and the derivative of the [Buck pressure correlation](thermal.md). The closed-form plateau has zero dT/dy. The dry branch changes the effective heat capacity.
3. A tridiagonal Newton correction solves all local temperature responses simultaneously. Stop at 2×10⁻¹¹ K maximum local temperature residual. After 24 unsuccessful iterations retry with two half steps down to a 10⁻⁵ s retry threshold. The film inversion has a 56-iteration guard. Invalid domain, nonconvergence or failed balance checks reject the entire call. These are numerical tolerances, with no implication of laboratory precision.
4. Update water, vapour and boundary ledgers. At local T and moisture, optionally apply [structure kinetics](structure.md), [fermentation and browning](chemistry.md) and [gas escape](retention.md). Local kinetics use zero mechanical work. The bulk skin proxy is cleared on projection, receives zero drying stimulus and zero bulk conductance thereafter. Reported cell `surfaceC` equals the local temperature. Growth of hot, dry, browned zones therefore requires local evaporation, reactants and thermal exposure. No independent crust counter or mechanical fracture law is used.
5. Changing a chemical mass label can change its assigned specific heat. Preserve isothermal reactions, explicitly record ΔC × T as `conversionJ`, and debit sensible CO₂ carried away as `gasJ`. This is a bookkeeping adjustment. Reaction enthalpies and microbial heat remain unknown. The expansion estimate of the cell's mixture never rescales the transport grid.

See [verification](analytical.md), [benchmark](spatial-performance.md) and [application guide](spatial-api.md). Verify mesh and step convergence for each intended use. Heat-only agreement cannot verify drying, structure, colour or safety.
