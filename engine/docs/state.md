# Checkpoint format and resumption

## Porous GMST version 4

Core 0.7 writes GMST 4 only for [aerated slabs](oven.md). GMST 1–3 remain readable and earlier writing paths retain their byte layouts. GMST 4 uses the GMST 2 layout with the GMST 3 pair of doubles for lost lipid kg and J immediately after the split drip heat fields. Zero lipid loss is allowed in version 4. The earlier dehydration law must have both parameters zero. After all cell frames and before the CRC, each cell in ascending index order contributes two binary64 values, current volume in m³ and peak thermal connectivity in [0,1]. The immutable slab dimensions in the header are the reference. The moving faces and current free-volume contributions are reconstructed from history and cell state. The previous fixed-grid export is rejected because downgrading would discard geometry history. The size limit remains 400000 bytes.

Save oven clock and all settings separately with the assignment of specimens to environments, rack conditions and control events. Omission from an oven step leaves a slab unchanged. Advancing the rack does not advance the oven.

## Other versions

Core 0.6 adds [GSTR 1 for assemblies](strip.md) with nested column histories and [receiver checkpoints and lipid accounting](pool.md). Preserve any charge, support orientation, external settings and receiver time together with the food. Standalone column frames do not encode the assembly. Read old sections at their stated versions.

Use `Mixture.save()` for persistence. Supply the bytes to `Mixture.restore` without any ingredient catalogue. The CLI's JSON Lines export is intended for analysis, and omits private restart data.

```java
byte[] saved = batch.save();
Mixture branch = Mixture.restore(saved);
branch.advance(60, new Environment(90, 3, 0.0001, 0.1));
```

If the batch used extensions, pass instances with the exact same keys and order to `restore(saved, model1, model2)`. Model code lives in the host. Keys must identify parameter sets as well as implementations. External ingredient definitions are needed only when adding new material. The format embeds the projected constituent and trait state. It carries neither ingredient provenance nor commands, future environmental conditions, output history or code for previous scientific models. Preserve the library version and application inputs for reproducible archival work.

## Version 1

[Checkpoint.java](../core/src/main/java/org/gastronomica/Checkpoint.java) uses Java DataOutputStream big-endian order. Each real is one IEEE 754 binary64 value. A checkpoint without extensions is 432 bytes. The whole message must be at most 8192 bytes. Exact order is fixed.

| Field | Encoding |
|---|---|
| Magic | Four ASCII bytes `GAST` |
| Version | 32-bit signed integer 1 |
| Parameters | Four reals for `maxStepSeconds`, `fermentationScale`, `browningScale`, `dryingScale` |
| Extension count | 32-bit signed integer, 0 through 64 |
| Extension entries | For each registered model in order, unsigned 16-bit key length, that many ASCII bytes, then one real for memory |
| Constituent amounts | 15 reals, kg each, in the order below |
| Dynamic fields | 33 reals, in the order below |
| Integrity check | 32-bit CRC32 over all preceding bytes |

Constituent amounts follow the version 1 `Component` order.

```text
WATER PROTEIN FAT STARCH GLUCOSE SUCROSE LACTOSE FIBRE
SALT MINERALS OTHER ETHANOL CO2 MAILLARD CARAMEL
```

Dynamic fields follow this order.

```text
seconds temperatureC surfaceC iceKg
glutenKg coagulableKg yeastKg emulsifierKg susceptibleKg
buffer ph particleSizeM specificVolume umamiKg
fatMeltC denaturationC
uniformity hydration gluten gelatinized
denatured coagulated dispersed skin degradation
inputKg evaporatedKg ventedKg drainedKg skimmedKg
generatedCo2Kg heatJ vaporEnthalpyJ
```

`buffer` is the sum of buffer capacities in mol per pH unit. `specificVolume` is m³/kg of nominal gas-free material. `umamiKg` is a flavour weight multiplied by mass. `skin` is fractional surface drying. `susceptibleKg` is the remaining accessible starch-equivalent budget. `yeastKg` is an active dry equivalent. `temperatureC` is bulk temperature. See [the API](api.md), [mechanical and structural model](structure.md) and [chemistry](chemistry.md) for the other quantities and weighting rules.

The decoder checks length, CRC, magic, version, extension identity, field ranges, finite values, ice/temperature consistency, substrate limits, protein ordering, net mass and gas balances and trailing bytes. Ledger tolerance is `max(10⁻¹⁸ kg, inputKg × 10⁻¹⁰)`. The engine rejects unsupported versions with `IllegalArgumentException`. CRC catches accidental corruption and supplies no authentication. Persist an entire checkpoint atomically at a host-controlled boundary. Decode trusted data and use the same model version to resume. The checkpoint has no automatic migrations and does not encode the library release.

## CO₂ compatibility in 0.2.0

The version 1 layout is unchanged. CO2 stores all retained carbon dioxide. Its [dissolved and bubble fractions](retention.md) are derived from current temperature, liquid water and CO2 whenever they are needed. Reading a 0.1.0 checkpoint preserves recorded masses, including vented mass. Calculated volume, aeration and future dynamics can differ immediately. Keep the library version alongside the checkpoint for exact historical replay.

## Spatial frame GSPT v1

`SpatialFood.restore(bytes)` accepts the [spatial format](../core/src/main/java/org/gastronomica/SpatialCheckpoint.java). All multibyte primitives use Java big-endian order. Versions of GAST and GSPT are independent. Neither decoder accepts the other's outer format. Version 1 has the following order.

1. ASCII `GSPT`, int32 version 1, `writeUTF` geometry enum name, two doubles (coordinate length, scale), int32 cell count.
2. Three doubles (diffusivity at 60 °C, activation energy, conductivity override), boolean transformations.
3. Twelve doubles for spatial seconds, initial kg, initial J, low and high heat J, low and high surface evaporation kg, boiled kg, vapour J, CO₂ vented kg, gas J and conversion J.
4. In increasing coordinate order, one int32 length and a GAST v1 frame per cell. Only the 432-byte frame without extensions is accepted. Cell parameters must match. The projected skin history is zero. Temperature and surface temperature coincide.
5. A CRC32 over all preceding bytes as a 32-bit integer. Decoder size bound 250,000 bytes. Count, density, thermal domain, trailing bytes and balance checks apply.

The spatial clock starts at projection. Local GAST clocks retain time before projection. Supplied face settings, planned turns, metadata, observers and solver scratch space are excluded. Store future forcing and catalogue provenance separately. Standalone resumption needs no files. See [the example](spatial-api.md) and keep the library release fixed during comparisons.

## Porous GMST version 2 and cooking media

Core 0.5.0 writes GMST 2 and reads 1 or 2. Use `PorousFood.save()` and `restore(bytes)`. Keep the v1 order below with the following insertions.

* Geometry encodes the **reference** grid. After cell count come collapse and area exponent doubles, then the boolean complete thermal exposure history flag.
* After conversion J come signed interzone and edge J, low and high integrated area times in m² s, low and high drained kg, and low and high drain enthalpy J, all doubles.
* After each peak temperature come the cell's reference water kg and cumulative dimensionless protein exposure, both doubles. The reader recomputes physical faces from reference volume and water change. A save and restore has no interpolation step.
* Old heated frames stay fixed. They start new intensity and face-traffic histories at import with `completeDecompositionHistory() == false`. The real cumulative total heat and drainage ledgers survive. `legacyFixedFrame()` supports comparison to historical single-column recordings by omitting new diagnostics. Never use it for new experiments.
* Preserve both columns and boundary schedules together for a radial pair. [GMED](medium.md) is a separate frame for a cooking medium. The host is responsible for associating checkpoints, elapsed clocks and exposure changes. The library never serialises UI objects.

## Porous GMST version 1

Use `PorousFood.save()` and `PorousFood.restore(bytes)`. Prior GAST and GSPT readers remain independent. The [codec](../core/src/main/java/org/gastronomica/MoistureCheckpoint.java) writes big-endian Java primitives. No host metadata, boundary schedules or applied flags are included beyond the material and solver parameters. Reapply the intended boundaries and drains at each advance.

1. Four ASCII bytes GMST, version int 1, geometry kind via writeUTF, length and scale doubles, cell count int, D60, activation energy and conductivity doubles, transformation byte 0 or 1.
2. Sixteen doubles in order for elapsed spatial s, initial kg and J, low and high heat J, evaporated, condensed and steam kg, net vapour J, drip kg and J, internal vapour and liquid kg, escaped CO₂ kg and J and conversion J.
3. Per cell in increasing coordinate order, all 13 [material fields](../core/src/main/java/org/gastronomica/MoistureMaterial.java) as doubles in declaration order, actual temperature and peak temperature in °C, inner length int and GAST v1 cell frame. The inner temperatures are zero-reference placeholders because that older format rejects condensed water hotter than 100 °C. The outer GMST record alone supplies the cell temperature. No ice, bulk proxy skin or process extensions are allowed. Inner solver parameters must agree. Activity and the water partition are derived afresh.
4. CRC32 int over preceding bytes. Maximum 400,000 bytes, individual inner frames capped at 8192. Readers check lengths, versions, bounds, flags, ledgers and trailing data. Checksums detect accidental corruption. Treat snapshots as trusted scientific input and preserve exact library version and externally applied conditions for replay.
