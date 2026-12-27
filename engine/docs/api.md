# Embedding Gastronomica

[Independent cookware](pan-lifecycle.md) supports preheating, attaching and detaching strips, independent slab patches, and a combined inventory. [Baking scenarios](oven-cli.md) expose a text interface to the same oven APIs.

Core 0.7 adds the [prescribed oven, ventilated rack and aerated slab](oven.md) with [GMST 4 restart](state.md). The host supplies the active specimens at every advance. Existing slab boundary and observation signatures are unchanged.

Core 0.6 adds the [bonded strip API](strip.md), [mechanical diagnostics](strip-mechanics.md) and [mass and heat receiver](pool.md). Existing fixed and moving calls remain available. MoistureProfile.Balance adds lipidKg and lipidJ and retains the former constructor signatures. Recompile clients using record patterns. The [strip CLI](strip-cli.md) demonstrates inputs without a graphical host.

Core 0.5 adds [deforming transport](deformation.md), [two-zone heat coupling](rim.md), [structural observations](material-state.md) and [finite cooking media](medium.md). The former four-argument Geometry and public Cell and Balance constructors remain available. New record components affect reflective schemas, equality and record patterns. Recompile consumers with exhaustive record deconstruction and use named fields in structured data.

For water partition, humidity, liquid drainage and coupled transport see [the porous API](moisture-api.md) and its interactive host contract.

The Java 21 public API is in `org.gastronomica`. The library JAR contains the built-in ingredient catalogue and has no runtime dependencies. The CLI and JUnit are separate. No GUI, file access outside the bundled resource, host application, background thread or network connection is required for a normal run.

For fixed solids, [spatial projection](spatial-api.md) provides physical depth, material-specific cells, separate boundary contacts, water and heat balances. [External profiles](materials.md) can resolve partial data against a named template before constructing a mixture.

## Bring the library into a host

Run `./gradlew :core:build` and copy `core/build/libs/gastronomica-0.10.0.jar` into your application’s `libs` directory. In the host's Gradle build use

```groovy
dependencies {
    implementation files('libs/gastronomica-0.10.0.jar')
}
```

Alternatively run `./gradlew :core:publishToMavenLocal`, enable `mavenLocal()` in the host and use `implementation 'org.gastronomica:gastronomica:0.10.0'`. The publication is local. The build also emits a sources JAR and a Javadoc JAR. Browse `core/build/docs/javadoc/index.html` after building.

[Compare.java](../examples/Compare.java) is a complete standalone client. It registers a model, branches via serialization, evaluates a texture metric and optionally writes a checkpoint to a new path. Run it from the project root with a Java 21 JDK after building.

```sh
java -cp core/build/libs/gastronomica-0.10.0.jar examples/Compare.java
```

To run a scenario from Java, import `org.gastronomica.*` and use the following in a method.

```java
Ingredients stock = Ingredients.builtIn();
Mixture dough = new Mixture()
        .add(stock.get("flour"), 0.50, 22)
        .add(stock.get("water"), 0.325, 30)
        .add(stock.get("salt"), 0.009, 22)
        .add(stock.get("yeast"), 0.005, 22);
dough.advance(60, Environment.insulated(), Action.STIR, 0.9)
     .advance(480, Environment.insulated(), Action.KNEAD, 0.9)
     .advance(3600, new Environment(28, 2, 0, 1));
Observation proof = dough.observe();
Mixture baked = dough.copy().advance(1800, new Environment(210, 1.8, 0.00012, 0.02));
Observation result = baked.observe();
double massErrorKg = result.ledger().residualKg(result.massKg());
double gasRetainedKg = result.kg(Component.CO2);
double dissolvedKg = result.dissolvedCo2Kg();
double bubbleKg = result.bubbleCo2Kg();
double aeration = baked.evaluate(sample -> sample.texture().aeration());
```

## Ownership, concurrency and time

`Mixture` is mutable and single-owner. Synchronize externally around **all** accesses if sharing one instance across threads, including reads, checkpoints and both inputs to a combination. Independent mixtures can run concurrently. Copying a mixture copies its dynamic arrays. The catalogue, ingredient definitions, configuration, boundary records and observations returned by the engine are immutable and may be shared. Extensions must be deterministic, stateless, thread-safe and free of side effects.

The same ordered operations, model versions, parameters, JDK and execution platform produce deterministic results. The engine never samples a random source or wall clock. Floating-point library differences may affect the last bits on other platforms. A checkpoint preserves exact binary64 values. A time interval with changed environment or work is a **new call** to `advance`. Nothing evolves between calls. Time is relative to the batch, measured in seconds. Preserve your own future commands alongside a saved state.

## Operations

| Method | Contract |
|---|---|
| `new Mixture()` | Empty batch with defaults. Observe or save immediately. Add material before positive-duration work. |
| `new Mixture(parameters, model...)` | Explicit immutable settings and ordered extension set. |
| `add(ingredient, kg, temperatureC)` | Inserts a measured mass at its own temperature. Wet input must be −60 to 100 °C. Dry input may reach 350 °C. Water below zero starts entirely frozen. At zero it starts liquid. Minimum addition 10⁻⁹ kg. Combined cumulative input cannot exceed 10⁶ kg. |
| `rest(seconds)` | Insulated rest. Structure, reaction and venting continue. |
| `advance(seconds, environment)` | Same as REST with a chosen boundary. Heat or cool by specifying the reservoir temperature and coupling. |
| `advance(seconds, environment, action, intensity)` | Apply REST, STIR, KNEAD or GRIND along with heat and moisture exchange. Intensity 0–1, REST requires 0. |
| `copy()` | Independent what-if branch. The source is unchanged. |
| `split(fraction)` | **Mutates the source** and returns the removed representative portion. Both portions have the same intensive properties and proportional ledgers. Permitted range 10⁻⁹ to 1−10⁻⁹. For kg removal use `split(kg / observe().massKg())`. Discarding the returned reference removes that lineage from your application. |
| `combinedWith(other)` | Creates a new blended batch. Inputs are unchanged. Parameters and ordered model keys must match. Clocks combine by maximum, with no implicit ageing. Blend same-age portions for a shared timeline. |
| `drain(kg)` | Removes exactly the specified amount of liquid water, leaving all solutes. Cannot remove ice. |
| `skim(kg)` | Removes undispersed, molten lipid up to `liquidFatKg × (1 − texture.dispersed)`. No water is taken. |
| `observe()` | Returns a detached record with complete composition and diagnostics. |
| `evaluate(function)` | Applies a domain-specific projection to a fresh observation. Use any Java `Function<Observation,T>`, including one that returns a multi-component profile. |
| `save()`, `Mixture.restore(bytes, models...)` | See the [checkpoint contract](state.md). |

Mutating calls return the receiver, except `split`. They use a candidate state and commit after validation. Invalid numerical arguments, incompatible systems, invalid state bytes or missing ingredients generally raise `IllegalArgumentException`. Positive-duration work, splitting or draining an empty batch raises `IllegalStateException`. Null API references may raise `NullPointerException`. Extension exceptions propagate and leave the pre-call state intact. Side effects outside the engine cannot be rolled back. Callers must never re-enter the mixture from an extension.

### What gets blended

A raw addition combines enthalpy, lays down new material with its own unprocessed traits, and lowers contact uniformity in proportion to compositional differences. Let p and q be input mass shares and TV be half the sum of absolute differences between normalized constituent vectors. The mass-mean uniformity is multiplied by `1 − 3 p q TV`. Direct mixture combination assumes intimate contact without this raw-addition penalty. It preserves the weighted uniformity of the originals. STIR, KNEAD and GRIND relax uniformity toward 1 at `intensity/25` per second. Grinding relaxes representative particle size toward 10 µm at the same rate, never increasing an already smaller size. Mechanical work supplies no heat.

Use [ingredient traits](ingredients.md) to set material-specific behavior. Buffer capacities and subset masses add. pH is buffer weighted. Particle size, specific volume, surface drying and extension memory are mass weighted. Damage is weighted by non-water mass. Protein reference temperature and fat melt point are weighted by susceptible protein and total lipid respectively. [Structural states](structure.md) are weighted by substrate. Consequently adding water dilutes concentration without undoing protein coagulation. Raw additions reset the instantaneous surface temperature to the combined bulk estimate.

Fat has an equilibrium molten fraction `clip(0.5 + (T − fatMeltC)/12)`. Skimming removes dispersed-free lipid and leaves the rest to re-equilibrate immediately. Repeated skimming of partially molten fat can therefore recover additional fat even at unchanged temperature. This approximation ignores crystal fraction history and latent heat. Draining and skimming are ideal selective operations. A real strainer would entrain other material.

### Reading results

* `compositionKg` includes 15 disjoint pools. Ice, dissolved matter and traits such as potential gluten are never added to those masses a second time. Current moisture is total condensed water divided by remaining mass. Nominal bulk density is `massKg / volumeM3` for nonempty batches. Estimated specific heat is `heatCapacityJPerK / massKg` outside a phase transition.
* `dissolvedCo2Kg()` and `bubbleCo2Kg()` are estimated subsets of `kg(Component.CO2)`. Only bubbles increase estimated volume and aeration. For a fixed-temperature proof, save readings immediately after mixing and after resting. Use the increase in bubble mass divided by the sum of that increase and the increase in vented mass for the [apparent interval coefficient](retention.md). Skip intervals with no gas output. This differs from the fraction of all generated CO₂ still present.
* `ledger.inputKg` is cumulative input allocated to this lineage. Check `inputKg = massKg + evaporatedKg + ventedKg + drainedKg + skimmedKg`. Never subtract generated CO₂ again. Gas satisfies `generatedCo2Kg = compositionKg[CO2] + ventedKg`. After a split, sum the two ledgers if comparing with the original. After combining, count only the resulting lineage to avoid duplicating material.
* `ledger.heatJ` and `vaporEnthalpyJ` are contributions to the [thermal balance](thermal.md). They exclude energy of reactions and mechanical work. Mass accounting is broader than energy accounting.
* `traits` reports substrate and buffering budgets and the surface drying proxy. `activeYeastKg` is a catalytic equivalent. `ph`, `waterActivity`, `volumeM3` and `surfaceC` are approximations. All `texture` and `sensory` fields are dimensionless on [0,1]. The input material can determine attainable maxima. A fully processed mixture containing heat-stable protein need never reach a denatured fraction of 1.
* Emptying a system preserves time and the ledger. Physical traits and model memory reset. The last temperature is only an endpoint. Empty material has zero moisture by convention.

## Extending a process

Implement `ProcessModel`. Its ASCII key must match `[A-Za-z0-9_.-]{1,80}` and uniquely identify the algorithm version and settings. Register at most 64 models. For each internal step, after the built-ins, the engine calls `apply(sample, step, memory)` in registration order. Later models see the effects of earlier ones. `sample.seconds()` is the end of this step. `step` describes the environment, action, intensity and internal interval.

Return a `Change` with an immutable map of **signed kg changes** summing to zero, signed heat in J and the new memory value. Negative changes are limited to the available pool. Changes are allowed for WATER (liquid only), STARCH, GLUCOSE, SUCROSE, LACTOSE, OTHER, CARAMEL and MAILLARD. This deliberately keeps protein, lipid and gas sub-ledgers under the built-in models' control. New starch starts ungelatinized. It has no additional enzyme budget. A change of composition is isothermal before heat is added. The resulting enthalpy is resolved for freezing or boiling. Exceptions reject out-of-bounds input, excessive heat after complete evaporation and a net mass discrepancy above 10⁻¹³ times the sum of absolute changes.

The one memory scalar per model starts at zero, survives copy and restore, and blends by mass. Use intensive quantities with meaningful mixture averages. Heat per step and absolute memory values are each bounded by 10¹². A frozen API version does not make arbitrary extension code deterministic. Do not use untrusted plugins. To change built-in constitutive laws or add new exclusive mass pools, extend the core, update validation and version the checkpoint layout.

## Curved vessel experiment

`WokExperiment` is an experimental, single-writer fixture in Core 0.9. The public constructor selects curved versus flat geometry, ring versus centre heating, and initial steel temperature in °C. This example uses the first 90 s of the [film schedule](../../wok/Trial.java). Import `org.gastronomica.WokExperiment`.

```java
var wok = new WokExperiment(true, true, 22);
for (int i = 0; i < 86 * 60; i++) wok.advance(1650, "rest");
wok.addOil(12);
for (int i = 0; i < 4 * 60; i++) wok.advance(950, "rest");
wok.insert();
var loaded = wok.snapshot();
System.out.println(loaded.stats().get("steelC"));
```

One call advances by 1/60 s at the specified absorbed power in watts. A `"stir"` or `"toss"` command occupies 180 calls. Complete that cycle before switching commands. Add oil once, in grams. Insertion loads the standard assembly at rest. A snapshot exposes detached statistics, parcel fields and shell fields. See the [array layout](../../wok/film/Scene.md) for units and ordering. Discard the instance after a failed solver step.

This fixture exposes a controlled geometry and composition. The underlying shell and motion types are internal. For film records, the complete input schedule and byte-level replay, use the [study CLI](studies.md). Temperature trajectories and transformations depend on discretisation and contact assumptions.
