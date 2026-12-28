# Studio Materials Preview · the pan in Kitchen

The pan can receive a spatial stroke directly in **Kitchen**. The separate **Plan & probe** view remains available. Both use the same `Session.stroke` command, shared clock and Core pan sheet. See [Bed.md](Bed.md) for the motion model and [SpatialRecord.md](SpatialRecord.md) for persistence.

## Try a preparation

1. In **Bowl**, add 80 g of egg at 20 °C. Select **Stir**, advance ten seconds and stop stirring. Bowl mixing is still a bulk operation.
2. Under **Move & inspect**, transfer to **Pan**. Save here for a bulk control. Set the pan boundary to 145 °C. The boundary is prescribed, with no vessel warm-up.
3. Choose **Spread** above the kitchen to project that batch onto the 37-parcel, four-depth-cell model and frame the cookware. This changes the representation. Alternatively **Spread & inspect 37 × 4** in the side panel opens the plan as well. The projection requires one eligible wet mixture and enforces Core's admission checks.
4. Advance time as desired. **Spatula** pauses the shared clock and locks a steep pan view. Drag with the primary button, without keyboard modifiers. Place both endpoints inside the dashed 100 mm radius and draw at least 5 mm. The leading edge follows the straight segment between the endpoints. The green band previews the sweep. While drawing, **Esc** cancels and puts the tool down. Releasing outside the ring also cancels.
5. A valid release advances **all stations by exactly one simulated second**. The status shows how many parcels the blade touched and the peak gap during the step. Even an accepted stroke that misses the food consumes this interval. No continuing sweep follows the mouse. Repeat, switch to **Mesh** to see the numerical parcels, or choose **Inspect** to probe depth cells or work in plan.
6. Choose **Spatula** again or press **Esc** to keep the close-up and return to camera controls. **Reset** restores the full kitchen. **Run** also puts the tool down. For resting, move the whole sheet to the empty board. The pan tool is unavailable there. Save to a new kitchen file and export the action record to reproduce the test independently.

## What the pointer means

The tip is the centre of the blade's leading edge. The translucent 64 × 38 mm footprint and handle indicate heading and size. They are guides projected onto the pan floor. The user does not select a height, probe a free surface or apply a measured force. The solver prescribes 0.9 s of horizontal travel followed by 0.1 s of clearance. It samples the tool at 100 Hz and advances heat at 10 Hz. A cursor press or motion submits no solver input. No graphics frame or wall time determines the stroke duration, speed profile or contact state.

The input frame has origin at pan centre, x to the right and z toward the user, in millimetres. The fixed camera has zero yaw and pitch θ = 66°. For logical viewport width w and height h, f = 2.04 min(w,h), D = 580 + 24 sin θ in mm. The Metal camera looks 24 mm above the plane from a distance of 580 mm. With logical pointer coordinates relative to the centre divided by f denoted u and v (positive down), the ray intersects the pan plane at

```text
Metal       z = (v D − 24 cos θ) / (sin θ + v cos θ)
            x = u (D − z cos θ)
Software    z = v D / sin θ
            x = u D
```

Software uses an inclined orthographic projection. Both invert the physical plane independently of parcel tessellation, lighting, alpha blending and IDs. The three Metal tiers share the same logical camera. Their pixel buffers may round to different sizes. Software and Metal display different projections. Rounding a desired endpoint to the nearest screen pixel gives slightly different physical coordinates on each projection and window size. For an exact repeat, open the exported TSV or the saved kitchen. Repeating the pointer movement manually is approximate.

The tool rejects a stale kitchen revision, changed station, unsupported location, running clock, resized viewport, invalid endpoint or short stroke. Camera reset, wheel input, losing focus, switching views, mesh changes and backend changes cancel the pending gesture. Only a committed action is saved. A kitchen reopens paused with no pending pointer movement. Display settings and camera pose are local to the view. The numerical mesh and its illustrative reconstructed surface are alternate views of the same reading. Mesh display never changes physics.

## Interaction verification

After building in a fresh output directory with `studio/build.sh`, set `out` to that absolute directory. Use JDK 21 in a graphical session. The following runs exercise the built JARs in two JVMs. The first command requires a new `direct` directory name.

```sh
java -Xmx768m -Dapple.awt.UIElement=true -cp "$out/input/*:$out/test" \
  org.gastronomica.studio.DirectCheck create "$out/direct"
java -Xmx768m -Dapple.awt.UIElement=true -cp "$out/input/*:$out/test" \
  org.gastronomica.studio.DirectCheck resume "$out/direct"
```

The harness drives real Swing controls and dispatches pointer events to the displayed room. It captures the root pane including the actual rendered frame. It does not drive an external user's mouse. The harness exercises available backends. Check the device line for Metal availability.

- The **Early** and **Late** series start independently from the same saved admission with a second water batch in Bowl. They branch after 6 and 100 seconds in Pan. **Before** records the common state. **Still** advances one second undisturbed. **Preview** shows a proposed stroke before committing. **Sweep** shows the matching one-second intervention. **Parcels** switches to Mesh. **Kitchen** puts the tool down. The camera and lighting stay fixed within each comparison. Compare Still against Sweep for the effect of intervention.
- Each tier projects 32 points on the 100 mm circle through the actual renderer camera and compares the logical cursor position, allowing 1.2 logical pixels including integer pointer rounding. The requested endpoints (−83, 10) and (83, −6) mm must map within 0.65 mm at the test viewport. Exact values appear in the `stroke` row at kitchen second 110. Each saved result must match a separate direct Session call using the exported endpoints, byte for byte. The Metal tiers also have to agree with one another for identical logical pointer events with different numbers of intermediate drag samples.
- **Rejected** must match **EarlyBefore** byte for byte after cancelled gestures, view changes, clock toggles with no elapsed ticks and ordinary orbit input. The second JVM restores binary and text records independently, performs another stroke, transfers to the board and advances ten seconds. Both subsequent histories must match exactly. An attempted board intervention must leave each unchanged.

These checks establish a user-input path and deterministic continuation. They do not measure real utensil forces, validate the appearance of cooked food or assess food safety.
