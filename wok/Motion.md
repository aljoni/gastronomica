# Motion, contact and flight on a moving shell

The two external inputs to [BowlMotion](../engine/core/src/main/java/org/gastronomica/BowlMotion.java) are the vessel pose and a blade footprint. A parcel receives no target trajectory. Removing a support leaves its existing velocity and gravity to determine what happens next. A parcel landing on a neighbour can stay clear of the steel after flight ends.

## Design choice and evidence

[MovingBed](../engine/core/src/main/java/org/gastronomica/MovingBed.java) already associates moving parcels with a material history. Here the experimental question also requires vertical clearance, free flight and stacked contacts. Each [ShellLoad](../engine/core/src/main/java/org/gastronomica/ShellLoad.java) entry pairs a persistent porous column with a three-dimensional centre, velocity, current mass, contact dimensions and face flag. Reorientation exchanges the boundary conditions on the two material faces. The cells, water and reaction history stay in material order. The earlier flat-bed solver remains independent.

[Unger & Kertész on granular contact dynamics](https://arxiv.org/abs/cond-mat/0211696) motivate the use of unilateral contacts and friction constraints. Rigid proxies let us explore this regime without fitting springs, damping or a tissue yield law to a desired flight. A soft discrete-element model would require stiffness and dissipation data for hot, wet pieces, plus steps small enough to resolve contact oscillations. A continuum calculation would need a constitutive model and an additional treatment of separation and individual identities. The present compromise is a small, deterministic sequential impulse solver with a separate drift correction. Its pair search is quadratic, practical here for 91 proxies. It has no claim to resolve deformation, fracture, adhesion or interstitial flow.

[Guo et al., §§2.1.2–3](https://onlinelibrary.wiley.com/doi/full/10.1002/fsn3.71675) report a mean sliding coefficient of 0.25 and static coefficient of 0.381 for potato against 65Mn steel. That is a different material and surface preparation. We use 0.25 as a dimensionless **scenario** for every interface and repeat with 0.40 to test sensitivity. Neither value is calibrated for oiled steel, blade or piece-to-piece contact. There is one shared friction cone, with no temperature dependence or lubrication law. The oil comparison changes the thermal path while leaving this coefficient alone.

## Reproducible inputs

The [fixture](../engine/core/src/main/java/org/gastronomica/WokExperiment.java) uses SI units internally. Local x and z span the circular opening. Local y points upwards from the bottom. The height is f = k(x² + z²), k = h/R². R = 180 mm and h = 95 mm, or h = 0 for the flat controls. Each centre begins over a distinct site on a 21 mm hexagonal lattice. The circular collision radius r = 9.5 mm and half-depth d = 3, 3.5 or 4 mm approximate each piece. They stay fixed as the mass changes. The visual outline is illustrative. For pitch b and translation (tx, ty) the world coordinates are

```text
X = tx + x cos b − y sin b
Y = ty + x sin b + y cos b
Z = z
```

[Ko & Hu, The physics of tossing fried rice](https://doi.org/10.1098/rsif.2019.0622) describe a translating, rocking vessel and ballistic grain trajectories. We adapt their two-link kinematics at the bottom of the vessel, using their fit to one series of 17 tosses ([equations 3.1, 3.2 and 4.1](https://hu.gatech.edu/wp-content/uploads/2020/08/Hu20-rice.pdf)). We add a smooth amplitude window and subtract the rest translation. Within the first second of a three-second toss command, with t in seconds and angles in radians,

```text
u  = min(1, 3 min(t, 1−t))
A  = 0.2 u³ (10 − 15u + 6u²)
a  = 0.3 + A cos(6πt)
b  = A cos(6πt + 1)
tx = 0.2 (sin(0.3) − sin(a) + sin(b))
ty = 0.2 (cos(a) − cos(0.3) + 1 − cos(b))
```

The vessel rests for the remaining two seconds. The 0.2 m link and 3 Hz carrier describe the imposed input. This shallower paraboloid does not reproduce the study's circular section, stove fulcrum or rice grains. No takeoff location, flight duration or ejection velocity is prescribed.

A stir command moves the blade for 1.25 s and withdraws it for the rest of its three-second interval. For pass i starting at zero, direction **u** has angle 3πi/4 in the x,z plane. The leading tip moves a signed distance s = −125 cos(πt/1.25) mm along **u**. The 88 mm wide ramp extends 45 mm behind that tip. It adds a height of 0.30 times the distance behind the tip, plus a common lift of max(0, 0.20(s − 95)) mm. These are prescribed tool geometry and actions.

- The ramp conforms to the curved support. It can slide under a centre swept across the leading edge at zero lift, or receive a centre already above its top. Its inclined normal pushes and lifts. The side faces, shaft and return path exert no forces. This one-sided approximation allows some visual overlap.
- The model accumulates signed rearward travel in blade coordinates while supported. A rear-edge exit after at least πr of this travel toggles the exposed material face. This is a half-circumference rolling **proxy**. It does not calculate torque or rotational dynamics. In-plane orientation is fixed. Airborne motion by itself never triggers a turn.

## One mechanical step

1. Predict free motion exactly in the inertial frame under gravity (9.81 m/s² downwards). Express the new centre and absolute velocity in the new vessel axes. Estimate the endpoint velocity of each prescribed support. The vessel uses a second-order backward difference after the first secant, including angular motion. The blade uses consecutive tip and lift samples, including the vertical change along the surface.
2. Approximate the lower-face tangent support by a centre height F = f + d √(1 + 4k²(x² + z²)). The wall normal follows the gradient of y − F, with the ramp rise subtracted when applicable. With centre separation Δ and the unit shell normal at the pair midpoint, resolve Δ into normal and tangent components. Set ρ² = |Δt|²/(r₁+r₂)² + |Δn|²/(d₁+d₂)². This common tangent ellipsoid approximates excluded volume even in flight. Search once per step within 1.3 times the sum of radii, considering ρ² ≤ 1.001 as neighbouring contacts.
3. For closing contacts, arrest the inward relative velocity using normal impulse Jn = m* max(0, −vn). Oppose tangential slip with magnitude min(μ Jn, m* |vt|). Here m* is reduced mass, or the full parcel mass against a prescribed support. This perfectly inelastic normal limit dissipates energy. Equal and opposite pair impulses preserve linear momentum. External tool and vessel motions can do work. The thermal account excludes mechanical work, kinetic energy and frictional heating.
4. Project penetrations along the local normal using inverse-mass shares and a tangential displacement correction bounded by μ times the normal correction. This arrests slow static drift. Velocity receives no artificial rebound from this projection. Alternate the pair order, refreshing wall contacts each pass. Stop after at least eight passes when the largest positive 1 − ρ² encountered in a pass is below 0.01, or after 32 passes. The final wall clamp enforces clearance. The recorded maximum of max(0, 1 − ρ) audits residual pair compression in the candidate set. It is a numerical diagnostic. [Finite iterations in rigid contact dynamics](https://arxiv.org/abs/cond-mat/0203575) can introduce apparent compliance and ordering effects. There is no continuous collision detection.
5. Assign direct contact within 2 µm vertical tolerance of F unless the ramp supports the centre. Build connected components over touching proxies. A component without any direct or blade support counts as airborne. An upper member of a supported stack qualifies for neither direct heating nor flight. Connectivity is geometric and can include grazing contacts. The test does not recover a force network. A cylindrical guard at radial distance R − r prevents escape even in flight. Repeated guard engagement can inflate its counter. Treat guard-dominated results as failed open-vessel comparisons.

Contact and flight clocks advance every mechanical step. Travel accumulates centre displacement in the moving vessel frame, including numerical corrections. Every five steps the thermal solver samples the **ending** support state and uses 13 footprint samples for direct heat exchange. Thin contact events can be missed. Unsupported faces see the air boundary. Blade and neighbour conduction are omitted. The default steps are 1/300 s mechanical and 1/60 s thermal. The time refinement halves both.

## Verification and adverse findings

Run from the checkout root with JDK 21.

```sh
(cd engine && ./gradlew :core:test --tests org.gastronomica.BowlMotionTest --tests org.gastronomica.WokOilStabilityTest)
```

[Nine tests](../engine/core/src/test/java/org/gastronomica/BowlMotionTest.java) cover malformed and discontinuous inputs, exact free trajectories under moving coordinates, inclined-plane stick/slip, detachment under super-gravitational floor acceleration and recontact, free pair momentum and centre of mass, stacked support, mirrored slides and the guard, blade roll-off, and repeated and refined tosses.

An initial midpoint estimate of vessel velocity applied at the step endpoint produced about 30 µm of spurious clearance and 57 ms reported flight for a lone centre parcel. The endpoint estimate removes those brief hops in the 300 and 600 Hz regression. A first guard test expected exact saturation at the rim. The subsequent tangential floor correction moves that case 13.625 µm inward at 300 Hz. The test now checks both the zero-friction radius and the predicted friction correction.

### The coating can change the trajectory

The first coating solver conserved mass but developed a persistent alternation between deep and shallow pools after tilting. This can change the temperature history, evaporation and hence the mass used in subsequent contact impulses. The earlier pilot is excluded from the results below.

For each [shell](../engine/core/src/main/java/org/gastronomica/HeatedShell.java) step, freeze the pitch b and let c = cos b. In the study range c is positive. The head of a tile of area A and normalised coating volume h = V/A is H = x sin b + (y + h)c. Each exchange transfers volume down a head difference, capped at one eighth of the smaller face-adjacent tile area times |ΔH|/c. Define G = c |ΔV|/|ΔH| on that edge, zero for equal heads. Then the updated H at tile i is

```text
H′ᵢ = (1 − sᵢ) Hᵢ + Σⱼ (Gᵢⱼ/Aᵢ) Hⱼ
sᵢ = Σⱼ Gᵢⱼ/Aᵢ ≤ 4 × ⅛ = ½
```

Consequently the step stays inside the previous neighbour range and retains at least half of its own head. The area-weighted sum of squared heads cannot increase under the same prescribed tilt because the weights are convex and edge conductances are symmetric. The donor cap separately protects non-negative inventories. This bound controls the coating step alone. It says nothing about convergence of heat exchange, mechanical trajectories or physical oil viscosity. When active it limits the effective levelling rate in a grid- and step-dependent way.

[Five more tests](../engine/core/src/test/java/org/gastronomica/WokOilStabilityTest.java) check a pulse crossing the outer seam, a partly dry pool at rest on level and tilted shells, an alternating angular mode, local head bounds and settling, and refusal to insert a load through an active blade. The four coating cases run on both 12 × 24 and 18 × 32 meshes at 22 °C. The settling test starts with a 12 g annulus, holds level for 5 seconds, applies 0.2 rad pitch for one second and holds level for six more. The largest change per step at **any** radius during the last second must stay below 0.01 mm. In the corrected combined trial the largest inter-frame change during its final second is 0.000432 mm on the reference mesh and 0.000190 mm on the finer mesh. Checking local changes matters because a conserved total or stable mean radius can conceal alternating values.

### Corrected mechanical results

End of the [recorded trials](Trial.java) using the revised head limit, 270 s elapsed, 180 s loaded. Travel and durations are means per parcel. Direct contact means nominal support by the steel footprint, including coated locations. Turns count all face toggles. The last column reports peak residual pair compression as a percentage of scaled separation.

| Trial | Travel (m) | Direct (s) | Flight (s) | Turns | Guard | Compression (%) |
|---|---:|---:|---:|---:|---:|---:|
| plane | 0.000 | 180.00 | 0.000 | 0 | 0 | 0.00 |
| still | 0.037 | 115.79 | 0.000 | 0 | 0 | 0.36 |
| stir | 3.592 | 81.52 | 1.120 | 111 | 0 | 1.45 |
| only | 8.582 | 102.47 | 0.854 | 0 | 0 | 1.00 |
| toss | 11.521 | 76.70 | 2.249 | 139 | 0 | 1.42 |
| time | 11.520 | 81.57 | 2.449 | 231 | 0 | 1.31 |
| fine | 11.521 | 77.01 | 2.229 | 152 | 0 | 1.63 |
| depth | 11.604 | 76.21 | 2.222 | 131 | 0 | 1.45 |
| dry | 11.518 | 76.80 | 2.328 | 141 | 0 | 1.75 |
| friction | 9.800 | 73.88 | 2.516 | 114 | 0 | 1.95 |
| flat | 7.992 | 146.09 | 4.352 | 0 | 54,595 | 1.37 |

The still bowl self-redistributes under gravity. Stirring alone causes short flights as pieces leave the tool. Compare `only` (vessel motion alone) with `toss` (alternating blade and vessel motion) before attributing every airborne interval to rocking. Doubling both update rates barely changes mean travel but increases the face count from 139 to 231, exposing substantial sensitivity in the roll-off approximation. Raising friction also changes travel and turning. The moving flat trial repeatedly hits the artificial guard and cannot support an open-pan trajectory claim. None of the trajectories, contact durations or turn counts has been validated against a matching physical experiment.
