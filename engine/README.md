# Gastronomica

Gastronomica 0.10.0 is a Java 21 library for simulating how food materials change together. A batch has constituent masses, a thermal state and a processing history. The engine has no recipe classifier. You can warm a stirred sauce, dry an apple slice or change which side of a cut touches a hot plate. The same local equations apply to every cell.

**Experimental model.** Use it to compare simulated treatments. It cannot determine safe cooking temperatures, microbial risk, nutrition, shelf life or fitness for consumption.

Read the [material architecture assessment](docs/general-materials.md) for where catalogue keys stop, how material properties select reactions and what new profiles can express today. The [fragmented materials benchmark](docs/fragments.md) outlines a future comparison of whole, loose and compacted material at equal constituent masses.

## Preparing and layering materials in 0.10.0

Follow a mixture from a finite heated vessel through portioning into a layered column. Carry its composition, thermal state and reaction history into a second experiment. Explore the effect of changing a boundary while keeping the prepared materials fixed. The [standalone Core example](../lasagne/CoreOnly.java) uses no CLI or graphical classes. The [architecture review](../lasagne/Architecture.md) separates the material laws from the [five-sheet experiment](../lasagne/README.md). The [CLI guide](docs/studies.md) describes how to record and replay it.

## Curved vessels in 0.9.0

A finite steel shell responds to local heating, surface losses, a moving oil film and changing contact. The experimental [Java fixture](docs/api.md#curved-vessel-experiment) couples that shell to a seeded assembly of 91 moving parcels. Their heat and material histories persist through tilting, lifting and landing. The [model notes](../wok/Model.md) explain what the oil calculation resolves and why the experiment cannot predict flavour.

Record the combined blade and vessel treatment of *Breath of the Wok* and check it by re-running the recorded commands. Choose unused paths. The [CLI study guide](docs/studies.md) covers all 12 variants and the expected hashes.

```sh
./gradlew :cli:installDist
runner=cli/build/install/gastronomica/bin/gastronomica
"$runner" --wok toss runs/toss
"$runner" --wok toss runs/repeat runs/toss
```

## Dynamic materials in 0.8.0

[CLI study presets](docs/studies.md) provide the public entry points to experimental phase panels and moving beds. These implementations are package-private. Both extend the conservative column model. The [frozen panel](../fire/Cold-evidence.md) exchanges heat between neighbouring columns. The [moving bed](../stir/Mechanics.md) carries the material inventory and previous transformations with each parcel. The Gradle CLI build needs the sibling `fire`, `stir` and `wok` directories. Core still builds separately.

## Cooking environments in 0.7.0

Run [an empty plate and a separate specimen](docs/pan-lifecycle.md) or [a prescribed oven and cooling rack](docs/oven.md). An optional setting law feeds gas and water volume changes back into one-dimensional transport. The wheat preparation calls the ordinary mixture and fermentation APIs.

```sh
./gradlew build :cli:installDist
cli/build/install/gastronomica/bin/gastronomica --oven examples/loaf.oven
java -cp core/build/libs/gastronomica-0.10.0.jar examples/EmptyPan.java
```

[CLI units and grammar](docs/oven-cli.md) · [Thermal and structural profiles](docs/baking-study.md) · [Heating time discrepancies](docs/toast-comparison.md)

## Material mechanics in 0.6.0

Join thermal columns into a [bonded strip](docs/strip.md). Local contraction and stiffness determine curvature under gravity. Lift changes subsequent thermal and moisture boundaries. Choose one-way feedback controls, dry gap contact, a [shared receiver and finite plate](docs/pool.md), or the earlier fixed and moving modes.

```sh
./gradlew build :cli:installDist
cli/build/install/gastronomica/bin/gastronomica --strip examples/laminate.strip > laminate.jsonl
```

[CLI guide](docs/strip-cli.md) · [Mechanical verification](docs/strip-mechanics.md) · [Conditional pork comparison](docs/strip-comparison.md) · [Yolk and dry-material diagnostics](docs/reaction-audit.md). The physics uses material properties and no dish labels. Bending, contact resistance and lipid mobility are exploratory. Longitudinal shortening agreed more closely with the comparison than volume loss. No curl measurements were available for validation. See Lab 0.3.0 for native experiments, timing and yield comparisons.

## Evolving structure in 0.5.0

Use [moving slabs](docs/deformation.md) to let local water redistribution and loss change cell widths, area, density and subsequent transport. Fixed geometry remains the Java default. Compare [exact-depth and reconstructed face probes](docs/deformation-verification.md), inspect [network formation and irreversible dry-protein exposure](docs/material-state.md), or optionally [link a disk and an annulus](docs/rim.md) through signed lateral heat flux. [CookingMedium](docs/medium.md) supplies a separate finite enthalpy and mass ledger for added fat-rich material. The Java API has no native windowing or rendering dependencies.

```sh
./gradlew clean build :cli:installDist
runner=cli/build/install/gastronomica/bin/gastronomica
"$runner" --json examples/structure/albumen.gastro > albumen.jsonl
"$runner" --json examples/structure/turn-moving.gastro > moving.jsonl
```

Read [the API](docs/api.md), [checkpoint additions](docs/state.md), [runtime measurements](docs/structure-performance.md) and [data availability](docs/history.md). The [volume comparison](docs/shrinkage-evaluation.md) favours different assumptions for raspberry and banana. The yolk comparison missed the entry criterion at all eleven temperatures. These are research tools. [Gastronomica Lab 0.3.0](../labs/macos) supplies a native client, controlled studies and interactive scenario recordings.

## Water transport in 0.4.0

Use [PorousFood](docs/moisture-api.md) for a fixed slab, cylinder or sphere when humidity, liquid redistribution, vapour transport or drainage matters. The two earlier modes remain available. Compare a heated sample with and without a liquid outlet, or expose one side to a pan, turn it and follow the internal temperature during rest. [Conservation equations, assumptions and sources](docs/moisture.md) describe how the modes differ.

**Three new experiments, 87 comparisons.** Mean absolute pork moisture error fell from 6.54 to 1.11 percentage points. Cooking loss was still underestimated in all twelve treatments. Carrot drying and temperature predictions worsened, and an empirical comparator beat both solvers on biscuit moisture. The [evidence report](docs/moisture-results.md) separates numerical verification, five previously examined studies, the new comparisons and an engineering fix after the prediction freeze. [Runtime measurements](docs/moisture-performance.md) compare both spatial modes across grids.

```sh
./gradlew clean build :cli:installDist
runner=cli/build/install/gastronomica/bin/gastronomica
"$runner" examples/moisture/muscle-drained.gastro
"$runner" --json examples/moisture/sear-turn-rest.gastro > sear.jsonl
java -cp core/build/libs/gastronomica-0.10.0.jar examples/Layered.java > layered.csv
python3 tools/moisture.py build/moisture.html
```

Open the generated HTML locally. Only the reporting and audit scripts require Python. See [CLI and checkpoints](docs/moisture-cli.md) for commands. All scripts below are simulations with illustrative conditions.

| Experiment | What to compare |
|---|---|
| [Closed muscle](examples/moisture/muscle-closed.gastro) and [drained muscle](examples/moisture/muscle-drained.gastro) | Same bath, no vapour loss. Look for mobile excess with no external loss versus liquid leaving the sample. |
| [Low humidity](examples/moisture/vegetable-low-humidity.gastro) and [high humidity](examples/moisture/vegetable-high-humidity.gastro) | Same slab and temperature. Compare a dry surface, a wet centre and signed vapour exchange. |
| [Closed redistribution](examples/moisture/closed-redistribution.gastro) and [condensing air](examples/moisture/condensing-air.gastro) | Internal vapour alone versus a cold sphere initially gaining water from the environment. |
| [Sear and turn](examples/moisture/sear-turn-rest.gastro) and [bake](examples/moisture/porous-bake.gastro) | Peak versus current temperature, browning, transformations and water profiles. |
| [Layered client](examples/Layered.java) | A porous cap and a pressure-bearing interior, separate constitutive laws and checkpoint continuation. |

The [application contract](docs/moisture-api.md) distinguishes physical fields from qualitative indicators. [Changing geometry](docs/evolving-geometry.md) and [vacuum and freeze-drying](docs/pressure-roadmap.md) are research plans. The 0.5.0 slab implements partial volume change. Spatial ice is confined to the experimental panel. General remeshing remains unsupported.

## Spatial transport in 0.3.0

Keep `Mixture` for well-mixed material. For gradients, project its state into a `SpatialFood` slab, cylinder or sphere and supply the two boundary conditions at each advance. [Start here for the spatial API](docs/spatial-api.md). [The physics notes](docs/transport.md) describe water migration, evaporation, convection, radiation, phase constraints and local transformations.

[Five published experiments](docs/spatial-validation.md) exposed substantial limitations. Three pan-heated beef treatments gave 3.1 °C mean absolute centre error. Potato and bread heating were much too slow and cookies dried completely. The comparison is separate from the [analytical tests](docs/analytical.md). Use [external profiles](docs/materials.md) to compare six raw meat and seafood compositions or add your own. No animal-specific cooking rule is required.

## Long proofs in 0.2.0

CO₂ can dissolve in the liquid or inflate gas cells. Escape increases progressively with cell filling. On 20 treatments from three independent papers, study-weighted mean absolute retention error fell from 44.8 to 15.4 percentage points. Four durum cases worsened and a constant estimate from the original paper was more accurate across these endpoints. See the [investigation and limitations](docs/retention.md).

## Build and run

The project includes the Gradle 9.5.0 Wrapper. Use a JDK 21 installation, either registered with Gradle or selected through `JAVA_HOME`. If a keg-only JDK is not registered, point `JAVA_HOME` at its `Contents/Home` for this shell.

```sh
./gradlew clean build :cli:installDist
./gradlew -q :cli:run --args='examples/spatial/sear.gastro'
./gradlew -q :cli:run --args='examples/bread.gastro'
./gradlew -q :cli:run --args='examples/unkneaded.gastro'
./gradlew -q :cli:run --args='--json examples/long-proof.gastro'
```

On Windows use `gradlew.bat`. The first build may need to download Gradle and JUnit. Test dependencies resolve from Maven Central. Offline mode also allows a restricted local Maven cache for test dependencies. Use `--offline` when the necessary artifacts are cached. The normal library and installed runner require only Java and their own files.

```sh
runner=cli/build/install/gastronomica/bin/gastronomica
"$runner" --json examples/stew.gastro > stew.jsonl
"$runner" --step 0.5 examples/emulsion.gastro
./gradlew test
./gradlew -q :cli:benchmark
./gradlew -q :cli:spatialBenchmark
"$runner" --json examples/spatial/joint.gastro > joint.jsonl
mkdir -p build
```

Optional Python 3 tools use only the standard library. Run them after `:cli:installDist`. Open the resulting HTML files locally.

```sh
python3 tools/profiles.py build/profiles.html
```

The profiles use newly simulated data from the CLI. See [the historical comparison](docs/spatial-validation.md) and [public reproduction commands](docs/history.md).

The runner reads UTF-8 commands with kg, °C and seconds. Use `inspect` to report intermediate readings. For example, pipe the following into `"$runner" -` or save it as a scenario.

```text
add milk 0.45 12
add cornstarch 0.03 22
stir 60 0.7
inspect cold slurry
env 110 13 0.00008 0.1
stir 1200 0.45
```

The boundary sets reservoir temperature, whole-batch conductance in W/K, evaporative transfer in kg/s at one atmosphere of vapor pressure difference, and relative humidity. Compare the final consistency with [one tenth the starch](examples/thin-sauce.gastro).

## Use the library

The dependency-free runtime artifact is `core/build/libs/gastronomica-0.10.0.jar`. Copy it into the host classpath. With `import org.gastronomica.*;`, a short example inside a method is

```java
var stock = Ingredients.builtIn();
var food = new Mixture()
        .add(stock.get("flour"), 0.50, 22)
        .add(stock.get("water"), 0.325, 30)
        .add(stock.get("yeast"), 0.005, 22);
var still = food.copy().rest(480);
food.advance(480, Environment.insulated(), Action.KNEAD, 0.9);
var room = new Environment(28, 2, 0, 1);
double heldKg = food.advance(3600, room).observe().kg(Component.CO2);
double controlKg = still.advance(3600, room).observe().kg(Component.CO2);
byte[] checkpoint = food.save();
var branch = Mixture.restore(checkpoint);
```

A mutable mixture has one owner. Independent systems run concurrently and return immutable observations. Branch with `copy`, physically divide with `split`, and combine into a new system with `combinedWith`. Both additions and combinations account for the energy of contact. A material ledger tracks vapor, gas, drained liquid and skimmed fat. An observation also exposes chemical and structural subsets, intensive estimates and subjective indices. The engine gives no universal food-quality grade.

Run a separate client that adds a process model and compares two sauces.

```sh
java -cp core/build/libs/gastronomica-0.10.0.jar examples/Compare.java
```

## Experiments to try

| Question | Scripts | Readouts |
|---|---|---|
| Does a turn change heat penetration? | [Turned](examples/spatial/sear.gastro), [unturned](examples/spatial/unturned.gastro) | Compare material faces A and B, midplane and carryover during rest. |
| What does a longer exposure change? | [Slow](examples/spatial/slow.gastro), [prolonged](examples/spatial/prolonged.gastro), [joint](examples/spatial/joint.gastro) | Compare moisture, temperature gradients and generic protein changes. |
| What changes with thickness or exposure? | [Thin](examples/spatial/thin.gastro), [thick](examples/spatial/thick.gastro), [one side](examples/spatial/one-sided.gastro), [insulated](examples/spatial/insulated.gastro) | Compare temperature at the same depth or fractional position. |
| Where does moisture leave? | [Carrot](examples/spatial/drying.gastro), [bread](examples/spatial/bread.gastro) | Compare local water, browning, steam and surface loss. |
| Does changing work, water or yeast change aeration? | [Bread](examples/bread.gastro), [unkneaded](examples/unkneaded.gastro), [wet batter](examples/batter.gastro), [unleavened](examples/unleavened.gastro) | Compare generated CO₂, retained CO₂ and strength after proof. |
| How does gas escape over three hours? | [Long proof](examples/long-proof.gastro) | Compare CO₂ in bubbles, dissolved and vented at half-hour intervals. |
| Can a strong matrix lose its gas? | [Overheated dough](examples/overheated.gastro) | Compare the normal bake inspection with the additional high heat period. |
| What stabilizes dispersed fat? | [With yolk](examples/emulsion.gastro), [without yolk](examples/separation.gastro) | Compare dispersed share after rest, before skimming. |
| How does starch concentration affect texture? | [Sauce](examples/sauce.gastro), [thin sauce](examples/thin-sauce.gastro) | Look at both gelatinized fraction and consistency. |
| What changes during reduction? | [Stew](examples/stew.gastro) | Follow water lost, salt concentration and protein aggregation. |
| Can sugar brown without protein? | [Dry caramel](examples/caramel.gastro) | Inspect CARAMEL, MAILLARD and degradation separately. |
| What happens at a phase change? | [Freeze and thaw](examples/freeze-thaw.gastro) | Inspect ice mass while bulk temperature stays at 0 °C. |

## Documentation and evidence

* [Spatial costs and fidelity](docs/spatial-performance.md) compares speed and error across grids, substeps and bulk operation.
* [Animal tissue evidence](docs/animal-evidence.md) and [muscle modelling priorities](docs/meat-research.md) describe what is known and deferred.

* [Embedding and extending the public API](docs/api.md) covers installation, thread safety, operations, diagnostics and plugins.
* [Architecture and numerical methods](docs/architecture.md) explains the update order, complexity, parameters and development priorities.
* [Ingredients](docs/ingredients.md) documents the 21 archetypes, provenance, validation and [external TSV example](docs/brine.tsv).
* [Checkpoints](docs/state.md) specifies versioned binary persistence. [CLI](docs/cli.md) covers scenario syntax and JSON Lines.
* [Thermal model](docs/thermal.md), [structure](docs/structure.md) and [chemistry](docs/chemistry.md) explain equations, data sources, approximations and limitations.
* [Verification](docs/verification.md) reports 175 tests, reference comparisons, sensitivity and scenario outputs. [Performance](docs/performance.md) describes the measured workload and its limits.

The strongest evidence concerns pure-water properties and balance equations. Starch and protein kinetics have within-study checks. Gas retention, crust temperature, texture, flavour and degradation remain qualitative. A single bulk thermal node cannot predict temperature inside a particular piece of food. Measurements on a physical system are needed before interpreting these outputs quantitatively.
