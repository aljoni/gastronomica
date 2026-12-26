# Water loss, dimensions and heat exchange · 0.5.0

An application may choose **fixed coordinates**, a **moving slab**, or **two coupled vertical slabs**. All use the atmospheric moisture model. The moving law is a hypothesis for dimensional sensitivity, with known experimental counterexamples. It provides no food safety assessment.

## Minimal application

```java
var white = new Mixture().add(Ingredients.builtIn().get("egg_white"), .0208, 12);
var sample = PorousFood.uniform(white, Geometry.slab(.005, .004, 40),
        Transport.defaults(), MoistureMaterial.defaults());
var reference = sample.copy();                  // original fixed model
sample.deform(Deformation.isotropic(.5));
var a = Boundary.contact(260, 250);
var b = Boundary.air(25, 10, .9, .008, 1200);
for (var trial : java.util.List.of(sample, reference)) {
    trial.advance(185, a, b, true, true);
    var p = trial.observe();
    var g = p.geometry();
    double x = g.centerM(0);
    double first = p.cells().getFirst().food().temperatureC();
    double surface = ThermalProbe.surface(p, false, a).temperatureC();
    double oneMm = ThermalProbe.atM(p, .001, a, b);
    System.out.printf("%.6f m, first %.2f, face %.2f, 1 mm %.2f °C%n", x, first, surface, oneMm);
    var branch = PorousFood.restore(trial.save());
    branch.advance(1, b, a, true, true);        // turn without reversing material indices
}
```

Use one mutable owner per trajectory. Branch with `copy()`. Publish the detached immutable `MoistureProfile`. A rejected advance does not publish intermediate cells. The same inclusion, parameter, action and step history is required for deterministic reproduction. No wall time, interface or host services are involved.

## What changes

The [shrinkage review by Mayor and Sereno](https://www.sciencedirect.com/science/article/pii/S0260877403001444) motivates separating volume change from the volume of expelled liquid. Air spaces can accommodate part of the deficit. [Moving-boundary drying models](https://www.sciencedirect.com/science/article/pii/S0260877418304060) motivate following the material. We implement a deliberately constrained alternative to a full stress and velocity solve.

In cell i with initial volume V₀ᵢ in m³ and total condensed water Wᵢ in kg, calculate

```text
Vᵢ = V₀ᵢ + η (Wᵢ − W₀ᵢ) / ρw
V  = Σ Vᵢ
A  = A₀ (V/V₀)^β
Δxᵢ = Vᵢ/A
xᵢ₊₁ = xᵢ + Δxᵢ
```

* ρw = 1000 kg/m³ is a round-number partial-volume approximation. The older pore estimate separately uses 997 kg/m³ for condensed water.
* `collapse` η is in [0,1]. Zero preserves the legacy path. One is ideal water-volume loss. Half is the chosen midpoint sensitivity experiment in Lab. It has no claim to universal or material-specific calibration. Gains are reversible. Two cells exchanging equal amounts can change width even at constant total volume. A material whose hypothetical dry volume would be nonpositive is rejected. No minimum final moisture is added.
* `areaExponent` β is in [0,1]. Zero represents a pinned footprint, one an invariant overall depth. The isotropic **envelope** has β = 2/3 from geometric similarity. This says nothing about the isotropy of individual cells. All layers in a column share the current area. Externally choose `new Deformation(eta, beta)`, `pinned(eta)` or `isotropic(eta)` before advancing. Slabs require uniform initial coordinates. Moving faces must stay ordered and separated by at least 1 nm for numerical representation. Cylinder and sphere modes stay fixed.
* The [conditional experimental evaluation](shrinkage-evaluation.md) reports both gains over fixed volume and a clear failure relative to the ideal law. It tests volume given water loss only. No test identifies β from volume.

## Discretisation and balance

See the [moisture equations](moisture.md) for the retained nonlinear water–enthalpy solve. The material index labels a control volume following its nonflowing skeleton. The implicit heat, liquid, pressure and vapour system uses the current geometry throughout a trial substep. For each nonuniform interior face and coefficient K the conductance is A / (Δxᵢ/(2 Kᵢ) + Δxⱼ/(2 Kⱼ)). An impermeable half blocks the path. Wet concentration, pressure and vapour coefficients retain their individual units and driving forces. Face area and the exterior half width enter the film resistance, vapour exchange and drains. Liquid carries sensible heat and vapour carries sensible and latent enthalpy. Each shared face has opposite signed contributions. Only accepted substeps update phase exchange, local reactions, protein exposure and volumes. Recursive retries use the first accepted geometry when solving the second half.

Geometry updates change neither constituent kg nor cell temperature. The stored energy is Σ Cᵢ Tᵢ, with Cᵢ determined by extensive masses. No interpolation or remapping of extensive fields takes place. Work against stresses and atmosphere, surface energy, gas expansion and heat of reaction beyond the existing sensible conversion ledger are neglected. This is an open, low-pressure condensed model. The energy residual verifies that reduced balance only. The next step uses updated distances, areas, density and volume-dependent conductivity and porosity. The current pore closure in `MoistureLaw` clips void fraction to [0,1], with connected gas diffusion proportional to porosity to the power 1.5. It cannot resolve pore pressure or identify overpacking. A dry volume chosen too small for its constituents can give a spurious closed pore state.

`referenceGeometry()` always returns the original grid. `geometry()` gives current extents. `spacingM()` is the mean width. Use `widthM(i)`, `faceM(i)`, `centerM(i)` and `volumeM3(i)` for local calculations. The last face has index N. Density is current mass per current mesh volume. The separate bulk volume and aeration observations have no mechanical effect. Time and storage remain linear in the number of cells for a fixed number of nonlinear iterations. See [verification](deformation-verification.md), [timings](structure-performance.md) and [disk/annulus coupling](rim.md).

## Contact and meaningful probes

An end cell is a spatial average. Its centre moves with drying and its initial sampling depth changes on refinement. For current cell temperature T, conductivity k and R = Δx / (2k), the reconstructed inward heat flux density in W/m² is

```text
q = [h(Tair − T) + hr(Trad − T) + qspecified] / [1 + R(h + hr)]
Tface = T + R q
hr = ε σ (Trad,K + TK)(Trad,K² + TK²)
```

The probe uses current k and a secant radiation coefficient at the observed state. It has no separate surface heat capacity. Evaporation and steam relief already act in the end volume. The probe does not reapply them. It can change immediately on turning. It is an instantaneous approximation, distinct from the integrated heat ledger. `atM` interpolates linearly between faces and centres in current metres from A. Values outside the slab are errors. Compare at common depths on all grids and report face reconstructions separately. In the paired Lab study at 180 s and nominal 210 °C, 16 and 96 cells gave 100.50 and 142.63 °C in the first cell. Reconstructed face estimates were 149.38 and 163.90 °C. At 1 mm the corresponding estimates were 98.86 and 96.08 °C. These values expose a residual surface error, especially around water exhaustion. The largest grid is no experimental reference.

[Clam-shell grill measurements](https://www.sciencedirect.com/science/article/pii/S0023643801908813) and [oil contact heating of potato slices](https://doi.org/10.1016/j.jfoodeng.2019.109868) caution against treating h as a universal material property. A caller can prescribe time-dependent contact without inferring pressure from food temperature. `FilmContact` adds two thermal paths sharing one physical face. `PorousFood.traffic(high)` exposes integrated area in m² s, inward heat in J and water outlet kg and J for matching a finite [cooking medium](medium.md). Only difference readings over intervals with a common path. A dry/wet split affects contact heat and steam generation indirectly. It does not resolve microscopic interfacial moisture exchange, penetration or replacement of insulating air gaps.

## Interpretation and future development

[Experiments on different muscles](https://www.mdpi.com/2304-8158/9/9/1289) and [pan frying of patties](https://www.sciencedirect.com/science/article/pii/S0260877404005102) motivate measurements of directional strain, fluid loss and porosity separately. The present muscle capacity law can expel water and reduce dimensions. It does not solve fibre contraction, force balance or collagen mechanics. It cannot predict curling or thickening of a cut with anisotropic shrinkage. A useful next experiment measures axial and transverse dimensions, drip composition and underside heat flux in the same samples.

Melting steak lipid only changes an observable. Water drains remove water with its sensible heat. The butter pool is a separate charge. Steak fat has no transfer path into that pool. [Choe and Min](https://doi.org/10.1111/j.1750-3841.2007.00352.x) describe competing hydrolysis, oxidation and polymerisation pathways in heated fats. Modelling those from bulk fat kg alone would miss oxygen exposure and lipid composition. No volatile oil mass, smoke, char or combustion products are predicted. [Exposure and connectivity](material-state.md) address different questions.

The next geometry contract should add lateral liquid conductances, exposed steps at unmatched heights, tensorial strain linked to matrix changes, gas-supported expansion and loss of rigidity. For topology changes transfer extensive species and enthalpy by overlap in material coordinates and define how peak and damage histories survive mixing. See [longer roadmap](evolving-geometry.md) and [reduced pressure](pressure-roadmap.md).
