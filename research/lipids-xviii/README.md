# Lipids XVIII · Breaking Contact

**30 December 2026 · R2 · [GS-2026-003](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-003)**
The [original RATE legend](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/lab/LiftView.java#L181) rounded the upper limit to 2 × mean. The colour scale has always saturated at **1.6 × mean**. The calculation, probe values and conclusions are unchanged. The original plate below shows gauge pressure, so its key is unaffected. [Original kit](https://github.com/aljoni/gastronomica/blob/01847db7b2be377e8a60c82bac75243a8e33465b/research/lipids-xviii/downloads/Breaking-Contact.zip) · [Original checksum](downloads/SHA256SUMS).

**Can a finite liquid charge lift its own container?** Yes for a prefilled, counterbalanced disk with stored pressure. Under a net 5 mN load the synthetic lid clears its stops by about **4.16 µm** and returns. A smaller charge supplies the collector without ever lifting the lid. Heating changes access to stored liquid. None of the results shows that melting alone creates pressure.

[![Gauge pressure in the flooded disk at 3 seconds](plates/Probe.png)](plates/Probe.png)

[**Download the R2 offline laboratory**](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xviii/research/lipids-xviii/downloads/r2/Breaking-Contact-r2.zip) · [R2 checksum](downloads/r2/SHA256SUMS) · [Controls and field guide](lab/Guide.md) · [Thirty answers and open questions](Questions.md)

Extract the whole source kit. With a desktop JDK 21, run `sh Explore.command` from its folder on macOS or Linux, or Explore.cmd on Windows. Try **Cool at 3 s**, then play and pause at 7 s. The heated reference is back on the stops while the cooler branch is still above them. Switch to BELOW for a ring probe, PROFILE for depth temperatures. Use Apparatus to change a property, Raw for stage timing and Branch to keep an earlier calculation intact. This independent research tool requires no Studio installation. There is no application binary or cinematic project in the kit.

### What the picture means

The initial 80 µm gap holds 25.13 µL **before** the experiment. A separate spring-like chamber starts at 100 Pa and 10 µL. The surrounding stop symbols are schematic. The gap exaggeration is 72× in section, colour denotes a computed field, and each observation is a real calculation tick. There is no calibrated optical prediction. The diagnostic image uses [Probe.mshot](lab/Probe.mshot), [Return.rig](lab/Return.rig) and frame 120. During the temperature switch the bath changes instantly in the model. The lid and film retain their previous state.

| Investigation | Finding |
|---|---|
| [Contact and thermal feedback](Model.md) | Motion and loss of the stop heat path change the next thermal state. Later the cooler lid draws more power even though it has absorbed less heat. |
| [First entry and liquid bridges](edge/README.md) | A pressure-only decision can be wrong once the contact line contributes force. Gas can arrest a front. These are independent controls. |
| [Ten structured fats](origin/README.md) | Partial measurements do not identify a single culinary-fat law. At equal connected volume, the early and late delivery rankings can reverse in an ideal duct test. |
| [Whose liquid?](trace/README.md) | A measured transfer ledger can permit opposite destinations for a narrow label. Exact order is additional information. |
| [Verification and failed approaches](Verification.md) | An energy-conserving step missed an entire departure. One near-threshold configuration still refuses to decide. |
| [Physical protocol](Protocol.md) | Proposed measurements separate pressure, support, gas, wetting, collection and heat. No new physical trials have been made. |

### Reproduce from a checkout

Use JDK 21 and Python 3.9+ with its standard library. From the root of this branch, choose a fresh destination outside the checkout.

```sh
python3 -IB tools/check.py
cd research/lipids-xviii
sh run.sh ../../../Trial18
manifest="$PWD/results.sha256"
(cd ../../../Trial18 && shasum -a 256 -c "$manifest")
```

Append `extended` to the run command to regenerate XVII and the historical butter control. The full suite compiles Core directly, without a GUI, produces the twelve experiments, both spatial exports per run, independent references, an offscreen panel test, a public diagnostic plate and the complete offline source kit. Run instructions for a modified experiment are in the [guide](lab/Guide.md). The [independent radial comparison](verify.py) uses the historical analytical benchmark from [XVII](../lipids-xvii/source/README.md). Preserve raw inputs and compare both event and aggregate differences when bytes differ. Wall clock and generated inspection images may differ across environments.

Records include [apparatus evidence](Evidence.csv), [material register](origin/register.json), [interface evidence](edge/Evidence.csv), [criteria](Criteria.md), [separate axes](Sweep.csv), [joint tests](Response.csv), [continuum tests](Continuous.csv) and [reference hashes](results.sha256). Initial checks on the reference host included a clean local recompile, full rerun and matching hashes. No ingredient validation, spontaneous dry lift or safety qualification is claimed.

[Licence](../../LICENSE) · [Notice](../../NOTICE) · [Credits and AI assistance](Credits.txt). Published facts and original calculations only. Study-specific rights and limitations remain with the respective source records.
