# Two histories in a porous cube

The apparatus is fixed. The occupant moves. See Viewport.md for the colour and picking rules. Use UTF-8, decimal points and single spaces in projects. The disc formats are deliberately separate from GSHOT-1, .dcw, .gstudio and .lipid. Older experiments keep their prior readers.

## GVOL-1

The first line names the file and model versions. The second line specifies one of two independent protocols.

* `tilt 24 32 32 16 48 32` sets cells per edge, inclination in degrees away from vertical, azimuth from +X toward +Y in degrees, reversal second, bath °C and initial °C. Angle 0–80, heading 0–359, turn 1–32, bath 32–48, initial 31–44. These UI bounds are a subset of the liquid property interval. Oil mass 1.8918014976 g. A holds its tilt. B branches from A's exact state after advancing to the selected second. Only the horizontal acceleration reverses. The state recorded at that instant includes the change in potential. The first subsequent interval transports oil under the reversed forcing.
* `source 16 90` selects the synthetic source and supply pressure in Pa (0–120). Both arms heat 260 mg from 30 °C toward 42 °C. Arm A supplies zero pressure. B uses your setting. Gravity is down, cube starts at 32 °C, base at 48 °C, 32 coupling updates per second. All oil entering the cube belongs to origin A, whichever comparison arm you inspect. This apparatus has a distinct material hypothesis.

Both last 32 s. Use multiples of eight cells per edge for exact initial regions. The lab budgets roughly 64 MiB + 2,200 bytes per spatial cell per calculated pair including conservative solver and display allowances, plus the old pair during replacement. Use a headless run for high resolution. Larger meshes cost more than the increase in memory suggests because the stable time interval also falls. These estimates cannot guarantee available system memory.

The optional final line of a saved project is a SHA-256 fingerprint of the canonical parameters, both complete 33-record histories with gravity, budgets, source ledgers where applicable, and origin and temperature arrays as binary64. Use the unverified two-line files for edits. An exact mismatch refuses verified reopening. A fresh process recomputes the history, without serialising a mutable integrator or silently migrating an old format. The selected shot is independent. Save the experiment and camera files together. Preserve the original prior to any edit.

## GCAM-1

Rows contain screen second, experiment second, yaw and elevation in degrees, zoom, mode, field, axis, relative section, pane and a short title. Screen seconds increase from zero. Experimental seconds may pause or rewind. Continuous camera parameters use cubic smoothstep. The experiment clock is linear between keys. The displayed record is the last whole simulation second at or before this mapped time. Cuts, titles, fields and pane choices hold until the next key. Section depth rounds to the nearest available layer. Screen time never changes a calculation.

| Input | Values from zero |
|---|---|
| Mode | volume, cut, slice, illustrative amber |
| Field | fill %, °C, origin A share of local oil %, pressure Pa, upward superficial flux mm/s, base contact proxy %, trace fill %, temperature detail °C |
| Axis | X, Y, Z |
| Relative section | 0 through 1 from low to high cell centre |
| Pane | A, B, both |

Angles orient the camera around the cube centre. Labels and annotations are editorial. Check that the project, its captions and intervention times agree before using a custom shot. Use Turning with Return, Release with Valve. In preview the timeline shows recorded seconds and the right-hand display shows the separate presentation clock. The standalone renderer samples screen times j/fps for j from zero to duration × fps exclusive. Stills use the same evaluator. The 4K comparison preset uses an annotated composition, removes probe rings and sets cell lines for Slice. Graphical fonts and rasterisation may vary across installations.

## Data conventions

Totals gives one row per branch and second. Cells CSV uses **zero-based** X, Y, Z. The graphical layer and probe numbers start at one. Fill A and B are origins as fractions of total pore capacity. Divide by their sum for origin shares wherever occupied. Temperature exists even in empty matrix. Reported pressure is the assumed storage pressure. Flux is the current driving-law evaluation on the cell's positive face, reconstructed from the recorded fields. The basal bath temperature does not enter that instantaneous flux. A closed outer face has zero flux. The baseline contact proxy is filled basal pore fraction times nominal face area. No moving contact angle is resolved.

The research branch documents the model, references, sensitivity and failures. All results are conditional calculations. Assumptions dominate numerical precision. Ingredient names and recipe terms have no role in these equations.
