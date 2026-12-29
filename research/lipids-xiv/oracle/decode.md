# Independent readback of Into the Pan

[decode.py](decode.py) reconstructs quantities and checks conservation directly from the saved binary states. It uses Python 3.9+ and the standard library, independently of Java and the native viewer. It reads local trusted results without writing or correcting them. Allow memory for one full pair and the associated mesh derivatives.

Run with the directories holding paired recordings and tables. A list of stems selects specific experiments. Omitting that list checks all eleven.

```sh
python3 -IB decode.py Examples Tables First Turn Cool
python3 -IB decode.py Examples Tables
```

For a fresh run, place copies of `record.gplate` and `observations.csv` under a shared stem such as `sample.gplate` and `sample.csv`. Include `sample.gpan` to cross-check the editable plan. Supply the containing folder twice followed by `sample`. A mismatch exits with an error. The printed final SHA-256 identifies the uncompressed paired history and plan.

## What is reconstructed

* Check the gzip stream, big-endian fields, sizes, nested SHA-256 digests and chained pair fingerprints. Both arms enter the chain even where a common state appears only once. Accept only PLATE-1 with PAN-1, rig revision `0x50523102`, guide-Q1/1 and pan-film/2. The earlier floating-overlap pilot is intentionally incompatible. Digests check integrity only.
* Rebuild the planned heating and orientation changes, solver clock, split intervals of at most 0.25 s and body step count. Compare the archive with all 61 CSV columns including arm and checkpoint digest. Film step and underflow counts are read from state, checked for monotonicity and compared with the table. The decoder does not reintegrate the flow.
* Recover node positions from displacements in the plate frame. Check the base and side guides, footprint bounds, positive symmetric part of the deformation gradient at each corner, and determinant signs at the eight Gauss points. Integrate the elastic energy, signed volume and axial compression using the elastic gradient after directional set. Evaluate basal area by the oriented polygon formula for both contact laws. The CSV reports actual footprint even when the contact conductance uses reference area.
* Reconstruct temperatures from enthalpy and current phase inventories. Check the body phase interval including the elastic contribution, capacity, available source strip, nondecreasing withdrawals and cumulative plastic heating. Reconcile the retained and released active mass with the initial 20% active share of a 7.2 g specimen. Each bisected source element contributes equally to the original lower and upper halves.
* Read all film columns, including those below 1 µm. Check blocked cells, depths, mobile and frozen masses by origin, enthalpy consistency with the chosen phase law, both spatial moments, the two origin-specific x centroids, and coverage and front distances at 1 and 10 µm. The centroids use plate coordinates. Front distances start at the guide and use the furthest qualifying column's right edge. These diagnostics do not recover individual material paths.
* Sum each region's mass moments. The potential per unit mass is `az z − ax x − ay y` with positive normal magnitude az. The film centroid is at half column height. Orientation changes occur before motion, so the change of the potential coefficients dotted into the **preceding** mass moment gives independent support work for each region. Check film potential against filling, support work and dissipation. Check exported potential against filling and irreversible link loss. All potentials use one common datum.
* Reconcile specimen, film and plate heat. Plate energy relative to 15 °C is `12 (T − 15)` J. Heater and air both see the same old plate on each substep. Eliminating that unknown temperature sum gives `ΔQheater − 30 ΔQair = 0.6 (Tbath − 15) Δt` over a constant-bath observation interval. This directly tests the scheduled source. Check the isolated body first law and the coupled system balance. Plastic heat is already inside the specimen. Adding the withdrawal energy or plastic conversion again would double-count it.

## Acceptance

Exact checks include timestamps, solver step count, arm, archive lengths, digest and CSV headers. A centroid of zero mass must be marked NaN. Absolute tolerances in exported units are 10⁻⁷ Pa for peak axial stress, 10⁻¹⁰ J for energy columns, 10⁻¹² kg for mass and origin residual columns, and 10⁻⁹ for remaining floating columns. Independent conservation checks require mass and origin residuals below 10⁻¹² kg, gravity and tilt work below 10⁻¹⁰ J and heat, source and total energy below 10⁻⁸ J. These are numerical tolerances, with no implied measurement uncertainty.

| Example | Arm observations | Maximum absolute system energy residual, J |
|---|---:|---:|
| Again | 542 | 1.5234 × 10⁻¹¹ |
| Barrier | 482 | 6.9094 × 10⁻¹² |
| Branch | 362 | 6.5370 × 10⁻¹² |
| Cold | 242 | 2.4158 × 10⁻¹² |
| Contact | 362 | 1.7621 × 10⁻¹¹ |
| Cool | 722 | 1.7735 × 10⁻¹¹ |
| Diversion | 602 | 1.8335 × 10⁻¹¹ |
| First | 482 | 1.6541 × 10⁻¹¹ |
| Gate | 362 | 1.7621 × 10⁻¹¹ |
| Tilt | 402 | 5.2489 × 10⁻¹² |
| Turn | 402 | 2.2363 × 10⁻¹¹ |

All 4,962 arm observations passed in the revision 2 run. Largest absolute discrepancies were below 2.17 × 10⁻¹⁸ kg for material, 6.09 × 10⁻¹² J for heat transfer, 2.75 × 10⁻¹⁹ J for gravity, 6.31 × 10⁻¹⁹ J for orientation work and 1.14 × 10⁻¹¹ J for the bath relation. Tampering tests on in-memory copies rejected a modified header with both stale and recomputed outer digests and six separate altered table entries.

The test verifies the recorded states and internal consistency of their ledgers. It cannot establish every intervening substep, detect every possible coherent alternative history or establish experimental accuracy. Recalculate from the original project to test solver reproduction. Retain complete checkpoints for any future restart.
