# What can you learn by changing the outlet?

A saturated column can look stiffer when the collector throttles the flow. It can also recover some of its height by taking water back. In this example both the storage of the receiver and the resistance at its outlet are explicit. The moving piston is permeable. The opposite face is sealed.

[Methods notebook](Notebook.md) · [Core source](../../engine/core/src/main/java/org/gastronomica/ConfinedColumn.java) · [Protocol](Column.java) · [Measurements](evidence/README.md) · [Inverse problem](recovery.py)

## Fixture register and interpretation

These are synthetic controls, informed in part by printed coefficients. They do **not** reproduce a tested plug. The silk specimens in [Kluge et al.](https://pmc.ncbi.nlm.nih.gov/articles/PMC2953276/) drained at both ends after 12 h under tare. Their 24 h steps do not identify rapid response, unloading or a 360 s single-drain run.

| Symbol | Value | Basis and limits |
|---|---|---|
| φ₀, α, β | 0.941, 40 kPa, 7 | Initial liquid volume fraction inferred for an 8% w/v silk gel and equilibrium fit. See [source and uncertainty](evidence/register.json). |
| k₀, n | 9.78 × 10⁻¹² m²/(Pa s), 18.72 | Mobility fit from the same study. Includes viscosity. Original saline near 22 °C, 2.9 to 25.2 kPa load bands. Low stress, heterogeneous layers, instantaneous elasticity and reversal are extrapolation tests. |
| H, A | 4 mm, 100 mm² | Arbitrary confined test dimensions for a measurable stroke. Incompressible skeleton and liquid, initial 376.4 µL of liquid, all pore liquid connected. No density or inaccessible fraction fitted. |
| C, V₀ | 2 µL/kPa, 30 µL | Hypothetical line storage and stock. Linearised, allows return, requires strictly positive liquid throughout. |
| R, G | 10¹² Pa s/m³, 10⁻¹³ m³/(Pa s) | Assumed series inlet resistance and external conductance. C/G = 20 s. The receiver and estimated initial hydraulic diffusion time H²/(α k₀) ≈ 41 s are intentionally comparable. |
| L | 0 to 7.5 kPa in 20 s, hold to 160 s, unload to 2.9 kPa over 20 s, hold to 360 s | End-of-step stress held over each increment. No inertia, friction, gas, thermal history, viscous skeleton, plasticity or fatigue. Negative **gauge** pressure can develop during return. No cavitation criterion or desaturation physics. |
| N, Δt | 32, 0.25 s | Equal reference layers, records every 5 s. Numerical sensitivity below. Inputs controlled, no inferred error bars. |

## Equations and audit

For reference material coordinate X, current position x(X) = the integral of J from zero to X. J = ∂x/∂X = 1−e. Positive e is compression. Each layer of reference volume V = AH/N has fixed solid volume V(1−φ₀), current volume VJ, current liquid volume V(φ₀−e) and porosity (φ₀−e)/J. The model forbids e < 0 or e ≥ φ₀. Its bulk density, if constituent densities are given, is [ρs(1−φ₀)+ρl(φ₀−e)]/J. A label fixed to the skeleton need not follow the liquid.

Under equilibrium of axial force, p = L−σ, σ = α(J⁻ᵝ−1)/(βJ), k = k₀(1−e/φ₀)ⁿ. The linear control instead uses σ = αe. Stored strain energy per reference volume is Ψ = α[exp(u)−1−u]/β² for u = −β log J, or αe²/2 in the linear control. Thus dΨ/de = σ. There is no general 3D elasticity here.

At each internal face let q = (p_left−p_right)/(r_left+r_right), where r = J_old H/(2NAk_old). Each r has units Pa s/m³. Use zero influx at X = 0 and r_last + R against chamber gauge pressure P at X = H. The bath is a large zero-gauge supply and sink. The exact discrete balances are

~~~text
V Δe_i = Δt (q_right − q_left)
C ΔP   = Δt (q_piston − G P)
Δbath  = Δt G P                       (signed)
Σ V e  = C P + bath                   (initially unloaded)
~~~

The pressure solve uses a tridiagonal Newton correction with lagged geometry and mobility, end pressures and full nonlinear elastic storage. Stop at maximum local volume discrepancy ≤ 2 × 10⁻¹³ V or refuse after 25 corrections. A fractional step limits a positive strain correction before pore closure. Reject tension, receiver depletion, singular resistances and impossible states. These checks do not certify arbitrary inputs. No general adaptive time step or partial saturation handling is provided.

The external piston work L Σ V Δe equals the change of Σ VΨ + CP²/2, plus Δt [Σ q Δp + G P²] and the backward-Euler defect Σ V(σ_new Δe−ΔΨ) + C(ΔP)²/2 to solver precision. The first loss is hydraulic. The second is numerical. Both are separate from the reported residual. Constant temperature is assumed, with heat from dissipation exported implicitly. No calorimetry is inferred.

## Perturbations

All comparisons use the base except as stated. `restricted` changes G to 10% **after** 60 s. `sealed` keeps G zero. `drained` sets P=0 with no R or storage. `narrow` multiplies R by four. `stiff` halves C. `fixed` removes J from path lengths only. `layered` increases α by half and halves k₀ in the outlet quarter. `constant` imposes the separate head-test mobility at all loads. `linear` uses a fixed metric, 1 kPa step, linear law, constant k₀ and immediate drain. The remaining controls test identification below.

| At 160 s | Piston shortening µm | Chamber kPa | Added chamber µL | Bath µL |
|---|---:|---:|---:|---:|
| Base | 363.346 | 0.863 | 1.726 | 34.609 |
| Restricted | 278.363 | 3.312 | 6.624 | 21.212 |
| Sealed | 121.574 | 6.079 | 12.157 | 0 |
| Immediate drain | 412.450 | 0 | 0 | 41.245 |
| Layered | 337.817 | 0.846 | 1.692 | 32.090 |
| Constant | 353.827 | 1.087 | 2.174 | 33.208 |

The restricted chamber stores **more** while the specimen expels **less**. With a fully sealed outlet, zero bath signal coexists with withdrawal from the column. The base bath record falls to 24.085 µL by 360 s. That return is possible only with a wetted connection to a supply. A detached drip tray would require a different boundary.

## Non-uniqueness and synthetic recovery

1. `scaled` multiplies L, α and R by 2 and divides k₀, C and G by 2. Pressures double, every flow and stroke stays identical. Chamber pressure differs by up to 3.940 kPa on the saved grid. A measured absolute load or pressure rejects the ambiguity. A measured force is particularly valuable here, since the construction changes the applied stress. `calibrated` fixes **absolute** G to the base setting after 60 s, breaking the scaling and separating the bath records by up to 3.741 µL.
2. `flat` and `lessPore` set n to zero. Reducing φ₀ to 0.75 now changes inventory by 76.4 µL and leaves the other observables unchanged even with known force. The two different skeletons deliberately have the same constitutive coefficients. This is a counterexample to uniqueness, not evidence that porosity has no effect.
3. [The recovery experiment](recovery.py) uses 32 base snapshots from 5 to 160 s, with exact geometry, β, φ₀, n and imposed sensor positions. Through-origin regressions recover α from L−p and the unit stress, k₀ from interior pressure drops and flows using the previous strains, R after subtracting the outlet half-cell resistance, C from A·shortening−bath versus P and G from bath rate versus P. Four internal faces and three local stress samples are used. Local flows and lagged cell strains here are synthetic observations. Inferring them with the model under test would be circular.
4. A second solver eliminates P, assembles the generally asymmetric strain Jacobian and predicts the unfit restricted case. Exclude 12 pre-switch observations shared with training. On 60 post-switch observations from 65 to 360 s, maximum differences are below 1.3 × 10⁻⁹ Pa in P and 5.3 × 10⁻¹⁴ in strain. Both codes solve the same discrete equations. Noiseless recovery here is a code test.
5. In 400 seeded perturbations the 10th and 390th ordered estimates divided by truth span about 0.967–1.040 for k₀, 0.980–1.021 for R and 0.989–1.010 for C. Assumed independent normal standard deviations are 10 Pa for load and pressures, 1 µm stroke, 0.1 µL bath, 0.001 µL/s flows and 10⁻⁴ strain. These are hypothetical precision tests. Correlated drift, errors in predictors, disturbance by ports and structural model error are omitted. These intervals cannot be used as physical confidence limits.

## Refinement and restarts

For linear one-face drainage the mean degree U of consolidation is one minus the sum over positive odd m of 8 exp[−α k₀ m²π² t/(4H²)]/(mπ)². At 128 layers and 1/16 s the maximum absolute error at the 5 s records was 0.0006343 or less. At 64 layers reducing Δt from 1 to 1/16 s lowered it from about 0.00998 to 0.0006715 or less. At fixed Δt the time error remains. For the nonlinear base, successive maximum changes of stroke were 0.2372, 0.0597, 0.0149, 0.00374 µm over 8–128 layers at 1/16 s. Halving Δt from 1 s down to 1/16 s at 64 layers gave 1.285, 0.644, 0.323, 0.162 µm changes. The cumulative integration defect fell from 2.163 to 0.136 µJ. No continuum accuracy is assigned to the model coefficients.

[Independent audits](audit.py) use 2,576 snapshots from 36 histories, including four fresh JVM resumes. All-step maxima are 1.99 × 10⁻¹⁷ m³ global volume error, 9.98 × 10⁻²¹ m³ local error and 6.11 × 10⁻¹⁸ J work residual or less. Resumes at 60 s with 100% and 10% outlets recover the corresponding suffixes byte for byte. The binary checkpoints store all strains, time, load, receiver pressure, signed bath, cumulative work, losses, a protocol identifier and SHA-256. They require the matching base solver and fixed setup. They do not authenticate an untrusted sender. A changed byte and unsupported outlet setting are explicit refusals.

## Which original band can cross the piston?

[Crossing.java](Crossing.java) tests the first 160 s, before reversal. Label liquid initially between 0.4 and 0.6 mm below the piston. Under one-dimensional saturation, no bypass and zero physical dispersion, order is preserved. The sealed end fixes the integration constant. The 37.64 µL of clear liquid above the tag must cross first. The ordered integral through the piston is the positive excess over this amount, capped at the initial tag volume, 18.82 µL. Separately transfer a cell-average tag with the same face fluxes from the upstream cell. Check outgoing availability before applying simultaneous transfers. Both then use the well-mixed chamber's beginning-of-step concentration for bath outflow.

At 1/16 s the base expels 36.33458 µL at 1,280 layers, insufficient for a tagged arrival. The donor still exports 0.64110 µL of tag, including 0.03783 µL reaching the bath. At 20 layers it exported 5.68629 µL. At 80 layers reducing Δt from 1 to 1/16 s **increased** the donor export from 3.7744 to 3.8802 µL. In the calibrated case with 160 layers, 38.4151 µL leaves. The ordered result is 0.7751 µL of tag across the piston but only 0.01156 µL in the bath. The apparatus can thus hide a true arrival as well as numerical mixing can invent one. These 35 comparisons do not prove that a real labelled solute travels without dispersion. See the [moving-coordinate tracer tests](transport/README.md) for unloading and physical dispersion controls.
