# Gastronomica Studio · Digital Culinary Workstation

Kitchen and Arrangement · Studio 0.2.0-alpha and 0.3.0-alpha

## Try two timings

1. Start the application and choose **Arrangement**, then **Demo**. Or launch with `--demo`. The built-in example opens in its own window. Your Kitchen stays paused.
2. Press **Play**. The upper strip is the presentation. Its shaded intervals hold the physical clock. The lower ruler always uses simulated seconds. Toggle **Show** to **Sim** for uniform progression without presentation holds. Speed changes the preview rate only.
3. Select **A / B** and **Measurements**. In the lower ruler seek to 51 s, 62 s and 100 s. A receives 20 g of double cream at 6 °C at 62 s. B receives the same addition at 51 s. **Changes** lists the input differences. Both start with 100 g of egg at 20 °C, a 145 °C prescribed pan and a 33 × 33 mobile layer. Three one-second sweeps begin at 50, 51 and 72 s.
4. Drag the gold 20 g key to 60 s, or set Simulated second in **Event** and click **Apply**. Inspect the recalculated traces. Undo to recover the supplied timings. The markers are your notes and stay where you put them. **Save As** writes a separate project.
5. Open **Examples/Tin-section.dcw** from Arrangement. Play through show seconds 5–11. The physical time stays at 100 s. Compare the base and top temperatures with the chart. A plane crosses a circular stack with 12 computed depth layers. Lateral uniformity is assumed.
6. Drag a green diamond on **Views** within the hold. Double-click an empty part of that rail for another scientific key. Choose a source and field, add a short note, and press **Apply**. The offset is in show seconds relative to the key's simulated second. Fade zero means a cut. The start and end of a slice run from 0 to 1. Views may switch through a dark midpoint to keep numbers legible. A view edit never advances the experiment.

## Record, edit and direct

- Work normally in Kitchen using Full recording. **Arrangement** copies the recording, including unsaved actions. **Open** in Arrangement accepts trusted Full .gstudio and .tsv files and .dcw projects. An empty kitchen starts with 120 s of editable time. Use **Length** to extend it. Extended checkpoints retain no full journal.
- Click a lane's +, or choose an operation in the inspector and **+ New**. Draft fields take effect on Apply or Add. Use the right button on keys for alternatives. Copy, disable, reorder tied interventions, or undo and redo. A red conflict means downstream results are unavailable. Fix the input or undo before saving.
- Pin A as B before changing inputs. Use **Swap** to work on the other score. Both monitors share A's camera and presentation. The first experiment ends independently of the other. Inspect matching physical seconds. A minus B is a predicted difference.
- Drag the lower ruler to seek. Shift-drag for a range, toggle **Loop**, and choose a snapping interval. The end of a loop is excluded. Use the divider handles to enlarge the viewer or tracks. **Plots** chooses quantities. **Measurements** gives values at the current tick.
- **Kitchen ↗** creates an independent editable recording through the selected whole tick. Add more interventions in Kitchen, then open a new arrangement from it. Keep the parent project for its original future actions, timing and cameras. There is no automatic merge of these tracks into the new performance.
- Choose a viewpoint, drag to orbit, Shift-drag to track, scroll to dolly and Option or Alt-scroll to change lens. **Key pose** records the current view. Double-click to return to programmed camera motion. Use a matched dolly pair for a constant apparent target size. **Clean** hides the blade, labels and scientific graphics. **Expand** enlarges the monitor.
- Use **Render** to export the programmed A camera with or without its annotations. A free preview pose must be keyed first. Confirm presentation range and choose a new path. PNG needs no external encoder. Video requires local FFmpeg with libx264. The export is silent. Check disk capacity first.
- In Kitchen choose **Arrangement** (⌘J on Mac). In Arrangement, use Command on Mac or Ctrl on Windows and Linux with S, Shift+S, O, Z, Shift+Z, Return/Enter, K, D or E for save, save as, open, undo, redo, play, pose, duplicate or export. Option (Mac) or Alt with the left and right arrows jumps between event times. Text fields and buttons can take keyboard focus. In Kitchen and Replay, use the labelled controls outside macOS.
- In the 0.2.0-alpha and 0.3.0-alpha Arrangement guides, “measured model fields” refers to calculated fields. **Measurements** samples the simulation. It does not read a physical instrument.

## Interpretation and scope

The two egg runs predict 91.30 °C and 92.13 °C mean temperature at 100 s. Changing the time of incorporation changes thermal and compositional history. It does not isolate a fat effect. No measured observations are included. Materials and optics are illustrative. The numerical model has neither resolved three-dimensional curds nor physically verified texture. This software is unsuitable for food safety or consumption decisions.

| Capability | Supported boundary |
|---|---|
| Editing | One editable score plus a pinned comparison, 80 undo entries per open window. Conflict repair is manual. Unsaved drafts, undo and monitor overrides are session state. |
| Automation | Existing material and transfer rules. Whole seconds, holds and degree-rounded thermal ramps. A sweep occupies one tick. No invented sub-tick mechanical samples. |
| Playback | Whole-tick food states, interpolated recorded tool pose, arbitrary show sampling, 0.05–64× time keys and scripted holds. Live preview can slow under load. |
| Inspection | Station mass, water, temperature, setting and emulsion where available, Flow cell probe, kitchen energy and residuals, conditional tin measurements. One shared recorded probe. |
| Graphics | Keyed views and cuts, scheduled scientific fields, labels and probe positions. Flow is depth-averaged. Sheet sections use parcel columns. Tin is one-dimensional. No inferred local heat flux, vapour plume, flow vectors or unmeasured gradients. |
| Export | Single A monitor, 16∶9 PNG or H.264 where available. Preview quality is independent of solver configuration. No final compositor or sound editor. |
| Persistence | Versioned DCW instructions and checks. Imported files remain separate. No guarantee across changed model versions, architectures, GPU drivers or fonts. Use Save As to compare branches. |

See **ScoreRun.md** for physical interpretation, **ScoreTracks.md** for editing and field definitions, **Camera-and-render.md** for camera and export details and **Replay.md** for the original Full viewer.
