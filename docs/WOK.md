# Breath of the Wok

**Core and CLI 0.9.0 · Lab 0.7.0** · [Release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.7.0) · [Numerical evidence](https://github.com/aljoni/gastronomica/releases/download/lab-v0.7.0/Gastronomica-Wok-evidence.zip) · [SHA-256](https://github.com/aljoni/gastronomica/releases/download/lab-v0.7.0/SHA256SUMS)

When the vessel moves, some pieces lift off, turn or land on other pieces. Heat input through steel and evaporative loss can both decrease. The [recorded comparison](../wok/expected/README.md) follows those terms separately. The [model](../wok/Model.md) and [motion notes](../wok/Motion.md) specify the material assignments, discretisation, contact heuristics and exclusions.

## Run the exact film inputs

Download the [CLI ZIP](https://github.com/aljoni/gastronomica/releases/download/lab-v0.7.0/Gastronomica-CLI-0.9.0.zip). Verify the full digest, extract it, put Java 21 on PATH or set JAVA_HOME, and change to the extracted `gastronomica-0.9.0` directory. Allow 1 GiB free. Each output folder must be new. There is no GPU, Python or soundtrack dependency.

**macOS and Linux**

```sh
sh bin/gastronomica --wok centre runs/centre
sh bin/gastronomica --wok still runs/still
sh bin/gastronomica --wok toss runs/toss
sh bin/gastronomica --wok toss runs/replay runs/toss
```

**Windows PowerShell**

```powershell
.\bin\gastronomica.bat --wok centre runs\centre
.\bin\gastronomica.bat --wok still runs\still
.\bin\gastronomica.bat --wok toss runs\toss
.\bin\gastronomica.bat --wok toss runs\replay runs\toss
```

`centre` is the 60-second empty central-heating control. Compare with the first minute of `still` for the ring. The two loaded runs start with steel at 22 °C, reduce absorbed power from 1,650 to 950 W and add 12 g of oil at 86 s, then introduce the same 91 pieces at 90 s. `still` has no prescribed motion. `toss` combines blade sweeps and vessel motion. These runs end at 270 s. `only` moves just the vessel and `stir` uses just the blade. Use `--wok list` to see the other controls.

Read the final row of `runs/toss/toss.csv` and follow parcel IDs in `toss-parcels.csv`. The last command reads the recorded action schedule and checks all four generated files byte for byte. Compare each output manifest to the corresponding entries of `docs/expected/wok.sha256` in the CLI. This independent reference also catches a reproducible change to the solver. The [binary field layout](../wok/film/Scene.md) specifies what each 60 Hz snapshot means.

| After 180 s with food | Undisturbed | Blade and vessel |
|---|---:|---:|
| Mass-weighted temperature | 48.78 °C | 51.18 °C |
| Mean time in steel contact | 115.79 s | 76.70 s |
| Net food mass loss | 8.70 g | 4.89 g |
| Contact heat | 50.88 kJ | 43.56 kJ |

Use [the source procedure](../wok/README.md) for the full 12 runs, action replays, independent ledger and refinement. To verify the three film protocols from source, use JDK 21 and Python 3.9+ from the repository root. The first build needs Gradle and test dependencies. On Windows replace the first line with `.\engine\gradlew.bat -p engine build :cli:installDist` and use `py -3`.

```sh
(cd engine && ./gradlew build :cli:installDist)
python3 engine/tools/wok/verify.py film-check
python3 labs/wok/run.py --test
```

## Explore in Lab

[Verify the download and launch Lab](../README.md#run-lab). Choose **Experiment → Live wok (research)…**. Start with **Add oil**, **Insert sample** and **Contact**. Click a piece, request **Toss** and press **Space**. Pause, inspect **Elevation** and select **Verify replay**. The [workbench](../labs/wok/README.md) starts warm, keeps its journal in memory and is independent of the main session. Its Java2D projections have no cooking sound. Use the CLI above for the precise schedule. The four previous film reports remain in **Film studies (offline)**.

![The packaged Windows workbench showing local contact and a selected parcel](media/wok-contact.png)

| Elevation on macOS | Oil film on Linux |
|---|---|
| ![Live workbench elevation field](media/wok-elevation.png) | ![Live workbench oil thickness field](media/wok-oil.png) |

## What was checked

| Target | Local evidence | Limits |
|---|---|---|
| Apple Silicon macOS | Apple M2 Max, macOS 27.2. Extracted application, signature, native launch and exit, live workbench, Metal galleries, WebKit reports, worker replays and offline audio. | macOS 14 deployment target. Ad hoc signature, no Developer ID or notarisation. No speaker claim. |
| Windows x86-64 | Windows 11 VM with a passed-through GTX 670. OpenGL 4.6, NVIDIA 475.14. Extracted client, 31 rendered views, window checks and non-headless workbench replay. | Unsigned portable ZIP. Requires OpenGL 3.3. This is one graphics configuration. |
| Linux x86-64 | Debian 13, Xvfb, Mesa llvmpipe 25.0.7. Extracted application, 31 rendered views, window and workbench, local desktop entry installation and removal. | **Experimental preview.** X11 or XWayland and OpenGL 3.3. Software rendering is slow. Physical GPU, interactive desktop and speaker playback remain unverified. |
| Linux ARM64 | Raspberry Pi 5. Packaged CLI with Java 21, empty control and exact replay. Full film jobs are also defined for the ARM64 Linux CI runner. | No Lab binary. The earlier driver failure remains unresolved. No further Pi graphics testing. |

Every Lab includes Java. Keep the package together when moving it. To remove it, close the app, remove any optional Linux desktop entry with `./desktop-entry remove` from the extracted directory and delete only that extraction. Preserve user data and older installations. See [desktop paths](../labs/desktop/README.md), [Mac packaging](../labs/wok/README.md), [runtime terms](../THIRD_PARTY.md) and [build provenance](RELEASE.md). For command-line use on any platform provide Java 21 separately.

One portable CLI archive was tested on macOS, Windows and Linux x86-64. Each host matched the twelve approved files on both recording and replay. The extracted Mac app runtime also reproduced the three film treatments with the original driver. The Windows and Linux launchers used their bundled Lab runtimes for these checks.

The clean Java build passed 250 Core and 56 CLI tests, including all 253 baseline cases. The [prior film studies](DYNAMIC.md) retained their 22 original cooking digests and 35 freezing and parcel streams. The independent wok run reproduced all 48 reference files, including the excluded moving-flat stress case. The [ledger](../wok/expected/run-audit.csv) covers 181,812 states. Peak absolute mass and thermal residuals were below 1.11 × 10⁻¹¹ g and 1.62 × 10⁻⁶ J. This tests implementation and accounting within the model.

## Where the interpretation stops

* The coating flux limit resolves a numerical oscillation in the pilot. Its oil law remains approximate. The historical pilot is diagnostic only. [Oil measurements](../wok/expected/oil-diagnostics.csv)
* Halving both time steps changes the moving mean by +3.83 °C and turns from 139 to 231. The mean contrast with the undisturbed control falls from +2.40 to +2.05 °C when both are refined. These runs have not established convergence. The moving flat control hit its rim guard 54,595 times. Keep it out of open-pan comparisons.
* Blade withdrawal is instantaneous. Flight at withdrawal differs from vessel-driven flight. Heat transfer between stacked pieces is unresolved. The hottest and coldest histories are selected extremes in one seeded load.
* The [cinematic pipeline](../wok/film/Production.md) uses separate offline Apple Silicon Metal rendering. Minor reflection flicker persists. Its precise cause is unknown. [Renderer diagnostics](../wok/film/diagnostics/README.md) include the strict MP4 endpoint mismatch. No film or third-party music is bundled.
* No claim of quantitative experimental validation, aroma, combustion or wok hei follows. **Do not use these results for food safety or suitability for consumption.** [AI development acknowledgement](AI-DEVELOPMENT.md)
