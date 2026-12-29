# Matched heating · change the start, keep the shot

[![Two fixed specimens at 600 s](../plates/Heating.jpg)](../plates/Heating.png)

Start with two arrays at 10 °C. Give both an identical patch of warmer contact on one face for ten minutes. The milk-fat stearin sample finishes **warmer** even though more of it remains solid. Repeat at 20 °C. The stearin finishes **cooler** and still retains more solid. Try changing the heat assignment and look at how much the first difference shrinks.

[Get the source laboratory](../downloads/Lipids-X.zip) · [Guide](Start.txt) · [Original](Matched.gshot) · [Warmer start](Warm.gshot) · [Sample evidence](Evidence.md) · [Extracted animal fats](Animal.md) · [Results](numerical.json)

## What changes

Mean °C and solid grams at 600 s for 2 mm cells and 0.5 s steps. The sign of the gap is defined as B minus A.

| Start | Heat allocation | A · anhydrous milk fat | B · milk-fat stearin | Gap |
|---|---|---:|---:|---:|
| 10 °C | DSC | 14.638 · 6.774 | 16.093 · 12.115 | +1.456 K |
| 10 °C | Uniform | 14.691 · 6.743 | 14.931 · 12.727 | +0.240 K |
| 20 °C | DSC | 23.465 · 2.261 | 22.763 · 8.685 | −0.702 K |
| 20 °C | Uniform | 23.505 · 2.251 | 22.977 · 8.584 | −0.528 K |

The heat needed for each degree depends on which part of the transition is active. In the colder DSC calculation A takes in **416.01 J** and B **383.65 J**. From 20 °C those values become **222.40** and **243.46 J**. A fixed bath does not supply equal energy. The nominal order survives both proxies and the reported grid checks. No error bars on that order can be inferred from this exercise. In particular the two assays have different thermal preparation. These samples need not share a parent batch.

## Calculation

[Comparison](Comparison.java) selects pNMR inventory anchors, assigns calorimetric increments as described in the [derivation](Evidence.md) and supplies a [Core array](../../../engine/core/src/main/java/org/gastronomica/ThermalArray.java). Constant bulk density 917 kg/m³, sensible heat capacity 2000 J/(kg K) and conductivity 0.175 W/(m K) are shared **assumptions** inherited from the VIII benchmark. Each array is 48 × 32 × 16 mm, 22.536192 g. Except for the base all outside faces are insulated. Contact on [4,36) × [8,28) mm is 140 W/(m² K) and one twelfth of that elsewhere. The constant bath is 34 °C. None of these contact conditions is measured for either preparation.

Cubic pitch d and conductivity k give each interior link k d W/K. Base links include half a cell of conduction in series with contact. Advance cell energy by the signed sum of conductance times old neighbour temperature difference times step. Reject excessive steps. Recover temperature and solid mass from the material state. The 10–35 °C comparison is heating only. All mass stays in its compartment. For each arm, supplied joules equal mass in kg × 2000 × rise in mean temperature plus **change** in `excess_J` since the initial record. That column uses a 10 °C reference, even for a 20 °C start.

At fixed 0.25 s step and 4, 2 and 1⅓ mm pitch, the cold DSC gaps are 1.440, 1.456 and 1.458 K. For the warm case they are −0.691, −0.702 and −0.705 K. At 2 mm, halving the step from 0.5 s changes the four DSC means by less than 0.00025 K each. The 2→1⅓ mm change still moves the local peak by up to 0.87 K. Do not read a resolved front into a coloured cell. Mesh choice also affects solid inventory and energy. See the full table before choosing a cheaper calculation.

## Open and edit

Extract the ZIP completely. Open Start.html for four offline instruments. Landmarks compares the input assays. The rotating experiment requires a desktop and a **JDK 21**. In the extracted folder use `sh Explore.command` or `Explore.cmd`. These compile the included sources locally. No Studio binary is supplied. The Shot button opens a small text editor. Choose Open, select Warm.gshot, then Apply and play the tour. Save copy takes a fresh name. Original and Apply restore the demonstration. Editing only the camera reuses the calculation. Keep the file with its source revision and CSV. It is a replay prescription, without stored results or a guarantee across future model revisions.

GSHOT-1 fixes the duration at 18 s. Header columns are samples A and B (AMF or AMF41), start (10 or 20 °C), bath (25, 30, 34 or 35 °C), patch coefficient (70 or 140), mesh multiplier (1–3) and heat allocation (DSC or Uniform). Tracks each start at tick 0 and have increasing integer keys through 431. An editorial tick is 1/24 s. Output cadence is independent.

* **time** maps presentation ticks linearly to simulated seconds in multiples of ten between 0 and 600. Show the last recorded state at or before the mapped time. Holds and reverse playback are possible. In the original, 600 s takes 12.5 s at 48× and the result remains on screen.
* **camera** uses cosine easing of yaw and elevation angles in degrees. Orthographic framing is shared. **cut** linearly interpolates a depth percentage then rounds to the nearest layer, from 0 for the complete volume to 100 for the basal layer. Dashed lines describe the hidden volume. Full inventories always refer to the entire specimen.
* **field** switches among temperature, solid and liquid. [ArrayScene](ArrayScene.java) uses nearest-cell faces without lighting modulation. Seven equally spaced sRGB knots map linearly in RGB over 10–35 °C or 0–100%. A non-material camera or section change never updates the solver. The recorded state has a 10 s spacing regardless of frame rate.

## From a source checkout

Run in this folder, using new output names. The last command needs FFmpeg with libx264 and ffprobe. The optional independent numerical check uses Node.js. To repeat with a warmer start pass Warm.gshot. A high resolution film can be streamed through the encoder without a directory of intermediate frames.

~~~sh
sh run.sh "$PWD/experiment"
node Independent.cjs experiment
java -Xmx512m -cp experiment org.gastronomica.research.Comparison AMF41 20 34 140 2 2 split > alternative.csv
java -Xmx512m -Djava.awt.headless=true -cp experiment org.gastronomica.research.Capture stills Matched.gshot 24
sh movie.sh experiment comparison.mp4 Matched.gshot 60
~~~

The five stills are always sampled in 24 Hz editorial ticks. Tick 300 supplies the reference plate. Video samples the same evaluator at the supplied integer fps. Compare records, scales and camera poses before comparing pixels. Java fonts, host rasterisation and compression can vary. A 60 fps movie should have 1080 progressive frames and no audio. An interrupted movie may be partial. Reject it if the script fails or the count is wrong and retry under a new name. The original film and this protocol do not require a real-time solver.

This is a bounded comparative instrument. No liquid transport, spatial contraction, cooling, utensil mechanics, whole butter or sugar chemistry is represented. See the [separate moving film](../flow/README.md).
