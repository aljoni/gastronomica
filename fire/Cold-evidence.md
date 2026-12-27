# Fire and Ice · What a frozen start can represent

**The defensible experiment begins with a temperature field.** A discontinuity between the two halves specifies a deliberately idealised starting state. It says nothing about how fast either half cooled, the temperature of a cryogen, or how a real specimen acquired that field. The two trials can isolate a thermal difference only by holding other initial properties fixed.

## Audit of the starting release

This inventory refers to [the unmodified Lab 0.5.0 tree](https://github.com/aljoni/gastronomica/tree/lab-v0.5.0) with Core 0.7.0. Source names refer to [Core's Java package](../engine/core/src/main/java/org/gastronomica/package-info.java) and [Lab's experiment adapter](../labs/macos/Engine/Experiment.java).

| Capability | What the release can do | Consequence for this comparison |
|---|---|---|
| Heterogeneous initial conditions | `SpatialFood.layers` and `PorousFood.layers` take independent cell loads along one coordinate. Separate slabs can start at different temperatures. | Both spatial pathways reject subzero or ice-bearing cells. Initialisation needs a phase-aware path with its own initial energy. |
| Lateral exchange | [RimCoupling](../engine/docs/rim.md) exchanges equal and opposite heat between an axisymmetric disk and annulus at overlapping depths. | Two lateral halves break that symmetry. Independent slabs would miss conduction across the cut plane. A planar array must share fluxes and follow orientation when turned. |
| Heat capacity and conductivity | `Batch` sums nominal constituent capacities. `Transport` combines temperature-dependent condensed conductivities with a porous correction. Its ordinary automatic law clips temperature to 0–150 °C and treats all water as liquid. | An ice-sensitive conductivity and an enthalpy update are separate requirements. Substituting a larger conductivity alone would leave out the energy cost of thawing. |
| Phase and energy | [Bulk Thermal](../engine/docs/thermal.md) includes ice, sensible heat, fusion and evaporation. Bulk additions below zero assume all the water freezes. Bulk equilibrium melts at 0 °C. The original porous solver stores sensible heat and tracks boundary heat, mass export and vapour enthalpy. | The original bulk and spatial phase assumptions cannot simply be combined. In particular the bulk input minimum of −60 °C is a numerical guard. It carries no validation claim. |
| Mechanical response and contact | [Deformation](../engine/docs/deformation.md) changes slab dimensions with water mass. [Strip mechanics](../engine/docs/strip-mechanics.md) estimates strain, bending and support for a thin bonded strip. [Pan films](../engine/docs/pool.md) can receive drainage. | Neither law describes freeze-induced tissue damage, ice expansion, fracture or the changing elastic modulus of a thick frozen cut. A prescribed contact boundary cannot diagnose contact loss from surface colour. |
| Reactions | [Structure](../engine/docs/structure.md) evolves susceptible protein and aggregates. [Chemistry](../engine/docs/chemistry.md) uses local temperature, available sugars, protein and water activity for browning. | These are proxies. The protein kinetics use a shifted reference reaction. Maillard product tracks a converted sugar equivalent. It does not directly measure colour, crust strength or taste. Lab's established load includes 0.2% glucose equivalent because the generic beef definition has no reducing sugar. |

## Why stop above cryogenic temperatures?

The [ASHRAE refrigeration handbook, chapter 19](https://handbook.ashrae.org/Handbooks/R18/SI/r18_ch19/r18_ch19_si.aspx) tabulates component correlations starting at −40 °C and gives −1.7 °C as the initial freezing point of lean sirloin. [Pham and colleagues](https://doi.org/10.1016/0260-8774(94)90183-X) measured food enthalpies over −40 to +40 °C. These sources support investigating ordinary frozen food. Their cold end is already far warmer than −196 °C. Temperature-dependent ice properties alone would not establish the properties of the concentrated solution, protein matrix, lipid phases or their interfaces at cryogenic temperatures.

Actual freeze history affects the size and location of ice crystals, tissue damage, water retention and subsequent drip. [Crystallization Behavior and Quality of Frozen Meat](https://doi.org/10.3390/foods10112707) reviews those dependencies. No freezing history, nitrogen film, thermal shock, nucleation delay, recrystallisation or cellular damage can be inferred from a single initial temperature. An apparently solid sample can still contain substantial unfrozen water.

## An equilibrium approximation for scale

For local total water mass `W`, protein mass `P` and temperatures in **degrees Celsius**, consider the Miles approximation reviewed by [Fricke and Becker, 2001, equations 9–10 and 14–15](https://b.web.umkc.edu/beckerb/publications/journals/thermophysical.pdf). The freezing point `Tf` is negative. The ratio uses depressions below the freezing point of pure water.

```text
A     = max(0, W − 0.4 P)
I(T)  = A (1 − Tf / T)     for T < Tf
      = 0                  otherwise
C     = Cdry + 4180 (W − I) + 2060 I
H(T)  = C T − 333600 I
```

Mass is in kg, capacity in J/K and enthalpy in J relative to liquid water and dry matter at 0 °C. The factor 0.4 kg/kg estimates water unavailable for freezing. It does not identify an additional water pool to subtract again from the sorption model. `I/W` gives the fraction of **water** frozen, while `I/(total mass)` gives the fraction of **food** present as ice.

For fixed composition below onset, `dI/dT = A Tf/T²` is negative. Thus `dH/dT = C − (333600 + 2120 T) dI/dT` is positive across the stated frozen range. Energy inversion is single-valued and capacity becomes large close to onset. This is why changing the colour of a cell in proportion to temperature cannot reproduce thawing. The change in `−333600 I` measures the net fusion term in this reference convention. Sensible heat also changes. A cell that refreezes returns latent energy. This term must not be added to the boundary input a second time.

## What changes in the experimental solver

[FreezeCurve](../engine/core/src/main/java/org/gastronomica/FreezeCurve.java) implements this closure. [PorousSolver](../engine/core/src/main/java/org/gastronomica/PorousSolver.java) uses the enthalpy difference in its energy residual. In the frozen interval, multiplying the energy equation by `T` gives a quadratic with a single physical negative root. The nonlinear update inverts energy across the steep phase interval. The ordinary porous checkpoint format still excludes ice.

The [handbook](https://handbook.ashrae.org/Handbooks/R18/SI/r18_ch19/r18_ch19_si.aspx), Table 2, gives the Choi–Okos ice conductivity correlation `kᵢ = 2.2196 − 0.0062489 T + 0.00010154 T²` W/(m K) for cold ice. The experimental automatic law starts with the ordinary wet-material estimate `k₀` at the 0 °C endpoint. It uses `k = k₀ + min(1, I / (997 V)) (kᵢ − k₀)` in ice-bearing cells of volume `V` in m³. The density 997 kg/m³ represents equivalent liquid volume. This parallel-path approximation interpolates between two effective paths and omits ice-induced volume expansion. It cannot recover fibre anisotropy or connected ice geometry. A positive fixed conductivity bypasses it. The [review of effective conductivity models](https://www.sciencedirect.com/science/article/pii/S0140700706001009) discusses why freezing increases the uncertainty of conductivity estimates.

Water transport, boundary vapour exchange and aqueous drainage close in cells beginning a substep below 0 °C. Unfrozen water can therefore contribute sensible heat without transporting mass. Heat still crosses these cells. Reaction and lipid release updates stop at nonpositive final temperatures. The switch can delay moisture exchange during a crossing by a substep. This approximation omits subzero brine flow, sublimation, deposition, desorption and ice-specific vapour pressure. The liquid saturation calculation is capped at the 0 °C endpoint for cold states. None of these approximations supports a vacuum or freeze-drying claim.

[FreezingPanel](../engine/core/src/main/java/org/gastronomica/FreezingPanel.java) adds planar thermal communication. For each lateral overlap of area `S`, across two cells of width `dx`, define `G = S / (dx/(2 k₁) + dx/(2 k₂))` in W/K. Each pair contributes `G (T₂ − T₁)` W to the first cell and its negative to the second. The code evaluates these powers before advancing either neighbour. The explicit lateral timestep obeys `dt ΣG ≤ 0.4 C`, using the local sensible capacity as a conservative lower bound on apparent capacity at fixed composition. Through-depth transport uses the existing implicit solver with this lateral forcing. This split still needs timestep and mesh checks.

Columns line up on the supported face, which changes on inversion. Unequal heights exchange heat only where layers overlap. Exposed vertical walls are insulated. Lateral water flow, sideways shrinkage and mechanical bending are absent. A change in thickness therefore does not imply a change in support fraction. Any warmer or colder edge in the film must be interpreted within these two simulated dimensions.

## A deliberately imperfect check

The following is a hand calculation for the release's steak composition. It is **development evidence** rather than a blind test. Multiplying the beef fractions by 0.998 gives water and protein mass fractions of 0.706584 and 0.21956. With the balance of the ingredients as specified in Lab, the unfrozen heat capacity is approximately 3.53 kJ/(kg K). Using the equations above with `Tf = −1.7 °C` gives about **79%** of the water frozen at −18 °C and **13%** at −2 °C. At fixed mass the enthalpy rise from −18 to 0 °C is about **229 kJ/kg**.

For comparison, use the [handbook](https://handbook.ashrae.org/Handbooks/R18/SI/r18_ch19/r18_ch19_si.aspx), Table 4, fresh lean beef. Subtract the tabulated enthalpy at −18 °C from that at 0 °C to remove the different energy datum. Subtract each unfrozen percentage from 100 to compare on a water basis. The example calculation falls about **11% short** on enthalpy change and by **9 and 32 percentage points** respectively on the two ice fractions. The reference beef has more water and is a different sample. These discrepancies flag substantial uncertainty, particularly near thaw completion. No coefficient was fitted to these comparisons.

For another scale check, using the Lab initial density of 1060 kg/m³ and the same composition gives about 0.48 W/(m K) at +3 °C and 1.56 W/(m K) at −15 °C. Relative to the Lentz lean sirloin measurements in [Table 5](https://handbook.ashrae.org/Handbooks/R18/SI/r18_ch19/r18_ch19_si.aspx), these estimates lie approximately **5% low** and **10% high**. The measured sample was leaner, with a specified fibre direction. This does not verify the effective conductivity across a moving thaw boundary.

Numerical conservation, symmetry and refinement can test implementation. They cannot establish the physical accuracy of the ice field, time to thaw, contact, juice loss or reaction rates. The film is a virtual experiment. **Do not use these results to assess food safety or suitability for consumption.**
