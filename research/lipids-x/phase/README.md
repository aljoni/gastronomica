# What cooling can hide

**Two samples give the same heat trace for every admissible temperature programme in a particular model, even though the liquid removed from them carries different energy.** This limitation survives numerical refinement. A second control can sometimes identify which fraction left the sample. The answer depends on what each surviving population does on cooling.

[Experimental challenges](Measurements.md) · [Evidence and parameter register](Evidence.md) · [Thermal references](reference.json) · [Whole butter](cold.json) · [Reproduction](#reproduce)

## Can we identify the withdrawn material?

Start from the [IX anhydrous milk-fat proxy](../../lipids-ix/phase/README.md). In the first interval, 10→20 °C, 5.702 g of the original 20 g becomes liquid in the reversible preparation. A further 11.520 g was already liquid. The 3 g withdrawal is **imposed** before either thermal programme. The specimen stays well mixed in temperature. The removed liquid remains in an isolated packet at 20 °C. No mechanism here predicts its escape.

* In the earlier full programme, both uniform selective draws require 694.145 J during the first **reversible** 20→35 °C step. The subsequent cooling contrast at 10 °C is 222.98 J in the reversible case, 89.40 J with finite return, zero when crystallisation is suppressed. The script checks six IX results against the original records.
* In the new partial programme, return straight to 10 °C. Compare that signal with a separate intact specimen returned the same way. Repeat at 20 and 10 °C. Each hold is 100 s, recording every second. This isolates the lowest transition interval by leaving the higher thresholds solid. The full programme also runs 35→10→35→10 °C.
* **A constructive ambiguity.** At lag 2 K, thresholds θ ≤12 °C cannot crystallise at any admitted temperature (10–35 °C). Once prepared at 20 °C these bands and the original liquid stay liquid. Their sensible capacities per gram match. Substitute 1.158219 g of these low thresholds for the same amount of original liquid in the draw, at 64 midpoint thresholds per interval. The packet carries 146.086 J on this datum instead of 60 J. The retained specimen has the opposite offset. Its heat **changes**, temperature response to the same heat input, total liquid and total mass are invariant for any subsequent thermal programme in the domain under this same lagged rule, with no further material transfer. An observation of those variables alone cannot see the difference. This refers to the model's separated latent inventories, without claiming absolute calorimetric observability of a packet's assigned energy.
* The threshold at 12 °C splits a finite grid. The affected mass tends to 1.1404 g for the reference draw. At n=64 the heat error on the intact first return is 0.00270 J versus the analytic integral, yet the hidden mass differs from its continuum limit by 17.82 mg. At n=4096 these shrink to 0.000000670 J and 0.278 mg. Midpoint membership makes the latter error nonmonotone over arbitrary resolutions. Setting the lag to zero distinguishes these histories thermally. Changing a fitted law to break the ambiguity is no substitute for independent measurements.

### A conditional measurement

Let M = 5.702 g, d the mass removed from this interval, and fᵢ(t) the fraction of the surviving liquid in population i returned to solid. In the direct first cooling step define R = −Q − m c (20−10), the positive magnitude of heat released **by transitions**, after subtracting the known sensible term for each specimen. For a common effective latent parameter L in that interval, R₀ = Σ mᵢ L fᵢ in the intact control. If the draw removes fraction d/M from each population and fᵢ remains unchanged, R = (1−d/M)R₀. Thus

**d̂ = M(1 − R/R₀)** whenever R₀ is resolved. No assumed return time constant appears in this ratio.

| 100 s, finite rate and 2 K lag | Imposed d (g) | Transition heat R (J) | Inferred d̂ (g) |
|---|---:|---:|---:|
| Control, no draw | 0 | 169.927 | 0 |
| Half from first, uniform | 1.5 | 125.225 | 1.500 |
| All from first, uniform | 3 | 80.523 | 3.000 |
| Lowest thresholds first | 3 | 133.229 | 1.231 |
| Highest thresholds first | 3 | 26.711 | 4.806 |
| Half from first, residue rate halved | 1.5 | 77.870 | 3.089 |
| Hidden thresholds and original liquid | 1.158 | 169.927 | 0 |

Vary each corrected heat independently by ±1 J. The uniform half-draw gives 1.441–1.558 g. The highest-first estimate can exceed the total withdrawal, exposing an invalid assumption. The lowest-first estimate is entirely plausible and just as unreliable. Keep even impossible estimates for diagnosis. No estimate if the denominator can vanish. Uncertainty in sensible capacity, composition and calorimeter baseline is external to that box. For an additional sensitivity, shifting the SFC landmarks independently by their reported ± widths changes the nominal M range to 5.622–5.782 g. Those widths are not a lot-to-lot uncertainty distribution.

**Proposed observations.** Measure a blank and a control before testing a split. Randomise aliquots from the same conditioned charge. Pair whole-sample heat, sample temperature, time-resolved SFC, actual mass removed, absolute compositional assays of accessible liquid, complete effluent and residue, and an independent post-draw return scan. Use diffraction to test changes in crystalline form when available. Vary draw size and withdrawal protocol, then repeat on entire held-out batches. A changing inferred mass across time falsifies at least one assumption. A constant inferred mass cannot exclude a permanently hidden subpopulation. An experimental link between composition and thermal threshold would itself need establishing.

### Return laws and thermodynamic audit

Use [Core PhaseCell](../../../engine/core/src/main/java/org/gastronomica/PhaseCell.java) unchanged, with the existing [IX spectrum builder](../../lipids-ix/phase/Cycles.java). In SI units H = Σ[m c(T−T₀)+x L], where m is each population's surviving mass, x its liquid mass, T₀ = 283.15 K. The two endpoint populations have locked phase and zero L on this datum. Between adjacent [landmarks](../../lipids-viii/phase/material.csv), the transition mass fraction ΔS is the pNMR decrement. Assign L = 61960 ΔD/ΔS J/kg using the DSC fractional decrement ΔD. A packet removes dᵢ[c(T−T₀)+Lᵢ] from each contributing population. Never regenerate the intact spectrum in a residue.

Finite return uses melt hazard 0.010 max(T−θ,0) and freezing hazard k = b max(θ−T−δ,0), b = 0.002 (K s)⁻¹, δ = 2 K. Alternative controls use δ = 0, half b on one residue, instantaneous equilibrium or one-way instantaneous melting. The new delayed control multiplies k by 2t/100 s during each cooling hold, where t is elapsed hold time in seconds. The exact exposure over [a,b′] is k(b′²−a²)/100 s. The elapsed clock is reset at each imposed temperature change. Partitioning an unchanged hold must never restart this clock. This is a protocol-defined hazard with no calibrated nucleation law. **By construction** its 100 s exposure equals that of the constant-rate control. Endpoint heat differences stayed below 3×10⁻¹² J, yet the intact partial-return heats differ by 46.064 J at 50 s. A time-resolved signal tests what endpoints cannot. [Experimental palm challenge](Measurements.md) motivates testing nonconstant rates without transferring coefficients or assuming a common mechanism.

With ξ = θ in kelvin, assign a conditional entropy S = Σ[m c ln(T/T₀) + x L/ξ] for active populations plus the locked sensible terms. This assumes equal phase heat capacities, no mixing or mechanical work and zero Gibbs difference at each threshold. The imposed step from Tᵢ to T at a bath held at T generates

    ΔS − Q/T = Σ m c [ln(T/Tᵢ) − (T−Tᵢ)/T] + Σ L Δx (1/ξ − 1/T).

The sensible term is nonnegative by the logarithm inequality. Melting above ξ and crystallising below ξ make the second term nonnegative population by population. We check both the state-function difference and this expansion for every step. The draw partitions this model entropy exactly in the absence of selection work. Neither this test nor the assigned entropy describes the energy cost of a real separating device, configurational mixing, metastable free energies or interface creation.

For the intact constant-rate direct return the continuum check integrates 1−exp(−bt max(θ−10−δ,0)) uniformly over θ = 10…20 °C. The mean returned fraction is [8 − (1−exp(−8bt))/(bt)]/10 for δ = 2 K. [Audit](audit.py) also reconstructs discrete direct-return values independently with interval overlaps in mass coordinates and closed-form time dependence.

## A cold beginning

[![Three calculated depth-time sheets for a whole-butter proxy](../plates/Cold.jpg)](../plates/Cold.png)

**A separate material and a separate validity interval.** [Nahid (2007), Tables 3.13 and 5.4](https://mro.massey.ac.nz/items/401f64b1-9260-4894-9d0f-868b2e823477) supplies a whole, unsalted butter B16 effective thawing approximation. We deliberately restrict the new controlled benchmark to 4–10 °C. The apparent capacity 5010 J/(kg K) already bundles sensible and transition effects. The model's k = 0.22 W/(m K) and ρ = 970 kg/m³ are adopted estimates. The published heating scan follows freezing. A never-frozen refrigerated pat has a different history. For the nominal 20 g specimen the reported moisture percentage corresponds to 3.076 g water. Its thermal contribution is already included in apparent enthalpy. [Preparation, rights and composition](Evidence.md).

A deliberately different 10 mm sealed slab starts uniformly at 4 °C. Warm one face against a uniform 10 °C plate. Other faces are insulated. No bulk movement. The area is mass/(ρL). With x from insulated to heated face, solve ρc ∂T/∂t = k ∂²T/∂x², ∂T/∂x(0)=0, k ∂T/∂x(L)=h(Tplate−Tface). Use backward Euler, cell-centred finite volumes and a direct tridiagonal solve. The boundary conductance per area is h/[1+h Δx/(2k)]. Thus **the first cell is not the face**. The equilibrium heat input would be 601.2 J.

| Assumed h (W/m² K) | 15 min, rear cell (°C) | Face (°C) | Calculated input (J) | Series input (J) |
|---:|---:|---:|---:|---:|
| 11 | 4.610 | 5.709 | 98.130 | 98.135 |
| 110 | 6.319 | 9.062 | 329.430 | 329.472 |
| 1100 | 7.094 | 9.910 | 412.185 | 412.238 |

**Independent heat-equation check.** For Fourier number Fo = kt/(ρcL²) the normalised temperature deficit (10−T)/6 is Σ Aⱼ cos(μⱼ x/L) exp(−μⱼ² Fo), where μ tan μ = hL/k and A = 4 sin μ/(2μ + sin 2μ). The mean replaces each cosine by sin μ/μ. At 900 s, 100 terms are used. Limiting checks include no contact and an initially equilibrated slab. The default 128 layers and 0.5 s steps close to within 6×10⁻¹³ J on the generating machine. At h=110, extrapolating 0.5 and 0.25 s results linearly to zero step gives integrated-heat discrepancies decreasing from 1.033 J (8 cells) to 0.00404 J (128), approximately quadratic. With 64 cells and a 0.125/0.0625 s extrapolated reference the discrepancy falls from 0.303 J at 4 s to 0.0380 J at 0.5 s. The reference for rear temperature is the insulated boundary whereas the computed sample is the nearest cell average. That comparison includes sampling error. [Results](cold.json), error triples in rear K, face K, integrated J.

**How far toward a hot pan?** In a separate mathematical half-space, held initially at 4 °C with a 90 °C environment, solve exp(z²) erfc(z)=80/86 for the face reaching 10 °C, z=h√(t/(kρc)). Resistances are entirely hypothetical. At h=100, 250 and 500 W/(m² K) the corresponding stops are 458, 73.3 and 18.3 ms. The factor of four time change on doubling conductance is a property of this boundary model. Even the early response can be outside the source heating-rate regime. These times indicate where the assumed temperature interval runs out. No output describes melting time, actual contact conductance or demonstrated validity at pan rates. The [original 30→90 °C experiment](../../lipids/README.md) still has its separate 82.525 ms boundary. No Studio limits change.

## Reproduce

Use JDK 21, Python 3.9+ and a POSIX shell. From this directory choose a new writable output path. The default run includes six test groups, historical reference checks and the offline reader.

~~~sh
out="$PWD/pair-results"
sh run.sh "$out"
# Alternative, 128 thresholds per interval and 1.5 g draw
sh run.sh "$PWD/pair-alternative" 128 1.5
# Optional plate with Pillow and Georgia, Arial, Courier New or DejaVu fonts
python3 -IB plate.py "$out/cold.csv" "$out/Cold"
~~~

Open **Return.html** offline. Change the return law, draw, quantity and time. Compare the original and the hidden draw, then switch to zero lag. Export the two displayed histories to CSV. Read the whole-butter profiles by depth and time. The last panel compares two empirical fits. The browser displays fixed calculations. Parameter changes on the command line recalculate into a new folder. Use 1 or more thresholds per interval and 0.001–5.7 g. A very coarse mesh can miss all hidden thresholds. Record count is independent of spectral resolution. Core cost and memory per state grow linearly with the thresholds. For the parameterised slab function see [cold.py](cold.py). Keep adaptations separate from reference comparisons. [Optional source recovery](Measurements.md).

**Receipts.** The reference run contains 28,000 history rows plus preparation. On the generating system, direct thermodynamic and packet balance checks stayed below 1.5×10⁻¹¹ J, 1.0×10⁻¹⁶ kg and 4.1×10⁻¹⁴ J/K. Independent first-return calculations agreed within 5.3×10⁻¹² J and 4.1×10⁻¹⁴ g. Compare [reference](reference.json) and cold.json via [verify.py](verify.py), absolute 3×10⁻⁸ or relative 10⁻⁹ in reported units. Stricter ledger limits apply separately. Reference run wall time about 5.7 s including compilation, tests and reader generation on an M2 Max, 8.2 MiB output. Additional successful runs at (16,5.7) and (128,1.5), with zero resolution, non-finite, zero and excessive draw refused. Renderer bytes depend on font and rasteriser.

**Plate encoding.** The panels are projected temperature sheets in depth and time. Height (97 px/K at output scale) and a shared piecewise-linear sRGB palette both encode 4–10 °C. The horizontal axis spans 10 mm with time receding obliquely over 15 minutes. Initial uniform plane plus cell-centre records every 5 s. Midpoint averages at shared edges, nearest cell at the ends, mean of adjacent times for each face colour. Dark lines at 1 min and every 16 cells. The first interval is a coarse connection to the initial state. The printed contact temperature is reconstructed separately. No shape deformation, particle path, physical lighting, noise or temporal interpolation in the calculation. The 3840×2160 PNGs use 2× linear supersampling. Clean edition uses identical sheets without text, shifted 70 px down. Keep its caption with it.

AI-assisted research, software and visualisation. Computational verification and limited experimental comparisons. No independent physical validation or food safety qualification.
