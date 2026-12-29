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
