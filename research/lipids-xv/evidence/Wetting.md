# Can a drop keep its footprint when it loses half its volume?

The **fixed-radius hypothesis** predicts angles below the two reported receding means. With gravity the misses are **−1.95° for olive oil and −6.88° for sunflower oil** on treated glass. The difference between including and omitting gravity is smaller than either residual. Footprint retreat could explain the result. Two angles cannot establish a trajectory, a pinning threshold or a force law.

This is an independent test of a liquid on a horizontal surface. There is no coupling to a specimen, heated plate, film transport, or renderer. The inputs do not characterise butter. A liquid surface at mechanical equilibrium need not have reached thermodynamic equilibrium at the contact line.

[Calculation plan](Wetting-plan.md) · [Primary evidence](Evidence.md) · [Proposed measurements](Trials.md) · [Code](wetting.py) · [Synthetic results](Wetting.csv)

## Reproduce

From this directory use Python 3.9 or newer, standard library only. The first command runs the numerical checks and writes a compact CSV to standard output. The second runs the optional published-data comparison. Local measurements and journal tables are excluded.

```sh
python3 -IB wetting.py
python3 -IB wetting.py --oils < oils.csv
```

To prepare the second input, transcribe the two vegetable oils in air on **hydrophobic** glass from [Binks and Tyowua, author manuscript, Materials, Methods i and iii, Tables 2 and 4](https://pubs.rsc.org/en/content/getauthorversionpdf/C5SM02438B). Use the following header and one row each labelled `olive` and `sunflower`. Convert reported g/cm³ to kg/m³ by multiplying by 1000. Take the first, measured oil–air tension from Table 2, excluding the value marked with superscript a. Take the pair of angles in printed order. Exclude the submerged drops, PDMS and upper bounds.

```csv
oil,rho_kg_m3,gamma_mN_m,advance_deg,recede_deg
```

The code checks names, ranges and duplicate keys. A plausible transcription error can still pass. The reference CSV uses ten significant digits to help compare reruns. Inspect field differences across machines, especially quantities close to zero.

## Two reported endpoints

[Binks and Tyowua](https://doi.org/10.1039/C5SM02438B) used vegetable oils after removal of polar impurities and slides treated with dichlorodimethylsilane. Their volume convention is 10 µL advancing and 5 µL receding. The withdrawal step is explicit for submerged PDMS. Here we **assume** the same net volume change in air on the same footprint, i.e. a testable interpretation. The methods give room conditions of 22 ± 2 °C unless stated, but tensions were measured at 25 °C. Four angle measurements and three ring measurements were averaged. No per-reading scatter, volume calibration, line speed, footprint or exact simultaneous temperature is available for this calculation. The source was read as indexed manuscript text. Check the typeset article before any material use.

Infer the initial footprint from the measured advancing angle and 10 µL. Hold that radius and solve for the final angle at 5 µL. Use the measured tension, stated density, negligible air density and g = 9.81 m/s². The zero-gravity alternative fits its **own** initial cap. The shallow parabola with fixed base gives θ₂ ≈ θ₁ V₂/V₁. The unchanged-angle alternative allows the footprint to move freely. Neither baseline fits the final angle. For an inverse diagnostic only, also infer a second radius from the reported final angle.

| Prediction minus final angle, ° | Olive | Sunflower | RMS over oils |
|---|---:|---:|---:|
| Angle held constant | +24.00 | +17.00 | 20.80 |
| Shallow parabola, fixed radius | −5.00 | −9.00 | 7.28 |
| Spherical cap, fixed radius | −0.94 | −6.12 | 4.38 |
| Axisymmetric gravity, fixed radius | −1.95 | −6.88 | 5.06 |

The cap without gravity scores better here. Omitting gravity partly offsets another discrepancy. The Bond numbers based on the inferred starting radius are 1.38 and 1.58, so neglecting gravity is uncontrolled. Solving with gravity at both **observed** angles separately implies 2.258 → 2.208 mm for olive and 2.373 → 2.186 mm for sunflower. The resulting changes of −2.21% and −7.91% are derived from the same endpoints. They are no independent measurements of retreat. Averaging angles before a nonlinear inversion, axisymmetry, needle contact and residual oil after withdrawal can all affect this interpretation.

| Fixed-radius gravity residual, ° | Olive | Sunflower |
|---|---:|---:|
| Both angles independently ±0.5° | −2.78 to −1.11 | −7.70 to −6.06 |
| Final volume and tension independently ±5% | −3.47 to −0.44 | −8.24 to −5.53 |

Each row includes the nominal value and four trial corners. These are separate sensitivity exercises. Rounding assumptions, chosen perturbations and unreported protocol errors preclude a statistical conclusion. Doubling 128 to 256 subdivisions changed the two nominal predictions by less than 3 × 10⁻⁸ degrees, a much smaller effect. The target readings were known when the [plan](Wetting-plan.md) was written.

## Surface shape under gravity

Assume one connected, convex, axisymmetric drop with acute contact angle θ through the liquid, uniform liquid–gas tension γ in N/m, density excess Δρ in kg/m³, radius a and height H in m. Ignore line tension, adsorption, contact-line kinetics, evaporation, shear, temperature gradients, other phases and interactions with walls. Write β = Δρg/γ in m⁻². The pressure jump divided by γ at downward distance y from the apex is 2/R + βy, where R is the apex curvature radius. The two principal curvatures give

```text
dφ/ds + sin φ/r = 2/R + βy
dr/ds = cos φ      dy/ds = sin φ      dV = πr² dy
```

Here s is meridional arclength, r distance from the axis and φ downward tangent angle. At zero gravity the exact spherical cap has t = tan(θ/2), H = at, V = πa³t(3 + t²)/6 and R = a/sin θ.

* **Known angle.** Scale length by R and integrate in φ from 0 to θ. With scaled x = r/R, z = y/R, divide (cos φ, sin φ, πx² sin φ) by 2 + βR²z − sin φ/x. At the apex the denominator tends to 1. Bisect on R to match volume.
* **Known footprint.** Scale length by a and integrate instead in x = r/a to 1. Put u = x sin φ, z = y/a. Then u′ = x(2a/R + βa²z), z′ = u/√(x²−u²), (V/a³)′ = πx²z′. All three states start at zero with z′(0) = 0. Bisect on a/R in (0,1), discard vertical-tangent trials and require volume closure. The endpoint angle is asin u(1).

The two parameterisations share a classical fourth-order Runge–Kutta routine, floating-point arithmetic and the pressure model. The independent checks are the sphere, the alternative boundary condition and net vertical force. At the base pressure jump p = γ(2/R + βH), require πa²p − ΔρgV = 2πaγ sin θ. Report residual relative to the right-hand side. The script tests refusal for zero volume, an obtuse angle, a nonfinite input, a negative radius and an infeasibly small footprint. Its numerical guards bound trial searches. Only the cases below have been checked.

| Subdivisions | Zero-gravity max relative discrepancy | Gravity max angular difference, ° | Gravity max relative force residual |
|---:|---:|---:|---:|
| 16 | 5.84 × 10⁻⁴ | 0.0733 | 2.56 × 10⁻⁶ |
| 32 | 5.62 × 10⁻⁵ | 0.00774 | 1.81 × 10⁻⁷ |
| 64 | 4.21 × 10⁻⁶ | 0.000610 | 1.26 × 10⁻⁸ |
| 128 | 2.79 × 10⁻⁷ | 0.0000413 | 8.68 × 10⁻¹⁰ |
| 256 | 1.77 × 10⁻⁸ | 0.00000264 | 5.93 × 10⁻¹¹ |

Use 2 µL and 10°, 35°, 60°, 75°. With g = 0 compare radius and height in the angle formulation and angle and height in the radial one against the exact cap. For gravity return the first solution's radius to the radial solver and check the recovered angle and both force balances. At 256 require relative cap and force errors below 10⁻⁶ and cross-angle discrepancy below 0.001°. These tolerances test this reference implementation only.

**Size matters.** Synthetic γ = 30 mN/m, Δρ = 900 kg/m³, g = 9.81 m/s² give capillary length ℓ = 1/√β = 1.84 mm. At 50° and 0.1, 1, 10 and 20 µL, βa² = 0.075, 0.351, 1.72 and 2.83. The gravity calculation increases radius over the cap by 0.17%, 0.80%, 3.53% and 5.44%, but reduces height by 0.50%, 2.27%, 9.70% and 14.56%. A radius error budget does not bound the height error.

## Memory and dissipation at zero gravity

Impose quasistatic volume changes only. The dry substrate is uniform on the resolved scale. Use synthetic advancing, equilibrium and receding angles 55°, 40° and 25°. This is a rate-independent hysteresis hypothesis. At each new volume project the old contact radius onto [a(V,55°), a(V,25°)] from the exact cap. Within that interval the radius stays fixed and the angle changes. Outside it the line moves at the limiting angle. Omitting motion time means the result cannot predict an arrival speed.

Use γ = 30 mN/m. Begin at 0.5 µL on the receding limit, increase to 3 µL and return. At 1.75 µL the radii are **1.2521 mm filling** and **1.4985 mm draining**. The two states have identical mass. An angle inferred from volume alone would miss this difference.

For wet area A = πa² and free surface area A(1+t²), the free energy relative to dry substrate is F = γA(1+t²−cos θY). At fixed A the pressure is ∂F/∂V = 2γ sin θ/a. At fixed volume ∂F/∂A = γ(cos θ−cos θY). The identity dF = p dV − dD implies dD = γ(cos θY−cos θ)dA, nonnegative during both advance and retreat. On the stationary line dA = 0. The exact cyclic loss γ(Amax−Amin)(cos θR−cos θA) is **30.93560 nJ**.

Numerically integrate p dV by midpoint quadrature and compare cumulative work against ΔF + D at every endpoint. Maximum absolute imbalance divided by exact full-cycle loss falls from 0.00203 at 16 subdivisions per stroke to 3.08 × 10⁻⁸ at 4096, below the 10⁻⁶ limit. This ideal system dissipates work without a temperature calculation. Any future thermal coupling must assign each energy transfer once, including the change of interface energy.

## Where a gravity film loses a term

For a continuous, shallow, fully mobile, no-slip Newtonian layer with no gas shear on a level support, linearise around depth h₀. For perturbation η and constant γ use pressure p = Δρgη − γηₓₓ and flux q = −h₀³pₓ/(3μ). Applying ∂η/∂t = −∂q/∂x to a sinusoid of wavelength λ gives

```text
k = 2π/λ       decay rate = h₀³ k²(Δρg + γ k²)/(3μ)
capillary contribution / gravity contribution = (kℓ)²
```

This is a smooth interior mode. A contact angle, dry patch or single sharp edge has no unique λ. The two contributions match at λ = 2πℓ = 11.58 mm for the synthetic values above. With h₀ = 25 µm and μ = 1 Pa s, the trial values below show how wavelength affects both the ratio and actual timescale.

| λ, mm | kh₀ | Capillary / gravity | Time to 1/e amplitude, s | Signed rate error at 256 points |
|---:|---:|---:|---:|---:|
| 1 | 0.157 | 134.14 | 4.08 | −0.0100% |
| 5 | 0.0314 | 5.366 | 2,163 | −0.0093% |
| 10 | 0.0157 | 1.341 | 23,526 | −0.0079% |
| 40 | 0.00393 | 0.0838 | 813,177 | −0.0054% |

The CSV uses zero subdivisions for the analytical rows. Sample a perturbation of amplitude 0.01 h₀ over one periodic wavelength. Use centred pressure curvature, adjacent pressure differences for face flux, and its conservative divergence for depth change. Project the instantaneous change onto the original mode. The code tests zero net change, decay and a relative rate error below 0.00011 at 256. At 1 mm the error decreases from 2.53% at 16 points to 0.0100% at 256. No time integration, finite-amplitude verification or independent three-dimensional benchmark is implied. At the shortest wavelength the small-kh₀ assumption is weakest. A capillary term can dominate local levelling even when gravity is important at the overall scale. This calculation supplies no microscopic moving-line condition or prediction of rupture.
