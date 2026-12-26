# Coupling column transport to a deformable support

Core 0.6.0 • [Constitutive and mechanical equations](strip-mechanics.md) · [receiver and cookware](pool.md) · [conditional comparison](strip-comparison.md) · [generic CLI](strip-cli.md)

Use `StripAssembly` for a continuous, bonded material whose changing thermal contact matters. Use `PorousFood` for a single lower-cost fixed or shrinking slab. Use `StripMechanics.laminate` for a standalone mechanical diagnostic with cell-by-cell choices of constitutive law. A custom laminate callback is outside the persistent coupled path. The coupled path accepts one mechanical law per lane, with layer-dependent temperature, composition and transformation state inside that lane.

## Build a strip

In a Java 21 method with `import org.gastronomica.*; import java.util.*;`

```java
var tissue = Ingredients.builtIn().get("beef");
var slab = PorousFood.uniform(new Mixture().add(tissue, .004, 8),
        Geometry.slab(.004, .001, 24), Transport.defaults(), MoistureMaterial.muscle())
        .deform(Deformation.isotropic(.5));
var lane = new StripAssembly.Lane(slab, StripMechanics.Material.fibrous(0),
        PanPool.DEFAULT_DRAIN_RATE);
var room = Boundary.air(25, 10, .9, .008, 1200);
var e = new StripAssembly.Environment(170, 310, room, true, false);
var start = StripAssembly.start(19, .15, 9.80665, true,
        Collections.nCopies(7,List.of(lane)), PanPool.empty(170), e);
var prior = start.advance(120, 1);
var turned = prior.change(new StripAssembly.Environment(170,310,room,true,true));
var next = StripAssembly.restore(turned.save()).advance(5, .5);
System.out.println(next.shape().stations().get(0).gapM());
System.out.println(next.transfer(0).fluxWm2());
```

Each of seven equal **reference lengths** here owns a separate 4 g column, giving 28 g in total. Actual masses and face areas must already be partitioned on input. Reference order defines material coordinates. Changing the angle, spatial assignment or contents changes the result without selecting any food algorithm. One to 64 stations can each carry one to eight parallel lanes. The host owns nonnegative piece IDs. All column and receiver clocks must agree. `start` takes defensive copies. Subsequent values are immutable from the caller's perspective, safe for concurrent read and branching. `copyColumn` returns a private mutable working copy. `change` re-solves the support instantly without altering temperature, clock or mass. On a board both faces see the specified air, while an active receiver remains on the stove.

## What changes each step

1. Current volumes, depths, composition and transformation fields determine section stiffness, target strain and spontaneous curvature. A constrained gravitational equilibrium gives the support fraction, gap, reaction forces and spans. Station length times width reproduces the shrinking broad area. The longitudinal law redistributes area between width and length. A fall in water changes the actual volume and subsequent thermal resistance. Width can **increase** even when volume falls. This is a known limitation of the existing isotropic area closure.
2. Combine the downward thermal paths. With no feedback the full coefficient is always used on the pan. Otherwise f is the local arc average of the near-support weight. For f < 1 estimate open height g as mean gap divided by (1 − f). The prescribed contact coefficient h is in W/(m² K). With plate and adjacent cell temperatures P and S in kelvin, use
```text
Hgap = 0.030 / max(g, 1e−9 m) + 0.8 σ (P+S)(P²+S²)
Hdry = f h + (1−f) h Hgap/(h+Hgap)
hmass = (1−f) hair,mass
```
   When f = 1 use h and no vapour transfer on the plate side. The first term is a stagnant gas conduction estimate. The second is the secant form of grey parallel surface radiation. Nominal h in series keeps the open path finite and approaches direct conductance at zero gap. The dry and liquid paths act in parallel **before** applying the solver's half-cell resistance once. The liquid option replaces a fraction of the face [as documented here](pool.md). Air conductivity 0.030 W/(m K), effective emissivity 0.8, clearance 0.1 mm and the mean-gap reduction are scenario assumptions. Conduction, thermal resistance and radiation relations follow [Lienhard & Lienhard, A Heat Transfer Textbook](https://ahtt.mit.edu/). Real effective contact also depends on pressure and released liquid, as illustrated by [Rocca-Poliméni et al.](https://doi.org/10.1016/j.jfoodeng.2018.08.032). Neither the clearance nor the interpolation was estimated from this study. No friction or pressure-to-h law is supplied. When the slider h is zero both dry and wet contact heat paths to the food close. Film-to-plate exchange and gap ventilation can continue. Positive h re-enables the wet paths with their independent conductance.
3. Exposed faces use `Environment.air`. A lifted downward face sees the same vapour pressure and fractional ventilation. Its effective thermal reservoir is the plate, also used for incoming vapour enthalpy in the dry model. No gas volume, convection cells, trapped pressure, isolated pockets or lateral leakage resistance are resolved. This can overventilate narrow gaps. The split is meaningful only for modest gaps, thin continuous strips and the dry or shallow-film regime.
4. Advance the porous columns, account for outward water, possible lipid flow and sensible enthalpy, and close the finite receiver and plate ledgers. Geometry and contact refresh after every outer step, 0.001–1 s, with equal subdivisions. Receiver and transport substeps need not coincide with this clock. `advance(0,dt)` returns the same state. Align event times and choose a common step for exact replay. Smaller steps allow more frequent support updates. The thermo-mechanical coupling is staggered and first order. No strain work or dissipated mechanical heat enters the thermal ledger.

## Read a frame

`shape().points()` gives the instantaneous support geometry. `supported()` is material-area weighted proximity to the current support, including a board when resting. Multiply by `areaM2()` to get effective contact area. It is distinct from projected span, a hydraulic seal and microscopic load-bearing area. `profile(j,k)` is in **original** A to B order. `face(j,k,high)` returns the current effective boundary for probing. `transfer(j)` records the last completed substep including pre-step dry h, wet fraction and area. Flux is signed sensible boundary heat into food per swept m² s, averaged over the station, from the last downward face. A new assembly reports zeros. Immediately after a turn, shape and instantaneous boundaries are new while the recorded flux still describes the previous interval. Wait a step before comparing the effects on heat flux.

The mechanical solver has no species switch. Local lane histories include changes in depth and water transport. Different lanes can have different depths. Mechanics uses an equivalent shared support and averaged section. In-plane heat and liquid diffusion, in-plane shear, self-contact, viscoelastic memory, fracture, plastic deformation and torsion are absent. The model can curl and relax, but cannot produce arbitrary ruffling or capture a permanent set independently of the persistent thermal state. Apply the slender-beam assumptions especially cautiously to thick samples. An active slope limit indicates extrapolation.

## Persistence and evolution

`save()` writes big-endian GSTR v1 with ID, reference length, gravity and coupling state, boundary conditions, optional [pool](pool.md), segment layout, material laws, drainage coefficients, GMST column frames, transfer observations and CRC32. `restore` checks framing and rebuilds equilibrium. Mechanical coordinates are derived. CRC detects accidental damage and provides no authentication. Separate histories of control actions remain the host's responsibility. Earlier fixed and moving histories do not require GSTR. Tissue outflow extends the GMST ledger as described in [pool](pool.md).

The [whole / fragment bed / compacted benchmark](fragments.md) requires a graph of distinct piece IDs and material coordinates, contact intervals, disjoint exposed/covered areas and a **single** receiver and plate clock. The present implementation advances one strip at a time. Do not update the same pan once per piece over a common interval. A future scene step should gather all patches, exchange equal and opposite inter-piece fluxes, update the pan once, and resolve all supports again. Splitting requires conservative partition of every constituent, reference volume, state-weighted history and enthalpy. Record parent-child mappings and work separately. Compare area-averaged beds against explicitly resolved fragments with identical inventories and randomized contact order. Require zero change in closed-system ledgers on cutting and recombination, vanishing flux across equal-temperature interfaces, invariance to renaming, and refinement of contact and size distributions before adding stirring. Piece IDs and material coordinates are reusable. The present fixed topology, single support and one-dimensional shape are insufficient for loose mince.

This experimental model supplies no food safety, nutritional or microbiological assessment.
