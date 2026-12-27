# From differential contraction to contact

**Core 0.6.0 · Mechanical formulation and numerical checks**

A strip can lift off its support even under symmetric heating. In a test where only the upper half can shorten, the free strip acquires positive longitudinal curvature. Moving the active material to the lower half reverses the sign. Putting equal active layers on both outer surfaces produces the same mean shortening with zero curvature. The support and gravity strongly change the final shape.

![Underside heights for three arrangements in zero gravity and on a support](../tools/beam/laminate.svg)

These are solver coordinates for an unnamed material. The vertical axes differ. The calculation does not estimate how much a real rasher should curl. The [separate comparison with pork measurements](strip-comparison.md) concerns one constituent strain relation only. These calculations provide no consumption or safety assessment.

## Choosing the approximation

[Classical bonded strip theory](https://doi.org/10.1364/JOSA.11.000233) relates incompatible free strains to bending moment. [Rod models of cooking spaghetti](https://doi.org/10.1103/PhysRevE.101.013001) motivate a low-dimensional treatment under gravity and constraints. [Large-strain anisotropic modelling of heated tissue](https://pmc.ncbi.nlm.nih.gov/articles/PMC12615324/) illustrates both the significance of fibre orientation and what a small model omits.

Here a station is a short section of strip containing one or more bonded through-thickness columns. The mechanical model resolves bending **along one material axis**. It keeps the mass and volume in each physical column. The assembly recomputes equilibrium between transport steps. There is no angular animation, time-to-curl rule, food-name lookup or renderer input.

This is an instantaneous, rate-independent bending approximation for slender, continuous material. Use it as a sensitivity case. Inspect the thickness relative to length, the size of differential strains, and the angle limiter. The thickest steak settings are outside the slender limit. Free contraction, the apparent contact fraction and the strain-dependent dimensions are provisional model choices.

## Calling the public API

```java
// row is List<PorousFood> with actual masses allocated to this station.
// Rows have equal reference lengths. Columns may use different depth grids.
var fibre = StripMechanics.Material.fibrous(0);  // axis along the strip
var soft = StripMechanics.Material.soft();
var laws = List.of(fibre, soft);
var sections = new ArrayList<StripMechanics.Section>();
for (var row : rows) {
    sections.add(StripMechanics.section(lengthM / rows.size(), row, laws));
}
var shape = StripMechanics.solve(lengthM, sections, false, 9.80665);
var first = shape.stations().getFirst();
double projectedAreaM2 = first.widthM() * first.lengthM();
double supportedM2 = projectedAreaM2 * first.contact();
```

For a different law in every layer, use `StripMechanics.laminate` with an `Assignment` callback taking lane and material cell indices. Supply a deterministic callback and leave all input columns untouched. For independently measured strains and stiffnesses supply `Section` records directly. Equilibrium evaluation reads the inputs without advancing them. Share immutable results freely. Do not change the owned spatial inputs concurrently. `StripAssembly` handles continuous thermal feedback with one law per lane. The standalone laminate projection also supports laws within a lane.

The beam can be turned by setting the solver's `turned` flag. Coordinates still progress in original material order. The sign of natural curvature is reflected and equilibrium is recomputed above the same horizontal support. A complete assembly also swaps the thermal sides. No history is erased. Calling with zero gravity gives a free-bending control with an orientation convention described below.

| Observation | Units and interpretation |
|---|---|
| `Shape.lengthM`, `spanM` | Deformed material arc length and horizontal end-to-end distance, m |
| `Shape.nodes`, `points` | Station boundaries and finer material subinterval boundaries. Each point is horizontal position from the first end and underside lift, m |
| `Station.xM`, `liftM`, `gapM` | Midpoint position and height, then mean gap over the entire material station, m |
| `Station.slope` | Local vertical change divided by horizontal change at the midpoint |
| `Station.strain` | Stiffness-weighted fractional change of material length. Shortening is negative |
| `Station.naturalPerM`, `curvaturePerM` | Signed target and average realised curvature in the reduced bending measure, m⁻¹. Positive is concave up |
| `Station.lengthM`, `widthM`, `thicknessM` | Material arc length, equivalent width and mean thickness, m |
| `Station.rigidityNm2` | Section bending rigidity, N m² |
| `Station.reactionN` | Integrated normal reaction, N. A boundary node shared by two stations contributes half to each |
| `Station.contact` | Nominal fraction in thermal contact under the assumed surface compliance |
| `Shape.limited` | True for an angle-constrained active set. Treat results near the limit as qualitative |

## Local properties and provenance

Let J be current cell transport volume divided by reference volume. In moving mode this includes the [water-volume closure](deformation.md). Let p be the fraction of the **susceptible** protein which has denatured, using denatured mass divided by susceptible protein mass, limited to [0,1] and set to zero if no susceptible protein is present. The underlying state tracks denaturation separately from aggregation. The mechanical law uses denaturation and peak cell temperature T in °C. It has no fitted history of stress relaxation.

For S(x) = u²(3−2u) with u limited to [0,1] from x, and fibre angle θ relative to the strip axis, use

```text
d = parallel cos²(θ) S((T−60)/25) + transverse sin²(θ) S((T−40)/25)
ε* = J^(1/3) (1 − p d) − 1
E = rawPa + p (setPa − rawPa) + crystalPa × solid lipid mass / current mass
```

The first factor of the free stretch apportions the existing volume response isotropically. The second redistributes extension toward or away from the material axis at the same volume. The cos² projection corresponds to the axial component of a strain tensor with two principal directions. We apply this approximation even for finite changes. Components normal to the plane, reorientation and Poisson response are unresolved. In particular, an additional longitudinal contraction can force a transverse expansion. That failure is observed in the [dimensional comparison](strip-comparison.md).

| Parameter | Value or choice | Evidence and uncertainty |
|---|---|---|
| Fibre modulus scales | 12 kPa raw, 83 kPa transformed | [Feyissa 2011, Eq. 5.11 and accompanying text](https://backend.orbit.dtu.dk/ws/portalfiles/portal/5796903/Phdthesis_Aberham%20Hailu%20Feyissa_2011_finalver.pdf#page=75) supplies these scales for a meat transport model. Using them as longitudinal effective bending moduli and interpolating by p are transfers. They are unmeasured for these demonstrations. |
| Activation windows | Along 60–85 °C, across 40–65 °C | Distinct timing of [longitudinal and transverse shrinkage](https://pubmed.ncbi.nlm.nih.gov/28460973/) and [temperature, ageing and muscle dependence](https://doi.org/10.3390/foods9091289) motivate these ranges. Smoothsteps avoid jumps. They are neither resolved protein species nor universal kinetics. Above the window the response saturates. |
| Directional shortening amplitudes | Along 0.15, across 0.08 | Exploratory *additional* contractions. Longitudinal changes around 20–30% were reported for some hot beef samples. Transverse changes reported as area loss cannot be used directly as linear strains. The selected shares leave room for isotropic loss. Neither is fitted to bacon. |
| Soft material | Matrix 1.6 kPa at both ends. Solid lipid scale 12 kPa | [Porcine subdermal fat](https://pubmed.ncbi.nlm.nih.gov/20309602/) gave a shear parameter near 0.53 kPa. The incompressible small-strain conversion E ≈ 3μ suggests the matrix scale. [Adipose microstructure](https://www.sciencedirect.com/science/article/pii/S0020768310002465) motivates support independent of liquid lipid. The additional crystalline term borrows the raw modulus scale for sensitivity only. No measured hot tissue rheology supports its magnitude. |
| Surface compliance | 0.1 mm by default | An unresolved height tolerance. No measured surface roughness or force-dependent area law is claimed. Pass a different clearance into `solve`, including zero, to evaluate sensitivity. |
| Mechanical resolution | Four subintervals per station, configurable even integer | A cost compromise. A single station with only four subintervals can miss a short free end entirely. See the refinement test below. |

Temperature supplies the directional activation, while the protein history limits its progress. The two gates may overlap in what they represent. The current shared denaturation law is an important source of error. [Studies of differences in myosin stability](https://pubmed.ncbi.nlm.nih.gov/33964804/) motivate a future treatment by independently evolving populations. Neither irreversible collagen shortening nor solubilisation has its own state. Drying affects volume, local geometry, lipid concentration and bending stiffness. There is no measured moisture–modulus relation or independently calibrated permanent set. Differences in free strain can disappear and a strip can flatten again.

## From local strain to an equivalent section

For each station, calculate current broad face area A as the sum of its column face areas and volume V as the sum of their transport volumes. The equivalent thickness is H = V/A. A layer contributes its physical volume v at its normalised depth rescaled into H. A cell centred at original slab fraction f has z = H(f − 1/2). Its mapped thickness is h = H times its fraction of that column's depth. This reduction preserves layer volumes, not every local width and elevation in an interleaved sample.

With e the section extension at its elastic centroid, the compatible axial strain through thickness is approximated by e − κ(z − z₀). Minimising the quadratic energy of the mismatch against ε* gives the following section result, retaining the exact second moment of each layer.

```text
wᵢ = Eᵢ vᵢ
z₀ = Σ wᵢ zᵢ / Σ wᵢ
e = Σ wᵢ ε*ᵢ / Σ wᵢ
I = Σ wᵢ ((zᵢ−z₀)² + hᵢ² / 12)
κ₀ = −Σ wᵢ ε*ᵢ (zᵢ−z₀) / I
ℓ = (1+e) Lref / station count
B = I / ℓ
width = A / ℓ
```

The weights use current volume. Rigidity B includes modulus, in N m². Arc length times width equals physical broad-face area. Multiplying by H recovers volume. A broad-face area change obtained from transport is therefore used once. This section law reallocates length and width. It does not impose another volume sink or add constituent mass. Inversion negates κ₀. Side-by-side lanes at equal depth cannot produce lengthwise curvature from different *uniform* free strains alone. Their through-thickness moments, or a thermal gradient, are required. In-plane bending and twist need additional coordinates.

## Gravity and the obstacle

Use arc increments sᵢ and vertical underside nodes yᵢ. Define uᵢ = (yᵢ₊₁ − yᵢ)/sᵢ, the sine of the segment angle. To first order, the change of u approximates a rotation. For each interior joint i the two adjacent half-segments combine in series.

```text
rᵢ = (sᵢ₋₁ κ₀,ᵢ₋₁ + sᵢ κ₀,ᵢ)/2
Kᵢ = 2 / (sᵢ₋₁/Bᵢ₋₁ + sᵢ/Bᵢ)
minimise  Σ Kᵢ (uᵢ − uᵢ₋₁ − rᵢ)² / 2 + Σ Wᵢ yᵢ
subject to yᵢ ≥ 0 and |uᵢ| ≤ sin(45°)
```

Each subinterval contributes half its weight to each endpoint. The support is frictionless. Positive multipliers at the floor supply the reaction. The horizontal increment is √(sᵢ² − Δyᵢ²), which preserves the arc length of each straight subinterval exactly. The moderate-rotation constraint keeps this projection single-valued. The realised curvature is a finite difference of u with respect to arc length. For a smooth curve this measure equals cos(angle) times the geometric curvature. Accuracy degrades as angles grow. Thickness offsets are treated vertically and the equilibrium line is approximated by the underside. This ignores changes in centre-of-mass height from rotation of a finite cross-section. Full elastica, self-contact and folds are outside this approximation.

The convex active-set solver starts on the plane. It solves for feasible vertical increments, merging linked nodes that have reached an angular bound and eliminating active support nodes. Each subproblem has at most two occupied subdiagonals. An equality solve is linear in node count. Negative constraint multipliers release contacts or angular bounds. A tensile residual smaller than 10⁻¹⁰ × max(1 N, total weight) is tolerated. The iteration limit is 20 times the interval count plus 100. Failure raises an exception rather than accepting a partial result. A free strip at zero gravity has rigid tilt and height ambiguity. If the natural solution fits the rotation range, choose equal endpoint heights where possible, shift into the angular range and set the lowest point to zero. At zero gravity, geometric touch has no normal load.

Nominal thermal contact is the arc average of max(1−y/δ,0) over the piecewise-linear solution for clearance δ. At zero δ it counts exactly flat intervals at zero height. This estimate smooths the discontinuity between a point touching and a flat patch. It is distinct from the solved normal force. There is no feedback from pressure or friction. The local mean gap and contact feed the next thermal step when coupling is enabled. An unloaded shape calculation alone does not change any cell.

Bending and gravity are used for quasi-static equilibrium. No mechanical work or dissipation is deposited in the thermal ledger. The model conserves its constituent and thermal inventories subject to their own boundary and reaction terms. A fully thermomechanical first-law balance would additionally require stored and dissipated mechanical energy, contraction work and external work during turning.

## Numerical checks and interpretation

The [test suite](../core/src/test/java/org/gastronomica/StripMechanicsTest.java) covers the following.

* For equal layer thicknesses and moduli the free curvature equals 3Δε/(2H). A 2% mismatch across 4 mm produces 7.5 m⁻¹. Layers are projected from 2, 8 or 40 cells. A renamed load produces the same section. The projection leaves checkpoint bytes unchanged.
* Uniform material and symmetric laminates shorten without bending. Rotating the active axis, exchanging layers or changing the loading changes the solution. Changing clearance leaves the geometry unchanged at the current step.
* The simply supported arched limit uses L = 0.1 m, B = 0.001 N m², κ₀ = −8 m⁻¹ and 10 g mass at 9.81 m/s². For uniform weight per length q the middle height is −κ₀L²/8 − 5qL⁴/(384B) = 8.72265625 mm. The absolute errors for 8, 16, 32, 64 and 128 intervals are 0.015967, 0.003992, 0.000998, 0.000249 and 0.000062 mm. The factor of four per doubling is specific to this smooth solution.
* Positive curvature can instead produce a central contact patch and two lifted ends. Where there is room for both ends, the free end length b = √(2Bκ₀/q) and its height κ₀b²/4 follow from zero shear and natural curvature at the free end and zero height, slope and curvature at detachment. With L = 0.15 m, B = 3 × 10⁻⁵ N m², κ₀ = 15 m⁻¹ and mass 36 g, the limit is 1.434 mm. Four intervals predict no lift at all. At 128 intervals the calculation gives 1.433 mm. Exact flat-contact length converges more slowly because endpoints move in grid increments.
* A fixed seed draws 250 heterogeneous configurations, including some that reach the angle bound. Checks cover area, arc length, finite nonnegative gaps, reaction sign and integrated vertical force. These are solver invariants. They do not assess physical predictive accuracy.

### Anonymous material demonstration

[LaminateStudy.java](../tools/beam/LaminateStudy.java) uses a 100 × 30 × 4 mm slab at 20 °C, mass 12 g, with 74% water, 24% protein and 2% minerals. Equal 90 °C sealed contacts at 500 W/(m² K) isolate thermal activation from drying and pan feedback. The activated half has 2% maximum extra longitudinal contraction, a zero perpendicular component and the same 100 kPa modulus as the passive half. These synthetic controls test the equations. At 300 s the 99 mm material arc has 9.188 mm free lift. Gravity reduces the peak to 0.382 mm. Inverting the strip at equilibrium gives 0.053 mm peak lift. Equal active layers placed on both sides of the passive core give the same 99 mm length and zero lift. Only the through-thickness arrangement differs.

[Summary data](../tools/beam/laminate.csv) · [Solved coordinates](../tools/beam/profiles.csv) · [Refinement table](../tools/beam/convergence.csv)

Run in the Core repository with Java 21 and Python 3.9+.

```sh
./gradlew :core:jar :core:test --tests '*StripMechanicsTest'
cd tools/beam
java -cp ../../core/build/libs/gastronomica-0.10.0.jar LaminateStudy.java
python3 -B figures.py
```

A subsequent assembly should preserve material positions and history when subdividing stations, maintain separate support and inter-piece contact maps, and distinguish a wet bridge from a point of mechanical contact. The strip is a low-cost instance of such a contact network. It contains no graphical vertices, automatic cutting operation or fragment dynamics.
