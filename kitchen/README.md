# The British Kitchen · research notebook

**The first three experiments can be run without a renderer.** They explore the response of a finite oven, oil ownership during cooking and resting, and hydration in a finite bath. Their most important result so far is that different internal mechanisms can produce similar endpoint weights. No model here establishes food safety, nutrition, flavour or suitability for consumption.

## Start here

From the checkout root, use JDK 21 (java, javac and jar on PATH) and Python 3.9+. Use a new output path for each invocation. Nothing is installed. No package downloads or network are needed.

~~~sh
python3 -B kitchen/run.py ../recordings --sweep
~~~

Use python on Windows. The research clients have been exercised locally on Apple Silicon. They have no native rendering dependency. Windows and Linux qualification of these changes is outstanding. Allow about 150 MB of disk for this run. It builds in a temporary directory, runs independent numerical audits, and creates three local HTML inspectors and SHA256SUMS. Run one of the following instead to isolate a question.

~~~sh
python3 -B kitchen/run.py ../door --only oven --sweep
python3 -B kitchen/run.py ../transfer --only pickup
python3 -B kitchen/run.py ../eggs --only egg
python3 -B kitchen/run.py ../pulses --only seed
~~~

For a portable content check, use the generated manifest from the original run. From the new recording folder, run the following with the actual path of the original manifest.

~~~sh
shasum -a 256 -c ../recordings/SHA256SUMS
~~~

Run the same options to compare two folders. The full oven sweep includes all paired subdirectories, the reduced run includes only the reference occupancy comparison. A differing hash needs investigation. Text line endings and runtime arithmetic can differ across hosts. Audit numerical differences separately. The release reference is [8b004e8](https://github.com/aljoni/gastronomica/commit/8b004e84dd248f5d35b088e53f1609a9ec2cacff). The research checkout retains its version metadata for comparisons. Never substitute a local JAR for a qualified release.

## Read the evidence

| Question | Protocols and limitations | Primary records |
|---|---|---|
| What persists? | [Architecture and roadmap](Architecture.md), [material ownership](Architecture.md#independent-materials-in-core), [Core assessment](audit-material.md), [Lab, CLI and cinema](audit-clients.md) | Prior studies, baseline tests and retained failures |
| Does opening the oven cool the centre? | [Oven experiment](Oven.md), [pudding literature](pudding-evidence.md) | Oven.html, oven/, oven-audit.txt, occupancy.csv, sweep/sensitivity.csv |
| What left the previous load? | [Carry-over control](Carry.md), [separation assay](Pickup.md), [adhesion](adhesion-evidence.md) | carry.csv, pickup.csv |
| Does capillarity alone explain a fried structure? | [Reference test](Crust.md), [evidence and attribution](lipid-evidence.md) | traces.csv, summary.csv, crust-audit.txt |
| Does oil merely change heat transfer? | [Experiment and alternatives](Oil.md), [matched starting states](EggFixture.md), [physical test design](egg-evidence.md) | Egg.html, egg/admission.csv, balance.csv, earlier.csv, columns.csv, profiles.csv and summary.csv under egg/ |
| Can a measured hydration law transfer? | [Haricot results and equations](Haricot.md), [audit](Immersion-design.md), [seed data](seed-evidence.md), [structural evidence](texture-evidence.md) | Haricot.html, haricot/trace.csv, protocols.csv, sauce.csv, shells.csv, challenge.csv, reference.csv and texture.csv under haricot/, entry/ and entry-audit.txt |

## Scope of verification

The native CLI also exposes the oven via --kitchen pair. The egg, pickup and hydration clients are experimental Java programs launched by [run.py](run.py). They deliberately keep material definitions and research choices outside Core. The [offline inspectors](../labs/kitchen/README.md) consume recorded evidence. They cannot advance the physics. The oven supports a resumable appliance state, including its controller and holders. The egg and bean studies replay deterministic inputs from the start. There is no combined kitchen checkpoint yet.

The original release had 339 passing Java tests. All 393 now pass locally, 331 Core and 62 CLI. The numerical audits also compare heat and mass budgets, local profiles, analytical controls, discontinuities, grids, timesteps and repeated runs. The earliest failed historical recompilation revealed that direct research build scripts skipped subpackages. They now resolve the expanded Core tree. Reference comparisons and tolerances are unchanged. Re-run the software suite separately using the Gradle wrapper. A first Gradle run may need to download its pinned dependencies.

~~~sh
(cd engine && ./gradlew clean build :cli:installDist :core:moistureVerification)
python3 -B fire/verification/check-baseline.py .
python3 -B tools/check.py
~~~

Original code follows the [Apache 2.0 licence](../LICENSE). The [18 derived CT observations](observations.csv) are credited separately to Ujjwal Verma with Isabella Riley under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), [dataset](https://doi.org/10.5281/zenodo.14900225). See the literature notes for reported fits and sparse approximate graph readings. No external papers, sensory scores, raw restricted workbooks or music are included in the new studies.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
