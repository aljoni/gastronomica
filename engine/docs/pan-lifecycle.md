# An independent pan, cooking medium and specimen

A plate can warm up before any food is present. Fat and water in the pan continue heating or cooling after the specimen leaves. The clocks for the plate, an optional [cooking medium](medium.md) and each specimen record their respective ages. Insertion, detachment and returning to the pan take zero simulated time.

## A complete example

From `engine/`, use Java 21.

```sh
./gradlew :core:jar
java -cp core/build/libs/gastronomica-0.10.0.jar examples/EmptyPan.java
```

[EmptyPan.java](../examples/EmptyPan.java) prints CSV. For a 700 J/K finite plate starting at 22 °C, a 900 W power cap and 2.5 W/K loss, these are representative simulation outputs. Plate capacity follows the [0.6 plate scenario](pool.md). Power and loss are illustrative engineering inputs, without appliance calibration. The new power cap lets the unloaded example reach a higher target than the original 500 W trial. The old trial remains available.

| Event | Plate age s | Plate °C | Charge g | Strip age s | Strip g | Exudate in pan g |
|---|---:|---:|---:|---:|---:|---:|
| Empty | 0 | 22.00 | — | — | — | 0 |
| Preheated | 180 | 180.00 | — | — | — | 0 |
| After 45 s with 15 g butter | 225 | 180.00 | 12.315 | — | — | 0 |
| Immediately after lifting the strip | 345 | 180.00 | 12.315 | 120 | 25.584 | 0.660 |
| After 60 s separate cooling | 405 | 147.65 | 12.315 | 180 | 24.241 | 0.295 |

The remaining mass of the added charge and the exudate are separate. The thermostat can maintain the setpoint under these loads. Changing the setpoint to room temperature turns off heating while the plate is hotter. Cooling is passive. The prescribed alternative, created without `finite`, has zero thermal inventory and responds to a new setpoint instantly.

## Ownership and reuse

* Keep the return value of `PanPool.advance`. The returned plate is immutable. Supply no patches to run it empty, or any number of distinct owned slab patches fitting its 0.040 m² footprint. Supplied mutable slab states advance in place on success. Each may have an independent age. The shared turn direction and on/off status apply to all submitted patches. Omit a specimen to stop its exposure and advance its separate cooling boundary yourself.
* To use [a mechanical strip](strip.md), construct `StripAssembly.start` with feedback enabled and a null pool. Place it with `var loaded = specimen.attach(plate)`. The plate supplies the setpoint, the specimen supplies its contact coefficient, orientation and air boundary. Advance only the returned object while attached. `loaded.advance(seconds, maxStep, roomC)` couples the plate to the room independently of the local air over the strip. The older two-argument form uses the specimen air temperature for both.
* `var pair = loaded.detach(air)` returns an independent `pair.pan()` and a resting `pair.specimen()` with both faces in air. No liquid is transferred by this instantaneous operation. Reuse either with another compatible partner. The most recent transfer observations still refer to the last time step. Advance the new state before attributing a flux to it.
* Alternatively keep the strip and plate on the same timeline with `change` and `onPan=false`. The plate and charge continue while the specimen cools separately. Lab uses this path, with one specimen per session and one optional fresh charge. A new empty session starts at ambient temperature. Once inserted, the specimen can move between the board and pan. The strip presets retain coupled contact. The flat multi-column preset uses the same pool with its lipid outlets closed.
* A snapshot can branch a numerical experiment. In one physical history never reuse the same input after consuming it in a later state. No global registry identifies duplicate physical objects. Several strips competing for the same plate at the same instant, liquid mixing, splashing, sticking and carried film on removal are outside this model.

## Balance and persistence

`PanBalance.of(plate, initialPlateC, profiles)` takes the **original** plate temperature and one current `MoistureProfile` per column ever introduced, including those subsequently removed. Keep the profiles of prior loads if you reuse a pan. The accounting scope starts at each column’s spatial projection, so earlier bulk preparation is separate. A column with prior capture by another pan requires a wider accounting scope. The supplied single-plate balance cannot reconcile it.

```text
input mass    = initial column masses + initial charge mass
stored mass   = columns + remaining charge + collected water and lipid
net export    = column evaporation − condensation + vented CO₂
                + total drip − collected drip + evaporation from both films
mass residual = input mass − stored mass − net export

initial J     = initial columns + initial charge + plate capacity × initial °C
stored J      = current columns + charge + receiver + plate capacity × current °C
net heat J    = heater supply − plate loss + air heat to both films
                + column face, edge, link and model conversion terms
                − direct plate and both film heat transfers to columns
net export J  = column vapour and gas enthalpy + total drip J − collected drip J
                + vapour enthalpy from both films
residual J    = initial J + net heat J − stored J − net export J
```

All modelled lipid drainage reaches the receiver. Its sensible energy crosses an internal interface. Neither term counts as an export. Condensation and cooling can make net signed terms negative. The plate uses a 0 °C reference. See the [receiver equations and adverse lipid comparison](pool.md) for the underlying assumptions.

The original `start` still requires synchronized clocks when a pool is supplied directly. `attach` explicitly accepts different ages. GSTR v1 remains the encoding for synchronized states. GSTR v2 preserves the same payload with distinct clocks in the existing plate and column records. Old readers reject v2. After detachment persist plate and strip separately. Lab's independent sessions use GLAB v4 with empty and strip flags, then the existing strip payload or flat columns and a complete GPOL plate. Older GLAB experiments retain their previous formats and physics.

[PanLifecycleTest](../core/src/test/java/org/gastronomica/PanLifecycleTest.java) checks passive cooling and power-limited heating against the backward Euler recurrence, separate clocks in either order, preparation before insertion, reuse with a second specimen, persistence and whole-system residuals. [PanSessionTest](../../labs/macos/Tests/PanSessionTest.java) exercises all three Lab pan presets. These checks verify numerical accounting and replay. They do not establish the physical accuracy of drainage, film contact, appliance heating or any food-safety outcome.
