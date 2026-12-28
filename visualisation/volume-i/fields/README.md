# Field records for Beneath the Surface

Each image can start from the [Lipids VII warm porous specimen](../../../research/lipids-vii/thermal/README.md). The public reference CSV holds summary quantities. This recorder **recomputes** the three-dimensional states using the same solver at the same inputs. It never infers a local gradient from a centre reading. These are synthetic sensitivity experiments. No physical validation or food safety inference follows from their agreement.

## Reproduce

Use a POSIX shell, JDK 21 and Python 3.9+ standard library. From the repository root choose an existing writable directory with two unused child names. Allow 200 MiB of scratch space and room for three concurrent JVMs with 160 MiB heap limits each. No network, GUI, original author directories or private data are needed.

~~~sh
out=/absolute/path/to/working-space
sh research/lipids-vii/thermal/run.sh "$out/fine" fine
sh visualisation/volume-i/fields/run.sh "$out/fine" "$out/fields"
python3 -IB visualisation/volume-i/fields/check.py "$out/fine" "$out/fields"
~~~

If the qualified fine directory already exists, omit the first run. The second run includes the final check. Each output file is written through a new temporary sibling. A failed job can leave partial files. Keep them for diagnosis. You can rerun the script to a fresh directory, or resume after completed cases by running just a missing case in a **separate empty directory** using the compiled classes. For example, if only the half-rate case needs regeneration, run the following from the repository root.

~~~sh
mkdir "$out/retry"
java -XX:-UsePerfData -Xmx160m -cp "$out/fields/Classes" Fields \
  "$out/fine/history.csv" research/lipids-vii/thermal/reference.sha256 "$out/retry" half
mkdir "$out/combined"
cp "$out/fields"/step* "$out/fields"/ramp* "$out/retry"/half* "$out/combined/"
python3 -IB visualisation/volume-i/fields/check.py "$out/fine" "$out/combined"
~~~

This restarts a single calculation from its original initial conditions. An individual exported state lacks the full solver checkpoint. Retain only the 48 files listed in [reference.sha256](reference.sha256) for rendering. Local compilation products can contain absolute paths and are outside the reference set.

## Experiment

The [thermal operator](../../../research/lipids-vii/thermal/ThermalVII.java) couples to the [affine mechanical step](../../../research/lipids-vi/AffineBed.java), [constituent inventories](../../../research/lipids-v/Coupled.java) and [pore network](../../../engine/core/src/main/java/org/gastronomica/SharedPores.java). See the [constitutive register](../../../research/lipids-v/Formulation.md) and [mechanics](../../../research/lipids-vi/Mechanics.md) for physical assumptions. The original 120 × 80 × 80 mm synthetic bed starts at 55 °C, as does its supporting plate. It contains liquid water, liquid lipid and fixed dry material. There is no need to invoke melting. The prescribed top vapour exchange uses RH 0.10, power 1, exposure 1, and kₚ in kg m⁻² s⁻¹ Pa⁻¹. Each computation has 21,600 steps of 0.5 s, 36 × 24 × 24 cells and two receiving wells. All three computations use the same initial specimen.

| Stem | Solver ID | Air history until lift | kₚ | First crossing s | Aperture at crossing °C | Aperture at lift °C | Cumulative vapour at lift g |
|---|---|---|---:|---:|---:|---:|---:|
| step | moving_3_0.5_open | Step to 90 °C | 2 × 10⁻⁸ | 4,399.5 | 70.00027 | 81.50249 | 3.354397 |
| ramp | ramp_3_0.5_open | Linear rise to 90 °C over 4,500 s | 2 × 10⁻⁸ | 6,781.5 | 70.00073 | 76.97507 | 1.723128 |
| half | moving_3_0.5_lessRate | Step to 90 °C | 1 × 10⁻⁸ | 4,387.5 | 70.00075 | 81.91267 | 1.974805 |

The last line is an **additional controlled run** for this volume. The `half` switch in [Fields.java](Fields.java) halves only the top mass transfer coefficient of the step protocol, using a sensitivity already explored on the coarse mesh. The preset reruns in full on each invocation. Compare `step_9000` with `half_9000` for a shared-time comparison. Halving the coefficient reduces the computed vapour loss by about 41%, with the air heat exchange, wet fraction and surface temperatures still coupled. The same product could result from changing exposure. This contrast does not determine either parameter independently.

The first crossing is the first completed step at or above 70 °C in the mean of the 216 central material cells (zero-based x = 15…20 and y, z = 9…14). The 20 mm reference aperture moves with the bed. At 9,000 s the bed lifts, basal inflow into the apparatus and top evaporation cease, and the next boundary is 55 °C. The air field at 9,000 s therefore reads 55 °C. Transfer rates at this instant still describe the last pre-lift transport step. Aggregate histories include the 1,800 s hold.

## Decode

The suffixes `1800`, `2700`, `3600` and `9000` denote seconds. The `hit` suffix denotes the case-specific crossing. Each of these 15 stems has a JSON description, binary cell array and binary link array. All indices are zero-based.

* **JSON** records the time, specimen Jacobian J, centre mean, air and plate temperatures, kₚ, shape, number of links, current pitch in mm **in x, y, z order**, cumulative vapour and its marked subset in g, cup totals in g, and SHA-256 values for the two arrays. For water (W) and lipid (L), each apparatus array has left and right rows with [well mass, marked well mass, cup mass, marked cup mass] in g.
* **.bin** is little-endian binary64 in C order with shape **[z, y, x, channel] = [24, 24, 36, 12]**. A reference centre is (index + ½) × 10/3 mm per axis. Multiply each index + ½ by its respective current pitch for the current centre relative to the lower corner. The x and y pitch scales by √J. Height remains fixed. This single mechanical degree of freedom cannot resolve local warping. The top is z = 23.
* **.flux** holds 60,771 rows of four little-endian binary64 values [i, j, water mg/s, lipid mg/s]. Node i = x + 36(y + 24z). Nodes 20,736 and 20,737 are wells fed from the two basal halves with mutual communication. A receiver of −1 means the corresponding cup. A positive sign means i to j. These are step-averaged signed **rates across links**, computed before final mechanical relaxation. They exclude evaporation. They are neither fluid velocities nor trajectories.
* **.csv** includes one file per case using the [original column definitions](../../../research/lipids-vii/thermal/README.md). Constituent masses in the aggregate CSV are **kg**. The running pressure maximum may exceed every instantaneous pressure visible in a selected frame.

| Cell channel | Units | Meaning |
|---|---|---|
| 0 | °C | Cell temperature after the completed step |
| 1 | Pa | Current common gauge pressure after relaxation |
| 2 | 1 | Hypothetical irreversible thermal exposure α |
| 3, 4, 5 | mg | Retained water, mobile water, enriched-origin water in those two stores combined |
| 6, 7, 8 | mg | Retained lipid, mobile lipid, enriched-origin lipid in those two stores combined |
| 9 | 0 or 1 | Initial enriched tile mask |
| 10, 11 | mg | Cumulative top water loss from this face and its enriched-origin subset. Zero outside the top layer |

A marked amount is a subset of the corresponding stock. The last two channels integrate actual debits at the evaporation substep from the beginning of each run. They travel with the reference face, whose current area changes. They do not represent airborne water density or a resolved vapour field. Tags represent mixed fractional origins, with no inference about a single path. In the inherited step case, enriched-origin vapour decreases from 0.14014 to 0.10511 g as the mesh increases from 768 to 20,736 cells, even though total vapour changes only about 1%. Local attribution remains sensitive to resolution.

## Verification

[Fields.java](Fields.java) requires the exact published hash for the fine history and matches all 364 reference rows for the original fine cases, including energy, work, pressure extrema, stocks and tags. It compares each node's exported link divergence to both transport ledgers. Each run enforces the original admissibility and balance checks, including all 182 rows for the new contrast.

[check.py](check.py) verifies the 48 hashes and decodes 311,040 cell records and 911,565 link records. It reconstructs the constituent budgets, top losses, fixed patch losses, material mask, central aperture, gauge pressure and retained stocks independently of the writer. It checks endpoint order, co-directed constituent flow and one-way cup drains. This is an independent readback check and a rerun of the same equations, not an independent solver or a physical measurement.

Two extractions with OpenJDK 21.0.13.1 on Apple Silicon agreed byte for byte. Largest readback discrepancies were 2.03 × 10⁻¹³ kg or less for mass, 8.08 × 10⁻¹² Pa for pressure and 5.69 × 10⁻¹⁴ °C for temperature. A different JDK or architecture may change the last digits. The reference test fails closed on any digest difference. Investigate numerical equivalence separately before using changed fields or publishing new references.
