# A moving provenance signal in an adaptive column

How well can a small liquid source be tracked if only saturation gradients guide refinement? This reduced control evolves a single liquid in a closed, stationary, vented porous column. **The mesh changes during transport.** The two labels identify origin. The minority label starts on a flat saturation plateau, so a saturation gradient cannot identify it. The calculation reverses vertical body acceleration halfway through the experiment.

This is a synthetic isothermal numerical experiment. It uses the storage and mobility law of `PoreVolume` in one dimension. There is no deforming material, free surface, energy supply, phase transformation or thermal solver. The two labels share the same mechanical properties. The diagnostic mechanical balance does not establish total thermal energy conservation or experimental validity.

## Reproduce

From this folder with Python 3.9 or newer, standard library only

```sh
python3 -IB test_column_amr.py
python3 -IB column_amr.py --quick > quick.json
python3 -IB column_amr.py > repeated.json
python3 -IB column_amr.py --run 128 16 0.04 1 0.75 > profiles.json
```

The full sweep produces the results in [column-run.json](column-run.json). The quick sweep changes the numerical resolutions. Each sweep runs cases serially in fresh processes. Compare mass, error and mechanical fields to within floating-point roundoff on equivalent platforms. Wall time and process memory are observations specific to the machine and process. Python version and floating-point rounding near a refinement threshold may alter the selected mesh.

The five arguments after `--run` specify the finest layer count, base count, refinement indicator threshold, label protection (0 or 1), and explicit step safety factor. Set base equal to finest for a uniform mesh. The base must be a multiple of 16 to resolve the initial interfaces exactly. Finest/base must be a power of two. The default study records 33 states. Each history entry contains arrays of integer cell widths in finest-grid ticks, A occupancy and B occupancy from bottom to top. For a cell starting at tick i with width w, its centre is `(i+w/2) H/fine`. Change parameters in `Settings` for controlled sensitivity experiments. The rank diagnostic requires a single rectangular B concentration pulse. No model parameter is selected by ingredient name.

## Physical and numerical settings

All values are prescribed controls. Density, porosity, permeability, storage stiffness and height follow the corresponding inputs in `Column` in the Lipids XI volume experiment. Viscosity is deliberately frozen at 0.03 Pa s. No joint calibration of these properties is claimed.

| Input | Value |
|---|---|
| Height H, cross section A | 0.032 m, 0.0001 m² |
| Porosity φ, density ρ | 0.6, 916.4 kg/m³ |
| Permeability κ, viscosity μ | 2 × 10⁻⁹ m², 0.03 Pa s |
| Storage coefficient K | 120 Pa |
| Signed acceleration g along increasing z | −9.80665 m/s² to 4 s, then +9.80665 m/s² to 8 s |
| Total saturation S | 0.625 in [H/4,3H/4), 0.0625 elsewhere |
| B occupancy | 0.0625 in [H/2,9H/16), zero elsewhere |
| A occupancy | S minus B, everywhere |
| Adaptation interval, default safety | 0.25 s, 0.75 |

For consecutive cells i and j of widths hᵢ and hⱼ in metres, centre spacing ℓ is their half-width sum. Each positive-axis face uses

```text
Δp = K (Sᵢ − Sⱼ) + ρ g ℓ                                     [Pa]
q  = κ Δp S_donor (1 − S_receiver) / (φ μ ℓ)                 [m/s]
```

The sign of Δp sets the donor. Each label flux replaces donor saturation in q by that label's occupancy. Multiply by φAρ to obtain mass flow in kg/s. End fluxes vanish. The explicit update adds net incoming label flux times dt/h to each occupancy. One old-state flux per face is shared by both neighbours. For each interval choose enough equal substeps that

```text
dt × 2 κ (K + ρ |g| h_max) / (φ μ h_min²) ≤ safety.
```

This bounds outgoing label depletion, incoming void consumption and the quadratic storage correction. Invalid fractions or negative hydraulic dissipation stop execution. No clipping or mass renormalisation takes place.

At each interval start, merge equal-width aligned siblings if their shared face and both immediate outer faces have indicators below one quarter of the threshold. Repeat piecewise-constant bisection next to above-threshold jumps until they reach the finest scale. Split neighbours as needed for a 2:1 width ratio. The saturation indicator is |ΔS|. The second criterion takes the maximum of |ΔS|, |ΔA| and 10 |ΔB|, giving the 10%-concentration pulse comparable weight to a plateau edge. This is a test of a heuristic, with no claim that a threshold guarantees an error tolerance.

## Mechanical and material accounting

The tracked potential in joules is

```text
U = φ A Σ h [K S²/2 − ρ g z S].
```

The gravity reversal adds work equal to the change in U at fixed inventory. In each transport substep mechanical loss is `φ A [dt Σ_faces q Δp − (K/2) Σ_cells h (ΔS_step)²]`. This finite-step correction follows by differencing the quadratic storage energy. The model records loss without converting it to a calculated temperature.

Splitting a uniform cell preserves both moments and storage energy. Merging siblings of width h by volume average preserves each label's mass but loses `φ A K h (S_right−S_left)²/4` in storage energy. For a label X the change in first mass moment is `−ρ φ A h² (X_right−X_left)/2`. The gravity term changes by −g times the combined moment change. The ledger distinguishes signed changes, absolute moment changes and a conservative absolute gravity bound which allows cancellation between labels. The maximum mechanical residual compares the directly integrated U against initial U plus turn work, minus hydraulic loss, minus storage remap loss, plus the signed gravity remap term. These remap errors are numerical, with no implied heating or physical dissipation.

The seven controls check rational two-layer gravity decay and first-order time refinement, no flow on a nonuniform hydrostatic grid, split invariance, independent integration of merge moments and storage, deterministic dynamic replay, a pulse-rank check and rejection of invalid states.

## What the calculation found

The table compares each piecewise-constant history against an independently evolved uniform 512-layer history by integrating the absolute difference on their common lattice, dividing by the respective inventory and taking the maximum over the 33 recorded instants. For the lower-half diagnostic, take the largest absolute difference in the percentage of label B below midheight. A relative L1 difference can exceed 100% because it counts both deficit and excess. U indicates a uniform solution. Adaptive runs begin with 16 layers and permit up to 128. Each threshold acts on absolute changes in fraction.

| Mesh and indicator | Peak S difference | Peak A difference | Peak B difference | B lower half gap (percentage points) | Cell updates | Solve (s) |
|---|---:|---:|---:|---:|---:|---:|
| U64 | 2.19% | 2.46% | 57.50% | 14.10 | 75,776 | 0.055 |
| U128 | 1.00% | 1.20% | 33.65% | 8.19 | 593,920 | 0.414 |
| U256 | 0.41% | 0.48% | 14.18% | 3.45 | 4,710,400 | 3.230 |
| U512 | reference | reference | reference | reference | 37,470,208 | 28.360 |
| S 0.08 | 4.22% | 4.49% | 103.79% | 25.05 | 130,790 | 0.098 |
| Labels 0.08 | 4.12% | 4.16% | 37.62% | 9.12 | 259,940 | 0.186 |
| S 0.04 | 2.34% | 2.88% | 96.88% | 24.68 | 306,516 | 0.225 |
| Labels 0.04 | 2.28% | 2.35% | 34.65% | 8.38 | 393,928 | 0.278 |
| S 0.02 | 2.21% | 2.46% | 89.25% | 23.81 | 463,464 | 0.321 |
| Labels 0.02 | 2.21% | 2.32% | 33.86% | 8.29 | 535,226 | 0.375 |

These are single headless runs on an Apple M2 Max with Python 3.9.6. Timing includes adaptation, transport, mechanical checks and recorded snapshots, excluding startup, rank diagnostics, JSON serialisation and cross-run comparison. Peak resident memory through solving was approximately 22–25 MiB per child process including the Python interpreter. Cell updates omit remapping and metric evaluation. U512 used 73,184 steps. For U128 the 4,640, 9,280 and 18,560 step runs gave successive peak B profile changes of 0.04780% and 0.02398%, while S changed by 0.01386% and 0.00613%. Time integration alone does little to explain the larger spatial discrepancy.

**A small saturation discrepancy can hide a large provenance discrepancy.** At threshold 0.04 the label-aware criterion used 83 splits and 25 merges and spent about 29% more updates than saturation alone. It brought B much closer to the U128 result at about two thirds of U128's work, sacrificing accuracy in S relative to U128. Even U256 differs markedly from U512 in B. No result here establishes sufficient resolution for local material attribution.

Across the sweep the largest absolute A and B mass residuals were 1.09 × 10⁻¹⁸ kg and 1.61 × 10⁻²⁰ kg or smaller. The maximum mechanical ledger residual was below 1.64 × 10⁻¹⁹ J. In the label-aware 0.04 case the ledger explicitly debits 7.48 × 10⁻¹⁰ J of storage remap loss and records a signed gravitational remap change of −1.61 × 10⁻⁹ J. The corresponding signed label moment changes were −7.89 × 10⁻¹¹ and −5.70 × 10⁻¹² kg m.

## Does the minority pass the midpoint?

An independent diagnostic assumes ordered 1D advection with no dispersion. At fixed cross section with sealed ends, the cumulative occupied volume below a material interface is constant under that assumption. Identify the original pulse by its lower and upper cumulative occupied volumes. At each recorded time take intersections of the new cells' occupied-volume intervals with that original interval and assign 10% of the overlap to B. The diagnostic shares the calculated S profile and never feeds back into transport.

At 8 s the ordered diagnostic puts **0%** of B below midheight in this sweep. The fully cell-mixed donor scheme puts **19.52%, 13.53%, 8.78% and 5.41%** there on 64, 128, 256 and 512 layers respectively. Even on U512, its terminal B field differs from the corresponding ordered projection by 32.74% in relative L1. Neither ordered movement nor cell-scale mixing has been measured for a physical specimen. There is no explicit physical dispersion coefficient. The strong dependence on grid and transport assumption rules out interpreting a small apparent connection as established material transfer in a real scaffold.
