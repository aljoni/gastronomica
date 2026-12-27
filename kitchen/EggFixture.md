# Starting states for a second load

[EggFixture.java](EggFixture.java) is a protocol adapter. It calls the published Lab's Java projection and the Core solvers. No Swift, Metal, renderer, image or animation enters the computation. Each call starts an independent experimental arm. The plate, medium, receiver and any detached columns belong to that arm. Comparisons between arms are counterfactuals.

## Material and apparatus provenance

The baseline is [Core and CLI 0.10.0, Lab 0.8.0](https://github.com/aljoni/gastronomica/commit/8b004e84dd248f5d35b088e53f1609a9ec2cacff). Use Java 21. The fixture can also be compiled against that [Core JAR](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/gastronomica-0.10.0.jar) for isolation. From the repository root, with `CORE` pointing at the JAR, run

```sh
classes=$(mktemp -d)
javac -Xlint:all -Werror -cp "$CORE" -d "$classes" labs/macos/Engine/*.java kitchen/EggFixture.java
```

Compile the calling research client in the same default package. Use `EggFixture.station(condition, cells, dt)` before `EggFixture.egg(cells)`. The returned station contains `pan()` and `bacon()`. The latter is an immutable list of mutable, independently owned material columns in station-major order, lean then adipose. It is empty for all non-bacon conditions. A concurrent caller must advance these prior loads on the rack through **every** further interval and include them exactly once in the original plate balance. Use `body.advance(seconds, EggFixture.RACK, EggFixture.RACK, true, true)` per coupling interval. Remaining water drip leaves the system and further lipid drainage is off. Transferring the egg elsewhere requires a wider accounting scope than one plate.

- **Egg.** [Experiment.Sample.project](../labs/macos/Engine/Experiment.java) reproduces the moving projection in [egg-moving.json](../labs/macos/examples/egg-moving.json). Seed 1845, 12 °C, 15 mm dome, nominal 40 cells per column, isotropic partial contraction 0.5. Thin white is 2 mm over 45 cm², thick white 5 mm over 40 cm², and the dome 15 mm over 12 cm² including a 2 mm white support. The interface cell is split by volume. Masses are 9.360, 20.800 and 18.408 g, totalling 48.568 g. The seed is retained as preset metadata. These column definitions do not draw random samples. The legacy example's 260 °C prescribed plate and exposure schedule are **not** used. The fixture ends just before egg contact.
- **Plate.** The [independent pan](../engine/docs/pan-lifecycle.md) starts at 22 °C in a 22 °C room. Area 0.040 m², capacity 700 J/K, limit 900 W, loss 2.5 W/K. These are scenario inputs. Preheat toward 170 °C from 0 to 180 s. Hold that target until 660 s. Only the bacon condition receives food during this interval. Steel temperature is solved, never overwritten. The plate is still live after lifting.
- **Bacon.** [StripTrial](../labs/macos/Engine/StripTrial.java) supplies the 11-station formulation from [bacon-coupled.json](../labs/macos/examples/bacon-coupled.json). Seed 19383, initial 8 °C, 4 mm, 152 mm length, 90 cm², nominal 40 cells per lane, 36.018 g. Start the moving strip unbound in dry mode with mechanical feedback, then attach it to the already preheated finite pan before advancing. Both lanes use the released drainage law. Dry contact is 310 W/(m² K). Exposed food sees the Lab's 25 °C local air, with the pan and films coupled to the 22 °C room. Turn at strip ages 120, 240 and 360 s, then detach at 480 s. The coupled example instead uses a prescribed plate with no preheat and the strip air boundary for the pool. The physical exposure and checkpoint therefore differ even at the reference resolution.
- **Conditioning.** At kitchen time 660 s all targets change to 184 °C. `dry` stays empty. `thin` and `deep` receive 1 and 8 g respectively of the [catalogue oil](../engine/core/src/main/resources/org/gastronomica/ingredients.tsv) at 22 °C, density 917 kg/m³, nominal film depth 0.10 mm and plate conductance 250 W/(m² K). The melt band −20 to −1 °C simply makes this model lipid liquid throughout the interval, with zero fusion term. `bacon` receives no added charge. Its prior water and lipid remain in the [receiver](../engine/docs/pool.md). Advance for another 60 s. The detached 22 columns cool on both faces in 22 °C air with 8 W/(m² K), emissivity 0.9, mass-transfer speed 0.006 m/s and water partial pressure 1,200 Pa. The rack has no thermal node or contact resistance. The plate and prior material are now 720 s and 540 s old respectively.

The four main conditions are `dry`, `thin`, `deep` and `bacon`. A separate supplementary condition, `ratio`, uses the same oil specification and timing but 4.8568 g of oil, exactly 1:10 relative to the initial 48.568 g egg mass. Its film reaches the plate area limit and has an average depth of about 0.132 mm. This is a starting mass ratio, with no assumption about how much oil is eventually taken up.

These are **preconditioning** thicknesses. In the [charge model](../engine/docs/medium.md) the thin charge covers approximately 109 cm² and the deep charge reaches the 400 cm² plate limit, giving a mean film depth of about 0.218 mm. Neither represents deep frying. The charge model allows preferential overlap with food. Drained bacon lipid uses the receiver's separate 0.5 mm depth scale, 925 kg/m³ density and random overlap rule. No egg is present during this preparation.

At 720 s [the egg experiment](Oil.md) preserves the plate temperature and the donor's mass, temperature and sensible energy. It recomputes coverage for **both** sources using the same 829.1 kg/m³ hot-oil proxy, 0.10 mm depth scale and uniform random overlap. Every column sees the same expected wet fraction. There is no random draw or preferential placement beneath the egg. Initial fractions are 0 for dry, 0.3015 for thin, 1 for deep, 0.6254 for bacon at the reference step and 1 for ratio. Thus a thin charge with sufficient volume to cover the footprint when concentrated wets only part of it in this study. The history and inventory still differ between arms. Lipid chemistry is held common.

## Checks at 720 seconds

With 40 cells and a maximum coupling interval of 1 s the four primary finite plates all reached 184 °C. Both added charges reached 177.769231 °C. The bacon receiver held 2.072222 g lipid, zero water and a temperature of 177.769088 °C. The cooled bacon weighed 22.693519 g. Maximum absolute residuals across the four final plate balances were below 10⁻¹⁶ kg and 6 × 10⁻¹⁰ J. The fixture checks the complete current balance at removal and insertion, including prior loads, against limits of 10⁻¹¹ kg and 10⁻⁵ J. It rejects unequal plate temperatures or clocks.

| Cells per lane | Maximum step (s) | Collected lipid (g) | Bacon after rack (g) |
|---:|---:|---:|---:|
| 40 | 1 | 2.072222 | 22.693519 |
| 40 | 0.5 | 2.073125 | 22.686114 |
| 40 | 0.25 | 2.073708 | 22.682248 |
| 40 | 0.125 | 2.073993 | 22.680314 |
| 20 | 0.25 | 1.964602 | 22.787295 |
| 80 | 0.25 | 2.111855 | 22.643895 |

At **40 cells**, all five conditions were checked independently at both **0.25 s** and **0.125 s**. In all ten runs the pan reached 720 s and 184 °C, with exactly zero water in the exudate receiver at egg admission. The three added oil films reached 177.769231 °C at displayed precision. The bacon receiver reached 177.769186 and 177.769195 °C respectively. The largest absolute residuals at this checkpoint were below 2.30 × 10⁻¹⁶ kg and 1.86 × 10⁻⁹ J.

Each prescribed interval uses equal substeps no longer than the requested maximum. Refining the depth grid changes how much lipid reaches the pan more than refining the time interval over this range. Record the preparation resolution alongside later uptake results. There is no artificial correction to force equal lipid inventory. The baseline fixture includes no adhering solids, seasoning, film carried away with the bacon or uptake by the egg. Any subsequent material exchange requires its own accounting and validation. This is a numerical control and cannot assess food safety, suitability for consumption or flavour.
