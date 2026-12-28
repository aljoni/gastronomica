# Gastronomica Studio · Full recording replay

Open the Kitchen in the Digital Culinary Workstation. Keep earlier installations and use Save As for your own variations. Shortcuts shown with ⌘ are for macOS. Use the labelled controls on other platforms.

## Try the cream decision

1. Choose **Open** and select **Examples/Cream.tsv** next to this app, or open a trusted Full .gstudio kitchen. Opening restores its final state, paused.
2. Choose **Replay** or press **⌘R**. Playback starts at the beginning at 1×. Try 4× to get to the pan intervention quickly, then 0.5× to follow the blade.
3. In **Events**, select **Add 20 g double cream** at 00:00:51. This lands **before** the pour, exactly where Fork ends. Choose **After** to see the refrigerated addition, before the next stroke at the same second. You can do this in either direction.
4. Select **Before** again and choose **Branch here** to make a different decision. You get an independent, paused, editable kitchen. Save it with a new name. The original returns in its own window with its unsaved changes intact. A branch contains the actions up to your decision. It does not execute the rest of the original for you.
5. For the matched run without cream, open **Examples/Control.tsv** and replay it. To return without branching, use **Return to original** or close the replay window. The original stays paused.

## Watch and inspect

- Start from saved or unsaved Full mode after any recorded operation. The editor pauses at a complete kitchen tick. No temporary save is required.
- **Play / Pause** or **⌘Return** controls playback. **Restart** or **⌘R** starts again. Target speeds span 0.25× to 8×. At 1×, three simulated minutes take about three minutes on a sufficiently fast machine, irrespective of how long you paused to think.
- Click or drag the timeline to a whole simulated second, or step by one second. Gold markers indicate actions. Clock seeks include instantaneous actions at that second, with a stroke starting then still to come. **Before / After** isolates a particular event in recorded order. After a stroke advances one second and excludes any later actions there. Pressing Play resumes the recorded sequence.
- Drag to orbit, Shift-drag to pan, scroll to zoom. Use **Approach**, **Top**, **Reset**, **Labels**, **Mesh**, **Readings**, **Inspect** or **Stations** where available. Choose the station to follow. A detailed modal report pauses playback. Camera changes never enter the journal.
- **Verified** appears on normal completion after comparing the reconstructed kitchen, spatial state and canonical action record to the captured original. A manual stop on an individual event remains a partial inspection until you resume. A mismatch stops playback. You can always return to the untouched editor.

## What you see

Recorded actions use the existing Studio 0.1.7 numerical format and unchanged Core. Adjacent advances are coalesced. Wall-clock pauses, discarded pointer previews and camera paths are absent. Several instantaneous actions can share a second. The event list shows their order. Hover over a stroke for recorded endpoints in millimetres. The compact list rounds the coordinates for readability.

A pan-plane overlay follows the straight command over 0.9 simulated seconds and fades during 0.1 seconds of clearance. Flow tracks the blade centre. Sheet tracks its leading edge. The handle and overlay are illustrative. Food geometry and readings update at completed whole seconds with the original internal solver substeps. Branching during a stroke takes the last complete state, before that stroke. Bulk stirring is a recorded on/off treatment with no recorded utensil path.

Extended saves retain current state only. They can still be opened, verified and continued. Playback and historical branching are unavailable. Full limits remain in force, including 512 interventions, 86,400 kitchen seconds and the existing 900-second spatial budgets. Complex seeks can require recomputation. Under load playback can slow down. A long system stall pauses it. The solver never trades numerical fidelity for display speed.

These are experimental model calculations. A successful replay confirms numerical reproduction within this configuration. It establishes neither physical accuracy nor food safety.
