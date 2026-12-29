# First Drop • a finite deposit on a tilted floor

[Design](Plan.md) · [Source and units](Evidence.csv) · [Control inputs](OilChecks.java) · [Reference numbers](Reference.csv)

In this gravity-only comparison, reversing the inclination **does not bring the liquid back to its start**. The deposit thins while spreading. At 128² cells the centre of volume travels 23.89 mm downslope in 30 s and only 11.45 mm back in the next 30 s. Maintaining the incline instead places the centre at 34.26 mm after a minute. The physical contact line and the calibrated footprint remain unknown.

Run `sh test.sh` here in the complete source checkout with a desktop JDK 21. That test builds the shared Core classes, reruns all controls and checks the CSV byte-for-byte. Keep differing outputs. Compare residuals and convergence before interpreting differences between runtimes. Edit a working copy of OilChecks.java for changed starts. The reference sweep took 15.06 s and 89,456,640 bytes peak resident size in one Apple Silicon run with a 256 MiB heap limit. Work and storage per explicit step scale with n². Refinement at fixed viscosity and maximum depth can also require quadratically more steps.

## What is moving?

Depth h is the volume of one mobile liquid per unit base area. Equal square cells of side Δ = 0.2/n metres represent the entire depth. Only centres inside a circle of radius 100 mm participate. At its staircase edge no liquid leaves or climbs a wall. This is a sealed **floor** model. The separate upturn test gives the last 20 mm a gently curving height b = 0.5 mm × [(r−80 mm)/20 mm]². The maximum bed slope is 0.05. This control cannot describe flow on a steep fillet, the sidewall or over a rim.

The temperature is an imposed spatial field held over each call. Use this limit to ask how a given temperature history changes viscosity. Assume instantaneous local equilibration, negligible oil thermal capacity relative to its environment and export of frictional heat to an ideal bath. There is no simultaneous energy solution for the moving oil and plate, thermal advection in the liquid, phase change, thermal expansion, Marangoni stress, contact force, entrained air, support pressure or lift in this probe. The prior flooded squeeze film and the gravity-driven free film have different upper boundaries.

Use viscosity knots measured by [Fasina and Colley, Table 1](https://doi.org/10.1080/10942910701586273), interpolated by XVIII's Bridge.Curve. All occupied cells must be within 35–65 °C, including newly wetted cells. The labels in the CSV identify only the three viscosity inputs. One synthetic density ρ = 900 kg/m³ is shared. These runs cannot identify real oil behaviour on a specific pan.

## Forces, transport and accounting

Take x towards the lowered edge for positive angle α. Set c = cos α, s = sin α. Long-wave, creeping flow with no slip below and zero tangential stress above gives

```text
H = c (b + h) − s x
q = −ρ g h³ ∇H / (3 μ)
∂h/∂t = −∇·q
U = ρ g Δ² Σ h [ c (b + h/2) − s x ]
```

H is a gravitational head in metres and q has units m²/s. Columns remain normal to the nominal pan plane. Terms due to higher-order curvature are omitted. [Huppert (1982)](https://doi.org/10.1017/S0022112082001797) discusses the horizontal viscous limit and independent silicone oil comparisons. [Di and Huppert (2024)](https://doi.org/10.1017/jfm.2024.1063) investigate release over curved beds. The calculations here use their own shallow geometry and are not replications of those experiments.

Take each undirected face once. Let u and v be the depths at higher and lower H respectively. With donor viscosity μᵤ the transferred height is

```text
m = min[u³, (u+v)(u²+v²)/4]
d = Δt ρ g m |ΔH| / (3 Δ² μᵤ)
```

The cubic limit prevents drainage from dry high land. On level ground with uniform μ this reduces to the centred quartic flux. Bed inclination, spatial viscosity and the donor restriction can lower accuracy. The same d is debited and credited. There is no mass cut-off. A static equal-head configuration on a shaped bed remains at rest.

Let B bound the neighbour difference of c b − s x. Each explicit substep limits Δt ρ g max[h²(c h+B)/μ]/(3Δ²) to 0.16. One donor can therefore send at most 4 × 0.16 of its depth in a step. The factor is a numerical margin. Negative depths, over 3 mm depth, invalid occupied temperatures, negative dissipation or failed balance checks are refused. Passing the 3 mm guard alone does not qualify a thin film. Input limits are specific to this control.

Rotation is a prescribed quasi-static change in gravitational direction. Mechanical work is U(new angle) − U(old angle) at the unchanged depth field. At fixed angle, the dissipated energy per step is

```text
ρ g Δ² [ Σfaces d |ΔH| − (c/2) Σcells (δh)² ].
```

The second term matters for finite steps. The independent check compares cumulative loss against initial potential plus imposed work minus final potential. No momentum from a rapidly moving pan is included. Restart requires the complete depth field, fluid properties, bed, clock and remaining programme. Keep prior losses, external work and step count for cumulative accounting. No local material identity can be recovered from h alone. The XVIII provenance counterexample still applies.

## Independent checks and the apparent front

The horizontal similarity test starts at a positive age with a finite radius R₀ = 38 mm and central depth h₀ = 0.45 mm. Use μ = 27.18 mPa s and K = ρg/(3μ). Conservation and the velocity of a material radius give the following infinite-plane solution inside R(t), with zero depth outside.

```text
R(t) = R₀ [1 + 16 K h₀³ t / (3 R₀²)]^(1/8)
h(r,t) = h₀ (R₀/R)² [1 − (r/R)²]^(1/3)
V = 3π R₀² h₀ / 4
sqrt(⟨r²⟩) = R sqrt(3/7)
```

Initial centre samples are volume normalised. Terminal local comparisons use unnormalised analytical centre samples and include quadrature error. The 10 s comparison at 5 ms fixed steps ends well inside the disk. Between 20² and 320² cells the absolute relative RMS-radius error fell from **0.1802% to 0.00162%**. The integral of absolute depth difference divided by true volume fell from **9.59% to 0.172%**. The numerical tail made the strictly positive area 164.0 versus 54.86 cm² respectively. The area at or above 10 µm was 60.0 versus 49.52 cm². Counting any positive float as a measured wetting boundary fails.

All other tests use a volume-normalised paraboloid with 1.6 mL, radius 32 mm and y = 0. The default x is zero and bath 50 °C. Positive inclination is 2.5°. Switch reverses this at 30 s. TiltGrid and Time instead start at x = 48 mm over the curved bed, reverse at 10 s and finish at 20 s.

* At a fixed 2 ms, TiltGrid final x was 52.442, 52.661 and 52.729 mm for 32², 64² and 128². Liquid beyond radius 80 mm was 0.1567, 0.1740 and 0.1698 mL. This regional inventory was **non-monotone** even as the centroid settled.
* At 64², decreasing the step from 10 to 1.25 ms lowered absolute centroid disagreement with 0.625 ms from 4.37 to 0.291 µm. Relative depth disagreement fell from 0.0273% to 0.00182%. The reference is a finer numerical calculation.
* At x = 48 mm with **constant** tilt through 40 s, a 0.5 mm upturn reduced peak depth from 1.000 to 0.751 mm and outer inventory from 0.798 to 0.784 mL at 128². The bed changes where the liquid accumulates. This does not predict a real curved-wall meniscus.
* Maximum observed volume discrepancy was 1.249×10⁻²⁰ m³ and mechanical closure error 1.287×10⁻¹⁹ J. Also tested signed reflection, rejection atomicity, copied-state continuation, dry rest, equilibrium and viscosity bounds. No apparatus result follows from the small residuals.

CSV errors are defined only for Similarity (relative RMS error) and Time (absolute x error in mm), with L1 for both. NaN marks inapplicable comparisons. Outer inventory counts centres r > 80 mm. Other rows use a maximum 50 ms step with internal stability subdivision.

## Three oils and temperature

At 80² after 60 s of constant tilt the olive, canola and safflower substitutions give centroids at **33.85, 34.74 and 37.27 mm** respectively. Multiplying the olive viscosity by 0.9 or 1.1 gave 35.65 and 32.27 mm. This deliberate sensitivity bracket overlaps the inter-profile difference for canola. It is no empirical confidence interval.

At 35 and 65 °C the olive substitution gives 25.73 and 41.22 mm. Fields T = 50 ± 150x, in °C with x in m, give 35.10 and 32.29 mm. Only local viscosity changes. For uniform 50 °C the area ranges from 67.63 cm² for h ≥ 100 µm to 97.75 cm² under the unreliable strictly positive rule. The 10 µm diagnostic gives 76.75 cm².

## Can wetting overturn these conclusions?

For the initial centre of the 50 °C deposit, h ≈ 0.995 mm. A locally flat free surface relative to the floor gives U ≈ 4.67 mm/s downslope, basal shear rate 14.1 s⁻¹, ρUh/μ ≈ 0.154 and (h/R₀)ρUh/μ ≈ 0.0048 at 2.5°, using the 32 mm footprint radius here. These local scales support a bulk lubrication investigation. They cannot certify a leading edge, a new contact line or every local shear rate. Near rest the Newtonian extension drops below the measured shear interval.

Using XVIII's illustrative 30 mN/m surface tension, the capillary length is 1.84 mm. The Bond number based on initial radius is about 301 and that based on peak depth only 0.29. Compare ρ g V sin α with k γ w (cos θᵣ − cos θₐ), an order-of-magnitude sliding check motivated by [Furmidge's experiments](https://www.sciencedirect.com/science/article/pii/0095852262900119). With k = 1 and width 64 mm the cosine difference that balances gravity is 0.321 at 2.5° and just 0.096 at 0.75°. Neither k nor the angles are known for the pan. Even the presence of sliding could be wrong. As in XVIII, omitting boundary traction may reverse a force decision. [Slope experiments](https://doi.org/10.1038/300427a0) also implicate capillarity in lateral instabilities. This solver cannot predict fingers, rupture, adhesion or rewetting.

For a physical assessment, measure width, advancing and receding angles, slope, viscosity versus shear and temperature, deposited volume, surface condition and thickness maps independently. First constrain oil isothermally on a known level substrate, then reserve a second angle and reversal time. Record centre of volume and area at several calibrated detection depths. Include a prewetted control to separate pinning from bulk viscous transport. No physical experiment was performed.
