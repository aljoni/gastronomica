# What survived the tests

**30 December 2026 · R2 · [GS-2026-003](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-003)**
The [original RATE legend](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/lab/DoseView.java#L167) rounded the upper limit to 2 × mean. The colour scale has always saturated at **1.6 × mean**. The calculation, probe values and conclusions are unchanged.

## R2 display regression

The key and probe could overlap. R2 reserves separate space for them, marks the observation tick explicitly and displays the graph duration to 0.01 s so that a final 0.05 s interval remains visible. The gap history axis also preserves fractional initial clearances. Historical plates and the [original verification record](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/Verification.md) remain available. Regenerating a plate with R2 changes its typography.

The [desk test](lab/DoseDeskTest.java) checks the actual rendered key and probe against expected text, verifies the colours at the endpoints and tests fractional and integer labels. For initially uniform viscosity and nonzero radial flow, the analytical profile divided by its depth mean is 6z(1−z) for normalised height z. The test integrates this over each layer and checks the displayed field before rounding. At 3.00 s (tick 60), the Cool profile at layer 10 reads 1.37 × mean to two decimals in both editions. Use the [reproduction instructions](README.md) and check the unchanged [numerical hashes](results.sha256).

To see this example after the full run, set `out` to its output directory. From this investigation’s directory, use a fresh shot file and output image.

```sh
printf '%s\n' '0 60 PROFILE RATE 0 24 1 10 Radial flow density' '1 60 PROFILE RATE 0 24 1 10 End' > "$out/Rate.mshot"
java -Djava.awt.headless=true -cp "$out/classes" org.gastronomica.research.DosePlate \
  "$out/Cool/history.bridge" "$out/Rate.mshot" 1920 0 "$out/Rate.png"
```

[Acceptance contract](Criteria.md) · [Thermal comparison](slab.csv) · [52 coupled cases](Sweep.csv) · [270 heat-path observations](Contact.csv) · [Independent checks](verify.py) · [Replay hashes](results.sha256)

## Thermal resolution before viscosity

Same static plane slab as [XVI](../lipids-xvi/thermal/slab.py), 400 mm², constant base step 20→48 °C, lid 12 J/K, 200 µm, perfect contact. The continuum eigenseries gives 30.696271 °C mean and 20.005694 °C top at 60 ms. The old mean was **5.187015 K low**. With 6000 backward steps the one-cell result is again 5.18719 K low. At 8, 16, 32, 64 and 128 cells the errors are −0.09651, −0.02422, −0.00636, −0.00190 and −0.00079 K. At 128 the lid error is +0.0000026 K. Keeping 16 layers and varying steps from 60 through 600 to 6000 gives −0.0654, −0.0280 and −0.0242 K. The 60-step run fails the mean target. Output comparison.csv includes six gaps. On a manufactured 60→40 °C gradient with halving viscosity per 15 K increase, independent midpoint quadrature gives m = 4.1382661 (Pa s)⁻¹. At 128 layers the error is −2.17 parts per million.

## Moving finite bridge

With the olive slope substitution, 39 µL, 5 mN and 38→60 °C, the resolved bridge reaches its first overflow at 3.43632 s and its stops at 12.71750 s (32 layers, 1.25 ms). At the latter time it retains 25.133 µL. After 24 s the collected 13.867 µL contains 1.44863 J relative to 0 °C. Base heat 27.8941 J. Normal work 0.600 µJ. Holding viscosity at its initial value delays contact to 23.3340 s. In the cooling branch overflow starts at 3.65643 s and the stops engage at 22.32977 s. Identical final collected volume, only 0.93254 J collected. The volume here is a geometric constraint. It cannot discriminate the constitutive curves after the stops engage.

| Resolution varied separately | Mean °C at 50 ms | Pressure Pa at 3 s | Stop s | Output heat J |
|---|---:|---:|---:|---:|
| 1 layer, 0.5 ms | 41.7855 | 32.799 | 12.701255 | 1.447528 |
| 4 layers, 0.5 ms | 45.4983 | 32.850 | 12.717322 | 1.448557 |
| 16 layers, 0.5 ms | 45.8298 | 32.850 | 12.717166 | 1.448640 |
| 256 layers, 0.5 ms | 45.8493 | 32.850 | 12.717210 | 1.448641 |
| 64 layers, 50 ms | 44.5571 | 32.892 | 12.738613 | 1.448141 |
| 64 layers, 1.25 ms | 45.8236 | 32.851 | 12.717520 | 1.448634 |
| 64 layers, 0.3125 ms | 45.8546 | 32.850 | 12.717114 | 1.448644 |

A small contact-time error hides a large early mean-temperature error. Using only the actual mean at 50 ms to compute hydraulic mobility gives −1.97% versus the depth integral at 256 layers. At fixed speed this would require about 2.01% more pressure. Under imposed force it changes closing speed instead. The contact-time sequence even changes direction under depth refinement. The coupled calculation has a numerical comparison, no exact free-boundary thermal solution. Cross-check with the constant-viscosity limits, independent Gaussian mobility quadrature, local pressure law, measured displacement work, heat balance and analytical slab before using it. Reconstructed mass is constrained by a single surviving charge. The separate source and tracer checks test more demanding transfers.

Label change alone leaves all output columns identical. Two rows with the same alias and different viscosities diverge. A synthetic arithmetic midpoint at the three knots gives 11.6432 s. No mixture law is inferred. At 5 mN, increasing charge from 24 to 60 µL moves the stop from 7.865 to 13.892 s. The 24 µL case reaches 101.49 s⁻¹ sampled shear and is synthetic sensitivity only. The Small preset uses 2 mN. At 39 µL varying resistance from zero to 0.001 m² K/W delays the stop to 14.497 s. The 2 mN force sweep and 37 °C bath case do not reach a stop by 24 s. Event −1 means unobserved through the end. Sweep maxima sample the 20 Hz record. They do not bound all substeps.

## Heat path and memory

With 64 bands per interval and 16 steps/s, first-hot liquid grams were 0.9220 (gas gap), 0.9771 (lower direct), 0.9786 (half filled), 0.9835 (liquid) and 0.9856 (higher direct). The full liquid path increases or reduces production depending on the reference. The full liquid path leaves 0.82562 g liquid at 120 s and 0.98592 at 180 s. The second hot state differs despite the same bath. The sign of the first-hot ranking persists at the coarser settings. Synthetic phase rates, prescribed coverage and zero gap storage. No evidence of hydraulic feedback from the specimen. Compare the sealed [independent cooling alternatives](../lipids-ix/phase/README.md).

## Adverse tests and performance

* At exactly 35 °C an unshifted absolute-temperature solve could produce 34.99999999999999 °C at uniform rest. Solving for departures from the bath eliminates this failure. A high-resolution 20 µm conditioning probe in a separate reconstruction raised a roughly 10⁻⁷ J imbalance. Enforce the 10⁻⁸ J refusal, without adjusting temperatures. Excess layer turnover, overfill, a dry suspended lid and fast gaps fail explicitly. Historical scientific limits stand.
* All six records passed the external checks on 481 observations each. Sweep residuals below 2×10⁻¹¹ J, mass within 10⁻¹² kg. Resuming at tick 119 and branching at tick 60 reproduced the corresponding independent binaries and exports. UI tests exercise cancellation, altered history, long runs, damaged saves and preserving the previous record.
* Apple M2 Max, Java 21, 24 simulated seconds, 40 substeps per 50 ms, three warm repetitions per resolution during other work. Median solve times at 4, 16, 32 and 128 layers were 16.8, 52.0, 100.4 and 390.2 ms. State arrays and scalar payloads were 46176, 92352, 153920 and 523328 bytes plus metadata and digest. Whole 52-run sweep took 9.90 s with 391348224 bytes maximum resident set. No throughput guarantee. Rendering and scheduled observation timing are independent.
* [Tracer failure](trace/README.md), [force threshold inversion](source/README.md) and [competing material explanations](origin/README.md) remain part of qualification. No biological, optical, safety or real cooking validation.
