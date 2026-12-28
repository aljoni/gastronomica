# DCW physics reconstruction and instrumentation

## What the arrangement changes

Studio 0.1.7 already executes and validates a Full action record. The local Replay Preview adds timed reconstruction and branches. DCW adds an authored instruction list upstream of those mechanisms. Its actions retain the same physical meaning and model versions. A Full import removes coalesced waits and strips computed projection fingerprints. Session generates those fingerprints again from the actual new state. An unedited import is checked against the Full record, spatial bytes and kitchen bytes. Historical wrapper versions can differ even when the canonical loaded kitchen matches.

Enabled instructions are ordered by simulated second and stable event ID. IDs on import follow journal order. At a given second the compiler first emits thermal intermediate steps ordered by their originating key IDs. It then preserves all authored commands in order. A stroke consumes a full simulated second and must be the last physical instruction at its tick. There is no automatic moving of collisions. Removing a prerequisite, applying the wrong class of transfer, or exceeding a solver limit stops reconstruction with a diagnostic. Editing a camera, annotation or presentation-time mapping cannot repair a physical conflict.

The same Session command interpreter handles both authored and imported operations. The Full limits of 512 accepted interventions, 86,400 kitchen seconds and existing spatial time budgets still apply. A discrete stir switch uses the existing 0.75 treatment. Only recorded sweep commands have a spatial path. Extended history cannot be reconstructed.

## Thermal automation

A key holds until the next enabled key for the same boundary. Marking the outgoing segment linear samples the line at integer seconds and rounds to the nearest integral degree Celsius, with ties towards the higher temperature. For endpoints at seconds a and b with temperatures A and B, an intermediate integer second t requests

    A + floor((2 (B − A) (t − a) + (b − a)) / (2 (b − a)))

An unchanged intermediate level costs no extra action. All authored keys, including an endpoint that repeats a setting, remain in the journal. Every change uses the normal boundary operation and counts toward the action limit. The pan and oven use their existing prescribed boundaries. Tin exposure remains distinct from its calculated metal temperature. This is sampled automation. It introduces neither subsecond thermal control nor new appliance physics.

## Reconstruction and reuse

A new calculation owns a private working session. There are at most 16 sparse seed checkpoints per run, plus the complete terminal state and the Replay Preview's small working cache. DCW validates a seed's journal prefix against the finished journal, accounting for coalesced advances. Returning a position or starting a branch copies the solver state. Rendering, inspecting and looping cannot mutate a prior solution.

The compiler expands ramps before comparing old and new physical schedules. Modifying a right endpoint can change commands well before its timestamp. When sampling, grid and common history agree, the calculation reuses a seed strictly earlier than the first divergent compiled command. Later observations and checkpoints are recalculated. Changing only presentation reuses the existing solution. Probe changes replay the prior journal at the requested intervals, so there is no need to store a full field for every tick. Probe edits and distant seeks may take time. Cancellation is checked between commands and bounded advance chunks.

A project save requires calculated inputs and probe configuration matching the requested score and comparison. For each run the result digest uses SHA-256 over the raw kitchen, spatial extension and canonical Full record in that order. Each byte string has a signed big-endian 32-bit length. An absent extension uses length −1. Project integrity is checked separately. A hash match establishes exact numerical reproduction in this environment. It does not measure prediction error against real food.

## Reading observation tracks

Each sample is taken after instantaneous interventions at that time and before the next one-second sweep or interval. The selected cadence begins at zero. Times between samples, empty, unresolved or unavailable readings remain missing. A and B use A's observation configuration. No independent physical observations were supplied.

| Track | Scope |
|---|---|
| Mean temperature (°C) | Selected station's calculated material temperature. The mobile layer combines heat capacities. |
| Mass and water (g) | Selected material inventory, including incorporated emulsion where applicable. In the separate-film formulation, these values cover only the matrix. |
| Matrix set (%) | Flow pan matrix setting relative to its susceptible content. This is a model index. |
| Emulsion (g) | Remaining second feed in the Flow pan, including its retained water. This differs from total fat. |
| Probe temperature (°C) | Flow pan cell containing the specified x and z in millimetres relative to the pan centre. Uses the same cell convention as FlowView. Empty cells have no temperature. This is a combined depth average. |
| Stored energy (J) | Entire kitchen's stored energy in the existing Core reference convention, including any separate film. |
| Energy residual (J) | Input + electricity + boundary + conversion − exported − stored, entire kitchen. |
| Mass residual (kg) | Input − exported − stored, entire kitchen. |
| Tin base and Tin top (°C) | Temperatures in the lowest and highest material cells. The metal and prescribed thermal boundary have distinct temperatures. |
| Tin content mass (g) | Material including entrained gas per the slab inventory, excluding the metal tin. |
| Tin depth (mm) | Height of the top cell’s upper boundary above the base. The column has fixed footprint and no lateral flow or spill. |

Tin tracks are added only when an enabled tin admission exists. They use the probe sampling interval independently of station selection and remain unavailable before admission. The number of layers remains part of the kitchen configuration.

The solver enforces absolute residuals below 1e−9 kg and 1e−4 J. Trace values are calculated consequences. The computed layer has no through-depth resolution and makes no prediction of discrete curds. Changing cream timing alters the history of several constituents and their heat exchange. It cannot isolate lipid effects. No food-safety or independent physical validation conclusions follow.

## Independent checks

Use a compiled Studio and Core classpath plus the compiled test classes. Start each command from the source root in a separate JVM. Use a new directory for each pair of persistence tests.

```sh
java -Xmx256m -cp "$CP" org.gastronomica.studio.ScoreRunCheck "$INCORPORATION_EXPERIMENTS"
java -Xmx256m -cp "$CP" org.gastronomica.studio.DcwFileCheck create "$SCRATCH/FileCheck"
java -Xmx256m -cp "$CP" org.gastronomica.studio.DcwFileCheck resume "$SCRATCH/FileCheck"
```

The historical folder argument is optional. It should name the 0.1.7 Incorporation Preview fixture set. The solver check includes a 60-second addition as a separate sensitivity case, distinct from the 62-second example. The file test reconstructs the 51- and 62-second alternatives independently, checks corruption and stale inputs, verifies identical files across processes, and samples repeated loops and a camera movement during a hold. A long-clock case protects against flooring an intended 1082-second seek to the preceding state after an extreme presentation speed change.

For desktop checks run `java -Xmx768m -cp "$CP" org.gastronomica.studio.ArrangementCheck "$SCRATCH/Desk1"` on a Mac with the Studio Metal library beside the class directory or application jar and the two Metal sources on the classpath. Use a new output directory. This check exercises separate Swing windows and their event handlers using the supplied cream record. It records only Arrangement's own panels. It does not test native file dialogs or global keyboard input.
