# Into the Pan · a guided tour

This is a synthetic experiment. It asks whether material can pass through a supported outlet onto the same finite plate, move under gravity and retain a different state after cooling. It has no measured butter formulation, free contact line or physical validation.

## First five minutes

1. Open **PanLab**. It calculates a short **Open outlet** pair and parks at the final observation. Press **Play** to start from zero at 12× recorded time. A is sealed. B can supply the film only along the guide. Both use the same bath programme. The plate has its own calculated temperature.
2. Pick **Temperature**, choose Y and move the section slider left. Whole *reference* layers are hidden. The rear half reveals the actual deformed faces. Choose **All**, then **Film solid**. Look for changing phase shares in the film as the bath cools.
3. Click an element to probe the corresponding IDs on both sides. The outline follows visible fragments. A body ID tracks a material cell. A film ID tracks a fixed plate column whose contents may change. Drag to orbit, Shift-drag to pan and scroll to zoom. **Reset view** restores the camera. Use Space to play, Alt + left or right to step time and Alt + up or down to step the ID. Hover over the mint ledger for additional measurements.
4. Select **Reverse tilt** and **Calculate pair**. Look at **Film depth**. Pause before the end, change **Tilt °** and click **Branch B here**. This resumes *A* from its exact saved state at the playhead, then changes the tilt in B. Other draft settings are ignored for a branch. **Tilt**, **Reverse tilt** and **Cool** support this operation. **Parent** swaps the last two pairs. Save any pair you want to retain.
5. **Open** an editable `.gpan` to calculate a fresh pair. **Inputs** saves the displayed pair's calculation settings, **Save record** saves a full `.gplate`, **CSV** exports both histories and **Cells** exports the paused body and film cells. Choose new filenames. To view a shot, open its matching calculation, then choose **Camera** and the corresponding `.mshot`. **Inspect** returns to the numerical pair. Save and branch on numerical data, never a camera frame.

The bottom row configures a fresh calculation. Body is the number of elements per axis (≥ 2). Film is the number of columns per axis (multiples of four from eight). Seconds and Steps set the span and observation intervals. Internal timesteps can be much shorter. A new bath or inclination applies *after* the selected record. Bath inputs are 10–55 °C. Tilt is −5° to +5° from horizontal and positive goes downhill toward +x, rightwards in the reset view. The initial state at time zero precedes any tilt. Costs increase with both grids and recording length. Cancel leaves the prior result intact. The small default grids favour investigation over convergence.

## Read the image

The 80 × 40 mm plate has a 5 mm reference grid. Its seam marks x = 20 mm. The specimen starts as a 20 mm cube. The guide fixes x and y on its outlet face, allowing vertical motion. The receiving columns cover only the adjoining 40 × 40 mm surface. A hatched patch marks excluded cells in Obstacle B. No obstacle height is inferred. No geodesic paths or individual trajectories are encoded.

The orthographic camera rotates the entire numerical frame using the recorded gravity direction. There is no vertical exaggeration. Q1 element faces are drawn by connecting corners to the face centre in four flat triangles per face. This approximates any local bilinear curvature. The renderer draws the exposed column tops and side steps at calculated heights. At normal scales these can be thinner than one pixel. Heights below 1 µm are hidden optically, while all inventory, including traces, is retained in calculations and the cell export. Apparent edges at that threshold are resolution-sensitive.

**Material** uses illustrative lighting, a subtle footprint accent, warm specimen colour varying with retained melt, amber film colour depending on depth and lighter film colour with increasing frozen share. These are visual encodings only. **Raw mesh** outlines elements and film columns. Quantitative fields use unlit cell colours with edge accents. The shared ramp is piecewise linear in sRGB through `#392469 #305e9b #008d9b #55b781 #e4d363 #fff4bf`. The legend saturates at its displayed endpoints. Other regions stay in illustrative colour. Temperature also colours the entire lumped plate. Read precise values through the probe or CSV.

| ID | Field | Interpretation |
|---|---|---|
| 0 | Material | Illustrative shading |
| 1 | Temperature | °C in body, plate and film |
| 2 | Retained melt | % of initial active mass in the body cell |
| 3 | Compression | Axial stress diagnostic in Pa, distinct from pore pressure |
| 4 | Volume | Cell volume as % of its original value |
| 5 | Raw mesh | Computational geometry and plate columns |
| 6 | Axial set | 100 times logarithmic set p. Positive shortens the unloaded vertical axis |
| 7 | Stiffness | Synthetic modulus μ in Pa |
| 8 | Withdrawn | % of the cell's initial active mass transferred out |
| 9 | Contact | Basal footprint as % of the original basal cell area, regardless of heat-transfer law |
| 10 | Film depth | Total column height in µm, including immobilised material |
| 11 | Lower origin | % of column mass from below 10 mm in the reference specimen, including both phases |
| 12 | Film solid | % of column depth immobilised by the phase law at common density |

The film readout includes both phases. The separate liquid readout counts mobile inventory only. Net heat is cumulative external heat including air. Balance is the energy residual. The CSV includes the separate heat and work terms. In Cells, body coordinates average the eight current corners. Film coordinates use the column midpoint. Blank entries mark undefined or inapplicable values.

## Native film and independent checks

Use a JDK 21 build of the laboratory. Commands below assume compiled classes and matching recordings named `First.gplate`, `Turn.gplate`, `Cool.gplate`, with each input taken from the identically named `.gpan`. From the folder containing this file, adjust the first three paths and use fresh output names.

```sh
classes=classes
records=recordings
shots=.
for item in First Turn Cool
do
  java -Xmx1g -Djava.awt.headless=true -cp "$classes" org.gastronomica.research.PanImageCheck "$records/$item.gplate" "$shots/$item.mshot"
done
java -Xmx1g -Djava.awt.headless=true -cp "$classes" org.gastronomica.research.PanPlate "$records/Turn.gplate" "$shots/Turn.mshot" 3840 7.6 Depth.png
bash movie.sh "$classes" "$records" "$shots" IntoThePan.mp4
```

The movie script needs FFmpeg with libx264 and ffprobe. It streams silent BGR frames directly from the native Java renderer. At 60 progressive frames/s, First has 720 frames, Turn has 600 and Cool has 600. The 32-second movie comprises three separate paired experiments. No intermediate physical states are manufactured. The colour conversion uses BT.709 primaries and matrix with sRGB transfer. System fonts and rasterisation can differ. The numerical results and shot instructions remain independent of the encoder.

A camera file begins with `PAN-SHOT-1` and the trial identifier. Each subsequent row gives presentation seconds, requested physical seconds, yaw and elevation in degrees, zoom, horizontal and vertical shift as viewport fractions, field ID, section axis (X = 0), percent kept, arm (A = 0, B = 1, both = 2) and a caption. Lines beginning with # are comments. Use increasing presentation times starting at zero. Camera parameters ease between keys, with whole-layer clipping on the same section axis. The renderer uses the last key's field, arm and title until the next. Edit captions to match any changed physical inputs.

Physical time is mapped linearly between keys, with reversals and holds allowed. Each displayed state is the last available observation at or before that time within floating-point rounding. The progress line tracks the held physical observation, with an intervention tick. PanImageCheck checks every 60 Hz sample at reduced display resolution, including the exact scientific checkpoint bytes, an independently located observation index, exposed volume and the framing of all specimen nodes and visible film columns. It also compares an exact repeated image after a seek in the same process. Use PanPlate for publication-size stills. No video frame can replace a scientific restart.
