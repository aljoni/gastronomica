# A surface current can run against the bulk

[Reproduce with Python 3.9+](shear.py) · [Coefficients and scope](Evidence.csv) · [Reference observations](Reference.csv)

A gravity-only calculation can even get the direction of **local** oil movement wrong. The following controls are independent of the pan solver. Their input temperature is at the **free surface** of a pre-existing film. A plate temperature map does not supply this measurement.

## One paper, two possible flow directions

[Sahasrabudhe et al. (2017), Tables 2, 4, 5, 6 and Fig. 3](https://doi.org/10.1080/10942912.2017.1360905) provide a useful partial set of density, viscosity and tension data for one retail extra virgin olive oil series. Methods and conditioning differ. A common bottle, aliquot, thermal history and calibrated interfacial law are unconfirmed. For an independent local test take the 60 °C properties and the magnitudes β of the fitted negative surface tension slopes in air from two instruments, K and R. This study does not supply the XVI–XVIII wetting measurements or the three-oil control's viscosity inputs.

On a 2.5° incline let x increase downhill. Consider a locally uniform film of thickness h. Impose a temperature gradient +150 K/m at the liquid surface so that surface tension opposes gravity. Neglect inertia, gas drag and pressure gradients along the floor. With b = ρg sin α, τ = −β ∂T/∂x, no slip at z = 0 and shear τ at z = h,

```text
μ u(z) = b (hz − z²/2) + τz
μ U    = b h²/3 + τh/2                depth mean
μ u(h) = b h²/2 + τh                  free surface
b h U + τ u(h) = ∫ μ (∂u/∂z)² dz    mechanical power per area
```

The mean changes sign at h = −3τ/(2b), while the surface changes sign at −2τ/b. The code integrates the profile and dissipation with independent Simpson quadrature and checks both signs under reversal. At a hypothetical 35 µm depth the gravity-only mean is +7.33 µm/s. Including surface shear gives

| Surface-tension assumption | Mean speed µm/s | Surface speed µm/s | Depth for zero net flow µm |
|---|---:|---:|---:|
| K · KRÜSS slope | +0.490 | −2.686 | 32.66 |
| R · ramé-hart slope | −1.376 | −6.418 | 41.57 |

In K, floating markers would point **uphill** while volume travels **downhill**. Varying viscosity within one reported standard deviation changes speed but cannot change this sign. The instrument comparison is a model sensitivity, not a confidence interval. Under weak gradients, in thicker sections, or with surface contamination the relative importance can change. No evidence identifies either assumed slope with the instantaneous local derivative on a real heating pan.

## A continuous film without a contact line

Begin on a level periodic strip with mean depth H = 250 µm. For 20 s prescribe a 40 mm wavelength cosine perturbation of 0.1 K about 60 °C at the surface. Remove that variation for 20 s. At linear order in the disturbances T′ and η = h−H, evaluate the coefficients at their base values. Variations in mobility multiply another first-order term. The derivative of surface tension contributes directly.

```text
q = −A ηₓ + B ηₓₓₓ − C T′ₓ             ηₜ = −qₓ
A = ρg H³/(3μ)    B = γ H³/(3μ)    C = β H²/(2μ)
λ = A k² + B k⁴     k = 2π / wavelength
η(0,t) = −C k² (0.1 K) [1−exp(−λt)]/λ     through 20 s
η(0,t) = η(0,20) exp(−λ(t−20))             afterwards
```

A separate finite-volume computation differences the face flux and advances explicitly. It conserves the periodic cross-sectional area. Stability requires resolving the fourth-order capillary term. The test rejects 100 ms at 64 cells and runs the mesh series at 1 ms. With zero surface stress this flat initial layer stays flat. Under K the analytical thickness change at the hot crest reaches −2.3903 µm, then relaxes to −0.7581 µm. R gives −3.0441 then −0.9669 µm. At 64 cells both relative amplitude errors stay below 0.06%.

**A misleading improvement.** With 16 cells under K, halving the step from 100 to 50 ms worsens agreement with the continuous 20 s amplitude. Time discretisation partly compensates for spatial error. Replacing k by 2 sin(k Δx/2)/Δx gives the exact discrete-space amplitude −2.37498 µm. Successive halvings approach that value. Separate the two errors.

The disturbance remains small. The imposed forcing supplies interfacial work without a solved heat budget. There is no nonlinear rupture, front motion or coupling to the frying pan model here.

## A published pan observation outside this calculation

[Fedorchenko and Hrubý (2021), §II, Table I and Eq. 1](https://doi.org/10.1063/5.0035547) report a central dry spot in an initially continuous **sunflower oil** film on a heated coated pan. Their post-rupture rim estimate √[γ(1−cos θ)/(ρh)] gives **52.65 mm/s** from their printed properties versus **55 mm/s** observed. Relative disagreement is 4.27% before rounding the model speed and 3.64% after. A synthetic perturbation of ±0.1 mm about 1.5 mm and ±2° about 30° spans 47.65–58.04 mm/s. No claim that these are actual measurement errors.

This checks a published estimate against its own study. Neither that speed nor the 120 °C experiment qualifies the olive test, the 35–65 °C model, or a law for rupture onset. A prefilled level layer subject only to gravity and a viscosity map would remain uniform, so that model cannot reproduce this observation. Do not insert a dry patch to force agreement.

A useful experiment would measure the free surface temperature gradient, thickness and both surface and depth-integrated transport on the same conditioned oil film. Reverse the gradient and tilt separately. Profile the loaded surface and any residual layer optically before the next trial. A new pathway still requires a connected opening, displaced gas route and suitable advancing conditions. Pinned edges, adhesion, rupture and rewetting need separate evidence. Release from a sealed dry contact remains unresolved.

## Verification

Run `sh test.sh` here. The CSV uses four value columns. For balance they record the mean and surface threshold depths (m), β and γ (SI). For tilt rows the signed gradient in K/m follows the name, then the columns give h, U, u(h) and dissipated W/m² in SI. Viscosity rows give low and high viscosity, minimum and maximum U. Mesh and step rows give exact 20 and 40 s amplitudes then computed amplitudes in metres. The exactGrid row gives discrete-space amplitudes, effective wave number and decay rate. Rim study rows compare model, observation and relative discrepancies. Rim sensitivity reports the speed bounds and depth perturbation endpoints. All code and analyses are original, AI-assisted research. No source figures, footage or full data tables are included.
