# Lipids X · What moves, what remains?

[![A warm liquid strip at five-second intervals](plates/Inclination.jpg)](plates/Inclination.png)

**[Download the offline laboratory](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-x/research/lipids-x/downloads/Lipids-X.zip)** · [SHA-256](downloads/SHA256SUMS) · [Start here](lab/Start.txt) · [Numerical checks](Verification.md) · [Credits](Credits.txt)

Extract the full ZIP. Open **Start.html** in a modern browser with JavaScript. The four offline instruments use local records or assay data. For a fresh paired 3D calculation, use the included source launcher with JDK 21. There is no Studio installer in this branch.

## Three experiments to try first

**1 · Turn a warm strip of oil.** In Flow, pause at 45 s. Change the incline while holding every cell inventory fixed. Flux reverses immediately in the overdamped equations. Most of the mass takes time to follow. Compare at 120 s. Keeping the tilt leaves 1.995 g on the left. Reversing it leaves 1.310 g. Zoom in on the origin labels. Knowing how much liquid crossed the midpoint is easier than knowing exactly whose liquid crossed it. [Conservation, experiments and counterexamples](flow/README.md) · [Property register](flow/Evidence.md) · [Clean plate](plates/Tide.png)

**2 · Change the start of a heating experiment.** The comparison uses two samples with independently reported properties, anhydrous milk fat and milk-fat stearin. The sample with more apparent solid finishes warmer from a 10 °C start and cooler from a 20 °C start. This is a conditional prediction. Compare two possible assignments of latent heat. Inspect the raw assay landmarks and the separate animal-fat observations in Landmarks. Only the milk-fat pair drives the 3D calculation. [Editable shots and results](lab/README.md) · [Assays and assumptions](lab/Evidence.md) · [Limits for other fats](lab/Animal.md)

[![Matched heating, basal section at 600 simulated seconds](plates/Heating.jpg)](plates/Heating.png)

**3 · Try to identify what left.** In Return compare equal withdrawals of different liquid bands. A cooling law can make the residual heat changes indistinguishable even though the removed packets carry different energies. Then compare a different cooling assumption. This is a failure of identification, even with a perfect thermometer. [Thermal histories and a separate refrigerated slab](phase/README.md) · [Measurements](phase/Measurements.md) · [Evidence](phase/Evidence.md)

[![Cold slab at three contact conductances](plates/Cold.jpg)](plates/Cold.png)

## Two harder tests

**Can less work answer the same question?** A multi-observable search eliminated 63.8% of counted cell visits relative to the first passing uniform mesh in one reversal problem. The winning adaptive calculation was less accurate for temperature but still inside the requested limits. More steps could make results worse. [Targets, full search and costs](accuracy/README.md)

**Does memory predict the next specimen?** Try relaxation.html. An irreversible law improves a fitted stress score and misses an important early drop on a separate cylinder. Its predictions for other gels also miss repeated-loading changes. [Mechanics, sources and protocols](mechanics/README.md) · [Comparison plot](mechanics/comparison.svg)

## Reproduce

Use a clean checkout of this branch. From the repository root on a POSIX system, use OpenJDK 21, Python 3.9+ with assertions enabled, a C++17 compiler and standard shell tools. On macOS use the system developer tools. Windows source launcher supplied for the comparative instrument only, pending native testing. Use a new writable directory. Allow 1 GiB working space for the standard research suite plus compiler and dependency caches. No external data downloads are required for this suite.

~~~sh
cd research/lipids-x
sh run.sh "$PWD/run"
node lab/Independent.cjs run/lab
cd ../../engine
./gradlew :core:test :cli:test :core:javadoc :cli:javadoc
~~~

The optional Node.js comparison independently reconstructs the two starts. Gradle may need initial network access. The main research command regenerates the offline kit, verifies the flow and thermal experiments, and checks the smaller work search. It builds the mechanics reader from preserved diagnostic summaries. **Refitting physical data is a separate step.** See the individual studies above for original source checksums, extraction, larger runs, alternative inputs, renderers and optional dependencies. Avoid editing tracked references to make a run pass. Byte equality applies to the supplied archive. Regeneration can vary by toolchain, compression library and numeric formatting.

**Scope.** These are separate boundary-value problems. The mobile oil starts as a continuous liquid layer. The milk-fat samples remain in fixed thermal compartments. The cold whole-butter slab only estimates heat uptake between 4 and 10 °C. No solver here links these experiments into free melting or validates spreading, crystallisation kinetics, a recipe, a cooking time or food safety. Historical safeguards remain. [Research direction](../../docs/ROADMAP.md) · [Previous checkpoint](../lipids-ix/README.md)

The research, software, graphics and writing were developed with AI assistance. See [credits and data licences](Credits.txt), [NOTICE](../../NOTICE) and [LICENSE](../../LICENSE).
