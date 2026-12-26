# What selects the physics in Gastronomica?

**Architecture assessment · Core 0.5.0 and Lab 0.2.0**

Core can heat an egg without knowing what an egg is. In the Lab demonstration, the host constructs three spatial columns. The two albumen columns differ in thickness and area. The third has 2 mm of albumen supporting yolk. A cell crossing the initial interface receives both materials by occupied volume and density. Every column enters the same porous solver. The egg definition, the reduced model of a protein and the image of a yolk are three separate decisions.

The important remaining scientific limitation is how much material identity **disappears** during projection. Two ingredients with identical represented traits are indistinguishable to the solver, even when their actual proteins, membranes, pigments or pore structures differ. Renaming one should have no effect. Changing a measured property should have an effect where an applicable model exists.

## Trace from catalogue to observation

| Layer | What selects behaviour now | Scope and restrictions |
|---|---|---|
| Inputs | `Ingredients` maps keys to validated `Ingredient` data. `MaterialProfiles` resolves optional template inheritance. | A lookup chooses data. `Batch` stores component masses, traits and history without the ingredient name. Attribution must be kept separately. |
| Assembly | A caller builds `Mixture`, selects `Geometry`, `Transport`, `MoistureMaterial` per cell, deformation and boundary conditions. | `PorousFood.layers` can place unlike materials on a common grid. A blended cell loses subcell location. The moving model is restricted to slabs. |
| Material properties | `Transport` uses composition, temperature and available volume or an explicit conductivity. `MoistureLaw` uses site loading, solutes, temperature history, void space and the selected hydraulic parameters. | Site strengths, gas connectivity and water-holding curves are assumptions or measurements supplied by the caller. Intracellular space and gaps between fragments remain unresolved. |
| Reactions | `Structure`, `Chemistry` and `GasRetention` read local masses, temperature, pH, hydration, activity proxies, work and kinetic traits. | Shared built-ins have limited substrate resolution. `MaterialState` derives network properties and reports accumulated dry-protein exposure. These diagnostics confer no new mass or measured mechanical modulus. |
| Numerical methods | `SpatialSolver` and `PorousSolver` step cells using geometry, interface conductance, transport laws, sources and allocated boundary fluxes. `RimCoupling` joins a disk and an annulus. | No species, cut or recipe dispatch. Local reaction calls are compiled into the solvers. The rim exchanges sensible heat, with no radial water transfer. |
| Cooking medium | `CookingMedium.butter` is a named convenience constructor. It selects a catalogue entry, phase parameters, film depth and pan assumptions. `Charge.from` and `start` accept other formulations. | The subsequent balance has no butter identity check. It requires ≥20% lipid and resolves water, lipid, protein and lactose. Other solids, including glucose, are inert in that projection. It cannot faithfully represent a general stock or sauce. |
| Presentation | Lab chooses the layouts, allowable actions and optical mappings. Core supplies immutable observations. | Lab's three named demonstrations are genuine application restrictions. A new profile can run through Core without being displayable in Lab. |

## Why the steak browns

The stock `beef` row has no resolved reducing sugar. The 28 mm Lab control projects 296.2064 g of that row **plus 0.5936 g glucose**, a deliberately declared 0.2% reducing-sugar equivalent by mixture mass. This choice matches the CLI example. It is an illustrative substrate assumption, not a measurement of that steak.

In `Chemistry.surface` a protein pool proxies available amino groups. Glucose equivalents or lactose must be present to form new Maillard products. Temperature, activity, pH, time and protein concentration affect conversion. Consumed sugar mass moves to a product pool. Caramelisation can use sucrose or glucose through a separate route. The sensory browning index combines the two pools. Thermal damage and dry-protein dose can rise when no more reducing sugar is available. No carbon yield can be inferred. The spatial code uses the local cell temperature for this reaction. Its legacy activity estimate differs from the sorption activity reported by the porous solver. This is a scientific consistency issue worth testing explicitly.

## Necessary distinctions and transferred assumptions

* Heat-sensitive protein, gluten-forming protein and emulsifying material can overlap existing constituents. They are traits. Only the component ledger contributes mass. `Batch` blends denaturation references by susceptible protein and melt points by lipid. Blended kinetics can obscure two distinct transitions.
* `Structure` shifts an ovalbumin-derived rate using a reference temperature and transfers a wheat starch rate to a wider class. The same model represents albumen and yolk with different composition and effective parameters. The network estimator transfers critical concentrations from egg white and corn starch. Its onset was early in all eleven independently compared yolk conditions. The model needs more scientific specificity.
* `Batch` ties the initially accessible starch pool to gluten-forming mass. That flour-oriented assumption misses other sources of amylolytic activity. Represent accessible substrate and enzyme activity separately when data permit. Fermentation and gas solubility also carry calibration assumptions about yeast and dough liquor.
* `MoistureMaterial.muscle()` enables permeability with a transferred chicken-breast water-holding prior. The host chooses it for the demonstration lean tissues. Species names never switch on drainage. Peak temperature is a surrogate for evolving structure. Muscle contraction, collagen kinetics, fibre orientation and tissue-specific permeabilities need separate data.
* In food cells, the equilibrium mobile-phase estimate for fat is a shared melt curve. It does not account for lipid outflow or add lipid fusion enthalpy. The separate cooking medium accounts for fusion and release from its initial block. Distinguish both from rendered lipid physically leaving tissue.

## Supported extension today

Supply a strict composition TSV through `Ingredients.load` or a partial one through `MaterialProfiles.load`. The partial format records source, uncertainty, inherited properties and whether OTHER was calculated by difference. Archive that evidence alongside the resolved TSV, the moisture file, geometry, settings, code version and action history. Checkpoints contain the simulated state and cannot reconstruct provenance. A missing parameter is an unknown. A supplied zero can switch off physics.

```java
var resolved = MaterialProfiles.load(profilePath, Ingredients.builtIn());
var material = resolved.ingredients().get("trial_a");
var moisture = MoistureMaterial.read(moisturePath);
var grid = Geometry.slab(.012, .006, 32);
var mass = material.densityKgM3() * grid.volumeM3();
var load = new Mixture().add(material, mass, 8);
var trial = PorousFood.uniform(load, grid, Transport.defaults(), moisture);
trial.advance(30, Boundary.contact(180, 250), Boundary.air(22, 10, .9, .008, 1200));
var measured = trial.observe().cells().getFirst();
```

Here paths are supplied by the caller, the profile defines `trial_a` and the last air argument is water vapour partial pressure in Pa. A complete catalogue needs no template. The example chooses fixed geometry. The library accepts compatible assemblies without editing a solver. `ProcessModel` provides a keyed bulk extension with constrained mass-balanced deltas, heat and one scalar memory per key. Spatial projection excludes these extensions. Adding a new spatial reaction, chemical pool or mechanical law still requires code and checkpoint review.

## Regression evidence

Run `./gradlew :core:test --tests '*MaterialIdentityTest'`. These checks test software behaviour, independently of agreement with experimental measurements.

1. Substitute the keys `beef` and `unknown_layer` for white and yolk in a moving, drying two-layer trial. After 240 s the complete checkpoint is byte-identical and cell observations agree. The test requires contraction, aggregation and a positive Maillard pool.
2. Hold the `beef` key fixed and exchange 2 g/kg of OTHER for glucose. Only the glucose-bearing treatment forms Maillard products. The test closes glucose plus caramel plus Maillard mass. This substitution isolates the substrate and differs from the Lab mixture construction.
3. Rename a bulk white to `flour` at constant properties. Checkpoint bytes agree. Raising the denaturation reference 10 °C at constant name and composition reduces unfolding at 75 °C.
4. Recreate the butter preset under an unfamiliar key with explicit parameters. The heated medium checkpoint agrees byte for byte after water loss.

## Gradual migration

1. Introduce an optional versioned manifest around today's readers. Keep profile ID and revision, schema version, SI units, evidence per field, uncertainty, applicability ranges, explicit defaults, constituent fractions and references to separately versioned law IDs. Keep placement, contacts and action history in a separate assembly. Resolve against an allowlist of library implementations. Reject unknown required laws, unit mismatches and unbalanced pools. Keep older loaders.
2. Persist resolved values, model revisions and a content digest alongside recordings. Introduce a compatible checkpoint version before advancing new persistent quantities. Provide deterministic migrations, legacy replay and explicit unavailability when a missing history cannot be recovered.
3. Extract typed local property and reaction evaluators behind the existing conservative step. Report signed constituent changes, heat terms, admissible limits and private history. Preserve the stock pathway as a reproducible reference. Validate separate protein populations, lipid distributions and enzyme accessibility before adding more adjustable rates.
4. Give material regions stable IDs and track their interfaces independently of catalogue names. Use the whole, loose and compacted benchmark in `docs/fragments.md` before generalising the two-zone contact graph. Keep render styles and platform types outside Core.

Related source documents are `docs/ingredients.md`, `materials.md`, `structure.md`, `material-state.md`, `moisture.md`, `medium.md` and `state.md`. Lab's companion assessment is `docs/GeometryReview.md`. Experimental software provides no food safety determination.
