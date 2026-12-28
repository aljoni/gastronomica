# Local replay implementation and regression procedure

## Starting point

The 0.1.7 editor could replay a Full TSV or verify a kitchen, but only to completion. Opening a Full binary already checked integrity, version and the reconstructed session. There was no timed player. The Full journal has a one-second kitchen clock, ordered interventions and coalesced advances. A sweep consumes one second. Stir sets a continuous treatment until changed. Paused wall time, pointer previews and navigation are absent by design. Extended is a bounded current-state checkpoint with incomplete provenance for historical playback.

## Implementation

1. Pause the editor under its existing clock lock. Take an immutable copy of Full commands and a completion reference comprising raw kitchen bytes, spatial extension and canonical record including balances. Keep the actual editor alive with its save destination, dirty flag, typed fields and session. The player has a separate window, timer and read-only views. Closing it restores the original paused. A branch creates another editable window without an inherited save destination and protects the parent's current file.
2. ReplayTimeline reads commands in order through Session.execute. It divides only elapsed advances, using the existing Session.advance and the same Core mechanisms and substeps. Each simulation second is a complete state. Clock seeks include all instantaneous actions at the target. An event seek uses its original command index for exact prefix selection, including actions with an identical timestamp. Before a sweep is its starting tick. After is the following tick before any later event. This makes the 51-second fork, pour and following sweep individually accessible.
3. A background single writer owns the cursor and up to 12 recent checkpoints at strokes and 30-second boundaries. A seek can start at an eligible cached prefix or reconstruct from the start. Long seeks split advances into bounded segments, checking interruption between operations. New requests supersede obsolete publications. Independent branches of Kitchen, PanSheet and FlowLayer carry the original inventories, numerical settings and ledgers. No disk cache is needed.
4. A monotonic presentation clock targets simulated time at the chosen rate. It waits for completed ticks and limits catch-up rather than dropping interventions. It pauses across long system stalls. Swing controls remain on the event thread. A viewer does not start the editor's advancing clock. The blade overlay projects the recorded pan-plane input over the existing 0.9 s sweep and fades over 0.1 s of clearance. It never writes the solver. The row rounds coordinates, while the full endpoint values remain in the tool tip and journal. State displays use the last solved tick. No speculative intermediate food states are shown.
5. The native renderer retains one geometry buffer per process. On a change of window, NativeView uploads that view's own geometry even for a camera-only redraw. The Metal library and shaders are unchanged.
6. A normal playback or clock seek to the end verifies all three byte arrays before publishing the final result. A partial event prefix is explicitly distinct even when it shares the end time. Canonical equality concerns the loaded experiment, independent of the historical wrapper version. Errors stop playback without overwriting the editor. A mismatch or unavailable trajectory is never repaired by interpolation.

## Rebuild and tests

On an Apple Silicon Mac, use JDK 21 and the intact extracted official 0.1.7 Apple Silicon distribution as BASE. OUT must be a new path outside BASE. Set CAPTURE to the preserved 0.1.7 showcase Capture directory, HISTORY to the 0.1.7 Incorporation Preview Experiments directory and TMP to a new test directory. Run these commands at the repository root in a desktop session.

```bash
set -eu
bash studio/release/mac/replay-local.sh "$BASE" "$OUT"
JARS="$OUT/Gastronomica Studio Replay Preview.app/Contents/app"
mkdir -p "$TMP/tests"
javac --release 21 -encoding UTF-8 -cp "$JARS/*" -d "$TMP/tests" studio/test/*.java
check_replay() {
    local name="$1"
    shift
    java -Xmx512m -cp "$JARS/*:$TMP/tests" "org.gastronomica.studio.$name" "$@"
}
check_replay ReplayBladeCheck
check_replay ReplayCheck "$TMP/logic" "$CAPTURE"
check_replay ReplayHistoryCheck "$HISTORY"
check_replay ReplayMetalCheck
check_replay ReplayWindowCheck "$TMP/desktop" "$CAPTURE"
check_replay ReplayPaceCheck "$TMP/pace"
check_replay SessionCheck "$TMP/bulk"
check_replay SpatialCheck "$TMP/tin"
for phase in create resume; do
    check_replay SessionSpatialCheck "$phase" "$TMP/sheet"
    check_replay IncorporationCheck "$phase" "$TMP/incorporation"
done
```

The desktop tests use real Swing components and Metal in isolated windows. They do not drive the global mouse. Allow the three-minute pacing run to finish without sleeping the machine. Timings are observations on one host. The checks establish deterministic reproduction and compatibility on the tested configuration only. No scientific validation or change in food models is implied.
