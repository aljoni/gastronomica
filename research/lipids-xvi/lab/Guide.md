# Beneath the Surface · Field guide

A liquid can be under a body without carrying its weight. Start with **Pulse**. There are two 2 mm wide rails beyond a fully flooded 20 × 20 mm strip. The upper body moves vertically. Its weight and a spring oppose opening. The central liquid never dries out. The rails transmit force only. All values are synthetic.

## Five minutes in the instrument

1. Use **Play**, pause and drag the long time slider. 20 ticks equal one simulated second. Choose ¼× through 12× for approximate playback. Arrow keys on the sliders move the probe or the clock. The label below the view always describes the current run.
2. Choose **BELOW** then **PRESSURE**. At tick 0 both the rails and the liquid carry force. Tick 40 raises the inlet pressure. At tick 240 the pressure supply stops. Notice where the pressure is highest as the body comes down. Blue rails carry no reaction. Amber denotes a positive calculated reaction, independent of film colour.
3. Choose **Keep feed** on Pulse. This restores the complete state at tick 240 and continues with the left port at 600 Pa. Both bases cool from 48 to 15 °C. The previous run is on the right. Seek to tick 300. Compare the liquid force, rail force, lift above the stops and lid temperature. Uncheck Previous for larger text. It links equal rig and duration only. Save each journal separately before replacing it. Quick fork requires the original Pulse inputs.
4. Select **HEAT** for liquid temperature or **FLUX** for the instantaneous heat entering from the base. Negative values indicate energy leaving to the base. **RATE** shows the average of the two neighbouring volume rates, positive to the right. **HEIGHT** gives the gap, including the stop. **ORIGIN** gives left feed by mass. A diffuse edge can be numerical. Local attribution has no error guarantee. White marks the selected axial cell. Axes refer to the strip even when tilted.
5. Open Reverse.slit for motion reversal. In **SECTION** the front rail and front part of the lid are omitted. **OUTSIDE** restores them. Drag to turn and scroll to zoom, or Reset view to restore framing. The screen projects a 1D state uniformly across the width. There is no calculation of side leakage, optical transmission, melting or real butter.

## Editing

**Experiment** starts over with the displayed text. **Branch** requires the exact same initial apparatus, integration and interventions before the cursor. End ticks are exclusive. Tick 240 uses the state after the first 240 intervals and the next intervention's instantaneous rates. At the terminal tick the final drive remains selected. To change conditions within a stage, split it at the current tick and keep the earlier row unchanged. A rejected or cancelled calculation leaves the last completed journal available.

    SLIT1    cells   stop_m   added_depth_at_right_m   viscosity_at_20_Pa_s   slope_per_K   initial_lift_m   steps_per_tick
    end_tick    left_Pa    right_Pa    downhill_degrees    belt_m/s    added_normal_N    base_degC    FREE

Use a numerical normal speed in m/s instead of FREE for actuator control, positive for opening. Zero holds the gap and assigns the constraint force to the actuator even at zero lift. FREE assigns residual normal load at zero lift to the rails. The numerical domain is in Clearance.java. Increase steps per tick for high flows. Counts are independent of screen resolution. Quasi-static changes of orientation resolve projected forces only. The ports always communicate with external liquid at 20 °C. A zero pressure is gauge zero, never an instruction to empty or seal the port.

**Save** writes a new .gap with inputs and all restart states in binary64. **Open** verifies checksum and recalculates the record before acceptance. Preserve the extension. **Inputs** exports a .slit for editing. **Balance** and **Slices** create separate CSV files. Only .gap can restart. Do not interrupt a file transfer. If interrupted, run the verified calculation again to a new file. Trial settings and camera projects should travel together.

## Camera and image semantics

**Shot** edits frame, observation tick, mode, field, yaw and elevation in degrees, zoom, zero-based slice, then caption. **Save shot** stores a .mshot. Open it after the matching journal. A camera file is reusable and does not authenticate the chosen experiment. Preserve the complete set and check hashes. The preview requests every third 60 fps frame. Consecutive keys define half-open intervals. The physical state is the floor of the requested observation tick. Only camera settings interpolate linearly within one view. A changed view cuts. Captions, probes and fields hold. The end key is exclusive.

The chart uses cell averages, with the labelled range expanded when necessary. Colour saturates at the printed scale ends. Cool colours use 273468, 24699a, 159eaf, 5bdbc5, fbf2bb. Thermal colours use 34497b, 795083, c76268, f79d64, ffedb0. Interpolate in sRGB between equally spaced stops. Tops are diagnostic colours, side shading and hardware gradients illustrative. Selected grid lines are guides. The gap and rails are magnified vertically 22× in perspective-free sections and exteriors. The fixed lid and base thicknesses are illustrative. Camera fit can crop at large zoom or unusually wide clearances. Underside is a transparent diagnostic projection with no optical model.

## Reproduce in a fresh extracted directory

Use a JDK 21 with desktop modules. Open a terminal in the extracted folder. On Windows use the supplied Explore.cmd to start the laboratory. For POSIX systems use the following commands.

```sh
shasum -a 256 -c SHA256SUMS
mkdir classes records
javac --release 21 -encoding UTF-8 -d classes source/*.java
q=org.gastronomica.research
java -cp classes "$q.GapChecks"
java -Xmx1g -Djava.awt.headless=true -cp classes "$q.GapDeskTest" check
for n in Pulse Reverse Keep; do
  java -Xmx1g -cp classes "$q.GapRun" "$n.slit" "$n"
  cp "$n/history.gap" "records/$n.gap"
done
java -Xmx1g -Djava.awt.headless=true -cp classes "$q.GapPlate" records/Pulse.gap Pulse.mshot 3840 601 Pressure.png
bash movie.sh classes records . Beneath.mp4
```

Movie export additionally needs FFmpeg with libx264 and ffprobe, supplied independently. Playback speed, pixel size and observation cadence are distinct. Fonts, codecs, rasterisation and floating point functions can vary by system. The strict same-build checkpoint check refuses even small byte changes. Use input text to recalculate on a different platform. Compare observables and disclose differences.
