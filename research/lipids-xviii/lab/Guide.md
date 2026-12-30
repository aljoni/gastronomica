# Breaking Contact • offline desk

**30 December 2026 · R2 · [GS-2026-003](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-003)**
The [original RATE legend](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/lab/LiftView.java#L181) rounded the upper limit to 2 × mean. The colour scale has always saturated at **1.6 × mean**. The calculation, probe values and conclusions are unchanged.

RATE compares each equal-thickness layer’s radial flow density with the depth mean. Halfway along the scale means 0.8 × mean. Read the probe for values at or beyond saturation. The display shows zero for zero outlet flow. The number after the time is the observation tick, starting at zero. One tick spans 0.05 s.

Use JDK 21. Extract the archive before opening Explore.cmd on Windows or running `sh Explore.command` in this directory on macOS or Linux. No network, build service or installed Studio required. This is experimental research. Only macOS has been exercised here.

**Watch the gold stops.** The gap is already full. A finite internal chamber starts at 100 Pa gauge. Heating a separate synthetic insert opens paths from that chamber. Try Play, pause near 3 s and switch between SECTION, PROFILE and BELOW. Pressure selects a radial ring. Heat and viscosity select depth layers, with zero nearest the base. Drag to adjust projection and use the wheel to zoom. Vertical ×72 applies only to the liquid gap and corresponding separation. Supports are schematic. Yaw rotates a reference mark on the axisymmetric base. The upper coloured half-disc is a cutaway field. The map is diagnostic with saturated endpoints, never optical prediction. Pressure runs from navy through teal to cream, heat from indigo through orange to cream. Read the numeric probe for values outside the key.

**Compare.** Reset run restores Through. Cool at 3 s creates Return with the same first 60 ticks. Tick Previous to compare equal record lengths and grids. Play through 7 s. One lid has already returned. The other stores more liquid, with the ports closing. Rewind, try Small.rig. Collection alone cannot diagnose lift. Try Clamp, Sealed, Release, Core, Rim or Servo. Cycle changes to 36 °C at 3 s and back to 60 °C at 7.5 s. A warm bath need not produce another opening. Each run keeps its predecessor until the next successful replacement. Save both for longer studies.

**Edit.** Apparatus starts a new independent run. A viscosity preset changes only the label and three viscosity values. Double-click the schedule to edit a value. Raw can add stages. Branch inherits the full earlier state, so keep the label, apparatus, substeps and every drive before the cursor unchanged. Split a stage at the desired tick first. Cancel stops computation and keeps the completed record. Progress is indicative. Use unique file names. Save writes .lift, Inputs writes .rig, Balance and Slices write CSV. Open verifies and recomputes journals before accepting them. A replay discrepancy on another runtime needs investigation. A .mshot requires the correct journal already open. Preview samples every third frame. Each key is frame at 60 fps, tick at 20 Hz, view, field, yaw and pitch in degrees, zoom, index and caption. Last key is an exclusive bound. Camera varies linearly within a mode. Physics uses the lower integer tick. Preview speed depends on repaint time.

## Text inputs and interpretation

The LIFT1 line gives label, layers, even ring count, stop m, initial gap m, initial °C, gauge Pa, chamber storage m³/Pa, normal wall conductance m/(Pa s), ALL or inner half radius CORE or outer RIM, spring N/m, lid J/K, gate latent J, base resistance m² K/W, stop bypass W/K, viscosities in Pa s at 35, 50 and 65 °C and substeps per 0.05 s. Each subsequent row ends a stage with exclusive tick, load N, counterforce N, bath °C, OPEN/CLOSED/THERMAL, FREE/STAGE and prescribed velocity m/s (zero for FREE). Positive velocity opens. STAGE reports combined constraint force, potentially downward. The fixed 10 mm radius and rigid parallel geometry apply in every trial. Do not interpret the label as an ingredient identity.

Only the three oil viscosity triplets use measurements. Through uses olive, with alternative canola and safflower inputs from Fasina & Colley (2008), Table 1, DOI 10.1080/10942910701586273, concentric cylinder slopes over 1–100 per second. Duplicate measurements, individual uncertainty unavailable here. Interpolate log viscosity in temperature. Use of a Newtonian law down to rest or above measured shear is a sensitivity study. Identical values select a synthetic constant. All other properties, including hydraulic resistance and the thermal gate, are hypothetical. Ports displays the fraction of specified wall conductance enabled, not a measured open area. The PCM fraction is a separate insert with a reversible ramp 40–55 °C. The liquid being transported remains liquid. There is no dry entry, capillary lift, gas, resolved mixing, real fat release or food safety prediction.

Balance samples the new drive at switch ticks, with accumulated energy from the previous intervals. Subtract return from gross supply to get the reported net feed. Slices separates depth means and ring pressures. A negative ring feed denotes return. The cumulative maximum gap and first event times include substeps, with −1 for unseen events. Reducing the timestep can change these times. Numerical agreement does not quantify experimental error.

## Reproduce headlessly from the extracted archive

```sh
mkdir classes
javac -encoding UTF-8 --release 21 -d classes source/*.java
java -cp classes org.gastronomica.research.LiftRun Through.rig Original
java -cp classes org.gastronomica.research.LiftRun Return.rig Fork Original/history.lift 60
java -cp classes org.gastronomica.research.LiftPlate Fork/history.lift Probe.mshot 3840 120 plate.png
java -Xmx768m -Djava.awt.headless=true -cp classes org.gastronomica.research.LiftDeskTest Test
java -Xmx768m -cp classes org.gastronomica.research.LiftChecks > sweep.csv
```

Use new output names. LiftChecks includes distinct fixed and moving reference rows after the rectangular parameter sweep. See Credits.txt for the full research branch and independent qualification.
