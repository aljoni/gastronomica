# Gastronomica

**An open-source computational food science library and research platform.** Describe the materials, equipment and interventions. Follow heat, moisture and motion through the calculation. Rewind to change one decision and compare the resulting histories.

> [!NOTE]
> **AI-assisted development.** Alex Nicholson conceived and directs Gastronomica. OpenAI Codex and ChatGPT have provided substantial assistance across research, implementation, numerical testing, documentation and cinematic production. [Read the full AI disclosure](docs/AI-DEVELOPMENT.md).

[Download Studio](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.3.0-alpha) · [Scientific research index](docs/RESEARCH.md) · [Scientific errata](docs/ERRATA.md) · [Offline experiments](docs/REPRODUCE.md) · [Java library](engine/README.md) · [Contribute](CONTRIBUTING.md)

## What happens when you turn off the heat?

[![Calculated surface after six simulated minutes. The grid shows the depth of liquid outside a deforming synthetic specimen on a finite pan.](https://raw.githubusercontent.com/aljoni/gastronomica/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/plates/Surface.png)](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix)

The heater stops halfway through a six-minute experiment. The pan keeps transferring stored heat. In this run, about **70% of the liquid outside the specimen at six minutes** left it after switch-off. The body also became 41% shorter while losing just 4% of its mass. What else changed?

[Watch *Into the Frying Pan*](https://www.youtube.com/watch?v=C9bndMo9qMU) · [Read the Lipids XIX experiment](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix) · [Examine the volume question in XX](https://github.com/aljoni/gastronomica/tree/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx)

This is a computational experiment with a synthetic specimen. The result does not establish how commercial butter will behave. **Gastronomica cannot determine food safety.** [Scientific limits](#capabilities-and-limits) · [How to read the evidence](docs/REPRODUCE.md#evidence)

## Gastronomica Studio · Digital Culinary Workstation

**[Studio 0.3.0-alpha](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.3.0-alpha)** is the interactive desktop application. Each package includes Java 21, examples and an offline guide. Check the [installation instructions](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/INSTALL.md) and [SHA-256 checksums](https://github.com/aljoni/gastronomica/releases/download/studio-v0.3.0-alpha/SHA256SUMS) before opening it.

| Download | First launch |
| --- | --- |
| [macOS · Apple Silicon, ZIP](https://github.com/aljoni/gastronomica/releases/download/studio-v0.3.0-alpha/Gastronomica-Studio-0.3.0-alpha-macos-arm64.zip) | Open the app in **Application**. Requires Metal. Ad hoc signed, unnotarised. |
| [Windows · x86-64, ZIP](https://github.com/aljoni/gastronomica/releases/download/studio-v0.3.0-alpha/Gastronomica-Studio-0.3.0-alpha-windows-x86_64.zip) | Use **Extract All** and open `Studio.cmd`. The launcher is unsigned. |
| [Linux · x86-64, tar.gz](https://github.com/aljoni/gastronomica/releases/download/studio-v0.3.0-alpha/Gastronomica-Studio-0.3.0-alpha-linux-x86_64.tar.gz) | Extract with tar, then run `./bin/Gastronomica-Studio`. |
| [Linux · ARM64, tar.gz](https://github.com/aljoni/gastronomica/releases/download/studio-v0.3.0-alpha/Gastronomica-Studio-0.3.0-alpha-linux-arm64.tar.gz) | Use a 64-bit ARM desktop and the same launcher. |

Windows and Linux use software graphics. Linux needs glibc, desktop fonts and X11 or XWayland. Leave system protections enabled. See [platform tests and limitations](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/QA.md) and the [Studio source](https://github.com/aljoni/gastronomica/tree/studio-v0.3.0-alpha/studio).

**Reading Studio 0.3.0-alpha.** In the frying pan, **Liquid** shows each cell’s liquid mass fraction. **Inventory** gives the whole specimen. See the [field and scale corrections](docs/ERRATA.md#gs-2026-004) and [updated guides](docs/EDITORIAL.md#studio-guides-and-interface).

**Try the film experiment.** Open **Frying pan**. When **Direct** is ready, use **Go to → 180**, choose **Temperature** and press **Play**. At 360 s, compare **Inventory** with the change in height. Rewind to try another intervention. [First six minutes](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/release/pan/Start.md) · [What the pan models](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/SCOPE.md)

## Explore the research

The [research index](docs/RESEARCH.md) follows the project from mixed batches and proofing through The British Kitchen, drying, contact mechanics and Lipids I–XXI. Each investigation links to its own evidence, including failed tests and limits.

| Question | Try it |
| --- | --- |
| [XX · What makes a fat melt?](https://github.com/aljoni/gastronomica/tree/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx) | Compare liquid inside a heated column with the amount that actually leaves. |
| [XXI · What holds a fat together?](https://github.com/aljoni/gastronomica/tree/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi) | Change when a piston moves. Two specimens can reach the same height yet react differently when the outlet opens. |

**[Download both interactive inspectors · R2](https://raw.githubusercontent.com/aljoni/gastronomica/main/docs/Gastronomica-inspectors-r2.zip)** · [Recompute the studies](docs/REPRODUCE.md) · [Publication procedure](docs/PUBLICATION.md)

The [30 December 2026 corrections](docs/ERRATA.md) clarify the labels and preserve the original observations. Extract the ZIP and open either HTML file in a browser. Each reads recorded observations offline. The research branches contain the solvers and editable inputs. These later experiments are separate from the film and Studio 0.3.0-alpha.

## Build, cite or contribute

The default branch documents Core and CLI 0.10.0, Lab 0.8.0 and the wider project. Use the [Java example](#use-core-from-java), [API guide](engine/docs/api.md) and [verification guide](docs/VERIFICATION.md) to get started. For version-specific work, use the release tag or the pinned research commit. [All releases](https://github.com/aljoni/gastronomica/releases) · [Contributing](CONTRIBUTING.md) · [Citation file](CITATION.cff) · [How to cite a result](docs/REPRODUCE.md#citation)

Alex Nicholson conceived and directs Gastronomica. OpenAI Codex and ChatGPT contributed substantially to research, code, tests, documentation and production. [AI assistance and review](docs/AI-DEVELOPMENT.md) · [Apache 2.0](LICENSE) · [Notice](NOTICE) · [Third-party material](THIRD_PARTY.md) · [Report a security concern](SECURITY.md)

## Earlier experiments and practical guides

<details>
<summary>Studio · Compare cream timing in Arrangement</summary>

[Watch *Composing a Kitchen*](https://www.youtube.com/watch?v=lUSYr7SVsH4) · [Download the editable Gastronomica Studio experiments](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Composing-a-Kitchen-Projects.zip) · [Project guide](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/release/dcw/Projects/README.md)

Open **Explore → Eggs &amp; cream** for the earlier experiment. These illustrations show the original DCW presentation.

**What changes if you add the cream eleven seconds later?** Open **Arrangement → Demo**, then choose **A / B** and **Measurements**. Compare the pans at 51, 62 and 100 simulated seconds. Drag the gold cream event to try another time. Core recalculates the edited experiment while the reference keeps its original timing.

![Studio comparing two simulated pans at 51 seconds. Only the reference has received the 20 g of cream. The timeline shows the interventions and the predicted temperature and mass traces.](docs/dcw/cream-timing.png)

Record your own experiment in **Kitchen** using Full recording. Replay it without the pauses you took to think, edit the inputs in **Arrangement**, or [direct the camera](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/Camera-and-render.md) with keyframes. Hold the experiment still while the camera moves. Export a PNG sequence offline, or use a separate local FFmpeg with libx264 for silent MP4.

<details>
<summary>Inspect the pan and the tin in Studio</summary>

![An editable ingredient event and a temperature probe in the simulated pan. Each cell represents a depth-averaged layer.](docs/dcw/pan-temperature.png)

![The tin cutaway shows a calculated vertical profile repeated across the width.](docs/dcw/tin-section.png)

[Explore the scientific views and timeline controls](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/DCW.md)

</details>

The pan resolves a horizontal layer with depth-averaged values. The tin resolves depth and assumes lateral uniformity. The cream comparison changes the timing of a whole emulsion. It cannot isolate a fat effect. These are experimental predictions. Reproducing them does not establish physical accuracy or food safety.

</details>

<details>
<summary>Lab, filmed experiments and installation</summary>

## The Art of Lasagne

**Core and CLI 0.10.0 · Lab 0.8.0** · [Download the release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.8.0) · [Run the study](lasagne/README.md) · [Inspect the data offline](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-Lasagne-evidence.zip) · [Installation and limits](docs/LASAGNE.md)

**Where does the water go after the oven switches off?** In a simulated 15-minute rest, the dish lost 11.8 g while its five pasta sheets gained 33.1 g of water between them. Follow one sheet and the picture changes again. The lowest sheet lost water during baking and regained only part of it during rest.

![Recorded water by mass over 45 simulated minutes, with a probe on the top cell and a trace for each oven](docs/media/lasagne-moisture.png)

Start with individual ingredients. Heat and mix the sauces, form and portion a sheet, then follow the prepared materials into 21 layers. In **Experiment → The Art of Lasagne (research)…** select **New run…** to compare two oven conditions. Use **Open…** on the extracted evidence folder’s `reference` directory to inspect the same experiment without recalculating it.

With Java 21 and the [CLI ZIP](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-CLI-0.10.0.zip), open the extracted folder containing `bin` and `lib`. Use fresh output names. On Windows substitute `.\\bin\\gastronomica.bat` for `sh bin/gastronomica`.

```sh
sh bin/gastronomica --layers run study
sh bin/gastronomica --layers replay study second
```

The [Core example](lasagne/CoreOnly.java) uses the library independently of the recipe, Lab and film. The [model](lasagne/Layers.md) resolves a vertical column. Local results depend strongly on water transport and spatial resolution. Rolling gaps are prescribed and the cutaway is diagnostic. These are research calculations without matched validation of the dish. Never use them to assess food safety or suitability for consumption.

[Research and ingredient choices](lasagne/Research.md) · [Library boundaries](lasagne/Architecture.md) · [Dough model comparison](lasagne/Viscoelasticity.md) · [Explore the fields](labs/lasagne/README.md) · [Expected digests](lasagne/reference.sha256)

## Breath of the Wok

**Core and CLI 0.9.0 · Lab 0.7.0** · [Earlier release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.7.0) · [Reproduce the experiment](docs/WOK.md) · [Explore the observations](wok/expected/README.md)

How can a load finish warmer after spending **39 seconds less** in direct contact with hot steel? Follow 91 pieces through a heated bowl. In the moving trial less heat passed through contact, but evaporative losses fell too. At three minutes the mass-weighted mean was 51.18 °C, compared with 48.78 °C without stirring. The size of that difference depends on the numerical time step.

![Recorded contact and temperature histories for the same load under four prescribed treatments](wok/expected/motion.svg)

In **Experiment → Live wok (research)…** you can change heating, add oil, insert the assembly and move it. [Eight scientific views](labs/wok/README.md) follow steel, liquid and individual parcels. The CLI runs the exact film protocols. [Offline Metal rendering](wok/film/Production.md) is a separate macOS workflow. Minor reflection flicker remains visible and its precise cause is unknown. These trials cannot predict wok hei, doneness or food safety.

A cold region can draw heat from its neighbour. A blade can lift a parcel off a hot surface, break its links and bring the opposite face into contact. Follow the same material through those changes, then replay the experiment with a different initial condition or action schedule.

[Run Lab](#run-lab) · [Use Java](#use-core-from-java) · [Reproduce a study](#reproduce-a-study) · [Gallery](docs/GALLERY.md) · [Evidence](docs/EVIDENCE.md) · [Contribute](CONTRIBUTING.md) · [Apache 2.0](LICENSE)

**[Watch The Science of Cooking](https://youtu.be/MLorS1j9eEc)** · **[Download Gastronomica Lab 0.8.0](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.8.0)** · [Compare captures](docs/GALLERY.md#the-live-wok-in-lab-070)

| Lab 0.8.0 · Java included | What was tested |
|---|---|
| [Windows x86-64 · ZIP](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-Lab-0.8.0-windows-x86_64.zip) | Windows 11, GeForce GTX 670. 31 OpenGL views, window controls, replay and procedural audio synthesis checked. |
| [Apple Silicon macOS · ZIP](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-Lab-0.8.0-macos-arm64.zip) | Native Metal application. Live window and rendering checks on M2 Max. |
| [Linux x86-64 · experimental preview](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-Lab-0.8.0-linux-x86_64.tar.gz) | Debian 13, Mesa llvmpipe software rendering under Xvfb. Physical GPU performance, interactive desktop use and speaker output remain unverified. |

**Linux ARM64 graphics are unavailable.** The portable Core and CLI use Java 21. ARM64 verification for this release uses a Linux CI runner. The earlier graphics driver failure remains unresolved. See [driver findings and qualification limits](docs/CROSS-PLATFORM.md).

[SHA-256](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/SHA256SUMS) · [Source](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-0.10.0-source.zip) · [Lasagne recordings and numerical evidence](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-Lasagne-evidence.zip) · [Core 0.10.0 JAR](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/gastronomica-0.10.0.jar) · [Java CLI 0.10.0](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-CLI-0.10.0.zip)

![A proofed wheat slab after 35 simulated minutes, with live temperatures, volume and moisture](docs/media/baking-loaf.jpg)

> **Research software.** Gastronomica cannot establish food safety, microbial risk, nutritional adequacy or suitability for consumption. The [evidence guide](docs/EVIDENCE.md) explains which calculations can be reproduced and where published experiments disagree.

## Reproduce a film

The [layered materials guide](lasagne/README.md) reproduces the sixth film. The [wok guide](docs/WOK.md) reproduces the fifth film. The four earlier studies remain available. In Lab, choose **Experiment → Film studies (offline)** to inspect the recorded results in your browser. To repeat the calculations, use Java 21 and the [CLI ZIP](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-CLI-0.10.0.zip). From its extracted directory run

```sh
sh bin/gastronomica --study mince first
sh bin/gastronomica --study mince repeat --replay first
```

On Windows use `.\bin\gastronomica.bat` in place of `sh bin/gastronomica`. Each output directory must be new. Add `--summary` immediately after the output path on both runs to omit binary fields.

| Film | Experiment | Reproduce |
|---|---|---|
| [The Science of Cooking](https://youtu.be/MLorS1j9eEc) | Five histories from an egg to a proofed slab, including dry and butter comparisons | [From source](cinema/README.md) with Python 3 and JDK 21 · `python3 cinema/reproduce.py first-film` |
| [The Art of Lasagne](lasagne/README.md) | Track material through preparation, assembly, baking and rest | [`--layers run study` and `--layers replay study second`](engine/docs/studies.md#the-art-of-lasagne) |
| [Breath of the Wok](docs/WOK.md) | Compare identical loads on heated steel with and without blade and vessel motion | [`--wok centre`, `--wok still` and `--wok toss`](engine/docs/studies.md#breath-of-the-wok) |
| Fire and Ice | Follow latent heat, ice and lateral transfer through an asymmetric thaw | [`--study fire`](fire/README.md) |
| Breaking Apart | Trace one parcel through 318 seconds under three stirring schedules | [`--study mince`](stir/Findings.md#mince--318-s) |
| The Art of Scrambling | Compare aggregation at 120 and 240 seconds. The ordering reverses. | [`--study egg`](stir/Findings.md#whole-egg--two-observation-times) |

The four earlier studies are recorded comparisons in Lab. Their solvers run independently of the cinematic renderer. The model releases only about 0.31 g of fat from 150 g of mince, far below a published drained comparison with a different protocol. The mean temperature contrast changes sign on depth refinement. Contact, fragmentation and egg aggregation remain experimental.

[Step-by-step guide](engine/docs/studies.md) · [Expected hashes](docs/expected) · [Platform tests and model limits](docs/DYNAMIC.md) · [Camera, sound and editorial sources](cinema/README.md) · [Roadmap](docs/ROADMAP.md)

## What happens as dough sets?

In **Lab 0.8.0**, choose **Oven**, set the temperature and start the clock. Insert a proofed slab, change the oven conditions, inspect a section, then lift it out to cool. The oven prescribes the air, wall and tray temperatures immediately. The **Pan** alternative starts cold, has finite thermal capacity and can take butter before a specimen arrives.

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

Download one package and [SHA256SUMS](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/SHA256SUMS). Compare the full SHA-256 digest before opening the archive. Each application includes Java and 17 examples. Extract into a fresh directory and preserve earlier installations and saved experiments.

| Platform | Verify the download and launch |
|---|---|
| Windows 11 x86-64 | In PowerShell run `Get-FileHash .\Gastronomica-Lab-0.8.0-windows-x86_64.zip -Algorithm SHA256`. Extract the entire ZIP to a writable folder. Double-click **Lab.cmd**. This portable application is unsigned. |
| Apple Silicon, macOS 14+ target | Run `shasum -a 256 Gastronomica-Lab-0.8.0-macos-arm64.zip`. Extract in Finder and open **Gastronomica Lab 0.8.0.app**. The signature is ad hoc, without Developer ID or notarisation. macOS may block launch. Consult [Apple’s guidance](https://support.apple.com/en-us/102445) and keep system protections enabled. |
| Linux x86-64 · **experimental preview** | Run `sha256sum Gastronomica-Lab-0.8.0-linux-x86_64.tar.gz` then `tar -xzf Gastronomica-Lab-0.8.0-linux-x86_64.tar.gz`. From the extracted directory run `./gastronomica-lab` under X11 or XWayland. Software rendering was too slow for smooth play. |

The Windows and Linux clients need OpenGL 3.3. See [versioned qualification and installation limits](docs/LASAGNE.md) for signing, drivers, graphics tests and removal.

Choose **Bacon**, press **Space**, select **12×** and choose **Tip**. Pause and press **T** to change the contact geometry at the same instant. Toggle **Support map** and step once with **.** to see the new thermal boundary take effect. **C** opens a section and **I** opens the scientific inspector. Select **Oven** to start a separate empty environment.

[Windows and Linux build, usage and removal](labs/desktop/README.md) · [Native build](labs/macos/docs/Build.md) · [Driver limits and evidence](docs/CROSS-PLATFORM.md)

To bake, choose **Oven**, press **Space** and select **Insert dough**. Inspect a section and select **Remove to cool**. In **Pan**, preheat and add butter before inserting food from the side panel. Header presets start fresh experiments.

Lab exposes selected operations. The Java [mixture API](engine/docs/api.md) also supports arbitrary composition, portioning, combining, stirring, grinding and kneading. The wheat preset uses the existing fermentation and gas-retention models. See the [capability inventory](docs/BAKING.md#capability-inventory).

### Build Lab from source

**Windows or Linux** · From `labs/desktop` in this checkout, use JDK 21, Python 3.12+ and curl. Run `python3 build.py --test`, then `python3 build.py --run`. Use `python` on Windows. The first build downloads pinned Java dependencies.

**Apple Silicon Mac** · macOS 14 or later as deployment target · Metal · Apple developer command line tools · arm64 JDK 21 with `jlink`. Tested on an M2 Max with macOS 27.2.

Build with Python 3 and JDK 21. The wrapper builds Core from source. The first run may download Gradle. The repository includes source and scientific inputs. Build the application locally.

```sh
git clone --branch lab-v0.8.0 https://github.com/aljoni/gastronomica.git
cd gastronomica/labs/macos
./build.sh
./run.sh
```

The resulting `build/Gastronomica Lab.app` includes its Java runtime. The default build uses this checkout’s engine. See [build options and signing](labs/macos/docs/Build.md).

1. Choose **Bacon**. Use **Space** to play or pause. While paused, press **.** to advance one second.
2. Pause at 120 s, choose **Tip** and press **T**. Compare **Support map** before and after the turn. Press **I** for inspection, then step once to see the new heat flux.
3. Press **C** for a section or **R** to transfer to the board. Switch fields without changing the physical state.
4. For the exact reference history use **Experiment → Replay & verify…** with [bacon-coupled.json](labs/macos/examples/bacon-coupled.json). Replay verifies the terminal checkpoint. Use a fresh sample to explore the transition interactively.

| Surface support after turning | Temperature through a steak |
|---|---|
| ![Blue gaps and orange supported regions along two strip projections](docs/media/support.jpg) | ![Temperature section and selected cell readings in Lab](docs/media/steak-temperature.jpg) |

[Explore egg, steak, moisture, material layers, liquids and interactive reports](docs/GALLERY.md)

</details>

## Use Core from Java

Place the downloaded JAR on the Java 21 classpath. To use the CLI instead, unpack the CLI ZIP, set `JAVA_HOME` to a JDK 21 installation and use `bin/gastronomica` (Windows `bin\gastronomica.bat`) inside the extracted directory. The examples are included. From that directory run

```sh
sh bin/gastronomica --oven examples/loaf.oven
```

The command prints five JSON Lines observations. The [CLI guide](engine/docs/oven-cli.md) describes the intervals in this short example. For the longer native run load Lab’s `examples/bake-cool.json` using **Experiment → Replay & verify**.

[Core 0.10.0](engine/README.md) is a standalone library with no runtime dependencies. Java applications can use its JAR without Swift, Metal, an application process or a network connection. From the repository root, use a JDK 21 and the checked-in Gradle wrapper. The first build may download Gradle and test dependencies.

```sh
cd engine
./gradlew build :cli:installDist
java -cp core/build/libs/gastronomica-0.10.0.jar examples/FirstSlab.java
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
| Preparation and layers | Transfer prepared states, portion a sheet, resolve interfaces above a finite base and replay both ovens | Imposed rolling geometry, uncertain transport, no lateral resolution or mechanical cutting |
| Reactions | Protein transformation, starch, fermentation, gas retention, browning and dry exposure | Material-dependent approximations. Yolk gelation occurs too early and the dry index cannot predict char or volatile loss |
| Transport | Bulk mode, slabs, cylinders and spheres, coupled moisture transport, independent faces | Analytical and conservation checks. Food-specific temperature and yield discrepancies persist |
| Environments | Empty and loaded finite plates, prescribed oven, rack cooling and re-entry | Independent clocks. No oven warm-up, airflow or side-wall solve |
| Baking | Prepared dough, gas and water volume feedback, progressive setting and crust | One-dimensional, fixed footprint. No steam inflation, lid constraint or measured elasticity |
| Mechanics | Moving cells, directional strain, constrained bending and gap-dependent contact | Experimental one-axis model. Width and volume errors remain large. Curl magnitude lacks matched physical validation |
| Liquids | Drip and lipid collection, evaporation, added butter and optional finite cookware | Separate inventories. One comparison substantially underestimates lipid release |
| Presentation | Native inspection, sections, replay, procedural surfaces and audio | Optical detail, droplets and foam are illustrative. Views interpolate reduced-dimensional fields |
| Frozen panels | Unequal initial temperatures, lateral conduction, latent heat and fusion | Experimental panel geometry and phase relation. No cryogenic freezing process |
| Moving beds | Conserved depth columns, lifting, face changes and link graphs | Approximate liquid redistribution, contact and group sizes. No resolved curd mechanics |
| Curved surfaces | Conductive steel cells, mobile coating, gravity, blade and vessel motion | Experimental support, collision and wetting models. Exchange through a stack is unresolved |
| Future work | [Measurement and authoring tools](docs/ROADMAP.md), irreversible bending, reduced pressure and wider GPU qualification | Proposed. See [fragmentation](engine/docs/fragments.md) and [pressure roadmap](engine/docs/pressure-roadmap.md) |

**What the evidence supports.** A repeatable answer demonstrates software reproducibility. Conservation and analytical limits test the equations as implemented. Agreement with a published endpoint is a narrower empirical comparison. For example, the [frying comparisons](labs/macos/docs/Mechanics.md) show lower mass-yield error under six conditions, while [independent dimensional comparisons](engine/docs/strip-comparison.md) still show large transverse errors. Neither establishes general predictive accuracy.

## Attribution and licence

Gastronomica is conceived and directed by **Alex Nicholson** with substantial [AI assistance](docs/AI-DEVELOPMENT.md). Original source code is available under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE) and [third-party acknowledgements](THIRD_PARTY.md) for dependencies and research material. Please [report security concerns privately](SECURITY.md).

## Project guide

[Local verification](docs/VERIFICATION.md) · [Development and architecture](docs/DEVELOPMENT.md) · [Changelog](CHANGELOG.md) · [Security](SECURITY.md) · [Third-party notices](THIRD_PARTY.md) · [Release procedure](docs/RELEASE.md)

For research use, cite [Gastronomica](CITATION.cff), the exact commit, component versions and the original experimental sources. Report the grid, coupling step, material definitions, boundaries, action history and whether the comparison was used during development.
