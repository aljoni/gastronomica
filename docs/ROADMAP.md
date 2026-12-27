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
