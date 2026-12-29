# What the records establish

[Initial gates](Plan.md) · [Solid calculation](solid/Results.md) · [Free liquid](liquid/README.md) · [Pressure filter](press/README.md) · [Measured assays](evidence/README.md)

## What is reproducible

The ordinary suite checks analytical references, failed cases, two independent transport calculations, mechanical restoration, the expression ODEs, measured assay reductions, numerical wetting controls and fresh-process resumes. The separate NumPy command below repeats the coupled nonlinear assembly. The more expensive sweeps and alternative arithmetic have their own commands in the linked notes.

```sh
python3 -IB solid/oracle.py ../xii-run/body/snapshot.txt
sh solid/test.sh ../xii-solid extended
sh liquid/test.sh ../xii-liquid extended
```

Exact digests use OpenJDK 21.0.13.1 Apple Silicon. [verify.py](verify.py) checks the ordered concatenation of binary SHA-256 digests of every A and B state against [the reference list](results.sha256). Compare per-step CSV records on other systems. Hashes detect differences. They do not authenticate producers. The pressure projection test checks its tolerance in memory, before nine-significant-digit CSV rounding. Re-running with a different physical sampling interval can change step partitioning.

### Restart and presentation

* GMAT-1 is one line with experiment, resolution n, interval count, duration in seconds, decision index, A input and B input. A stays constant. B is identical through the decision, then uses its own value. HEAT sets the bath in °C, PRESS sets nominal load in Pa, TILT and COLUMN set the body-force direction in degrees. HEAT runs under gravity without imposed load. PRESS uses a 15 °C base. See the two Core descriptions for constants. The 36-interval [column control](lab/Benchmark.gmat) changes at 60 ms, matching the numerical benchmark. [COLUMN](lab/COLUMN.gmat) uses 60 intervals, n = 6 and a 36 ms decision. The interactive column default uses n = 4 and 60 intervals.
* GTAPE-1 contains the input and full binary solver checkpoints in time order. Shared states are written once. Each pair chains the prior digest with both state hashes. The reader checks version, configuration, initial condition, lengths, integrity, clocks and canonical re-encoding. The CLI journal writes a compressed temporary file and renames it after close at each complete pair. Keep the entire journal. A new process can resume the contiguous verified prefix. A corrupt committed checkpoint stops recovery. A partial temporary file is never scientific input. This is interruption recovery without a guarantee against hardware loss or maliciously constructed files. Use one writer.
* At 29/50 in TILT a fresh JVM resumes after the reversal. Completion repeated with existing records must also match. Seven paired projects were checked for exact branch equivalence, a second B intervention that reproduces A and refusal of corrupt records. Desktop cancellation leaves the previous completed pair. Use the headless journal for durable progress. Only complete pairs are exposed in the window.
* The CLI estimates storage in memory, and the interactive plan reserves space for concurrent histories. Choose n and interval count according to heap, disk and available time. Larger runs need an appropriately sized JVM. Neither bounded heap planning nor the journal provides automatic space reclamation. A full disk can leave an unfinished file. Retain the verified prefix and resume with space available. No 3D adaptive computation or GPU acceleration is claimed.

### Rendering contract

MCAM-1 takes the experiment type and ordered keys. Times are screen seconds and physical seconds. Yaw and elevation in degrees and the orthographic zoom use smoothstep between keys. Time maps linearly and the prior scientific sample is held at each frame, with a 10⁻¹⁰ index roundoff allowance. Field, axis and side are cuts. Percent retained changes in rounded steps on a shared axis. The specimen cut retains whole reference layers from low X, high Y or low Z. Liquid cuts test current marker centres. Side 0, 1 or 2 chooses A, B or both. Caption text is editorial. All scientific numbers are read from the run. Ensure a camera's editorial title suits any edited inputs.

Each bilinear boundary face is shown as four triangles meeting at its centre. No coordinate magnification. Integrated signed volume differs by less than 1.4 × 10⁻¹⁴ relative from the retained hexahedral volume on the sampled camera tests. Orientation, linked depth picking and colour never write to the solver. Each spherical marker symbol has the nominal parcel volume. Overlap and protrusion mean that the displayed union has no physical volume interpretation. Use raw points, marker counts and the tabulated mass. Counting marked pressure cells as filled overstates the benchmark column volume by 35.94% at n = 4 and 180 ms.

Material view uses amber faces or teal symbols, a fixed light in camera space and an orthographic depth buffer. The base outline and grid are illustrative. Field colours interpolate in display RGB across #392469, #305e9b, #008d9b, #55b781, #e4d363 and #fff4bf. The palette saturates at its labelled endpoints. Exact readouts and exported field values are unbounded by those colours. Solid fields are cell temperature (15–45 °C), retained active liquid percentage (0–100), compression (−50 to 250 Pa), and percent reference volume (50–150). Liquid fields use 20–55 °C, binary origin, incoming grid pressure (0–650 Pa), and speed (0–1 m/s). The pressure sample precedes final advection. The presentation drawing has no control over physical timestep, temperature, applied force, or interface classification.

### Cost of a saved pair

M2 Max, 32 GB, JDK 21, 1 GiB Java heap limit. One trial per row on a shared workstation. Wall includes the calculation and compressed journal. Peak process RSS additionally includes loading and checking the completed tape in the initial writer. These are observations during development, without rendering. Later resource guards release the writer before reloading. See the domain-specific references for single-run timings and convergence.

| Pair | Duration | Wall s | Peak RSS MB | GTAPE bytes |
|---|---:|---:|---:|---:|
| HEAT 4³ | 200 s | 1.79 | 102 | 598740 |
| Shape 8³ | 200 s | 48.94 | 230 | 3656207 |
| Cooling 6³ | 240 s | 11.02 | 165 | 1606540 |
| Reverse, 13824 markers | 0.50 s | 3.95 | 585 | 27539126 |
| COLUMN, 3456 markers | 0.18 s | 1.07 | 423 | 1709799 |

**Limits.** Zero net inventory drift cannot establish correct interface motion. The liquid transfer dissipates and sometimes injects mechanical energy. The synthetic deformation has a strict connectivity certificate, permanent residual stiffness, a sliding guide and a reversible constitutive response. The pressure filter prescribes accessibility. None predicts culinary rupture, oil separation under gravity, pan wetting, frictional contact, flavour or safety. A higher grid count can change an answer without making it more physically accurate.
