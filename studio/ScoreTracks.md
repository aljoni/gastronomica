# Arrangement tracks and scientific views

## A quick edit

Open the demonstration and click the cream event in **Ingredients**. Drag its time pin to another second. The destination is a preview until you release. Watch the recalculated temperature and mass against the pinned experiment, then undo. A failed calculation hides the current predictions. Resolve the reported intervention conflict before interpreting the comparison.

**Overview** favours active lanes and places two predicted quantities near the edit controls. Use **Inputs**, **Shots & notes**, **Predictions** or **All tracks** to work on one part of the experiment. **Plots** selects the visible quantities. These filters affect the editor only.

| Task | Control |
|---|---|
| Seek or scrub | Click or drag the ruler or empty track space. Seeks use whole simulated seconds. |
| Find a cue | Click its pin or label. Repeated clicks cycle coincident cues. Right-click to choose by ID. Click the lane name to select its nearest cue. |
| Add | Use **+** on an editable lane at the playhead, or double-click empty space on that lane at the desired time. The Ingredients context menu also offers cream. |
| Edit | Drag horizontally, or press Shift + Left or Right in the focused timeline to nudge by a grid increment. Escape cancels a drag. Use the inspector for precise values. Probe configuration stays at zero. |
| Duplicate, disable, delete | Right-click the event. Commands target the indicated ID. The probe has a single configuration. |
| Loop | Shift-drag across lanes or ruler. The range includes the start and excludes the end. Toggle **Loop** to keep the range without repeating it. The context menu can also set a boundary. |
| Snap | Choose 1, 2, 5, 10, 15, 30 or 60 s. This changes the editing grid, with no change to solver fidelity or existing cue times. |
| Zoom and scroll | Use **−**, **+** or **Fit** around the playhead. Option-scroll on macOS or Alt-scroll on Windows and Linux zooms around the pointer. Shift-scroll moves horizontally. In the focused timeline use minus, equals or 0. |

The ruler always shows **simulated time**. A scientific view may also have a presentation offset. Several views during one held second share a pin. Move the anchor on the physical timeline and edit the offset in its properties. A moving cut during a hold explores one fixed state.

## Reading the plots

Prescribed temperatures belong to input lanes. Ramps are sampled on integer ticks and rounded by the experiment compiler. Graphs below the inputs show calculated consequences. A is the current run and B the pinned reference. Hover over a graph to see the tick, readings and A − B where available. Both curves share one vertical scale per quantity over the project's duration. Each plot rescales independently. A small residual can look large, so read the units and tick values.

An em dash means no reading at that tick. A sample interval above one second creates gaps. The plot does not invent intermediate measurements. At low magnification a column of pixels can contain multiple ticks. Zoom in to resolve them. Station material readings exclude any separate oil film. Stored energy and conservation residuals cover the whole kitchen. The probe lane controls the recorded sampling location and interval. The optional crosshair on a scientific view is a separate display setting.

## What the inset measures

The **Scientific view** lane is presentation only. Graphics use the experiment state at the requested tick. Colours encode calculated values. A fade blends rendered views without computing intermediate physical fields. Prefer a settled view for quantitative comparisons. User annotations are editorial text.

| Source | Spatial meaning | Composition and setting | Cutaway |
|---|---|---|---|
| Flow | Cartesian depth-averaged cells. Positive x is right, positive z down. Probe coordinates in mm select the containing cell. | Retained emulsion mass fraction and matrix setting. | A two-dimensional thermal reveal. No depth profile is available. |
| Sheet | Numerical parcel footprints. The uppermost cells supply the plan view, drawing higher parcels last where projections overlap. | Lipid fraction and protein coagulation. | A plane at the displayed z intersects each rotated hexagonal footprint. Cell thicknesses and base gaps use the printed vertical magnification, up to 8×. |
| Tin | A laterally uniform one-dimensional stack with the model's fixed circular footprint. | Protein fraction on condensed mass and structural support index. | The locator shows a plane offset z across radius R. The section is 2√(R² − z²) wide, with equal horizontal and vertical scales. Its width vanishes at the tangents. No radial temperature variation is inferred. |
| Bulk pan | One temperature and one wet-basis moisture value. | Constituent masses and protein coagulation where available. | No spatial section. |

**Moisture** uses wet mass. The tin denominator excludes pore gas. **Flow** displays cell layer depth only, without a velocity field. **Energy** reports signed whole-kitchen accounting. **Evaporation** displays cumulative totals for the selected source. Tin phase changes and vented vapour are distinct. Flow losses count from projection, split between matrix and emulsion. Sheet and bulk values use the batch ledger and exclude separate oil. Missing sources or unsupported modes explicitly show unavailable.

Fixed colour ranges span 0–150 °C, 0–100% and 0–12 mm. Colours saturate at the limits. Empty cells and undefined readings have no inferred value. A moving section or colour change offers no independent physical validation.

## Repeat the component checks

Compile the Studio sources and both Java checks from the studio/test directory against the qualified Core jar, with JDK 21. Run from the source root with the compiled classes and Core on the class path. Give each check a fresh output directory.

```sh
java -Djava.awt.headless=true -cp "$CLASSPATH" org.gastronomica.studio.ScoreTracksCheck "$OUT/Tracks"
java -Djava.awt.headless=true -cp "$CLASSPATH" org.gastronomica.studio.SciencePanelCheck "$OUT/Science"
```

The checks dispatch Swing events, inspect tooltips and pending-result behaviour, exercise same-tick selection and produce inspection images. The panel check covers 32 source and mode pairs, repeated rendering, state preservation, analytical chord widths and three output heights. These headless checks complement live interaction and export qualification.
