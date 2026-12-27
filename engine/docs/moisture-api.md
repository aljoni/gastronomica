# Embedding the moisture solver

Use Java 21 with the [library JAR](api.md). The engine needs no network, UI, rendering library or host runtime. Run from a clean project root with `./gradlew clean build :cli:installDist`. The [scenario reference](moisture-cli.md) includes replay and JSONL export.

## Select fidelity before the experiment

| Object | Scope | Key limitation |
|---|---|---|
| `Mixture` | Single stirred batch, ingredient operations, transformations and bulk freeze/thaw | One thermal node, phenomenological surface |
| `SpatialFood` | Original finite volumes, contact, convection, radiation, diffusion, evaporation and 100 °C plateau | Single effective water path, no condensation or mechanical purge |
| `PorousFood` | Fixed volumes or moving slabs with sorption, liquid flow, latent transport, signed vapour films and optional drainage | No ice, general elasticity, vacuum, resolved gas pressure or moving phase front |

A detailed model can have larger experimental error. [Cost and refinement](moisture-performance.md) and [held-out comparisons](moisture-results.md) guide model selection. For a host, keep many inexpensive branches until detailed gradients matter. Project a homogeneous mixture only when uniformity is defensible. Projection cannot infer a missing thermal profile. There is no automatic conversion of an already advanced spatial history to another solver.

## Minimal Java client

```java
import org.gastronomica.*;

class Trial {
    public static void main(String[] args) {
        var raw = new Mixture().add(Ingredients.builtIn().get("chicken"), .156, 8);
        var sample = PorousFood.uniform(raw, Geometry.slab(.015, .01, 24),
                Transport.defaults(), MoistureMaterial.muscle());
        var bath = Boundary.contact(74, 400);
        var control = sample.copy().advance(600, bath, bath);
        sample.advance(600, bath, bath, true, true);
        var branch = PorousFood.restore(sample.save());
        var p = branch.observe();
        var c = p.cells().get(12);
        System.out.println(c.food().temperatureC());
        System.out.println(c.mobileKg() + c.associatedKg());
        System.out.println(p.balance().dripKg());
        System.out.println(control.observe().massKg() - p.massKg());
    }
}
```

The two booleans enable low and high liquid drainage. Both default to false. `Boundary.contact` exchanges heat without vapour. `Boundary.air` accepts dry-bulb °C, h in W/(m² K), emissivity, β in m/s and external water partial pressure in Pa. A film with β > 0 enables both condensation and evaporation in this mode, and a **global** atmospheric pressure relief assumption. The older `Boundary` Javadoc describes `SpatialFood` behaviour. Air pressure is fixed at 101325 Pa. Faces persist for one Java call. Swap inputs and drains at a turn, leaving material coordinates fixed. Use `Boundary.insulated()` and disable drains to isolate a face. Radial grids require this at the low end.

* `PorousFood.from(initial, material)` copies an unadvanced `SpatialFood` projection. `uniform` is a shorthand from a `Mixture`. The spatial clock and balance start at zero. Cells retain their bulk history, peak temperature starts at projection, all internal cells require matrix mass and no ice. Bulk extensions cannot be projected.
* `layers(loads, geometry, transport, materials)` accepts one actual mixture per cell with identical `Parameters` and one immutable material per cell. Supply mass consistent with each volume, especially in radial grids. See [Layered.java](../examples/Layered.java). Site density, connectivity and WHC parameters may differ cell by cell. `Transport` and its transformation switch are shared. Harmonic means block a pathway if one side has zero mobility, subject to the global steam exception.
* Load `MoistureMaterial.read(Path.of("examples/moisture/muscle.properties"))` for partial overrides or construct the record directly. See [parameter meanings and ranges](moisture.md). Definitions contain no built-in species mapping. Keep provenance, uncertainty and mappings between [external composition profiles](materials.md) and constitutive properties with the host. Missing parameters default to an engineering assumption, never to a measured value.
* `advance` takes explicit simulated seconds and returns the same owner. Intervals use equal substeps bounded by `Parameters.maxStepSeconds()` (0.01–10 s, default 1), at most ten million requested steps per call. Smaller internal retries are possible. Same inputs, substep schedule, implementation and runtime give deterministic results. Invalid requests, failed solves and excursions outside the operating domain throw `IllegalArgumentException` without committing partial state. Use non-null arguments. Checkpoints are byte arrays, not shared mutable engine storage.
* Initial cell densities 10–3000 kg/m³, reference geometry per [grid constraints](spatial-api.md), nonnegative temperature up to 280 °C for cells. Boundary limits follow the existing records. A cold surface in dry air may cool below zero. Pressure above one atmosphere requires venting. Such unsupported states are rejected. Computational bounds exceed the scientifically credible range. Use short steps and verify resolution when reactions or drying fronts are sharp.
* `Transport.transformations=false` disables inherited structure and chemistry, while retaining sorption, peak memory and WHC pressure when configured. Set `permeabilityM2=0` to disable the latter. D60=0 removes the diffusive liquid path. `gasConnectivity=0` removes internal vapour diffusion. None of these alone seals the external vapour film.

```sh
java -cp core/build/libs/gastronomica-0.10.0.jar examples/Layered.java > layered.csv
```

## Observation contract for interactive applications

One mutable owner per simulation. Run independent copies concurrently. Publish the detached immutable `MoistureProfile` from `observe()` to readers after a step. Never advance a shared owner while another thread reads or copies it. Simulated time is independent of display frames. Pause by withholding calls, resume from the owner or checkpoint, change speed via the number of fixed simulated ticks executed per wall second. Keep tick grouping fixed when exact replay matters. For interactive input split the advance at the event time.

| Quantity | Meaning and status |
|---|---|
| `geometry`, `cells[i].centerM`, `volumeM3`, `geometry.areaM2(face)` | Calculated physical geometry in m, m³ and m². Full thickness for slabs, radius for cylinders and spheres. Cylinder ends and slab edges are excluded. See [slab motion and probes](deformation.md) for changing geometry and [rim coupling](rim.md) for lateral heat. |
| `food.compositionKg`, `massKg`, `food.kg(Component.WATER)`, `food.moisture()` | Model mass accounting and wet-basis ratio. Layer identities and mapping of cells to materials are host metadata. No ingredient provenance in a blended cell. |
| `food.temperatureC`, `peakC`, `meanC` | Computed cell temperature, maximum since projection and heat-capacity-weighted mean. Probe between cell centres by interpolation. Boundary-cell values represent finite volumes. The nearest cell is not a measured interface temperature. |
| `associatedKg`, `mobileKg`, `excessKg`, `activity`, `pressurePa` | Constitutive estimates. First two sum to cell WATER. Excess is a subset of mobile. Pressure is equilibrium water partial pressure. No stored vapour. `food.waterActivity` is the older local reaction proxy. |
| `conductivityWPerMK`, `liquidDiffusivityM2PerS`, `vaporDiffusivityM2PerS`, `porosity` | Effective property estimates. Density follows from `food.massKg()/cell.volumeM3()`. Specific heat is `food.heatCapacityJPerK()/food.massKg()`. `food.volumeM3()` is a separate bulk estimate and does not determine grid dimensions. |
| `food.texture`, `food.sensory`, `food.bubbleCo2Kg()` and `food.liquidFatKg()` | Generic gelatinisation, denaturation and coagulation fractions, approximate aeration and lipid melt, qualitative structure, browning and degradation proxies. Gas-filled porosity and aeration estimate different things. No calibrated colour, reflectance, firmness, mesh or rendered-fat prediction. |
| `balance` | Spatial kg and J totals. External evaporation includes steam. Condensation is positive incoming mass. Vapour energy is signed outwards, boundary heat is signed inwards. Internal totals count absolute transfers across faces. [Equations](moisture.md) define conservation. |

For a cross-section sample the depth or radius axis of the profile. A slab has no lateral information. A host can infer appearance from local wetness, browning and structural change with its own separate calibration. Keep display interpolation out of the physical state. Record input events with library version, initial bytes or ingredient definitions, material parameters, exact simulated intervals, external conditions and drain flags. Record checkpoints for seeking and stream JSONL or CSV observations for plots. No growing command history resides in Core.

Use `copy()` for a counterfactual branch. It duplicates the entire system and does not physically divide it. Only bulk `split` and `combinedWith` currently support physical portioning and recombination. See [evolving geometry](evolving-geometry.md) for conservative transfers, interfaces and interactive cutting, and [reduced pressure](pressure-roadmap.md) for the proposed phase extensions.
