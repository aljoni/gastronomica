# Cooking with the spatial pan

**Studio 0.1.5 preview · local Apple Silicon trial**

[Direct in-room spatula](Direct.md) · [Reconstructed surface and raw Mesh](Materials.md)

## A first experiment with the inspection plan

1. Start an empty kitchen. Select the **Bowl** and add 80 g of Egg at 20 °C. This is a homogeneous whole egg input. Click **Stir**, advance ten seconds and stop stirring. The operation records a bulk treatment. The model has no shell, resolved whisk or introduced air.
2. Open **Move & inspect**, choose **Pan** and click **Move entire batch**. Under **Prepare**, set the pan boundary to 145 °C and apply. Save a copy here if you want to retain a bulk control.
3. Click **Spread** in the kitchen or **Spread & inspect 37 × 4**. This changes the model and records the projection. You can also begin in the pan with another compatible wet batch. One sheet is supported. It occupies a station in place of its bulk batch.
4. Use **+10 s** or **Run**. Try a first intervention after 30 s and another branch at 100 s. In the plan, **Spatula** pauses the whole kitchen. Drag the centre of the leading edge across the preparation, inside the dashed ring. Release to apply one straight sweep and advance **one second at every station**. A click alone has no effect. Direction, timing and endpoints matter. A stroke can miss entirely.
5. Use **Probe** to select a parcel. The upper map shows its current top face among its neighbours. The table samples all four cells from top to base. Each row has the same display height. The total depth, vertical gap and connected group appear above. The rows follow the same parcel ID after movement. Overlapping projections select the highest top, with later IDs winning ties.
6. **Kitchen** and **Approach** return to the natural view. **Inspect** reopens the tool. Choose **To board** to rest with the same internal state at 20 °C. The destination needs to be empty with stirring off. Use **To pan** to reheat. **Stations** shows the event history. **Save As** keeps branches separate. **Export** writes a TSV for **Open** and **Verify**.

Save immediately before a stroke and use **Save As** for the intervention branch.

## What the pictures mean

The spatula plan is a finite set of moving parcels with four depth cells apiece. Each drawn hexagon has the measured-in-model area of its column. Centres, orientation, gap, cell ordering, computed depth and surface properties come from the same Core reading in the kitchen, tools and replay. Contact and collisions use reduced pitch-based rules. Display polygons may overlap or leave gaps. A visible edge is a discretisation boundary. It cannot diagnose real separation, cracks or curds. The plan shows a 106 mm working radius with an inner 100 mm stroke limit. The surrounding skillet rim and handle are illustrative. The dragged blade shows the proposed 64 × 38 mm ramp and handle, with copper and steel as display materials. The terminal state is read only after the blade has cleared. Peak lift and engagement cover the stroke, while the settled endpoint can have zero gap.

In the inspection plan, colour in Appearance follows a warm optical palette weighted by local lipid and protein fractions, lightening with setting and darkening with the computed browning indicator. No pigment or opacity was measured. Metal Standard and Fine use the moisture and setting dependence of the earlier [scrambling finish](../stir/film/Coating.metal) with a bounded, quantised wet sheen. Software and Light use cheaper shading. The previous cinematic kernel blended parcel elevations and suggested folds, bubbles and creases. The optional Mesh displays raw columns. The ordinary kitchen uses a separate bounded optical reconstruction described in Materials.md. Bulk markers in the natural pan and bowl use a related illustrative tint for wet mixtures. Neither gloss nor colour feeds back into Core.

Scientific fields use the same fixed palette for 0–160 °C and 0–100% fractions or indices. The palette saturates at its ends. Read the numeric values for extremes. Grey and a dash mark unavailable protein or starch fields. Brown is a reaction-product index. Contact is the previous second's mean over thermal updates. Group labels are graph representatives and may change. A count of broken links is not a count of curds. The tool prescribes kinematics. There is no measured blade force, impulse or mechanical work result. A full material safety, texture or flavour assessment is outside the model.

## Recording and limits

See [the Core bed study](Bed.md) and [the save protocol](SpatialRecord.md). The pan uses 37 columns × 4 layers, thermal calculations at 10 Hz and blade motion at 100 Hz. A draw cannot switch them. The 1 Hz kitchen can run behind wall time. Capturing a new path on a differently sized window may select slightly different millimetre coordinates. Replay consumes the stored coordinates directly. Changing graphics or inspecting a parcel never adds a stroke.

The two tin settings remain experimental. For 30 g at 30 °C exposed to 200 °C for 840 s, the original maximal differences between selectable grids were 19.072 K across common depth and 5.757 mm height in separate specimens. In an additional six-grid, four-rate check, holding 32 Hz fixed gave these results.

| Depth cells | Flour 10 g, water 20 g · height mm | Bottom cell °C | Egg 15 g, water 15 g · height mm | Bottom cell °C |
|---:|---:|---:|---:|---:|
| 12 | 17.67 | 99.4 | 29.38 | 98.1 |
| 18 | 16.03 | 139.2 | 33.33 | 98.6 |
| 24 | 15.26 | 147.8 | 36.55 | 148.5 |
| 36 | 14.47 | 145.0 | 37.52 | 148.7 |
| 48 | 14.02 | 142.9 | 36.65 | 147.4 |
| 72 | 13.51 | 140.4 | 35.39 | 147.1 |

A marked transition coincides with loss of liquid in the cell touching the metal. In the flour case its liquid fraction on a liquid-plus-dry basis falls from 35.5% to 6.1% between 12 and 18 cells. In the egg case it falls from 50.4% to 3.2% between 18 and 24. These cells cover different physical depths. The pore fraction in this first layer exceeds 96% even on the 12-cell grids, straining the dispersed-pore approximation. The apparent hot layer occupies several millimetres. Neither a drying front location nor convergence is established. At 72 cells the 16 to 32 Hz change still gives a 0.465 K common-depth difference for the egg case. Further work should separate intercell vapour escape, evolving conduction distance, phase constraints and the volume law. No production defaults were retuned.

## Reproduce from source

Follow [the build guide](README.md). With the same out and app variables in a new build, use a fresh destination on a graphical desktop. The two SweepCheck invocations create and resume an experiment in distinct JVMs. Test code is outside the application.

~~~sh
cp="$app/Contents/app/*:$out/test"
prefix=org.gastronomica.studio
java -Xmx512m -cp "$cp" "$prefix.SweepCheck" create "$out/sweep"
java -Xmx512m -cp "$cp" "$prefix.SweepCheck" resume "$out/sweep"
java -Xmx512m -cp "$cp" "$prefix.BedCheck" > "$out/bed.csv"
java -Xmx512m -cp "$cp" "$prefix.BedCheck" --limits > "$out/limits.csv"
java -Xmx512m -cp "$cp" "$prefix.TinSweep" > "$out/tin.csv"
~~~

The final two studies are sensitivity probes. TinSweep reports adjacent-grid and adjacent-rate comparisons at fixed rate and fixed mesh respectively. NaN means there was no preceding configuration. Run the thermal balance and source tests separately. Exact UI-generated coordinates can depend on desktop sizing. Reopen the supplied TSV to recover its exact trajectory.
