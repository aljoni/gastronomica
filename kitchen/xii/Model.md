# A separate thermal history for suspended water

[Phase XII results](README.md) · [Physical measurements](measurement/README.md) · [Core source](../../engine/core/src/main/java/org/gastronomica/SeededChamber.java) · [Inputs](reference/inputs.csv)

## What the new component changes

[Phase XI](../xi/Model.md) combined suspended liquid and gas in a single thermal reservoir. An assumed area could start collecting water from zero inventory. Interpreting the early area literally as the surfaces of identical droplets implied molecular-scale radii in the [area check](../xi/reference/sites.csv).

This alternative asks what happens **if** suspended liquid is already present. It augments a [FilmChamber](../x/Model.md) with a finite population of identical water spheres, their total mass and one independent temperature. It does not predict that such seeds exist. The film can still start dry. The two paths compete for the same vapour. No ingredient, preparation name or intended motion enters the library. The study client specifies the launch.

A [wind-tunnel study of droplet heat exchange](https://link.springer.com/article/10.1007/s13272-021-00558-y) compares spatial and lumped descriptions. [Measurements and calculations on individual evaporating droplets](https://pmc.ncbi.nlm.nih.gov/articles/PMC10123666/) illustrate the importance of resolving transients. Their apparatus, temperatures, concentrations and gas motions differ from this vapour-rich pocket. Neither study supplies calibrated coefficients for batter.

## Mathematical closure

Use SI units. Temperatures T are kelvin and θ = T − 273.15. Air, vapour, suspended liquid and film liquid masses are a, v, d and l. The backing, film, gas and droplet temperatures are Tb, Ti, Tg and Td. Initial suspended mass d₀, radius r₀ and density ρ define an effective number N.

~~~text
N  = 3 d₀ / (4 π ρ r₀³)
r  = r₀ (d/d₀)^(1/3)
S  = 4 π N r² = 3 d/(ρ r)
Ad = fd S
Gd = κ S/r
~~~

The geometric area S changes with mass. Active fraction fd multiplies only the mass exchange speed kd in m/s. For the FIXED control the exchange laws use S₀ and r₀ throughout. Geometric diagnostics still vary. At d = 0 both transfers stop and the stored temperature is a placeholder. There is no source for new droplets.

For an isolated sphere in an infinite stationary medium of constant conductivity κ, the steady exterior temperature perturbation is proportional to r/R at distance R. Fourier flux gives conductance 4 π κ r per sphere. Heat exchange uses the entire area. This approximation omits gas diffusion transients, flow, thermal shielding, Stefan flow, curvature and accommodation corrections. It cannot describe an interacting or evolving distribution of drop sizes. The mass-active fraction must be measured independently or absorbed into a rate.

Specific enthalpies in J/kg and ideal gas energies follow [Phase IX](../ix/Model.md#inventory-and-energy). The saturation law is the existing pure-water [IAPWS correlation](https://iapws.org/technical-guidance/release/Supp-sat) via WetChamber.

~~~text
ha = 1006 θ                 hv = 2500900 + 1735 θ             hl = 4180 θ
ua = ha − 287.05 T          uv = hv − 461.5 T
Ug = a ua(Tg) + v uv(Tg)    Ud = d hl(Td)
Ui = Ci θi + l hl(Ti)       Ub = Cb θb
p  = (287.05 a + 461.5 v) Tg / V
~~~

Within the suspension substep hold volume V and the initial transfer geometry fixed. Let n be signed water mass entering the gas, positive for evaporation. Primes denote endpoints.

~~~text
v′ = v+n                     d′ = d−n
pv′ = (v+n) Rv Tg′ / V       Rv = 461.5 J/(kg K)
n = min(d, Δt Ad kd [psat(Td′) − pv′] / (Rv Td′))
Qd = Δt Gd (Td′ − Tg′)       Md = n hv(Td′)
Ug′ − Ug = Qd + Md           Ud′ − Ud = −Qd − Md
~~~

The mass law is a provisional linear driving-force model. A warmer droplet can evaporate in gas supersaturated with respect to Tg. Condensation transports vapour enthalpy to the droplet. The diagnostic latent term n [hv(Td′) − hl(Td′)] already enters Md. Adding it again would violate conservation. COMMON imposes Td′ = Tg′ just for this substep, preserves combined energy and infers Qd from the balance. Its conductance field is zero by convention. The following moving solve can introduce a new temperature difference before the next sample.

The implementation solves two linear energy equations for each trial n, then solves the scalar kinetic residual in [−v,d]. A numerical tangent with bracketing falls back to bisection. It tests dry-out directly, checks the final residual against 10⁻¹²(v+d), and rejects solver failure or a temperature outside 273.16–500 K. Bounding trial saturation arguments never overrides the final range check. The range is a numerical guard. Uniqueness for arbitrary inputs is unknown. The [independent audit](audit.py) re-solves the isolated transfer using absolute equations in degrees Celsius and direct bisection at seven starts and three timesteps.

## Film, pressure, leakage and mechanics

One full step composes suspension exchange with one inherited [film and mechanics step](../x/Model.md). CLOUD_FIRST applies suspension first and loads both faces with the final gas pressure. CLOUD_LAST reverses the sequence to test splitting error. Both operators use the full interval for their respective processes. These are first-order approximations to simultaneous evolution. Applied pressure, recorded final pressure and largest mismatch are separate outputs. Even zero mismatch in the first ordering does not imply zero splitting error.

The film uses a corresponding driving force at Ti, effective area fi 2A and speed ki. The external heater supplies zero power. Let Qi be heat from film to gas, Mi the corresponding vapour enthalpy transfer, Qb heat from backing to film, H signed net port enthalpy into the chamber and W pressure work above ambient.

~~~text
V = Vdead + A g              W = (papplied − p0) A Δg         p0 = 101325 Pa
ΔUg = Qi + Mi + Qd + Md + H − W − p0 ΔV
ΔUi = Qb − Qi − Mi           ΔUb = −Qb              ΔUd = −Qd − Md
Δ(K + gravitational + elastic energy) = W − impact − fracture − implicit damping
Δ(v+d+l) = −vapour out       Δa = dry air in − dry air out
~~~

Only gap g changes gas volume. Condensed liquid displacement, surface energy, and liquid and gas inertia are neglected. No droplets escape in this retained-population hypothesis. Entrainment is treated differently in [Phase XI](../xi/Model.md). An unknown amount could leave in practice. Gross condensed and evaporated masses, thermal and boundary transfers, fracture losses and impulses accumulate over the run. Stored energies and inventories are instantaneous.

A fixed port plus a damage-dependent opening feeds the [compressible orifice law](../ix/Model.md#leakage). Effective port = fixed area + ½ × count of previously broken ties × assumed width × max(0,g′−grest). Thus new failures affect the next step. Incoming air is dry. Discharge coefficient 0.7 and slit geometry are inherited assumptions. Only the discharge-area product can be resolved under this law. There is no through-matrix flow here. A wide slit is a stress case. Constant loaded area A even as the seal opens is a further hypothesis.

Thrust (papplied − p0)A, mutual nonpenetration reaction and signed tie force act in opposite pairs. The solid momentum balances include gravity, floor and fixture reactions. Two finite linear ties extend until their tensile force thresholds are exceeded. Failure releases stored energy into a loss ledger. There is no heating from these losses. Fixed faces, fixed base alone or unilateral floor contact are available. Upper displacement equals base translation plus gap change. Solid strain is zero by construction. There is no validation of tensile support in hot batter, sidewall contact, free radial motion, resolved shear or fracture front. The [Phase VII](../vii/README.md) distinction between height and deformation still matters.

## Parameters and experimental status

* The parent states, capacities, transfer coefficients, tie laws and supports are documented in [Phase X](../x/README.md) and [Phase XI](../xi/README.md). Detailed settings are in [inputs.csv](reference/inputs.csv). Film capacity starts at 0.05 J/K plus liquid. Backing capacity is 2.21346 J/K. The clamped diagnostic disables film conduction to backing and gas. The moving launch restores 11.3163 and 0.22633 W/K respectively.
* A hypothetical 0.20 mg population at radius 2 µm and density 1000 kg/m³ starts at gas temperature. This adds water and energy to each parent state. Its geometric area is 300 mm² for about 5.97 million equal spheres. Vary mass by factors of ⅛ and 8, radius by ½ and 2 and temperature by −20 K in separate arms. No physical suspension mass or size distribution is known. The maximum ratio of suspended liquid to gas mass reaches 0.166 in the large-seed arm, cautioning against neglecting inertia and entrainment.
* A = 1131.633 mm². Set ki = 1 m/s and kd = (2A/S₀) × 1 m/s = 7.5442 m/s for the standard seed. With fi = fd = ½ the initial area-speed products match. The 45% comparison uses fd = 0.45, fi = 0.55. These are assumed shares of initial transfer capacity. They describe neither the condensate fractions nor measured areas. Changing seed number leaves kd at baseline unless explicitly varied.
* κ = 0.03 W/(m K) is a scale assumption. [Nurse, McFadden and Coriell, Table I](https://tsapps.nist.gov/publication/get_pdf.cfm?pub_id=911852#page=32) list 0.025 W/(m K) for steam and 0.68 for liquid water at 373.15 K. The radial benchmark uses 0.68. The chamber sweep from zero to eight times the assumed gas conductivity tests effective exchange. The high values are stress cases.

## Spatial checks

[radial.py](radial.py) checks the isothermal sphere assumption separately with no phase change. At one lumped time constant τ = ρ cl r²/(3κ), compare normalised excess temperature against an external reservoir. Bi = κ/κliquid uses radius as length. Fourier time at τ is 1/(3 Bi). Radial eigenfunctions on x = R/r are sin(λx)/x with 1 − λ cot λ = Bi. Projection of unit initial temperature uses the integral of x sin(λx) divided by the integral of sin²(λx) on [0,1]. Ten terms suffice here because higher modes decay exponentially. The finite-volume approximation uses 4–128 concentric shells, a half-cell plus external film resistance, two backward Euler half-steps followed by Crank–Nicolson and 128–2048 time intervals.

This limit tests radial conduction alone. It cannot establish uniform temperature under latent heating. The primary model has no internal gas mesh. We refine time and reverse operator order in eight matched controls.

## Reproducibility contract

The immutable SDC1 checkpoint stores the FilmChamber state and parameters, cloud law, mass and temperature. Caller-owned timing, order, future schedule and cumulative summaries must be restored separately. [SeedBench](SeedBench.java) supplies both orders for eight launches with the same 2.5 µs clock and zero power. It compares midpoint bytes after read, next and final observations and full final bytes in a separate JVM. The branch preserves older checkpoint formats. It does not add this solver to the whole kitchen.
