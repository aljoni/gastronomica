# The Art of Lasagne · reproducible experiment

**Can a layered dish lose water while its sheets are still taking water up?** A 21-layer interior column can. In this model the pasta gained another 33.1 g during 15 minutes of rest after 30 minutes in the hotter oven. The whole dish lost 11.8 g during the same rest. This is a coupled calculation with uncertain transport and local resolution. It has no matched physical validation. Never use these predictions to assess food safety, suitability for consumption, nutrition or sensory quality.

Use **Core and CLI 0.10.0** with **Lab 0.8.0**. The source tag is `core-v0.10.0`. Find the packages in the [combined release](https://github.com/aljoni/gastronomica/releases/tag/lab-v0.8.0). The [recipe and evidence register](Research.md) explains why the sheets enter unboiled and how the starting materials differ from published experiments. The [model](Layers.md) couples heat and moisture transfer through the layers to a finite steel base. All quantities below refer to the recorded calculation.

| All five sheets together | At assembly | After 30 min in the oven | After another 15 min at 22 °C ambient |
|---|---:|---:|---:|
| Water mass, 180 °C oven | 142.2 g | 240.3 g | 273.4 g |
| Water mass, 160 °C oven | 142.2 g | 258.7 g | 287.0 g |

Sum `kg × water × 1000` over the cells with `kind=pasta` at a single time in `cells.csv` or `cool.csv`. This is the water inventory in grams, including the water present at assembly. **The total for all five sheets rose while the lowest sheet lost water.** In the 180 °C run, the lowest sheet (`layer=1`) held 28.45 g at assembly, 20.30 g at oven exit and 27.39 g after resting. That local result is particularly sensitive to moisture transport and resolution.

[Research record](Research.md) · [Library boundaries](Architecture.md) · [Sauces](Sauces.md) · [Forming](Sheets.md) · [Frequency comparison](Viscoelasticity.md) · [Layer physics](Layers.md) · [Lab](../labs/lasagne/README.md) · [Cinematography](film/Picture.md) · [Music](film/Music.md)

## Reproduce the film experiment

Extract the CLI 0.10.0 distribution and open a terminal in the directory containing `bin` and `lib`. Use Java 21. Choose unused names for the two output directories. These commands run both oven conditions, save the preparation histories and checkpoints, then repeat the study with the saved parameters and verify the replay.

**macOS and Linux**

~~~sh
sh bin/gastronomica --layers run reference
sh bin/gastronomica --layers replay reference replay
~~~

**Windows PowerShell**

~~~powershell
.\bin\gastronomica.bat --layers run reference
.\bin\gastronomica.bat --layers replay reference replay
$manifest = Get-FileHash .\reference\SHA256SUMS -Algorithm SHA256
if ($manifest.Hash -ne '7891eeedaf183a21c8a77282be4ea754f4c082cea065940773afd53553d5eb4d') {
    throw 'Unexpected reference manifest'
}
Get-Content .\reference\SHA256SUMS | ForEach-Object {
    $expected, $name = $_ -split '  ', 2
    $actual = Get-FileHash (Join-Path .\reference $name) -Algorithm SHA256 -ErrorAction Stop
    if ($actual.Hash -ne $expected) { throw "Unexpected digest for $name" }
}
~~~

For the film reference, the SHA-256 of `reference/SHA256SUMS` is `7891eeedaf183a21c8a77282be4ea754f4c082cea065940773afd53553d5eb4d`. Check the 19 individual files as well. In the recording directory run `sha256sum -c SHA256SUMS` on Linux or `shasum -a 256 -c SHA256SUMS` on macOS. The source workflow below includes a portable Python audit.

## Build from source and check the library

The Core JAR only needs Java 21. The command examples use a POSIX shell from the checkout root, JDK 21 and Python 3.9+ for analysis. On Windows use the Gradle and CLI `.bat` launchers and the platform classpath separator. No GUI, film renderer or soundtrack is required for computation. First Gradle use can need network access for dependencies.

~~~sh
(cd engine && ./gradlew build :cli:installDist)
python3 -B fire/verification/check-baseline.py .
sh lasagne/test_core.sh engine/core/build/libs/gastronomica-0.10.0.jar
dist=engine/cli/build/install/gastronomica
cli="$dist/bin/gastronomica"
sh "$cli" --layers list
~~~

[CoreOnly.java](CoreOnly.java) shows the library used by an outside client. The test uses `jdeps` and `--limit-modules java.base`. [ShearSpectrum](../engine/core/src/main/java/org/gastronomica/forming/ShearSpectrum.java) accepts times, strengths and imposed shear independently of any recipe. Its immutable state is separate from [Sheet](../engine/core/src/main/java/org/gastronomica/forming/Sheet.java), which imposes a gap under a width constraint. Cooking in [Kettle](../engine/core/src/main/java/org/gastronomica/kettle/Kettle.java) and [LayeredOven](../engine/core/src/main/java/org/gastronomica/layered/LayeredOven.java) takes arbitrary compatible materials. The CLI defines ingredient masses and actions. No calculation uses a film cue or infers a governing equation from an ingredient name.

## Component experiments and full recording

Use new output names. Do not write into reference or released directories. The CLI refuses reuse of an existing experiment path. Controls are deterministic with no stochastic seed.

~~~sh
mkdir runs
java -cp "$dist/lib/*" org.gastronomica.cli.Sauces > runs/sauces.csv
java -cp "$dist/lib/*" lasagne/Probe.java > runs/forming.csv 2> runs/length-limit.txt
sh "$cli" --layers prepare runs/prepared
sh "$cli" --layers bake runs/prepared runs/reference
sh "$cli" --layers replay runs/reference runs/replay
cmp lasagne/reference.sha256 runs/reference/SHA256SUMS
diff -rq runs/reference runs/replay
python3 -B lasagne/audit.py runs/reference > runs/audit.json
python3 -B lasagne/inventory.py runs/reference > runs/ledgers.csv
~~~

To inspect this run on a graphical desktop, use `python3 -B labs/lasagne/run.py runs/reference`. The numerical checks above also work without a display.

`--layers run runs/reference` combines preparation and baking in one invocation. The [parameter file](parameters.txt) reproduces the defaults. Override individual inputs with `key=value`, for example `sh "$cli" --layers run runs/custom oven=170 doses=1 wait=900`. Read the guards with `--layers list`. Do not reuse the fixed film captions for a changed experiment.

The one-second sauce and pasta histories keep cumulative additions and process clocks. The original loading is 2.15 kg. A failed 1.30 mm gap trial supplies too little length for the five cuts. The 1.10 mm reference leaves about 28.76 g of trim. The five sheets, ragù, béchamel and grated curd go through bulk checkpoints. Each is apportioned into the assembly without resetting bulk thermal history. The interface projection and its reset of previous exposed-face diagnostics are explicit in [Layers](Layers.md). The default schedules align at transfer and impose no extra wait. The `wait` control allows the sauces to cool in a closed vessel before assembly.

The [19-file manifest](reference.sha256) includes config, three preparation series, cuts, nine material files including trim, transfer, both depth histories and both ledgers. Replay re-executes the numerical study. The comparison oven is 160 °C with the same loading. Stack observations are 10 simulated seconds apart. `t=0` is the instant of assembly. Changing the solver can require a new recording identity. Retain the old evidence.

## Sensitivity and independent checks

~~~sh
python3 -B lasagne/matrix.py "$dist" runs/variants
python3 -B lasagne/compare.py runs findings
python3 -B lasagne/inventory.py runs/reference runs/variants/*/ > runs/all-ledgers.csv
python3 -B lasagne/test_inventory.py runs/reference runs/variants/wait
python3 -B lasagne/review.py runs/reference Explore.html --refined runs/variants/grid4
~~~

These 20 variations plus the baseline produce 42 histories, including repeats of controls. Hotter conditions removed more water in all 21 comparisons. Mobility changes the final moisture of the middle sheet substantially. The top-cell result changes with refinement and the condensed-volume estimate can exceed the cell volume. The reference has no predicted surface browning under its catalogue assumptions. The virtual cutaway visualises recorded vertical fields extended horizontally. No blade stresses, fracture, lateral heat flow, sauce trajectories, stretching cheese or microscopic curds have been solved.

**Rolling is constrained.** The [single-mode diagnostic](Sheets.md) fails to reproduce the published small-strain shear response at both ends of the test range. The gaps are imposed. Neither roller force nor recovery after release can be inferred. The [frequency study](Viscoelasticity.md) includes a separate shear experiment and an optional NumPy check. After generating `sweep` and `shear`, run `python3 -B lasagne/shear_view.py sweep shear Frequency.html` for the offline inspector. Choose table-fit or omitted-band predictions. Its second panel follows the prescribed timing at small strain. None of these exploratory fits changes sheet geometry or the baking experiment.

## Reproduction boundary

The [Java Lab panel](../labs/lasagne/README.md) reads local output and invokes the CLI for trials. The cinematic renderer uses Apple silicon and Metal. See [the rendering and verification procedure](film/Production.md) for separate audio, source hashes, timing checks and the revised caption. The distribution excludes recordings of musical performances and video masters. The [adapted pasta graph readings](Frequency-data.md) carry their own [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) attribution. Retain that notice with derived data and plots. Original software remains under [Apache 2.0](../LICENSE). See also [NOTICE](../NOTICE) and [third-party notes](../THIRD_PARTY.md).

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
