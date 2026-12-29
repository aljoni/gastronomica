# Research roadmap

The simulator owns material state, conserved inventories and physical outcomes. A view can sample, annotate and replay those observations. A camera cut cannot change them.

## Layered materials · validation priorities

Measure the masses of individual layers at assembly, oven exit and after rest. Match formulation, thickness, initial temperatures and vessel geometry. Test whether local water uptake and surface temperatures converge as depth resolution changes. Establish dough recovery at rolling strains separately from [small-strain shear](../lasagne/Viscoelasticity.md). The [present column](../lasagne/Layers.md) cannot resolve tray edges, lateral flow or cutting forces.

## Curved cooking surfaces · verification priorities

[Breath of the Wok](WOK.md) extends the flat moving bed with a conductive shell, contact changes, oil transport and prescribed motion. Establish time-step convergence and measure contact, coating depth and temperatures independently before fitting more detailed models. Stacking, adhesion and exchange between touching pieces remain unresolved. The current indicators cannot predict flavour or reproduce flame chemistry. The separate [reflection investigation](../wok/film/diagnostics/README.md) remains open.

## Longer term · Gastronomica Studio

Develop an integrated environment for scene authoring, experiment design and scientific filmmaking. Keep initial conditions, deterministic action timelines, stable material identities, checkpoints and versioned observations independent from camera and lighting controls, overlays, sound and audiovisual export. A saved scene should support headless reproduction and allow the numerical source of a displayed measurement to be inspected.

## Open scientific questions

Measure the influence of thickness discretisation on phase fronts and fragment temperatures. Compare retained and drained fat separately under matched collection protocols. Seek independent measurements of lifting, packing, adhesion, yield stress and coagulation. The [equal-inventory comparison](../engine/docs/fragments.md) between whole, loose and compacted materials and the [pressure roadmap](../engine/docs/pressure-roadmap.md) remain open.

See [Dynamic Food Materials](DYNAMIC.md) for the earlier experimental scope.

## Gastronomica Junior · A Little Kitchen for Big Questions

Accepted long-term educational objective for consideration once the science is sufficiently mature around version 1.0. There is no scheduled delivery. A dedicated, child-friendly computational food science workspace would let learners pose questions, change an intervention and inspect calculated consequences using the same foundations as Studio.

Consult educators, accessibility specialists, safeguarding professionals and children and families through appropriate ethical review. Evaluate understanding, uncertainty, agency and accessibility across ages and neurodiverse learning needs. Plan for offline use, child privacy, safeguarding, age-appropriate guidance, adjustable sensory load, accessible controls and optional guided experiments. Keep scientific assumptions, supported ranges and limitations understandable. Do not present simulations as instructions for safe real-world cooking.

Preserve [interoperable experimental records and shared Core semantics](../engine/docs/architecture.md#educational-interfaces). Junior remains a roadmap commitment. Lipids VII introduces no Junior implementation.

## Offline speech accessibility · future investigation

[Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) is the preferred candidate for evaluation, potentially through [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx). Scope includes Studio, research instruments and Junior. Prioritise offline CPU operation on ordinary consumer hardware, optional downloadable models, responsive interruption, configurable speech and faithful pronunciation of symbols, units, uncertainty, scientific terms and numbers.

Before adoption, test latency, memory and interruption across supported platforms. Qualify redistribution and use rights individually for models, voices, phonemisers, data and transitive dependencies. Assess accessibility with intended users. Preserve native operating-system speech choices and independent screen-reader access. The references identify candidates only. No dependency, download or adoption is authorised by this entry.

## Scalable numerical resolution

A permanent objective across Core, headless research and interactive clients. Let people choose computational cost for the scientific question and hardware. Offer accessible presets with actual grid spacing, layers and integration tolerances shown, alongside custom values. Forecast memory, recording size and elapsed time from the intended work and short measured pilots. Allow compute-only runs to take longer than playback and resume from recoverable checkpoints. Preserve prescribed settings and physical histories independently from graphics resolution, frame rate and playback speed.

Keep the base level practical on ordinary laptops. Permit substantial refinement on larger systems when the model and numerical methods support it. Do not turn a tested example size or a device-specific budget into a permanent ceiling. Report convergence of each relevant observable and numerical uncertainty separately from uncertainty in material properties and physical validation. See [resolution policy](../engine/docs/architecture.md#resolution-is-an-experimental-input).

## Spatially variable heat sources

Permanent research and architectural objective. Describe localised, directional and moving sources through an intervention history in simulation time. Preserve the source trajectory, intensity, distance and orientation relative to the evolving receiving surface. Distinguish prescribed heat flux in W/m² from calculated convective and radiative exchange. Resolve the footprint and surface gradients with appropriate local spatial and temporal refinement. Check the integrated energy delivered over repeated passes, including under mesh changes. Camera motion must never supply heat.

A future test could expose a sugar layer over custard to a moving handheld torch. Measure surface and depth temperatures independently to test thermal penetration. Retain local exposure, moisture loss, composition and transformation history through cooling and solidification. Eventual brittle fracture under an applied load would require a separately characterised material state, loading history and failure law. Neither caramelisation nor fracture follows from the tool name or a colour change. Use the same principles for other sources and materials.

See [thermal boundary history](../engine/docs/architecture.md#thermal-boundary-history). Lipids VIII adds no torch, combustion, sugar chemistry or fracture model.

## Physically based acoustics and procedural sound synthesis

Long-term scientific and architectural objective. Investigate how calculated contacts, impacts, fracture events, friction, scraping, structural vibration and resonance could give rise to audible behaviour. Include utensils, cookware, fluid and bubble acoustics, boiling, sizzling and evaporation where suitable physical descriptions exist. Investigate changes with geometry, temperature, composition and evolving material state, together with spatial sound and listener position.

A representative future experiment would tap a caramelised sugar surface with a teaspoon. A supported calculation would link the applied intervention and the layer's mechanical state to fracture, vibration and acoustic emission. A plausible sound alone would establish none of those mechanisms. Distinguish a resolved acoustic simulation, a physically informed procedural synthesis and an illustrative effect in both records and presentation. Assess each against appropriate observations.

Preserve [mechanical evidence for acoustics](../engine/docs/architecture.md#mechanical-evidence-for-acoustics) where available. This is a future investigation only. Lipids VIII adds no audio processing, dependencies or acoustic workload.

## Accuracy-driven dynamic resolution

Permanent Core and client objective. Ask how little work meets an explicit error budget for **each** requested observable. Compare cheaper methods with independently refined reference solutions, analytical limits and physical measurements where available. Keep numerical error separate from model discrepancy and measurement uncertainty.

Investigate moving refinement, local splitting and merging, variable active counts, adaptive timesteps and coupled error indicators. Account conservatively for mass by constituent and origin, phase and sensible energy, mechanical work and history during remapping. Preserve extrema and unresolved history where required or refuse coarsening. Verify that a cheaper choice still resolves minority sources and transient events. Report the achieved error, reference uncertainty, work, memory and elapsed time. Report unmet targets when resources run out.

Allow separate accuracy and cost limits, logged choices and replayable checkpoints. Measure tradeoffs on representative consumer and research hardware. Seek interactive and faster-than-real-time throughput where demonstrated. No mandatory cell floor beyond the method's needs, machine-specific ceiling or linkage to graphical detail or viewing speed.

Preserve access to material coordinates, contacts and energy histories for future mechanical loading, gripping, adhesion, fracture, separation, fibrous materials, gels, moving heat sources, chemistry and acoustics. Core stays independent of client, ingredient name and culinary intent. These are future interfaces to investigate when evidence warrants them.

## A fat specimen in liquid water · thermal history benchmark

A permanent experimental objective. Place a solid or partially crystalline specimen in a vessel of water. Apply controlled heating, cooling and reheating. Investigate buoyancy, interfacial energy, gravity, wetting, emulsification or separation, recrystallisation, persistence of geometry and possible water entrapment. Compare matched final temperatures reached by different mechanical and thermal histories. Measure retained water, accessible interfaces and solid fractions independently. Let the governing laws and initial conditions determine the final arrangement.

Track constituent and origin independently of current phase and location. Preserve remapped enthalpy, exchanged work, interfacial energy where modelled and inventories through changes of topology. Identify unsupported contact, accessibility or kinetic laws before coupling the existing isolated systems. No multiphase implementation follows from this entry.

## Native cinematic authoring · the film as an experiment

Permanent DCW objective. Make a complete scientific film an editable, shareable project that can be opened offline to inspect, branch, preview and render its experiments. Preserve an immutable original and record the calculation version, inputs, interventions, numerical controls, result fingerprints and any external asset rights. Investigate portable templates, multiple experimental sequences and synchronised views with independent coordinate transforms and explicit alignment of records. Expose camera position, orientation, paths and transitions, lighting and material choices, section planes, field transitions, titles, captions and annotations. Bind measurements and legends to identified fields, records, units and uncertainty. Keep clean, transparent and annotated modes distinct.

Map presentation time to simulation records with speed curves, pauses, cuts and rewind. Independently sample presentation time at the chosen output cadence for deterministic offscreen stills and video, including native UHD at 60 fps where supported. Keep the preview and renderer on the same view evaluator. Frame rate cannot change numerical steps, trigger interventions or imply more physical observations. Document every interpolation rule and label illustration. Separate scientific reproducibility from raster or encoder differences. Prefer extensions of the arrangement and experiment system over a separate editor. Lipids X tests a small portable shot description on the comparison viewport. It does not change the established Kitchen project format.

## The Spatula Experiment · a paired intervention benchmark

Permanent scientific objective for native DCW. Begin with a solid or partially crystalline fat on a heated pan. Fork the same state and history partway through melting. A continues without intervention. In B a user brings in a tool, attempts a spreading stroke, withdraws it and continues heating. Use identical thermal programmes and observation times. The attempted intervention can fail. No command selects a spreading outcome.

Represent arbitrary tools by geometry, pose, motion or applied load, thermal properties, surface condition and retained material. Record the control law and constraints, distinguish prescribed inputs from reaction forces and avoid independently prescribing incompatible forces and velocities. Resolve contact against the current material geometry. Investigate temperature-dependent resistance, loss of structure, yield, fracture, displacement, slip, friction, scraping, adhesion, transfer onto the utensil, redeposition and film formation. Account for changed contact area, exposed surfaces and subsequent heating in the new geometry. Include the withdrawn tool in mass by constituent and origin, heat transfer, mechanical work and dissipation balances.

Preserve common initial and pre-contact records. Allow rewind, edited branches, deterministic recalculation, registered inspection and cinematic rendering of both histories. Compare footprint, thickness, retained tool load, solid and liquid inventories and heat flows with independent measurements. Test the absent-tool and no-contact limits before making a comparison. A temperature map, camera crop or imposed liquid withdrawal alone cannot answer this question. This benchmark authorises no assumed motion.

## Volumetric matter and intervention histories

Permanent objective. Resolve matter occupying three-dimensional space with independent transport in every supported direction. Preserve local volume, constituent and origin masses, enthalpy, phase inventories, contact, strain, mechanical and thermal history as warranted by the formulation. Distinguish the reference and current domains. State when a voxel contains an average. A section, height plot or renderer cannot supply missing depth. Retain reduced models for verification and efficient computation in their tested regimes. Require conservative transfer, work balances, convergence and observed boundary conditions before coupling.

Investigate a versioned human-readable **culinary intervention language**, analogous to G-code. Describe materials, tools, equipment, units, initial and boundary conditions, placements, time-ordered controls, forces or trajectories, tolerances and observations. State what is attempted. The solver determines what follows, including loss of contact or refusal. Keep the numerical protocol, versioned result and cinematic interpretation distinct. Save branch points and preserve the original history.

* **Egg yolk confit.** Compare matched yolks in water, characterised oil and suitable fats. Measure heat transfer, protein state, membrane response, buoyancy, flow, interface behaviour and retained material on withdrawal. There is no confit operator.
* **General utensils.** Extend the paired Spatula Experiment to cutting, scraping, compression, penetration, fracture and separation. Resolve tool geometry, motion or force control, thermal and mechanical properties, contact, adhesion, retained material, work and provenance.
* **Brittle confectionery.** Strike a supported hardened specimen with a hammer and chisel on an anvil. Investigate temperature, moisture and conditioning histories, impact, fragmentation, fracture energy and physically generated sound. A sound cue cannot establish a fracture law.

These are future research objectives. They confer no new qualification on current Kitchen materials.

### Chemical transport and non-thermal transformations

Permanent architectural objective. Allow material evolution driven by composition and chemical environment even at constant temperature. Future experiments in curing, pickling, marination, acid-induced transformations and alkaline treatment should describe initial matter, boundary reservoirs and interventions. A recipe name must never select a transformation.

* Preserve spatial constituent inventories, concentration bases and provenance. Account for dissolved transport, diffusion, partitioning and selective permeability across membranes and moving interfaces. Separate reservoir depletion, reaction and redistribution.
* Distinguish transported species from local acidity, alkalinity, buffering, activity and equilibrium constraints. Establish balances for the conserved species or elements and charge. Investigate concentration-dependent behaviour, chemical denaturation, gelation, reaction kinetics and irreversible structure. Record local chemical exposure separately from thermal history. Test feedback with permeability, geometry and mechanics.
* For days, weeks or months of exposure, qualify time integration against the relevant transport, reaction and mechanical timescales. Preserve clock precision, intervention boundaries, histories and mass balances through restarts and conservative remapping. Enable these data and operators only for experiments that require them.

**The Century Egg Experiment.** Expose an intact egg to a defined alkaline environment. Characterise boundary chemistry, shell and membrane transport independently. Test spatial chemical profiles, protein restructuring and resulting material properties against withheld measurements at different times and depths. Compare chemical and thermal histories. Permit incomplete penetration, absent restructuring and model refusal. No predetermined final state, appearance or elapsed-time conversion. This is a future benchmark only.

### Containment, rupture and adhesion

Permanent scientific benchmarks for multi-material mechanics. The fixed scaffold and closed container of the Lipids XI transport control are experiment-specific assumptions. They impose no permanent requirement for material to stay connected, retain its initial shape or occupy a predetermined domain.

**The Liquid-Filled Confectionery Experiment.** Place a deformable shell enclosing a viscous liquid on a support. Prescribe compression, hold and unload. Investigate temperature-dependent shell response, stress concentration, enclosed pressure, internal redistribution, failure and the formation of openings. Measure where and when a rupture occurs if one develops, pressure-driven escape, adhesion, spreading, retained filling and mechanical recovery. Do not specify a tear site, release path or required failure.

**The S’more Experiment.** Study a heated marshmallow between brittle biscuits alongside chocolate. Investigate radiative and convective input, gas expansion, deformable foam, moisture redistribution, evaporation and temperature-dependent viscoelasticity. Couple interfacial heat exchange to independently characterised chocolate softening and phase change. Allow the investigator to compress, hold, unload and pull components apart. Examine lateral extrusion, adhesion versus cohesion, stretching, necking, separation and possible fracture of either support. Whether a strand, crack or attachment develops is a question for the model. There is no assembly or stretching operator.

Future implementations should admit multiple interacting volumes, disconnected or enclosed regions, moving interfaces and topology changes. Couple fluid and structure only where qualified. Distinguish elastic, plastic, viscoelastic and brittle response, temperature dependence, trapped gas and compressible pore space. Support attachment, detachment, fracture, conservative material transfer and replayable general force or displacement histories. At a split or merger preserve constituent and source balances, energy including mechanical work, and the applicable history of each region. These are future design constraints only. Existing experiments need no new state, dependencies or runtime work.

### Controlled atmospheres, compressible materials and pressure-dependent processing

Permanent research direction recorded after the Lipids XI scientific checkpoint. This entry adds future benchmarks only. All current experiments retain their boundary conditions, model versions, dependencies and numerical costs.

#### The environment is an input

Specify **absolute** pressure in Pa and temperature with units, globally and where needed as local fields. Allow time-dependent boundary histories, pressure ramps, holds and restoration in sealed, vented, pressurised and partially evacuated vessels. Preserve reference pressure for gauge and differential measurements. A prescribed chamber pressure, an internal gas pressure, the pressure across a wall and a liquid storage pressure have distinct meanings. The vented liquid model in Lipids XI cannot predict chamber or trapped-gas dynamics.

Record atmospheric composition, water vapour content, relative humidity and its temperature reference, gas density and movement. State which conditions are prescribed, measured or calculated. Check consistency of dependent humidity and state variables. Account for exchange of gas, vapour, heat and pressure work with reservoirs and equipment. Investigate pressure-dependent phase equilibria and rates for high-altitude cooking, pressure cooking, vacuum processing, freeze-drying, controlled dehydration and modified atmospheres.

#### The Marshmallow Vacuum Experiment

Characterise an ordinary unbranded white marshmallow and its geometry, moisture, temperature and initial gas inventory. Place it in a transparent computational chamber at documented absolute pressure and temperature. Reduce the surrounding pressure, hold it, restore the original pressure and observe recovery. Repeat the cycle. Compare rapid and gradual changes at matched endpoints and dwell times, then vary initial temperature, moisture, geometry and cellular structure independently.

Investigate enclosed gas compression and expansion, open and closed cells, pressure differences across deformable walls, elastic and viscoelastic response, gas permeation and escape, cell rupture, coalescence and irreversible damage. Compare chamber and accessible internal pressures, volume, mass, recovery time and residual strain. Permit limited response, structural failure and incomplete recovery. Expansion and collapse must follow from supported mechanisms.

#### The Marshmallow Compression Experiment

Start from the same characterised material and resettable initial history between two rigid plates. Compare prescribed displacement with force-controlled loading in separate tests. Vary compression rate, hold, unload and record relaxation, expelled gas, structural failure, residual deformation and delayed recovery. Where supported, test one material description against both chamber and plate histories. Measure plate compliance, contact and load independently of gas leakage. Reserve cycles or specimens for assessment before fitting. Avoid silently reusing the damaged state of a specimen as a virgin control.

#### The Freeze-Drying Experiment

Begin with a characterised strawberry and a spatial map of initial water and solids. Vary the freezing schedule and track ice formation and distribution. Reduce chamber pressure and control heat supply. Investigate primary sublimation and vapour removal separately from secondary drying of residual water. Track latent and sensible heat, vapour enthalpy carried away, evolving porosity, permeability, shrinkage and possible collapse. Repressurise under known atmospheric conditions. Measure dry structure, residual moisture and subsequent uptake and deformation during rehydration. Compare specimens subjected to different freezing histories under matched drying conditions. Equal recovered water mass need not imply equal internal structure.

Close constituent and energy balances across specimen, chamber, heat source, exhaust and any collector. Identify material crossing the experimental boundary. Distinguish directly measured pressure, temperature, mass and dimensions from inferred phase inventories and structural states.

#### Future constraints on the architecture

* Permit compressible gas, solid and liquid interactions across moving interfaces. Preserve enclosed inventories, connected and disconnected pores, evolving permeability, pressure-dependent constitutive laws and topology changes. Preserve identity and history on splitting, joining and transfer.
* Resolve coupled heat, mass and mechanical processes on their relevant timescales. Investigate conservative adaptive resolution with independent error tests for each observable. Record the intervention clock, order of simultaneous events, boundary histories and every material, solver and remapping version needed for repeatability.
* A **visualisation record** supports the declared display and inspection operations. A **restart state** must additionally reproduce future evolution within specified numerical tolerances. Preserve or deterministically reconstruct the mesh and geometry, constituent and phase energies and inventories, gas connectivity, stresses, irreversible variables, transfer histories, apparatus state, solver state and pending interventions that affect the future. Verify by continuing in a fresh process against an uninterrupted calculation. The [Lipids XI recording comparison](../research/lipids-xi/adaptive/README.md) shows how a compact record can preserve global balances while changing local fluxes. Never silently substitute a display record for a qualified checkpoint.
* **Name independence.** Changing only an ingredient's display name, brand or recipe label while keeping its physical description, structure, geometry, history and interventions identical must leave the calculation invariant. Make this a future regression test. Introduce the required physical state only where the selected mechanisms need it.

### The Cheese Pull Experiment

Place a characterised deformable specimen between two independently driven rigid surfaces. Establish measured contact, adhesion and dwell before separating the surfaces. Compare initial temperatures, separation velocities, dwell times and contact geometries. Track tensile response, temperature-dependent viscoelasticity, sag under gravity, thinning, necking, possible strand formation, detachment, cohesive rupture and elastic recovery. Inspect the load, work and material remaining on each surface and in any detached regions. Account for every constituent through each change in connectivity.

Start with synthetic verification cases. A heated mozzarella experiment needs its own measured constitutive, adhesion and failure data. Preserve the option of large-strain discretisations with evolving topology and distinct interface and bulk failure laws. Never specify the bridge shape, number of strands or rupture location. The model may also predict separation without a strand. This is a future benchmark. The fixed-connectivity deformation study in Lipids XII cannot establish fracture.

### The Butter Memory Experiment

**Accepted long-term benchmark after Lipids XII.** Can two specimens reach the same temperature and still carry different mechanical and compositional histories? Preserve [the reversible synthetic specimen](../research/lipids-xii/solid/Results.md) as a numerical control. It recovers much of its height when its constitutive law restores stiffness. That result does not establish corresponding recovery of a manufactured butter structure.

Start each arm from the same characterised batch, preparation, constituent and phase inventories, geometry and temperature field. Record support, atmosphere, imposed heat, mechanical loads and times. Retain the chronological records and independent specimens needed for destructive assays.

| Arm | Intervention history |
|---|---|
| A | Maintain refrigeration. |
| B | Heat continuously. |
| C | Heat, allow or impose documented deformation, then cool. |
| D | Repeat C and reheat. |
| E | Apply repeated thermal cycles and record each turning point and dwell. |

Compare geometry, internal distributions, mechanical properties, contact areas, retained and released constituents, temperature histories, energy inventories and work. Compare both endpoints and matched-temperature observations along the paths. Report the matching tolerance, gradients, elapsed time since loading and any remaining temperature differences. A matching centre reading alone cannot distinguish structural memory from an unresolved thermal gradient.

Separate elastic recovery, rate-dependent viscoelastic relaxation, temperature-dependent yield, irreversible plastic strain, weakening and permanent network damage. Investigate evolving stress-free geometry independently of the current geometry. Track material separation, redistribution, adhesion, wetting, changing contact and mechanical properties alongside melting, crystal growth and recrystallisation. Recrystallisation alone must never restore the old shape, network or spatial distribution. Permit complete, partial, delayed or absent recovery as the selected equations and measurements support. Never prescribe a permanent fraction, a final geometry or a rule chosen by an ingredient name.

Test simpler explanations first. Use independently measured phase and thermal histories, loading and unloading curves, creep and recovery over multiple dwell times, geometry, contact, collection and residual composition. Reserve unseen batches and cycles for predictive checks. Seek independent measurements before making claims about culinary materials.

Where mechanisms need them, scientific restart states must retain the evolving reference configuration, plastic and viscous internal variables, damage and structural history, phase and crystal populations, composition, provenance, interfacial and equipment history, residual stress, inventories, energy and solver state. Keep this contract separate from visual playback. Verify fresh-process continuation at turning points and between them, with unchanged and altered interventions. Compare subsequent forces, fields, transfers, hysteresis and energy budgets as well as the visible geometry. No new mechanism is enabled by this entry.

#### The Butter Mould Experiment

An independent preparation-history benchmark within the Butter Memory programme. **If observable initial conditions match, can we still distinguish the subsequent responses?** Use whole butter from the same characterised batch. Keep preparation histories distinct from the later test protocol.

| Arm | Preparation |
|---|---|
| A · Original control | Cut a cylinder from refrigerated butter with minimal mechanical disturbance. Document cutting, orientation and handling. |
| B · Reconstituted | Melt under controlled conditions, transfer to a cylindrical mould and cool using a recorded reference programme. |
| C · Rapid cooling | Repeat B with a faster controlled cooling programme. |
| D · Slow cooling | Repeat B with a slower controlled cooling programme. |

Record preparation temperatures, times, heating and cooling rates, transfer losses, demoulding, final dwell and any conditioning. Where achievable, match dimensions and shape, mass, overall constituent composition, spatial temperature field, support and contact conditions, and environment before the test. Set tolerances and measurement uncertainties before comparison. Report residual differences, including density, trapped air, moisture loss and phase separation. Equal mass and external volume constrain bulk density. Do not silently alter the material to force mutually incompatible matches. If necessary compare separate mass-matched and geometry-matched series and identify confounders.

Apply the same subsequent heating and mechanical interventions to all arms. Compare thermal response, crystal morphology and solid fat content, stiffness and yield, onset and progression of deformation, liquid retention and escape, contact area, spreading, possible collapse and spatial constituent redistribution. Record mass, energy and collection balances. Use replicate specimens for destructive tests. Compare variation within and between histories, with uncertainty. Distinguish an unresolved difference from evidence of equivalence within a declared measurement margin. Identical outcomes are legitimate.

**State and restart rule.** Observable geometry, bulk composition and temperature do not uniquely specify internal state. Where supported, preserve structural history, crystal populations, damage, phase organisation and irreversible transformations as physically meaningful variables. Carry them through full checkpointing, reopening, branching and continuation. Repeat an identical intervention after fresh-process restoration and compare against uninterrupted histories. A preparation label may identify the record. A “previously melted” flag must never select the outcome. Preserve the reversible synthetic case as a separate control. This is a future study with no change to the Lipids XII solvers.

## Electromagnetic heating and volumetric energy deposition

**Accepted future research objective.** Extend [spatially variable heat sources](#spatially-variable-heat-sources) to both surfaces and volumes. An experiment should describe the apparatus geometry, materials, surroundings, excitation, boundary conditions, motion and operating history. A microwave oven, induction hob or radiant grill may supply a convenient configuration. Its name and the ingredient label must never determine where energy goes or what the material does.

### What enters the energy balance

Support independently characterised conduction, convection, thermal radiation, microwave and radio-frequency dielectric heating, electromagnetic induction and resistive heating. Permit time programmes, spatial variation and motion relative to the evolving material. Record the physical meaning, units, support, sign convention and reference frame of every input.

| Specification | Quantity to record | Accounting question |
|---|---|---|
| Prescribed temperature | Temperature in K or °C at an identified boundary over time | What heat transfer follows from the contact and transport model? |
| Prescribed heat flux | Signed power per area in W/m² | Over which moving surface and exposure interval is it integrated? |
| Incident energy | Power in W or energy in J crossing a declared boundary, with frequency and field information where relevant | What is reflected, transmitted, stored or absorbed, and by which subsystem? |
| Absorbed energy | Local deposition in W/m³ or W/m², and its integral in J over the identified receiver | What becomes thermal energy in the specimen, vessel or surroundings? |

A power setting, a boundary temperature and the specimen's absorbed energy are different observations. Track energy passing between source, field, vessel, material and surroundings. Reconcile integrated power with changes in storage and outward transfers, with an explicit residual. Account for heat conducted from an absorbing vessel into the specimen separately from direct deposition there. Never count the same energy twice. Check conservation when fields are transferred across meshes, moving boundaries, time averages and adaptive changes of resolution.

### Material and field coupling

Preserve access to frequency-dependent complex permittivity and dielectric losses, electrical conductivity and magnetic properties. Record measurement method, uncertainty, applicable frequency, composition, temperature and phase state. Declare the loss convention so an electrical contribution represented in a measured effective property is not added again. Investigate how field distributions, reflection, transmission and absorption change as the vessel or sample moves, melts, deforms or redistributes its constituents. Test when the thermal and material evolution requires the field to be solved again.

Allow measured or otherwise justified reduced deposition models alongside field calculations. Each needs its own geometry, operating domain, assumptions, provenance, error tests and limitations. Compare spatial patterns as well as integrated absorption against independent measurements where available. Reject unsupported transfer between apparatuses or compositions. Do not infer a unique deposition field from a final mean temperature.

### The Microwave Butter Experiment

Use a characterised specimen of whole butter or an explicitly declared synthetic precursor in a characterised glass vessel. Record specimen and vessel geometry and properties, initial fields, preparation history, environmental exchanges and the source history. Compare a stationary sample with measured turntable motion, and continuous delivery with intermittent delivery. Include power-off observation, cooling, possible recrystallisation and a separately characterised conventional heating control.

Examine spatial deposition, temperature gradients, local phase changes, vessel temperature, thermal exchange and redistribution after power removal. Measure or compute deformation and constituent movement only when their own mechanisms are supported. Separate three comparisons with declared tolerances and uncertainty.

1. **Equal incident energy.** Match the integral at the same defined system boundary. Compare energy absorbed by each component and the resulting internal fields.
2. **Equal specimen absorption.** Independently establish the absorbed energy in the specimen. Report vessel-mediated transfer and losses separately. Compare spatial distribution and thermal response.
3. **Equal terminal temperature.** Specify the sensor location, statistic or spatial field used for matching. Compare the remaining gradients, energy requirements, exposure times and material histories.

Do not presume the matches can all be realised together. Retain incomplete matches and negative results. Couple this benchmark to [the Butter Mould Experiment](#the-butter-mould-experiment) by crossing preparation and heating method with the cooling programmes. Compare subsequently cooled cylinders at matched observable geometry and test temperature under identical later interventions. Preserve actual internal state, prior absorption, phase organisation, damage and preparation histories through checkpointing, reopening and branching. Test for observable differences, including the possibility of no detectable difference.

### Scientific inspection and cinematic playback

Allow Studio to inspect, section, record, export and visualise electromagnetic, thermal and material fields independently. Preserve units, coordinate transforms, time support, sampling, averaging, uncertainty and model identity. Distinguish instantaneous fields, cycle-averaged power, accumulated energy, derived diagnostics and illustrative colour. A thermal record cannot reconstruct an unresolved electromagnetic waveform.

Keep physical time, computational execution time and presentation time independent. Allow expensive offline calculations and subsequent recorded playback, alternative views and editable cinematic authoring. Keep all state required for continuation in a qualified scientific restart, independent of the display record. Camera, viewing speed and output frame rate must have no effect on absorbed energy or subsequent evolution. This entry introduces no solver, dependency, new appliance behaviour or change to qualified experiments.

## Long-duration material evolution · The Cheese Ageing Experiment

Follow a characterised specimen from manufacture through maturation, refrigeration and cooking. Compare batches with different recorded environmental histories under identical later heating and loading. Track moisture migration, dissolved salt, composition, acidity, biochemical changes, structural organisation, rind, gas cavities and changing mechanical and thermal properties only where evidence supports each mechanism. Ask whether these histories predict measurable differences in melting or deformation. Keep null results. Identify empirical approximations, experimental support and speculative hypotheses separately.

Physical durations may span sub-millisecond interventions through hours, days, months and years. Allow conservative transfers between validated models at different timescales. Record phase and structure histories, time units, boundary exchanges, solver versions and the complete restart state. Verify long waits independently of observation spacing, rendering and playback clocks. No ageing or biological solver is introduced.

## Scientific validity and extreme experiments

Report numerical validity, resource limits, measured property ranges, constitutive validity, physical regime and evidence coverage separately. For each limit identify the quantity, units, cell or interface, time, attempted value, allowed range and source. Retain the last certified state. A smaller timestep may resolve an integration failure but cannot supply absent physical evidence. Never silently extrapolate or prescribe an outcome. Additional regimes require versioned physics and evidence. Keep hypotheses opt-in, label extrapolation proposals as research, and preserve historical refusal behaviour.

## Body forces, scale and the Lunar Cheddar Experiment

Permanent architectural objective. Describe applied fields in physical coordinates with units, direction, spatial support, frame, time dependence and a recorded history. Allow for configurable, reduced and microgravity, nonuniform gravity, other external body forces and rotating frames including centrifugal and Coriolis terms. Keep open external gravitating bodies, self-gravitation, tides, deformation and dissipation. Nearer applications include rotating equipment, centrifugal separation, industrial processing and reduced-gravity food preparation. Account for work, torque, exchanged momentum and energy at the appropriate boundaries.

Study high-pressure food processing as its own experimental domain. Require appropriate equations of state for compressibility and pressure-dependent density, compression heating, cavity collapse, transformation, phase behaviour, migration and differentiation. Couple gravitational, mechanical and thermal states where justified. Establish material, pressure, duration and rate limits independently.

**The Lunar Cheddar Experiment** is a speculative stress test for distant research. Consider a spherical body initially composed of characterised cheese-like matter with roughly the Moon's radius. Investigate internal pressure and hydrostatic equilibrium, self-compression, deformation, rotation, external gravitation and tides, radiative exchange, thermal evolution, constituent redistribution, stability and transformations. A homogeneous, incompressible sphere in isolation with zero surface pressure gives a useful analytical check. Integrating dP/dr = −4πGρ²r/3 gives central pressure 2πGρ²R²/3. Taking illustrative R = 1,740 km and ρ = 1,050 kg/m³ gives about 467 MPa. This prescribes a reference density and radius. It establishes neither an equilibrium cheese body nor a valid constitutive law at depth.

Preliminary leads for independent critical assessment are [Serrano et al. (2004)](https://pubmed.ncbi.nlm.nih.gov/15377595/) and [Wick et al. (2004)](https://pubmed.ncbi.nlm.nih.gov/15068073/). Verify the actual material, treatment and observation window before use. A laboratory pressure overlap cannot justify astronomical duration, scale or composition.

Support explicit units and coordinate scales, conditioning checks, adaptive resolution and multiscale methods. Verify continuum assumptions and constitutive validity at each scale. A model valid in one regime can refuse another. Keep existing culinary calculations and evidence boundaries intact. This entry adds no numerical work to any experiment.

## Physical appearance and scientific rendering

Permanent research objective. Derive visual appearance from characterised matter and its calculated state. Neither a solver nor a physical shader should select an outcome from an ingredient, brand, recipe or appliance name. Keep the existing illustrative modes. A useful acceptance test is to introduce a previously unnamed material whose physical and optical properties lie within supported domains. Calculate and render it without adding ingredient code. Renaming it alone must leave the numerical state and physical rendering unchanged.

### Five distinct responsibilities

1. **Material evolution** owns geometry, composition, history, temperature and resolved structure. Numerical resolution belongs to this calculation.
2. **Optical property models** are separately versioned interpretations with independent evidence, uncertainty, units, scales, wavelength ranges and validity domains. Preserve competing models and the option to report missing evidence.
3. **Rendering inputs and light transport** consume a documented read-only description of surfaces, volumes and optical fields. Include coordinate frames, units, support, resolution, timestamps, interpolation rules, medium boundaries, provenance and missing-field masks. Preserve field export for external scientific and cinematic pipelines and expensive offline rendering at independent image resolutions.
4. **Observation and presentation** specify camera response, viewing position, display lighting and artistic choices. These settings cannot change the calculated experiment. A physical radiant source that supplies energy belongs in the boundary conditions with an absorption model and energy ledger. Replacing an observational optical model may reuse a saved state when the required physical fields exist. Changing an absorption law used in heating invalidates dependent physical history.
5. **Scientific diagnostics** retain raw geometry, numerical fields and quantitative scales. Distinguish those views from illustrative colour, physically informed optics and experimentally assessed optics. Label the mode and evidence domain. Permit inspection of the contributing cells, interfaces, physical properties, optical model and assumptions for a visible region. A rendered image is never a scientific restart state.

Investigate combinations of temperature, constituent and moisture distributions, phase shares, crystal morphology, protein state, porosity, gas and bubble distributions, geometry, roughness, film coverage and thickness, particle sizes, reaction products, damage, and mechanical and thermal history. Independently characterise links to spectral absorption and scattering, anisotropy, refractive index, transmission, subsurface transport, surface microgeometry, reflectance and physically relevant emission. Do not assume a single state variable determines an appearance. Avoid scripted visual transitions.

### The Butter Glisten Experiment

Characterise a fat specimen during heating. Record surface liquid coverage, phase, geometry, roughness and composition alongside directional reflectance. Test whether independently characterised material evolution and light interaction reproduce the onset, distribution and persistence of gloss. Compare specimens at matched temperature with different surface histories and repeat observations at different lighting and view angles. Include conditions where no measurable change occurs. Never switch on a highlight by elapsed time or temperature.

Treat appearance as an additional observable. Use controlled illumination, calibrated photography, reference colour targets, characterised camera response and spectral reflectance and transmission measurements where available. Register spatial maps and time series. Separate calibration from withheld assessment, compare radiometric values before artistic grading and account for acquisition, registration, model and numerical uncertainty. Test optical models on independently measured geometry and material fields to distinguish optical errors from errors upstream. Photorealism alone cannot validate either model.

Further independent benchmarks include egg-white opacity during protein transformation, onion translucency on heating, chocolate tempering, gloss and fat bloom, cheese surface gloss, milk and emulsion scattering, bread browning and crust development, absorption during caramelisation, optical changes during dehydration and reflections from evolving liquid films.

This entry defines future research only. Lipids XIV retains illustrative shading and numerical diagnostics. No optical solver, dependency, extra state or change to qualified histories is introduced.

### Interactive appearance and renderer independence

Permanent architectural objective and future qualification programme. The scientific engine determines the state of matter. The optical model describes its interaction with light. Each renderer determines the fidelity and cost of the representation. The observer chooses how to view it. Physically informed appearance belongs in the interactive Digital Culinary Workstation as well as offline production. Keep it available through playback, inspection, intervention, rewind and branching.

**One portable description.** Document a renderer-independent, versioned snapshot of the surface geometry, normals and orientation, roughness and microstructure, phase and constituent distributions, films and thicknesses, crystallisation and structural evolution, temperature, wavelength bands, refractive index, absorption, scattering, transmission and subsurface transport where supported. Carry units, evidence, derivation, uncertainty, valid ranges and the identities of the source elements or interfaces. Distinguish measured values, calculated values, empirical approximations and illustrative assumptions. Neither ingredient names nor shader names specify physical behaviour. If the stored state lacks a required quantity, identify that gap instead of silently inventing it.

**Three views of one experiment**

* **Scientific.** Retain a direct route to raw numerical geometry, fields, sections, provenance, uncertainty and conservation. Keep this route independent of optical approximations.
* **Interactive material.** Explore hardware-accelerated physically informed rendering in the live viewport with documented approximations and an explicit indication of any illustrative fallback.
* **Cinematic.** Use the same history for higher-cost offline light transport, potentially including path tracing and spectral calculations. Never reconstruct missing scientific events to fill film frames.

Keep the description independent of operating system, vendor, shader language and graphics API. Document interpretations and unsupported features for Metal, Vulkan, OpenGL where available, CPU and external renderers. A less powerful machine should be able to explore a calculation made elsewhere. Allow image resolution, geometry detail, shadows, reflections, scattering accuracy and adaptive visual sampling to scale independently. Permit lighter previews during interaction and progressive refinement at rest. Retain correspondence from simplified or reconstructed surfaces back to contributing computational elements, reporting ambiguity at unresolved boundaries.

**Independent clocks and controls.** Record physical time, numerical timesteps and observation frequency separately from viewport refresh, cinematic frame rate and rendering quality. Support both precomputation and live calculation where numerically valid. Changing the camera, presentation illumination or graphics budget must preserve scientific resolution, physical properties, integration decisions, observations, restart history and outcomes. A radiative source in the energy ledger is a physical intervention. Editing such a source requires recalculation of the dependent physics.

**Selection and qualification.** Preserve the selected location and timestamp when switching to diagnostics. Show physical state, origin fractions, thermal and mechanical history, optical inputs, assumptions, confidence and validity. Identify when a fixed spatial position and a moving material label cease to coincide. Compare renderers at the same recorded state, camera, illumination and colour reference. Verify unchanged science and selection correspondence first. Then vary optical approximations, geometry reconstruction, resolution, sample count, lighting, colour management and backend arithmetic one at a time. Compare quantitative diagnostics and registered image residuals with stated tolerances. Report unsupported properties and sensitivity to hardware. Agreement between renderers does not independently validate either the optics or the physics.

**Butter Glisten, interactive extension.** Pause and rewind one calculated history. Orbit, relight for observation and inspect selected regions in both viewport and cinematic views. Branch a thermal intervention from a scientific restart and compare both histories under matched viewing conditions. Test whether increasingly characterised optics explain any observed changes. No rule may prescribe the location, onset or intensity of gloss. An unchanged appearance is a legitimate result. This is future qualification work with no graphics or solver changes in Lipids XIV.

## Natural variability and reproducible specimens · XVII

Keep a persistent physical description for each specimen, with parent lot and split lineage, processing history, conditioning, joint property measurements, assay conditions, uncertainty, initial state and versioned constitutive domains. Preserve these on transfer, save and branch. Names are optional human metadata. Introduce no joint distribution without matched observations. Where supported, resample intact correlated profiles or retain the generation model, seed, realised values and constraints for replay. Separate within-specimen heterogeneity from between-lot variation, measurement uncertainty and discretisation. A collection of individually different ingredients, even a carton of eggs, should eventually be representable without a new numerical operator for the collection. No egg model is added here.

Keep film charge, connected material, gas, chamber pressure, body motion, contact geometry, capillarity and thermal state independently accountable. A collection curve does not specify normal support. A projected tracer map does not establish molecular mixing or provide a restart for layers with different velocities. Use the [finite supply comparisons](../research/lipids-xvii/README.md) to qualify future couplings.

## Internal supplies, contact and history · XVIII

Carry actual charge, elastic work, accessibility, net and gross transfers, phase-specific enthalpy and uncertainty separately. A primed gap needs an independent source of prefill. Preserve physical aperture connectivity and gas escape on coarsening. Detect excursions between recorded frames and record both early and late events. Changing contact needs calibrated force and thermal resistance laws. Check against stop chatter. Preserve bounds when directed transfers cannot identify ordering, including disconnected and rejoining regions.

For future enclosed liquids and deformable shells allow evolving membrane state, gas pressure, failure, topology, body forces, thermal degradation and evolving composition including nutritional quantities where independently characterised. A custard-filled gelatine membrane remains a future proposal. Keep optics downstream of physical state. No catalogue name, user intention or appearance should select a physical law. Preserve batch variation, raw preparation histories and restart data independently of visual samples. [Open investigations and assessment priorities](../research/lipids-xviii/Questions.md).

## Lipids XIX • material and vessel in one workspace

Keep direct reciprocal exchange with the actual cookware as the principal path. [Into the frying pan](../research/lipids-xix/README.md) extends the shared Core and spatial inspector. Separate the local instrumented insert, the loaded bridge and the direct footprint. Preserve their experiments when extending contact to measured two-dimensional temperatures, pressure and connected entry. Prefer quantitative overlap, signed receipts and explicit mass, energy and history across any interface. Test a known load before introducing a specific emulsion. [Remaining questions](../research/lipids-xix/Questions.md)

Keep the established kitchen, physical camera conventions, lighting, materials, picking, historical documents and presentation clock available. Reuse a read-only geometry producer for culinary and diagnostic views. Publish a portable scientific view where appropriate. Require units, spatial support, visibility thresholds and optical evidence status. Neither room lighting nor a new surface finish supplies heat or validates the experiment. Preserve earlier goals for appliance independence, optical characterisation, physical scale and history.
