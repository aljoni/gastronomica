# Using the Lab worker without a renderer

The [Java 21 worker](../Engine/LabEngine.java) is a local, line-oriented adapter to Gastronomica Core. It maps preparation controls to material definitions, keeps the current experiment, and emits JSON observations. Swift, Metal, audio and a window server are unnecessary for this process. A worker is one serial session. Use separate instances for concurrent timelines.

The adapter is a Lab implementation detail, with units chosen for the interface. For a stable embedding surface use the [Core Java API](../../../engine/docs/api.md). For declarative baking experiments with SI inputs and a full spatial ledger, use [the oven CLI](../../../engine/docs/oven-cli.md).

## Build the worker alone

From the repository root, these shell commands use a JDK 21 and the local Core build. They do not install a native application.

```sh
(cd engine && ./gradlew :core:jar)
core=engine/core/build/libs/gastronomica-0.10.0.jar
classes=labs/macos/build/worker-classes
mkdir -p "$classes"
javac --release 21 -encoding UTF-8 -cp "$core" -d "$classes" labs/macos/Engine/*.java
java -cp "$classes:$core" LabEngine <<'END'
oven 210 22 35 1200 12
step 60
step 60
bake 2743 45 26 40 300 .65 3600
step 60
rest
step 30
quit
END
```

The classpath separator shown is the one used on macOS and other Unix hosts. The adapter uses Java standard I/O and Core. Platform-specific packaging, native application availability and verification are separate questions. Running this worker does not verify another graphical backend.

## Protocol for Lab 0.4

Write one UTF-8 command per line. Consume one complete JSON line before submitting another command. Replies can be large. `quit` ends the process without a reply. A failed command returns an `error` value and leaves the last accepted experiment available. Initializers start a **new** session. Only explicit time steps advance the environment.

| Command | Effect |
|---|---|
| `empty steak 42 28 8 40 180 22 310` | New empty finite pan. Arguments select a prospective sample, seed, thickness in mm, initial °C, cells, plate target °C, ambient °C and contact coefficient W/(m² K). The plate starts at ambient. |
| `butter 15 4` | Add one fresh charge in grams at the indicated °C before or after insertion in the independent pan. |
| `insert bacon 19383 4 8 40` | Insert a sample selected now. The five inputs are preset, seed, thickness in mm, initial °C and cells. Select egg, bacon or steak. The plate and both film histories survive insertion. |
| `heat 160 22 310` | Change pan target, ambient temperature and contact coefficient. The target does not instantaneously change a finite plate temperature. |
| `turn` | Reverse the orientation of a pan specimen. |
| `oven 210 22 35 1200 12` | New empty prescribed oven. Inputs give the common temperature of air, walls and tray in °C, room °C, tray conductance in W/(m² K), vapour partial pressure in Pa and air convection in W/(m² K). |
| `climate 190 22 35 1200 12` | Update the oven conditions using the same argument order without resetting the session. |
| `bake 2743 45 26 40 300 .65 3600` | Prepare and insert a wheat specimen. Specify seed, starting height in mm, initial °C, cells, pre-proof mass in g, added water/flour ratio and proof seconds. The seed belongs to presentation. The Lab stone accepts at most 0.045 m² of initial footprint. Reduce the mass or increase the height if this fixture limit is exceeded. |
| `step 30` | Advance 1–60 whole seconds, with the specimen in its current location if present. The oven has prescribed temperatures throughout an empty wait. |
| `rest` / `pan` | Move the specimen to the resting position or return it to heat. In an oven session these historical command names mean the ventilated rack and the tray. The environment continues during rest. |
| `save` / `load BASE64` | Obtain a `checkpoint` string or restore the supplied token. Store the command sequence separately to retain provenance. |

The historical `new` demonstrations continue to use their original initializations and controls. See [the original protocol](Science.md), [strip experiments](Mechanics.md) and [checkpoint conventions](Reproduction.md). A session supports one active specimen, transferable between heat and rest. For independent strips and sequential reuse of a shared plate in Core, see [pan lifecycles](../../../engine/docs/pan-lifecycle.md). The oven CLI takes distinct inputs, including kilograms and metres, and can vary wall, air and tray temperatures separately.

## Interpreting fields

* `seconds` is the environment age. `foodSeconds` in an independent session counts time after projection including rest. `medium.seconds` starts from the instant a charge is added. The room, pan, oven and charge settings remain separate.
* `sample` is `empty` or `oven` before insertion. No food regions exist yet. Once populated, `onPan` reports heat versus rest in either environment. The top-level `panC` for an independent pan is its target. Read `vessel.panC` for actual plate temperature. In the oven, `panC` is the prescribed common temperature and `h` the tray conductance.
* Sample masses in g and sample energy terms in J exclude the charge and exudate. `vessel` describes the finite plate and collected exudate. An attached strip's `strip.pool` reports the same receiver. Never add the two together. The independent `medium` fields use kg for mass. A depth or temperature sentinel for an empty receiver does not represent measured liquid.
* `regions` use material order, with local temperature, moisture, transformations and geometry in `cells`. A strip exposes its centre station there and the complete station list under `strip`. The dough slab adds per-cell `setFraction`, `gelatinised` and `bubbleG`. `depthMm` is the evolving slab thickness. `surfaceAC` and `surfaceBC` are thermal reconstructions. `midC` interpolates at the current geometric midplane.
* The molecular composition, structure proxies and rendered appearance represent different levels of approximation. Neither colour nor any simulated value determines whether food is safe to consume.

## Integration checks

The macOS source suite `./test.sh --source` runs [the independent pan checks](../Tests/PanSessionTest.java) and [the CLI parity comparison](../Tests/oven_parity.py) with Python 3. To run the latter without macOS windowing, use the worker build above, then from the same repository root run

```sh
(cd engine && ./gradlew :cli:installDist)
engine/cli/build/install/gastronomica/bin/gastronomica --oven engine/examples/loaf.oven > "$classes/loaf.jsonl"
python3 labs/macos/Tests/oven_parity.py "$classes/loaf.jsonl" java "$classes:$core"
```

The parity check compares the empty oven, insertion, two heated profiles and one rack observation. It checks the clocks, geometry, mass, energy residual, thermal probes and 160 cell observations of temperature, moisture, setting and crust. Agreement establishes consistent use of the same Core implementation. It cannot validate its equations independently.
