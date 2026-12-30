# The Nature of Fat · Lipids XVII

**30 December 2026 · R2 · [GS-2026-003](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-003)**
The [original RATE legend](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/lab/DoseView.java#L167) rounded the upper limit to 2 × mean. The colour scale has always saturated at **1.6 × mean**. The calculation, probe values and conclusions are unchanged. The original plate below shows viscosity, so its key is unaffected. [Original kit](https://github.com/aljoni/gastronomica/blob/6b3fec673ffc15b8fc7a77f56351ce5a5426d79b/research/lipids-xvii/downloads/The-Nature-of-Fat.zip) · [Original checksum](downloads/SHA256SUMS).

**Can two devices deliver exactly the same liquid and disagree about who carries the weight?**

Yes. In two controlled calculations the collector reads the same at every instant. With the gap clamped, one pressure field could overcome a 5 mN load and the other could not. Both require a film that is already there. We still need to measure how a specimen could provide that liquid and pressure.

[**Download the R2 offline source laboratory**](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xvii/research/lipids-xvii/downloads/r2/The-Nature-of-Fat-r2.zip) · [Start](lab/Start.txt) · [Guide](lab/Guide.md) · [R2 checksum](downloads/r2/SHA256SUMS)

[![Viscosity through the finite bridge after the cooling intervention](plates/Probe.png)](lab/Guide.md)

## A finite charge and a change of mind

Try **Cool at 3 s**. Play to 15 seconds. On the warm side the lid is already resting on the stops. On the cool side a layer thinner than a tenth of a millimetre still carries the load. In this separate moving experiment pressure comes from the closing motion. A fixed liquid dose is conserved through expansion and overflow. There is no spontaneous lift.

Swap only the viscosity curve. These are three published sets of liquid stress slopes in the **same synthetic apparatus**. All start with a connected 39 µL charge at 38 °C. The base stays at 60 °C and the closing force is 5 mN.

| Viscosity input | First overflow | Stops reached | Volume expelled by 24 s |
|---|---:|---:|---:|
| Safflower | 2.831 s | 10.562 s | 13.867 µL |
| Canola | 3.261 s | 12.115 s | 13.867 µL |
| Olive | 3.436 s | 12.718 s | 13.867 µL |

The collection time changes. The terminal volume is fixed by the charge and the gap at the stops. A late weighing alone could miss the entire difference. No complete commercial oil, butter, pan or food-safety prediction. No independent validation of this apparatus.

## Explore the evidence

* [Materials](origin/README.md) · [Machine-readable register](origin/register.json). Compare two cocoa butter histories, ten paired butter and butter-oil observations, milk-fat variability and three alternative interpretations of oil loss.
* [Entry](entry/README.md) · [Pressure supply](source/README.md). Separate the effects of wetting, trapped gas, finite supply and an initially filled clearance. See where a coarse calculation reverses the force decision.
* [Provenance](trace/README.md). A narrow pulse under compression and reversal. The best result depends on knowing more about the initial distribution. The wrong transport assumption can give 200% relative error.
* [25 questions](Questions.md) · [Model](Model.md) · [Parameters](Evidence.csv) · [Proposed measurements](Protocol.md) · [Tests](Criteria.md) · [Numerical findings](Verification.md) · [Core](../../engine/core/src/main/java/org/gastronomica/Bridge.java). The original [fully flooded guide](../lipids-xvi/README.md) remains available.

## Reproduce

The kit runs offline with a desktop JDK 21. Extract first, run `sh Explore.command` on macOS or Linux or use Explore.cmd on Windows. To regenerate the numerical work from this repository use a JDK 21, Python 3.9+ and a POSIX shell. Start at the repository root with fresh output names.

```sh
python3 -IB tools/check.py
cd research/lipids-xvii
sh run.sh output
(cd output && shasum -a 256 -c ../results.sha256)
```

The script compiles shared Core sources, repeats the sweep, compares the original slab solution, checks fresh-process continuation, runs the contact and material studies, rebuilds the kit, draws the plate and tests the offline panel. The final checksum line is optional and targets byte identity on the reference host. Use numerical tests when floating-point libraries differ. Publication contains the scientific instrument only. No Studio installation or private production files needed.

[AI assistance and credit](Credits.txt) · [Licence](../../LICENSE) · [Notices](../../NOTICE) · [Source-specific attribution](origin/README.md)
