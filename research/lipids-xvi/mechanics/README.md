# A wider end and a moving block

Two **independent synthetic controls** address geometry and sliding. The first changes shape without translating. The second translates without changing shape. Neither changes the XV island solver, predicts a liquid supply or resolves lift. No material parameters are fitted or independently measured. [Plan](Plan.md) · [Shape results](tables/shape.csv) · [Slide results](tables/slide.csv)

## A compatible displacement field beyond the square

[Shape](shape.py) uses a reference cube of length L = 20 mm, density 900 kg/m³, gravity g = 9.81 m/s². Centre X and Y on zero, take Z upwards from the fixed supporting plane and let s = 2X/L. In material axes define

    A = exp(a)      B = exp(b + cs)      C = exp(−a − b − cs)
    x = AX          y = BY               z = CZ.

One end may widen while the other narrows. The base always touches everywhere, with frictionless in-plane motion under ideal centring constraints. The map is invertible since x first determines X and both transverse scalings are positive. Its triangular deformation gradient has determinant ABC = 1 at every point. An arbitrarily varied width at fixed thickness would violate this constraint. Volume remains 8 cm³ and mass 7.2 g. The exact basal area is L² exp(a+b) sinh(c)/c with the continuous limit at zero. The top is generally sloped.

Use the [neo-Hookean energy](https://olddocs.fenicsproject.org/dolfin/1.6.0/python/demo/documented/hyperelasticity/python/documentation.html) restricted to determinant one. This is a reduced trial space. With shear modulus μ, average the potential below over −1 ≤ s ≤ 1, then multiply by L³. Every term inside the average has units Pa.

    μ(s)/2 [A² + B²(1+c²/3) + C²(1+4c²/3) − 3]
    + ρgL C/2 + t [pₓ A + pᵧ B + p(s) C].

The additional c² terms integrate shear from B and C varying with X. Compressive dead tractions are paired on opposite side faces and vertical on the reference top, specified per original area. Their dimensionless amplitude t ramps from zero to one and back. Gravity is on throughout. The support and ideal constraints do no work. There is no local contact-pressure solution. In particular the constrained family can suppress tilt or separation.

| Control | x-side compression | Top pressure | Shear modulus | Length | End widths | End heights | Base area |
|---|---:|---:|---:|---:|---:|---:|---:|
| Uniform | 0 | 150 | 500 | 21.520 | 21.520 / 21.520 | 17.275 / 17.275 | 463.092 |
| Side | 100 | 150 | 500 | 20.223 | 22.132 / 22.132 | 17.874 / 17.874 | 447.578 |
| Biased | 0 | 150(1+0.8s) | 500 | 21.519 | 20.986 / 22.052 | 17.715 / 16.858 | 462.972 |
| Graded | 0 | 150(1+0.8s) | 500(1−0.3s) | 21.518 | 20.745 / 22.464 | 17.922 / 16.550 | 464.632 |

Peak load, 32 quadrature strips. Pressures and modulus in Pa, lengths in mm and areas in mm². No y-side compression in these rows. Gradients are inputs, with no temperature or damage interpretation.

**Checks.** Integrate along X by composite midpoint. Use analytical derivatives, Cholesky positive-definiteness and residual-decreasing Newton steps. This tests projected stationarity and local stability only. The symmetric solution agrees within 10⁻¹¹ stretch with bisection of μ(A⁶−1) = (150+ρgL/2)A². Also test independent finite differences of the potential, reversed gradients, axis exchange for homogeneous side loads, and signed polygon area under rotation by 0.71 rad. These symmetry tests do not establish grid invariance for a rasterised liquid film. Maximum sampled determinant discrepancy was 4.45 × 10⁻¹⁶ or less. Maximum projected residual was below 10⁻⁹ Pa.

In the graded case, 8, 16, 32, 64 and 128 strips give areas 464.600, 464.625, 464.632, 464.633 and 464.634 mm². This refines integration within three degrees of freedom only. Let R be the coefficient of t in the potential in joules. Compare trapezoidal external work −∫t dR against change in elastic plus gravitational energy. At 32 strips the absolute loading discrepancy drops from 127.7 to 31.9, 7.98, 2.00 and 0.499 nJ for 4 to 64 intervals by doubling. Stored change is 52.113 µJ. The final state returns within 4.1 × 10⁻¹³ in the mode coordinates after unloading. A tiny net cycle work can hide the larger one-way error. No irreversible set, local contact loss, free rotation, buckling, arbitrary lateral motion or moving-film collision is tested.

## When does a rigid block slide?

[Slide](slide.py) uses the same mass as a rigid translating carriage. Vary the gravity vector in fixed guide coordinates, with downhill driving force F = mg sin θ, normal load N = mg cos θ plus any added normal force. The coordinate is positive in the initial downhill direction. External apparatus supports a prescribed share r of N. Dry runners carry D = (1−r)N. A separate optional viscous shear pad has area 400 mm² and controlled 100 µm gap. Its drag coefficient B = η area/gap uses a [steady plane Couette approximation](https://ocw.mit.edu/courses/6-777j-design-and-fabrication-of-microelectromechanical-devices-spring-2007/fdc1ab6a552f0c6ddd4e0c382228d639_07lecture14.pdf) with η = 0.25 Pa s unless varied. Shear produces no assigned normal support. Fluid inertia, entrance effects, pressure gradients and pad heating are absent. Abrupt changes idealise forcing, without modelling pivoting cookware.

Use [static and kinetic friction](https://openstax.org/books/university-physics-volume-1/pages/6-2-friction) with illustrative coefficients 0.30 and 0.20. A stationary block remains at rest if |F| ≤ 0.30 D. Otherwise the motion satisfies

    m dv/dt = F − 0.20 D sign(v) − B v.

Use the impending direction at launch. Integrate each constant-force segment analytically up to a zero-speed event, retest sticking and propagate any remainder. Split reversals when integrating path length. Compare signed input work ΣFΔx with kinetic change plus 0.20 D times distance (per segment) plus the analytical integral of Bv². Support reactions do no normal work. This is the tangential balance. The energy required to operate a support apparatus or reorient a physical pan is outside it.

| 0.1 s from rest | Dry r = 0, B = 0 | Partial r = 0.5, B = 1 N s/m | Supported r = 1, B = 1 N s/m |
|---|---:|---:|---:|
| 10° displacement, mm | 0 | 0.493 | 1.138 |
| 20° displacement, mm | 7.558 | 1.626 | 2.242 |

Thus a lower onset threshold can coincide with **less displacement once moving**. An added 0.03 N normal load arrests launch at 20° in the dry case. Changing pad viscosity from 0.125 to 0.5 Pa s at 10° under full external support reduces displacement from 2.100 to 0.591 mm. A dry block stays put at 15° from rest, yet accelerates at 15° after a 20° launch. The dry schedule 20, 15, −20, −20, 0, 0° at 40 ms each covers 10.239 mm, ending at rest only 0.523 mm on the other side of the start. Drive work and dry loss are both 138.996 µJ. In contrast a purely viscous pad at zero tilt approaches rest asymptotically.

**Checks.** Test static equality, constant acceleration, stopping distance, terminal motion, pure exponential decay and eight-way subdivision invariance. Cumulative residuals stayed below 2.8 × 10⁻²⁰ J. For dry contact without added load the exact onset is atan(0.30) ≈ 16.699°. Integrating g(sin θ − 0.20 cos θ) from onset under a linear 0 to 25° sweep in 0.1 s gives 0.781890 mm. Midpoint staircases of 8, 16, 32 and 512 steps give 0.931289, 0.724502, 0.819294 and 0.781897 mm. Event sampling explains the non-monotone approach. A 25° step for the entire interval gives 11.839 mm. The ramp table records the final sampled angle and first moving sample.

No internal liquid supply, thermal friction inference, rolling, physical validation or measured uncertainty. A future test needs independent force, displacement, dwell, speed, gap, shear and normal support measurements before inferring friction changes from a shift in motion.

## Repeat

From the repository root use a fresh path and Python 3.9 or later with a POSIX shell.

```sh
sh research/lipids-xvi/mechanics/test.sh fresh-mechanics
```

The checks use the standard library, run without graphics and compare two CSVs byte for byte. Compare numerical residuals where platform math libraries differ. A fresh run with Python 3.9.6 on Apple Silicon took 1.47 s. Peak child resident size was 17,825,792 bytes via getrusage. These are small independent calculations. Development and documentation used AI assistance from OpenAI Codex. External references support mathematical forms only. No third-party measurements or assets are redistributed.
