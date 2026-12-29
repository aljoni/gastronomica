# After the draw

**How can a lipid lose liquid without silently melting more crystals?** Withdraw liquid from the channels that actually contain it. Keep the original amount still able to melt, and charge its conversion to the heat input. This makes a limited thermal calculation possible after a draw. Neither the residual phase diagram nor the heat of an individual chemical species is known.

![Four calculated sections during a change of bath](../plates/Memory.jpg)

[4K plate](../plates/Memory.png) · [Numerical reference](reference.json) · [Liquid selectivity](draws.csv) · [Evidence challenges](challenge.json)

## Repeat or change the experiment

From this directory, choose a new output folder. Use JDK 21, Python 3.9+ and a POSIX shell. No dependencies beyond those for the main run. The last three checks below are optional.

~~~sh
out="$PWD/array-study"
sh run.sh "$out"
node check-fork.cjs "$out"
node browser.cjs "$out/Phase.html"
python3 -IB plate.py "$out" "$out/Memory"
~~~

Open `Phase.html` locally. Select either map to inspect both histories at the same position. Choose a cut through X, Y or Z. Moving the time control visits 10 s records. The playback rate never changes the numerical timestep. Branch from 120 s with a new proportional draw at 130–290 s in 10 s increments, 0–60% of available liquid, and a final 10–35 °C bath. Only pressing **Recalculate B** computes new states. **Restore recording** reselects the saved comparison. Export the selected cell before closing. The original arrays stay unchanged. The generated page works offline with modern JavaScript and local workers.

The following JDK examples use the published calibration input unchanged. `array-study` must already exist. Supply fresh destinations. The first creates a different heated history. The second changes only the last bath on a saved branch.

~~~sh
java -Xmx224m -cp "$out/classes" ArrayTrial material.csv "$out/custom" AMF split 2 4 15 32 110 210 .3 27
java -Xmx224m -cp "$out/classes" ArrayTrial material.csv "$out/fork" AMF split 2 2 10 34 140 180 .45 26 "$out/draw/t300.bin"
~~~

The arguments after the destination follow [trials.csv](trials.csv), excluding the case identifier. Sample selects numerical landmarks, closure sets the energy allocation, n scales 12 × 8 × 4 cells and rate is integer steps/s. Then initial °C, first bath °C, strong contact W/(m² K), withdrawal time in whole seconds (strictly between 120 and 300), liquid fraction removed and final bath °C. `AMF41` selects the stearin data. `flat` assigns equal conversion energy per kg to all melt intervals. Changing a sample does not dispatch a different solver. The array is restricted to the declared four knots. Treat other materials as separate experiments requiring independent review. Preserve the reference input, code and version with every checkpoint. A checksum detects accidental corruption, not malicious substitution.

## Evidence and parameter register

| Item | Source, conditions and units | Use and limits |
|---|---|---|
| P1 · [Gerlei et al., 2024](https://doi.org/10.3390/foods13203305), Tables 3–4 | Industrial anhydrous milk fat and a harder milk-fat fraction. Indirect p-NMR, ISO 8292-2:2010, triplicate. [Transcription](material.csv) includes reported ± in percentage points and J/g. | Convert p-NMR to apparent solid mass fraction S. Four landmarks at 10, 20, 30 and 35 °C. Temperature interpolation and assessment across methods are assumptions. No water or protein. |
| P2 · Same article, section 2.6 and Tables 3–4 | DSC after 30 min at 80 °C, ramp down to −80 °C at 5 K/min, 1 min hold and 5 K/min reheating. D is a separate reported DSC fraction. Tabulated melting enthalpy scales H are 61.96 ± 2.51 and 76.14 ± 1.36 J/g. | H × change in D supplies a conditional energy scale. No proof that the tabulated peak integral, entire profile and p-NMR share a common physical preparation. D is never used as a second mass source. |
| P3 · Same article, blend and Table 6 | See the two negative tests below. | Source quantities, derived numerical tables and associated visualisation under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). [Credit and changes](../Credits.txt). |
| P4 · [Li et al., 2024](https://doi.org/10.1016/j.fochx.2024.101350) | Four sources, single-stage 25 °C dry fractionation by pressure filtration. Liquid fractions retain some crystals and solid fractions retain oil. Yields depend on source. | Actual fractionation is selective. No quantitative mapping to a free-draining hot surface. The crystal-free draws below are controls only. |
| P5 · [Lopez et al., 2002](https://doi.org/10.1051/lait:2002013) and [earlier register T2–T6](../../lipids-ii/Thermal-evidence.md) | Fast cooling from 60 to 4 °C, cream and isolated fat. Diffraction, calorimetry and density resolve changes on different timescales. Other lots, cooling schedules and compositions shift curves. | Do not invert an intact heating curve for cooling or infer a refrigerated start from one temperature. |
| P6 · [Generic fat correlations, T10](../../lipids-ii/Thermal-evidence.md) | ρ = 917 kg/m³ to set charge, c = 2,000 J/(kg K) and k = 0.175 W/(m K) as rounded near-room-temperature scales. | Assumed constant 10–35 °C for both samples. No measured fixture properties or confidence limits. After withdrawal k specifies fixed links through a support irrespective of void. |
| P7 · [Fixture inputs](trials.csv) | Hypothetical 48 × 32 × 16 mm, 22.536192 g. Contact patch 140 or 70 W/(m² K) and weaker background 1/12 as large. Nominal bath 34 → 11 → 34 °C. | Controlled sensitivities only. No measured dimensions, interface coefficient, spontaneous release function or viscosity. |

## A finite heating spectrum

[Core operator](../../../engine/core/src/main/java/org/gastronomica/MeltSpectrum.java), `melt-spectrum/1`. Starting lipid mass M. Initial liquid channel M(1−S₀), assigned zero transition enthalpy at the 10 °C datum. Persistent crystalline tail MS₃. Each interval i carries Mᵢ = M(Sᵢ₋₁−Sᵢ). Let p be the running maximum temperature, including the initial state. The conversion uᵢ is zero below the interval, one above and linear inside. Removed masses Rᵢ are cumulative. For the initial liquid u₀ = 1 and L₀ = 0.

* Remaining crystals = MS₃ + Σ Mᵢ(1−uᵢ) over the three intervals.
* Remaining liquid in each channel = Mᵢuᵢ − Rᵢ, including channel zero. The sum of both phases and the receiver is M.
* Lᵢ = H(Dᵢ₋₁−Dᵢ)/(Sᵢ₋₁−Sᵢ) in J/kg converted with H in J/kg original. The alternative constant L uses the two end knots. Both close the same intact endpoint budget.
* Stored enthalpy = (M−ΣRᵢ)c(T−10) + Σ Lᵢ(Mᵢuᵢ−Rᵢ). A draw dRᵢ carries [c(T−10)+Lᵢ]dRᵢ into a passive, insulated ledger. No crystal transport or work. No automatic re-equilibration, heat leak from the collection vessel or return to the array.
* For forward heating through a previously untouched interval the slope in J/K is remaining mass × c plus MᵢLᵢ/ΔTᵢ. Below the previous maximum only the sensible term applies. Invert these positive slopes across interval boundaries. No negative inventories, hidden energy source, arbitrary melt temperature or double counting. Invalid inputs fail explicitly.
* The Core policy `REJECT` disallows cooling. `FROZEN_INVENTORIES` holds conversion fixed on cooling and allows new conversion only beyond the previous peak. This is an intentionally irreversible sensitivity case. It omits crystallisation kinetics, thermodynamic re-equilibration, phase separation and a free-energy model. A temperature cycle is a bookkeeping test. No experimentally established hysteresis loop is claimed.

**Identifiability.** At 20 °C a 20 g AMF proxy contains 2.778 g crystals and 17.222 g liquid. Removing 3 g leaves 14.222 g liquid. Assigning the entire draw to the initially liquid channel, the first converted channel or a proportional mix gives the same subsequent 21.958335 °C after 100 J. The respective assigned excess energies removed are 0, 222.978 and 73.825 J, above 60 J sensible. The same test on AMF41 gives 0, 84.002 and 35.675 J. See [DrawStudy](DrawStudy.java). These values depend on the channel energy convention. They are **not** heat liberated on pouring. Common c and unchanged future conversion costs make temperature after a draw insensitive to which liquid left. Recovering transport composition from that temperature is impossible here. A real compositional change could also alter future conversion, which the operator does not describe.

The [VII reset](../../lipids-vii/phase/README.md) invented conversion by restoring the intact fraction. Here repeated proportional removal with exposure five and 1, 2, 16 or 1,024 subdivisions leaves the initial liquid multiplied by exp(−5), within 9 × 10⁻¹⁸ kg. Crystalline mass is unchanged. Ten −80/+80 J cycles after the 100 J heat step close to 2.3 × 10⁻¹³ J or better. These tests verify a balance under specified interventions, not accessibility.

## Two negative tests against published values

[challenge.py](challenge.py) uses numerical results from P1–P3. This is a retrospective challenge from the same study, without fitting the blend. The outcomes were visible during design. Neither comparison validates the array.

1. **Mixing intact samples fails.** The reported blend uses mass shares 0.2768 and 0.1208 for AMF and AMF41, with rapeseed oil and emulsifiers. The preparation used 80 °C and 250 rpm for 30 min. The printed shares of all five sum to 0.9998. If both dairy contributions remain intact and the others contribute nonnegative solid, the p-NMR lower bounds in % are 19.950, 9.203, 3.564, 1.682. The reported blend gives 15.50, 6.54, 1.53, 0.20. Even lowering dairy inputs by one reported spread, raising the blend by one and testing recipe precision (half-last-place about the detailed and the rounded 28/12 recipes), gaps exceed 1.18 percentage points at all knots. This tests transferability of the observable, without identifying the cause. Dilution, interactions, conditioning and assay response remain candidates.
2. **Direct cooling kinetics fail a consistency check.** For the 4 °C isotherm after cooling at 5 K/min from an 80 °C hold, insert Table 6 coefficients into Eq. 1, X = 1−exp(−ktⁿ), t in minutes. The times for X = 0.5 are 12.74, 16.70, 50.45 and 7.47 min for AMF, AMF41, DMG and blend. Reported half times are 22.58, 8.00, 37.58 and 10.63. Rounding n and k by half a printed place does not reconcile them. A fit window, time origin or independently read exotherm half-time may differ. Obtain raw traces and definitions before reuse. Relative exotherm progress does not set absolute crystalline mass.

The derived Lᵢ for AMF in J/g converted are 74.33, 76.31 and 27.23. For AMF41 they are 28.00, 90.52 and 139.81. The 32-corner one-spread perturbations in [challenge.json](challenge.json) are deterministic sensitivities, not probability intervals. They ignore covariance and method bias. Switching to the constant-L control shifts the final AMF41 array mean by −1.106 °C and remaining crystals by +0.584 g. The corresponding AMF shifts are +0.053 °C and −0.031 g. No rule selects a validated closure.

## Spatial fixture, errors and records

[ArrayTrial](ArrayTrial.java) is a fixed network of isolated compartments. Grid spacing h = 4/n mm. Each face pair exchanges Δt kh(Tⱼ−Tᵢ) in joules with opposite signs, using metres. The base is connected through h²/(1/hc+h/(2k)). The strong patch spans x = 4–36 mm and y = 8–28 mm. Other faces are insulated. Reject Δt ΣG/(mc) > 1 before stepping or continuing after the draw. Reheated cells may still be melting during bath cooling if neighbours supply heat. At the stated instant each cell independently loses a prescribed fraction of **its** liquid. The removed mass is not assumed to leave a real pan instantaneously.

| n | Cells | Δt, s | Mean at 600 s, °C | Crystals, g | Draw, g | Worst registered temperature difference from n=6, K |
|---:|---:|---:|---:|---:|---:|---:|
| 1 | 384 | .25 | 13.9773 | 7.1467 | 6.3214 | 1.6574 |
| 2 | 3,072 | .25 | 14.1836 | 7.0345 | 6.3564 | .5427 |
| 4 | 24,576 | .25 | 14.2669 | 6.9925 | 6.3715 | .1041 |
| 6 | 82,944 | .25 | 14.2876 | 6.9819 | 6.3750 | reference |

Register on the same 384 blocks by averaging all constituent cell temperatures within each block. The mean is spatial, not mass-weighted. This is a refinement trend, not a continuum certificate. Even comparing the last two runs, the hottest cell changes by 0.454 °C partly because its centre moves. At fixed n = 2, halve the step from 1 to .125 s. [Totals and comparison keys](reference.json) include the .5 s and .25 s intermediates. Temporal errors are smaller here. The largest recorded discrepancies across runs are 2.80 × 10⁻¹⁴ kg and 9.80 × 10⁻¹² J. The prefix restarts must agree byte for byte with their separately executed full histories for the same runtime. A separate Python node stencil with 49 bisections per step agrees over 61 coarse frames to 5.2 × 10⁻¹⁴ °C. Scalar fixtures use absolute and relative 10⁻¹⁰ in the displayed SI or tabulated units, subject to the additional strict numerical checks in [check.py](check.py).

**Rejected arithmetic.** Summing interval costs and comparing only the last remainder refused an exactly supplied endpoint in 113 of 250 AMF and 78 of 250 AMF41 tests at 20 g. It also accepted the next larger representable dose in 39 and 28 tests. The domain now uses the original input and endpoint ledger differences near the bounds. [Difference.java](Difference.java) probes exact, immediately interior and immediately exterior doses at both ends for 1,506 intact, drawn and partially cooled states. No tolerance was enlarged.

**Files.** Each configuration directory contains a signature including the landmark digest, a balance CSV at 10 s and the draw instant, checksummed state files at 120, 300 and 600 s and a completion marker. Restore from 120 s to change the draw or final bath, or from 300 s to change only the final bath. Check the signature and file checksum. A completed checkpoint can be reused after interruption. Incomplete runs or temporary files are not results. `field.f64` stores big-endian binary64 values [T °C, peak °C, crystalline kg, liquid kg, retained J] per cell with x fastest, then y, then z. Frames start at initial or resume time on the 10 s cadence for n ≤ 2 and each 120 s multiple otherwise. No sub-frame data is inferred.

**Presentation.** The [4K plate generator](plate.py) uses the 360 s n=6 record, four cell-centre planes and separated vertical spacing. No interpolated field or displaced specimen. Each oblique tile has one cell value, scaled with the nonuniform RGB stops in `color`. Rim thickness, dark edge and background gradient are illustrative. The right field is the running maximum of each cell up to 360 s, not a simultaneous field. Render at twice final dimensions for edge antialiasing. NumPy and Pillow with Georgia, Arial and Courier New or local DejaVu fallbacks. Font and raster differences are expected. The viewer uses a separate five-stop linear scale, 16-bit presentation and unrounded starting state. [Browser calculation](fork.js) is restricted to the one fixed AMF fixture. [Node comparison](check-fork.cjs) independently checks all five values at every cell after the fork on four histories. The optional actual browser test uses Playwright and Chromium.

**Still refused.** No initial 4 °C lookup, cooling calibration, extrapolation beyond 35 °C, intact butter, pressure-dependent release, pan spreading, emulsion rupture, moisture or interaction with another food. The [historical hot face](../../lipids/README.md) still leaves its table between 82.525 and 82.550 ms. It is a numerical support boundary, not a physical melting time. The [conditional closed-layer continuation](../../lipids-ii/Thermal-evidence.md) does not rescue an open draining experiment.
