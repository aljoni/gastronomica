# Editorial changes

[Project home](../README.md) · [Scientific errata](ERRATA.md) · [Research index](RESEARCH.md) · [Publication procedure](PUBLICATION.md)

## 30 December 2026

This record groups wording, navigation and accessibility improvements. For the four corrections that change how to interpret a quantity, see the [scientific register](ERRATA.md). The [previous homepage](https://github.com/aljoni/gastronomica/blob/fc9c1d9f30517c02f6c85279548f36cf8dcac328/README.md), tagged application downloads, experiment records and published videos remain as issued.

### Reading an experiment

* The [index](RESEARCH.md) now asks about the specimen’s height explicitly. The [gallery](GALLERY.md) describes the 41-minute session and identifies the plate temperature as 170 °C. The [recording](../labs/macos/examples/bake-cool.json) ends at 2,460 s and the [mechanics protocol](../labs/macos/docs/Mechanics.md) specifies that temperature.
* The [Lipids XX report](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/README.md) distinguishes the external liquid layer from the video. The 64 s switch-off in *Into the Frying Pan* is a separate intervention from continued heating. The [original experiment](https://github.com/aljoni/gastronomica/blob/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix/release/README.md) and its numerical limitations stand.
* In the XVII and XVIII [revised laboratories](ERRATA.md#gs-2026-003), the integer beside elapsed time is a zero-based observation tick. Each tick spans 0.05 simulated seconds. For example, 3.00 s is tick 60. An observation index is independent of presentation frame rate.

### Studio guides and interface

The [maintenance revision](https://github.com/aljoni/gastronomica/commit/7f8aff7caa22307a31a63acb4b98a8de881e3577) is source and documentation only. [Studio 0.3.0-alpha](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.3.0-alpha) remains the application download. The original wording remains in previously distributed copies.

* [Start here](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/README.md) for the 0.3.0-alpha workstation. [Installation](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/INSTALL.md) now distinguishes the current packages from the older 0.1.7 and 0.2.0-alpha instructions.
* In both 0.2.0-alpha and 0.3.0-alpha, Arrangement help said “measured model fields”. These are **calculated model fields**. The Measurements panel samples model output. The revised [track controls](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/DCW.md) distinguish Command and Option on macOS from Ctrl and Alt in Arrangement on Windows and Linux. In Kitchen and Replay use the labelled controls where a Mac shortcut is unavailable.
* The [editable Gastronomica Studio project archive from *Composing a Kitchen*](https://github.com/aljoni/gastronomica/releases/download/studio-v0.2.0-alpha/Composing-a-Kitchen-Projects.zip) contains 12 native `.dcw` projects with 13 experiment branches, plus the same Kitchen recording in two formats. *Compose*, *Discover*, *Change*, *Reveal* and *Direct* in the [original guide](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/release/dcw/Projects/README.md) identify film sequences. The [revised guide](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/release/dcw/Projects/README.md) separates them from application commands. The ZIP supplies no Adobe Premiere project.
* Two internal notices in the 0.3.0-alpha Mac bundle say “local candidate”. This wording dates from the build. Use the [outer runtime record](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/resources/macos-arm64/RUNTIME.txt) and [usage notes](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/resources/macos-arm64/USING.txt) for that package. The original signed resources remain intact.

### If a guide link fails

| Where you are reading | Where to go |
| --- | --- |
| Studio 0.1.7 Windows or Linux · INSTALL.md, Building from source | [Build recipe](https://github.com/aljoni/gastronomica/blob/studio-v0.1.7/studio/release/README.md) · [Mac runtime record](https://github.com/aljoni/gastronomica/blob/studio-v0.1.7/studio/release/mac/RUNTIME.txt) · [Original guides in the source tree](https://github.com/aljoni/gastronomica/tree/studio-v0.1.7/studio) |
| Studio 0.2.0-alpha · Extended.md | [Read with the referenced source](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/studio/Extended.md) |
| Studio 0.3.0-alpha · Windows and Linux packaging templates | Some relative links assumed the extracted layout. See the [revised first experiment](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/release/pan/Start.md), [scope](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/SCOPE.md) and [qualification](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/studio/release/pan/QA.md). |
| Third-party notices referring to source files absent from an installation | Open the notices at the relevant tag · [0.1.7](https://github.com/aljoni/gastronomica/blob/studio-v0.1.7/THIRD_PARTY.md) · [0.2.0-alpha](https://github.com/aljoni/gastronomica/blob/studio-v0.2.0-alpha/THIRD_PARTY.md) · [0.3.0-alpha](https://github.com/aljoni/gastronomica/blob/studio-v0.3.0-alpha/THIRD_PARTY.md) |

[Generate the companion documents](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/release/pan/README.md#check-the-corrections) in a separate directory from a full clone. The generator checks the three tags, uses local links within each set of guides and pins source-only destinations to the associated release. The staging checks cover document layouts. A future application build still requires packaging, signing where applicable and platform qualification.
