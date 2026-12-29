# Can an internal charge start to lift a plate?

**Conditional force test, entirely synthetic.** A spring-like internal chamber discharges through a resistive wall into an **already full** parallel gap. At fixed separation the pressure integral can exceed a specified closing load, or fall short even while fluid is being collected. We can test the sign of the initial normal imbalance. We cannot predict the resulting displacement, duration of separation or spontaneous generation of pressure.

The gap needs **25.133 µL** of prefill. The nominal chamber releases at most **10 µL**. It could not have created this initial condition by filling an empty gap. A smaller charge may sustain pressure in an existing film because the discharge only replaces what leaves. This calculation is separate from the [entry problem](../entry/README.md) and from a moving squeeze film. Their free boundaries, upper surfaces, inventories and sources of work differ.

## Reproduce

Python 3.9 or later, no dependencies. Work from this directory. The CSV contains original calculations.

```sh
sh test.sh
python3 -IB checks.py --print > my-source.csv
```

Edit [Cell in source.py](source.py) or the cases in [checks.py](checks.py) in a separate copy. The sweep varies C by prescribing dimensionless β at the reference gap. When varying h at **fixed** C use a copy of the same Cell with only gap changed. Holding β constant would change the physical wall. The field functions give radial pressure directly or by an independent ring solve. All inputs and outputs use SI.

## Characterised mathematical apparatus

| Quantity | Value | Status |
|---|---:|---|
| R, h | 10 mm, 80 µm | Fixed disk radius and stop gap. h/R = 0.008 |
| μ | 0.03 Pa s | Constant Newtonian oil analogue |
| C | 0, 1.42222×10⁻¹⁰, 1.42222×10⁻⁸, 1.28×10⁻⁷, 1.42222×10⁻⁶ m/(Pa s) | Distributed normal conductance for β = 0, 0.1, 1, 3, 10 |
| S | 10⁻¹⁰ m³/Pa | Linear storage compliance, except the matched-collection test |
| P₀ | 0, 10, 100 and 200 Pa | Initial internal gauge pressures. Additional values for ambiguity and near-threshold tests |
| W | 5 mN | Constant total downward load including weight. No additional adhesion |

Values deliberately span restricted and easy discharge. None are measured, fitted or intended as a probability distribution. The wall could represent independent straight resistive passages with C = permeability/(μ × passage length) for normal Darcy flow. Here C is an effective input. A change of physical liquid may also change C. Real porous material may carry lateral flow, lose connectivity, deform or change its permeability.

Treat the reservoir as part of the rigid upper assembly with no external connection. Internal pressure is stored elastic energy. There is no net external force from the chamber on its own assembly. Only the gap traction acts from below, ignoring momentum flux, external capillary tractions and ambient pressure common to both sides. The plate is clamped at h. The edge is held at zero gauge pressure by an ideal wetted receiver. Assume no-slip tangential walls, prescribed local normal influx, negligible inertia, fixed temperature, no tilt, gas, exterior meniscus, seals carrying normal load or tangential motion. A uniform internal pressure requires rapid equilibration relative to discharge. This is a quasi-steady limit following initial equilibration. It omits start-up transients and any energy needed to establish the prefill or charge the chamber before the clock starts.

## Equations and independent calculation

Let V = S P be accessible volume above the unpressurised reference. Material left in the porous skeleton is unspecified. Let K = h³/(12μ), A = πR², w = C(P−p) inward velocity through the wall, q outward radial gap flux per circumference, and p(r) liquid gauge pressure. Circular symmetry and fixed h give

```text
q = −K dp/dr
(1/r) d(r q)/dr = w            p(R) = 0, q(0) = 0
β² = C R²/K
p(r) = P [1 − I₀(βr/R)/I₀(β)]
F = ∫ p dA = A P I₂(β)/I₀(β)
Q = ∫ w dA = G P              G = C A 2 I₁(β)/(β I₀(β))
S dP/dt = −G P                 P(t) = P₀ exp(−G t/S)
```

Iₙ is the modified Bessel function of the first kind. The reference solver sums positive power series. The code handles the impermeable limit separately. The model has no lift term at zero gauge pressure or through an impermeable wall. At low β the pressure approaches C P (R²−r²)/(4K), hence F/(A P) approaches β²/8. Always F ≤ A P. For this load an initial P₀ ≤ 15.915 Pa cannot cause a positive normal imbalance even for ideal transmission.

For each time, V + cumulative outflow + A h = S P₀ + A h. The receiver is at ambient and the stationary plate does no work. The source free energy S P²/2 decreases at rate P Q. Multiplying continuity by p and integrating gives two nonnegative losses,

```text
D_wall = ∫ C(P−p)² dA     = C A P² [1 − (I₁/I₀)²]
D_film = ∫ q²/K dA        = C A P² [(I₁/I₀)² − I₂/I₀]
D_wall + D_film = G P²
```

The loss terms are mechanical power removed by the isothermal bath. Integrate both with the exact exponential. There is no advection of temperature or identification of which molecules reach the edge. Collected volume is the net volume displaced from the apparatus. Some early effluent could be the original prefill.

A separate discrete solution divides the disk into N annuli, with exactly integrated ring areas, unknown pressure at each midpoint and conservative inter-ring fluxes. Face conductance is 2πrK/Δr, doubled on the final half interval to the ambient edge. A tridiagonal solve balances each cell's wall inflow and net radial outflow. Compute the effective area by summing pressure-weighted areas at unit source pressure, G independently from edge flux, wall loss from source drops, and film loss from summed face flow squared divided by conductance. Check every local imbalance, integrated inflow, outlet and work. An additional backward Euler test approximates chamber decay at fixed continuum G and separately measures artificial loss S(ΔP)²/2 per step.

## What can and cannot separate

A positive **F−W** requires a downward clamp reaction. Without a clamp a unilateral lower stop cannot supply that reaction. Within these assumptions such a static state would have to change. The fixed-gap solution gives no mechanically consistent continuation of a free plate once it starts moving. The pressure-only criterion omits contact-line force, mechanical compliance, solid and dry contacts, inertia and changing area. Treat *onset_window_s* as the interval from initial time during which the **clamped** force exceeds W. If F₀ > W it is (S/G) ln(F₀/W), otherwise zero. The same value accompanies all rows of the run. It is never a simulated flight or levitation duration.

| β | F at 0 s (mN) | F at 5 s (mN) | Volume collected at 5 s (µL) | Clamped interval above 5 mN (s) |
|---:|---:|---:|---:|---:|
| 0 | 0 | 0 | 0 | 0 |
| 0.1 | 0.0392 | 0.0391 | 0.0223 | 0 |
| 1 | 3.368 | 2.759 | 1.808 | 0 |
| 3 | 14.452 | 4.880 | 6.623 | 4.88788 |
| 10 | 25.456 | 0.367 | 9.856 | 1.91996 |

Initial pressure here is 100 Pa. The most conductive tested wall gives the greatest initial force but a shorter overload interval than β = 3. At β = 3, 5 s yields about 57.0 nJ still stored, 282.1 nJ dissipated in the wall and 160.8 nJ in the gap out of 500 nJ initially. The load is only a comparator. It supplies zero work at fixed h.

### The same collector trace can imply opposite answers

At fixed geometry the discharge time series identifies initial accessible volume S P₀ and time constant S/G under this model. It cannot independently identify S, C and P₀. Change G by a factor m by altering C, set S′ = m S and P₀′ = P₀/m. Then the entire collected-volume and flow histories are identical. Two constructed examples have 7 µL initially available and discharge 4.63638 µL by 5 s.

| β | P₀ (Pa) | S (m³/Pa) | F₀ (mN) | Interval above W (s) |
|---:|---:|---:|---:|---:|
| 3 | 70.000 | 1.0000×10⁻¹⁰ | 10.116 | 3.2453 |
| 10 | 17.9314 | 3.90377×10⁻¹⁰ | 4.565 | 0 |

This is exact non-identifiability, without noise or numerical mixing. Independent source pressure or compliance would break this particular ambiguity. A pressure map and force measurement can test the more consequential assumptions about geometry and boundary tractions.

## Qualification and two retained failures

* **Spurious onset.** At β = 3 the exact critical source pressure is 34.59816 Pa. Choosing 34.5 Pa gives F₀ = 4.98581 mN, below the threshold. Eight and sixteen rings predict **5.07735 and 5.00911 mN**, respectively. These are false positives despite conservation. Resolutions of 32 through 2048 rings all recover the correct side of the threshold. Compare convergence of the force margin before deciding whether a sign is resolved.
* **An insufficient grid.** With β = 10 the 1024-ring relative wall-loss error 3.34×10⁻⁵ failed the 2×10⁻⁵ target. At 2048 it is 8.35×10⁻⁶. The corresponding maximum sampled absolute error in p/P, relative force, relative discharge and relative film-loss errors are 2.69×10⁻⁶, 6.67×10⁻⁷, 2.85×10⁻⁶ and 3.31×10⁻⁶. The test requires each error to decrease at least 3.5-fold per doubling from 64 rings for the four conducting walls.
* The 5 s β = 3 independent time test lowers terminal pressure error from 1.909 to 0.01554 Pa and numerical loss from 22.47 to 0.188 nJ as steps increase from 10 to 1280. CSV histories use the exponential directly.
* [Reference.csv](Reference.csv) records 125 cases or observations. Rings = 0 identifies the analytical solution. The pressure error samples ring centres and the local flux error is per Pa of source pressure. Zero analytical residual columns for spatial discretisation mean there was no ring solve. The volume check includes the prefill in both totals. Maximum recorded absolute work residual was 1.52×10⁻¹⁹ J, maximum local flux residual 6.75×10⁻²⁴ m³/(Pa s). Net volume residual rounded to zero for these rows. The tests independently reconstruct flow and work, check semigroup continuation, limits, invalid inputs and the paired counterexample. Regression bounds use 10⁻⁷ relative and 10⁻¹⁹ absolute in column units, with dedicated absolute limits 3×10⁻²³ m³, 5×10⁻¹⁷ J and 10⁻²² m³/(Pa s) for volume, work and local flow errors.
* Reproduction of these mathematical limits gives no physical confidence interval. In particular consider gap uncertainty, varying C or S, edge backpressure, leaks, thermal conditions and the validity of a homogeneous normal conductance. No data for a food specimen have been fitted.

## Evidence and next test

A [circular porous bearing study](https://www.sciencedirect.com/science/article/pii/S0307904X96000923) describes a fuller calculation with tangential slip and a separate porous pressure field. Its indexed abstract provides context for omitted physics. [Durazo-Cardenas, Corbett and Stephenson (2010), §2](https://doi.org/10.1243/13506501JET570) report an [independent wall test](https://dspace.lib.cranfield.ac.uk/bitstream/handle/1826/4127/The_performance_of_a_porous_ceramic_hydrostatic_journal_bearing-2010.pdf#page=2) with a ceramic journal bearing, externally driven oil and ten pressure/flow readings over 0.1–1.0 MPa. Their calculated viscous permeability is 2.6×10⁻¹⁴ m². The manufacturer viscosity cited there is kinematic at 20 °C, density at 15 °C. No comparable uncertainty for a low-pressure compliant source or appropriate culinary material is established. The geometry, pressure and supply differ. We import no coefficients. No third-party data files or text are distributed. AI-assisted.

First measure wall flow against independently imposed pressure differences, in both directions and at the intended temperature, with calibrated gap and outlet pressure. Measure chamber pressure versus deliverable volume separately with a rigid blank to characterise line storage and leaks. Establish the fill volume optically and by mass with the source isolated. At known initial source pressure record clamped normal force, pressure at several radii, pressure outside the wetted area, collector mass and the chamber pressure history. Measure fixture and edge reactions separately. Compare the zero-source control, an impermeable disk and a second independently measured wall. Reserve an unseen pressure and clearance for assessment. Test the sign of F−W with propagated dimensional, pressure and force uncertainty. Leave the result unresolved if the interval crosses zero.

Only after those measurements consider a force-controlled movable plate with directly measured displacement, pore pressure, fill fraction, edge exchange and available volume. Opening requires further volume A dh at fixed area, a new mechanical work term and a pressure field compatible with cavitation, gas and a moving boundary. A specimen would separately need measured liquid mobilisation, accessible internal volume and a pressure-generation law. The ideal spring in this control neither discovers nor predicts those mechanisms.
