# Continuing a kitchen with deformable materials

[Kitchen](../../engine/core/src/main/java/org/gastronomica/Kitchen.java) now admits several occupied vessels on the [Phase II timeline](../ii/README.md). The material can keep pressure, strain, gas and setting history as its vessel travels from a heated rack to a resting environment and back. [Restart.java](Restart.java) is a test client. It specifies the preparations, boundary parameters, sampling times and interventions. These Core operations do not choose ingredients or intervention times.

## Reproduce in separate JVMs

From the source root use JDK 21, Python 3.9+ and a **new** output directory. No Gradle, test dependencies, network or graphics are needed for these commands. On Windows the Java class path uses a semicolon between entries.

```sh
d=../kitchen-iv-restart
mkdir "$d" && mkdir "$d/classes"
find engine/core/src/main/java -name '*.java' | sort > "$d/files"
javac --release 21 -Xlint:all -Werror -encoding UTF-8 -d "$d/classes" @"$d/files" kitchen/iv/Restart.java
cp4="$d/classes:engine/core/src/main/resources"
java -Xmx320m -cp "$cp4" Restart prepare "$d/study"
java -Xmx320m -cp "$cp4" Restart resume "$d/study"
python3 -B kitchen/iv/restart_check.py "$d/study"
```

For an additional CLI check use the same output and the locally built launcher. The offline build requires cached Gradle tooling.

```sh
(cd engine && ./gradlew --offline :cli:installDist)
cli=engine/cli/build/install/gastronomica/bin/gastronomica
sh "$cli" --kitchen inspect "$d/study/rest.gki"
sh "$cli" --kitchen continue "$d/study/mid.gki" 1500 "$d/continued.gki"
cmp "$d/continued.gki" "$d/study/end.gki"
```

`continue` takes an absolute destination tick. The CLI reports kitchen totals. For local layer readings use `k.body(id)`. To inspect the connected geometry in a separate object use `CellularSlab.restore(k.bodyFrame(id)).geometry()`.

## What moves

* `Kitchen.Deform` imports one framed [CellularSlab](../../engine/core/src/main/java/org/gastronomica/CellularSlab.java) with its own finite vessel, integration rate and climate. An import books the current material and gas inventory and total storage once, including the vessel's sensible heat. Reusing input bytes for another admission adds independent stock and pays that cost again. Prior exchange meters survive but only their subsequent changes enter the receiving kitchen.
* `Kitchen.Expose` changes the climate of that same vessel with zero mass or energy impulse. `Kitchen.Follow` uses an existing oven's air temperature, wall radiation temperature, vapour pressure and rack temperature. `Kitchen.Exposure` supplies a prescribed forcing such as a room with zero rack conductance. The load stays in its tin. Contact with that tin, including any detachment, persists through transfer.
* **One-way forcing.** A follower sees an externally maintained copy of the sampled oven climate. Its heating and gas exchange cross an external boundary. The finite reference oven receives no extra load or vapour from these followers. This allows controlled comparisons and prevents charging the observed oven twice. It cannot predict humidity competition, power draw or door recovery for a real oven loaded with all these tins.
* These owners cannot be poured, divided, blended, remeshed or stripped from their vessels. The existing bulk and registered oven holder operations retain their original domains. An incompatible command aborts the whole batch or advance. A rejected scheduled event remains pending so the caller can explicitly cancel it. Receipts record the immutable admission and climate commands. Their before/after bulk arrays remain specific to bulk operations.
* Clock rates are integer Hz. A body rate must be an integral multiple of the kitchen rate, at most 1024 Hz, and divide its followed oven rate. The start of each body substep samples the oven before its next step. All followers due then see the same climate. The kitchen executes same-tick events in submission order after the preceding interval. Only complete ticks are saved. No fractional unfinished solver step exists at that boundary.

## Active state on disk

A kitchen with deformable owners or scheduled deformable commands uses **GKI2**. Other kitchens keep the original GKI1 layout. GKI2 stores the existing clock, sequence, event history, queue, ownership index, appliances, active subsystems and accounts, then the live body IDs, local rates, climates and complete **GCS1** packets. A fresh process loads the active state directly, without re-executing earlier commands. A branch starts a separate experiment with its own ledger. It does not partition a single physical inventory.

[SlabWire](../../engine/core/src/main/java/org/gastronomica/SlabWire.java) retains the vessel, transport and material parameters, mechanical law, time, metal temperature, initial inventories, all exchange meters and each cell in material order. It stores reference volume and dry mass explicitly to preserve floating-point histories, as well as dry constituents, liquid water, air, vapour, pressure, dilation, activity, setting, stress, elastic store and both temperatures. The legacy GAST validator checks the compositional, structural and pre-admission ledgers using a 0 °C reference with ledger-compatible water. GCS1 stores **actual** mobile water and temperatures separately. This preserves wet cells above 100 °C and cells that gained water from neighbours without relaxing the bulk mixture checks.

Connected frames additionally retain all three law switches, transport and interface parameters, broken and detached flags per zone, plane indices, onset dilations, cumulative gas traffic and fracture stores. The legacy mode has no such records. Geometry is a direct readout of these persisted quantities. Loading checks versions, sizes, finite values, nested composition, positive dry air, ideal gas closure, elastic energy, supported combinations, zone indexing, inventories and canonical re-encoding. The [codec](../../engine/core/src/main/java/org/gastronomica/KitchenWire.java) has a closed schema and 64 MiB limit. CRC32 detects accidental damage. It does not authenticate a file. Keep these trusted local research snapshots with their matching source.

Each cell must retain at least Vref σ² / (2 K) of elastic energy at current tangent K, within 10⁻¹¹ J absolute rounding tolerance. For parallel springs of differing rest strains, Cauchy–Schwarz bounds the square of summed stress by summed modulus times twice the elastic energy density. An equality would incorrectly reject energy stored in a distribution of stress-free configurations. New stress-free material increases K, while cleavage rescales the residual stress by the square root of the stiffness ratio. The check uses each cell's tangent **after** any such compliance change.

## Acceptance run

The kitchen clock is 1 Hz. A separate reference tin in the 8 Hz chamber sets the initial metal temperature after 1800 s of preheating at a 210 °C target and a 10 s loading opening. That empty reference tin remains outside. Three independent occupied tins have the same starting metal temperature. Each contains a separate 10 g flour, 14 g egg and 16 g milk preparation, initially 20 °C, mixed in insulation for 60 s and rested for 540 s. All use 16 cells and the same initial 0.035 gas fraction, a hypothesis inherited from the comparison. Each tin has a 32 mm inner radius, a 30 mm rim and a 21 J/K thermal capacity.

| Owner | Local rate | Law and exposure |
|---|---|---|
| legacy | 4 Hz | Phase III dispersed model. Follow the chamber until 1200 s and rest until 1500 s |
| main | 4 Hz | Phase IV connected model, four zones. Same exposures as legacy |
| moved | 8 Hz | Same connected parameters. Rest from 660 to 820 s, return to heat, rest again from 960 s |

The third arm exercises ownership and scheduling. Its step and exposure both change, so its difference from main cannot isolate either mechanism. An intervention branches at 480 s and opens the reference oven for 20 s. The main arm and its intervention have identical prior histories. The control also attempts an exposure change followed by a forbidden blend and requires the entire pre-call byte sequence to survive.

* `direct.csv` samples every 20 s, including times 0 and 1500 s. The chamber temperature column is air temperature. On body rows it is vessel temperature. `depth_m` is the sum of computed cell thicknesses. `gas_m3` includes all pore gas. `gap_m` sums actual openings. `broken` counts damaged zones, even if their gaps subsequently close. An empty field means the measurement does not apply.
* `mid.gki` at 480 s and `rest.gki` at 700 s are live restart points. At 480 s main has one broken zone, three detached zones and 0.685 mm of opening. At 700 s that gap is shut but the damage remains and four zones are detached. The resting vessel moved still has an 8.03 µm opening and pending re-entry. These are numerical examples with provisional constitutive parameters. The next JVM must reproduce every sampled row from 480 s in `replay.csv` and the complete `end.gki` at 1500 s. It also resumes from 700 s to that same end in one call. Different groupings of advance calls test independence from the caller.
* `opened.csv`, `shut.gki` at 500 s and `opened.gki` at 1500 s must also reproduce exactly. The branch must produce a distinct terminal main body.
* [The independent audit](restart_check.py) compares five file digests and CRCs, the two trajectories at the fork, command counts, occupancy, damage irreversibility, stocks, increments and signed energy flow. It checks ten legacy height and mass observations against the [Phase III table](../iii/reference/summary.csv) at published precision. The full study supplies the standalone Phase IV `traces.csv` as a second argument to that audit. It checks 128 shared main-arm observations across the two histories. Eleven fields must match exactly, including depth, mass, interface counts, tin temperature and energy terms. Gas and opening volumes use an absolute 10⁻¹⁸ m³ threshold for different summation orders. See `audit.txt` for maximum absolute accounting discrepancies.

The body rows report cumulative traffic since projection. Chamber meters include preheating. Kitchen totals count post-admission changes. Body work is positive for expansion against the atmosphere and is checked against 101325 Pa times total gas-volume change. The kitchen heat column includes net external heat **minus** that work. Spring and interface energy remain in storage. Add imported energy, electricity, signed boundary input and conversion energy, then subtract exported energy and stored energy for the residual. Fixed hardware adds thermal storage and no mobile mass. The kitchen requires errors below 10⁻⁹ kg and 10⁻⁴ J. Cells collectively retain the 10⁻¹⁰ kg and 10⁻⁵ J column limits.

These are reproducibility and accounting checks. The chamber forcing, fracture law and expansion response have no independent physical validation in this study. No food safety or consumption assessment is supported.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
