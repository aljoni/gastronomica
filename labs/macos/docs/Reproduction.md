# Recording and reproducing a Lab experiment

## Lab 0.8 and recorded layer studies

Lab 0.8 writes pan and oven recordings in format `gastronomica-lab/4` with `gastronomica/0.10.0`. It also reads the older version pairs below. Keep original recordings alongside their generating software for historical reproduction.

**Experiment → The Art of Lasagne (research)…** launches the [shared panel](../../lasagne/README.md) in an independent Java process. Use **New run** to choose inputs. It starts from CLI defaults when no study is loaded. If one is open, **Use CLI defaults** restores the reference settings. Choose a writable destination. On macOS the suggested parent is `~/Library/Application Support/Gastronomica/Lasagne`. Keep the entire generated directory together. **Open** reads a complete study and checks the local manifest if present. **Verify replay** requires a manifest and recomputes into a fresh directory. The CLI compares all 19 payload files byte for byte. A matching replay establishes numerical reproducibility, without proving that the model predicts a real dish accurately.

Layered studies are directories. Use their own panel instead of **Open checkpoint** or **Replay & verify**, which handle single-file pan and oven experiments. Finish active computations before quitting the main app. An interrupted directory may be incomplete. Use a fresh destination for a retry.

## Lab 0.7 and live wok sessions

Lab 0.7 writes pan and oven recordings in format `gastronomica-lab/4` with `gastronomica/0.9.0`. It also accepts the five older version pairs below. The [live wok](../../wok/README.md) uses an independent in-memory journal. Verify it before closing the window. For persistent recordings, use the [controlled runner](../../../wok/README.md).

## Lab 0.6 and offline studies

This version writes the same action format, `gastronomica-lab/4`, with solver `gastronomica/0.8.0`. The four older pairs below remain readable. Older Lab builds may reject the new identifier. Archive the original files alongside their generating software.

**Experiment → Film studies (offline)** opens a read-only report in your browser. [Reproduction instructions](../../studies/README.md) cover the recordings and configurations. The Science of Cooking also has worker replays. The spatial freezing and stirring studies use separate Core experiment runners. Their data do not encode Lab action files.

## Lab 0.4 and 0.5 environments

These releases pair `gastronomica-lab/4` with `gastronomica/0.7.0`. The previous three version pairs are accepted. [Java actions and units](Worker.md) describe the portable adapter. GLAB 4 includes the independent plate and optional specimen. GOV 1 contains the prescribed enclosure, room, loading metadata, location, last vapour rate and optional [GMST 4](../../../engine/docs/state.md) slab. Checksums help detect damage. Verify provenance by replaying known actions. A checksum alone cannot confirm the initial formulation.

The top-level time is the environment age. In these two modes the history CSV adds specimen seconds, actual plate temperature, remaining medium mass in grams, air coefficient and vapour pressure. A blank means unavailable. `pan_C` remains the setpoint, or the common prescribed chamber temperature. The oven profile extends the original 53 fields with specimen age, gelatinised fraction, local setting, cell bubble CO₂ in g and whole-slab vented CO₂ in g. The last quantity repeats across cells. Empty environments have no physical cells. The snapshot retains a distinct `vessel` or `oven` observation.

## Lab 0.3 additions

Lab 0.3 recordings use `gastronomica-lab/3`, `gastronomica/0.6.0` and one-second ticks. The adapter accepts earlier v1 and v2 pairs. Mechanical bodies store a GLAB v3 checkpoint containing the mode, Core GSTR body, each lane's last rates and a CRC32. Non-strip bodies retain the previous binary format. The v2 description below applies to older recordings. For a complete historical reproduction use the archived worker with its matching JAR.

The final argument of `new` also accepts `oneway`, `dry`, `coupled` and `finite` for bacon and steak. For example use `new bacon 19383 4 8 40 170 22 310 coupled`, two `step 60` commands and `turn`. Exudate collection and optional butter on mechanical steak require a receiver. See [experiments and model limits](Mechanics.md).

For strips the top-level regions duplicate the middle station. Sum only `strip.stations[].regions` for the whole body, or use the existing whole-food totals. The history CSV records the middle profile and prescribed pan target. In the full profile CSV, 13 columns extend the original 53, including zero-based station, projected x, arc, mean gap and midpoint lift in mm, strain, curvature in inverse metres, contact and wet share, flux into food per m², receiver water and lipid in grams and actual plate °C. Station and pool values repeat across cells. The instantaneous shape can change without a clock tick. Wet share, dry conductance and heat flux describe the last advanced step. The butter coverage is nominal, before correcting for a gap or overlap. The GLAB snapshot width is per rendered projection, half the assembly width for paired bacon. The research table width is for the complete mechanical section. See [rendering](StripRendering.md).

Use a **recording** to continue an experiment or check its computation. Use a **reading** to analyse a result. A reading contains observable fields and omits private solver state. Keep the application version, Java runtime and Gastronomica JAR with recordings that need long-term reproducibility.

Lab is an experimental cooking simulator. Agreement across two executions tests software behaviour. It cannot establish the accuracy of a cooking prediction or the safety of a food.

## Boundaries between components

[LabBridge.swift](../Sources/LabBridge.swift) owns a single Java 21 subprocess on a serial application queue. The caller supplies the executable URL and classpath. The bridge passes fixed arguments directly to Foundation Process and ignores implicit JVM options from the shell. No shell interpreter, local server, IPC framework, JNI pointers or network service is involved.

The solver accepts one space-separated command per line and returns one compact JSON line. A refusal is an error object. Diagnostics use standard error. Only validated commands can reach the input pipe. The Swift client bounds local pipe waits to 12 seconds per exchange, limits reply size to about 2 MiB and ends the worker on protocol failure. A Java-side rejected command leaves both live experiment and recording unchanged. Closing the client requests worker exit. A transport failure requires a new worker. An archived experiment can be opened in a fresh one.

Every accepted operation publishes an immutable, detached `LabSnapshot` with its own `LabRegion` and `LabCell` values. Regions always run from low to high material coordinate. A turn swaps the physical exposure, retaining previous thermal history. The display, CSV and sound use these snapshots. [Science.md](Science.md) explains which fields come from the solver and which material or boundary assumptions the worker introduces.

## Recreate an experiment

A host using the Swift bridge can exercise all three paths with the same recording.

```swift
let lab = try LabBridge(java: javaURL, classpath: classpath)
defer { lab.shutdown() }
try lab.send("new steak 72 28 8 40 210 22 250")
for _ in 0..<3 { try lab.send("step 60") }
try lab.send("turn")
for _ in 0..<3 { try lab.send("step 60") }
try lab.send("rest")
let original = try lab.send("step 60")
let recording = try lab.archive()
let resumed = try lab.restore(recording)
let checked = try lab.replay(recording)
precondition(checked == original && resumed == original)
```

The initial arguments are food, unsigned 32-bit cosmetic seed, thickness in mm, initial temperature in °C, cells per region, pan temperature in °C, ambient air temperature in °C and contact heat transfer coefficient in W/(m² K). The white and yolk regions use their own depths. The sample starts on the pan with the low material face down.

- The optional final new-sample token is `fixed`, `moving` or `rim`. Omission selects the fixed reference for compatibility. The GUI explicitly requests moving by default. Rim requires steak and implies movement.
- `butter grams temperatureC` adds one 2–40 g charge at 1–25 °C to the pan during a steak experiment. It leaves time and food cells unchanged. Later advances evolve both systems. Use the [paired experiments](MediumStudy.md).
- `heat panC ambientC h` replaces external conditions for subsequent ticks.
- `step N` advances 1–60 simulated seconds in one request, with an internal step of one second. An observation follows the entire request. The reported evaporation and drainage rates refer to its last second.
- `turn`, `pan` and `rest` update the exposure at the current time. They do not integrate a tick.
- Starting a sample with `new` starts a new recording. Pause leaves the worker at the current tick. Wall-clock playback rate, camera, display controls, sound and render frame times have no role in reproducing scientific state.

## File format and replay guarantees

An archive is UTF-8 JSON, at most 8 MiB. The keys below describe the current version.

| Field | Contract |
|---|---|
| `format`, `solver`, `tickSeconds` | `gastronomica-lab/2`, `gastronomica/0.5.0` and 1 |
| `startTick`, optional `startCheckpoint` | Zero for a new run or the initial time and Base64 application checkpoint of a retained window |
| `actions` | Ordered `{tick, command}` pairs, with the tick immediately **before** each accepted command. Events at the same tick retain their order. |
| `endTick`, `checkpoint` | Current time and Base64 application checkpoint. The worker wraps its settings, rates and one public Gastronomica checkpoint per region. |

The v2 GLAB checkpoint includes moving and rim flags, last regional rates, length-delimited GMST frames, and an optional length-prefixed GMED frame before the CRC. A 0.1 recording with solver 0.4.0 is opened by replay, checking the legacy binary frame. A retained pre-0.5 starting checkpoint lacks earlier dose and split-outlet history. The inspector marks incomplete exposures. Lab 0.2 issued version 2 recordings. Lab 0.3 issues version 3 recordings and can retain a version 2 binary body for non-mechanical experiments.

The log is bounded. Before exceeding 20,000 simulated seconds or 10,000 accepted actions in one window, Lab saves the current state as its new replay origin and starts a fresh action list. The saved final state still includes the full physical history retained by the solver. Earlier individual commands cannot be recovered from the new file. Save intermediate archives if full long-form provenance is important.

- `restore` checks the document format, action syntax and clock, then loads the end checkpoint. This is the fast path. It does not rerun the old commands to verify their effects. The CSV trace restarts at the restored reading.
- `replay` runs the actions from the beginning of the retained window in a new JVM. It requires the final binary checkpoint to match byte for byte. Progress readings are provisional until that comparison succeeds. For a long replay the callback samples roughly 600 states plus the endpoints of turn events, while every action is still executed. A successful replay reconstructs the trace within its ring capacity.
- Both operations replace the live worker only after success. A malformed document, worker rejection or mismatched replay preserves the previous experiment. A checksum detects accidental damage. Treat files as trusted experiment records. An altered command can still yield the same final state, so matching bytes cannot prove authorship or establish unique history.

## Data products

| API | Export |
|---|---|
| `snapshotJSON()` | One full reading with all regions, cells, input settings and whole-sample ledgers. |
| `profileCSV()` | One row per current cell. Material index starts at zero. Cell positions are distances to the centre in mm from both the low material face and the current physical bottom. |
| `historyCSV()` | The last 4,096 accepted actions or checkpoint readings, one row per region and reading. Each row repeats whole-sample mass and energy fields. Do not sum repeated totals across regions. |

The CSV trace uses actual simulated seconds. It may have several rows at one tick and several ticks between successive measurements. Centre temperature is interpolated at half the current depth. Top and bottom are finite surface-adjacent cells. Water, protein and fat entries use grams. Fractions run from zero to one. `pore_water_Pa` is equilibrium vapour partial pressure. The current model does not report a stored vapour mass. Matrix-associated and mobile liquid partition each cell's total condensed water. Excess is included in mobile liquid.

Geometry exports distinguish the prescribed slab from an independent material estimate.

| Field in JSON / profile CSV | Interpretation |
|---|---|
| `faceMm2` / `face_mm2` | Area of one face of the region in mm². Repeated in each row for that region. |
| `volumeMm3` / `cell_volume_mm3` | Cell volume of the current transport grid. Its sum over a region equals the face area times the region depth. |
| `bulkVolumeMm3` / `bulk_volume_mm3` | The bulk composition and CO₂ volume proxy from the nested observation. This estimate can change while the transport grid stays fixed. |
| `aeration` / `aeration` | The bulk texture model’s estimate of bubble occupancy. Transport `porosity` is a separate estimate of unfilled cell volume. |

These are spatial and material estimates only. They do not establish measured deformation or a three-dimensional velocity field. Missing geometry or aeration values remain absent from the exported JSON and blank in the profile CSV. In particular, a missing aeration value differs from a reported zero.

The 53-column profile CSV adds reference dimensions, current physical distance, face and midplane readings, local structure and thermal exposure, regional loss rates and link and edge heat. All whole-sample amounts and history CSV mass totals refer to the food alone. The snapshot JSON includes a separate optional `medium` with kg, J, s, m², m³ and °C fields. The experiment archive includes its checkpoint and addition command. Use `tools/medium.py` for a joint time-series export. Consult [the 0.2 guide](Refinement.md) before combining the two ledgers.

## Historical 0.1 integration tests and transfer costs

[BridgeTests.swift](../Tests/BridgeTests.swift) uses a real subprocess. Nine groups exercise large multi-region payloads, snapshot detachment and accounting, continuation, deterministic replay, CSV and JSON fields, invalid commands and worker rollback, corrupt files, batch versus individual ticks, bounded playback history and shutdown. Run the following from the source root with compiled worker classes and the release library in the classpath.

```sh
swiftc -swift-version 5 -target arm64-apple-macosx14.0 -O \
  Sources/LabBridge.swift Tests/BridgeTests.swift -o /tmp/LabBridgeTests
/tmp/LabBridgeTests "$JAVA_HOME/bin/java" "PATH_TO_WORKER:PATH_TO_CORE_JAR" --bench
```

The optional benchmark measures wall-clock turnaround for one successful `step 1`, including Java computation and serialization, local pipes, Swift decoding, validation and trace capture. It excludes JVM startup, graphics, sound, main-thread publication and export. Per setting it warms up with 60 steps on one sample, then measures three fresh samples for 60 steps each. Starting conditions are 8 °C food, 185 °C pan, 22 °C air and h = 250 W/(m² K).

Measured with an optimised Swift 6.4.4 compiler build in Swift 5 mode and Homebrew OpenJDK 21.0.13.1 on a 32 GB Apple M2 Max running macOS 27.2. Median and 95th percentile times in ms follow. Results describe one development run, with 180 timings per setting. Host load, JVM compilation and memory management can affect the tail.

| Sample | Cells per region | Median ms | p95 ms |
|---|---:|---:|---:|
| Steak | 16 | 0.290 | 0.341 |
| Steak | 40 | 0.478 | 0.580 |
| Steak | 96 | 1.032 | 1.269 |
| Bacon | 16 | 0.381 | 0.426 |
| Bacon | 40 | 0.896 | 1.004 |
| Bacon | 96 | 2.068 | 2.367 |
| Egg | 16 | 0.531 | 0.608 |
| Egg | 40 | 1.254 | 1.480 |
| Egg | 96 | 3.066 | 5.931 |

A 96-cell egg transmits 288 cells in each response. A steak transmits 96. Batching multiple solver ticks into a request reduces the number of observations and pipe crossings. It leaves the one-second solver interval unchanged.
