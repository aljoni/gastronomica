# Architecture and numerical choices

## Standing material principle

**Ingredients are descriptions of matter. Recipes are descriptions of interventions. Outcomes are calculated.**

Resolve a catalogue entry into versioned constituents, geometry, microstructure, phase and hydration states, processing history, physical properties and applicable constitutive laws. Keep identity, species, culinary use, attribution, lot and evidence available to people and experimental records. Changing those descriptive labels alone must leave physical predictions invariant. Geometry and history matter even at identical composition. For example, water accessibility in an intact potato and in a hydrated flour dispersion can differ at equal total water. No such behaviour can be inferred from the name.

Select a shared numerical mechanism by its physical inputs and domain. Preserve specialised laws where the evidence demands them. A recipe can schedule additions, transfers, loads and thermal boundaries. A recipe name or desired outcome must never select a response. A newly characterised formulation within an existing domain should require a definition and parameter provenance, with no solver change. Missing structure or a law outside its domain calls for an explicit limitation or a new versioned model. Preserve the resolved definition and its uncertainty for historical replay.

For review, trace every lookup from a name or case ID to its resolved parameters, distinguish passive origin tags from material properties and identify what a projection discards. When extending a mechanism, check relabelling independently of perturbing a physical input. Preserve old replay semantics. See [material definitions](materials.md), [general materials](general-materials.md) and the [Lipids IV boundary review](../../research/lipids-iv/Boundaries.md).

## Existing representations

The optional [strip assembly](strip.md) owns multiple porous slabs and an optional receiver. Composition and thermochemical state enter the constitutive law. Mechanical equilibrium modifies the next transport boundary. The engine supplies physical coordinates and no rendering dependencies. See also [conservation and plate coupling](pool.md).

Gastronomica projects input definitions into a fixed set of material amounts and process traits. No transformation code looks up “bread”, “stew” or any other recipe. Mixtures carry the state needed by future operations instead of retaining an event log. This makes splitting, pausing and concurrently evaluating many independent systems practical. Ingredient identity and separate piece locations are lost in this projection.

## Core 0.5 extensions

The [slab update](deformation.md) moves material faces at the end of accepted substeps. Cells and chemical histories retain identity. [MaterialState](material-state.md) derives local diagnostics from these cells and the integrated thermal exposure. [RimCoupling](rim.md) supplies equal and opposite explicit lateral powers to two implicit columns and books edge heat separately. Use [CookingMedium](medium.md) for a finite fat-rich charge. FilmContact and face traffic let hosts partition heat and transfer mobile liquid without inventing mass. Boundary settings and the grouping of simultaneous bodies belong to the host. None of these features requires a display or an event loop.

## Code boundaries

| Location | Responsibility |
|---|---|
| `core` | Java 21 library, Java standard library only at runtime. All API types live in `org.gastronomica`. |
| `Ingredient`, `Ingredients`, `Component` | Immutable external definitions, strict parsing, canonical mass partition and component thermal properties. |
| `Mixture`, `Environment`, `Action`, `Parameters` | Public operations and settings. `Mixture` owns a private mutable state and validates transactions. |
| `Batch` | Package-private fixed-size state, blending algebra, heat capacity, phase and diagnostic calculations. |
| `Thermal` | Open-system heat exchange and enthalpy-based phase transitions. |
| `Structure` | Water uptake, gluten, protein transitions, starch, dispersion and relative texture. |
| `Chemistry` | Hydrolysis, substrate depletion, gas formation, surface drying, sugar conversion and thermal damage. |
| `GasRetention` | CO₂ partition, bubble capacity, progressive escape, leakage and loss ledger. |
| `ProcessModel` | Optional user processes with conservative changes and versioned scalar memory. |
| `Observation`, `Checkpoint` | Detached immutable output and versioned binary persistence respectively. |
| `cli` | Scenario interpretation, text and JSON Lines output, independent throughput harness. The library has no dependency on this module. |

One package keeps the cooperating mutable internals package-private. Only the public facade and immutable values cross into host code. Commands and reporting live outside the numerical loop. The reusable, lazily loaded catalogue is immutable and has no per-run state.

## Porous branch

`PorousFood` copies a fresh projection into its own cells with one immutable `MoistureMaterial` per cell and a peak-temperature array. [The constitutive law](../core/src/main/java/org/gastronomica/MoistureLaw.java) computes the partition, potentials and derivatives. [The solver](../core/src/main/java/org/gastronomica/PorousSolver.java) advances water and energy together, then calls local transformations. It never steps either earlier heat solver. The three public owners have separate checkpoint readers and immutable observation records. No rendering, sampling schedule or history recording is required in Core. The host owns event timing and branching. [Observation semantics](moisture-api.md) and [model equations](moisture.md) define the boundary between simulation and application.

The original 0.4 integration uses fixed geometry. The 0.5 moving option retains the phase restrictions. Priorities include [conservative remeshing and contact](evolving-geometry.md), [ice and reduced pressure](pressure-roadmap.md) and [measurements addressing the new discrepancies](moisture-results.md).

## Original spatial branch

One `SpatialFood` owns a fixed array of cell `Batch` objects and a spatial balance. `Geometry` supplies volumes and face areas. `Boundary` represents the two end conditions, `Transport` supplies property closures and `SpatialSolver` advances them. `SpatialProfile` returns detached observations. `SpatialCheckpoint` wraps existing bulk frames. [Numerical method](transport.md) and [API contract](spatial-api.md) give the full details.

The bulk and spatial energy solvers are mutually exclusive. Spatial stepping first redistributes water, then solves conduction, enthalpy advection, evaporation and boiling together. It reuses structure, chemistry and gas retention on each cell, without proxy heating. Boundary conditions are external inputs. Temperature and water feed back into conductivity, heat capacity, reaction rates and surface losses. Spatial storage is O(n) and an advance takes O(n × steps × iterations) work. Scratch space is reused across substeps. There is no growing history.

`MaterialProfiles` is an optional importer with explicit evidence and fallback metadata. The numerical kernel sees resolved properties, never a cut or species id. A partially measured tissue can be represented by separate layers without a new solver. Incorporating fibre orientation, tissue deformation or fat rendering will require additional physical state and checkpoint versions. [Priorities](animal-evidence.md) include cut-specific tests and cross-species evidence.

## Bulk time integration

An advance of duration D uses `n = ceil(D / maxStepSeconds)` equal substeps of length `D/n`, with zero duration treated as a no-op. Each internal substep follows this order.

1. Sample current composition, solvent activity and phase state. Apply the [enthalpy and evaporation solver](thermal.md). Restore the dispersion capacity limit as water disappears.
2. Relax contact uniformity and particle size under work. Apply [hydration, gluten, starch, protein and dispersion](structure.md). Prior damage limits loading strength.
3. Use hydrated material and the new bulk temperature for [hydrolysis and fermentation](chemistry.md). Consume finite reactants. Record generated gas before venting.
4. Update the surface estimate from evaporation and mixing. Let Maillard conversion and caramelization compete for remaining sugar. Update heat damage.
5. Calculate [CO₂ partition and capture](retention.md) using updated strength and temperature. Relax excess volume and apply leakage. Record the net loss once.
6. Apply optional processes in registration order. Each sees the updated state. Validate the completed candidate at the API boundary.

Substeps use fixed-coefficient exponential relaxation, analytical phase crossings, an implicit scalar vapor flux solve and sequential coupling. These choices avoid overshooting finite pools. They do not remove splitting error. In particular, kinetics use endpoint temperature, and progressively changing material properties feed back at the next step. Very short, intense heat pulses, small masses and thresholds demand finer temporal resolution. If a process is sensitive to sub-second exposures, halve the maximum step, repeat and inspect the differences. The documented tolerances apply only to the [tested cases](verification.md).

`Parameters` values are immutable.

| Setting | Default | Range | Meaning |
|---|---:|---:|---|
| `maxStepSeconds` | 1 | 0.01–10 s | Internal interval ceiling. At most 10 million substeps per call and 10¹² s total. |
| `fermentationScale` | 1 | 0–10 | Multiplies accessible-starch release, sucrose inversion and fermentation. |
| `browningScale` | 1 | 0–10 | Multiplies Maillard, caramelization and damage rates. |
| `dryingScale` | 0.06 | 0.005–0.5 | Dimensionless wet mass loss scale for the surface drying estimate. |

`Environment` supplies the reservoir, conductance, vapor exchange and humidity for each interval. These are boundary conditions for the whole batch. Changing batch size while keeping them fixed changes the heating trajectory. The geometry, applied power and pan are not inferred. Detailed units and admissible ranges appear in [thermal.md](thermal.md).

## Computational cost

For a bulk mixture with 15 constituent pools and no plugins, storage per simulation is constant in simulated time and input count. Advancing is linear in substeps, with at most 16 iterations for each isolated evaporative solve. State arrays are copied once per public transaction, not per substep. The solver passes small thermal result records, avoids history allocation and creates full observations only on request or for extensions. The current heat capacity is recomputed from a short fixed array because composition can change on every step. Ingredient catalogue entries and component coefficients are shared read-only.

Each extension receives an observation including the memory of all extensions. This can add significant allocations and a quadratic term in extension count per substep. Prefer a single composite model for many closely related custom effects. Benchmark the host's actual sampling and persistence frequency. The CLI streams one inspection at a time.

## Development priorities

1. **Measure matched experiments.** Capture mass, core and surface temperature, gas release and volume at known geometries and conductances. Fit subsets and reserve independent holdout batches. Report parameter sensitivity and uncertainty. Time-resolved production and venting during proofing are still needed, especially for durum semolina.
2. **Extend transport.** Test connected pore volume, pressure-driven transport and measured sorption with evolving geometry and finite vessel heat capacity. Prioritise the [measured discrepancies](moisture-results.md).
3. **Improve material transitions.** Add finite gas transfer and cell rupture mechanics, persistent pores, sugar and ethanol volatility, measured sorption curves, composition-dependent starch types and protein families. Calibrate fat enthalpy and separation, overworking and non-Newtonian flow.
4. **Extend the state contract.** A future format could support arbitrary conservative species, multi-variable extension state and explicit provenance. Require versioned migrations and backward fixtures before changing the pool order.

Deferred domains include local tissue breakdown, collagen kinetics, sensory-panel calibrated flavour, organism growth, pH titration, oxidation and detailed reaction products. The engine does not predict safety, storage life or dietary suitability.

## Educational interfaces

[Junior](../../docs/ROADMAP.md) and other future workspaces should interpret the same versioned material models, numerical settings, ordered interventions and experimental histories as Studio. Guidance and presentation belong to each interface. Labels, rewards or a lesson's intended answer must never choose an outcome. Preserve unsupported history and explain compatibility limits when a view cannot operate on an experiment. Keep identifying learner data out of scientific state and support offline reconstruction. Assess safeguarding, accessibility and privacy before sharing projects across contexts. This direction needs no new runtime abstraction today.

## Optional speech

[Speech accessibility](../../docs/ROADMAP.md#offline-speech-accessibility--future-investigation) belongs in the presentation layer. A future speech provider could read the same accessible labels, quantities, units, evidence classes and limitations as the visual workspace. Voice selection, voice availability, utterance timing, interruption and model files must stay independent of solver state, clocks, replay, checkpoint compatibility and numerical hashes. Preserve keyboard navigation, native accessibility semantics and independent screen readers even without any synthesiser.

## Resolution is an experimental input

Persist reference mesh and coordinates, time integration method, actual step sizes or tolerances, solver and parameter versions, event alignment, recording cadence and checkpoint schema. A preset must resolve to inspectable physical and numerical settings. Changing computational resolution creates a new history with linked provenance. Rendering and presentation sampling do not alter the solve. Do not silently coarsen to meet wall-clock speed or available disk.

Size a run before allocation. Count constituent and provenance fields, solver workspace, peak refinement and coarsening overlap, checkpoints and retained frames. Check free storage and the ability to complete an atomic checkpoint periodically. On changing resources preserve the last complete state and stop explicitly. Use short local benchmarks for conditional cost forecasts. Partitioned, multicore or accelerator implementations may be evaluated later if reproducible reductions, interface flux conservation and reference comparisons can be maintained across execution orders.

Local adaptation requires an error indicator, conservative transfer of all extensive quantities and lineage, compatible mapping of intensive states and irreversible history, checks on new interface fluxes, and a replayable refinement log. A fixed fine band is a useful control before moving a mesh. Compare at equal numerical cost as well as equal spacing. Refine time and space independently. A converged global integral does not imply converged local attribution or correct physics.

## Thermal boundary history

For [future spatial heating](../../docs/ROADMAP.md#spatially-variable-heat-sources), retain the distinction between a source in apparatus coordinates and the material points it heats. Record experimental time, pose and footprint, units and energy convention. Resolve face areas and normals in current geometry. Preserve cumulative local history in material coordinates. Any later conservative remapping must distinguish quantities to sum, such as absorbed energy, from intensive states and irreversible history requiring specific transfer rules. Incident, reflected and absorbed flux, prescribed bath temperature and net heat delivered have different meanings. Make replay independent of display frames and do not count the same heat twice.

The Lipids VIII fixed conductance array is a restricted test fixture. Its contact pattern and compartment indices are not a general heat-source interface. Future compositional, structural and mechanical responses need independent evidence and versioned state. No new dependency or solver interface is required now.

## Mechanical evidence for acoustics

For [future acoustics](../../docs/ROADMAP.md#physically-based-acoustics-and-procedural-sound-synthesis), keep the possibility of reading time-resolved mechanical events, positions, contact forces or impulses, material properties, geometry and energy transfers with units, provenance, sampling intervals and uncertainty. A force averaged over a thermal step does not determine a contact waveform. Establish temporal and spatial bandwidth, damping, support and coupling conditions separately before claiming an acoustic prediction. Distinguish energy already charged to dissipation from energy explicitly transferred to a wave model.

When supported, derive listener-dependent presentation independently from experimental time and numerical state. Preserve replayability and identify any synthesis assumptions and illustrative sources. A faster audio clock cannot restore missing physical history. No event framework, extra sampling or library is added for this objective.
