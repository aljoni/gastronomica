# Breaking Free · laboratory guide

**Where can liquid go when a heated block has four accessible edges?** Compare both arms at the same observation. Each starts as a synthetic 20 mm cube on a 60 mm square plate. The block can widen or narrow as a centred square. Escape requires a connected supply, an open route and sufficient head. The receiving film can move and change phase alongside the block. The model imposes the family of possible outlets. It does not predict spontaneous rupture, microscopic wetting or real butter behaviour.

## Five things to try

1. **Locate transfer.** The small opening pair ends paused. Choose **Play** to rewind and advance at 12 simulated seconds per second. For the film calculation, use **Open** and Island.gisle. Pause at 260 simulated seconds. Choose **Release** and select a bright edge column in B. For column 619, compare **Open area**, **Plate** and **Film depth**. Release counts new supply during the latest coupling step. Local depth also reflects earlier release, transport and changes in open area.
2. **Look inside.** Select **Temperature**, choose Y and reduce **Section**. The cut removes whole reference layers on both sides. X and Z retain the lower-index layers. Y retains the higher-index layers. **All** exposes the complete body. In **Material**, change **Light** to relight the same record. Drag to orbit, Shift-drag to pan and scroll to zoom. **Reset view** restores the camera and light. Click a cell to compare the same ID in both arms. Use Alt + Space for playback and Alt + left or right to step the timeline. Alt + up or down steps the ID. On a Mac use Option for Alt.
3. **Change an intervention.** Open Turn.gisle. Pause at 250 s, enter −1.5 in **Tilt °** and select **Branch B here**. This keeps A and restarts B from the exact saved A state at the playhead. The new input takes effect immediately after the chosen observation. Other draft inputs are ignored for a branch. Tilt, Reverse tilt and Cool allow branching before the final observation. **Parent** swaps the last two pairs. Save any histories you wish to keep before replacing them.
4. **Make a camera edit.** Open the original Turn experiment, choose **Camera** and Turn.mshot. Drag the timeline in either direction. **Inspect** returns to the held numerical observation with the sampled angle, shift, zoom, field and section. The light slider rounds the sampled light angle to the nearest degree. **Edit shot** opens the last script for this experiment or creates one from the current view. Change the captions, timing or keys, then choose **Preview** or **Save as**. Save edits before changing experiments. **Camera** can reopen the saved file.
5. **Compare mechanisms.** Gate.gisle compares the eastern side alone to all four sides. Gradient.gisle changes how strongly the bath couples to different parts of the plate. In Press.gisle B carries a 30 Pa load on the eastern half. Again.gisle lets B reheat after both arms cool. Try **Film solid** after 600 s. The idealised receiving phase law does not resolve crystal kinetics.

**Calculate pair** starts a fresh calculation. **Cancel** keeps the old recording. Body sets elements per axis, at least 2. Film sets plate columns per axis, multiples of 6 from 12. Initial pitches are 20 / Body and 60 / Film in millimetres. Hover over the experiment name for pitches and observation interval. Seconds and Steps set the total span and number of observation intervals. A step here may include many integration steps. Increasing the resolution or duration can increase cost sharply. The remaining time estimate uses the calculation completed so far.

Bath inputs range from 10 to 55 °C. A turn uses −5 to +5° for the second setting. Positive tilt slopes down toward +x. The initial observation precedes the first tilt. **Rate ×** scales the release coefficient from 0 to 4 times the reference. Zero suppresses supply. **Visc. ×** scales the viscosity from 0.5 to 2 times its reference value of 1 Pa s. During a calculation the fields at the bottom describe the draft. The title and readings above the pictures describe the displayed recording.

## Read the picture

Coordinates are fixed to the plate. Both axes run from −20 to +40 mm. Positive z points out of the plate. The block starts at x, y = 0…20 mm. The compass shows the projected positive axes. The scale bar gives the orthographic image scale in the plane perpendicular to the line of sight. Tilt and the viewing angle can foreshorten lengths on the plate. The faint reference grid has 5 mm spacing. The film uses a separate column pitch.

The renderer rotates the numerical frame using recorded gravity. Each exposed trilinear body face is approximated by four flat triangles meeting at its centre. Film depth is uniform on the open part of a column. A partial column is split into disjoint rectangles around the current square, with exposed side steps. No height exaggeration is applied. Columns shallower than 1 µm are omitted visually. Their mass, phase and origin remain in the simulation and export. Some resolved edges are thinner than one pixel. The threshold and the grid can materially affect the apparent wetted area.

**Material** uses illustrative colour and directional lighting. Body colour follows retained melt. Film colour varies with depth and immobilised share. A footprint accent and reflected light provide visual cues. The light slider rotates the illustrative illumination in image space. It supplies no energy, and changing it never changes a diagnostic field or cell identity. The scene has no measured optical properties, uncertainty model, spectral transport, calibrated roughness or gloss prediction.

**Diagnostic fields** show cell values using a piecewise linear sRGB scale through `#392469 #305e9b #008d9b #55b781 #e4d363 #fff4bf`. Values beyond an endpoint saturate. Edge accents aid cell identification. Read numbers from the probe or export, avoiding inferences from unrelated surfaces, edge pixels and illumination. Film fields leave the body grey. Body fields leave film in illustrative colours. The last three fields hide both body and film to show the complete plate. A white outline traces the square footprint. Only the selected cell's visible fragments receive a selection outline.

| ID | Field | Scale and meaning |
|---|---|---|
| 0 | Material | Illustrative lighting and colour |
| 1 | Temperature | 10–55 °C in the body, film and exposed plate |
| 2 | Retained melt | 0–100% of the body cell's initial active mass |
| 3 | Compression | −50…250 Pa, axial stress diagnostic distinct from pore pressure |
| 4 | Volume | 50–150% of reference element volume |
| 5 | Raw mesh | Body elements and plate columns |
| 6 | Axial set | −10…40, equal to 100 times logarithmic set. Positive set shortens the unloaded vertical axis |
| 7 | Stiffness | 0–1,600 Pa, synthetic modulus μ |
| 8 | Withdrawn | 0–100% of initial active mass released by the element |
| 9 | Contact | 0–300% of initial basal area, basal cells only. Use a low Z section |
| 10 | Film depth | 0–800 µm, total depth including immobilised material |
| 11 | Lower origin | 0–100% of film mass initially below 10 mm in the specimen, both phases |
| 12 | Film solid | 0–100% of film depth immobilised at the common density |
| 13 | Plate | 10–55 °C, including the plate beneath the body and film |
| 14 | Open area | 0–100% of the square column available to film. Blocked patches have zero open area |
| 15 | Release | 0–50 µg/s delivered from the body to each column, averaged over the most recent coupling step |

The plate readout is the arithmetic mean over all plate cells. Film mass includes both phases. The mint row reports liquid mass separately, net external heat including air, the number of retained body elements and the combined energy residual. Hover over it for height, base area and selected work terms. The exported history carries the full accounting.

## Files, identities and geometry

**Inputs** saves the displayed experiment as a text .gisle plan. Opening it calculates a new pair. **Save record** writes a complete .gisland history. **CSV** exports paired observations and **Cells** writes the current numerical observation for both arms. Choose unused filenames. Use **Inspect** before exporting cells or branching from a camera preview.

The Java `IslandSurface` snapshot contains read-only numerical observations with no camera or graphics toolkit. Its portable **ISLAND-SURFACE-1** cell export has one row per element or plate column, including dry, covered and hidden cells. Use the arm, record, state SHA-256 and time in seconds to identify each source. Coordinates are metres in the plate frame, with the unit vector opposite to gravity in up_x, up_y, up_z. Blanks mark unavailable or inapplicable fields. Measurements are in SI except °C. All fields are calculated under the synthetic model. There are no optical coefficients. The snapshot, CSV and camera file each lack data required for scientific continuation. Use the full history for restart.

* Body IDs index moving material cells in the initial mesh with x fastest, then y, then z. Coordinates average the eight current corners. Corner numbers 0–7 select the high x, y and z ends by bits 1, 2 and 4 respectively. The 24 corner coordinates allow an independent geometric reconstruction.
* Column IDs start at zero on the fixed plate grid, x fastest. Their contents change over time. The x and y fields give the full square's centre. open_x_m and open_y_m give the centroid of the open part. The z coordinate is half the column depth. Volume is depth times open fraction times pitch squared. The moving footprint extends from low_m to high_m in both axes. Film labels are aggregate masses, without individual trajectories. The Lower origin diagnostic reports a grid-dependent estimate. Numerical mixing can blur sharp changes of origin, even when the global inventory closes. Do not read a small contribution as proof of a physical connection. A separate inclined-wave test gave 0.674% relative depth error and 29.21% leading-label error. These are specific benchmark results, not error bars for the Island experiment.

## Reproduce and edit the film

Use the commands in Start.txt from the extracted kit. With compiled classes and matching records, these generate a still and the complete silent sequence using fresh output paths.

```sh
java -Xmx1g -Djava.awt.headless=true -cp classes org.gastronomica.research.IslandPlate recordings/Island.gisland Island.mshot 3840 5.8 Island.png
bash movie.sh classes recordings . Breaking-Free.mp4
```

The movie needs FFmpeg with libx264 and ffprobe. The four chapters run for 12, 6, 8 and 10 seconds. Island, Gate, Turn and Again contain 720, 360, 480 and 600 progressive frames at 60 fps. Gradient.mshot is a separate plate study. Output is 3840 × 2160, BT.709 primaries and matrix with sRGB transfer. Different systems can rasterise fonts and encode pixels differently.

The first line is `ISLAND-SHOT-1` followed by the full ISLE-1 plan. A different plan requires an explicit header edit. Recheck captions, timing and framing if changing experiments. Use one key per line with whitespace between columns. Lines beginning with # are comments.

```text
screen_s physical_s yaw elevation zoom shiftX shiftY field axis keep side light_deg caption
```

* Presentation time starts at zero and increases strictly. Scientific time may advance, hold or reverse within the recorded span. It varies linearly between keys. The picture uses the last available observation at or before the requested time, allowing floating-point rounding. Island, Gate and Turn have two-second observation intervals. Again uses four seconds. No new scientific states are interpolated.
* Camera angles and light use degrees. Yaw spans ±3,600°, elevation 8–90°, zoom 0.1–4 and shifts ±1.5 viewport widths or heights. Light spans ±180°. Section axis 0, 1 or 2 selects X, Y or Z. Keep 1–100% of layers rounded up. Side 0, 1 or 2 selects A, B or both. Captions are limited to 95 UTF-16 code units.
* Angle, zoom, shift and light ease between keys using 3u² − 2u³ for fractional interval u. On a common section axis the retained percentage also eases, rounded to an integer. Other settings, including the caption, hold until the next key. The progress line follows the held physical observation. Ticks mark the programmed decision times.
* `IslandImageCheck` samples each 60 Hz frame at reduced resolution and checks the held observation independently, snapshot equality, state bytes, body and visible film volume, matter framing and a repeated image after seeking. It also checks that relighting preserves cell IDs and diagnostic pixels. These checks address visual fidelity to the computation. Physical accuracy requires independent measurements.
