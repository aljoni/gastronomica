# Breath of the Wok · Audit and results

**Definitive film recordings.** All reported outcomes use the revised head-exchange limit. The earlier, unstable pilot is retained solely for the diagnostic comparison in the coating section. All 48 recording files had the same SHA-256 digests as their independent replay copies.

These are deterministic virtual experiments. They do not establish food safety, suitability for consumption or predictive accuracy.

## What changed?

All four treatments received the same 91 parcels at 90 s, after 86 s of empty preheating and 4 s with oil. The reference load had 38 beef, 36 pepper and 17 onion pieces. A mechanical cycle lasts 6 s. **Blade** uses a repeated sweep, **Toss** moves the vessel, and **Both** alternates the two. **Rest** means no prescribed motion. Gravity and contacts can still move the load.

| Treatment | Mass-weighted temperature °C | Net loss g | Contact s | Airborne s | Travel m | Contact heat kJ | Turns |
|---|---:|---:|---:|---:|---:|---:|---:|
| Rest | 48.78 | 8.70 | 115.79 | 0.00 | 0.04 | 50.88 | 0 |
| Blade | 54.08 | 5.39 | 81.52 | 1.12 | 3.59 | 46.82 | 111 |
| Toss | 45.99 | 6.77 | 102.47 | 0.85 | 8.58 | 43.99 | 0 |
| Both | 51.18 | 4.89 | 76.70 | 2.25 | 11.52 | 43.56 | 139 |

![Matched histories](motion.svg)

At rest the average beef piece spent 42.08 s touching steel. The corresponding pepper average was 180.00 s. Under the combined treatment these became 59.73 and 93.63 s. This is a property of one seeded arrangement, the assigned sizes and the mechanical approximation. It does not isolate a biochemical difference.

![Material comparisons](materials.svg)

The combined run reached 34.1% airborne at a recorded instant. Over 180 s the mean piece spent 2.25 s airborne, 76.70 s on steel, 2.54 s on the blade and 98.51 s indirectly supported. These times come from the mechanical substeps. The larger peak fraction does not imply prolonged flight. The model's whole-load browning index reached only 4.14e-09. It supplies no evidence of wok hei.

![Support classes during the first blade and toss cycle](flight.svg)

## Sensitivity and controls

Halving thermal and motion steps changed the combined mean by +3.83 °C. Compare this with the 2.90 °C separation between blade alone and both at the original step. The finer step produced 231 turns versus 139 and 40.80% protein transformation versus 24.02%. Close energy balance does not establish a resolved mechanical history. These single perturbations provide no confidence interval or proof of convergence.

![Sensitivity of the combined run](sensitivity.svg)

The flat controls use the same horizontal radius and absorbed power. Their shell area and steel mass differ from those of the curved vessel, so geometry, thermal capacity and oil pooling change together. The uncoated run removes the oil and its enthalpy. The comparison at 60 s varies only the heater distribution. The centre-heated trial stops before loading.

![Steel maps at one minute](steel.svg)


## Stability of the coating

The maximum depth anywhere in the combined recording was 5.1677 mm. In the final second its largest fixed-cell jump was 0.0004315 mm. The largest fitted even/odd depth separation was 1.851e-05 mm for the reference grid and 7.622e-06 mm for the finer shell.

[Oil diagnostics](oil-diagnostics.csv) give the full-recording maximum, last-second maximum, largest absolute adjacent-sample change across fixed cells and the strongest alternating signal in any fixed cell. For each cell fit depth as an intercept plus a linear drift plus an alternating ±1 term over 61 samples including both endpoints of the last second. The diagnostic is twice the absolute alternating coefficient in mm. [Fixed-cell records](oil-tail.csv) follow the cell with the largest alternating signal in each run, with zero-based ring and sector. The deepest cell in the vessel can change between samples.

These are export-rate checks. In particular, the 120 Hz thermal trial saves only every second update. Its 60 Hz recording cannot exclude a two-step oscillation in the unsaved samples. No oscillation diagnostic establishes accurate oil rheology or grid convergence.

### Diagnostic pilot and definitive calculation

The original flux rule gave alternating separations of 4.004 mm and 6.470 mm on the two grids despite passing global inventory checks. The definitive run caps head exchange across each edge. The treatment comparisons in this report use the revised calculation. Treat its rule as a numerical stabilisation, with no claim of experimental calibration. [These plotted values](coating-figure.csv) compare identical cells within each grid using the worst original location, even if the maximum in the revised run is elsewhere. The image uses independent vertical scales. See [pilot input digests](pilot-inputs.sha256).

[Paired endpoint differences](changed-flux.csv) subtract the diagnostic pilot from the definitive run. Both use byte-identical action files for each paired trial. For the combined treatment the changes were -1.354 °C in mean food temperature, +0.250 g in net loss, -0.628 s in mean contact and +3 turns.

![Fixed-cell comparison](coating.svg)

## Evidence for selected film sequences

The [motion samples](motion-evidence.csv) are original 60 Hz observations in seconds from the start of preheating. In the 222.29–222.97 s burst the largest recorded flight count was **25 of 91** at tick 13369 (222.816667 s). At that instant 29 pieces touched steel directly. The other 37 were indirectly supported.

Withdrawal was instantaneous. At 190.233333 s the blade carried 12 pieces and the flight count was 1. At 190.250000 s the blade disappeared and 31 were airborne. This is a support change at the end of a prescribed stroke. It should be distinguished from flight during vessel motion.

The [two plotted histories](trace-evidence.csv) select IDs 52 and 51 by their extreme mean temperatures at the last observation. Labels are zero-based. The graph clock starts at loading. The solver has no resolved heat exchange through neighbouring pieces. A parcel that spends almost no time on steel can remain cold even while touching other hot pieces. The contrast may therefore be overstated.

![The two endpoint extremes and their cumulative steel contact](histories.svg)

## Independent checks

The Python audit read 181,812 CSV observations and their corresponding binary states. It verified each prescribed action, the 60 Hz clocks, matched initial cuts, legal class flags and field bounds, as well as the separately recorded parcel histories at one-second intervals. The raw binary fields use Float32. All ledger calculations use double precision.

| Largest absolute difference over all runs | Value |
|---|---:|
| Mass including coating and net loss | 1.101e-11 g |
| Combined heat ledger | 1.617e-06 J |
| Steel and oil ledger | 1.377e-07 J |
| Food ledger | 1.615e-06 J |
| Parcel heat sum vs. integrated contact transfer | 8.513e-09 J |
| Steel plus oil enthalpy recomputed from rounded fields | 0.004213 J |
| Mass-weighted food temperature from rounded fields | 9.029e-07 °C |
| Oil inventory from rounded fields | 4.618e-07 g |

The check separately closes the shell and food accounts. The shell receives initial enthalpy, 22 °C coating enthalpy, absorbed energy and signed room heat, and transfers contact heat to food. Food receives its entry enthalpy, contact heat, signed air heat and conversion heat, then loses exported vapour and gas enthalpy. The audit independently integrates the power schedule and recomputes the steel and oil inventory from the radial geometry and temperature fields. It uses the recorded food enthalpy because depthwise constituent inventories are absent from the film stream. No mechanical work is included in this thermal account. These checks can catch export or accounting errors but cannot validate the underlying constitutive physics.

### Reproduction

From the research checkout with Python 3.10+ and NumPy, replace the example paths with the recording and replay folders as applicable. Use a new empty results directory. Inputs are read only.

```sh
python3 wok/analyse.py "/path/to/states" "/path/to/analysis" --pilot "/path/to/pilot-states" --replay "/path/to/replay"
```

* [Endpoints](endpoints.csv) covers 11 loaded runs at 270 s. [Time histories](per-second.csv) includes empty heating. Pre-insertion food columns are zero sentinels. Distance is in mm unless a column explicitly specifies metres. Contact and airborne times are means per piece. Contact area uses the circular numerical footprints. Net loss includes any gas export and subtracts condensation.
* [Per-material endpoints](materials.csv) combines both pepper colours. Mean temperature and water fraction use current mass. Mean parcel denaturation uses equal piece weights, whereas the whole-load denaturation in the main output uses protein mass. Minima and maxima refer to piece means.
* [Perturbations](delta-from-combined.csv) subtract the combined endpoint in the indicated units. In the filenames, `only` is vessel motion alone and `toss` combines both actions. `plane` and `flat` are stationary and combined flat controls. `dry` omits oil. `friction` uses 0.40 instead of 0.25. `fine` uses 18 × 32 shell cells instead of 12 × 24. `depth` uses 12 cells per piece instead of six. `time` uses 120 Hz thermal and 600 Hz mechanical stepping instead of 60 and 300 Hz.
* [Audit maxima](run-audit.csv) distinguishes ledger residuals from Float32 reconstruction differences. Blank fields indicate no food. The largest recorded shell conduction step ratio was 0.5370. The maximum solver overlap diagnostic was 1.95%. The combined coating calculation invoked flux limits 713,185 times. This is a count of limited edge updates and does not measure experimental film accuracy.
* [Input checksums](inputs.sha256) refer to the recording directory. [Result checksums](SHA256SUMS) refer to this directory. Last digits and file hashes may vary with floating-point libraries. The charts are scalable vector graphics with no external resources.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex.
