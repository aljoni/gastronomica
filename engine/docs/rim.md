# Two radial zones for a slab · Core 0.5

`RimCoupling` links two independently discretised vertical `PorousFood` columns. It resolves one radial temperature difference at each overlapping height, and permits convection at the cylindrical perimeter. This is a coarse hypothesis for a roughly circular sample. It can help test whether an independent-column result is sensitive to edge exchange. No observed side temperature or colour was used for calibration.

## Public API

```java
var catalog = Ingredients.builtIn();
var material = catalog.get("beef");
double area = Math.PI * .05 * .05;   // initial outer radius 50 mm
double inner = Math.PI * .04 * .04;  // chosen interface radius 40 mm
var diskGrid = Geometry.slab(.028, inner, 32);
var ringGrid = Geometry.slab(.028, area - inner, 24);
var disk = PorousFood.uniform(
        new Mixture().add(material, diskGrid.volumeM3() * material.densityKgM3(), 12),
        diskGrid, Transport.defaults(), MoistureMaterial.muscle());
var ring = PorousFood.uniform(
        new Mixture().add(material, ringGrid.volumeM3() * material.densityKgM3(), 12),
        ringGrid, Transport.defaults(), MoistureMaterial.muscle());
var pan = Boundary.contact(210, 250);
var air = Boundary.air(25, 10, .9, .008, 1200);
RimCoupling.advance(disk, ring, 60, pan, air, true, false, false, 25, 10);
RimCoupling.advance(disk, ring, 60, air, pan, false, true, true, 25, 10);
double fromWallJ = ring.observe().balance().edgeJ();
double linkResidualJ = ring.observe().balance().linkJ() + disk.observe().balance().linkJ();
```

Use disjoint areas and masses. Both slabs share the same axial boundary pair in *material coordinate order*. The two drainage flags refer to those same low and high faces. The last boolean aligns low faces when false and high faces when true. Swap the pan, air and drainage inputs explicitly on turning. The final arguments are edge air temperature in °C and side coefficient in W/(m² K). A zero coefficient insulates the perimeter while retaining conduction between zones. The example coefficient and radius split are experiment inputs. To reproduce the independent-column model, call the two ordinary `advance` methods separately.

Both mutable slabs need one owner and equal spatial elapsed times. A failed advance publishes neither copy. Read observations after return. Save both checkpoints together, recording which is inner, their orientation and the processing actions. The individual frames retain all cumulative heat terms. Partner identity and future forcing are external inputs.

## Flux and geometry

Use each current slab face area A and B to recover interface radius r = √(A/π) and outer radius R = √((A+B)/π). The area-weighted radial coordinate in a zone [a,b] is ∫ρ² dρ / ∫ρ dρ = 2(b² + ab + a²)/(3(a+b)). This gives 2r/3 for the disk and a radius m between r and R for the rim. These are mean radial coordinates. No angular position is resolved.

Merge the two ordered vertical face sequences from the supporting plane. For each overlap of height L and conductivities k₁, k₂ in W/(m K), the common face and the rim wall give conductances in W/K,

```text
G₁₂   = 2π r L / [(r/3)/k₁ + (m−r)/k₂]
Gwall = 2π R Δz₂ / [(R−m)/k₂ + 1/h]
```

Each overlap contributes G₁₂(T₂ − T₁) watts to the disk and its negative to the rim. Each *whole rim layer* of thickness Δz₂ receives Gwall(Tair − T₂) once. For h = 0 use zero. The parts of the shared radial interface above the shorter stack are insulated. Convection spans the outermost rim height. Each substep recomputes geometry, overlaps, material conductivity and powers. This allows nonuniform axial layers and distinct [deformation](evolving-geometry.md) responses while assuming the annulus stays attached and circular. There is no mechanical work, shear, gap or independent shape solver.

This is a [cell-centred finite-volume](https://pages.nist.gov/fipy/en/stable/numerical/discret.html) face gradient approximation to Fourier conduction with a Newton film. The area is evaluated at the face. The exact [steady cylindrical resistance](https://web.mit.edu/snively/www/2_005%20Coursenotes-1.pdf#page=232) uses a logarithmic radius ratio. The two-cell approximation does not reproduce the full cylindrical solution or resolve the axis. Increasing the vertical cell count cannot eliminate radial discretisation error.

## Numerics and accounting

Each interval of at most one second receives equal subdivisions no larger than either material's maximum step. The actual lateral step is additionally limited by 0.45 minᵢ(Cᵢ / ΣGᵢ), using heat capacity in J/K and all incident radial conductances including the outside film. Cells with zero conductance impose no restriction. This numerical margin keeps explicit radial heating a convex temperature update in the constant-capacity limit. Axial diffusion, evaporation and transformations use the existing solver with the assembled powers frozen during that step, including any axial retries. Strong nonlinear changes still require refinement. Failed or out-of-domain solves are rejected. The clock after each public call uses the requested duration directly, including any pre-projection cell history.

`linkJ` and `edgeJ` are positive inward. For a pair advanced together from fresh projections, summed `linkJ` cancels up to roundoff. In a combined balance include exterior wall heat once, along with axial boundary heat and the existing mass and enthalpy terms. There is no radial transport of liquid, vapour, oil or solute, and no side radiation or evaporation. Local axial moisture changes can respond indirectly to exchanged heat. Side dehydration and side searing cannot be inferred from this closure alone.

The sorted intersection and conductance work costs O(N₁+N₂) time and space per substep. Very thin annuli, strong cooling and high conductivity can force many substeps. Calls are limited to ten million coupled steps. The uncoupled model remains the less expensive reference.

## Verification

Run `./gradlew :core:test --tests org.gastronomica.RimCouplingTest`. An insulated uniform-height pair with constant conductivity and no mobile moisture obeys the continuous two-capacity solution ΔT(t) = ΔT(0) exp[−G₁₂(1/C₁ + 1/C₂)t]. The test uses initial temperatures 80 and 20 °C, radii 10 and 20 mm, height 20 mm, four and seven vertical cells, k = 0.4 and 0.8 W/(m K), passive sugar at 1500 kg/m³ and known material heat capacities. Absolute errors of the temperature difference at 60 s were

| Maximum step | Error in K |
|---:|---:|
| 1 s | 0.09072 |
| 0.5 s | 0.04525 |
| 0.25 s | 0.02259 |

The ratios near two support first-order temporal convergence for this reduced problem. The tests also isolate the series edge resistance, evaluate 48 seeded unequal-height exchanges against direct common-wall integration, reverse asymmetric stacks, force stability-limited steps, exercise rollback, and check checkpoint replay and separate balances during deforming meat heating and turning. These are numerical and integration checks. The accuracy of this radial approximation against real cut geometry and independent temperature measurements remains unknown.
