# What the frying pan calculates

**Direct** starts with a 20 mm synthetic cube at 15 °C on a finite metal floor at 49 °C. The centre receives 32 W for 180 seconds and zero for the next 180. By switch-off the pan has absorbed 5,760 J. Stored heat can still move between the pan and specimen.

## Five ways to ask a different question

| Experiment | What changes | Boundary of the model |
| --- | --- | --- |
| Direct | A deforming body exchanges heat with the pan and releases a film. | The mechanics and release law are synthetic. Film occupies a 60 mm square with no flow under the body. |
| Closed | Material remains inside the body. | This is a control for the release mechanism. |
| Continue | Centre heating continues at 32 W after 180 s. | The very small difference in final discharge changes sign with grid refinement. No ordering is established. |
| Reverse | The slope reverses beneath a free oil film. | Viscosity follows local metal temperature. The oil has no separate thermal inertia or heat feedback. Wetting and lift remain unresolved. |
| Column | A layered specimen exchanges heat with the pan. | The trial transition law uses some measured refined coconut oil properties. It cannot determine how much liquid is accessible. |

Power values are absorbed inputs. They do not map directly to a cooker setting. A named oil can supply viscosity measurements without describing all of that product’s properties. These experiments do not combine the pan specimen with the earlier egg or meat models.

## A surface can hide material

In Direct, some liquid transfers by 11 s. A film cell first reaches the default 10 µm display threshold at 44 s. At 360 s the external inventory is about 0.3363 mL. Peak height has fallen by about 41%, the contact area has grown by about 53%, and body mass has fallen by about 4.2%. The model allows some change in spare internal volume. Released volume cannot be inferred from height loss.

Choose **Inventory** to compare all liquid with the subset drawn at a given threshold. Cells can be occluded or smaller than a pixel. **Native** shows calculated elements. **Reconstructed** estimates a surface for display. Labels, colours, shading and reconstruction do not add new measurements or improve the simulation’s resolution.

## Time and documents

A pan history stores observations at whole seconds. The solver can take shorter internal steps. Playback speed and camera interpolation leave the physical calculation unchanged. **Director** uses presentation frames at 60 fps. Save an edit under a new name and retain all associated `.pan` files. Preview performance depends on the computer.

The previous Kitchen and Arrangement remain separate. The Kitchen pan uses a prescribed thermal boundary and depth averages. **Cream-timing** changes the arrival time of a whole emulsion. **Tin-section** displays a laterally uniform depth calculation. Camera travel through it changes the section you see.

The historical butter experiment retains its 82.525 ms evidence limit. Existing poultry restrictions remain. Replaying a calculation cannot establish that it predicts real butter, validates a cooking method or establishes food safety.

[Pan methods, inputs and limitations](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix) · [Scientific release audit](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/release) · [Earlier Arrangement guide](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/DCW.md)
