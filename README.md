# Gastronomica

**A material-based cooking simulator for Java 21, with interactive laboratories for macOS, Windows and Linux.**

> **AI-assisted development.** Alex Nicholson conceived and directs Gastronomica. OpenAI Codex and ChatGPT contributed substantially to research, implementation, testing and documentation. [How the project is developed and verified](docs/AI-DEVELOPMENT.md)

Give a sample a composition and a shape. Heat one face, turn it over and follow the temperature, water content and structure through its depth. Change a single assumption about contact and repeat the experiment.

[Run Lab](#run-lab) · [Use Java](#use-core-from-java) · [Reproduce a study](#reproduce-a-study) · [Gallery](docs/GALLERY.md) · [Evidence](docs/EVIDENCE.md) · [Contribute](CONTRIBUTING.md) · [Apache 2.0](LICENSE)

**[Download the baking milestone](https://github.com/aljoni/gastronomica/releases/tag/core-v0.7.0)** · [Apple Silicon Lab 0.4.0](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/Gastronomica-Lab-0.4.0-arm64.zip) · [Java CLI 0.7.0](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/Gastronomica-CLI-0.7.0.zip) · [Core 0.7.0 JAR](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/gastronomica-0.7.0.jar) · [SHA-256](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/SHA256SUMS)

**Lab 0.5.0 is a local release candidate.** Windows x86-64 and Linux x86-64 share a new [OpenGL client](labs/desktop/README.md). Apple Silicon retains the [Metal application](labs/macos/README.md). Windows passed an interactive GPU test. Linux passed an automated software-rendered window test. Linux ARM64 graphics remain blocked. The published downloads above still provide Lab 0.4.0 for macOS and cross-platform Core and CLI 0.7.0.

[Watch the cinematic demonstration](https://youtu.be/MLorS1j9eEc) · [Compare platform captures](docs/GALLERY.md#cross-platform-lab) · [Read the qualification results](docs/CROSS-PLATFORM.md)

![A proofed wheat slab after 35 simulated minutes, with live temperatures, volume and moisture](docs/media/baking-loaf.jpg)

> **Research software.** Gastronomica cannot establish food safety, microbial risk, nutritional adequacy or suitability for consumption. The [evidence guide](docs/EVIDENCE.md) explains which calculations can be reproduced and where published experiments disagree.

## What happens as dough sets?

In **Lab 0.4.0**, choose **Oven**, set the temperature and start the clock. Insert a proofed slab, change the oven conditions, inspect a section, then lift it out to cool. The oven prescribes the air, wall and tray temperatures immediately. The **Pan** alternative starts cold, has finite thermal capacity and can take butter before a specimen arrives.

| A section after 35 minutes | Temperature after 15 minutes |
|---|---|
| ![Native section through the crumb and crust](docs/media/baking-section-baked.jpg) | ![Thermal field and cell inspector](docs/media/baking-temperature.jpg) |

In the 210 °C example the height grows from 45 to 59 mm while the upper cell dries to about 1% water. The centre is still about 49% water. A one-dimensional solver evolves those fields. The shape of the scoring and the placement of individual pores are procedural. In a [comparison with published bread temperatures](engine/docs/toast-comparison.md) the centre heated **far too slowly**. The 90 mm slab missed all nine published temperature targets within 90 simulated minutes. The experiment used lidded tins and steam. This retrospective comparison does not validate baking times or the visual model.

[Run the experiment and explore the capability inventory](docs/BAKING.md) · [Compare sections](docs/GALLERY.md#baking-and-cooling) · [Study the model](engine/docs/oven.md)

## When a strip curls, does it cook differently?

A strip develops unequal strains as its layers heat, lose water and change stiffness. Core computes a shape under gravity, estimates which parts touch the pan and uses the gaps to change subsequent heat and moisture transfer. Turn the strip and it finds a new equilibrium at the same simulated instant.

![The first inversion at 120 seconds, with the calculated underside profile, lift and support readings](docs/media/first-turn.gif)

*Four seconds from the native renderer. The two visible rashers show one mechanical solution. The profile graph magnifies height. The 3D view uses the calculated lift directly.*

In the [eight-minute experiment](labs/macos/docs/Mechanics.md), a 36.018 g sample starts at 8 °C on a prescribed 170 °C pan. It turns every two minutes. Holding the initial inventory and actions constant isolates two effects.

| Change to the calculation | Mass after 480 s | What changed |
|---|---:|---|
| Calculate bending, impose full thermal contact | 24.415 g | Control for the contact experiment |
| Allow calculated gaps to affect transfer | 25.030 g | The sample retains 0.614 g more mass, using unrounded values |
| Also enable lipid drainage and wet contact | 23.072 g | The receiver collects 2.072 g of lipid |

These numbers describe simulations. The first turn reaches the model’s 45° rotation limit. The [anonymous laminate test](engine/docs/strip-mechanics.md) checks bending against a closed-form solution. A matching physical experiment would still be needed to validate the lift of real bacon.

## Run Lab

### Review Lab 0.5.0

Use a verified local package from the review folder. Each includes Java. Keep existing experiments and earlier installations separate.

| Platform | Start after checking SHA-256 |
|---|---|
| Windows 11 x86-64 | Extract the whole ZIP. Double-click **Lab.cmd** in a local desktop session. The portable application is unsigned. |
| Linux x86-64 | Extract the tarball with `tar -xzf`. Enter the extracted directory and run `./gastronomica-lab` under X11 or XWayland. Prefer a hardware OpenGL 3.3 driver. |
| Apple Silicon, macOS 14+ target | Extract the ZIP in Finder and open **Gastronomica Lab 0.5.0.app**. This build is ad hoc signed and unnotarised. |

Choose **Bacon**, press **Space**, select **12×** and choose **Tip**. Pause and press **T** to change the contact geometry at the same instant. Toggle **Support map** and step once with **.** to see the new thermal boundary take effect. **C** opens a section and **I** opens the scientific inspector. Select **Oven** to start a separate empty environment.

[Windows and Linux build, usage and removal](labs/desktop/README.md) · [Native build](labs/macos/docs/Build.md) · [Driver limits and evidence](docs/CROSS-PLATFORM.md)

### Published Lab 0.4.0 on macOS

1. Download the **Lab ZIP** and [SHA256SUMS](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/SHA256SUMS). In the download folder, run `shasum -a 256 Gastronomica-Lab-0.4.0-arm64.zip` and compare the full value with that file.
2. Extract the ZIP locally in Finder, move **Gastronomica Lab 0.4.0.app** to Applications and open it. It includes a Java runtime. No separate JDK or development tools are needed for the download.
3. The app has an **ad hoc signature**, no Developer ID and no Apple notarisation. macOS may block the first launch. Only if you trust the source and have verified the download, follow [Apple’s guidance](https://support.apple.com/en-us/102445) for **System Settings → Privacy & Security → Open Anyway** after the first attempt. Keep Gatekeeper enabled. If macOS reports damage or malware, stop.
4. Choose **Oven**, press Space and select **Insert dough**. Press **C** for a section and **I** for cell readings. Select **Remove to cool**. In **Pan**, preheat, add butter, then insert food from the side panel. The Egg, Bacon and Steak buttons in the top bar start fresh experiments.

Lab exposes selected operations. The Java [mixture API](engine/docs/api.md) also supports arbitrary composition, portioning, combining, stirring, grinding and kneading. The wheat preset uses the existing fermentation and gas-retention models. See the [capability inventory](docs/BAKING.md#capability-inventory).

### Build Lab from source

**Windows or Linux** · From `labs/desktop` in this checkout, use JDK 21, Python 3.12+ and curl. Run `python3 build.py --test`, then `python3 build.py --run`. Use `python` on Windows. The first build downloads pinned Java dependencies.

**Apple Silicon Mac** · macOS 14 or later as deployment target · Metal · Apple developer command line tools · arm64 JDK 21 with `jlink`. Tested on an M2 Max with macOS 27.2.

Clone the project, then use the pinned Core dependency for an offline Lab build. The repository includes source and scientific inputs. Build the application locally.

```sh
git clone https://github.com/aljoni/gastronomica.git
cd gastronomica/labs/macos
./build.sh
./run.sh
```

The resulting `build/Gastronomica Lab.app` includes its Java runtime. Use `./build.sh --source` to build against this checkout’s engine. See [build options and signing](labs/macos/docs/Build.md).

1. Choose **Bacon**. Use **Space** to play or pause. While paused, press **.** to advance one second.
2. Pause at 120 s, choose **Tip** and press **T**. Compare **Support map** before and after the turn. Press **I** for inspection, then step once to see the new heat flux.
3. Press **C** for a section or **R** to transfer to the board. Switch fields without changing the physical state.
4. For the exact reference history use **Experiment → Replay & verify…** with [bacon-coupled.json](labs/macos/examples/bacon-coupled.json). Replay verifies the terminal checkpoint. Use a fresh sample to explore the transition interactively.

| Surface support after turning | Temperature through a steak |
|---|---|
| ![Blue gaps and orange supported regions along two strip projections](docs/media/support.jpg) | ![Temperature section and selected cell readings in Lab](docs/media/steak-temperature.jpg) |

[Explore egg, steak, moisture, material layers, liquids and interactive reports](docs/GALLERY.md)

## Use Core from Java

Place the downloaded JAR on the Java 21 classpath. To use the CLI instead, unpack the CLI ZIP, set `JAVA_HOME` to a JDK 21 installation and use `bin/gastronomica` (Windows `bin\gastronomica.bat`) inside the extracted directory. Download and extract the [experiments](https://github.com/aljoni/gastronomica/releases/download/core-v0.7.0/Baking-experiments.zip) next to that directory. From their common parent run

```sh
gastronomica-0.7.0/bin/gastronomica --oven Experiments/loaf.oven
```

The command prints five JSON Lines observations. The [CLI guide](engine/docs/oven-cli.md) describes the intervals in this short example. For the longer native run load `Experiments/bake-cool.json` using **Experiment → Replay & verify**.

[Core 0.7.0](engine/README.md) is a standalone library with no runtime dependencies. Java applications can use its JAR without Swift, Metal, an application process or a network connection. From the repository root, use a JDK 21 and the checked-in Gradle wrapper. The first build may download Gradle and test dependencies.

```sh
cd engine
./gradlew build :cli:installDist
java -cp core/build/libs/gastronomica-0.7.0.jar examples/FirstSlab.java
```

This [complete example](engine/examples/FirstSlab.java) heats one face of a 6 mm, 0.005 m² slab for 60 simulated seconds. The plate is at 170 °C with a contact coefficient of 310 W/(m² K). The opposite side exchanges heat and moisture with air.

```java
import java.util.Locale;
import org.gastronomica.*;

public class FirstSlab {
    public static void main(String[] args) {
        var beef = Ingredients.builtIn().get("beef");
        var load = new Mixture().add(beef, 0.032, 8);
        var food = PorousFood.uniform(load, Geometry.slab(0.006, 0.005, 40),
                Transport.defaults(), MoistureMaterial.muscle());
        var pan = Boundary.contact(170, 310);
        var air = Boundary.air(25, 10, 0.9, 0.008, 1200);

        food.advance(60, pan, air);
        var state = food.observe();
        System.out.printf(Locale.ROOT, "%.2f g, mean %.2f °C%n",
                1000 * state.massKg(), state.meanC());
    }
}
```

The reference output is `31.40 g, mean 56.38 °C`. Swap `pan` and `air` on the next advance to turn the material while keeping its history. Use `state.cells()` for local values. [API guide](engine/docs/api.md) · [External materials](engine/docs/materials.md) · [Checkpoints](engine/docs/state.md)

## Reproduce a study

For the oven, run `cd engine`, then `./gradlew :cli:installDist` and `cli/build/install/gastronomica/bin/gastronomica --oven examples/loaf.oven`. Each inspection emits a JSON line. Change the proof time or height in a copy and compare the [temperature and moisture profiles](engine/docs/baking-study.md).

Run a short synthetic laminate experiment without the graphical application. From the repository root, in a POSIX shell with Java 21 available, run

```sh
cd engine
./gradlew :cli:installDist
mkdir -p build
cli/build/install/gastronomica/bin/gastronomica --strip examples/laminate.strip > build/laminate.jsonl
```

The four [JSON Lines observations](engine/docs/strip-cli.md) include the same mass immediately before and after turning at 30 s. The supported fraction moves from about 0.805 to 0.749. Compare individual station reactions, curvature and heat flux. A zero-time turn changes equilibrium instantly. The flux still describes the last completed time step.

For the public numerical checks, start at the repository root with Python 3.9+, Bash, `shasum` and Java 21.

```sh
(cd engine && ./gradlew -q :core:moistureVerification)
(cd labs/macos && ./research/mechanics/reproduce.sh)
```

The first runs moisture transport diagnostics. The second verifies the 0.5.0 baseline hashes, runs Java experiments against pinned Core 0.6.0 and compares the results with archived forecasts and subsequent diagnostics. Neither needs a GPU. The public tree excludes third-party measurements without clear redistribution terms. Reproducing those empirical scores requires independently obtained observations. See [protocols, source register and expected results](docs/EVIDENCE.md) and [performance methodology](labs/macos/research/mechanics/performance/README.md).

## How the pieces fit

| Layer | Responsibility |
|---|---|
| [Material definitions](engine/docs/ingredients.md) | Constituent mass fractions, physical traits, structure, layer placement and parameter choices. A name identifies a definition. |
| [Core](engine/core/src/main/java/org/gastronomica) | Explicit time, local reactions, conservative transport, mechanical equilibrium, inventories and immutable observations. Changing a label alone must preserve the result. |
| [CLI](engine/cli) | An independent Java client for scripted boundaries, checkpoints and exported observations. |
| [Lab on macOS](labs/macos) | Swift sends actions to a local Java worker. Metal and procedural sound consume its observations. |
| [Lab on Windows and Linux](labs/desktop) | A serial Java thread runs the same worker. Swing, OpenGL and Java Sound use the resulting snapshots. Camera motion and drawing leave simulation time unchanged. |
| [Experiments](docs/EVIDENCE.md) | Protocols, controls, measured observations, numerical predictions and residuals remain distinguishable. |

## Capabilities and limits

| Area | Available today | Scientific status |
|---|---|---|
| Mixtures | Combine, portion, mix, knead, rest, heat and cool | Constituent accounting with approximate rheology and sensory proxies |
| Reactions | Protein transformation, starch, fermentation, gas retention, browning and dry exposure | Material-dependent approximations. Yolk gelation occurs too early and the dry index cannot predict char or volatile loss |
| Transport | Bulk mode, slabs, cylinders and spheres, coupled moisture transport, independent faces | Analytical and conservation checks. Food-specific temperature and yield discrepancies persist |
| Environments | Empty and loaded finite plates, prescribed oven, rack cooling and re-entry | Independent clocks. No oven warm-up, airflow or side-wall solve |
| Baking | Prepared dough, gas and water volume feedback, progressive setting and crust | One-dimensional, fixed footprint. No steam inflation, lid constraint or measured elasticity |
| Mechanics | Moving cells, directional strain, constrained bending and gap-dependent contact | Experimental one-axis model. Width and volume errors remain large. Curl magnitude lacks matched physical validation |
| Liquids | Drip and lipid collection, evaporation, added butter and optional finite cookware | Separate inventories. One comparison substantially underestimates lipid release |
| Presentation | Native inspection, sections, replay, procedural surfaces and audio | Optical detail, droplets and foam are illustrative. Views interpolate reduced-dimensional fields |
| Future work | Multi-piece contact, fragmented materials, irreversible bending, reduced pressure and wider GPU qualification | Proposed. See [fragmentation](engine/docs/fragments.md) and [pressure roadmap](engine/docs/pressure-roadmap.md) |

**What the evidence supports.** A repeatable answer demonstrates software reproducibility. Conservation and analytical limits test the equations as implemented. Agreement with a published endpoint is a narrower empirical comparison. For example, the [frying comparisons](labs/macos/docs/Mechanics.md) show lower mass-yield error under six conditions, while [independent dimensional comparisons](engine/docs/strip-comparison.md) still show large transverse errors. Neither establishes general predictive accuracy.

## Attribution and licence

Gastronomica is conceived and directed by **Alex Nicholson** with substantial [AI assistance](docs/AI-DEVELOPMENT.md). Original source code is available under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE) and [third-party acknowledgements](THIRD_PARTY.md) for dependencies and research material. Please [report security concerns privately](SECURITY.md).

## Project guide

[Local verification](docs/VERIFICATION.md) · [Development and architecture](docs/DEVELOPMENT.md) · [Changelog](CHANGELOG.md) · [Security](SECURITY.md) · [Third-party notices](THIRD_PARTY.md) · [Release procedure](docs/RELEASE.md)

For research use, cite [Gastronomica](CITATION.cff), the exact commit, component versions and the original experimental sources. Report the grid, coupling step, material definitions, boundaries, action history and whether the comparison was used during development.
