# Embedding the spatial solver

This page describes the original spatial API. See [PorousFood](moisture-api.md) for the 0.4 mode and its distinct water and pressure assumptions.

Use the [same core JAR and Java 21 setup](api.md) as a bulk client. The library uses no network, GUI or third-party numerical runtime. Start with a bulk `Mixture` and switch to a spatial branch at the point where shape and exposure are meaningful. This example is a simulated intervention, with no safety interpretation.

```java
import org.gastronomica.*;

class Turn {
    public static void main(String[] args) {
        var raw = new Mixture().add(Ingredients.builtIn().get("beef"), 0.2968, 8);
        var shape = Geometry.slab(0.028, 0.01, 40);
        var food = SpatialFood.uniform(raw, shape, Transport.defaults());
        var pan = Boundary.contact(210, 250);
        var room = Boundary.air(25, 10, .90, .008, 1200);
        food.advance(180, pan, room);
        byte[] midway = food.save();
        var control = SpatialFood.restore(midway).advance(180, pan, room);
        var turned = food.advance(180, room, pan).observe();
        var rested = food.advance(180, room, room).observe();

        for (var p : java.util.List.of(control.observe(), turned, rested)) {
            var cells = p.cells();
            double midC = (cells.get(19).food().temperatureC()
                         + cells.get(20).food().temperatureC()) / 2;
            System.out.printf("%.0f s, centre %.2f C, moisture %.2f%%, residual %.3g J%n",
                p.seconds(), midC, 100 * p.waterKg() / p.massKg(), p.balance().residualJ());
        }
    }
}
```

Use `examples/spatial/sear.gastro` for a related run with an explicit trace reducing-sugar pool, additional inspections and slightly different resting air. A turn simply swaps the two reservoirs. The original face retains its chemistry and its neighbours. Keep geometry coordinates fixed when plotting different times. For an odd slab resolution the central cell itself approximates the midplane. For a radial grid use the first cell for the axis and the last for the exposed layer.

## API contract

| Operation | Meaning |
|---|---|
| `SpatialFood.uniform(mixture, geometry, transport)` | Copy and divide a homogeneous mixture by physical cell volume. Never changes its source. |
| `SpatialFood.layers(loads, geometry, transport)` | Supply a `List<Mixture>` with the actual mass for every cell. Same parameters required. Materials may differ. See [external materials](materials.md). |
| `copy()` | Independent complete spatial branch. Use an alternative treatment without duplicating input into a single ledger. |
| `advance(seconds, low, high)` | Apply constant conditions for a nonnegative duration. Split the call when changing contacts. A zero duration changes nothing. The result is the same mutable food. Failures roll back the call. |
| `observe()` | Detached immutable `SpatialProfile` with all cells and a balance scoped to the spatial interval. Cost and output size grow linearly with cell count. |
| `save()`, `SpatialFood.restore(bytes)` | [GSPT v1 checkpoints](state.md). Future boundaries belong to the host. |

The system uses one owner per mutable instance. Synchronise shared reads, writes and access to source mixtures externally. Independent copies can run concurrently. With identical inputs, operations, step partition, runtime and platform, outputs and checkpoints are deterministic. Every call uses equal substeps based on the source `Parameters.maxStepSeconds()`, default 1 s. The limit is ten million nominal steps per call. A boundary change takes effect on the next call only. Repeating short calls with a different subdivision can change results.

Cell observations retain their bulk histories and cumulative simulation times. The spatial clock starts at zero. The solver supports unmixed spatial rest with already shaped materials. Mix, knead, grind, split or add ingredients before projection. The spatial state cannot yet be reshaped or collapsed back to bulk. Custom bulk `ProcessModel` instances are rejected on projection because their transfer rules and cell memory are undefined.

## Inputs and units

* `Geometry.slab(L, A, n)` uses full thickness in m, one face area in m² and n cells. `Geometry.cylinder(R, H, n)` uses radius and axial length in m. `Geometry.sphere(R, n)` needs radius in m. Use 2–512 cells, spacing ≥10 µm, L or R ≤2 m and area or axial length 10⁻⁸–100 in its respective units. Initial density must be 10–3000 kg/m³ per cell. A nonvolatile matrix of at least 10⁻¹⁴ kg per cell must remain. No ice, pure water or sub-zero conditions. Use the bulk engine for liquids and freezing.
* `Boundary.insulated()` excludes external exchange. `contact(T,h)` supplies an impermeable thermal contact. `air(T,h,emissivity,beta,vaporPa)` sets the same radiant and air temperatures. The full `Boundary(airC,h,radiantC,emissivity,beta,vaporPa,flux)` accepts independent radiation temperature and a prescribed absorbed flux. Radiation is either grey emission/absorption or specified net flux. Set emissivity to zero for the latter. A radial low face must be inactive.
* Temperature range 0–350 °C. Convection or contact h from 0–10⁶ W/(m² K). Emissivity 0–1. Vapour transfer β 0–1 m/s. Ambient vapour partial pressure 0–101325 Pa. Absorbed flux 0–10⁵ W/m² inward. These are numerical bounds only. Direct flux can exceed the operating temperature range and cause rejection. Steam generation in a wholly sealed system is unsupported. Give at least one exterior a physically justified nonzero vapour transfer coefficient for atmospheric boiling.
* `new Transport(D60, activation, k, transformations)` selects D at 60 °C (0–10⁻⁷ m²/s), activation energy (0–80000 J/mol), k (0 = calculated, positive up to 20 W/(m K) = prescribed), and whether to run local transformations. Use `new Transport(0, 0, 0, false)` for passive conduction with calculated k and no liquid migration. External surface loss still depends on the applied boundary. Defaults use D60 = 10⁻⁹, activation = 25000, calculated k and active transformations. See [equations and validity](transport.md).

## Observations and accounting

`Cell.centerM` is the midpoint, `volumeM3` the fixed finite volume. `cell.food().volumeM3()` is the old ingredient/CO₂ volume estimate, unrelated to the grid volume. `meanTemperatureC` is weighted by heat capacity. Compute wet-basis water by total water / mass, dry-basis by water / (mass − water). A simple average of cell values is particularly misleading for radial grids. Spatial `surfaceC` equals local temperature. The outermost cell need not equal the true boundary temperature.

Use the **spatial balance** to inspect the whole system. Low and high heat include contact, convection and radiation. Low and high evaporation are surface-film losses. `boilingKg` counts all energy-limited steam escaping through the open system. `ventedCo2Kg` is separate. The diagnostic equations are

```text
residualKg = initialKg − lowEvaporationKg − highEvaporationKg
             − boilingKg − ventedCo2Kg − massKg
residualJ  = initialJ + lowHeatJ + highHeatJ + conversionJ
             − vaporJ − gasJ − storedJ
```

In the **local** ledger, net inward water transfer increases input, net outward water transfer increases drainage, and heat includes net internal exchange. Local evaporated mass already includes steam. Never count intercell drainage as external liquid loss. Local histories predate spatial projection. Local gas is not shared between cells. The fixed domain can contain gas in the composition without expanding mechanically.

## Running and checking

```sh
./gradlew clean build :cli:installDist
cli/build/install/gastronomica/bin/gastronomica --json examples/spatial/sear.gastro > sear.jsonl
python3 tools/profiles.py build/profiles.html
```

Only the optional post-processing scripts use Python 3 and its standard library. The profile generator reads current CLI outputs. Historical evaluations are described [separately](history.md). The [CLI reference](cli.md) covers input commands, changing boundaries and per-cell JSON Lines.
