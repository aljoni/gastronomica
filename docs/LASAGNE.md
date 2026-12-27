# The Art of Lasagne · release and verification guide

**Core and CLI 0.10.0 · Lab 0.8.0** · [Release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.8.0) · [Checksums](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/SHA256SUMS) · [Research protocol](../lasagne/README.md) · [Controls and storage](../labs/lasagne/README.md)

**Experimental research software.** No matched physical experiment validates the assembled dish. Do not use the results to assess food safety, suitability for consumption, flavour or nutrition.

## Reproduce a recording

1. Download [the CLI](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-CLI-0.10.0.zip) and compare its SHA-256 with the release manifest. Use Java 21. Extract the ZIP to a fresh folder. Open the directory containing `bin` and `lib`.
2. Run the two commands below. On Windows substitute `.\bin\gastronomica.bat` for `sh bin/gastronomica`. Use new output names for each run.
3. Compare `study/SHA256SUMS` with `docs/expected/lasagne.sha256`. The manifest digest is `7891eeedaf183a21c8a77282be4ea754f4c082cea065940773afd53553d5eb4d`. [Verify each of the 19 payload files](../lasagne/README.md#reproduce-the-film-experiment), including the prepared checkpoints and paired cell histories.

```sh
sh bin/gastronomica --layers run study
sh bin/gastronomica --layers replay study second
```

To separate preparation from assembly use `--layers prepare components` and then `--layers bake components layered`. To explore the variables use `--layers list`. A change such as `--layers run delayed wait=900` also changes the preassembly history. Replay that run against itself. Only the stated defaults should match the film reference.

**Without a local calculation**, extract the [numerical evidence](https://github.com/aljoni/gastronomica/releases/download/lab-v0.8.0/Gastronomica-Lasagne-evidence.zip). Read its README and verify its internal manifest. Open `Explore.html` or `Shear.html` in a browser with JavaScript enabled. The archive includes the full reference and the settings, manifests and comparisons for 20 further pairs. Use [the matrix procedure](../lasagne/README.md) to regenerate those full histories.

**With Lab**, open **Experiment → The Art of Lasagne (research)…** and select **Open…** on `study` or the evidence directory’s `reference` folder. Use **New run…** to generate both histories with the bundled CLI. Select a cell, switch the oven setting and follow its water fraction through oven exit and rest. **Verify replay…** runs a new calculation in a fresh destination. The research panel is silent. Procedural audio belongs to the original workbench and the separate film workflow.

## What the software computes

The [standalone Java library](../lasagne/CoreOnly.java) advances mixtures, the heated vessel, a deformable strip, a shear spectrum and the layered domain. The [CLI protocol](../engine/cli/src/main/java/org/gastronomica/cli/LayersStudy.java) prescribes geometry, ingredients and operations. Lab reads observations and delegates new runs. See the [library boundary review](../lasagne/Architecture.md), [ingredient register](../lasagne/Research.md), [preparation](../lasagne/Sauces.md), [sheet mechanics](../lasagne/Sheets.md) and [layer equations](../lasagne/Layers.md).

The same preparation supplies a 300 × 200 mm footprint, 21 layers and five unboiled sheets in each trial. The oven acts for 30 simulated minutes, followed by 15 minutes of rest. Sum cell mass times water mass fraction over the sheets at each time.

| Setting | Net water loss at oven exit | Water in all sheets at exit | Water in all sheets after rest | Net loss from the entire dish after rest |
|---|---:|---:|---:|---:|
| 180 °C | 167.6 g | 240.3 g | 273.4 g | 179.4 g |
| 160 °C | 119.3 g | 258.7 g | 287.0 g | 132.6 g |

The sheets initially contained 142.2 g water in total. During the hotter trial the lowest sheet alone went from 28.45 g to 20.30 g at exit and 27.39 g after rest. In all 21 paired calculations, the hotter oven removed more water by exit. These are deterministic perturbations with shared controls. They cannot estimate the probability of that outcome in a kitchen.

## Evidence and limits

- **Balances.** Across 42 histories the independent whole-process inventory, including the vessel, additions, evaporation and trimmed material, closed to within 9.11 × 10⁻¹⁵ kg and 3.46 × 10⁻⁸ J. The separate layer audit covers 828,940 cell observations. The residuals test numerical accounting.
- **Resolution and transport.** Changing from 62 cells at 0.5 s to 248 at 0.25 s changed the hotter exit mean by −0.215 °C. The top layer differed by as much as −11.11 °C at 190 s and +15.03 percentage points of water at 70 s. Local convergence remains open. Under the mobility variations the third sheet left the oven at 33.77–59.50% water. Some cells have more estimated condensed volume than available space. See the evidence archive’s `findings/Findings.md` for the controls and the opposing vapour fluxes.
- **Rheology.** The film retains the failed single-mode diagnostic. A separate nine-time spectrum reduced the omitted-band relative RMS error from 50.08% to 4.74% on the digitised figure. These are held-out frequencies from one small-strain experiment. They do not establish roller loads or springback. The rolling gaps were prescribed. See [data rights](../lasagne/Frequency-data.md) and [comparison across frequencies](../lasagne/Viscoelasticity.md).
- **Presentation.** The cutaway extends a through-depth column across the frame. Edges, mechanical slicing, filling flow and cheese stretching are unresolved. The reference predicts no surface browning under its catalogue assumptions. Surface detail and sound are illustrative. The [Apple Silicon film pipeline](../lasagne/film/Picture.md) and [music provenance](../lasagne/film/Music.md) are separate from numerical replay. The downloads contain no films or music.

## Platform checks

Use [the installation instructions](../README.md#run-lab) and keep the entire package together. Extract into a new directory. Preserve previous applications and saved studies. Lab includes Java 21. Core and the CLI are portable Java artifacts and require a separate Java 21 runtime when used on their own.

| Platform | Extracted package checks | Limits |
|---|---|---|
| Apple Silicon macOS | M2 Max, native Metal gallery, live workbench, worker, controls, sound synthesis, shutdown, layered window and full paired replay | macOS 14 deployment target. Ad hoc signature, no Developer ID or notarisation. No claim of testing on every OS version. |
| Windows 11 x86-64 | VM with physical GTX 670 passthrough, OpenGL 4.6, NVIDIA 475.14. 31 rendered views. Operator confirmed both ovens, playback, cell probe, Bacon controls, audible sizzling and normal quit. | Unsigned portable ZIP. Requires OpenGL 3.3. Remote desktop session with the physical GPU. |
| Linux x86-64 | Debian 13, Xvfb, Mesa llvmpipe 25.0.7, 31 rendered views, temporary desktop entry, live window tests, procedural audio buffers and replay | **Experimental preview.** X11 or XWayland and OpenGL 3.3 required. Software tests leave physical GPU performance, user interaction and audible output unverified. |
| Linux ARM64 | Java 21 Core, CLI and off-screen checks in the [CI matrix](../.github/workflows/verify.yml) | No Lab archive. The earlier [Raspberry Pi graphics failure](CROSS-PLATFORM.md) remains unresolved. |

The [frame comparison](../labs/desktop/compare.py) found no coarse alarms across 21 matched Metal and OpenGL scene pairs per desktop target. This covers rendering regressions in the established workbench. The layered study uses a shared Swing inspector. Tests selected 39 fields and followed 271 observations of 62 cells in each oven using all three extracted packages. Numerical archives matched independently of the display.

To uninstall a portable build, quit, remove the optional Linux entry with `./desktop-entry remove` if installed, then remove only the application folder. Preserve [recording directories](../labs/lasagne/README.md) and any separately chosen output locations. The [release record](RELEASE.md) identifies source, matching Java runtime source and notices.
