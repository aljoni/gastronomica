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
