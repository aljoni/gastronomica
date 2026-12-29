# A liquid within a stationary, vented scaffold

**Physical question.** Can gravity, storage pressure, source competition and a changing thermal connection redistribute liquid in three dimensions without losing its origin or the work that produced the motion? [PoreVolume](../../engine/core/src/main/java/org/gastronomica/PoreVolume.java) is a deliberately reduced answer. [Two versioned experiments](volume/Experiments.md) separate motion of already-liquid oil from supply by a phase-changing specimen. Neither predicts an unconfined solid on a frying pan.

## Choice of representation

| Candidate | Decision and reason |
|---|---|
| Structured finite volumes | Use one shared face flux for every conserved label and donor sensible energy. A cubic test box permits exact tilt and rotation checks. Dry receiving cells, multiple deposits and closed external faces work on any axis. Cost in three dimensions can be high. |
| Sparse blocks and adaptive cells | Test evolving refinement in a reduced column and space-varying restriction of actual 3D records. A sparse extension must preserve connectivity, basal flux and unresolved pressure moments, including in nominally empty regions that can conduct heat. |
| Height-integrated sheet | Keep [Lipids X](../lipids-x/flow/README.md) as a useful wetted limit. Depth mixing and a single height per position cannot represent separate buried sources. Its film law is a different boundary value problem. |
| Interface-resolving volume of fluid | Appropriate candidate for bare liquid in gas, including pinning and moving contact lines. Requires fluid momentum, interfacial tension, wetting and a consistent surface-energy budget. [Hirt and Nichols](https://doi.org/10.1016/0021-9991(81)90145-5) give a starting point. A pore occupancy is insufficient for this. |
| Particles, material points and hybrid grids | Potentially useful for transporting solid stress and history through large strains and tool contact. Require a justified network yield and damage law, contact and transfer tests, and control of grid-crossing dissipation. [Sulsky, Chen and Schreyer](https://doi.org/10.1016/0045-7825(94)90112-0) describe the material-point precedent. Avoid adding unconstrained state to this experiment. |

The conserved 3D variables are two dimensionless origin fillings and total sensible energy per cell. Geometry, local capacity, temperature, viscosity, storage pressure, face flux, displacement of the mass centroid, work, accumulated heat and dissipation have separate meanings. There is no momentum, elastic stress or deformation field in this volume. Matrix and liquid share a local temperature. A contributor to a cell can be traced fractionally. Local mixing from numerical transport is a source of error. Two labelled regions can overlap, but this does not resolve coalescing drops.

## Law and numerical update

Take a rigid cube of side L with n cells per edge, pitch d = L/n, bulk cell volume V = d³ and vented pore volume P = φV. At each cell centre r, s = a + b is the fraction of P occupied by oil. Complementary space communicates with a passive reference gas. Pressure p = K s penalises storage. A uniform acceleration g is expressed in the box frame. For a positive-axis link i → j use

    D = K (s_i − s_j) + ρ g · (r_j − r_i)            Pa
    m = k / (φ d² μ_face)                             1/(Pa s)
    F = m D s_up (1 − s_down)                         1/s
    superficial flux = φ d F                           m/s

The upstream cell has higher p − ρg·r. Zero pressure difference gives zero net flux. The arithmetic face viscosity is positive. A label moves at |F| times its donor share, implemented without division by an empty inventory. All exterior mass fluxes vanish. Body force and storage pressure are balanced by drag in an overdamped approximation. An open passage into dry cells follows from this particular vacancy law. No contact angle, suction curve, microscopic slip or pressure threshold can be inferred. This hypothesis uses a saturation-limited flux, inspired by [Bailo, Carrillo and Hu](https://doi.org/10.1137/22M1488703). The following checks apply to this explicit discretisation. We assume no theorem for the complete thermal system.

With T₀ = 30 °C, thermal capacity C = Cᵥ V + ρP s cₚ, store E = C(T−T₀). Each link moves ρP F cₚ(T_up−T₀) W and conducts λd(T_i−T_j) W. Only cells on the base exchange heat with the fixed bath. Wall power is

    s d² (T_bath − T_i) / [ 1/h + d/(2λ) ]

Zero contact means insulation. The sum of s d² on the base is a model contact proxy. The conductivity and matrix capacity are fixed even in an empty cell. No true patch pressure is calculated here. Compare the independently [loaded contact](contact/README.md) experiment.

Mechanical potential per cell is P[K s²/2 − ρs g·r]. Changing g at fixed masses contributes exactly −Σ mass Δg·r to external work. In a step with g fixed, allocate the lost potential to sensible energy using

    Q_i = P [ Δt Σ_faces |F D| / 2 − K (Δs_i)² / 2 ].

The last term is essential for a finite explicit step. Summing over cells recovers the decrease of mechanical energy, including the quadratic storage increment. Directed transport, conduction and wall power use a common old state. We record mechanical loss as an internal conversion. Adding it again on the input side would double count.

The accepted step uses the minimum of the event interval, a step limit and safety divided by the larger of

    6 max_faces(m |D|) + (6 λd + basal conductance)/ (Cᵥ V)
    6 K k / (φ d² min_cells μ)

A factor below one separately bounds donor depletion and consumption of downstream vacancy. Advected sensible energy leaves with its associated mass. The matrix bound covers conductive losses. For local dissipation write |F| = M|D|. Cauchy gives (Δs)² ≤ Δt² (ΣM)(Σ M D²). The second limit keeps Δt K ΣM ≤ safety. Heating can still exceed the material interval. Invalid inventories, negative dissipation or a temperature outside the property interval abort the step before committing the arrays. The clock advances through representable intervals no larger than the chosen bound. Cancellation can leave an accepted prefix on a private worker. The interface only publishes a complete verified pair.

## Parameters and evidence boundaries

| Quantity | Value, origin and applicability |
|---|---|
| Oil anchors | [Garcia Rojas, Coimbra and Telis-Romero](https://doi.org/10.1080/10942912.2011.604889), one sunflower oil, [protocol and uncertainty record](../lipids-x/flow/Evidence.md). Hold 40 °C values ρ = 916.4 kg/m³ and cₚ = 2179 J/(kg K). Use dynamic viscosity 0.041671 and 0.021416 Pa s at 30 and 50 °C with log μ affine in inverse absolute temperature. The 40 °C check is +2.73% in the same study. No property extrapolation. |
| Receiver | 32 mm cube, φ = 0.60, k = 2 × 10⁻⁹ m², K = 120 Pa, Cᵥ = 0.8 MJ/(m³ K), λ = 0.16 W/(m K), h = 120 W/(m² K), 48 °C bath, 32 °C start. All prescribed. The measured 0.162 W/(m K) is for the oil alone. The effective conductivity is a hypothesis. k is deliberately a high-throughput synthetic scaffold value, unrelated to measured fat-crystal permeability. |
| Scaling | At 32 mm, gravitational head ρgL ≈ 288 Pa. The selected stiffness exposes pressure and gravity together. The hydraulic storage diffusion scale kK/(φμ) ≈ 10⁻⁵ m²/s near 30 °C before occupancy factors. A 32 s trial probes redistribution and basal contact. These scale choices define a test, with no fitted confidence limits. |
| Tilt fixture | g = 9.80665 m/s². Horizontal component g sin θ at azimuth α, vertical −g cos θ. θ = 32°, α = 32°, turn at 16 s by default. In eighths of L, origin A occupies [1,4) × [2,6) × [2,6) at 0.72 fill. B occupies [5,7) × [1,5) × [3,7) at 0.60. Initial masses 1.2161581056 and 0.675643392 g. |
| Source fixture | Synthetic single fusion channel, initially crystalline 260 mg at 30 °C. Across 30–42 °C, 85% of the original mass can melt linearly, 15% stays solid. Latent increment 40 kJ per kg transformed. Same liquid property anchors purely for numerical compatibility. Heat supplied at 0.065 W/K times difference to a 42 °C bath. Source temperature never decreases. No experiment supports attributing these settings to a named food. |

## Selective withdrawal and pressure work

[Press](volume/Press.java) heats a confined donor through the existing [MeltSpectrum](../../engine/core/src/main/java/org/gastronomica/MeltSpectrum.java) energy and withdrawal operator. One-way equal parallel ports occupy an 8 × 8 mm square at the top. With coupling step δ, supply pressure pₛ and access coefficient α = 0.22 s⁻¹, a port requests the fraction α δ max(pₛ−p_i, 0)/(120 Pa × number of ports) of then-retained liquid. Draw the sum once. Allocate by positive gaps. A new pressure above supply, no representable increment or insufficient storage refuses admission. This valve law and externally provided pressure are assumed inputs. The material does not generate this pressure by itself.

A parcel carries sensible heat, gravitational potential and an unchanged latent datum 40 kJ/kg into the receiver. Book the external pressure source pₛ ΔV, subtract the exact increase in storage potential K(s_old + Δs/2) ΔV and deposit the remainder thermally. The inlet and donor have the height of the top cell centre. This datum moves by half a cell with resolution. All received material remains liquid even in a colder pore. This explicit retained-phase constraint has no predictive status for recrystallisation. A simulated second comprises heating → withdrawal and admission → receiver evolution, repeated 32 times in the lab. [Four spatially separate sources](coupled/README.md) test whether averaging temperatures or heat inputs hides differences.

The pressure filtration [piston](mechanics/README.md), [thermal contact model](contact/README.md) and source trials are three separate systems. Their parameters cannot be chained into a predictive material. The former two reduce different mechanisms. The source trials actually combine heat, phase change, selective release, redistribution, pressure work, evolving basal occupation and subsequent heating. They do not compute simultaneous free deformation.

## What would decide the next model?

Measure a prepared batch and its processing history, solid fraction and calorimetry before and after loading. On matched specimens measure pressure–displacement loops, recovery after unload, and liquid permeability versus strain independently of release. Characterise the outlet alone using a known fluid, then vary backpressure at a fixed load. Record internal pressure, expelled oil, oil retained in plumbing and residual composition separately. Measure patch area and pressure map alongside heat flux and both interface temperatures. Use the insulated and zero-supply cases as controls. Withhold complete batches and loading schedules. Compare drainage, recovery and contact histories against a constant-resistance baseline. Measure repeatability and instrument drift before setting meaningful predictive thresholds.

A separate free-surface path needs viscosity and interfacial tension, advancing and receding angles on a specified surface, hysteresis and slip tests. [Earlier wetting evidence](../lipids-x/flow/Evidence.md) shows why static angles alone cannot determine spreading. Keep the original 82.525 ms butter boundary and chicken refusals intact. No current result qualifies food safety, a freely deforming butter block, a moving contact line or a physically validated prediction.
