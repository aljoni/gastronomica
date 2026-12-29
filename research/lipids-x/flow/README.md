# A change of inclination

[Core](../../../engine/core/src/main/java/org/gastronomica/TiltingFilm.java) · [Protocol](Strip.java) · [Inputs](design.csv) · [Evidence](Evidence.md) · [Ledger summary](observations.json) · [Independent reference](integrator.json) · [Capillary control](meniscus.json)

[![Temperature over 25 selected records](../plates/Inclination.jpg)](../plates/Inclination.png)

A thin liquid covers a closed, pre-wetted strip. Raise the right end. Wait 45 seconds, then tip the other way. The fluid near the middle is still travelling left at 1.65 mg/s just before the change. After the command, the new driving gradient gives **34.29 mg/s to the right** with exactly the same cell inventories. This is the overdamped limit, excluding rotational transients and inertia. It is a calculation of redistribution with a moving free surface. No part of the strip starts dry.

## Try the comparison

Open Flow.html in the offline kit. Compare the held and reversed runs at the switch, then at 120 s. Left-half mass starts at 1.64952 g and reaches 1.96538 g at 45 s. At the end it is 1.99461 g if left alone, 1.31000 g after reversal. The two labels designate halves of the **initial** strip. Compare fields across resolutions before interpreting a label. Colour is a quantitative encoding. There are no particle trajectories.

## Balances

Rigid support length L = 0.120 m, model width W = 0.030 m, initially uniform depth 0.001 m. x points right about the midpoint. On a uniform grid of spacing d, depth h is measured normal to the support. Centre elevation potential per unit mass derivative divided by g is the free-surface head z = x sin α + h cos α. With no slip, no surface shear and local hydrostatic pressure, depth integration of Stokes flow yields the mass rate across a face

~~~text
F = ρ W D (z_left − z_right) / d
D = ρ g (h_l + h_r)(h_l² + h_r²) / [6 (μ_l + μ_r)]
~~~

The cubic is a divided-difference mean. It gives D = ρ g h³/(3 μ) for equal states. D has units m²/s. The exact wet equilibrium has constant head. There is no imposed transfer fraction. Each outgoing mass carries the donor's two label proportions and sensible enthalpy c T with zero at 0 °C. Axial thermal conductance is k W (h_l+h_r)/(2d). No flux crosses either end. Each cell exchanges heat through H W d with one isothermal, finite 16 J/K support. No applied heater, shaft work on the fluid other than tipping, sensible evaporation or ambient losses.

Mechanical potential is U = Σ m g (x sin α + h cos α/2). At a turn, external work equals the change in U with masses fixed. Between turns, the dissipated energy per step is the face sum g Σ |F| Δt |Δz| minus g cos α Σ (Δm)²/(2ρ W d). This includes the exact quadratic storage correction. The support receives this energy, even in the zero **conductive** contact test. That partition is an explicit assumption. The combined audit checks U + liquid sensible heat + support sensible heat against the initial total plus applied work. The signed residual remains visible.

Explicit finite volumes use the minimum of the next event interval, time limit and safety factor divided by the fastest of three rates. These are 2 cos α max(D)/d², the largest donor fractional outflow rate plus thermal row rate, and total contact conductance divided by support heat capacity. For two faces per cell the squared net transfer is bounded by twice the sum of squared face transfers. Substitution bounds the quadratic correction by the first rate times Δt times the linear term. The chosen safety ≤0.95 also leaves positive donor mass and nonnegative explicit heat weights. A dry cell, depth below the 1 nm numerical refusal floor, invalid temperature or negative dissipation fails before accepting that step. The floor is not a wetting model. Earlier accepted steps remain. The continuum approximation may fail well above this floor.

## Verification and what goes wrong

* [JUnit controls](../../../engine/core/src/test/java/org/gastronomica/TiltingFilmTest.java) include stationary heat exchange, hydrostatic slope, small-amplitude cosine decay, work and reversal. [Additional independent checks](Verify.java) cover conduction, both flow signs, invalid step rollback, interruption, barrier replay and changing d at constant Δt. The 1 s barriers are part of the protocol. Changing them can change Euler subdivisions. Display rate never changes these barriers.
* 19 × 121 recorded states. Maximum combined origin drift 5.73 × 10⁻¹⁷ kg, maximum absolute combined residual 2.18 × 10⁻¹¹ J. The default dissipates 4.41 µJ over 120 s. Reconstructed fluxes, mass, sensible heat, potential, work and dissipation are checked from CSV. Timings on one Apple M2 Max were 11.36 s wall for all 19 runs **including** writing records, 272,171,008 bytes peak RSS. The 48-cell turn took 10,545 steps. Runtime depends on compilation, disk, load and output.
* With a fixed 1/1024 s step, 12→24→48→96 cells change mass on the left by a maximum over time of 1.196, 0.298 and 0.074 mg per successive pair. The corresponding changes for label A on the left are **43.68, 33.35 and 24.34 mg**. Compare with a single sharp interface ordered by cumulative mass at each time. Half the absolute cellwise label difference in the coupled space/time study falls from 139.95 mg at 24 cells to 37.03 mg at 384. This diagnostic assumes a one-dimensional order-preserving plug. Depth-dependent velocity and physical mixing are unresolved. It exposes numerical spreading of the advected label. It cannot measure molecular diffusion.
* At fixed 48 cells the maximum paired left-mass differences fall from 0.08594 to 0.04306 to 0.02154 mg when successively halving the timestep safety factor. Label gap actually **increases** slightly. [Independent integration](reference.py) solves the semidiscrete system in total mass, energy and marker mass, eliminating support temperature by conservation. Across 24 cells the maximum depth difference against DOP853 fell from 1.596 to 0.403 µm as safety fell from 0.8 to 0.2. The corresponding temperature discrepancy fell from 0.00680 to 0.00171 K. This check shares a spatial law.
* Changing only the viscosity inputs at 32 °C liquid and 39 °C support changes the predicted 45 s left mass by 30.49 mg. Reducing contact from 75 to 5 W/(m² K) in the warmer experiment changes it by 14.26 mg. Measurement choice can matter far more than the integrated mass refinement error.

## A separate capillary challenge

[meniscus.py](meniscus.py) tests pressure curvature at fixed 25 °C. Small slopes, a neutral end slope and impermeable ends are prescribed, without a contact-angle fit. B is the centre-to-centre first difference divided by d. K = cos α I + γ BᵀB/(ρg). Head becomes K h + x sin α. With previous-state face mobilities M, solve

~~~text
(I + Δt Bᵀ M B K) Δh = −Δt Bᵀ M B (K h + x sin α).
~~~

This pentadiagonal implicit update dissipates mechanical energy. Book both the implicit hydraulic term ρg W d Δt Σ M (B head_new)² and the numerical defect ρg W d ΔhᵀKΔh/2. The defect falls from 65.70 to 8.81 nJ in the capillary series. This isothermal test records energy removed, without feeding it into the separate thermal experiment.

For constant mobility use odd cosine modes r = jπ/L. Equilibrium amplitudes are 4 sin α / [L r² (cos α + γ r²/(ρg))]. Relax exponentially at rate M r² (cos α + γ r²/(ρg)), carrying amplitudes through the sign change. The continuum left-half mass uses 4096 odd modes. The omitted tail is bounded by 4ρW|sin α|L²/π³ times 1/(2·8190²) kg by integral comparison, below 0.00001 mg. Maximum final comparison error between the two linear controls at the finest paired refinement is under 0.019 mg each.

At 384 cells and 1/32 s steps, adding γ changes final left-half mass by only 0.683 mg, yet changes first-cell mean depth by 12.4 µm. End conditions matter here. A real wetting angle would change the problem. A millimetre-scale front cannot be assessed by the long-wave gravity case alone.

## Reproduce or change one input

Use JDK 21 and Python 3.9+ in this folder. The supplied output directory must be new. The application-independent recipe uses the same Core operator as the numerical tests.

~~~sh
sh run.sh "$PWD/results"
printf '%s\n' 'later,48,0.4,70,32,48,25,0.8,primary' > later.csv
sh run.sh "$PWD/later" "$PWD/later.csv"
# Optional Python 3.10+, NumPy, SciPy, Pillow 9.1+ and DejaVu or macOS fonts
python3 -IB reference.py "$PWD/results"
python3 -IB meniscus.py
python3 -IB plate.py "$PWD/results" "$PWD/gallery"
~~~

Custom designs receive balance checks and CSVs. The reader and preset assertions cover the reference suite only. Each time is post-command. Flux is instantaneous at the right face, positive rightward. A 121 s turn means hold through the 120 s window. Solutions use two initial labels of one fluid. A new fluid would need a species and origin dictionary, interfacial momentum and heat conditions, a compositional model, displaced volume and an admission ledger including potential and sensible/latent heat. Equating admission with instantaneous mixing would discard that information.

The plate uses orthographic sections every five seconds, 48 cell tops with unblended values. Vertical projection is 248 pixels/mm, horizontal 18 pixels/mm. A receding axis separates samples of time. The illuminated surfaces are linearly mapped in RGB at 32, 35, 38, 41, 44 °C. Darkened front and edge faces give depth cues only. A single perspective may occlude values, so consult the reader. No motion between samples is inferred. See also [clean 4K](../plates/Tide.png).
