# Does a visible opening imply a shared gas cavity?

**A section can show adjacent openings while the two cells retain very different pressures.** Each recorded cell has a single gas state. The radial transport model uses porous conductance across coincident faces. It has no separate free-flow law for a common cavity. The checks below measure where that distinction matters.

## Reproduce

Run [overlap.py](overlap.py) with Python 3.9+ after the [field audit](audit.py), using the directory containing the new study's `inputs.csv`, `fields.csv` and `traces.csv`. The script creates two files exclusively.

```sh
python3 -B kitchen/v/overlap.py "$DEST"
```

`overlap.csv` gives every 20 s section from 0 to 1,500 s for both door conditions with and without the additional slit outlet. `overlap.txt` summarises all 30 preparations. The first maximum in time wins ties. A missing exposure or pair gives a zero magnitude and a summary time of zero. The results describe **sampled states**. A finer record can show larger extrema or events between samples.

## Geometry test

For a recorded gap from height a to b, the edge facing a neighbour of height H has directly exposed height max(0, b − max(a, H)). At the outer wall H is the 30 mm rim. The centreline has no edge area. Sum 2πr times exposed height over all such faces for `area_mm2`. The script verifies that each face partitions into exposed and hidden intervals. It checks each section's total slit volume against the independent trace, using the current annular area times the gap height. Synthetic tests cover a two-ring path, endpoint contact and exposure above the rim.

Two gaps on opposite sides of the same radius are adjacent if their intervals overlap by a strictly positive length. The graph starts at every directly exposed gap and follows all such links. It ignores resistance, films, azimuthal structure and the time needed for gas to travel.

- `direct` counts slits with at least one exposed edge. `reachable` includes these and any further slits found along a path. The corresponding mL columns sum whole slit volumes once each. They indicate geometric access only. No gas is transferred by this audit.
- `peak_height_mm` reports the tallest directly exposed edge. Its indices are zero-based. A neighbour index equal to the ring count denotes the rim. Missing indices are −1. `direct_gauge_abs_Pa` is the largest absolute departure from 101,325 Pa among all directly exposed slits.
- `pair_jump_Pa` is the largest absolute cell pressure difference across an overlap. `pair_height_mm` and the two cell indices refer to that pair. The outer ring immediately follows `inner_ring`. The final two columns independently select the widest overlap and its pressure difference.

## Corrected spatial study

The reference uses no extra outlet at a slit revealed by a step in height. The alternative applies additional relief in proportion to the exposed fraction of the slit edge where an outlet is absent. Both retain the wall release mechanism. The door intervention runs from 480 to 500 s. Each row covers 76 sections. “Indirect” counts sections with at least one further slit reached from a directly exposed slit.

| Run | Direct sections | Indirect | Tallest exposed edge (mm) | Peak direct pressure departure (kPa) | Largest pair difference (kPa) | Overlap at that difference (mm) |
|---|---:|---:|---:|---:|---:|---:|
| closed | 37 | 24 | 4.410 | 29.900 | 90.408 | 0.0389 |
| opened | 36 | 25 | 4.406 | 30.101 | 90.507 | 0.0413 |
| exposed | 37 | 1 | 0.399 | 10.891 | 88.602 | 0.0319 |
| exposed_door | 36 | 2 | 0.437 | 11.279 | 88.500 | 0.0342 |

In the closed reference, the largest pressure difference occurs at 960 s in the lowest cells of rings 2 and 3. The overlap is extremely small. At 980 s even the widest overlap of 15.706 mm shows a 3.496 kPa difference. At 1,140 s the section shows a 4.442 mm local opening in ring 1, cell 14 (inspector ring 2, layer 15). Only 4.410 mm projects above its neighbour. With the additional outlet, the same cell has a 0.063 mm opening at that instant.

These differences depend on the outlet and transport assumptions. A connected shape in the inspector cannot establish a shared physical pressure, a measured leak rate or structural stability. Resolving those questions requires information on separating films, actual opening dimensions, persistence and gas conductance. No physical measurements entered this comparison.
