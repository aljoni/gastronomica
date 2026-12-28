# Recording a long spatial experiment

Studio 0.1.6 · historical computational preview

## Choosing a recording policy

Every new kitchen begins in **Full**. Save a Full file first if independent reconstruction from empty matters. Choose **Extend…** to continue from the current state, including when the spatial counter has reached zero. This makes a one-way branch. Save under a new name. Open the original Full file to resume the other branch. Both modes support Save As and continue from complete physical state. There is no automatic disk checkpoint or arbitrary rewind.

| Feature | Full | Extended |
| --- | --- | --- |
| One-second input clock, 37 parcels × four depth cells, 10 Hz thermal and 100 Hz tool steps | Preserved | Preserved |
| Kitchen and current spatial state | Saved | Saved |
| User operations, coalesced advances and ingredient provenance | Retained | Retained within the existing control budget |
| Core per-second spatial interval record | Retained | Discarded on conversion, never appended afterwards |
| Verify | Independent replay and comparison | Decode and compare the current checkpoint |
| Export TSV for deterministic replay from admission | Available | Unavailable |
| Spatial time across all sheets, including board rest | 900 s | Remaining kitchen time, subject to solver limits |
| Separate liquid film | Full only | Unavailable, including kitchens with prior layer operations |

The kitchen still ends at 86,400 simulated seconds or an earlier numerical or material limit. The tin retains its own 900 s exposure limit. At most 512 accepted controls, including strokes, fit in a kitchen. Ordinary clock advances do not use that budget. The screen displays the latest 200 journal entries. Camera, mesh and graphics choices never enter the saved experiment.

The original limit bounded storage of an interval for every second, the copying of that entire list on a branch, and work during replay of a spatial sheet. Studio additionally enforced the budget cumulatively across admissions to bound replay cost. A session at 948 s can therefore reach zero spatial seconds left if 48 s passed before its only projection. This is one possible history. The original intervention timings were unavailable.

## State and checks

[Session](src/org/gastronomica/studio/Session.java) stores the shared clock, all Core owners and receipts, position and ingredient labels, appliance and stirring state, tin settings, the transition time, the cumulative ledger adjustments for removed sheets and the bounded command log. Consecutive ordinary clock advances coalesce, giving at most 1,025 entries. Elapsed display time does not create new entries. A stroke still advances every active station by one second. An unsuccessful step cannot partially advance an independent station.

[PanSheet](../engine/core/src/main/java/org/gastronomica/PanSheet.java) uses a separate integer clock from its interval tape. The GPS2 endpoint format retains the admission packet, elapsed seconds, receiver, last contact law, orientation, path integrals, tool history variables, junction graph, current porous columns and their internal physical histories, thermal and contact diagnostics. The original projection supplies reference constants. Restoration installs the actual column states and moving coordinates, recomputes derived neighbourhoods and groups and checks the ledger. Scratch arrays for fluxes and contacts are rebuilt before use. There is no lower-cost solver selected by recording mode.

The GSX1 file has a four-byte magic, a big-endian length, the bounded payload and 64 ASCII characters of SHA-256 over that payload. The payload starts with the Studio and Core version and solver configuration. A 9 MiB payload ceiling and 4 MiB per-frame ceiling apply, plus tighter inner limits including 1,000,000 bytes per Core sheet. The parser validates clocks, ownership, station and placement constraints, log chronology, tin and sheet age, spatial format, array sizes, material references, balance and exact re-encoding. It never replays Extended strokes on load. Opening this format establishes a self-consistent endpoint under those checks. It does **not** verify that the journal actually produced it. Digests detect corruption and do not authenticate a sender. Use trusted local files only.

Before replacing an Extended file the writer checks the payload by decoding it and comparing its canonical bytes. Saving uses a sibling temporary file and atomic replacement. The writer protects older recognised recordings, including 0.1.5, and prevents a Full file from replacing an Extended file or vice versa. Older Studio clients cannot open GSX1. Full retains the earlier GSA2 action-and-frame approach with an updated 0.1.6 header. See [the spatial protocol](SpatialRecord.md) and [the moving bed](Bed.md) for inherited assumptions and the physical ledger.

## Controlled experiments

All values below are computed on Darwin arm64 with JDK 21.0.13.1. The first two preparations use 100 g bulk egg at 20 °C spread in the pan, with 150 g water initially at 40 °C concurrently exposed to a 30 °C oven environment. The pan temperature is a prescribed boundary. No material or energy crosses between stations.

* In the hot trial the pan starts at 120 °C, a stroke runs from 59 to 60 s, and the target becomes 220 °C at 451 s. Full and Extended agreed exactly at 900 s in the complete public sheet reading, concurrent bulk reading, ledger and log. The Full branch rejected another second. Switching that same state to Extended and continuing gave the same readings as the branch extended at admission. A second, reverse stroke ended at 901 s, followed by heating to 1,300 s and 500 s of board rest. Removing this sheet and projecting a second batch retained the first batch's ledger.
* The warm trial uses a stationary 53 °C pan. A fresh JVM resumed at 300 s and advanced in 69 blocks of 100 s. The whole file at 7,200 s matched a single 6,900 s continuation byte for byte. Two extra bytes are the extra duration digit in the command and display text. This trial uses the Studio moving bed, separate from the private dehydration study.

| State | Sheet g | Mean °C | Concurrent water g | Combined residual J | Save bytes |
| --- | ---: | ---: | ---: | ---: | ---: |
| Hot, 900 s Full | 52.79265 | 91.91250 | 144.27960 | −1.06 × 10⁻¹⁰ | 115,233 |
| Same state, switched | 52.79265 | 91.91250 | 144.27960 | −1.06 × 10⁻¹⁰ | 105,283 |
| Board, 1,800 s | 35.35227 | 19.02675 | 139.96038 | −6.43 × 10⁻⁹ | 105,504 |
| Warm, 300 s | 98.78484 | 41.92870 | 147.45636 | +2.55 × 10⁻¹¹ | 104,977 |
| Warm, 7,200 s | 59.49987 | 44.36160 | 114.19445 | −2.87 × 10⁻¹⁰ | 104,979 |

Absolute combined mass residuals at these samples were below 2 × 10⁻¹⁵ kg. A fresh JVM also reproduced the board, second admission and simultaneous refined-tin endpoints. At maximum input budget, 512 separate water additions interleaved with 513 advances produced a 1,292,404-byte checkpoint. Restoration retained the action cap. A vacated pan with bulk milk at a prescribed 240 °C encountered an unsupported lipid phase transition. The attempted ten seconds left the concurrent resting sheet and kitchen bytes unchanged. A separately recorded water replacement could advance.

## A real numerical stop

A stationary 100 g projection at 20 °C on a 20 °C pan, with no other preparation, accumulated an energy residual during slow water loss. The 13,800–14,100 s request failed atomically. Repeating in single seconds isolated the last successful state at **13,897 s**, with 84.716965 g, 18.808159 °C and −9.999739 × 10⁻⁵ J. The next step crossed the unchanged absolute 10⁻⁴ J guard at −1.0000459 × 10⁻⁴ J. Restoring the last valid checkpoint and trying again reproduced the rejection and left the file byte-identical. Extending the recording horizon cannot remove this limit.

For diagnosis only, a separate scratch compilation changed the local porous nonlinear energy stopping criterion from |residual| ≤ 2 × 10⁻¹¹ K × cell heat capacity to 2 × 10⁻¹² K × cell heat capacity. The mass criterion, global energy guard and physical laws were unchanged. At 13,800 s the residual fell from −9.9300 × 10⁻⁵ J to −2.7012 × 10⁻¹⁰ J. The alternative reached 21,600 s with 75.961615 g, 18.753897 °C and −1.5007 × 10⁻¹⁰ J. This supports sensitivity to accumulated nonlinear solve residuals. It establishes neither a general fix nor a validated six-hour material model. The preview uses the original tolerance. A future explicit solver revision would require convergence, performance, failure and historical-replay comparisons across materials before adoption.

The tests establish computational behaviour for these inputs only. There is no physical validation of the drying rate, texture, shrinkage, phase kinetics, tool forces or safety of any preparation. Heating or waiting longer can leave the domain of an existing model even before software detects a failure.

## Reproduction

From the repository root with JDK 21, set `out` to an existing Studio build directory and `probe` to a new writable directory on the research drive. Run each invocation separately. The drift test reports the observed guard and checks rollback. It does not bypass a stop.

~~~sh
mkdir "$probe"
cp="$out/input/*:$out/test"
app=org.gastronomica.studio
java -Xmx384m -cp "$cp" "$app.ExtendedCheck" create "$probe/session"
java -Xmx384m -cp "$cp" "$app.ExtendedCheck" resume "$probe/session"
java -Xmx384m -cp "$cp" "$app.ExtendedCheck" bounds "$probe/bounds"
java -Xmx384m -cp "$cp" "$app.DriftCheck" "$probe/reference"
~~~

For the diagnostic sensitivity comparison only, compile a **scratch class** outside the source, package and baseline class directories. Keep this classpath isolated. Do not open regular kitchens or generate Studio handover saves with it. The temporary class does not provide a distinct recorded solver revision.

~~~sh
mkdir "$probe/strict"
src=engine/core/src/main/java/org/gastronomica/PorousSolver.java
sed 's/abs(s.energy) > 2e-11 \* s.c/abs(s.energy) > 2e-12 * s.c/' "$src" > "$probe/strict/PorousSolver.java"
grep -F 'abs(s.energy) > 2e-12 * s.c' "$probe/strict/PorousSolver.java"
javac --release 21 -cp "$out/input/core.jar" -d "$probe/strict" "$probe/strict/PorousSolver.java"
java -Xmx384m -cp "$probe/strict:$cp" "$app.DriftCheck" "$probe/alternative"
~~~
