# Materials, cuts and uncertainty

[MoistureMaterial](moisture.md) adds a separate external properties file for sorption, gas connectivity and optional water-holding capacity. Selecting a species does not select a pressure law.

A shape describes where mass is. An ingredient supplies that mass and its traits. Boundary conditions describe heating. No species, cut or preparation name enters a flux or kinetic equation. An external file can represent a cut, blend, orientation-specific measurement or tissue layer under an arbitrary id. This round adds a way to carry incomplete inputs transparently. The demonstration distinguishes composition-dependent heat transport only. It does not validate species-specific cooking predictions.

## From a partial record to a complete ingredient

[MaterialProfiles](../core/src/main/java/org/gastronomica/MaterialProfiles.java) accepts UTF-8 TSV. The required first four columns are `id`, `template`, `source` and `uncertainty` in this order. Follow with any subset of the [standard catalogue](ingredients.md) numeric columns, in any order. Header and row widths must match. Comments occupy a whole line starting with `#`. Supply all four metadata values and no inline comments.

* Choose the template from a **separate, complete** catalogue supplied by the caller. There is no automatic matching, implicit species selection, chained inheritance or uncertainty distribution.
* A blank or omitted numeric field inherits the template value. A written zero deliberately overrides it. The one exception is `OTHER`. If omitted it is the remainder to one after all other pools, including inherited pools. A supplied `OTHER` must already balance. Oversubscribed inputs are rejected at normal catalogue tolerance. The importer never scales the measured data to hide a mismatch.
* Provide a traceable source and a description of uncertainty. `evidence().get(id)` lists inherited fields and whether the residual was calculated. Preserve this metadata in the host. Checkpoints and exported standard TSV contain the resolved simulation inputs only.
* Treat a missing property as unknown. Use a declared reference case, measure it separately or vary it in a sensitivity analysis. If a parameter has no defensible substitute, disable that process. An assumed zero is a strong modelling decision.

```java
var directory = java.nio.file.Path.of("examples/materials");
var reference = Ingredients.load(directory.resolve("reference.tsv"));
var records = MaterialProfiles.load(directory.resolve("animal.tsv"), reference);
var cod = records.ingredients().get("atlantic_cod");
var assumptions = records.evidence().get(cod.id()).inherited();
```

[Reference traits](../examples/materials/reference.tsv) and [six profiles](../examples/materials/animal.tsv) demonstrate the distinction. They are optional additions to the core catalogue. The [USDA input audit](animal-inputs.md) includes the six raw records, their closure discrepancies, preparation basis, IDs and sample variability. The four analytical pools were normalised together during data preparation and that adjustment is recorded on every row. No salt was added on top of ash. All numerical digits beyond the source precision are for mass closure.

## Run the external example

```sh
./gradlew :core:build :cli:installDist
jar=core/build/libs/gastronomica-0.10.0.jar
java -cp "$jar" examples/Tissues.java
java -cp "$jar" examples/Tissues.java chicken_breast chicken_thigh
mkdir -p build
java -cp "$jar" examples/Tissues.java --tsv > build/materials.tsv
cli/build/install/gastronomica/bin/gastronomica --ingredients build/materials.tsv --json examples/materials/fillet.gastro
```

[Tissues.java](../examples/Tissues.java) compares 18 mm samples initially at 12 °C between 80 °C impermeable plates with effective h = 250 W/(m² K), over 300 s. Two ids create a hypothetical laminate, each occupying half the cells. This is an interface check, without a claim about natural anatomy. All six use the same assumed 1050 kg/m³ density. The placeholder particle size, sensory, acidity, melting and protein parameters are uncalibrated. Diffusion and transformations are disabled and there is no mass loss. Ignore sensory and fat-state estimates for these profiles.

In [the resulting numerical comparison](data/tissues.tsv), initial k ranges from 0.462 for farmed salmon to 0.530 W/(m K) for cod. Centre temperatures differ by less than 0.2 °C across all six because capacity and conductivity vary together. The two poultry cuts have different composition, though central temperatures under this particular forcing are close. These are simulated outputs with fixed assumptions. The USDA records provide no observed cooking outcomes.

## What can differ now and what needs new state

| Material variation | Present representation | Missing mechanisms or inputs |
|---|---|---|
| Cut and fat content | Spatially varying masses and composition, local k, heat capacity and fat liquid fraction | Measured tissue heat capacities, mobile lipid, rendering, binding |
| Coating, skin, lean and fat layers | Distinct cells at a known thickness, different thermal resistances | Interfacial gaps, permeability and anisotropy. A fat layer currently cannot block water selectively. |
| Fish, poultry, game, shellfish, offal | Separate external profiles, geometry and independently selected process settings | Validated class-specific protein kinetics, muscle structure, pigment, tissue-specific chemistry |
| Bone, shell and complex cuts | A simple layered thermal analogue is possible | Mineralised conduction, marrow, true 2D/3D topology and contact resistance. Never model bone as salt. |
| Ground, minced or reconstituted products | Combine ingredients by mass, specify density and shape, initialise layers | Grinding damage, extracted salt-soluble protein, porosity evolution and fat or juice migration |

The [evidence review](animal-evidence.md) and [muscle research plan](meat-research.md) distinguish data suitable for parameter estimation from experiments that could test transfer. The next state extension should assign an explicit property set to each material region and preserve its provenance outside the mass pools. Protein fractions would be subsets of total protein. Mobile water and lipid would be subsets of water and fat. Preserve separate exit ledgers for liquid, vapour and lipid.

For a 1D anisotropic approximation, project a conductivity or mobility tensor on the mesh normal using the measured fibre angle. Different regions would carry different orientation and permeability. A shifting contact surface requires conservative changes to cell volumes and distances. Pigment concentrations and oxidation state would require their own colour evidence, independent of Maillard sugar conversion. In the present release, fixed k and D overrides are common to the entire grid. Material identity does not imply an unmeasured process coefficient.

This profile importer and these illustration data were added after the frozen transport comparison. They do not enter any validation prediction. No safety or nutrition inferences follow from them.
