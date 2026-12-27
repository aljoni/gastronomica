# British Kitchen VII · Axial release atlas

**The high central pieces expose a limitation of the sealed model.** The nominal short test still encloses gas between faces when whole pieces leave the tin. No side seal has been demonstrated there. The calculated lift includes translation of lower material. Treating the top elevation as expanded thickness would misread the experiment. The plates make no prediction of a real specimen being ejected.

## Read the clocks separately

Open `Inspector.html` locally in a browser with JavaScript enabled. The inspector reads embedded numerical records without a server. Its links use the adjacent PNGs. Choose an oven history, a Phase VI snapshot in seconds and an elapsed mechanical time of 0, 1, 5 or 10 ms. Select a body in the section, network or table. All body IDs refer only to this independent release. The schematic arranges bodies in radial and vertical order. Its edge lengths and node spacings have no physical scale.

* `Onset.png` shows the original Phase VI thermal arm A with the gas graph. The first break at 160.25 s precedes the first open slit at 160.5 s. A gas path at 165.75 s allows exchange. The graph does not establish pressure equality or load-bearing continuity.
* `Sections.png` compares eleven pairs. A is uninterrupted. B opens the oven for 20 s at 480 s. Each starts from its own recorded thermal state and shows 10 ms of release. Peak labels refer to source volumes at 555 and 577 s. The solver starts again for each pair. Nothing from the release is fed back into the bake or rest.
* `Comparisons.png` puts the V and VI thermal calculations next to the VII release at oven removal. The calculations share a fixed bore. Only VII has independently translating pieces. Historical red markers describe side release in the thermal model. No axial adhesion to the side wall is supplied by VII.
* `Motion.png` follows the removal tests through four actual samples. `Loads.png` shows the heaviest piece in each ring in A, with mean bond shear and modelled failure. The inspector contains every piece and bond, including contacts and pressure thrust. Vertical lines inside the openings mark numerical ring boundaries. They carry no force.
* `UHD` and `HD` contain eleven matched pairs in four views. Geometry uses plain illustrative materials. Temperature moves with each piece at the Phase VI value. Vertical displacement is relative to each independent launch. Gauge pressure colours the open slits on the cut, relative to 101.325 kPa. The pressure palette spans the paired 10 ms samples. A chamber can be too narrow to resolve. Check the tables even when no opening is visible.

The instantaneous force sum in the inspector adds pressure, opposed contact, floor reaction and signed shear, then subtracts weight. Positive points up. Positive chamber thrust acts on the upper body and oppositely on the lower. Bridge force acts on the inner body and oppositely on the outer. Reported shear is a signed average over the assumed initial overlap area. Local stresses, moment transfer and actual fracture surfaces remain unresolved. Contact markers in the schematic require a reaction above 10⁻⁸ N to exclude numerical residue. All force values remain in the recording. At 0 ms the initial contact reaction has yet to be solved. The force sum at a saved state can differ from the impulse per unit step, especially across failure. For the solver ledger consult the study records.

## Reproduce offline

Use a JDK 21 with java.desktop, Python 3.9+ and the three numerical output directories. Choose a fresh location with at least 100 MB free and allow a 480 MiB Java heap. Use a spacious external temporary directory where appropriate. No pictures, network resources or external graphics packages are inputs.

```sh
python3 -IB kitchen/vii/render/challenge.py "$VI_RESULTS" "$VII_RESULTS"
python3 -IB kitchen/vii/render/render.py "$V_RESULTS" "$VI_RESULTS" "$VII_RESULTS" stills
(cd stills && shasum -a 256 -c SHA256SUMS)
```

The native atlas comprises five sheets and 44 paired plates at 3840 × 2160, plus 44 downsampled 1920 × 1080 copies. Append `--preview` for five HD sheets and four HD removal plates. All frames, tables and inspector controls are retained in that mode. Use the same runtime and fonts to compare raster bytes. The preferred fonts are Georgia and Helvetica Neue, falling back to Java logical fonts. No fonts are redistributed.

## Geometry and checks

Reconstruct `geometry.csv` by revolving each half-slab from `inner_mm` to `outer_mm` and from `low_mm` to `high_mm` around the vertical z axis through the centre. Zero elevation is the base plane. The radial coordinate is nonnegative. Within each arm, source second and release millisecond, ring, cell and half are zero-based. A lower half with a recorded chamber has its facing upper half at `next_mm`. A blank gauge field means this row has no chamber above it. The swept volume in m³ is π (outer² − inner²) (high − low) × 10⁻⁹. Dispersed gas stays within this material geometry. The area-weighted mean top includes all gaps and space under lifted pieces. `controls.csv` uses the [earlier geometry contract](../../vi/render/README.md). Read `frames.csv` for the 1-based plate index, the inherited edge count and release summaries. `bodies.csv`, `chambers.csv` and `bridges.csv` retain distinct physical units in the headings. Selected gas links in the historical panels apply only at launch.

The same [analytic annulus projector](../../vi/render/Cup.java) draws the stepwise radial shape from 21° above horizontal. It retains y ≥ 0.22 x in the cut. A single scale and crop cover the two arms and all times without smoothing. Sheet reductions are uniform across each comparison. See `projection.txt` for the scales and RGB checks. The 32 mm bore radius and 30 mm wall height come from the calculation. Metal thickness of 0.68 mm, lighting, colours and shading are illustrative. The rendering resolves neither azimuthal variation nor true three-dimensional buckling. The absence of a visible slit or separation at this scale does not establish contact.

`audit.txt` records source SHA-256 digests and maximum reconstruction errors. The exporter compares each half with its independently read Phase VI material and displacement, checks opposing faces and integrates the translated volume. It recomputes pressure thrust, bridge area and mean shear force, then checks the signed pressure and shear totals on each piece. Tolerances are 10⁻¹¹ m for geometry, 10⁻¹³ m² for bridge area, 10⁻¹³ m³ for integrated matrix volume, 10⁻⁶ N for forces, 10⁻⁷ °C for temperature and 10⁻⁹ for fractions. A penetration within the geometry tolerance has zero displayed aperture. The challenge script corrupts fifteen values in memory to test rejection. Every PNG is decoded and checked for dimensions. The renderer samples both signed mid-radii on the unshaded cut for thermal, displacement and pressure fields spanning at least four projected pixels at the primary resolution. This checks the mapping from table to image. It cannot validate the underlying mechanics.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT. Experimental research only. No food safety or suitability assessment.

## Boundary comparison at removal

Use a separate destination to leave all preliminary exports intact.

```sh
python3 -IB kitchen/vii/render/compare.py "$VI_RESULTS" "$VII_RESULTS" comparison
(cd comparison && shasum -a 256 -c SHA256SUMS)
```

`Alternatives.png` and its HD `Preview.png` put the 0 ms source beside five 10 ms sections. The five other native plates each repeat the sealed nominal endpoint on the left. They reuse the exact nominal camera, lighting, crop, scale and material model. The six-panel summary reduces each section by the same factor, 0.638. The exporter verifies the two nominal times against the main recording, compares the other sections with the same 1200 s uninterrupted thermal data, checks mean tops and bond counts against the corresponding runs, and refuses geometry beyond the common height limit.

Rim crossing means a point exceeds the 30 mm wall. Axis floor gap means the separation of the lowest central piece from z = 0. Path 1 to 0 tests whether intact model bonds still connect the heaviest central piece to the original basal piece of the same ring. The path can pass through other annuli, including airborne material. It excludes pressure, transient contact and proximity. Physical support and intact connectivity are different questions. In particular, the stiff test lifts above the rim without breaking any bonds. The highest central piece, body 3, starts outside the bonded component. Its elevation alone says nothing about failure. In `summary.csv`, `floor_set` counts pieces touching the base within 10⁻¹¹ m and `bonded_to_floor_set` refers to that highest piece. These are geometric and graph checks. A positive reaction requires separate evidence.

The hypothetical exposure rule tests whether a slit extends above a neighbour or the rim beyond a threshold. It can miss side escape routes. All-slit venting allows finite exchange everywhere, even in hidden pockets. Zero pressure area removes gas thrust while retaining the mechanical assembly. The stiff case changes both modulus and strength. These interventions test sensitivity. None identifies a real seal, a physical fracture strength or the time of an actual detachment.
