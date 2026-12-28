# Lipids V · Do matching centre temperatures mean matching histories?

> For exact historical comparisons use the [pinned study runner](../README.md#reproduce-a-study). Run the chapter commands below in a full checkout of its corresponding public snapshot.

**They did not in this controlled calculation.** The two three-dimensional specimens had the same initial inventories and outlet settings. One saw a step to 90 °C air, the other a 75-minute ramp. At their first centre readings near 70 °C they differed in collected liquid and its distribution inside the fixed specimen. The effect survived three grids. In separate three-hour runs, the amounts collected depended on assumed liquid accessibility, pathway and apparatus properties.

This is a computational benchmark of an externally driven, porous test material. There is no clinical, food safety or independently validated roasting prediction. The [physical evidence](Evidence.md) distinguishes actual measurements from these calculations. In particular [King et al.](https://doi.org/10.2527/2003.8161473x) measured different losses at a common centre endpoint in much thinner steaks under different conditions. Their gravimetric loss includes processes absent here. No tissue parameter was fitted to those outcomes.

[Equations and parameter register](Formulation.md) · [Measured evidence](TissueEvidence.csv) · [Inspector guide](Workspace.md) · [Downstream transfers](Receiving.md) · [Dairy](Dairy.md) · [Notebook](Notebook.md) · [Reproduction hashes](reference.sha256)

## 1 · First reading at or above 70 °C

Each row compares **different clocks**, with identical material and fixture choices. Probe volume is a fixed central 20 mm cube. Timestep 0.5 s. Records are first accepted steps without temperature interpolation. Water and lipid values are cumulative grams reaching the two cups, excluding material in transit.

| Cells | Step time, s | Ramp time, s | Step / ramp centre, °C | Step / ramp water, g | Step / ramp lipid, g |
|---:|---:|---:|---|---|---|
| 768 | 4429.5 | 6805 | 70.00144 / 70.00072 | 3.3683 / 3.2050 | 0.24704 / 0.22431 |
| 6144 | 4382 | 6761.5 | 70.00170 / 70.00050 | 3.4238 / 3.2577 | 0.29503 / 0.26737 |
| 20736 | 4370.5 | 6751 | 70.00050 / 70.00108 | 3.4193 / 3.2534 | 0.30496 / 0.27640 |

At the finest tested resolution the step specimen held 0.16609 g less water and 0.04072 g less lipid. Sum the absolute cell differences before cancellation and they reach 0.57712 and 0.16508 g. The specimens differed locally even where opposite differences cancel in a scale reading. These sums are distances between distributions in the reference frame. They are not a distance travelled, a migration rate or extra lost mass. Mean absolute local temperature difference was 0.19345 K. See matched.csv for brackets and the signed and absolute differences. The two runs have different exposures and durations, so this comparison cannot identify a heating-rate effect alone.

## 2 · Which process controls the catch?

For the three-hour end state, 768 cells, 4 s step, the reference step delivered 14.4502 g water and 2.4801 g liquid lipid. Under the same air programme and mask, zero accessibility built pressure without discharge. Zero imposed capacity loss permitted mobilisation without meaningful escape. A sealed external collector kept 7.7441 g water and 1.2807 g lipid in the wells while the cups remained empty.

| Intervention | Water in cups, g | Lipid in cups, g | Interpretation |
|---|---:|---:|---|
| Step air | 14.450 | 2.480 | Open paths |
| Slow ramp | 8.632 | 1.342 | Less exposure by the same final time |
| West gate restriction during hour two | 14.099 | 2.364 | Temporary collection resistance |
| Lipid tissue paths closed | 15.275 | 0 | Mobile lipid stays in the specimen |
| Water tissue paths closed | 0 | 2.684 | Mobile water stays in the specimen |
| No lipid mobilisation | 18.511 | 0 | Lipid stays retained and contributes no mobile share |
| No water mobilisation | 0 | 4.791 | Water stays retained |
| Contact coefficient quartered | 12.701 | 2.070 | Fixed area, prescribed conductance change |
| Tissue conductance divided by 1250 | 0.1165 | 0.00117 | Hydraulic scale challenge, no fitted animal parameters |
| Rich layer on top / bottom | 17.436 / 3.436 | 0.650 / 12.786 | Access to the receiving surface matters |

**Crossed controls.** Closing lipid paths increased collected water by 0.825 g with the default share penalty, by 0.293 g with availability alone and by 1.322 g under increased outlet resistance with the default penalty. Closing water paths increased collected lipid by 0.204, 1.334 and 0.471 g respectively. Both retained and mobile inventories contribute to the common pressure. The difference between immobilised and trapped mobile fluid depends on the chosen mobility relation. There is no measured relative permeability here.

**Non-identifiability.** Double the pressure moduli and halve all flow coefficients. The two terminal catches, reported local inventories, centre temperature and mean transformation index matched the default case exactly, yet the maximum pressure doubled. The apparatus needs independent pressure or compliance data. Changing only the imposed timescale from 900 to 3600 s shifted the reference lipid catch from 3.3034 to 1.4976 g. These are bounded sensitivity comparisons, without a probability distribution.

**Lag.** After the basal flow boundary closed at 150 min, 0.695 g more water and 0.380 g more lipid reached the cups. The wells supplied all of it. There was no additional discharge from the specimen during that interval. Basting is a separate downstream bookkeeping and heat-exchange experiment. It does not feed the upstream tissue model.

## 3 · How far can attribution be trusted?

Use an unchanged physical mask and two independent source partitions. Reassigning the passive tag left bulk transport, temperature and tested local totals identical. Follow the original 10 mm region (5,3,2) to (5,3,0) and to the cups. All are fixed physical regions, including under refinement.

| Cells, Δt = 0.5 s | Total collected lipid, g | From all enriched regions, g | From selected source to target, mg | From selected source to cups, mg |
|---:|---:|---:|---:|---:|
| 768 | 2.47713 | 1.71136 | 6.45185 | 0.14528 |
| 6144 | 2.50210 | 1.73234 | 1.98077 | 0.002477 |
| 20736 | 2.51169 | 1.74856 | 0.64980 | 0.0000576 |

These grids support a qualitative sensitivity finding. **Local provenance has not converged.** Upwind mixing can create weak connections. Tiny fractions cannot establish a physical pathway. Even for the bulk result there is no extrapolated continuum error bound. On the 768-cell step case at 4, 2, 1 and 0.5 s, lipid catch was 2.480109, 2.478406, 2.477554 and 2.477128 g. The decreasing temporal differences are much smaller than the spatial differences.

## 4 · Reconstruct and verify

Use JDK 21, Python 3.9+, a POSIX shell and shasum. Java 21.0.13.1 on macOS arm64 and Python 3.9.6 were used here. The binary record includes a digest of compiled classes and its own checksum. Other compilers, Java runtimes or zlib versions can change byte identity. Never bypass failed build compatibility on resume. Use a new absolute destination with space for build, two output generations, receipts and normal system operation.

~~~sh
sh research/lipids-v/run.sh /absolute/new-study
~~~

The script leaves all inputs unchanged. With the local Gastronomica storage supervisor, set GASTRONOMICA_GUARD to the verified absolute queue_guard.py and run under WD Research. This enables the external profile on the sweep, matched runs and continuation trials. The six-case history and small analytical tests are bounded preflight work. Without it the command is portable and unsupervised. Use the [study inventory](reference.sha256) from the matching commit. Machine-dependent timing and logs are excluded. The run directory contains classes and all outputs. Full frame records are in Six/view.json. An identical record is exportable in Inspector.html. No new feature was installed in Studio.

A single terminal experiment and continuation can be run after compilation.

~~~sh
java -cp Classes RunV run blocked 1 4 5392 first.bin
java -cp Classes RunV resume first.bin 10800 completed.bin
cmp completed.bin Six/blocked.bin
~~~

Use fresh filenames. A .pending file is never a recovery point. After a soft stop keep the last verified generation. The offline viewer plays recorded samples only. A terminal file permits further simulation from its exact state and cannot supply missing intermediate observations. For high-rate study, record frequent scalar traces and occasional complete states. Recompute selected intervals from a valid predecessor using the identical build and settings. No invented intermediate physical frames.

## 5 · Next discriminating test

Measure two separately traced, known liquid inputs and the compliance and conductance of the bare support before drawing conclusions from food. Record pressure, phase-specific discharge, hold-up and mass at both outlets during a pulse, obstruction and recovery. Vary an exit resistance independently. Test whether measured rates can distinguish shared pressure from phase-specific capillary entry and saturation hysteresis. Keep calibration and held-out pulses separate. See [measurement design](Evidence.md). Resolve local numerical mixing against controlled fronts before adding anatomical detail or interpreting individual paths. A calibrated moving reference-to-current geometry, water evaporation, phase history and force–contact coupling all remain open.
