# How far has liquid really travelled?

**Lipids XVI · independent interface tests.** The length of a bright streak, the extent of an occupied film and the volume delivered into a gap can give very different answers. A front can stall in an open clearance. Conversely, tiny numerical tails can make more of a surface appear wet than a known solution allows.

* [Primary measurements and a failed supply hypothesis](Evidence.md)
* [Proposed measurements and withheld comparisons](Protocol.md)
* [Synthetic numerical records](Reference.csv) · [checks](checks.py) · [drop and slit](wetting.py) · [film](film.py)

These are separate, synthetic verification problems. They deliberately isolate the contact line, capillary entry and bulk levelling. None supplies a qualified wetting condition for a deforming specimen. No independent butter validation, parameter fitting, change to historical controls or food-safety assessment is implied. The historical **82.525 ms** butter boundary and chicken safeguards remain in force.

## Reproduce

Run in this directory using Python 3.9 or later with the standard library. Offline, no installation. The first command verifies 81 numerical rows and additional identities and refusals. The second prints the records. A typical run took roughly 4.5 s in development. Timing depends on the machine.

```sh
sh test.sh
python3 -IB checks.py
```

The optional [supply comparison](Evidence.md#when-the-front-outruns-the-feed) is separate. The reference file contains only calculations. The values below are deliberately synthetic unless identified as observations. They test competing limits. They are neither fitted coefficients nor recommendations for a cooking surface. Angles are through liquid. All pressures use the gas pressure as zero.

## Entry through a wetting slit

**A smaller gap doubles suction when its height halves, yet slows an advancing liquid.** In a broad horizontal slit let x be the already wetted length, h the plate separation, w the width and p the imposed pressure at the liquid inlet. Both walls have the same local finish. Gas vents freely. Ignore gravity along the slit, gas viscosity, inlet losses, inertia, transverse curvature and meniscus storage. The advancing and receding limits A and R bracket Young angle Y. For an idealised sharp change in finish at a fixed position, use the wall about to be wetted for A and the wall about to be uncovered for R.

```text
P(θ) = p + 2 γ cos(θ) / h
F = P(A) if positive, P(R) if negative, otherwise 0
(A₁ x + B₁) dx/dt = F
A₁ = 12 μ / [h² (1 + 6 b/h)]         B₁ = 2 ζ / h
```

Here F is a driving **pressure**, A₁x is plane Poiseuille resistance to mean speed with equal Navier slip b, and B₁ is an extra line resistance. A₁x and B₁ both have units Pa s/m. Treating the microscopic losses separately is a sensitivity test. Line drag and apparent slip could describe overlapping physics. Do not infer both from one front speed. This is a macroscopic closure. The no-slip, zero-extra-drag limit checks [the parallel-plate Washburn equation](https://pmc.ncbi.nlm.nih.gov/articles/PMC10220362/#sec3), without resolving a microscopic no-slip contact-line singularity. [Chemically patterned channel studies](https://doi.org/10.1103/PhysRevE.78.036305) also motivate checking pinning. This closure excludes inertial overshoot.

For each constant-pressure segment integrate exactly to the next change of finish or end of the time interval. Solve

```text
(x₂ − x₁) [ A₁(x₂+x₁)/2 + B₁ ] = F Δt
```

using the rationalised quadratic root. Re-evaluate the permitted direction at the change of finish. Require a consistent ordering of thresholds. Emptying or overflowing the modelled domain needs a new boundary problem and is refused. There is a single contiguous wet interval. No bypass around a three-dimensional obstacle, free-edge nucleation, trapped air or arbitrarily thin precursor is present. This is a **chemical obstruction to advance**, with continuous plate clearance. Geometric obstructions require a separate flow problem. A gap with zero clearance is outside this model.

The liquid increment is dV = wh dx supplied by an external reservoir. In each uniform region, the change of wall free energy relative to dry walls is dU = −2wγ cos(Y) dx. At a moving limit θ, hysteresis loss is 2wγ[cos(Y)−cos(θ)] dx. Additional drag loss is F dV. Both losses are nonnegative and their sum plus dU equals p dV. This is a reduced work identity, checked to round-off. Bulk and line drag combined are evaluated from the driving pressure, so this ledger alone cannot verify the time law. Changes of meniscus area and volume, latent heat and temperature change from dissipation are outside the approximation. Capillary suction can produce **negative** gauge pressure. The calculation supplies no positive load support by implication.

**Synthetic conditions.** Slit 15 mm long and 10 mm wide, h = 100 µm, x initially 1 mm. Liquid viscosity μ = 0.1 Pa s, tension γ = 30 mN/m, b = 0, ζ = 2 Pa s per wall. The intentional opposition of the two finishes makes partial entry testable. R/Y/A are 65/75/85° up to 4.37 mm and 95/105/115° beyond. These values have no assigned experimental uncertainty.

| Segment | Inlet pressure (Pa) | Duration (s) | End x (mm) | Net from reservoir (µL) |
|---|---:|---:|---:|---:|
| Wick | 0 | 35 | 4.3700 | +3.3700 |
| Hold | 200 | 5 | 4.3700 | 0 |
| Pass | 300 | 5 | 4.7647 | +0.3947 |
| Return | 0 | 5 | 4.3700 | −0.3947 |
| Hold reverse | −100 | 5 | 4.3700 | 0 |
| Retreat | −300 | 3 | 4.1164 | −0.2536 |

The first arrival takes 23.342 s. At the change of finish the pressure must exceed **253.57 Pa** for further advance or fall below **−253.57 Pa** for upstream retreat. The first segment consumes 523.33 nJ of wall free energy, of which 347.10 nJ is assigned to hysteresis and 176.23 nJ to drag. The initial 1 µL already in the entrance must be counted separately from uptake.

* With p = 0, b = ζ = 0, compare x²−x₀² = hγ cos(A)t/(3μ) at 1 s. For 25 to 200 µm, capillary suction falls from 209.17 to 26.15 Pa while x increases from 1.104 to 1.656 mm. The thinnest gap has the largest entry barrier at the second finish. At 200 µm the initial aspect ratio h/x = 0.2 makes the long-slit approximation especially questionable.
* At 5 s with h = 100 µm, b = 0, increasing ζ from 0 to 10 Pa s changes x from 2.315 to 1.720 mm. Raising b from 0 to 1 µm at ζ = 0 changes x from 2.315 to 2.370 mm. Neither change alters the static entry criterion.
* Moving the finish to the nearest cell face changes the stall point by **−620, +317.5, −151.25, +83.125, −34.063 and +24.531 µm** on grids of 8 through 256 cells in doublings. At coarse resolution a sharp barrier can appear to move in either direction. This tests representation error alone. An exact event on the true geometry needs no spatial grid in 1D.
* Tests include both directions across the finish, splitting a crossing between steps, volume closure, pressure reversal, the ideal Washburn limit and rejection of unresolvable initial or terminal states.

## A deposited drop and an inclined drop

**Relaxation.** Retain the [Lipids XV cap geometry](../../lipids-xv/evidence/Wetting.md) in zero gravity. A volume V with radius a and t = tan(θ/2) satisfies V = πa³t(3+t²)/6. With surface energy U = γπa²[1+t²−cos(Y)], differentiation at fixed V gives dU/da = 2πaγ[cos(θ)−cos(Y)]. Only the line radius evolves. Assume a quasi-static cap with an approximate small-angle wedge friction per unit length

```text
Z = (3μ/θ) log(a/ℓ)       θ in radians
Z da/dt = γ[cos(limit) − cos(θ)]
```

Use A for θ>A and R for θ<R. Hold otherwise. Integrating a viscous power per unit line length 3μ(da/dt)² divided by local wedge depth θs from s=ℓ to a gives this logarithmic resistance. The cutoff and outer matching length are assumptions. See [partial wetting and microscopic matching](https://arxiv.org/abs/physics/0510059) and [drop energy balance](https://arxiv.org/abs/0909.2067). No precursor, adhesion layer, inertial spreading, precursor mass loss, evaporation or substrate deformation. Integrate a and dissipation by explicit midpoint, rejecting overshoot. The loss per unit circumference per second is Z(da/dt)² + γ[cos(Y)−cos(limit)] da/dt.

Use 10 nL, μ = 0.1 Pa s, γ = 30 mN/m, initial 24° and Y = 15°. For A = R = Y the equilibrium a is 363.62 µm. With ℓ of 1 nm, 100 nm and 1 µm after **one second** a is 354.11, 358.95 and 361.36 µm at 4096 steps. At 1 µm the imbalance |ΔU + loss|/U₀ drops from 0.000508 (64 steps) to 1.12 × 10⁻⁷ (4096). Numerical refinement does not settle the microscopic cutoff. With R = 12°, A = 18°, ℓ = 100 nm and 10 s, starting from 24° and 10° approaches radii of 341.60 and 392.25 µm respectively. A 16° drop stays still. Equal volumes need not produce equal radii.

**Increasing inclination.** A separate circular-line approximation uses cos θ(φ) = c₀ − d cos φ, with φ measured from downhill. The downslope load ρgV sin α equals πaγd from the horizontal component of the line integral. For the first local limit,

```text
dmax = min(c₀−cos A, cos R−c₀)
```

Starting at the cosine midpoint gives the π/2 coefficient in the [first-order inclined-drop solution](https://doi.org/10.1103/PhysRevE.95.052805). Assume a spherical footprint radius at the initial angle. Use V = 0.1 µL, ρ = 900 kg/m³, g = 9.81 m/s², γ = 30 mN/m, R = 39.8° and A = 40.2°. This deliberately narrow interval keeps first loss of pinning at a modest inclination. Radius = 0.55125 mm, footprint Bond number ρga²/γ ≈ 0.089. A 128-point integration verifies the harmonic force. At 4° both limits admit pinning. At **7.59°** the model exhausts the margin. Values above that tilt are *required angles for a rejected pinned solution*. They predict neither drop velocity nor complete sliding. Higher modes, noncircular lines, the gravity correction to initial radius and heterogeneous defects are unresolved. The small input angle range would require careful experimental resolution.

## The width of a spreading film depends on how you observe it

**Control with no wetting law.** A shallow, gravity-levelled, Newtonian film with a shear-free upper surface and no slip has flux q = −K h³ ∂h/∂x with K = ρg/(3μ). Ignore surface tension. Use a symmetric deposit and closed boundaries. The [viscous gravity current](https://www.cambridge.org/core/journals/journal-of-fluid-mechanics/article/abs/propagation-of-twodimensional-and-axisymmetric-viscous-gravity-currents-over-a-rigid-horizontal-surface/84F12436224D90DC80344AEFC94427F8) provides a bulk transport test. At the dry edge the slope of this mathematical solution diverges. This precludes a microscopic wetting interpretation.

For H = 0.5 mm, R = 15 mm, ρ = 900 kg/m³, g = 9.81 m/s² and μ = 0.1 Pa s, put K₀ = ρg/(3μ), T₀ = 3R²/(10 K₀ H³) = 18.349 s. A spatially uniform relative mobility m scales K₀. Substitution into continuity gives

```text
λ = [1 + ∫ m(t)dt/T₀]^(1/5)
h(x,t) = H/λ [1 − (x/(Rλ))²]^(1/3)   inside |x| < Rλ, zero outside
```

The integrated cross-section is RH √π Γ(4/3)/Γ(11/6). Compare exact cell averages by quadrature after removing the edge singularity, and check initial area to 2 × 10⁻⁸ relative. Over [−2R,2R] use the finite-volume face flux K(h_left⁴−h_right⁴)/(4 Δx). Explicit steps obey K H³ Δt/Δx² ≤ 0.5. This gives nonnegative averaging weights because the divided difference of h⁴/4 is at most H³ in the admissible range. Check positivity and maximum depth every step and mass at each output. No material is clipped or added.

| Cells | Steps to 3 T₀ | Relative depth L¹ (%) | Width error **h>0** (%) | Width error **h>1 µm** (%) |
|---:|---:|---:|---:|---:|
| 32 | 144 | 0.4011 | +42.10 | +4.21 |
| 64 | 576 | 0.1162 | +18.42 | +4.21 |
| 128 | 2,304 | 0.0112 | +8.94 | +1.84 |
| 256 | 9,216 | 0.0190 | +5.39 | +0.65 |
| 384 | 20,736 | 0.0112 | +3.42 | +0.26 |

The numerical width counts full cells above each threshold. The exact width is 2Rλ√[1−(threshold λ/H)³]. At 384 cells, discarding readings at or below 1 µm hides about **0.00054%** of the mass. A 100 µm observation limit hides **0.099%**. Both leave the conserved numerical state unchanged. In contrast, **imposing** a 1 or 10 µm floor everywhere on that final state would add **0.160% or 1.609%**. These rejected counterfactual floors never enter the evolution. No numerical precursor is present.

The depth error increases from 128 to 256 cells despite improvement in width. The first three doublings do not establish a general convergence order. A strictly positive detector counts even tiny numerical tails until floating-point underflow. Conversely a threshold can obscure a meaningful connection. At 128 cells reducing the explicit coefficient from 0.4 to 0.05 lowers relative L¹ discrepancy against the same-grid 0.025 run from 4.51 × 10⁻⁵ to 3.00 × 10⁻⁶. Yet error against the similarity solution rises slightly, consistent with offsetting time and space errors. Neither a single threshold nor a global inventory establishes enclosure time.

**Cooling and reheating sensitivity.** Replace unknown temperature dependence by imposed mobility stages, a limiting comparison only. Hold m = 1 for T₀, 0.25 for T₀/2, 0 for T₀/2 and 1 for 2T₀. During arrest all depths remain bitwise unchanged. The exact radius stays at 1.16271 R until mobility returns, then reaches 1.32765 R. A uniform multiplier only changes elapsed mobility time, so it cannot supply independent structural memory. No thermal or crystallisation calculation determines these interventions. Connecting the stages to temperature requires measured viscosity, phase mobility, energy and hysteresis.

## Reading the reference records

The first column names the test. Subsequent columns use SI except angles in degrees.

| Rows | Fields after name |
|---|---|
| wick through retreat | p, duration, x, net inlet volume, applied work, change in surface energy, hysteresis loss, drag loss |
| gap | h, first wall suction, second wall entry pressure, x after 1 s |
| drag | ζ, b, x after 5 s |
| edge | cells, spacing, stall x, stall error |
| relax | A, ℓ, steps, a, loss, fractional work imbalance |
| approach | initial angle, limit, a, fractional work imbalance |
| tilt | a, limiting tilt, imposed tilt, downslope force, required rear and front angles |
| mesh, time | cells, explicit coefficient, then film fields below. Time rows append L¹ difference from same-grid small-step result |
| cycle | segment duration, m, then film fields |
| floor | cells, proposed lower bound, counterfactual mass gain relative to conserved final mass |

Film fields are segment steps, λ, relative depth L¹, relative area change, then a pair for each threshold 0, 1 and 100 µm giving signed relative width error and hidden mass fraction. CSV values use 11 significant digits. Check mode compares with 10⁻⁷ relative tolerance and absolute floors 2 × 10⁻¹² for film diagnostics and cap work residuals, 10⁻²⁴ otherwise. It **reports but excludes** the exact width error for the strictly-positive detector from cross-platform equality because underflow depends on hardware. The conservation test independently requires relative area change below 2 × 10⁻¹³. No experimental tolerance follows from a numerical pass.

Prepared with AI assistance. No third-party software or measurements are bundled.
