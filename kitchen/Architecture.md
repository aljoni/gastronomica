# The British Kitchen · architecture decision 01

**Decision.** Preserve the released single-appliance paths. Add a headless Core experiment beside them. Begin by separating a change in oven exposure from a change in the shape of a batter. Record both the perturbation and the response of an intentionally incomplete material model. Require separate evidence before showing a steam-supported structure.

## What the baseline can do

The reference is [8b004e8](https://github.com/aljoni/gastronomica/commit/8b004e84dd248f5d35b088e53f1609a9ec2cacff), Core and CLI 0.10.0 and Lab 0.8.0. Our isolated rebuild matched both JARs, 279 Core and 60 CLI tests and the reference preparation, bake and 19-file replay. Preserve the archived comparison and studies, including negative results. See [material audit](audit-material.md) and [client audit](audit-clients.md) for source locations.

| Domain | Reuse from the release | Extend | New work |
|---|---|---|---|
| Ingredient to batch | Composition, enthalpy, mixing, hydration, egg and starch state, proportional splits | Distinguish populations with different histories before homogenising. Record a debit wherever a copy becomes a physical transfer | Unique ownership and provenance across operations |
| Hot surface | Finite pan, contact patches, charged medium, drips, lipid release and heat after removal. Curved vessel and moving parcels in a different solver | Unify clocks and heat references. Allow removal and re-entry independent of each load | A surface inventory of deposited solids, detachment and selective uptake |
| Oven | [Oven](../engine/core/src/main/java/org/gastronomica/Oven.java) advances slabs against prescribed air, wall and tray temperatures. [LayeredOven](../engine/core/src/main/java/org/gastronomica/layered/LayeredOven.java) conserves heat through a finite base | Reuse signed vapour flux, half-cell resistances, convection, radiation and contact. Make the returned heat and mass change the environment | External energy, thermostat, doors, hot rack and air inventory, interacting loads, disturbance and recovery |
| Baking | Porous heat/moisture fields, wetting and drying, approved fixed-footprint transfers, local setting, dissolved and retained CO₂ | Revisit transfer rates, time-temperature history, lateral conduction, tin and oil contact | Trapped air and water vapour as inventories, mechanical pressure, permeability, failure and shape |
| Session | Object snapshots, per-study protocols, paired replays, Lab probes and scientific overlays | Make checkpoints cover all owners. Preserve each legacy reader | Shared event order, environment, tests for missing time, localised receipts and full restart |

The prior [bread comparison](../engine/docs/toast-comparison.md) missed all nine 90 mm proxy targets in the test window. It does not establish why. Different geometry, steam, side heat and material laws are confounded. The Lasagne [architecture review](../lasagne/Architecture.md) also shows that projection resets some diagnostics. Treat a sample's biological or process age, its time in a location, the age of a numerical ledger and the kitchen clock as different quantities.

## Proposed world model and acceptance criteria

1. **Time.** A Core session owns an integer tick, environment, stable IDs, location map, device and food state, a versioned protocol and cursor. Sort same-time operations by explicit sequence. Observe before and after transfers. Split at events, then use deterministic internal substeps. Keep graphics, speed controls, wall time and file IO out of the update. Each owned object advances exactly once per interval, including the cooling pan and any removed specimen. A thermostatic discontinuity needs a specified sampling policy.
2. **Ownership.** Moving a whole item changes its location. Portioning debits the parent, returns one child and records masses by constituent, material subpopulations, enthalpy, gas and retained process variables. Mixing consumes both sources atomically or leaves both intact. A copy is a branch for a control experiment. It never mints a second serving in the same world. Reject duplicate IDs, stale references and partial commits. A persistent appliance retains its own surface reservoirs even when empty.
3. **Coupling.** Read one start state, solve local balances, reconcile equal and opposite interface fluxes, check admissibility, then commit together. Keep water, lipid, dry solids and gas separately. Store signed electrical heat, room exchange, external imports, exhaust and chemical conversions. Count internal transfers once per side. Conversion due to the legacy composition heat-capacity convention is a named term. Do not silently count it as appliance heat. Audit each owner as well as the global balance. An omitted cooling interval can leave a perfect balance.
4. **Restart.** Store the version, configuration, solver selection, units, clock, ordered pending events, IDs, contents, clocks, inventories, accumulated fluxes, histories, controller state and any stochastic streams. Separate a checkpoint from an independent replay of all actions. Verify direct continuation against restoration before, on and after discontinuities. Check byte identity on one environment and document platform-specific arithmetic before claiming wider portability.
5. **Boundary of the library.** Core owns integration, material evolution and receipt validation. CLI owns named experimental protocols, ingredient choices and output. Lab submits actions and inspects immutable samples. Cinema consumes qualified recordings with units, clock mapping and provenance. No client supplies a target height, a scripted collapse or an inferred state change from an image. A future inspector should link a single time cursor to energy, water and individual fields across every location.

These are targets for the programme. First exercise a finite oven, complete states for a restricted set of owned tins and slabs, and an independent sequential pan control. Keep simultaneous pan plus oven, inter-appliance transfers, durable kitchen-wide provenance, persistent utensils, spill and cleaning models as explicit subsequent gates. Do not pretend a combined kitchen exists by concatenating independent movies.

## Order of investigation

| Stage | Discriminating experiment | Evidence required to advance |
|---|---|---|
| 0 · regression | Separate pristine build, archived references and retained failures | Frozen commit, tests, hashes and repeatable playback |
| 1 · disturbance | Warm-up, empty opening, repeat with a passive load, then the same unfermented batter with and without an extra opening | Verify power and sensible/latent balances, analytical limits, refinement, separate air, wall, tin and food histories. Report thermostat phase effects |
| 2 · pudding | Characterise entrained air and expansion, venting and setting before coupling a moving surface | No response invented for a door. Measure pressure/height, mass, oil retention, thickness and time of structural change. Test a held-out timing and fill level |
| 3 · continuity | Integrate pan and oven on the same clock. Transfer hot items between two registered devices. Run the same sequence with fresh and used cookware | No double ownership, gaps, timing or budget errors after interruption, reheating, transfer or restart. Compare residue retention separately from temperature |
| 4 · surface | Bangers, mash and onion gravy, with controls for added water, agitation, prior solids and evaporative loss | Separate residual lipid, removable soluble dry matter and adhered solids. Require weighed solids and oil recovery before inferring kinetics. No sensory score |
| 5 · qualification | Re-run controls, altered loads and withheld appliance tests. Repeat previous film experiments, CI, extraction and interactive checks | Versioned evidence, uncertainty and supported-platform matrix. Only then consider an anthology, first as diagnostic shots |

**Menu selection.** Rice pudding offers an early independent check on slow water uptake, stirring and milk concentration after measuring grain-scale kinetics. Cottage pie tests whether two previously cooked streams, topping and finite dish can share a cool-down and reheat history. Apple crumble separates fruit water release from topping transport and requires measured interfacial wetting. Scones would test chemical gas generation, fat distribution and network strength beyond steam. Fish and chips require a finite bath, crust, vapour escape and measured oil uptake during cooling. Defer that experiment until oil accounting works across transfers. A serving or a control can leave the kitchen only through an explicit export. Separate counterfactual branches are never joined as if both were cooked in one history.

Neither conservation nor reproducibility validates a real appliance or a food. No assessment of food safety, suitability for consumption or flavour.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.

## Update · liquid transfer and hydration

This section records the original Phase I boundaries. The [Phase II research branch](ii/README.md) adds coordinated experiments and whole-kitchen continuation.

* **Second load.** Preserve [the thermal-only pan](Carry.md) and [fork from the actual separation state](Pickup.md). The original absence of fat transfer is a missing mechanism. A conservation test for an old path with a closed outlet says nothing about whether the outlet exists in a kitchen. Keep that regression. In [the fried egg experiment](Oil.md), distinguish oil on cookware, an external layer, oil inside a specimen and native food fat. Measure adhered solids separately. Before developing onion gravy, weigh deposit formation, release under shear, true dissolution and evaporation independently. [Tomato-paste removal work on steel](https://doi.org/10.1205/096030802321154790) cannot set a meat deposit's detachment law.
* **Baked beans from dry haricots.** Begin with [a finite liquid and an independently prepared tomato mixture](Haricot.md). Compare intact and dehulled uptake by temperature and size, dimensional change, leaching, thermal profiles and softening before modelling a finished dish. Separate solvent movement, solute exchange, starch transformations and cell separation. Compare addition order at matched heat and dose. Repeat through resting. The first reduced-order experiment includes covered heating and transfer into sauce. The dry-oven finish, surface drying, sauce rheology during immersion, pH chemistry and validated structural changes remain open. Gate an oven extension on a measured liquid free surface, vessel geometry, wet-to-dry boundary switch and evidence for a changing storage volume.
* **Integrate only tested boundaries.** The oven checkpoint supports its own holders. The pan takes over one lipid inventory. The immersion client consumes an independently prepared lot and books its current inventory once. A later world transaction must include any residue still on the transfer tool. Currently the three studies are separate clocks. The original software and the derived models must remain independently executable. Required verification includes failure before commit, continuation through the same-time event, no mass on two owners, invariant total quantities across ledger boundaries and convergence of local fields.

The main uncertainties are gas creation versus escape, local competition for liquid contact, evolving connectivity, distinct coat and internal transport and whether a measured relation transfers to a new lot. Address one at a time with paired controls before chaining full dishes. Measurements must cover rates, compartment inventories and geometry. Two correct endpoint weights can conceal incompatible temperature histories and internal states.

## Independent materials in Core

**A recipe chooses actions. The receiving model determines which states it can represent.** A cooking step can start with material prepared elsewhere. [MaterialLot](../engine/core/src/main/java/org/gastronomica/MaterialLot.java) wraps the existing bulk Mixture state, including its clock, ledger, structure and model memory. There is no catalogue-name dispatch. The owner has one writer. Use distinct objects while populations need distinct environments or structural histories.

For example, given a nonempty Mixture called `source`, the caller can separate a portion, stir it under a warm boundary, evolve the remainder independently and explicitly request ideal blending.

~~~java
var rest = source.remove();
var fraction = rest.split(0.25);
fraction.advance(180, new Environment(96, 2, .00001, .4), Action.STIR, .4);
rest.advance(180, Environment.insulated(), Action.REST, 0);
var joint = rest.combine(fraction);
var ancestry = joint.history();
Mixture resumed = joint.resume();
~~~

* **Withdrawal.** The source becomes empty with its original clock and settings, and a fresh zero ledger. A portion receives a proportionate share of each extensive quantity, including past losses. History nodes are immutable evidence. Summing ancestors into the current inventory would double count material. Mixture.copy() and the older combinedWith() remain available for counterfactual calculations. They do not debit donors.
* **Time.** Each call to advance records its boundary, duration, action, intensity and final observation on the lot. An idle handle has no implicit ageing. The bulk blend uses the later clock and retains both input readings. A shared-world client must explicitly advance all owners to its event time. The earlier clock is never a licence to skip cooling.
* **Mixing.** An accepted blend consumes both handles. It uses the existing bulk enthalpy equilibrium and constituent-weighted structure laws. Its parent results remain inspectable, including their different thermal and reaction histories. Homogenisation loses spatial identity. Use separate owners for a lump suspended in liquid, a layer, or another unresolved interface. Refuse a duplicate, stale or incompatible lot. A rejected action leaves the starting owners usable.
* **Continuation.** resume() returns the actual Mixture once. A direct round trip preserves checkpoint bytes and subsequent evolution. Retain the receipt separately. The legacy checkpoint format stores physical state and ledger, without the ancestry graph. Removing a resumed mixture starts a new graph. Use advance on the lot to preserve a continuous history. A durable multi-owner checkpoint, selective withdrawal from a bath and arbitrary cross-appliance movement remain future work.

### Tests at a receiving boundary

[Immersion.receive](../engine/core/src/main/java/org/gastronomica/Immersion.java) preflights the projection and combined inventory, then consumes the lot once and records its ancestry and the bath clock. The new system books just the arriving mass and sensible energy. Previous stove heat and evaporative losses stay in the preparation ledger. The separate add(Liquid) API takes a value from outside the experiment. It has no donor to debit. Never use it to copy an existing owner into the same experiment.

| Incoming state | Current receiving rule |
|---|---|
| Water with optional dissolved NaCl | BRINE. No other material. Exchanges heat immediately by finite capacities. Water and salt then move independently. |
| Water-majority mixture with unmodelled solids | SUSPENSION requires explicit selection. The acid-equivalent marker reclassifies existing mass. Nonmigrating matter contributes heat capacity and mass. The receipt preserves incoming structure. Structure, fat partition and melt state do not continue evolving in this bath. |
| Ice, subzero material, unmelted fat, oil-rich material including melted butter | Reject. A future receiver needs fusion and ice inventories or a separate mobile lipid phase and wetting law. The existing bulk phase solver alone cannot resolve those interfaces. |
| Active yeast, retained gas, ethanol or extension memory | Reject. The bath lacks their process and transfer laws. |

A water-majority test is a scope restriction. It cannot establish miscibility. The bath and its aqueous cells also reject salt above 0.35 kg NaCl per kg water. This is a rounded domain guard below the [35.7 g per 100 g pure water at 0 °C reference](https://www.lewisu.edu/academics/biology/pdf/Salt-Table.pdf#page=1). It does not predict solubility in tomato, ion activities, binding or crystallisation. A step concentrating beyond the bound fails before changing time or inventories. Salt does not vanish on failure.

[Tests](../engine/core/src/test/java/org/gastronomica/MaterialLotTest.java) include a heated and insulated split, recombination of denatured protein by mass, nonzero previous losses, a second entry to an active bath, duplicate consumption, rejection and retry, and a capacity-limit rounding regression. [The haricot comparison](Haricot.md) uses these contracts with two admission times. Later extensions must specify the owner, species, energy reference, retained state and unsupported phenomena before implementing a new interface. The open question is which interactions are supported by measurements, independently of the names used in a future editor.
