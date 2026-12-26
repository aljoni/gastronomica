# Baking from the command line

From `engine/`, use Java 21 to run the [complete example](../examples/loaf.oven). The scenario writes one JSON object per inspection followed by an automatic `final` observation.

```sh
./gradlew :cli:installDist
runner=cli/build/install/gastronomica/bin/gastronomica
"$runner" --oven examples/loaf.oven > loaf.jsonl
```

For a compact table using Python 3, read the specimen age, centre temperature, thickness and mass.

```sh
python3 - <<'PY'
import json
with open("loaf.jsonl", encoding="utf-8") as source:
    for line in source:
        reading = json.loads(line)
        item = reading["specimen"]
        if item is None:
            print(reading["label"], reading["oven"]["seconds"], "s with no specimen")
            continue
        p = item["profile"]
        print(reading["label"], p["seconds"], "s", round(item["centerC"], 2), "°C",
              round(1000*p["geometry"]["lengthM"], 2), "mm", round(1000*p["massKg"], 2), "g")
PY
```

## Command language

Start with `oven`. Blank lines and text from `#` to end of line are ignored. Use `--oven -` for standard input. This mode uses the supplied wheat preparation and one-second steps to match Lab. It rejects `--strip`, `--ingredients` and `--step`. JSON output is automatic.

| Command | Effect |
|---|---|
| `oven TEMP_C [ROOM_C]` | Prescribe air, wall and tray temperatures together. Room defaults to 22 °C. Enclosure range 0–260 °C, room 0–60 °C. |
| `wait SECONDS` | Run an empty oven. This only advances the clock. A prescribed oven has no stored heat, thermostat lag or warm-up curve. |
| `climate AIR_C WALL_C TRAY_C H_AIR H_TRAY VAPOR_PA` | Change independent air, wall and tray temperatures, convection and contact coefficients in W/(m² K), and ambient water vapour partial pressure in Pa. Retains the clock and any specimen. |
| `dough KG HYDRATION INITIAL_C PROOF_S HEIGHT_M CELLS` | Prepare and immediately insert one slab. Enter mass **before** proofing, hydration as added-water mass divided by flour mass, height in metres and an integer cell count. |
| `advance SECONDS` | Run the oven and any specimen at its current location. Both time commands accept 1–86,400 whole seconds per line. |
| `out` / `in` | Move the specimen to a ventilated rack or back to the tray without resetting its history. Cooling exposes both faces to room air at 50% relative humidity. |
| `inspect LABEL` | Emit a JSON line without advancing time. The label can contain spaces. |

The default oven uses convection 12 W/(m² K), tray contact 35 W/(m² K), emissivity 0.90, vapour transfer 0.012 m/s and ambient vapour pressure 1,200 Pa. They are illustrative inputs for a prescribed cavity. The tray is impermeable. The upper face receives radiation and convection and exchanges moisture with the air. A one-dimensional slab omits exposed edges, door opening, airflow and thermal feedback on the oven.

The preparation uses dry yeast and salt at 1% and 2% of flour mass, respectively. Kneading takes 480 simulated seconds before the requested proof. This happens separately before insertion. Only the prepared mass enters the oven. In particular, 300 g of starting ingredients at 65% hydration includes the added water. The [Core preparation](../core/src/main/java/org/gastronomica/WheatDough.java) defines the model input bounds. They describe permitted numerical inputs, without implying physical validation over the full ranges.

## Reading and reproducing observations

Each line includes `label`, `mode`, `oven`, `roomC`, `location` and `specimen`. Location is `empty`, `oven` or `rack`. Empty observations contain a null specimen. The oven clock includes waiting and cooling. Once inserted, the separate spatial clock also includes rack cooling.

* `specimen.preparation.ledger` records inputs and losses through proofing. `specimen.profile.balance` starts at projection of the prepared batch and tracks later heat, evaporation, condensation and CO₂ loss. Avoid counting pre-insertion vents twice.
* `specimen.low` and `high` reconstruct instantaneous face temperatures and heat fluxes at the current boundaries. `centerC` interpolates at half the current thickness. `profile.cells` runs from the tray side to the upper face in material order and includes local thermochemical states. `setFraction` follows that same order.
* `profile.geometry.lengthM` and `facePositionsM` locate the current faces in metres. The fixed footprint, `scale`, is in m². Use the physical cell volumes for geometric comparisons. The nested mixture observations retain their separate bulk estimates.
* The [automated test](../cli/src/test/java/org/gastronomica/cli/OvenScenarioTest.java) compares the complete example with direct Java integration and checks invalid transitions, independent boundary changes and deterministic replay.

A representative 0.7 simulation at 210 °C gave the following values. The centre continued to warm for part of the rack interval while total mass fell. These are software regression observations for the stated settings. They establish neither a validated baking time nor real-world suitability for consumption.

| Location | Oven s | Specimen s | Centre °C | Height mm | Mass g |
|---|---:|---:|---:|---:|---:|
| Empty | 120 | — | — | — | — |
| Tray | 120 | 0 | 26.00 | 45.00 | 299.93 |
| Tray | 420 | 300 | 27.92 | 51.48 | 296.85 |
| Tray | 1,020 | 900 | 60.35 | 57.88 | 291.16 |
| Rack | 1,320 | 1,200 | 65.56 | 57.41 | 288.55 |
