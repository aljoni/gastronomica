# Research roadmap

The simulator owns material state, conserved inventories and physical outcomes. A view can sample, annotate and replay those observations. A camera cut cannot change them.

## Next research phase · Wok simulation

The present moving bed assumes a flat prescribed plate. Investigate curved cookware with spatially varying heating and contact normals, multiple interacting materials and mobile oil. Separate sliding, stirring, lifting, free flight, tossing and recontact. Test conservative exchange and collision limits before using these mechanisms to study rapid heating, browning and the chemical and aerosol processes associated with wok hei. The current indicators cannot predict flavour or reproduce flame chemistry.

## Longer term · Gastronomica Studio

Develop an integrated environment for scene authoring, experiment design and scientific filmmaking. Keep initial conditions, deterministic action timelines, stable material identities, checkpoints and versioned observations independent from camera and lighting controls, overlays, sound and audiovisual export. A saved scene should support headless reproduction and allow the numerical source of a displayed measurement to be inspected.

## Open scientific questions

Measure the influence of thickness discretisation on phase fronts and fragment temperatures. Compare retained and drained fat separately under matched collection protocols. Seek independent measurements of lifting, packing, adhesion, yield stress and coagulation. The [equal-inventory comparison](../engine/docs/fragments.md) between whole, loose and compacted materials and the [pressure roadmap](../engine/docs/pressure-roadmap.md) remain open.

These are proposals. See [Dynamic Food Materials](DYNAMIC.md) for the implemented boundary.
