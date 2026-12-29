# Lipids XI · Where does the liquid go?

[Download Volume Lab and Under load](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xi/research/lipids-xi/downloads/Lipids-XI.zip) · [SHA-256](downloads/SHA256SUMS) · [Start here](volume/Start.txt) · [Model](Model.md) · [Verification](Verification.md)

[![Two labelled deposits of one oil after 32 seconds, inclination held or reversed](plates/Turn.jpg)](plates/Turn.png)

**One oil, two origins, two futures.** Tilt a vented 32 mm porous cube. At 16 seconds reverse the horizontal forcing in one branch. Where does the oil finish? On the 24³ grid the final X coordinates of the two centres of mass are 21.23 and 14.77 mm. Drag to orbit, cut any layer, identify a source fraction or change the forcing and calculate again. Every occupied voxel represents a local inventory in three-dimensional space. Its scaffold is rigid. Amber is an illustrative view of the same recorded liquid.

## Three experiments to try

1. **Look underneath.** Open `Return-verified.gvol`, then `Turning.gcam` with **Shot**. Use **Inspect** to leave the preview, select **Cut**, Z layer 1 and **Local detail**. Heat enters through a model connection that depends on the basal pore filling. The sensitivity to grid spacing is visible in [the comparison table](Verification.md). [Origins](plates/Origins.png) · [Section](plates/Section.png) · [Base](plates/Base.png)

[![Base temperature comparison using a 32 to 36 degree Celsius detail scale](plates/Base.jpg)](plates/Base.png)

2. **Separate melting from release.** Choose **Heat & release**, calculate a pair and inspect the 32 s record. The closed source holds about 176 mg of liquid. The other delivers about 161 mg to the cube. The force comes from a prescribed pressure supply. The single donor is a lumped synthetic specimen, represented by mass readings. The picture is the receiving volume. [Press](volume/Press.java) · [Nonuniform heating and the four-well comparison](coupled/README.md)

[![A central cut through the receiver below the heated source, trace scale 0 to 8 percent](plates/Valve.jpg)](plates/Valve.png)

3. **Lift the load.** Open `Under-load.html` in the unzipped kit. No Java is needed for this instrument. A synthetic spring bed changes contact as it warms. Compare pressure laws and unload the bed. The separate butter panel tests predictions against three held products. [Contact calculation](contact/README.md) · [Butter evidence](contact/Evidence.md) · [Network permeability and pressure filtration](mechanics/README.md)

**Scope.** This research has no food safety qualification. No bare-pan wetting front, freely collapsing crystal network, refrigerated butter prediction or validated coupling between the three experiments. The status of each assumption is in [the evidence ledger](Verification.md). The laboratory is separate from the released Studio application. The download contains original source, examples, a static reader and instructions. It contains no application binary.

## Reproduce

Use a clean checkout, JDK 21 and Python 3.9 or later. The short repeat requires no network, GUI, Gradle or third-party Python package. Set a temporary directory on a volume with sufficient free space if needed. From the root, choose a fresh output path. The package launch scripts are for the extracted kit only.

```sh
cd research/lipids-xi
out="$PWD/../../../repeat-xi"
sh run.sh "$out"
java -Xmx1g -cp "$out/classes" org.gastronomica.research.VolumeLab
```

The last command opens the interactive instrument. Alternatively start in the [download](downloads/Lipids-XI.zip) using `sh Explore.command` or `Explore.cmd` on Windows with a full JDK on PATH. Tested on macOS Apple Silicon. Desktop behaviour on other platforms remains unqualified. On systems with shasum check the release using `(cd downloads && shasum -a 256 -c SHA256SUMS)`. ZIP compression and generated HTML bytes can vary between tool versions. The packaged manifest protects the distributed files.

**Change the experiment.** Compare a later reversal, inspect the two histories and change the shot title to match if you reuse a title specifying 16 s. All outputs require new names.

```sh
printf 'GVOL-1 vented-volume/1\ntilt 24 32 32 22 48 32\n' > "$out/Later.gvol"
java -Xmx1g -cp "$out/classes" org.gastronomica.research.VolumeRun "$out/Later.gvol" "$out/later" 32
java -Xmx1g -cp "$out/classes" org.gastronomica.research.VolumePlate "$out/Later.gvol" volume/Turning.gcam 13 "$out/Later.png"
```

**Regenerate the silent native comparison.** The same camera evaluator drives preview and offline output. Requires Bash, FFmpeg with libx264 and FFprobe. The movie is generated locally. No recordings or music are needed. [Editable physical inputs](volume/Return.gvol) · [Shot](volume/Turning.gcam) · [File formats](volume/Experiments.md) · [Optics](volume/Viewport.md)

```sh
bash volume/movie.sh "$out/classes" volume/Return-verified.gvol volume/Turning.gcam 60 "$out/Turning.mp4"
```

**Go deeper.** Use Python with NumPy for the independent reconstruction and recording checks. Use a fresh directory for each sweep. The large suite can run for many minutes. It includes a 128³ one-second calculation, not a 32 s trajectory. The uniform solver is headless and single-threaded. Rendering can parallelise pixel rows. The separate full engine suite needs the existing Gradle cache or network access to its normal dependencies.

```sh
PY_NUMPY=python3 sh extended.sh "$out"
python3 -IB volume/bench.py "$out/classes" "$out/normal"
python3 -IB volume/bench.py "$out/classes" "$out/large" large
python3 -IB column/column_amr.py > "$out/column.json"
(cd ../../engine && ./gradlew :core:test :cli:test :core:javadoc :cli:javadoc)
```

[Independent solver](oracle/README.md) · [Dynamic 1D grid](column/COLUMN.md) · [3D recording study](adaptive/README.md) · [Pressure and resistance](mechanics/README.md) · [Previous Lipids X](../lipids-x/README.md) · [Future experiments](../../docs/ROADMAP.md)

Publication follows the [project licence](../../LICENSE), [third-party terms](../../THIRD_PARTY.md) and [credits](Credits.txt). AI-assisted research, development, diagrams and testing. Original papers and restricted measurement sources are excluded. See each experiment for provenance, qualifications and local assessment instructions.
