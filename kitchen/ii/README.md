# The British Kitchen II · One clock for a working kitchen

This is a research branch descended from `e38eed14`. Core owns time, constraints, physical state and transfers. The [protocol](Integrated.java) selects ingredients, boundaries, event times and observations. A reader can replace that protocol without editing Core. The [Phase I notebook](../README.md) and [original architecture review](../Architecture.md) remain historical records.

**Scope.** The demonstration is a collection of simultaneous controlled experiments. It has no recipe success condition. Independent appliances share a clock and can exchange supported material at prescribed instants. They use prescribed room conditions. Room humidity, heat from a neighbouring burner and competition for mains power do not couple them. The oven and the plate resolve finite hardware heat capacities. A bulk heating zone and the reservoir driving an immersion bath are ideal thermal boundaries.

## Reproduce

Use JDK 21 with javac, Python 3.9 or later and a new output directory. Run from the source root. The numerical driver has no network, desktop, Gradle or third-party Python dependency.

```sh
python3 -B kitchen/ii/run.py ../kitchen-run
(cd ../kitchen-run && shasum -a 256 -c SHA256SUMS)
```

[The runner](run.py) first regenerates the complete Phase I sweep in temporary storage. It checks the names and digests of all 338 outputs against the [accepted inventory](reference.sha256) before running the coupled or component comparisons. To retain the reference files or rerun a particular audit, use this alternative with unused destinations.

```sh
python3 -B kitchen/run.py ../phase-one --sweep
python3 -B kitchen/ii/run.py ../second-run --prior ../phase-one
python3 -B kitchen/ii/check_world.py ../second-run/world ../phase-one
```

Open Kitchen.html offline. Choose the door intervention, delayed transfer or time refinement. The inspector reads one-second samples. It uses the shared history before the fork and leaves inactive channels blank. Click the plot or use the arrow keys on the slider. Links lead to three standalone component inspectors. The speed control changes only the rate at which recorded samples appear. The [auditor](check_world.py) uses the CSVs, Phase I traces, checkpoint header and final bytes independently of the plotting code.

### Continue an active experiment

The [CLI](../../engine/cli/src/main/java/org/gastronomica/cli/KitchenFiles.java) takes an absolute destination tick and creates a new file. Run from the source root after generating kitchen-run. The Gradle wrapper and test dependencies must already be cached for offline builds.

```sh
(cd engine && ./gradlew --offline clean build :cli:installDist :core:moistureVerification)
cli=engine/cli/build/install/gastronomica/bin/gastronomica
r=../kitchen-run/world/reference
sh "$cli" --kitchen inspect "$r/at-400.gki"
sh "$cli" --kitchen continue "$r/at-400.gki" 12300 ../continued.gki
cmp ../continued.gki "$r/closed.gki"
```

At the reference rate the selected snapshot is tick 11200. The first 10800 seconds are a soak. A complete run from start.gki to tick 12300 provides a second check. On Windows the installed launcher is bin/gastronomica.bat. Only the host JDK and local offline clients were exercised for this research milestone. Neither this branch nor its GKI1 files are a supported public release.

## Architecture and accounting

[Kitchen](../../engine/core/src/main/java/org/gastronomica/Kitchen.java) is a single-writer Java library. No native UI, rendering, launch scripts, wall clock, ingredient identifiers or executable callbacks are needed to operate it. A client may construct several ovens, baths, plates and bulk environments. A live name remains reserved after consumption. Records returned by history are provenance, never additional inventory.

| Client operation | What changes | Boundary of support |
|---|---|---|
| Zone, Import, Move, Export | Admit a prepared batch with current enthalpy, change its boundary while retaining state, or remove it from the ledger | Import is an external addition. An imported packet may have prehistory. Re-importing the bytes explicitly books another external input. |
| Divide, Blend | Partition one homogeneous batch and its earlier state, or consume two live donors and resume a combined state | A blend homogenises. Original donor records remain inspectable. Segregated pockets cannot be recovered from its uniform state. |
| Bath, Drive, Pour | Evolve finite liquid and shells, change their reservoir, consume an eligible brine or water-dominant suspension once | Water, mobile tracers, fixed mass and capacity cross the interface. Fixed matter stops reacting there. A marker is debited from OTHER. No validated acidity law or new acid mass. |
| Contact | Transfer two owners into one finite thermal exchange calculation | Pure water and ice inside the [contact domain](phase/README.md). A pair has its own state and no outlet to the bath. |
| Oven, Target, Door, Place, Shift | Continue an existing finite appliance, regulate it, expose a tin to the room, or transfer its contents between compatible holders | Only compatible registered holders inside one oven. No unmodelled regridding or arbitrary surface exchange. |
| Plate, Mount, Turn, Unload, Coating, Lift | Persist hot metal and drippings. A detached first load continues to cool while fresh columns contact the plate. | Initial loads must be unbound and fresh where the adapter requires it. The oil assay has a dedicated contact and rest lifecycle. Further mounting or retargeting in that regime is rejected. |

For example, two callers can inspect different counterfactuals without duplicating stock inside either calculation.

```java
Kitchen control = Kitchen.restore(bytes);
Kitchen alternate = control.branch();
long next = control.tick() + 10L * control.hz();
alternate.schedule(next, new Kitchen.Door("oven", true));
control.advanceTo(next);
alternate.advanceTo(next);
```

Here the source is at-400.gki. The [actual door protocol](Integrated.java) waits 80 s before opening. For physical division use Divide inside a single kitchen. The [Core tests](../../engine/core/src/test/java/org/gastronomica/KitchenTest.java) also exercise changing a zone, transfer between holders, prior losses, source depletion, independent rest, phase exclusions and rejection after prior successful operations.

### Ordering and integration

* The experiment chooses 1–128 integer communication ticks per second at construction. The advance to tick n includes scheduled commands at n. Every interval uses its left boundary conditions. All commands there execute in submission order. Same-time branch additions therefore follow saved pending events. Cancellation leaves the sequence counter monotonic.
* Each subsystem advances on an integer subdivision of that clock, in stable name order. Bulk transport further subdivides at its declared maximum step. The bath uses its own transport solve, and thermal contact uses a closed energy relation with a monotone root during melting. There is no lagged heat flux shared between independently advanced solvers. A material interface that needs sustained coupling belongs inside a joint solver. At present inter-appliance transfers are instantaneous.
* An advance or command batch works on an isolated copy. A rejected operation restores the entire caller-visible pre-call state, including earlier commands in that call. An invalid future task stays pending after a rejected advance and can be cancelled explicitly. Time has a hard limit of one billion ticks. The event and history limit is 8192 entries. Copying large subsystems and retaining receipts costs memory. Compact long-term event storage remains future work.
* A cadence failure was reproduced at 49 plate steps/s. Computing ceil(1 / (1/49)) in binary floating point gave 50. The adapter now passes exactly 49 equal intervals and checks attached and detached histories against a 49 Hz outer driver. The 8 and 16 Hz study traces were unchanged.
* [GKI1](../../engine/core/src/main/java/org/gastronomica/KitchenWire.java) records the clock, counter, allocated IDs, agendas, receipts, ledgers, zones, batches, [immersion](../../engine/core/src/main/java/org/gastronomica/Immersion.java) meshes, cavity and tin snapshots, [plate state](../../engine/core/src/main/java/org/gastronomica/KitchenPlate.java), strip state, live [oil state](../../engine/core/src/main/java/org/gastronomica/OilPan.java) and phase-pair inputs and age. It restores active states directly. The file uses a bounded 64 MiB, code-defined record tree with CRC32, consistency checks and canonical re-encoding. Treat files as trusted local research data. CRC32 detects accidental corruption and supplies no authentication. Retain matching source. Schema migration and loaders for untrusted input are outside this version.

The design takes its distinction between time coordination, system state and activation order from [FMI 3.0.2](https://fmi-standard.org/docs/3.0.2/). Independent interface and energy checks are motivated by [Sadjina and colleagues](https://arxiv.org/abs/1602.06434). This is a native in-process implementation. It implements neither FMI interchange nor adaptive ECCO.

### Balance conventions

At each tick and after each command, Core requires absolute errors below 10⁻⁹ kg and 10⁻⁴ J. Local solvers additionally maintain their own guards. Positive heat and work enter the system. Use the following expressions on each row, with joules relative to the underlying component references.

```text
mass error   = in_kg − out_kg − stored_kg
energy error = in_J + power_J + boundary_J + conversion_J − out_J − stored_J
```

* The stock comprises tracked material and vapour, plus thermal storage of metal, tins, walls, rack and cavity air. Stationary hardware and fixed dry carrier air have no transported mass entry. Open-boundary terms include vapour, drain losses, vent and gas enthalpy, room losses and reservoir fluxes. power_J is cumulative electrical input. Net boundary heat includes the ideal reservoirs. It cannot be used as a household electricity rating.
* Imported preheated systems contribute current storage once. Incremental meters exclude energy and losses incurred before admission. On handoff to the second pan load the reference metal and receiver are subtracted once when summing the overlapping ledgers. The strip keeps its own storage and later cooling losses. Oil-system storage includes its vessel and liquid. Do not add the receiver again.
* Bulk enthalpy is heat capacity times °C less fusion heat of ice relative to 0 °C liquid. The inherited conversion convention separately books changes in sensible capacity associated with hydrolysis and sugar conversion at the endpoint temperature. This bookkeeping term is no calorimetric measurement of chemical heat. Mechanical mixing work, moving room air and pressure work in the integrated oven are outside this budget. Gas chamber work has a separate budget.
* Bulk transfers reject unsupported volatile, gas, fermentation and extension histories. Unsupported changes of liquid fat, mixed-solute freezing, flash outlets and direct ice or butter immersion have explicit guards. A water-dominant suspension is inadequate for studying emulsion structure, separation, new surface films or pH buffering. A fully evaporated batch keeps its depletion history and stops evolving. It cannot supply a nonempty blend.

## What happened on the shared clock

See [Integrated.java](Integrated.java) for all inputs. A three-hour soak of 100 equivalent particles totalling 21.5 g in 100 g water at 24 °C uses 24 radial cells, four in the coat. The chosen transport hypothesis deliberately retains the poor cross-lot result. Time below is relative to simultaneous admission of the preheated, loaded oven, a 700 J/K, 900 W plate at 22 °C and a separate pot boundary. The oven prehistory belongs to its source checkpoint. The bath couples to a 95 °C reservoir at 1.5 W/K during heating. Every one-second sample is taken after the events at that instant.

| Time, s | Observation |
|---|---|
| 0–600 | Stir 60 g tomato and 0.5 g salt at a prescribed 95 °C boundary. At 600 s the donor has 58.00837 g at 87.7161 °C and contributes 20313.02 J. The simultaneous finite bath receives that surviving inventory, including a 0.36 g passive marker within the solids. |
| 180–660 | An 8 °C, 4 mm strip, seed 19383, contacts the 170 °C target plate and turns at 300, 420 and 540 s. At unloading it moves to a rack and the plate target changes to 184 °C. |
| 250–507 | The insulated contact pair starts with 200 g of water at 70 °C and 40 g of ice at −12 °C at 1 W/K. The first sample with zero ice is 507 s. |
| 300–480 | Split 48 g egg white at 12 °C. The 12 g portion is stirred and heated while the 36 g portion stays insulated. The donors reach 91.67891 °C and 12 °C. At the instant of blending the mass is 47.51332 g, the temperature 31.26445 °C and the bulk denatured fraction 0.25. |
| 400 | Save active processes, pending turns, transfers and all other commands. A different JVM restores this file and continues in large blocks. Complete states match at 780, 980 and 1500 s, including a later restart with active pan contact. Three rejected transactions first change the door, admit an unsupported donor and attempt to pour it. Each returns exactly to its starting bytes. |
| 480–500 | In the first fork only, open the door. The greatest air difference is −95.095 K at 492 s. The largest centre difference is −0.5934 K at 542 s. By the final reading it is +0.0446 K. The comparison tests the archived fixed-geometry thermal model. |
| 600–900 | In the second fork, rest the sauce on a 22 °C boundary and transfer at 900 s. The donor reaches 57.60191 g and 72.4164 °C. Relative to the reference, the seed centre is 4.505 K cooler at 979 s. Entry time, thermal history and evaporative concentration all differ. |
| 720–920 | A fresh 48.568 g, three-region specimen contacts the original plate with 2.073993 g lipid in its receiver. At lift, the plate, film and pore compartments hold 1.225593, 0.057873 and 0.790527 g. At 980 s those values are 1.225593, 0.120792 and 0.727608 g. These depend on [connected pathways](../Oil.md). The later cooling tail uses the same liquid properties and lacks solidification. |
| 1200–1500 | Remove the tin, switch off the oven target and drive the bath at 22 °C with 0.2 W/K coupling. The reference seed centre cools from 92.307 to 87.174 °C. The delayed case ends at 84.625 °C, with 26.5652 g of seeds against 26.6242 g. |

In world, each arm has a trace, an event ledger and bulk owner receipts. Empty fields signal absent owners. centre_X uses kg water per kg initial dry matter. The event CSV reports external admissions and removals. Transfers within the kitchen can legitimately show zero there. Consult the owner CSV and recipient inventories to follow them. The fine run starts from independent initial conditions with the same physical inputs. It doubles kitchen and bath rates to 2 Hz and plate rate to 16 Hz. Both ovens use 4 Hz. Peak absolute differences include 0.02923 K for the seed centre, 0.01251 K for the plate and 0.461 mg for internal lipid. These are a combined sensitivity screen. No convergence order follows from two rates.

## Physical questions and next tests

1. [Batter volume and pressure](batter/README.md) separates a density inconsistency from real entrainment. Nine pairs test moving-column response to archived oven forcing. Eighteen independent chambers test finite vapour, elastic resistance, work and venting. A measured gas fraction, extensional response through setting, permeability and fracture behaviour are still needed before connecting the calculations. No pudding rise or collapse is claimed.
2. [Ice, liquid and fat](phase/README.md) distinguishes finite thermal contact from instantaneous equilibrium. The two area assumptions produce a marked discrepancy. Butter is a separate heat-only comparison across an impermeable partition. Next measure area loss and local temperatures, then add phase-specific partition, dispersion and interfacial transport only with compatible inventories.
3. [Uptake, swelling and texture](seed/README.md) retains the failed independent comparison. Separate size and activation sweeps, transport similarity controls and external texture comparisons constrain interpretation. Collect dimensions, blotted mass, solids lost, temperature and mechanical force on the same lot. Separate starch transformation and wall behaviour would need independent observations before any acidity-dependent texture claim.
4. Extend the versioned ownership protocols one interface at a time. Priorities are reversible movement of compatible prepared surface specimens, re-entry from the oil assay, and measured coupling to a shared environment. A future authoring client should submit these same Core commands. The current inspectors are read-only.
5. **Gastronomica — The Art of Refried Beans** remains downstream research only. Its questions concern mechanical fragmentation of cooked legumes, starch release, fat incorporation and cohesive pastes. None of those additions is implemented here.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Original project code retains the [Apache 2.0 licence](../../LICENSE). Experimental research software. No food safety, consumption, nutrition, flavour or sensory assessment.
