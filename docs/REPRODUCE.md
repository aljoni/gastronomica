# Reproduce an experiment

[Project home](../README.md) · [Scientific errata](ERRATA.md) · [Research index](RESEARCH.md) · [Library checks](VERIFICATION.md) · [Publication procedure](PUBLICATION.md)

## Read a result offline

[Download the R2 inspectors ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/main/docs/Gastronomica-inspectors-r2.zip), extract it and open **Lipids-XX.html** or **Lipids-XXI.html** in a modern browser with JavaScript enabled. Both contain their observations. There is no network service, account or installation. The project adds no analytics. The ZIP includes a text guide, version links, licence and notices. Check the [archive digest](inspectors-r2.sha256) and [individual reader digests](studies.json).

**30 December 2026 · Reader revision 2.** See [GS-2026-001](ERRATA.md#gs-2026-001) and [GS-2026-002](ERRATA.md#gs-2026-002). To reproduce the earlier wording, use the [original ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/fc9c1d9f30517c02f6c85279548f36cf8dcac328/docs/Gastronomica-inspectors.zip) and [original digest](inspectors.sha256). The manifest lists original commits and reader digests alongside the `r2` entries. Both editions contain identical recorded data.

* **XX** · Select the sealed and metered reference columns. Choose 180 s. The bars divide the initial convertible mass in each layer into solid, liquid inside and collected mass. These widths describe an inventory. The bars do not map the physical location of a droplet. [Read the column guide](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Guide.md).
* **XXI** · Compare Reference with Closed. Select a time, a layer and a field. Read the profile height in mm and the collected mass in mg. The profile follows moving computational layers in a confined bed. Explore the [two piston histories](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Guide.md) and their recorded stresses.
* **XIX** · [Into the Frying Pan](https://www.youtube.com/watch?v=C9bndMo9qMU) visualises the [finite pan calculation](https://github.com/aljoni/gastronomica/tree/6a712410ecd17d48ebcf6f69a6b5c9adc41b9c0a/research/lipids-xix). Its earlier switch-off is a separate intervention from leaving the heat on. The final release ordering between Direct and continued heating changes with grid choice. The film predates both column studies. [Replay in Studio](https://github.com/aljoni/gastronomica/blob/7f8aff7caa22307a31a63acb4b98a8de881e3577/studio/release/pan/Start.md).

Clicking or scrubbing selects a recorded state. Recalculation with different inputs requires the source. The two columns have different initial dimensions, constituents, boundary conditions and units. Comparing their mass numbers directly would be misleading.

## Run the public reference cases

These commands reproduce R2. For the first edition substitute the [original XX revision](https://github.com/aljoni/gastronomica/commit/c8a9e1a70e81ec42d8f27077b28a5255f0059bbc) and [original XXI revision](https://github.com/aljoni/gastronomica/commit/2a427de123d7bc5fcd380ddd1b60147f146bf259). Always compare against the HTML from the same revision.

Use Git, JDK 21 with both `java` and `javac`, a POSIX shell, Python 3.9+ with assertions enabled, and `shasum`. These headless cases use the standard libraries. From a fresh directory run the following. Use a new output directory for every attempt. A complete clone preserves earlier revisions for studies that depend on them.

```sh
git clone https://github.com/aljoni/gastronomica.git
cd gastronomica
out=$(mktemp -d)
git switch --detach 15e7af83fb4d2cc4c378cc5110e0d4206ed1704b
sh research/lipids-xx/run.sh "$out/column"
cmp "$out/column/dense/Inspect.html" research/lipids-xx/Inspect.html
git switch --detach faa947a59157a64f9e78010c394d3ad0e3a5ee3e
sh research/lipids-xxi/run.sh "$out/bed" full
cmp "$out/bed/Inspect.html" research/lipids-xxi/Inspect.html
```

XX prints a pass with an expected receiver limitation. XXI checks the reference files, restart digests and diagrams. A successful `cmp` is silent. For XX's costlier XIX replay and 10³ body refinement, return to its pinned commit and use `sh research/lipids-xx/run.sh "$out/refinement" full fine`. Keep the original outputs before investigating any difference. Tested on Apple Silicon with JDK 21. Different floating-point libraries, text handling or tool versions can affect exact comparisons. Record mismatches and compare numerical residuals against the original protocols. Never replace a failed reference silently.

| Public edition | Change the inputs | Original verification |
| --- | --- | --- |
| [Lipids XX · 15e7af83fb4d2cc4c378cc5110e0d4206ed1704b](https://github.com/aljoni/gastronomica/commit/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b) | [Cases and custom runs](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Reproduce.md) | [Refinement, heat and depletion](https://github.com/aljoni/gastronomica/blob/15e7af83fb4d2cc4c378cc5110e0d4206ed1704b/research/lipids-xx/Verification.md) |
| [Lipids XXI · faa947a59157a64f9e78010c394d3ad0e3a5ee3e](https://github.com/aljoni/gastronomica/commit/faa947a59157a64f9e78010c394d3ad0e3a5ee3e) | [Full programme and rejected version](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Reproduce.md) | [Stress, transport and receiver tests](https://github.com/aljoni/gastronomica/blob/faa947a59157a64f9e78010c394d3ad0e3a5ee3e/research/lipids-xxi/Verification.md) |

Both investigations extend the published XIX tree. The computational source, cases, numerical references and plots match the completed studies. The public editions add navigation, offline readers and public reproduction paths. XXI includes the preliminary solver as an isolated text fixture for the documented failure. Its reader carries a public edition label. These checks are distinct from the original experiments and from release qualification on four operating systems.

## Evidence

| Term | What it establishes |
| --- | --- |
| Physical principle | A constraint such as conservation of mass, conditional on accounting for every boundary transfer. |
| External observation | A measurement under the paper's stated conditions. Check preparation, units and uncertainty in the study-specific register. |
| Synthetic assumption | A chosen constitutive relation or coefficient for a test. It does not identify a commercial product. |
| Computational prediction | The consequence of inputs and equations at the stated resolution. |
| Numerical verification | Agreement with an analytical limit, independent calculation, refinement test or accounting identity under its stated criterion. |
| Physical validation | Agreement with independent measurements in a defined domain, with uncertainty considered. A deterministic replay alone cannot supply this evidence. |
| Proposed experiment | A way to discriminate between hypotheses. The measurement has yet to be made. |

The [Core evidence register](EVIDENCE.md) covers the baseline. Read the individual study's sources for any extension. No food-safety assessment, external peer review or institutional endorsement is implied.

## Citation

Use [CITATION.cff](../CITATION.cff) for project authorship and the Core and CLI baseline. For a Studio result include the exact application tag, for example [studio-v0.3.0-alpha](https://github.com/aljoni/gastronomica/releases/tag/studio-v0.3.0-alpha). For a study give its **public** commit, title, case, numerical settings, interventions and output. Cite the original measurement papers separately. Report any changes and which observations were used to tune the model.

One citation would read “Alex Nicholson, *Gastronomica, Lipids XXI · What holds a fat together?*, first public revision `2a427de123d7bc5fcd380ddd1b60147f146bf259`, [matched piston histories](https://github.com/aljoni/gastronomica/blob/2a427de123d7bc5fcd380ddd1b60147f146bf259/research/lipids-xxi/reference/timing.csv), synthetic calculation.” [AI assistance and attribution](AI-DEVELOPMENT.md).
