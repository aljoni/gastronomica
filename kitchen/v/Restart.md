# Two spatial preparations and a legacy control on one kitchen clock

This experiment tests whether the [shared kitchen](../../engine/core/src/main/java/org/gastronomica/Kitchen.java) can recover a moving mesh, changing contact and accumulated history directly. [RingRestart](RingRestart.java) schedules the study. Core has no recipe names or required sequence of operations.

## State and ownership

* One `Kitchen.Deform` admits one occupied finite vessel from a versioned `Packet`. An independent copy owns its inventory. A second admission books a second inventory, even when the original packets have identical bytes. A computational branch duplicates the entire calculation with independent ledgers.
* A `Kitchen.Expose` changes the forcing of that occupied vessel. A `Follow` reads an oven before each material substep. An `Exposure` supplies an independently prescribed boundary, including for rest. A change of exposure preserves the preparation and its tin, with no immediate material or energy transfer. The oven supplies an imposed climate. The annuli contribute no feedback to chamber temperature or vapour content. Specimen heat, gas and work are accounted at that external boundary. Parallel owners do not constrain each other through oven loading.
* `k.bodies()` lists live owner IDs. `k.isAnnular(id)` distinguishes spatial specimens. `k.rings(id)` returns ordered, immutable profiles from centre to rim. `k.body(id)` remains the single-column view. Each rejects a request for the other geometry. `k.bodyBalance(id)` is the budget of the whole occupied vessel. Ring accounts include internal exchanges. For the complete independent spatial state, use `AnnularBody.restore(k.bodyFrame(id))`. Its areas, radial interfaces, gap geometry, traffic, shape energy and underlying material layers describe one preparation. Changing that copy leaves the kitchen unchanged.
* The kitchen retains the [GKI1 and GKI2 layouts](../iv/Checkpoint.md). The GKI2 envelope stores the clock, ownership, receipts, pending event order, chamber state and deformable inventory. A closed dispatch on each nested frame tag accepts GCS1 for a legacy column and GRA1 for a complete annular body. Older binaries cannot resume annular bodies. The [GRA1 frame](../../engine/core/src/main/java/org/gastronomica/AnnularBody.java) stores the vessel, coupling coefficients, initial inventories, shape and traffic state, global ledger and ordered material frames. Geometry follows from the saved areas, volumes and damage histories. No previous time interval runs again on restore.
* No physical division, blending, demoulding, remeshing or export as a bulk mixture is available for a spatial vessel. An unsupported operation rejects the whole transaction, including prior valid changes in the same call. A restored but unexecuted command remains subject to the same checks at its scheduled tick. Frame lengths, schemas, checksums and state budgets are consistency checks. Use trusted local research files. Frame tags identify schemas. Record the exact source revision and SHA-256 manifest alongside the frames to identify the equations used. Live nested states are decoded on restoration. A pending packet is an input and its contents are checked at execution.

## Protocol

The control prepares two independently owned copies of the same spatial specimen and one Phase IV column. An empty reference cup in the chamber establishes the metal starting temperature and stays out after the loading interval. Time zero follows a 1,800 s preheat to a 210 °C target and 10 s loading interval. The 1 Hz kitchen runs an 8 Hz chamber and 4 Hz preparation steps. The three owners begin with the same simulated chamber conditions.

| Time in s | Operation |
|---|---|
| 480 | Retain the full state before any intervention. Attempt a two-operation batch with forced exposure followed by an unsupported blend and verify byte-identical rollback. |
| 480–500 | In a separate branch only, open then close the oven door. |
| 660 | Move the second spatial vessel to the prescribed room exposure. |
| 700 | Save the kitchen with one spatial body resting and re-entry still pending. |
| 820 | Return that vessel to the oven. |
| 960 | Move it to the room again. |
| 1200 | Transfer the first spatial vessel and legacy column to the room, in that order at the same tick. |
| 1500 | Save terminal states of both histories. |

The first process writes `direct.csv` and the branch history `opened.csv`. The second process restores `mid.gki` and `rest.gki`. It compares every remaining sample of the main run and intervention and all five binary kitchen frames. It groups advance calls differently and runs the last 800 s of the 700 s restart as a single request. The replay from 480 s writes `replay.csv`. Observations occur every 20 s. `temperature_C` means chamber air in a chamber row and tin temperature in an occupied vessel row. `depth_m` is total volume divided by footprint. `axis_m` and `rim_m` describe the innermost and outermost annuli. `gap_m3` is included in gas volume, and `contact_m2` counts side contact only.

[restart_check.py](restart_check.py) checks hashes, frame CRCs, ownership and event order consequences, damage irreversibility, time, geometric bounds, independent stocks and signed cumulative exchanges. It checks that work is atmospheric pressure times the change of total gas volume. Energy storage includes the ring energies and the shared shape energy once. The reported kitchen boundary input subtracts atmospheric work. External traffic before admission is excluded from the kitchen ledger. The chamber has preheat history, while the new preparations begin at time zero. Kitchen balances must close within 10⁻⁹ kg and 10⁻⁴ J.

The full run checks 76 control times and 52 intervention times against the [standalone study](SpatialStudy.java). The comparison covers the first spatial preparation. Twelve fields must match exactly as parsed numbers. Six independently summed geometry and fracture quantities allow absolute differences below 10⁻¹⁸ m³ for gas and gap volumes and below 10⁻¹⁵ in SI units for depth, wall contact area, interface energy and radial motion. After 1200 s the kitchen oven keeps running while the standalone oven stops advancing. The preparation sees the same imposed room exposure in both calculations. Ten separate comparisons use published precision from the [Phase IV column study](../iv/reference/summary.csv).

The largest absolute kitchen residuals across these sampled times were 3.47 × 10⁻¹⁶ kg and 3.07 × 10⁻⁸ J. At the second restart the main and moved preparations had different slit volumes (30.184 and 27.068 mL), despite starting from identical material frames. Their support and damage histories are carried through the restart. The volumes describe modelled internal separations. These computational comparisons share Core and provide no independent physical measurements.

## Reproduction

Use the [Phase V runner](run.py) to generate the full evidence including the standalone histories. For a focused run from the repository root use JDK 21, Python 3.9 or later and a fresh directory.

~~~sh
d=../ring-kitchen
mkdir "$d" && mkdir "$d/classes"
find engine/core/src/main/java -name '*.java' | sort > "$d/files"
javac --release 21 -Xlint:all -Werror -encoding UTF-8 -d "$d/classes" @"$d/files" kitchen/iii/ExpansionStudy.java kitchen/iv/SeparationStudy.java kitchen/v/SpatialStudy.java kitchen/v/RingRestart.java
cp5="$d/classes:engine/core/src/main/resources"
java -Xmx400m -cp "$cp5" RingRestart prepare "$d/study"
java -Xmx400m -cp "$cp5" RingRestart resume "$d/study"
python3 -B kitchen/v/restart_check.py "$d/study"
~~~

For an independent standalone comparison supply the full run's `traces.csv` as the second argument of `restart_check.py` on first invocation. The focused run omits that comparison. For an additional restart with the Java CLI, use the locally built launcher after the normal engine build.

~~~sh
(cd engine && ./gradlew :cli:installDist)
cli=engine/cli/build/install/gastronomica/bin/gastronomica
sh "$cli" --kitchen inspect "$d/study/rest.gki"
sh "$cli" --kitchen continue "$d/study/mid.gki" 1500 "$d/continued.gki"
cmp "$d/continued.gki" "$d/study/end.gki"
~~~

The CLI argument is an absolute destination tick. Inspection reports the aggregate clock, operation counts and inventory balance. Use the Core views above for spatial profiles. [KitchenRingTest](../../engine/core/src/test/java/org/gastronomica/KitchenRingTest.java) covers mixed owners, incompatible views and transfers, corruption of nested frames, prehistory admission, simultaneous events, different clocks, kitchen branching and rejection after partial progress.

Experimental research only. No food safety or consumption assessment. Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
