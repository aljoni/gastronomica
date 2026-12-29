# Can gravity explain where oil stops?

**At a millimetre, often the capillary scale is larger than the feature itself.** Compare a stationary supported drop and a separate numerical experiment on artificial currents. Neither supplies a moving contact-line model to the 3D liquid calculation. Both tests are reproducible with Python 3.9+ using the standard library.

```sh
python3 -IB sessile.py
python3 -IB spurious.py
```

[Original checks](Wetting-plan.md) · [Shape solver](sessile.py) · [Pressure diagnostic](spurious.py)

## Is it reasonable to leave out surface tension?

Use a length L and illustrative speed U = 0.01 m/s. Compare gravity to capillarity with Bo = ΔρgL²/γ, viscous stress to capillarity with Ca = μU/γ, inertia to capillarity with We = ρU²L/γ and inertia to viscosity with Re = ρUL/μ. Oh = μ/√(ργL) has no velocity input. Here neglect gas density in Δρ, take g = 9.81 m/s² and use separate isothermal property points. These numbers do **not** describe the liquid solver’s synthetic fluid.

| Canola oil | ρ (kg/m³) | γ (mN/m) | μ (mPa s) | √(γ/Δρg) (mm) | Bo, L = 1 / 10 mm | Ca | We and Re at 1 mm |
|---|---:|---:|---:|---:|---:|---:|---|
| 40 °C | 901.7 ± 0.7 | 30.5 ± 0.2 | 34.9 ± 0.9 | 1.857 | 0.290 / 29.0 | 0.0114 | 0.00296 and 0.258 |
| 100 °C | 867.2 ± 1.2 | 27.7 ± 0.1 | 8.2 ± 0.4 | 1.804 | 0.307 / 30.7 | 0.00296 | 0.00313 and 1.058 |

Selected means and standard deviations reported by [Sahasrabudhe et al., Tables 2, 4 and 6](https://doi.org/10.1080/10942912.2017.1360905), density n = 3, tension and viscosity n ≥ 3. Use KRÜSS measurements for γ. The second instrument gives 31.3 and 26.7 mN/m instead. Interpret dynamic viscosity in mPa s as in Fig. 3. These are a few property observations for dimensional checks. No curves were fitted, no original table redistributed, and no temperatures extrapolated. The reported scatter does not span oil composition, instrument choice or changes during heating.

A centimetre-scale head can dominate gravitational deformation while menisci and thin residual films are still strongly affected by the interface. Pressure depends on **both** principal curvatures. A locally flat layer need not have large capillary pressure just because it is thin. Curvature variation near an edge, wall wetting, hysteresis and, under nonuniform heating, gradients of γ all need separate attention. Without such quantities there is no reliable oil footprint or lift-off prediction.

## A drop on a plane

The synthetic challenge places 10 µL of incompressible liquid with density contrast 900 kg/m³ and uniform tension 0.030 N/m on a smooth horizontal plane. These round inputs put the test at Bo = 0.52569 on the equal-volume sphere radius R. Gas pressure is spatially uniform in the negligible-gas-density limit. The angle θ through the liquid is prescribed. There is no speed, nucleation, transfer to the plate or dissipation law. The solver finds a static axisymmetric convex branch and does not establish its stability or uniqueness.

Use R as unit length. Let r be distance to the axis and z depth below the apex. Parameterise the meridian by the tangent angle ψ below horizontal. The pressure jump in units γ/R is the sum of principal curvatures K + Bo z. K is the unknown apex jump. The meridional curvature D and derivatives obey

```text
D = K + Bo z − sin(ψ)/r
dr/dψ = cos(ψ)/D         dz/dψ = sin(ψ)/D
dV/dψ = π r² dz/dψ
```

Start at r = z = V = 0 with D = K/2 by symmetry. Integrate to θ using classical fourth-order Runge–Kutta. Bisect K to reach V = 4π/3. The angle parameter permits an overhang beyond 90°. No reflection or correction of negative values. The trial fails if the convex branch, bracket or resolution check fails. Independently check the vertical force residual `π a²(K + Bo h) − 2π a sin θ − Bo V` for base radius a and height h in these units. This is pressure force less the downward line traction and effective weight, normalized by γR.

| θ | Contact radius (mm) | Height (mm) | Apex pressure above ambient (Pa) | Base pressure (Pa) |
|---|---:|---:|---:|---:|
| 30° | 2.962 | 0.674 | 7.378 | 13.332 |
| 60° | 2.229 | 1.124 | 19.043 | 28.965 |
| 90° | 1.784 | 1.511 | 29.119 | 42.460 |
| 120° | 1.398 | 1.843 | 35.259 | 51.533 |

* With zero gravity, the spherical cap of radius b has volume π b³(1−cos θ)²(2+cos θ)/3 and pressure 2γ/b. At 256 angular intervals the largest relative discrepancy in radii, heights and pressures is 2.61 × 10⁻¹⁰.
* Under normal gravity the 32 and 64 interval grids **failed** the force requirement for at least one angle. Maximum absolute residuals over 32, 64, 128 and 256 intervals were 2.29 × 10⁻⁶, 1.43 × 10⁻⁷, 8.92 × 10⁻⁹ and 5.57 × 10⁻¹⁰. The largest relative changes in shape and pressure between successive grids were 6.33 × 10⁻⁷, 4.90 × 10⁻⁸ and 3.65 × 10⁻⁹. The final volume errors are below 10⁻¹⁴. The user-facing `drop` function rejects nonconforming states. The private trial routine retains these coarse diagnostics.
* Additional comparison with [Exact identities for sessile drops, Table 1](https://doi.org/10.1007/s10483-015-1916-6) using its [PDF units](https://pubs-en.cstam.org.cn/data/article/amm/preview/pdf/yysxhlx-e201503002.pdf) at 100 µL, 1000 kg/m³, γ = 0.070 N/m, g = 9.8 m/s². Contact radius and height in cm and apex **mean** curvature in cm⁻¹ at 45° and 135° agree after rounding to 3 decimal places (512 intervals). The absolute radius differences are 0.000439 and 0.000061 cm. This is an independent numerical comparison. The article uses a different Bond number convention. Some **other** printed curvatures differ in the final digit in our text extraction, e.g. 45° at 500 kg/m³ gives 0.98927 versus 0.990. We do not claim table-wide agreement.

For an investigator, `drop(10,60,profile=points)` with an initially empty list appends radius and height above the plate in metres, ordered apex to rim. Revolve about the axis at true scale. The drop does not move between contact angles.

## A bound on pinning

For a pinned circular contact line of radius a assume every local angle lies between θR and θA. Integrating the downhill component of line traction γ cos θ around the rim gives the necessary bound

```text
Δρ V g sin α ≤ 2 a γ (cos θR − cos θA).
```

This follows by assigning the two limiting cosines to opposing half-circles to maximise the integral. A 10 µL specimen with the 60° footprint above and **assumed** receding/advancing limits 50°/70° has an upper bound of 40.23 µN or 27.11° inclination. Above this, even the most favourable distribution cannot maintain that pinned circle using this mechanism alone. Below it, there is no guarantee of pinning. No threshold for slipping or rolling was measured or fitted. A zero angle difference supplies no retention by this argument. A bound larger than the weight gives no angular restriction.

* [Heated canola and olive oil on PTFE](https://www.sciencedirect.com/science/article/pii/S002364381530116X) showed decreasing apparent angles with temperature in both air and steam. [Olive oil on multiple surfaces](https://www.sciencedirect.com/science/article/pii/S0169433212015103) also showed substrate and roughness effects. [Fresh and used frying oils](https://www.sciencedirect.com/science/article/pii/S0023643818308727) had different observed wettability despite little reported effect of oil quality on tension. An apparent static angle from one clean coupon cannot specify dynamic hysteresis or an aged pan.
* [Moving contact line regimes](https://pof-snoeijer.tnw.utwente.nl/Papers/2013/SnoeijerARFM13.pdf) include microscopic dissipation, macroscopic apparent angles and a transition to film entrainment. A moving contact line with strict no slip to molecular scales is problematic. A testable extension would specify a regularisation such as independently constrained slip and compare advancing, receding and held states over a velocity sweep. Measure residual film thickness and both advancing and receding angles versus speed, age, temperature and roughness. Retain the energy of newly wetted area and contact-line dissipation. Do not interpret a grid-sized film as a physical precursor.

## When the pressure seems right but the interface accelerates

[This static-cylinder check](spurious.py) is motivated by [the spurious-current benchmark](https://basilisk.dalembert.upmc.fr/src/test/spurious.c). It tests two **independent diagnostic discretisations**, outside the workstation's free liquid experiment. No Basilisk code or data are used.

For a cylindrical interface in a periodic square of side 4R with equal densities on both sides, g = 0, the pressure jump is γ/R. In radius units, mark cell centres inside the disk with C = 1 and the rest C = 0. On faces compute `f = κ grad C`. Solve `div grad p = div f` by a 2D discrete Fourier transform with eigenvalues `−4[sin²(πi/N) + sin²(πj/N)]/Δx²` and zero-mean gauge. Forward gradient and backward divergence use identical staggered faces. Project from rest to obtain residual acceleration `f − grad p` in units γ/(ρR²). A coded velocity step would multiply this by Δt. No time stepping or viscous damping is applied.

With the true constant curvature, p = C up to a constant. Peak acceleration stayed below 3 × 10⁻¹⁴ and peak divergence below 2 × 10⁻¹² across the tests. Then deliberately substitute the average of 1/r at adjacent cell centres on each cut face. Each value is the curvature of a concentric circle at the sampled radius. The two centres straddle the interface by unequal distances, so the average generally misses the true interfacial curvature. This leaves a component a scalar pressure cannot remove.

| Grid | Relative area error | Centre-to-corner pressure jump | Peak acceleration component | Domain RMS acceleration |
|---|---:|---:|---:|---:|
| 16² | +3.45% | 0.99424 | 0.1013 | 0.03045 |
| 32² | +3.45% | 0.98605 | 0.1789 | 0.02983 |
| 64² | +0.964% | 0.99608 | 0.2037 | 0.02263 |
| 128² | +0.342% | 0.99856 | 0.2084 | 0.01840 |

**Reject this offset curvature treatment.** At 128² the pressure jump misses by only 0.144% and the residual is almost divergence-free, yet the peak spurious acceleration has doubled since 16². Refinement improved the global RMS. It did not protect this local observable. Constant-curvature balance also leaves the mask’s area error untouched. Before integration, require a moving-volume transport test, curvature on perturbed shapes, static and translating drops with density contrast, capillary-wave frequency and damping, wet-wall force balance and contact-line refinement. No dynamic wetting or culinary spreading qualification follows.
