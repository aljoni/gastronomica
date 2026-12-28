# Lipids IV · Material and intervention boundaries

The [standing architecture principle](../../engine/docs/architecture.md) applies to new work, including this private branch. This audit changes no previous numerical implementation or saved experiment.

| Current boundary | Risk if promoted uncritically | Next integration decision |
|---|---|---|
| Core LiquidCircuit uses capacity, pressure, elevation, conductance, density, openings and extensive quantities. | An origin tag could inadvertently select a flow coefficient. | Keep tags passive. Check that summing a partition agrees with transporting the combined quantity. Record the tag dictionary and its spatial resolution. |
| ReceivingFilm moves compatible liquids using a shared thermophysical law. Its caller must align tag meanings. | Equal channel counts need not mean the same source dictionary. Identical liquid records also cannot represent a mixture requiring a new law. | Before crossing a saved project boundary, verify or reconcile tag identity and enthalpy datum. Reject unsupported phase or material combinations explicitly. |
| CompactionContact represents a particular loaded, connected structure. | A product label or bulk composition might silently imply a connected liquid charge, yield threshold or modulus. | Require those data independently. Keep this test separate from a free pat, unworked cream or a different network. |
| HotBed, SweepIV and the dairy drivers choose fixtures and numerical study schedules by identifier. | Fixed geometry, two origin classes, lumped dry material, liquid heat capacity and the initial pressure store are experimental assumptions. A run name alone is inadequate for a user material. | Keep choices in the experiment layer. Persist the resolved map, initial structural history, units, law identifiers and property sources before exposing arbitrary inputs. These drivers are not ingredient importers. |
| Older mixture projection can discard geometry and provenance. | A lost distinction cannot later be recovered by a renderer or inferred from the recipe. | Preserve additional state in a versioned model when needed. Never invent absent history or silently reinterpret existing saves. |
| Studio displays a finite list of recorded runs. | A case label may be mistaken for an ingredient or general cooking capability. | Playback selects existing evidence. A future basting event will prescribe donor region, quantity, target, clock and work. Only the physical model can determine what changes next. |

No free-form ingredient language, recipe recognition, new catalogue or wholesale refactor is needed for these decisions.
