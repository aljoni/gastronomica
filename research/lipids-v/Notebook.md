# Lipids V · Pressure, composition and collection

Research line from Lipids IV at c5b371921fe2f36217272aba28d53263f4db0528. No change to historical laws, saved experiments, desktop or refusal boundaries.

## Entry 1 · Questions fixed before computing

The previous model had fixed water, a prescribed charged lipid reservoir and extra storage disconnected from the tissue volume. The forks and receiving wells demonstrated a catch can lag an input. Start with a known input to distinguish collection dynamics from access. Seek the sign and magnitude of water–lipid coupling, its dependence on mobility and collection resistance, and whether similar central temperatures imply similar internal states. Test the null of no pressure source. Keep a case that obstructs one constituent while permitting its mobilisation. Check numerical diffusion of provenance separately from total mass.

Use the same reference geometry and deposit masks as the previous study. Check volume closure before carrying over the 1000 kg/m³ shortcut. At 724 g/kg lipid and 199 g/kg water, 900 and 1000 kg/m³ respectively, the liquid volumes alone exceed the old cell volume. Reusing that density for additive volumes is rejected before any flow calculation. Declare the new bulk density explicitly. Do not silently rescale the old reference.

A constrained cell benchmark can test a shrinking stress-free space, mobile competition, common pressure and heat transfer. An imposed internal volume change needs a separate mechanical work account. Do not claim a moving surface, resolved capillarity or a calibrated muscle law. Test a compliant free-boundary limit outside this fixed mesh. Names specify a design and origin labels. Constitutive inputs and operator choices determine every transfer.

Independent references, case tables and prior results stay immutable. Record dry, aqueous and lipid mass, source-class mass, sensible enthalpy and mechanical closure. For comparisons use equal time, separate histories at a matched central reading, local and bulk measures, and isolated intervention controls. Keep failure cases and report when a higher resolution or a plausible alternate assumption changes a conclusion.

## Entry 2 · First 768-cell trial

The 4 s pilot reached 70 °C at 4,428 s versus 6,808 s under step and ramp forcing. An externally fixed volume with zero imposed neutral-volume loss gave a 2.2×10⁻²⁶ g aqueous catch. Internal retained-to-mobile transfers introduce roundoff when their sum is reconstructed. Keep this measured numerical floor. The locked-flow control delivered exactly zero. Do not interpret trace attribution below closure error. All guards remained active. The initial 12 kPa modulus, 12% stress-free contraction, attraction-free transport and phase-specific access fractions are deliberately test parameters. No observation was used to select them.

At t=9,000 s the grid loses plate contact and its two drain boundaries close. Air is prescribed at 55 °C. The collecting apparatus can still empty. Interpret greater cup mass after this change as apparatus discharge. This is a controlled warm hold and an impermeable support, with no new supply from the specimen. There is no prediction of resting on an open rack.

## Entry 3 · Refinement and competing explanations

An early central probe followed the eight innermost cells. That would shrink the sampled volume by a factor of 27 on the finest mesh. The corrected comparison averages a fixed 20 mm cube on all grids. Source and target regions remain fixed 10 mm cubes. The qualified 56-case matrix supersedes the exploratory 52-case sweep. Four further crossed cases compare shutting each phase path against availability-only mobility or increased collector resistance. Preserve both generations separately.

At the first accepted 70 °C centre crossing, the faster programme delivered more water and lipid on all three grids. That is a conditional sign under those inputs. The durations, thermal profiles and imposed histories all differ. At equal elapsed time, pressure and collected mass can give very different accounts of the same process. The rescaled-modulus test is an exact ambiguity. The mobility-scale challenge changes the catches by orders of magnitude. Neither fits a muscle law. A measurement of cup mass alone would be particularly weak evidence for a release mechanism.

The tenfold change in local lipid attribution from a fixed source to a fixed recipient survives the corrected masks. Treat the path as unresolved. Follow-up work should first advect a compact known pulse through an independent channel with measured flow, quantify broadening and tagged arrival times, then repeat with a separately calibrated compliant receiver. Keep spatial and temporal refinement independent of any physical dispersion law. Compare a bounded conservative higher-order scheme with the first-order operator against the same reference before adding mechanical complexity.

## Entry 4 · What survived verification

A fresh reconstruction from the T9 Git bundle at a6b85088799f704e944044f31491198bf476a299 built on WD and reproduced all 74 file digests in [reference.sha256](reference.sha256). This includes the raw six-run recording, inspector, matched endpoints, 56 terminal binaries, tabulated controls, dairy analyses and downstream transactions. The reference excludes performance and operating-system logs. Comparisons used the same machine and toolchain.

* Independent binary parsing checked phase and tracer inventories, reconstructed pressures, sensible heat and stored work. Across sampled balance checks the maxima were 2.066 × 10⁻¹³ kg for mass, 4.245 × 10⁻¹⁵ kg for origins, 1.007 × 10⁻⁷ J for sensible heat and 2.769 × 10⁻¹⁴ J for mechanical closure (rounded up). No balance corrections were applied. The sealed analytical case gave zero discharge.
* Fresh JVMs generated 33 complete checkpoint states across the six histories and reproduced all six terminal binaries. The restricted case used 18 successive 600 s stages. The harness checked six threshold brackets and eight required refusals including truncation, byte alteration, invalid times, unsafe steps and an attempted overwrite. This tests resumption at confirmed boundaries. A pending file is unusable.
* All 577 Java tests in 77 suites passed with no skips, errors or failures. The 12 historical DCW examples (13 branches), two Full encodings and existing lipid refusal passed the compatibility checks. Of 20 Lipids IV references, **19 matched as written**. The raw source inventory check failed on record.json. Its only addition is the hash of the new SharedPores.java. Filtering just that line in memory reproduced the exact original. Both inventories and the unmodified failure log are retained. No reference was updated.
* The initial isolated Python audit needed the local helper directory resolved explicitly. The first browser harness tried an export behind a closed disclosure. The corrected offline Chromium run exercised comparison, three planes, eleven fields, rotation, seek, playback controls and four downloads. The original recording exported unchanged. Layout checks covered widths from 390 to 1470 pixels. No installation or cross-browser qualification is implied.
* The 12 downstream comparisons isolate deposition, thermal exchange, tool hold-up, runoff and repeated transfer. They cannot identify uptake into a specimen. The dairy loading fits leave discrepancies under recovery. No monotone butter warming law or general cheese law was admitted.

## Entry 5 · Compute-only measurements

Apple M2 Max, macOS 27.2 arm64, Homebrew OpenJDK 21.0.13.1, Python 3.9.6. One supervised run of each step-air case on WD. Each advances 10,800 s. Wall time includes fresh process launch, monitoring and terminal writing. RSS is the peak for the Java job from macOS time -l. Storage is one complete restart state. Rates describe this test machine and this workload only.

| Cells | Step, s | Wall, s | Simulated s / wall s | Peak RSS, MiB | State, bytes |
|---:|---:|---:|---:|---:|---:|
| 768 | 4 | 0.617 | 17,510 | 63.4 | 68,085 |
| 6,144 | 1 | 7.255 | 1,489 | 78.0 | 541,173 |
| 20,736 | 0.5 | 49.590 | 217.8 | 111.1 | 1,825,269 |

Lipids IV's median 14.88 s at 20,736 cells used a different equation set and a 1 s step. This comparison cannot isolate the cost of coupling. The viewer instead uses 222 full grid records at 768 cells (34,222,134 bytes of JSON). At the finest resolution storing a complete restart every half second for three hours would cost about 36.7 GiB per case by straight multiplication. Avoid that default. Reserve room for the previous valid state during writes, use coarse restart intervals plus narrow observation traces, and replay selected intervals from confirmed states. Bounded headless jobs can stop between generations under the external storage supervisor.
