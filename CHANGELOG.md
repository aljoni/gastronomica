# Changelog

## Core and CLI 0.10.0 · Lab 0.8.0 · The Art of Lasagne

- Core adds finite heated mixture preparation, sheet forming and portioning, a separate small-strain shear spectrum and a layered heat and moisture calculation. Stored state and ingredient histories cross preparation boundaries.
- CLI adds [`--layers`](engine/docs/studies.md#the-art-of-lasagne) with run, prepare, bake and replay operations, parameter overrides, checkpoints and per-file SHA-256. The [reference study](lasagne/README.md) compares two ovens from one preparation.
- [Lab](labs/lasagne/README.md) can record, open, inspect and verify the experiment using bundled Java. Probe a cell, compare both histories and inspect the transfer into each layer. Earlier workbench recordings remain readable.
- Retain the failed single-mode comparison, sensitivity to cell depth and moisture mobility, and the limitations of the diagnostic cutaway. See [qualification and scientific limits](docs/LASAGNE.md).

## Core and CLI 0.9.0 · Lab 0.7.0 · Breath of the Wok

- Add a finite-capacity curved shell, two absorbed-power profiles, motion in the moving vessel frame, blade support, release and flight. Parcels carry their existing depth, moisture and reaction histories.
- Bound local coating transport by the available head. Preserve the failed pilot comparison, spatial and time-step sensitivity and the excluded flat-surface stress test in the [numerical record](wok/expected/README.md).
- Run twelve reproducible protocols with [`--wok`](engine/docs/studies.md). Explore [eight live diagnostic views](labs/wok/README.md) with in-memory replay. Keep the pan, oven and four prior film studies.
- [Download and qualification](docs/WOK.md) · [Known cinematic limitations](wok/film/diagnostics/README.md). The standalone workbench is silent. Rendering the film still requires Apple Silicon and Metal.

## Core and CLI 0.8.0 · Lab 0.6.0 · Dynamic Food Materials

- Integrate the experimental phase and parcel solvers with the existing Java transport and inventory code. Preserve prior modes and pinned investigations.
- Add [CLI study fixtures](engine/docs/studies.md), tool-trace replay, original film schedules and archived reference hashes. Provide [four offline studies](labs/studies/README.md) in both graphical clients. Existing 0.7.0 format-4 recordings remain readable.
- Add [scientific and platform checks](docs/DYNAMIC.md), local cinematic source workflows and Java CI coverage for Linux ARM64. The Linux x86-64 graphical application remains a preview. No ARM Linux GUI is distributed.
- [Release and matching runtime sources](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.6.0) · [Research roadmap](docs/ROADMAP.md)

Versions identify the components independently. This repository starts with a single import of existing work. Earlier entries describe preserved deliverables and evidence. There are no reconstructed commits or backdated tags.

## Lab 0.5.0 · The Cross-Platform Update

- Add a [Windows and Linux desktop client](labs/desktop/README.md) with interactive pan and oven controls, diagnostic fields, replay, exports, procedural audio and OpenGL rendering derived from the Metal materials. Preserve the native Apple Silicon application.
- Check portable runtimes, worker agreement with the CLI, application windows and [matched renders](docs/CROSS-PLATFORM.md). Windows passed an interactive GTX 670 check. The Linux x86-64 experimental preview was checked with Mesa software rendering. Hold back ARM64 Linux graphics after a Pi 5 driver crash.
- Keep Core and CLI 0.7.0, the existing scientific models, recordings and data formats unchanged. [Download Lab 0.5.0](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.5.0). The earlier [baking release](https://github.com/aljoni/gastronomica/releases/tag/core-v0.7.0) remains available.

## Core and CLI 0.7.0 · Lab 0.4.0

- Add independent environments, optional finite pan preheating, preloaded cooking media and conservative specimen attachment and removal.
- Add prescribed oven and rack boundaries, a wheat preparation using existing mixture operations and an opt-in gas and water volume law with progressive thermal setting. Add `--oven`, GMST 4, GLAB 4 and GOV 1.
- Add an interactive oven, seeded loaf and section, separate clocks, extended exports and native film workflow. Preserve historical recordings and freeze the 0.6 mechanics worker alongside its JAR.
- Document [AI assistance](docs/AI-DEVELOPMENT.md), [capability boundaries](docs/BAKING.md) and [substantial heating-time errors](engine/docs/toast-comparison.md).

## Initial public source tree

- Place the independent Gradle project under `engine/` and the Swift/Metal client under `labs/macos/`. Update relative build paths and retain the standalone JAR workflow.
- Add an evidence catalogue, screenshot gallery, citation metadata, local checks, review guidance and CI workflows.
- Add a matched raw-steak capture to the gallery. Keep external scoring optional with separately supplied readings.
- Publish selected project-generated regression tables, pinned dependencies and a source register. Omit uncleared numerical extracts and affected comparisons, fixtures and historical snapshots. Default online Gradle resolution uses Maven Central. The explicitly offline build can use locally installed JUnit dependencies.
- No changes to the simulation equations, calibration, checkpoint schema or scientific release numbers.

## Core 0.6.0 · Lab 0.3.0

- Couple local thermochemical state to reduced-order bending, gravity, support and subsequent thermal contact. Add a pan receiver, lipid outflow and an optional finite plate. The [strip command](engine/docs/strip-cli.md) exposes the assembly outside the app.
- Introduce GSTR 1, GPOL 1, optional GMST 3 tissue discharge and GLAB 3 mechanical histories. Preserve the earlier paths.
- Add support inspection, longitudinal sections and a [controlled eight-minute comparison](labs/macos/docs/Mechanics.md). Peak lift is sensitive to assumed stiffness. Fat release, tissue width, yolk response and extreme drying remain problematic.

## Core 0.5.0 · Lab 0.2.0

- Add [conservative slab deformation](engine/docs/deformation.md), structural proxies, dry-protein exposure, two-zone steak heat exchange and a finite fat-rich charge.
- Add [moving and fixed Lab trials](labs/macos/docs/Refinement.md), optional butter and state-dependent presentation. The plate temperature remained prescribed.

## Core 0.4.0 · Lab 0.1.0

- Introduce [moisture partition and porous transport](engine/docs/moisture.md) and preserve the baseline and post-freeze correction.
- Introduce the first native macOS Lab with an isolated Java worker, Metal, synthetic frying audio, stepping, inspection and experiment replay.

## Core 0.3.0

Add [spatial heat and moisture transport](engine/docs/spatial-api.md) for slabs, cylinders and spheres with explicit boundaries and depth profiles.

## Core 0.2.0

Investigate [long-proof CO₂ retention](engine/docs/retention.md), including dissolved and held gas, venting and comparisons across flour treatments.

## Initial Core

Establish the ingredient catalogue, bulk mixtures, controlled processing, deterministic observation, persistence and command-line scenarios.
