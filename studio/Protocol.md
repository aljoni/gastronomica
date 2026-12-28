# Studio session protocol

Studio 0.1.0 alpha uses Core 0.10.0 at research baseline
`20778f7fdb3a1473f0d018ef170d8ac7d6520215`. The on-disk formats are experimental.
Use local files you trust. The checksums detect changed bytes and make runs
comparable. They do not authenticate the author.

## One kitchen clock

A new `Session` creates one Core `Kitchen(1)` with five empty zones. Commands
take effect at the current whole second, in submission order. An advance
evolves every live batch under its own station settings. A late arrival starts
its own material clock at zero. The kitchen clock continues across transfers.

All zones start at 20 °C with `REST` and zero intensity. Pan and Oven accept
whole-degree targets from 0 to 350 °C. Changing a target changes the prescribed
boundary immediately. The food responds on subsequent ticks. Studio assumes
the following fixed coefficients for these bulk experiments.

| Station | Conductance (W/K) | Evaporation coefficient (kg/s) | Relative humidity |
| --- | ---: | ---: | ---: |
| Worktop, Board, Bowl | 0.5 | 0.00002 | 0.50 |
| Pan | 5.0 | 0.00012 | 0.05 |
| Oven | 1.8 | 0.00018 | 0.05 |

These are exploratory settings. There is no finite appliance energy store,
preheat delay, cookware geometry or exchange between zones. Heat and stirring
belong to the station and persist when empty. Stirring applies Core `STIR`
at intensity 0.75 until stopped. The unselected stations keep evolving.

## Actions

The TSV has one row per logical command. The first two fields are the
whole kitchen second **before** execution and the lowercase verb. Remaining
fields appear below in order. Slot names use the spelling in the table above.

| Verb | Fields | Effect |
| --- | --- | --- |
| `add` | slot, ingredient ID, grams, initial °C | Import a fresh Core mixture. Blend with the existing owner if occupied. |
| `move` | source, destination | Move the entire owner to a vacant station or blend into an occupied one. |
| `split` | source, destination, fraction | Divide and move a representative mass fraction to an empty station. |
| `remove` | slot | Export remaining mass and energy and release the station. |
| `heat` | slot, whole °C | Replace the Pan or Oven boundary, retaining stirring. |
| `stir` | slot, `true` or `false` | Change mechanical treatment, retaining the current temperature setting. |
| `advance` | positive whole seconds | Advance all stations together. Adjacent advances coalesce. |

Studio uses the built-in Core catalogue and default mixture parameters.
Active yeast is outside this Kitchen bulk path. Ingredient labels list unique
inputs in order of addition, with the destination first in a blend. Read
`Session.at(slot)` for the actual component pools and `Session.account()` for
the whole-kitchen ledger. Exported mass includes evaporation and removed batches.
The representative split creates no cut surfaces. Egg components enter as
homogeneous material. The Board supplies a resting location.

Core owns admission, division, blending and evolution. It rejects exhausted
blend donors, unsupported ice mixtures, flash evaporation on blending,
changes in liquid fat mass during a bulk step and certain lipid blends. An
oil or butter batch can occupy a station independently. Trying to blend
either fails. Heating or cooling milk, beef, chicken, butter, egg or yolk
through a lipid transition can stop a run. Inspect the last accepted state,
adjust the boundary or move or remove the affected batch.

`Kitchen.apply` commits each multi-operation command as a unit. For instance,
a refused blend rolls back its preceding import. A rejected `advance(n)`
rolls back that whole interval across every station. During live play,
previously completed one-second advances remain committed. Rejections create
no history rows and consume no action allowance.

## Reproducibility

* **Save** writes the full session. **Save As** to a different filename
  preserves the saved parent. Subsequent saves replace the chosen branch.
  Choosing the original name and confirming replacement overwrites the parent.
  Each file stands alone. Paths, playback speed, display cadence and wall time
  do not enter the model.
* **Export** writes the same independent action record embedded in the session.
  **Open** on a TSV replays from an empty kitchen. Save that result to a new
  session file to continue it.
* **Verify** constructs a fresh kitchen, replays the actions and compares the
  complete Core checkpoint byte for byte. Loading a session also requires this
  match, then resumes from `Kitchen.restore` on the stored checkpoint. Invalid
  files fail before the caller receives a replacement session.
* A session admits up to **86,400 simulated seconds** and **512 material or
  control actions**. Advances count only against the time limit. Branches
  retain the history and limits of their starting point. Start a new empty
  kitchen to reset both counters.

### GSR1 · UTF-8 TSV

Lines end in LF. Metadata lines start with `#`. The header pins the versions,
baseline, tick rate, stirring intensity and initial zone parameters. The
command rows are followed by elapsed time, final station controls and owner
IDs, ingredients, bulk readings, account and the SHA-256 of the exact Kitchen
checkpoint. The last row contains the SHA-256 of all preceding TSV bytes,
including the previous line ending.

Readers check the version and checksum and preflight clock order and limits
before evolving material. They compare the regenerated record byte for byte.
Numbers use Java's locale-independent decimal representation. Reformatting the
TSV in a spreadsheet can invalidate it.

### GSA1 · binary .gstudio

The file contains four ASCII bytes `GSA1`, a big-endian positive 32-bit
record length and that many GSR1 bytes, then a big-endian positive 32-bit
checkpoint length and that many Core `Kitchen.save()` bytes. Trailing data
is rejected. The record is capped at 256 KiB and the checkpoint at 4 MiB.
Studio writes to a temporary sibling and requests atomic replacement.
A filesystem without atomic moves will report a save error.

## Headless regression check

Use a JDK 21 shell in the repository root. Set `CORE` to the Core jar including
its ingredient resource and `OUT` to a dedicated scratch directory. The check
writes `parallel.gstudio`, `parallel.tsv` and `branch.gstudio` there.

```sh
mkdir -p "$OUT/classes"
javac --release 21 -Xlint:all -Werror -cp "$CORE" -d "$OUT/classes" \
  studio/src/org/gastronomica/studio/Session.java studio/test/SessionCheck.java
java -cp "$CORE:$OUT/classes" org.gastronomica.studio.SessionCheck "$OUT"
```

The check compares a five-station run against sixty individual ticks and a
direct Core egg-white calculation. It also covers stirring response, delayed
arrival, conservation, rollback, continuation, independent replay, branching,
record limits and file corruption. For an interactive comparison, add 50 g
of flour and 75 g of water at 20 °C to the Bowl. Split half to the Board,
stir only the Bowl and advance 60 seconds. Inspect hydration. With these
settings the model gives about 0.587 in the Bowl and 0.064 on the Board.
