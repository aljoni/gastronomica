# Contributing to Gastronomica

Start with a small, falsifiable question. For example, change the fibre angle in one strip while keeping composition, mass, heat input and geometry fixed. State which observable should change and why. The [evidence guide](docs/EVIDENCE.md) explains the difference between a numerical check and a comparison with a measured specimen.

Use [issues](https://github.com/aljoni/gastronomica/issues) for reproducible problems and proposals. For security concerns use [private reporting](SECURITY.md). Include only contributions you have the right to share under the [Apache License 2.0](LICENSE) for code. Identify any separate terms for other material. Keep privately acquired research data out of commits, issue attachments, logs and screenshots.

See the [scientific errata](docs/ERRATA.md) and [correction procedure](docs/PUBLICATION.md#correct-a-publication) before submitting a correction. Include the original revision and the smallest example that demonstrates the discrepancy.

## Where a change belongs

| If you are changing… | Start with… |
|---|---|
| A material definition or validity range | [Ingredients](engine/docs/ingredients.md) and [material profiles](engine/docs/materials.md) |
| A heat, moisture, reaction or mechanical law | [Engine architecture](engine/docs/architecture.md) and a focused test in `engine/core/src/test` |
| A scenario command or export | [CLI](engine/docs/cli.md), [strip runner](engine/docs/strip-cli.md) and `engine/cli/src/test` |
| An observation, interaction or visualization | [Lab contract](labs/macos/docs/Reproduction.md) and [field mapping](labs/macos/docs/StripRendering.md) |
| An external comparison | [Evidence register](docs/EVIDENCE.md) and a new, versioned protocol directory |

## Before submitting a patch

1. Write a focused test which fails for the original reason. Keep units in identifiers or field definitions. Document what each state variable represents and whether it is measured, fitted or assumed.
2. Use material properties and boundary conditions in Core. Check invariance to a renamed material and include a control which changes a meaningful property. An ingredient definition may describe a particular cut or protein. A general solver must not switch on a menu label.
3. Account for each constituent, phase and heat transfer once. State the sign of fluxes. Test at least one closed limit, a disturbed state, reasonable step and grid refinements, and deterministic restart when applicable. Review versioned inputs and archives for compatibility.
4. For a new comparison, freeze inputs, equations, parameter sources, score and exclusions before extracting reserved outcomes. Record previous exposure to the data. Keep negative results. A correction after scoring needs a separately named study. Keep original files byte-stable. Obtain permission and record provenance before including third-party material.
5. Keep display and audio effects downstream of observations. Include a repeatable camera and action history for an optical change. Never treat the rendered image as a physical measurement.

From the root, run `python3 tools/check.py` and `(cd engine && ./gradlew clean build :cli:installDist)`. Use the [development guide](docs/DEVELOPMENT.md) for native checks. Run affected scientific reproductions from a fresh checkout. Check `git diff --check`, the staged diff and the file inventory. Exclude local data, binaries and private paths. Keep logs and ad hoc trials under ignored `build/` or `scratch/`.

Use the surrounding Java, Swift and shell conventions. Core targets Java 21 with compiler warnings treated as errors. Explain changed assumptions and observable effects in the patch description. Report the checks you actually ran, relevant platform details and remaining uncertainties. Security-sensitive cases follow [SECURITY.md](SECURITY.md).

## Research checkpoints

For a completed investigation, follow the [scientific publication procedure](docs/PUBLICATION.md). Include a short explanation, an exact reproduction path and the limits of the evidence. Public scientific editions can advance independently of Studio releases.
