# Independent readback of complete histories

[decode.py](decode.py) reads the saved bytes and CSV exports using Python 3.9+ and the standard library. It opens the supplied directories read-only, requires no Java runtime, uses no Java classes or numerical libraries, and makes no substitutions to repair damaged tables. Use local files from trusted calculations. This diagnostic assumes the machine can hold a complete uncompressed state and the mesh derivatives.

Run with two directories containing paired files with the same stem. For example, place `Memory.gmem` and its optional editable `Memory.gexp` in the first directory, and `Memory.csv` in the second. If a project is present the decoded project controls must agree. A list of stems after the paths selects particular experiments.

```sh
python3 -IB decode.py /path/to/Examples /path/to/Tables Memory Outflow
python3 -IB decode.py /path/to/Examples /path/to/Tables
```

Without a list the program requires all seven named examples. For a single fresh calculation that retains the original output names `record.gmem` and `observations.csv`, copy those two files into a fresh folder as `record.gmem` and `record.csv`. Pass that folder for both paths and `record` as the only stem. This is a format-specific check for MEMORY-1, MEM-1, the guided memory-Q1/1 specimen and the associated 16² tray.

## What is checked

* Decode gzip framing, paired binary records in big-endian order, nested SHA-256 digests and the chain beginning with the stored plan. Include arm A twice in the chain when a common state is stored once. Reject unexpected lengths, extra rows and data, missing states, mismatched columns or wrong arm identity. Digests detect accidental changes. They do not establish authorship.
* Independently accumulate the solver clock from the planned intervals, including subdivisions of at most 0.25 s. Check the specimen step count, the recorded film and solid clocks and the solver controls. The input observation times are not rendering cues.
* Reconstruct absolute coordinates and the elastic gradient at each of eight tensor Gauss points per element. Compute signed volume, height, current footprint, stored elastic energy, vertical compression and the first moment using remaining masses. Check determinant signs at sample points. This readback does not replace the solver's stronger corner admissibility test.
* Recover temperature using the current heat capacity and retained active liquid f−z. Check phase bounds, the equilibrium interval, remaining pore capacity and zero base displacement. Reassemble crystalline, mobile and received mass independently. Compare the two recorded provenance labels with the withdrawn lower and upper material halves. A bisected origin cell contributes equally to both.
* Integrate film depth, temperature availability, receiving mass, enthalpy and gravitational potential over the full finite-volume grid. All nonzero inventories enter, including depths below the display threshold. Reconcile transferred heat, manifold loss, tray dissipation and the specimen plus receiver first law. Plastic heating is internal. Drag and link losses leave the model.
* Check all 40 exported columns. The legacy `mean_travel_mm` field is the tray's horizontal mass centroid relative to its lower x edge. Its inlet centroid is 2 mm. It does not resolve a parcel trajectory. `mean_C` is an arithmetic reference-cell mean and does not reweight depleted cells.

## Acceptance and results

Arm, times, step counts, record length and digest must match exactly. An empty tray requires the explicit missing value NaN for centroid. Absolute numerical comparison limits in exported units are 10⁻⁷ Pa for peak compression, 10⁻¹⁰ J for energies, 10⁻¹² kg for the mass residual and 10⁻⁹ in the recorded units for other floating columns. The independent physical ledgers require mass differences below 10⁻¹² kg, enthalpy transfer and global energy residuals below 10⁻⁸ J, and gravitational transfer differences below 10⁻¹⁰ J. These are numerical tolerances.

| History | Arm observations | Largest absolute total energy residual, J |
|---|---:|---:|
| AtRest | 602 | 2.327 × 10⁻¹¹ |
| Cooling | 362 | 1.587 × 10⁻¹¹ |
| Cycles | 722 | 2.394 × 10⁻¹¹ |
| Memory | 602 | 2.317 × 10⁻¹¹ |
| Outflow | 422 | 2.253 × 10⁻¹¹ |
| Sealed | 242 | 5.742 × 10⁻¹² |
| Unload | 242 | 6.848 × 10⁻¹⁹ |

All 3,194 arm observations passed on the reference run. Across all histories the largest material discrepancy was below 4.34 × 10⁻¹⁹ kg, the heat-transfer discrepancy below 1.97 × 10⁻¹² J and the gravity discrepancy below 1.26 × 10⁻¹⁸ J. These numbers check the consistency of stored results. They cannot determine whether the prescribed inputs produced a particular history. Recompute from the editable inputs for that test. A CSV table or a rendered frame cannot restore the underlying state. This verification is independent of physical validation.
