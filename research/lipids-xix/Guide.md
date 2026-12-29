# Into the frying pan · A first experiment

Install a **JDK 21** with both `java` and `javac` on your path. Extract the complete laboratory, keeping its folders together. From the extracted folder run `sh Explore.command` on macOS or `Explore.cmd` on Windows. The standalone lab calculates **Direct** on launch. Wait for **Ready**. No experiment files are saved automatically.

## What keeps changing after the heater stops?

1. Choose **Close** for a close-up and **Temperature** for a heat map. Press **Play**. The synthetic 20 mm cube starts at 15 °C on a level 49 °C base. The central zone absorbs 32 W for 180 seconds.
2. Pause and move the slider to **180 s**. Power has just switched off. Read the base centre temperature and film volume. Seek to **360 s**. Although the base cools, the film grows from about **0.100 to 0.336 mL** in this calculation. Try **Above** and **Depth** to see where the liquid accumulated.
3. Select **Closed** in **TRIAL**, press **Run**, then tick **Pair**. The current trial is on the left, the preceding one on the right. Compare at 360 s. The sealed control can reach a high **Transition** value with zero release. A material can change phase and still retain liquid.
4. Click an element or a film patch on the left. **History** lists its readings by second. **Centre** in the sidebar selects the innermost metal ring.

The [Direct study](Direct.md) explains why this result depends on the prescribed access law, boundary and grid. This is a synthetic experiment. It cannot predict commercial butter melting in a pan.

## Choose a question

The [lab folder](lab/) contains the editable `*.hob` plans. Select a preset and press **Run**, or use **Open** on its file.

| Presets | What to compare |
|---|---|
| [Direct](lab/Direct.hob), [Closed](lab/Closed.hob) · FLOOR | Heat exchange directly with radial metal cells. The receiving film is confined to a 60 mm square. No flow under the specimen or wetting law. |
| [Release](lab/Release.hob), [Retain](lab/Retain.hob) · TILE | A separate insert adds heat capacity and thermal resistance. Four outer edges can release material in Release. |
| Centre, Ring · EMPTY | Central versus annular heating. The wall has a single temperature. |
| Column, Warmer, Residual, Matched · COLUMN | A fixed layered disk under different starting temperatures and heating histories. Residual uses stored heat alone. The model covers heating only. |
| Level, Olive, Canola, Safflower, [Reverse](lab/Reverse.hob) · OIL | Gravity-driven film with viscosity set by local metal temperature. Reverse changes tilt at 30 s. No oil heat feedback or wetting law. |

## Look around and read the fields

Drag to orbit, Shift-drag to pan and scroll to zoom. With the view focused, use arrow keys to orbit, **−** and **=** to zoom, **Home** to reset and **Space** to play or pause. Try **Low**, **Below** and **Section**. The central section requires an even body grid for FLOOR and TILE.

**Culinary** has illustrative lighting and finishes. **Temperature** runs from dark blue through teal and yellow to red (10–80 °C). The other maps run from dark blue through teal to orange. **Transition** spans 0–1 and means a thermal index in COLUMN or the active spectrum in the synthetic body. Neither measures escaped mass. **Depth** spans 0–1 mm and **Viscosity** spans 12–48 mPa·s. Colours saturate at the endpoints. Use numerical probes for values. Paired views offer fields shared by both trials with matching legend meanings.

The chart shows base centre temperature over time in jade for current and gold for previous. Click it to seek. The shorter history holds its last observation. Check each view's timestamp. Playback speed changes viewing time only. Each displayed state comes from a recorded whole second.

## Try another history

- **Edit** changes the current trial. Double-click table cells. Enter increasing **cumulative end seconds**, absorbed watts and heating zone. Tilt applies only to OIL. **OK** recalculates from the start. **Advanced** exposes the complete HOB1 text.
- For a controlled comparison, run **Reverse**, seek to **30 s**, choose **Branch** and keep 70 W at Centre with **+2.5°** instead of reversing. For a heater intervention, **Power off** sets zero watts and **Restore** brings back the current setting. Confirm to replace the remaining schedule with one stage. Compare both histories at 60 s. The parent remains the previous run.
- **Cancel** stops an active calculation. If a trial exceeds a supported range or resource limit, read the status line and revise the settings. Completed histories survive a rejected run. Save important runs separately before opening more.

## Keep the experiment and camera

Use a fresh filename for each output. **Save** writes a `.pan` journal. **Open** verifies it by recalculation. **Inputs** writes a `.hob` plan for a fresh calculation. **CSV** exports numerical summaries. Save both sides of a comparison individually while each is current.

Run **Release** and **Open** [Inspect.mshot](lab/Inspect.mshot) to preview the supplied insert sequence. **Camera** edits keyframes. Each row specifies frame, recorded second, yaw, pitch, distance, aim x/y/z, section flag, field and caption. Angles use degrees and distances use millimetres. Start at frame zero and increase frame numbers. **OK** applies and previews. **Save shot** writes the applied `.mshot` separately. Keep it with its matching history. A shot uses a 60 fps presentation clock and can interpolate camera motion. It never invents intermediate material states.
