# Scenario runner

Use `--wok list` or `--study list` to discover [recording and replay commands for the film experiments](studies.md).

Use [the oven runner](oven-cli.md) for empty preheating, an aerated dough slab and rack cooling.

For a bonded multi-column sample use [the strip runner](strip-cli.md). It accepts a separate command language and emits JSON Lines.

[Porous mode and restart commands](moisture-cli.md) add `porous` immediately after `grid`, independent liquid outlets and binary save/restore. Legacy JSON examples below apply to their named modes.

The CLI runs one batch per invocation. Only explicit processing commands advance its clock. No ingredient name or scenario filename selects a target outcome.

## Run a file

Use JDK 21 and start in the project root. Gradle runs the CLI with this directory as the working directory.

```sh
./gradlew -q :cli:run --args='examples/bread.gastro'
./gradlew -q :cli:run --args='--json --step 0.5 examples/sauce.gastro' > sauce.jsonl
```

For repeated runs, build the standalone distribution once. The distribution requires Java and its accompanying `lib` directory. It runs offline.

```sh
./gradlew :cli:installDist
runner=cli/build/install/gastronomica/bin/gastronomica
"$runner" --help
"$runner" --json examples/stew.gastro > stew.jsonl
```

### Try a new ingredient

This uses [the example catalogue](brine.tsv), stdin (`-`) and two distinct thermal boundaries. The first inspection exposes the mixture before heating. The runner also prints a final observation after cooling.

```sh
"$runner" --ingredients docs/brine.tsv - <<'END'
add brine 0.200 20
add cornstarch 0.012 20
stir 45 0.7
inspect after mixing
env 96 14 0.00002 0.4
stir 600 0.4
inspect heated
env 15 12 0 0
rest 240
END
```

The starch starts as a dry powder. Stirring promotes hydration, and warm water allows gelatinisation. Re-run with 0.003 kg of cornstarch and compare the `consistency` indices. At the default timestep the two final indices are about 0.33 and 0.03 respectively. Both runs transform about two thirds of the starch. The concentration difference drives most of the change in consistency.

## Inputs

```text
gastronomica [--json] [--ingredients PATH] [--step SECONDS] FILE
gastronomica --help
```

* `FILE` is a UTF-8 text file, or `-` for stdin. Each line holds one case-sensitive command. Separate fields with whitespace. A `#` starts a comment anywhere, including in labels. Empty lines are ignored. Numbers use decimal points, optionally with an exponent. Omit unit suffixes.
* `--ingredients` extends the standard [ingredient catalogue](ingredients.md). Duplicate ids are errors.
* `--step` sets the maximum integration interval in seconds, from 0.01 to 10, default 1. Each command uses an integer number of equal substeps. For a sensitivity check, halve the interval and compare the same labels in both exports.

| Command | Effect and limits |
|---|---|
| `add ID KG TEMP_C` | Add a raw material at −60 to 100 °C, or up to 350 °C for a dry ingredient. Minimum mass 10⁻⁹ kg. Total cumulative input limited to 10⁶ kg. |
| `env AMBIENT_C W_PER_K KG_PER_S RH` | Set persistent external conditions. Temperature −60 to 350 °C, overall conductance 0–100000 W/K, evaporative transfer coefficient 0–1 kg/s, relative humidity 0–1. |
| `rest SECONDS` | Advance without mechanical work under the current environment. |
| `stir SECONDS INTENSITY` | Stir while advancing. |
| `knead SECONDS INTENSITY` | Apply stronger alignment work to a hydrated matrix while advancing. |
| `grind SECONDS INTENSITY` | Reduce representative particle size and disrupt networks while advancing. |
| `drain KG` | Extract available liquid water only. Solutes stay behind. |
| `skim KG` | Extract free, molten, undispersed fat only. |
| `inspect LABEL` | Print a reading without advancing. A nonempty label may include spaces. |

Intensity is a dimensionless fraction 0–1. Durations are nonnegative with at most ten million internal steps in one command. At least one `add` is required.

The initial boundary is insulated. `env` updates that boundary immediately and persists until replaced. Setting `env 20 0 0 0` restores insulation. A nonzero conductance exchanges heat but does not set the food's temperature directly. The evaporation input is a coefficient evaluated at a one-atmosphere vapour pressure deficit. Zero suppresses sub-boiling evaporation while energy-driven boiling remains active. See [thermal assumptions](thermal.md) for the hot-air humidity convention and limits.

## Spatial scenarios

Start with the same preparation commands. At the point when the material has a fixed shape, use `grid` once. The CLI projects a uniform mixture by volume. Its spatial clock and cumulative boundary balances start at zero. The cells inherit the mixture's temperature, composition, processing history and integration settings. The previous `env` ends at projection. Both new faces start insulated. Use `face`, `rest`, `inspect` and `save` after `grid`. Select the optional `porous` mode immediately after `grid` to enable additional liquid transport and `drain SIDE on|off`.

```text
add potato 0.432 20
grid slab 0.040 0.01 40
face low contact 85 250
face high insulated
inspect initial
rest 300
inspect after heating
face both insulated
rest 900
```

This 40 mm slab has one heating face of 0.01 m² and 40 cells. Its initial density is 0.432 / (0.040 × 0.01) = 1,080 kg/m³. Changing thickness while holding mass and area fixed also changes the apparent density. To isolate thickness, change mass in proportion to thickness. After 300 s, the example stops adding heat. Internal transport continues for 900 s.

### Set material parameters and geometry

| Command | Meaning |
|---|---|
| `transport D60 EA K on` or `transport D60 EA K off` | Optional before `grid`. Set reference water diffusivity, activation energy, conductivity override and local transformations. |
| `grid slab THICKNESS_M AREA_M2 CELLS` | Full thickness in m and area of one face in m². Side edges are ignored. Low at x = 0 and high at x = thickness. |
| `grid cylinder RADIUS_M HEIGHT_M CELLS` | Radial coordinate. Both end caps are ignored. Only the curved outside face is exposed. |
| `grid sphere RADIUS_M CELLS` | Radial coordinate with the high face on the outside. |

The default is `transport 1e-9 25000 0 on`. `D60` is in m²/s at 60 °C, from 0 to 10⁻⁷. `EA` is in J/mol from 0 to 80,000. A positive `K` up to 20 W/(m K) specifies constant conductivity. Zero selects the local composition model. Set `off` for passive transport without local chemical or structural transformations. See the [transport model](transport.md) for the physical domain and assumptions. The accepted numerical limits alone do not imply scientific validity.

Use 2–512 cells and a thickness or radius of at most 2 m. Each cell must span at least 10 µm. Choose dimensions consistent with actual mass. The spatial model requires an unfrozen material with a nonvolatile matrix. For nonuniform initial layers use `SpatialFood.layers` in the Java API.

### Set the boundary at either end

Use `low`, `high` or `both` in place of `SIDE`. For cylinders and spheres the low face is the axis or centre. Apply heating and evaporation only to `high`. Each face command replaces the thermal and vapour settings on the specified side and persists until changed. Porous liquid drains are separate and retain their current setting.

| Command | Meaning |
|---|---|
| `face SIDE insulated` | Suppress external heat and vapour exchange. Also set `drain SIDE off` in porous mode to stop liquid drainage. |
| `face SIDE contact TEMP_C H` | Heat exchange through an impermeable surface, such as a pan in contact with food. |
| `face SIDE air TEMP_C H EMISSIVITY TRANSFER VAPOR_PA` | Set air and radiative surroundings to the same temperature. |
| `face SIDE full AIR_C H RADIANT_C EMISSIVITY TRANSFER VAPOR_PA FLUX` | Set air and radiative temperatures independently, or supply a known absorbed heat flux. |

* Temperatures are in °C from 0 to 350. `H` is a per-area coefficient in W/(m² K), from 0 to 10⁶. In bulk `env`, conductance has units W/K for the entire batch.
* `EMISSIVITY` is dimensionless, from 0 to 1. `FLUX` is inward in W/m², from 0 to 10⁵. Positive prescribed flux requires zero emissivity to avoid counting radiation twice.
* `TRANSFER` is an external mass-transfer coefficient in m/s from 0 to 1. `VAPOR_PA` is ambient water vapour partial pressure in Pa from 0 to 101,325. Spatial faces use partial pressure directly. The original spatial mode omits condensation. Porous mode allows inward condensation. For example, `face both air 205 18 .9 .015 1200` opens two evaporating faces in a 205 °C enclosure.

### Compare the spatial demonstrations

Run a scenario as a normal CLI input. These scripts use the supplied catalogue. Conditions illustrate simulated contrasts and have no experimental calibration.

```sh
"$runner" examples/spatial/one-sided.gastro
"$runner" --json examples/spatial/bread.gastro > profiles.jsonl
```

| Scripts | What to compare |
|---|---|
| [Turned](../examples/spatial/sear.gastro), [unturned](../examples/spatial/unturned.gastro) | Swap the boundaries at 180 s in the turned slab. At 360 s compare centre temperatures and which side is dry, then inspect carryover. |
| [Slow](../examples/spatial/slow.gastro), [prolonged](../examples/spatial/prolonged.gastro), [joint](../examples/spatial/joint.gastro) | Compare gradual heating, continued contact and the curved exterior of an idealised cylinder. |
| [Thin](../examples/spatial/thin.gastro) and [thick](../examples/spatial/thick.gastro) | Two-sided contact at 85 °C. Compare the central cells at matched times, area, potato density and 1 mm spacing. |
| [One-sided](../examples/spatial/one-sided.gastro) and [insulated](../examples/spatial/insulated.gastro) | One heated face for five minutes. The second script then insulates both faces. Compare the energy ledger and the redistribution of internal heat. |
| [Sphere](../examples/spatial/sphere.gastro) | Radial heating through a water-impermeable outside boundary. Each shell has a different volume. |
| [Drying](../examples/spatial/drying.gastro) | Follow a 6 mm carrot slice exposed on both sides to warm air. Compare evaporated water, vapour enthalpy and moisture gradients. |
| [Bread](../examples/spatial/bread.gastro) | Knead and proof, then bake a fixed 40 mm slab for 30 minutes. Inspect local gelatinisation, water content, browning and damage at five-minute intervals. |

## Read and export

Readable reports show selected quantities, including volume in litres, representative particle size in millimetres and moisture as a percentage. Texture, flavour, browning and damage indices are dimensionless. Compare them across treatments of similar material. The simulation cannot determine food safety or nutritional suitability.

`--json` emits one complete JSON object per line. Before spatial projection, each object has a `label`, every field of the public `Observation` record, `moisture` as a mass fraction, `dissolvedCo2Kg`, `bubbleCo2Kg` and `residualKg` as the mass accounting discrepancy. The nested objects are `compositionKg`, `texture`, `sensory`, `traits`, `ledger` and `modelMemory`. Maps are sorted by key. SI units apply, with temperatures in °C. Digits support programmatic comparison and carry no claim of physical precision. The last object always has the label `final` on success, even if the previous command was an inspection. Python's standard library can read the exported stew data directly.

```sh
python3 - <<'PY'
import json
with open("stew.jsonl", encoding="utf-8") as rows:
    for line in rows:
        r = json.loads(line)
        print(r["label"], round(r["temperatureC"], 1), round(r["ledger"]["evaporatedKg"], 4))
PY
```

For a three-hour example use `"$runner" --json examples/long-proof.gastro`. The first inspection is immediately after kneading. Subsequent readings are 1800 s apart. The last reading is the end of the proof. The two CO₂ phases sum to `compositionKg.CO2`. Cumulative production and loss are `ledger.generatedCo2Kg` and `ledger.ventedKg`. See the [historical proof comparison](retention.md) for interpretation.

### Read a spatial export

Each spatial line contains `label`, the currently configured `low` and `high` boundaries and every field of `SpatialProfile`. Detect a spatial line by the presence of `geometry`. Boundary fields show settings as of the inspection, while `balance` accumulates all preceding spatial intervals.

* Top-level `seconds` measures time since projection. `massKg` and `waterKg` are totals. `meanTemperatureC` uses local heat capacities as weights.
* `geometry` reports `kind`, `lengthM`, `scale` and the cell count. The scale is one face area, cylinder height or 1 for a sphere. `transport` reports material settings.
* `cells` runs from low to high coordinate. Each element includes `centerM`, `volumeM3`, `conductivityWPerMK`, `diffusivityM2PerS` for water, `thermalDiffusivityM2PerS` and a nested `food` reading. Use `food.temperatureC` for the cell average and `food.moisture` for the wet-basis water fraction. An outer cell average refers to a finite layer. It need not equal the exact boundary temperature.
* The nested `food` reading includes the cell's local composition, texture and sensory estimates and carries the preparation history. Use top-level `balance` for the spatial system. It separates `lowHeatJ` and `highHeatJ`, `lowEvaporationKg` and `highEvaporationKg`, `boilingKg`, vented gas, vapour enthalpy and conversion terms. Check `balance.residualKg` and `balance.residualJ` for closure.

Print the bread example as a long-form table for plotting. Each row corresponds to one actual cell at an observation time.

```sh
python3 - <<'END'
import csv, json, sys
out = csv.writer(sys.stdout)
out.writerow(["seconds", "position_mm", "temperature_C", "water_pct", "browning"])
with open("profiles.jsonl", encoding="utf-8") as stream:
    for line in stream:
        profile = json.loads(line)
        for cell in profile.get("cells", []):
            local = cell["food"]
            out.writerow([profile["seconds"], 1000 * cell["centerM"],
                          local["temperatureC"], 100 * local["moisture"],
                          local["sensory"]["browning"]])
END
```

The installed launcher exits with status 0 on success, 1 for I/O failures and 2 for invalid requests or simulation inputs. Diagnostics go to standard error. Invalid commands include the source and line number. Observations stream as they are produced, so always check the exit status before consuming the full export. Use `Mixture.save()` and `Mixture.restore(...)` in Java to checkpoint and resume internal state. Use `SpatialFood.save()` and `SpatialFood.restore(...)` or their `PorousFood` counterparts for projected systems, supplying the next boundaries when advancing. CLI reports contain observables only.
