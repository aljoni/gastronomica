# Verification against continuum solutions

[TransportAnalyticTest](../core/src/test/java/org/gastronomica/TransportAnalyticTest.java) compares the public spatial solver with independent solutions of the governing equations. These tests disable transformations, radiation and evaporation. They address integration and geometry. They do not estimate the accuracy of food properties, reaction rates or oven settings.

## Criteria selected before running the solver

Each error is the maximum absolute difference across **all** cells, including the central shell and boundary cells. Compare numerical cell averages with continuum values at coordinate midpoints. This convention includes a second-order sampling error for smooth fields. Each row requires both successive reductions to exceed the stated factor and the finest error to lie below the stated bound.

| Reference | Refinement | Minimum reduction factor | Finest error limit |
|---|---|---:|---:|
| Convective slab | 8, 16, 32 cells | 2.5 | 0.08 K |
| Convective sphere | 8, 16, 32 shells | 2.5 | 0.12 K |
| Insulated heat mode | 8, 16, 32 cells | 2.5 | 0.02 K |
| Sealed water mode | 8, 16, 32 cells | 2.5 | 0.0003 kg/kg dry |
| Insulated heat mode | 8, 4, 2 s | 1.6 | 0.08 K |
| Sealed water mode | 8, 4, 2 s | 1.6 | 0.001 kg/kg dry |

Mesh sweeps hold the step at 0.02 s. Time sweeps use 128 cells. A second-order spatial approximation ideally reduces errors fourfold per doubling, and first-order backward Euler halves errors per halving of the step. The gates allow for simultaneous time, space and sampling errors. They are engineering checks on these smooth problems only. The suite also checks the energy residual within 10⁻⁵ J, slab reflection symmetry within 10⁻⁷ K and the insulated cases' water and mass balances within 10⁻¹¹ kg.

## Convective step

Dry sucrose serves as a homogeneous test material with density 1000 kg/m³, specific heat 1240 J/(kg K) and prescribed conductivity k = 0.31 W/(m K). This gives α = 2.5 × 10⁻⁷ m²/s. The uniformly 20 °C body is exposed to an 80 °C reservoir with h = 31 W/(m² K) through both slab faces or only the sphere exterior. The slab half-thickness or sphere radius L is 0.01 m. After 80 s, Bi = hL/k = 1 and Fo = αt/L² = 0.2. The physical surface obeys −k ∂T/∂n = h(T − 80), with n outward. A cell-centred implementation must account for the half cell between the face and its nearest unknown.

Let X be distance from the centre divided by L. For θ = (T − 80)/(20 − 80), sum A exp(−z² Fo) f(X) over eight roots starting with n = 0. All omitted roots exceed 8π, giving exponential factors below 10⁻⁵⁴ here.

* Slab. Solve z tan(z) = 1 by bisection on (nπ, nπ + π/2). Use f = cos(zX) and A = 4 sin(z)/(2z + sin(2z)).
* Sphere. The surface condition 1 − z cot(z) = 1 gives z = (n + ½)π. Use f = sin(zX)/(zX) and A = 2 sin(z)/z. The first shell centre has X > 0.

See [Bahrami, Transient Heat Conduction, pp. 5–7](https://www.sfu.ca/~mbahrami/ENSC%20388/Notes/Transient%20Heat%20Conduction.pdf#page=5) for the nondimensionalization and [the transient conduction series table, p. 14](https://drive.uqu.edu.sa/_/kmguedri/files/A-HT2-Chap1.pdf#page=14) for both sets of coefficients.

## Insulated modes

For uₜ = a uₓₓ and no flux at x = 0 and H, use the exact solution

```text
u(x,t) = mean + amplitude × cos(πx/H) × exp(−π²at/H²).
```

It follows directly by substitution or by keeping a constant and the first [Neumann cosine mode](https://web.math.ucsb.edu/~grigoryan/124A/lecs/lec18.pdf#page=3). Sample this expression at cell centres at t = 0 and compare at 160 s.

* For heat, H = 0.02 m and a = α as above. Mean temperature is 40 °C with amplitude 20 K.
* For moisture, H = 0.01 m and a = D = 6.25 × 10⁻⁸ m²/s. The dry loading is 500 kg/m³ everywhere, and u is kg of water per kg of dry solids, with mean 0.8 and amplitude 0.3. Constant D and uniform dry loading reduce the water balance to the scalar diffusion equation. All material starts at 40 °C. The simultaneous heat solve must preserve that value within 10⁻⁶ K cell by cell as water moves with its sensible energy.

Run `./gradlew :core:test --tests org.gastronomica.TransportAnalyticTest`. Each test records all three errors in the Gradle test report's standard output.

## Observed maximum absolute errors in 0.3.0

| Test | Coarse | Middle | Fine |
|---|---:|---:|---:|
| Convective slab, K | 0.15716 | 0.042098 | 0.011206 |
| Convective sphere, K | 0.051963 | 0.012312 | 0.002555 |
| Insulated heat grid, K | 0.093276 | 0.023980 | 0.006355 |
| Isothermal diffusion grid, kg/kg | 0.001399 | 0.000360 | 0.0000953 |
| Insulated heat time, K | 0.17820 | 0.090192 | 0.045511 |
| Isothermal diffusion time, kg/kg | 0.002673 | 0.001353 | 0.000683 |

All six refinement checks passed. The [coupled tests](verification.md) also include finite rates and changing state. Drying fronts are more sensitive to spatial resolution than these smooth functions. In particular see the bread surface sensitivity in the [experimental comparison](spatial-validation.md).
