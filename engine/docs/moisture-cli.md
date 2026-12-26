# Porous transport and checkpoints in the CLI

Use this mode to examine redistribution, surface drying and liquid drainage separately. An ordinary `grid` still uses the 0.3 solver. The [scenario runner](cli.md) describes bulk preparation, geometry, thermal boundaries and output options. These simulations cannot determine food safety.

## Moving slabs in 0.5.0

Insert `deform COLLAPSE AREA_EXPONENT` immediately after `porous` and before setting drains or faces. Both arguments are dimensionless in [0,1]. Omit the line for the fixed reference mode. See [the equations](deformation.md) and [albumen example](../examples/structure/albumen.gastro). JSONL now exports current geometry, optional nonuniform face positions, density, a nested structure record for each porous cell, and instantaneous slab `surfaceA` and `surfaceB` fields using the supplied boundary settings. `centerM` is the current centre. Only the Java API and Lab currently orchestrate multiple bodies, lateral links or added cooking medium.

## Branch one preparation into two experiments

Run the following from the project root with Java 21. The example projects 105 g of chicken into a 10 mm slab with a 100 cm² face. Both runs heat the material by contact without exchanging vapour. Only the second run allows liquid to leave the sample. The geometry, heat transfer coefficient and times are illustrative inputs.

```sh
./gradlew :cli:installDist
runner=cli/build/install/gastronomica/bin/gastronomica
trial=$(mktemp -d)
printf 'permeabilityM2=3e-17\n' > "$trial/muscle.properties"
"$runner" - <<END
add chicken .105 12
grid slab .010 .01 10
porous $trial/muscle.properties
save $trial/start.gmst
END

for drain in off on
do
  "$runner" --json - > "$trial/$drain.jsonl" <<END
restore $trial/start.gmst
face both contact 75 250
drain both $drain
inspect initial
rest 60
inspect after one minute
rest 240
END
done
```

Inspect each material boundary and the two central cells in the final profile. The Python reader uses only the standard library.

```sh
python3 - "$trial" <<'PY'
import json, pathlib, sys
for name in ("off", "on"):
    path = pathlib.Path(sys.argv[1]) / (name + ".jsonl")
    profiles = [json.loads(line) for line in path.read_text(encoding="utf8").splitlines()]
    p = profiles[-1]
    b = p["balance"]
    print(name, p["seconds"], "s", b["dripKg"] * 1000, "g drip",
          b["evaporatedKg"] * 1000, "g evaporated", b["residualJ"], "J residual")
    for i in (0, 4, 5, 9):
        c = p["cells"][i]
        print(round(c["centerM"] * 1000, 1), "mm",
              round(c["food"]["temperatureC"], 2), "°C",
              round(c["food"]["moisture"] * 100, 2), "% water",
              round(c["mobileKg"] * 1000, 3), "g mobile")
PY
```

Compare the loss from the food with and without drains. Liquid leaving a sample can remain in a surrounding pouch or pan. The solver tracks the food domain and does not simulate that reservoir. A mass balance that closes does not establish the accuracy of the simulated losses.

The material file is essential for this comparison. The default permeability is zero, so opening a drain alone has no effect. The example selects the same exploratory permeability in m² as `MoistureMaterial.muscle()`. Ingredient names never select a pressure law. Use a UTF-8 file with one numeric `key=value` per line and optional `#` comments. Keys are case-sensitive record field names. Missing fields retain their defaults. Duplicate and unknown keys are errors. See [moisture model](moisture.md) for parameter assumptions and limitations.

## Commands

| Command | Effect |
|---|---|
| `porous` | Select the porous solver with `MoistureMaterial.defaults()`. This must be the next instruction after `grid`. Blank lines and comments are ignored. |
| `porous PATH` | Use an external `.properties` file via `MoistureMaterial.read(Path)`. The CLI applies this material to all cells. |
| `drain SIDE on` or `drain SIDE off` | Allow or block liquid exit at selected porous faces. Both drains start closed. The existing bulk command `drain KG` still removes a specified amount before projection. |
| `face SIDE ...` | Set heat and vapour exchange independently of drainage. For example, `face high air 60 20 0 .004 1200` specifies a transfer coefficient of 0.004 m/s and ambient water vapour partial pressure of 1,200 Pa. |
| `rest SECONDS` | Advance only the active model. Boundary settings and drain switches persist until changed. |
| `inspect LABEL` | Emit a reading without advancing. The runner also emits `final` on success. |
| `save PATH` | Write a binary checkpoint to a **new** file, preserving an existing file on a name collision. Execution continues. |
| `restore PATH` | Resume a checkpoint as the first instruction in a new scenario. The native header selects the appropriate model. |

For slabs, `SIDE` can be `low`, `high` or `both`. For a cylinder or sphere, enable exchange only at `high`. The low face lies on the symmetry axis or centre. Changing a face does not change a drain switch. For a closed slab use both `face both insulated` and `drain both off`.

Paths occupy the rest of the line after the command. Spaces inside a path are allowed. Omit quotation marks in the scenario. A `#` begins a comment. Resolve relative paths from the launch directory, which is the project root for the Gradle run task. Run trusted scenarios because `save` creates files.

## Restart and compare

The checkpoint stores the simulated system and its integration settings. The CLI accepts bulk `GAST` without custom process extensions, legacy spatial `GSPT`, and porous `GMST` frames up to 1 MiB. The corresponding Java restore routine validates the frame. When restoring, the saved step setting takes precedence over `--step`. Supply any new bulk `env`, spatial `face` and drainage controls again. The defaults on restart are insulated and closed. A restored spatial system already has a solver and cannot switch to another one. To branch across solvers, save the bulk mixture before `grid`.

The JSONL output is for analysis. Each porous line contains `mode` set to `porous`, the inspection `label`, the current `low` and `high` boundaries, `drainLow`, `drainHigh`, and all fields of `MoistureProfile`.

- Use top-level `seconds`, `meanC`, `massKg`, `waterKg` and `balance` to compare runs. Spatial time starts at projection. Balance totals persist through a restart.
- Cells run from low to high. `centerM` is the cell centre. `food.temperatureC` and `food.moisture` are cell averages, with water on a wet mass basis. `peakC` records local temperature history. `material` contains the effective material parameters.
- For porous transport use `activity` and `pressurePa` (equilibrium vapour pressure). The nested `food.waterActivity` is the older reaction proxy. Inspect `food.texture` and `food.sensory` for local transformations.
- `associatedKg` plus `mobileKg` equals the cell’s `food.compositionKg.WATER`. `excessKg` is a subset of mobile water. There is no stored vapour inventory. Human-readable reports express local water quantities in grams, position in millimetres and wet-basis moisture as a percentage.
- Report `balance.evaporatedKg`, `balance.condensedKg` and `balance.dripKg` separately. Steam venting is already included in evaporation. `internalVaporKg` and `internalLiquidKg` count cumulative absolute traffic across internal faces, so a given water mass can be counted repeatedly as it moves. Exclude these flows from net losses.
- Check the system-wide `balance.residualKg` and `balance.residualJ` for numerical closure. The nested food ledger alone does not account for spatial transfers.
