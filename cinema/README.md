# From a film to a numerical experiment

For the fifth film, see [Breath of the Wok](../docs/WOK.md), [scene definitions and edit](../wok/film/Production.md) and [renderer limitations](../wok/film/diagnostics/README.md). The original production follows.

Each sequence starts with a material, boundaries and an action history. The renderer can revisit a recorded instant, display a cross-section or advance several simulated minutes in a few seconds. The edit never advances the solver. **The numerical studies require no GPU, media downloads, music or installed Lab application.**

| Study | Recreate and check the simulation | Optional production tools for Apple Silicon |
|---|---|---|
| [The Science of Cooking](https://youtu.be/MLorS1j9eEc) | [Five histories](experiments.json) and [reference digests](expected.sha256), run below | [Camera, readout audit, procedural sound and picture](cooking/README.md) |
| Fire and Ice | [Matched refrigerated and partially frozen states](../fire/README.md) | [Original production](../fire/README.md) and [musical edition](ice/README.md) |
| Breaking Apart | [Three mechanical treatments of mince](../stir/README.md) | [Original views](../stir/film/Art.md) and [editorial workflow](../stir/score/Production.md) |
| The Art of Scrambling | [Three mechanical treatments of beaten egg](../stir/README.md) | [Original views](../stir/film/Art.md) and [editorial workflow](../stir/score/Production.md) |

## The Science of Cooking

Run from the source root with JDK 21 (`javac` and `java` on PATH) and Python 3.9+ on a clean checkout. Use a new output directory each time. On Windows, substitute `py -3` for `python3` if needed.

```sh
python3 -B cinema/reproduce.py cooking-run
```

[reproduce.py](reproduce.py) compiles the checked-out Java Core and [shared Lab worker](../labs/macos/Engine/LabEngine.java) in a temporary directory. Despite its historical location, this worker has no Apple framework dependencies. The command verifies 22 SHA-256 values, including the hashes of streamed states. Add `--frames` to retain those states for offline rendering or cell analysis, allowing about 1 GB. The small default output retains the following files.

* **observations.csv** contains 4,993 one-second samples and 11 additional pre-action samples. At action boundaries, select `before` or `after` explicitly. The `tick_s` column follows the device. The specimen clock `food_s` starts at insertion. The first and last cells belong to fixed material faces, which change orientation at a turn. A cell average can differ from a physical surface reading.
* **replays/*.json** contains five action histories with end checkpoints. In Lab, use **Experiment → Replay & verify** and choose one JSON file. The files preserve the original Lab format 4 and Core 0.7.0 identity for byte comparison with the [original release](https://github.com/aljoni/gastronomica/releases/tag/core-v0.7.0). The new build generates and checks them directly.
* **stream-digests.txt** lists the actual hashes for all 22 outputs. **SHA256SUMS** lists reference hashes for the retained files. In a POSIX shell, run `(cd cooking-run && shasum -a 256 -c SHA256SUMS)` or use `sha256sum -c`. Line endings in the observation stream are normalised to LF. Investigate any mismatch against the original reference before claiming a matching reproduction.

### Study design and expected endpoints

All five trials use 40 depth cells per column and a 22 °C room. Pan contact coefficients below are nominal, in W/(m² K). The final two columns are simulated results at the end of each complete recording. Some shots end sooner.

| Trial and seed | Conditions and schedule in simulated seconds | Food mass (g) | Mid-depth (°C) |
|---|---|---:|---:|
| egg · 1845 | Moving columns at 12 °C, 15 mm dome. Pan 184 °C, contact 250. End 200. | 38.586 | 84.392 thick white |
| bacon · 19383 | Coupled strip at 8 °C, 4 mm. Pan 170 °C, contact 310. Turn 120, 240, 360. End 480. | 23.072 | 94.806 central lean |
| steak · 38452 | Finite pan from 22 °C targeting 232 °C, contact 410. Add 15 g butter at 4 °C at 160. Insert 28 mm, 296.8 g, 8 °C slab at 178. Turn 438, move to board 618. End 980. | 280.768 | 38.099 beef |
| dry · 38452 | Same starting specimen, moving geometry. Prescribed 232 °C, contact 410, dry pan. Turn 260, move to board 400. End 868. | 269.258 | 39.075 beef |
| bread · 2743 | Prescribed 210 °C oven, tray contact 35, convection 12 W/(m² K), vapour pressure 1200 Pa. Insert 300 g at 26 °C, 45 mm, 65% hydration and 3600 s proof at tick 60. Cool from 2160. End 2460. | 276.401 | 81.341 crumb |

The [catalogue](../engine/core/src/main/resources/org/gastronomica/ingredients.tsv), [specimen and boundary definitions](../labs/macos/Engine/Experiment.java), [strip model](../labs/macos/Engine/StripTrial.java) and [oven adapter](../labs/macos/Engine/OvenBench.java) are the executable material specification. The two steaks differ in pan dynamics, history and geometry model as well as medium. Their contrast cannot isolate a causal effect of butter. The empty oven interval has no simulated preheating transient.

### What a match establishes

The recorder checks the clock, cell counts, finite values, water and transformation bounds, independent cell-mass sum, and whole-trial balances at every sample. Its ledger includes venting, evaporation and condensation, liquid efflux, and any pan, collected pool and butter inventories. Internal exchanges cancel. The absolute residual limits are 10⁻⁷ g and 10⁻⁴ J. A fresh Apple Silicon run observed maxima of 1.39 × 10⁻¹² g and 7.09 × 10⁻⁹ J. Each study restarts with the same actions and requests up to 17 seconds per call. Final snapshot, saved checkpoint and restored snapshot must agree with the one-second run. This tests command batching at the same numerical step.

These checks assess accounting and reproducibility. They do not validate predictive accuracy, optical appearance, acoustic synthesis, reaction kinetics or mechanical constitutive laws. **Experimental research software. Never use these simulations to assess food safety or suitability for consumption.**

Conceived and directed by Alex Nicholson. Research, implementation, verification, documentation and cinematic production involved substantial AI assistance from ChatGPT and OpenAI Codex. See the [project licence](../LICENSE) and [notices](../THIRD_PARTY.md). No external music, fonts or encoded films are distributed here.
