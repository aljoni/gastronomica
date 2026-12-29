# Into the Frying Pan · Lipids XIX

**What keeps changing when the heater switches off?** A synthetic 20 mm specimen starts at 15 °C on a 49 °C pan. Halfway through, the heater stops. The base cools, the specimen warms and the liquid outside it grows from **0.100 to 0.336 mL**. Both the body and the released liquid exchange heat with the computed metal. The calculation does not identify the behaviour of a particular cooking fat.

[![Direct at 360 seconds. The film depth is colour coded on the computational grid.](plates/Surface.png)](plates/Surface.png)

[**Get the offline source laboratory**](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xix/research/lipids-xix/downloads/Into-the-Frying-Pan.zip) · [SHA-256](downloads/SHA256SUMS) · [First experiment](Guide.md) · [27 answers and unresolved research](Questions.md) · [Reproduction record](Verification.md)

Extract the archive. With a desktop JDK 21, run `sh Explore.command` from the extracted directory on macOS or Linux or launch `Explore.cmd` on Windows. No installation of Studio is needed. **Direct** opens on launch. Choose **Close**, press **Play** and inspect **Depth** after 180 s. Click a liquid patch and open **History**. Choose **Closed**, press **Run** and select **Pair**. The sealed control retains its liquid even when the transition index reaches one.

**[Where did the height go?](release/README.md)** An independent reconstruction finds a 41% reduction in height with 4.2% mass loss. The outer film first becomes drawable 33 seconds after release begins. Doubling the input advances phase conversion, yet the sign of the tiny difference in final discharge changes with the film grid. The audit includes a new comparison input and reproducible checks. The original downloadable kit is unchanged.

## Five ways to use the same pan

| Trial | Calculated interaction | Boundary |
|---|---|---|
| [Centre, Ring](heat/README.md) | Finite floor and wall, known absorbed power, losses and stored heat | Radial mean, through-thickness average, no handle heating |
| [Column, Warmer, Residual, Matched](Coupling.md) | Fixed layered sample and floor exchange the same joules with opposite signs | Refined coconut inputs, trial enthalpy shape, heating only |
| [Direct, Closed](Direct.md) | Deformed body and external film in direct reciprocal contact with metal | Synthetic access and constrained geometry. Local 60 mm receiving square, no underflow |
| [Release, Retain](Coupling.md) | Same body family on an instrumented insert with separate heat capacity | Finite link to area-equivalent floor disk. Different thermal circuit |
| [Level, Olive, Canola, Safflower, Reverse](oil/README.md) | Finite oil driven by gravity and surface height with viscosity from local metal temperature | Prescribed instantaneous thermal equilibration, no sensible heat feedback, wetting or lift |

### A second look at what the eye misses

Hold 32 W for the full 360 s instead of switching off at 180 s. The two bodies look remarkably similar. The final metal centres are **53.518 and 39.034 °C**, but the hotter trial releases only **0.164 µL less** at the standard resolution. The change is smaller than the error suggested by body refinement. Inventory alone would be a poor thermometer. The [history comparison](History.csv) tests four body grids and a shorter timestep. All runs branch at 56 s and agree byte for byte through 180 s. The change in power begins then. [Source](History.java)

The [matched centre test](Coupling.md) asks the inverse question. Two 4320 J histories give the same centre temperature to displayed precision yet the samples absorb different amounts of heat. Contact uncertainty is much larger than this difference.

[![Temperature in the instrumented insert control at 210 seconds](plates/Probe.png)](plates/Probe.png)

The first plate uses [Direct](lab/Direct.hob) with [Surface](lab/Surface.mshot), frame 200. The second shows the separate [Release](lab/Release.hob) insert with [Inspect](lab/Inspect.mshot), frame 120. These are public software-rendered diagnostic views. Their geometry and saved calculation format are shared with a private workstation study. The room, application and film are separate. Camera interpolation never creates intermediate numerical states.

### Evidence and limits

* [Ten fat profiles](structure/register.json) and [calorimetry tests](structure/README.md) identify measured inputs, incompatible samples and unsuccessful approximations. Refined coconut oil is the most tractable thermal starting point examined. Even this test cannot convert its index into measured accessible liquid.
* [Metal](heat/Evidence.csv), [oil](oil/Evidence.csv) and [interface](interface/Evidence.csv) registers give sources and limits. [Shear tests](interface/README.md) show why surface tracers can move against the depth mean. The level gravity film cannot predict a thermally opened dry spot.
* [Breaking Contact](../lipids-xviii/README.md) retains the flooded load experiment. A finite precharged chamber can affect both support and heating. We do not place that chamber inside this specimen.
* [Prospective design](Plan.md), [physical assessment proposal](Protocol.md), [open questions](Questions.md) and [credits](Credits.txt). No independently validated product, cooking recommendation, predictive appearance, new Studio release or food safety qualification.

### From a source checkout

Run from this directory with an unused output path, JDK 21, a POSIX shell and Python 3.9 or newer. The script works offline. See [Verification](Verification.md) for individual commands and comparison scope.

```sh
sh run.sh ../pan-results
# Optional longer sweeps and prior generations in a second unused folder
sh run.sh ../pan-extended extended
```
