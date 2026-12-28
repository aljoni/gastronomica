# From immobilisation to oil movement

The three tests here ask different questions. One tests a pressure apparatus with prescribed access to oil. One tests the motion of collected oil in a second fixture. The third asks what the published yield of a tissue extraction actually identifies. There is no law converting butter compliance into tissue permeability or linking a kitchen pat to a particular collection time.

## Can the collection curve reveal what happens inside?

[Design and energy convention](Design.md) defines each inventory and the time integrator. The donor includes the mechanically retained lipid and its attached manifold. Accessible oil has left its trapped state, but remains in this control volume until it crosses the outlet. No molecular phase is created by opening a path. A receiver mass can stand for oil collected on a controlled tray. The thermal conductance and support are prescribed. Until a retention or opening law has been established this calculation cannot predict whether an unsupported specimen starts draining.

### Assay and transport parameter register

The following are design inputs. Uncertainty distributions are unknown. Test intervals span competing hypotheses and are **not measured property ranges**. The [thermal register](Thermal-evidence.md) and the [earlier parameter register](../lipids/Butter-evidence.md) identify the borrowed heat and mass parameters.

| ID | Quantity, scope and units | Nominal value and variation | Origin and use |
|---|---|---|---|
| D1 | Initial support thickness, initial thermal area, conductance | 1 mm, 0.021739 m², 0.21739 W/K | Ideal supported pad, 20 g at 920 kg/m³. Assumed contact 10 W/(m² K), k=0.23 W/(m K) gives Bi≈0.043. Uniform temperature is an approximation even here. Heat capacity of the attached manifold is ignored except for mobile oil. It would need fast internal heat exchange. |
| D2 | Charge, reservoirs and datum | 16.22 g lipid in 20 g. 30→90 °C boundaries or isothermal 40 °C. Sensible reference 10 °C | Catalogue composition, conditional tail40. Heating and isothermal studies only. No steam, serum or air transfer. Fixed nonlipid mass 3.78 g, including 3.58 g water. Fully molten lipid cp=2010 J/(kg K) from Core. |
| D3 | Access hazard and absolute hydraulic permeability | 0, 0.001, 0.005, 0.010 s⁻¹ and 1, 2, 4 × 10⁻¹³ m² | Hypotheses chosen to span a blocked source and time constants comparable with the 300 s test. Neither is identified from a fat fraction. |
| D4 | Path length, open fraction, total manifold area | 0.002 m, 0.25, 0.04 m² | Assumed external parallel channels, finite storage. Active fraction varies with mobile volume. No computed strain or moving footprint. |
| D5 | Drive and valve | 0, 500 or 1000 Pa pressure difference, zero valve drop in the main series | Imposed mechanical boundary. Positive valve threshold separately tested. Required pressure, surface energy and pore entry cannot be inferred from temperature. |
| D6 | Oil viscosity and density | 0.01, 0.02, 0.04 Pa s and 900 kg/m³ | Constant Newtonian sensitivity over the assay. Same twofold perturbations in the trough. Fixed 0.02 Pa s for the main discharge series. No transfer to cooling, emulsions, partially crystalline liquid or a named tissue. |
| D7 | Receiver-specific conductance | 20 or 0 W/(kg K) | Design time constant 100.5 s or thermal isolation, new mass enters with its sensible enthalpy. The hydraulic work goes to a separate thermostatted load. |
| F1 | Trough, gravity, heat | 320 × 100 mm, standard g=9.80665 m/s², 90 °C, 10 W/(m² K) | Prescribed level rigid bed with fixed conductance at a wetted cell, unheated free surface. No measurement of contact-line conductance. Sensible heat datum 0 °C. |
| F2 | Placement and numerical controls | 80 × 100 mm gate, 80, 160 or 320 cells, 0.0005 s step over 10 s | Synthetic second fixture. A common inventory and a prescribed new geometry isolate redistribution. The separate similarity test begins at an analytically specified nonzero age. |
| N1 | Integration controls | [thermal](thermal-inputs.csv), [extraction](extraction-inputs.csv), [sweeps](Sensitivity.java), [film](FilmStudy.java) | Fixed grids, explicit steps and record stride, no stochastic terms. See checks in [benchmarks.py](benchmarks.py) and [audit.py](audit.py). |

For an initially all-liquid, isothermal charge the receiver curve is symmetric under exchange of opening and outlet rates. Even the pump energy is identical if pressure and collected volume agree. The internal mobile inventory is not symmetric. At 300 s it is 2.81155 versus 5.62310 g for the 1000 Pa pair. The time of maximum continuous contrast in mobile mass is ln(b/a)/(b−a) ≈ 138.63 s. An independently assayed mobile fraction near 140 s is valuable even if the entire outlet history is available.

A fresh pair at 500 Pa gives a 0.89867 g receiver contrast at 300 s. The fixture must keep a and the path geometry unchanged while the pressure varies. If compaction alters accessibility or emulsion state, the intervention no longer isolates the second rate. Even with the two rates known, the outlet measures K/(μ φ L²), so also measure viscosity, accessible volume, effective area, pressure drop and path length independently. A positive wetting or entry barrier would require another pressure sweep including zero discharge and a reversal test for hysteresis. A valve is not a measured capillary law.

## What does a collected layer do?

[Huppert (1982)](https://doi.org/10.1017/S0022112082001797) motivates the viscous shallow-current limit. For one horizontal coordinate x, depth h and fixed width W, take no slip on the level bed, no tangential stress above and hydrostatic pressure. Viscous balance integrated over depth gives flux per unit width

    q = −ρg h³ ∂x h / (3μ) = −D ∂x(h⁴),    D = ρg/(12μ) [1/(m s)]
    ∂t h = −∂x q,                           q [m²/s].

The closed-end finite-volume flux transfers depth D Δt (hL⁴−hR⁴)/Δx² between neighbouring cells. Heat is advected with the donor, then a wetted cell exchanges sensible energy with the plate via exponential relaxation over ρ cp h / hcontact seconds. Temperature is depth-averaged, and it has no feedback on viscosity in this benchmark. Dry cells have no probe temperature. Numerical positivity is checked with 8 D max(h)³ Δt / Δx² ≤ 1. Reject unstable requests.

Potential energy is ρg W Δx Σ h²/2. Its discrete loss equals the sum of interface depth transfers times the corresponding left-minus-right heights, less half the sum of squared cell changes, all multiplied by ρg W Δx. The dissipated energy leaves to an ideal external sink. It is not also credited to the liquid. In the nominal second fixture the total initial gravitational budget is about 65 µJ, tiny relative to the several joules supplied by the plate. Placement resets potential energy externally. Only liquid mass and sensible enthalpy pass from fixture to fixture.

The compact similarity solution used here follows by direct substitution. Let R=40 mm, H=1 mm, t₀=3R²/(40DH³), u=(t/t₀)^(1/5). Then

    h = H/u [1 − (x/(Ru))²]₊^(1/3),      rms(x) = Ru √(3/11).

Both reference profiles use cell averages by 2048 midpoint samples per cell. The exact second moment provides another check independent of profile quadrature. The zero-flux ends stay far from the similarity support. At 4t₀ and 16,000 steps, relative integrated absolute error falls from 0.8881% at 40 cells to 0.03377% at 320. At 160 cells, increasing from 1000 to 16,000 steps slightly **raises** this error from 0.08221% to 0.08357%. Successive changes in RMS distance roughly halve. Spatial and temporal errors can partially cancel. No convergence order for a singular contact line is asserted.

The separate gate release starts abruptly. Inertia near the gate, adhesion, surface tension and edge slope are unresolved. Even when gravity dominates on the bulk length, capillarity can dominate near an edge. A measured surface tension σ would enable a local Bond number ρgℓ²/σ, with the relevant local length ℓ. No wetting threshold has been fitted. Tiny positive numerical tails make a “wet area” based on h>0 unreliable, including for heat exchange. Use mass-weighted RMS distance, monitor the heat integral with refinement and measure spreading profiles and contact angles separately before applying this to cookware.

## Animal tissues and identifiability

The [Lipids I tissue register](../lipids/Rendering-and-cheese.md) distinguishes fat from chicken skin, whole skin, abdominal fat and beefburgers. Here the [Piette et al. experiment, Table 1](https://doi.org/10.1093/ps/80.4.496) is a two-factor benchmark. For 20 kg batches the authors report mean recovered fat relative to starting skin lipid, ± SE in percentage points, n=18 as printed. Comminution, heating and centrifugation are part of the observation. The settings refer to a grinder plate or a knife setting, not a measured pore radius. Observations from the same production run may covary.

| Chicken skin | 50 °C | 80 °C | Difference in percentage points |
|---|---:|---:|---:|
| Ground, 9.5 mm | 51.5 ± 3.0% | 76.5 ± 3.7% | +25.0 |
| Homogenised, 0.2 mm | 87.3 ± 3.2% | 89.6 ± 2.8% | +2.3 |

[tissue.py](tissue.py) keeps a 1-unit initial lipid inventory. An accessible fraction u and conditional collection efficiency v give inaccessible 1−u, accessible but uncollected u(1−v) and collected uv. Any u from the observed recovery to unity supplies a valid allocation. No dwell time, accessibility mechanism, crystal content or butter parameter has been inferred.

Two restrictive descriptions fail on these means. A common additive temperature effect would have zero difference in differences. The observed contrast is −22.7 points. A separable product of one temperature factor and one grind factor would have a zero determinant. The determinant is −2064.05 squared points. Varying each mean within its printed one-SE interval gives a contrast between −35.4 and −10.0 points and a determinant between −3048.3 and −1086.68. The extrema occur at corners because each expression is separately linear in each input. This rectangle has **no assigned coverage**. The exercise tests descriptions of the means, not significance, mechanism or individual outcomes.

Two cross-checks argue against simple transfer. [Evans and Ranken (1975)](https://doi.org/10.1111/j.1365-2621.1975.tb00007.x) report about 20% loss for soft pork jowl and up to about 80% for hard flare fat with heating to 80 or 100 °C. Initial softness is insufficient to rank loss. [Direct porcine tissue DSC](https://pubmed.ncbi.nlm.nih.gov/22061895/) compared subcutaneous, intermuscular and kidney leaf samples with their extracts at 5 K/min from 4 to 90 °C. Peak and completion temperatures varied with tissue. These are distinct experimental histories. Neither study supplies a common pressure or a drainage coefficient.

For matched adjacent tissue aliquots measure initial lipid, water and structural integrity. Pair calorimetry with destructive measurements at intermediate times of retained lipid and a separately defined gently extractable fraction. Measure free drainage before centrifugal recovery, then assay pellet, vessel deposits, oil composition and entrained water. Log local temperatures, shrinkage and pressure fields. Vary disruption at fixed temperature and collection drive at fixed disruption, and reserve a lot and pressure level for prediction. An extra extraction can itself break cells, so include a no-centrifuge blank and independent histology. No bare-pan tissue prediction follows until those distinctions are observed.
