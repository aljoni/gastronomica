# Lipids VII · Where does water leave a warm specimen?

A porous specimen can lose water into a collector, into a receiver that has not yet emptied, or to the atmosphere. A mass reading on its own cannot distinguish these routes. Here a top surface exchanges water vapour and energy with prescribed air. A finite plate and two basal receivers remain coupled to the [Lipids VI constrained three-dimensional specimen](../../lipids-vi/Mechanics.md). The earlier calculations are unchanged.

This is a **synthetic sensitivity study**. It starts warm, represents two liquids in one pressure field and allows only one global mechanical degree of freedom. It neither estimates the cooking loss of a joint of beef nor validates a physical specimen. A centre reading of 70 °C is a comparison event only. There is no food safety interpretation.

## Reproduce from the repository root

Use a JDK 21, Python 3.9+ standard library and POSIX shell. Supply an existing writable directory and two unused child names. For the complete study use both runs. For a smaller run omit the fine command, the final fine argument to the viewer and the combined manifest check.

~~~sh
out=/absolute/path/to/working-space
sh research/lipids-vii/thermal/run.sh "$out/main"
sh research/lipids-vii/thermal/run.sh "$out/fine" fine
python3 -IB research/lipids-vii/thermal/view.py "$out/main" "$out/Thermal.html" "$out/fine"
manifest="$PWD/research/lipids-vii/thermal/reference.sha256"
(cd "$out" && shasum -a 256 -c "$manifest")
~~~

Open **Thermal.html** locally with JavaScript enabled. The page embeds all audited history rows in one file. No network or running solver is needed. Choose a question or two different runs. The opening comparison marks separate first crossings. Click the plot or move the slider for a common time. The lower panel exports exact recorded CSV rows for each selection. Playback is a viewing rate over minute samples, independent of solver speed. Connecting lines do not add calculated states. The viewer generator requires the matching reference histories and a completed audit report.

The manifest checks both runs. On a GNU system use `sha256sum` if necessary. Each invocation compiles the existing Core, V and VI sources and the two new classes into its own directory. The study requires no GUI, third-party library or network service. A failed invocation can leave partial outputs. Keep these for diagnosis, then rerun to a fresh directory. Only a successful exit and `audit.json` indicate a finished audit. The [reference hashes](reference.sha256) concern Java CSV files on Apple Silicon with OpenJDK 21.0.13.1. Investigate a byte difference before drawing a conclusion about numerical equivalence.

* **main** has 30 three-hour runs, including nine controls that must reproduce the corresponding [VI hashes](../../lipids-vi/reference.sha256) byte for byte. It uses 768 or 6,144 cells. **fine** adds four runs at 6,144 or 20,736 cells, all with 0.5 s steps.
* **history.csv** contains every simulated minute plus the first completed step at or above 70 °C in the central 20 mm reference cube. The same material aperture follows the motion. It is not a fixed laboratory probe. The `hit70` flag marks the crossing. `W_*` and `L_*` are water and lipid **kg**. `*_mark_now` includes retained, mobile and collected enriched-origin material outside the vapour ledger. `*_wells` excludes cups. The `patch_*` columns refer to water vapour from one 10 × 10 mm reference tile at x = 50–60 mm, y = 30–40 mm on the top, integrated over its subdivisions and current area. In the default mask this initially lean tile touches an enriched neighbour. The cap variant changes the mask. `J` is the volume ratio, `alpha` is a dimensionless mean driving state and `peak_Pa` a running pressure maximum.
* **faces.csv** samples the positive-side top central face cell just **before** each minute-boundary transfer while active, from 60 to 8,940 s. Its physical footprint changes under refinement. It is for reconstructing the boundary operator, not a fixed-patch integral. `split_C` is an intermediate temperature. **properties.csv** samples the Core water correlations. **audit.json** gives independent balance and root checks. All run values are predictions or derived diagnostics.

## Experimental definition and evidence boundaries

| Input | Value and units | Standing |
|---|---|---|
| Reference dimensions, density | 120 × 80 × 80 mm, 900 kg/m³, 691.2 g | Prescribed test specimen. The same initial masks are subdivided. See the [V constitutive register](../../lipids-v/Formulation.md). |
| Starting temperature and phases | 55 °C throughout. Liquid water and liquid lipid. | No cold start, lipid fusion, freezing, condensation or boiling. The matrix and boundary calculation must remain within 55–90 °C to roundoff. |
| Heating | Air steps to 90 °C or ramps linearly there in 4,500 s. Plate initially 55 °C. At 9,000 s the bed is lifted, air returns to 55 °C and vapour exchange is disabled for the 1,800 s hold. | Prescribed histories. The basal outlets from bed to wells close on lift. Liquid already in the wells may still reach the cups. Air still exchanges sensible heat. |
| Heat transport | Surface coefficient 14 W/(m² K), matrix conductivity 0.45 or 0.23 W/(m K), water heat capacity 4,180 J/(kg K). | Inherited V/VI assumptions, unchanged finite thermal plate, heat capacity and contact laws. Fixed conductivity within a material label remains an approximation under drying. |
| Vapour transfer | Pressure-based coefficient 0, 10⁻⁸ or 2 × 10⁻⁸ kg/(m² s Pa), air relative humidity 0.10 or 0.20. | Contrast based on the [VI coupon](../../lipids-vi/Surface.md). No local air velocity measurement, fit or claimed probability interval. Fixed relative humidity during a ramp means changing prescribed partial pressure. |
| Active area | Exposure factor 1 or 0.5 times the mobile water volume fraction to power 1 or 2. | Competing hypotheses. The first supposes a representative area fraction. The square adds an accessibility penalty. Neither follows from mobility alone. On exposed liquid the activity is assumed 1. No oil masking, bound-water equilibrium, dissolved salt, dry layer or resolved menisci. |
| Kinematics and flow | Projection determinant J, vertical pitch fixed, inherited common pressure and mobile conductances. | [VI model](../../lipids-vi/Mechanics.md). The fixed control restrains horizontal motion. Thermal exposure initiates mobilisation. No gas pressure feedback or independent vapour flow inside the specimen. |

## Governing treatment

At one current top face let T denote the cell temperature, A the air temperature, θ the interface temperature, d the reference pitch, S = J d² the current face area, G = 2k/d and h the air heat transfer coefficient. With mobile water volume Vₘ and exposure parameters e and b, define

~~~text
f = e [Vₘ / (J d³)]ᵇ
j = kₚ f [p_sat(θ) − RH p_sat(A)]                            kg/(m² s)
G(T − θ) + h(A − θ) = j [L(θ) + c_w(θ − T)]               W/m²
θ_dry = T + h(A − T)/(G + h)
~~~

The right side is the cost of vaporising a kilogram already supplied to the interface as liquid at T, times the mass flux. For positive flux the demand increases with θ and the heat supply decreases. [EvaporatingFace](EvaporatingFace.java) solves this scalar equation with safeguarded Newton iteration. It checks the actual [Core water correlations](../../../engine/core/src/main/java/org/gastronomica/Thermal.java) at every accepted root. Zero conductance for mass or zero accessibility gives the analytical dry-face temperature. Equal temperatures at saturation give zero flux. Condensation, cold inputs, out-of-domain interface temperatures, an unresolved root or insufficient stock are refused. No transfer borrows from future mobilisation.

[ThermalVII](ThermalVII.java) transfers Δm = S j Δt from mobile water only. The fractional origin is the donor mobile proportion. A vapour ledger receives Δm [c_w θ + L(θ)] J relative to liquid at 0 °C. With cell capacity C and no surface heat store, apply the correction

~~~text
(C − c_w Δm) T* = C T + h S (θ_dry − θ) Δt − Δm [c_w θ + L(θ)].
~~~

The unchanged VI update then supplies the ordinary dry sensible heat evaluated at T*, evolves structure and retention, transports mobile liquid and solves the constrained geometry. This is a first-order split. The slight change in dry heat between T and T* is included in the actual air ledger. The correction tends to the coupled boundary balance as the timestep decreases. Subtracting the full latent cost a second time would break the energy balance.

The pore potential falls when mobile water leaves at fixed neutral capacity. This fall is recorded separately as dissipation to the mechanical bath. No loss is credited to sensible heat. The independent audit checks

~~~text
water in specimen + wells + cups + vapour = initial water
lipid in specimen + wells + cups = initial lipid
same two equations for the enriched-origin subset
E + sensible_vapour + latent_vapour = E₀ + dry_air_heat + extra_air_heat
elastic + VI_loss + pore_loss = applied_work
~~~

E includes specimen, plate, wells **and** the sensible enthalpy exported to cups. The actuator work and gas boundary are externally prescribed. No chamber dynamics, radiation, liquid redeposition, basting, receding front, or vapour recovery is represented.

## What the numerical experiments show

### A similar centre reading conceals different histories

The 20,736-cell calculations at 0.5 s give the following first completed steps. Small differences from 70 °C are retained. No interpolation or tuning of boundary histories is applied.

| Air programme | Time s | Aperture °C | Mean exposure | Retained water g | Mobile water g | Well water g | Cup water g | Vapour g | Cup lipid g |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Step | 4,399.5 | 70.00027 | 0.37710 | 401.981 | 34.785 | 0.758 | 3.778 | 0.642 | 0.359 |
| Ramp | 6,781.5 | 70.00073 | 0.37388 | 402.322 | 34.632 | 0.758 | 3.606 | 0.628 | 0.328 |

The ramp took 2,382 s longer to cross the threshold yet yielded slightly less vapour at that event. The 0.0145 g difference exceeds the 6,144-cell difference of 0.0127 g. A precise small difference cannot be claimed from this resolution study. At the common 9,000 s lift time the cumulative amounts diverge more substantially, 3.3544 versus 1.7231 g, with 7.734 versus 3.978 kJ of latent demand. The ramp centre subsequently rises from 76.98 to 77.89 °C while the step centre falls from 81.50 to 80.78 °C. Both changes occur with evaporation already disabled.

### Weighing the cups alone misses two distinct losses

These are the final 10,800 s states, 768 cells at 4 s, step heating. All cases use the same initial total constituent masses. Open means top vapour exchange enabled. The `sealed` design closes the *well outlets* independently.

| Design | Water in cups g | Water in wells g | Vapour g | Centre °C |
|---|---:|---:|---:|---:|
| Moving, no vapour | 16.054 | 0.135 | 0 | 81.819 |
| Moving, open | 15.865 | 0.134 | 3.379 | 80.603 |
| Fixed, open | 14.211 | 0.133 | 3.390 | 80.611 |
| Quarter vertical conductance, open | 9.276 | 0.127 | 3.349 | 80.693 |
| Hydraulic conductances in specimen and to wells divided by 1,250, open | 0.128 | 0.063 | 3.280 | 80.793 |
| Locked internal and basal hydraulic edges, open | 0 | 0 | 3.279 | 80.794 |
| Sealed well outlets, open | 0 | 8.550 | 3.396 | 80.665 |
| Enriched top cap, open | 19.358 | 0.137 | 1.285 | 81.228 |

Zero collection therefore admits both substantial well storage and no well entry at all. Even with locked edges the top tile can lose locally mobilised water. The cap simultaneously changes water availability, thermal properties and transport. Its result cannot identify a single cause.

### Surface ambiguity and numerical sensitivity

Halving either e or kₚ gives **identical calculated history columns** and 1.9471 g terminal vapour in the moving coarse step case. Only their product enters the equations, so higher temporal resolution cannot resolve them. Changing the active fraction from linear to quadratic at full rate gives 0.4040 g instead of 3.3786 g. Doubling RH from 0.10 to 0.20 gives 2.9292 g. These are sensitivity contrasts, not uncertainty intervals.

At 768 cells, step-run vapour falls from 3.378574 through 3.376833 and 3.375963 to 3.375528 g at 4, 2, 1 and 0.5 s. The successive differences approximately halve. Ramp results similarly go from 1.689092 to 1.688744 g. This supports first-order temporal behaviour in these observables. The extra air heat correction alone depends on pitch because θ_dry approaches T as the vertical half-path vanishes. Only the total heat and vapour accounting have the intended physical interpretation.

| Cells at 0.5 s | Step vapour g | Step enriched-origin vapour g | Step tile vapour mg | Enriched share of tile vapour % | Ramp vapour g |
|---:|---:|---:|---:|---:|---:|
| 768 | 3.37553 | 0.14014 | 28.442 | 0.2156 | 1.68874 |
| 6,144 | 3.38846 | 0.12325 | 28.964 | 0.1952 | 1.72644 |
| 20,736 | 3.35440 | 0.10511 | 28.830 | 0.1839 | 1.72313 |

Grid refinement is **non-monotone** for total evaporation. The volume sampled at a boundary cell shrinks with pitch, the hydraulic network changes and pressure-driven donor mixing changes too. The total step-run vapour varies by about 1% across the grids, yet the enriched-origin component drops by about 25% from coarsest to finest. The marked fraction on a fixed reference tile also changes. Material accounting can close without a converged spatial attribution. These tags carry fractional origin, never individual trajectories.

### Verification

All nine closed-top controls reproduce the VI histories. Across both batches, 6,188 states passed the mass, energy, origin and admissibility checks. The largest absolute discrepancies were below 2.06 × 10⁻¹³ kg for liquid plus vapour, 4.11 × 10⁻¹⁵ kg for marks, 1.02 × 10⁻⁷ J for thermal energy and 2.31 × 10⁻¹⁴ J for work. The largest individual evaporation debit was under 0.044% of its available mobile water per step. These are observed errors, not relaxed thresholds.

[Independent audit](audit.py) reconstructs 3,725 face samples by bisection in Python using the unsplit flux equation and reconstructs the split heat update. The largest face temperature discrepancy is below 1.52 × 10⁻¹⁰ °C. This independently checks the boundary operator, not all of VI. Dry-resistance and saturated equilibrium checks plus four required refusals run before either batch. The signed thermodynamic balance is tested independently from the numerical correlation checks.

## Physical references and next measurements

* [NIST IR 5078, Table 1](https://nvlpubs.nist.gov/nistpubs/Legacy/IR/nistir5078.pdf#page=11) gives saturation pressure 15,762, 31,201 and 70,182 Pa and latent enthalpy 2,369.8, 2,333.0 and 2,282.5 kJ/kg at 55, 70 and 90 °C for pure water. Core differs by up to 0.043% in pressure and 0.143% in latent heat at these three anchors. These are property checks against tabulations. They establish neither tissue activity nor a transfer coefficient.
* [Shahraeeni et al., discrete-pore wind tunnel, §18](https://doi.org/10.1029/2012WR011857) varied air velocity from 0.75 to 4.1 m/s above a sand bed. Pore spacing and the external boundary layer can produce nonlinear evaporation. [Non-isothermal pore calculations](https://doi.org/10.1002/2013WR014384) couple sensible conduction around wetted pores to the latent demand. The area laws used here resolve neither mechanism. No sand properties have been transferred to tissue.
* [Teleken et al. 2026, Figs 7 and 9](https://doi.org/10.1111/jfpe.70370) coupled pork loin measurements to a model including radiative heating and humidity. Their 77%, 74% and 69% drip shares at oven settings of 180, 200 and 220 °C are **modelled partitions**, not independent measurements of our collecting apparatus. Their permeability contrasts also illustrate why similar thermal histories need not determine liquid outflow. No fitted meat coefficient or empirical partition is adopted.
* [Zhou et al. 2024](https://doi.org/10.1016/j.foodchem.2024.140736) report different melting and crystallisation behaviour after sequential dry fractionation of refined tallow. The reported 44.88%, 33.72%, 13.04% solid cuts and 8.36% liquid remainder close to 100%. They are process yields, not equilibrium solid fractions at three temperatures. In particular the 40 °C cut cannot seed a warming curve for unprocessed tissue. The [VI selective-enthalpy ambiguity](../../lipids-vi/phase/README.md) persists. A cold transport extension needs matched calorimetry, accessible liquid fraction, history and measured composition of both retained and drained material, with a common energy datum. The Lipids I limit and historical safeguards are unchanged.

A practical discrimination test begins with a weighed wet plate at known airflow and humidity. Estimate sensible heat transfer separately on a dry plate. Use a known water surface to estimate mass transfer, then repeat with known masks and the same exposed fraction at different pore spacings. Measure interface temperature and net vapour loss with independent heat and mass balances. Hold back one mask and air speed. If both rates and temperatures cannot be transferred, reject the area law before fitting it to a compliant coupon.

Next use a compliant specimen with sealed sides, measured moving contact area, internal probes, balance under each well and separate cup balances. Synchronise material landmarks, airflow and humidity. Measure outlet vapour or capture condensate with apparatus storage, blanks and leakage corrections. Record runoff and residual well storage separately at lift. Fractional origin would require a recovery-tested independent tracer with a controlled effect on activity and evaporation. The [VI repeated application test](../../lipids-vi/Surface.md) remains separate until supplied water, internal water, oil coverage, tool retention and runoff can be distinguished. A net weight change after application cannot identify absorption or prove a reduction in original-water loss.
