# Matter remembers

**Can a material regain its stiffness without regaining its shape?** Both blocks below start at 15 °C and receive the same heating and cooling. The left block can deform elastically. The right one can also change the local lengths at which its material is relaxed. After 50 simulated minutes every cell is within 0.001 °C of the starting temperature. The blocks differ in height by 1.40 mm on this grid.

[![Two synthetic blocks after cooling, showing equal local stiffness coefficients and different heights](plates/AtRest-7.png)](plates/AtRest-7.png)

**[Download the offline laboratory](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xiii/research/lipids-xiii/downloads/Matter-Remembers.zip)** · [Checksum](downloads/SHA256SUMS) · [Start here](lab/Start.txt) · [Equations and assumptions](Model.md) · [Numerical results](Verification.md) · [Experimental evidence](evidence/README.md)

These are **synthetic materials**. The guided base, rate of plastic flow, outlet and collector are specified parts of a controlled experiment. They do not predict what a pat of butter will do in a frying pan. There is no independent physical validation. This public instrument runs separately from Gastronomica Studio.

## Three experiments to try

Extract the kit. With a JDK 21 available, run `sh Explore.command` in that folder on macOS or Linux, or `Explore.cmd` on Windows. The launcher compiles local Java source. No network connection, external assets or Studio installation are required. Tested on Apple Silicon. Other desktop platforms await qualification.

1. **Recovery.** Open [AtRest.gexp](lab/AtRest.gexp) to calculate the pair above. Seek back to heating. Select **Axial set** and reduce the Y section to half. Click a cell. Positive p means a shorter local stress-free vertical dimension. Compare with the [finer, shorter run](lab/Memory.gexp) at 600 s. Its interior is still warm.
2. **The first pool.** Open [Outflow.gexp](lab/Outflow.gexp). The left block is sealed. On the right, gravity can feed liquid through a manifold into a lower tray. Use **Tray depth** and **Lower origin**. More material reaches the tray from the upper half in this experiment. The transport model calculates redistribution within the tray. It does not locate a natural opening in the block.
3. **Two decisions.** Open [Cooling.gexp](lab/Cooling.gexp). Save the original record, pause at 120 s, set **Then** to 25 °C and choose **Branch B here**. B continues from A's exact scientific state. A holds its original input. Use **Parent** to swap results. **Inputs** writes a new plan, **Save record** stores both histories, **CSV** exports the time series and **Cells** the current fields. Use new filenames.

Drag to orbit, Shift-drag to pan, scroll to zoom. Space toggles playback. Alt with arrows steps time or element. Select the axis and fraction kept to expose whole reference layers. Use **Guide** for controls. Playback speed affects viewing only.

[![A section of the heated material coloured by local axial set](plates/Memory-8.png)](plates/Memory-8.png)

The [mould comparison](mould/README.md) separates preparation from testing. Under this reversible phase law, varying cooling alone left no difference at matched conditions. A preparation involving mechanical work did leave evidence. The matched cylinders then required different holding forces.

[![A side outlet delivers the two source fractions to the receiving tray](plates/Outflow-6.png)](plates/Outflow-6.png)

The collector resolves one depth per horizontal cell. Colour reveals thin layers without increasing their height. The [gravity-current and contact-line study](film/README.md) shows why even a very good bulk radius can conceal a large local attribution error.

## Reproduce

Use this branch with JDK 21 and Python 3.9+ on a POSIX host. Allow a fresh directory, a 1 GiB Java heap and at least 150 MB working space for the ordinary run. The extended studies and optional movie need more time and space. No Gradle or display is needed for the research commands.

```sh
git clone --single-branch --branch research/lipids-xiii https://github.com/aljoni/gastronomica.git
cd gastronomica/research/lipids-xiii
out="$PWD/reproduction"
sh run.sh "$out"
```

[run.sh](run.sh) compiles Core and the instrument, checks the XII control, exercises rollback, continuation and corruption tests, runs the gravity-current suite through 192², the mould calculation and evidence checks, rebuilds and compares the source kit, generates all seven linked pairs, interrupts Cooling, restarts in a fresh process and compares with uninterrupted results. Python then [decodes all observations independently](oracle/decode.md). Finally it renders the three reference plates and checks [record and CSV hashes](results.sha256). Exact bytes refer to the tested Java 21 environment. Compression, math libraries, fonts and rasterisation can differ elsewhere. Report any mismatch and compare decoded quantities, solver versions, timing and residuals before drawing conclusions. Independent [matrix verification](oracle/README.md) additionally uses NumPy.

```sh
python3 -IB oracle/oracle.py "$out/snapshot.txt"
java -Xmx1g -cp "$out/classes" org.gastronomica.research.MemoryLab
```

To recalculate the [sensitivity table](endpoints.csv) from complete series, use a fresh output after run.sh. The longest part of this sweep is the fine mechanical mesh.

```sh
mkdir "$out/studies";for group in series long mesh time tray;do java -Xmx1g -Djava.awt.headless=true -cp "$out/classes" org.gastronomica.research.Histories "$out/studies/$group" "$group";done
python3 -IB summary.py "$out/studies" > "$out/endpoints.csv";cmp endpoints.csv "$out/endpoints.csv"
```

### Change an experiment

An input line contains MEM-1, comparison, elements per edge, number of recorded intervals, duration in seconds, decision index, initial input and second input. The decision takes effect **after** that index. MEMORY compares reversible with evolving reference. VALVE compares sealed with open. Both change temperature together. COOL and SEALED keep A unchanged and switch B, respectively with or without the tray. PRESS uses Pa on a 15 °C support. CYCLES alternates B by the specified number of intervals. Inputs are bounded to 10–55 °C or 0–80 Pa. n starts at 2. Memory estimates and geometry checks can reject a run. Changing the recording partition can also change internal step partitioning. Preserve the plan for exact reproduction.

```sh
echo 'MEM-1 COOL 4 180 360 60 55 25' > "$out/change.gexp"
java -Xmx1g -cp "$out/classes" org.gastronomica.research.MemoryRun "$out/change.gexp" "$out/alternative" 48
java -Xmx1g -cp "$out/classes" org.gastronomica.research.MemoryRun "$out/change.gexp" "$out/alternative"
```

The second process continues the journal. For another experiment choose another directory. Open the resulting record.gmem in the laboratory. Save full checkpoints for further research. Exported summary values cannot recover hidden state.

### Recreate the silent film

Open a matching sample recording, choose **Camera** and select its .mshot. **Inspect** restores numerical control. To render all three chapters from regenerated samples with FFmpeg, ffprobe and libx264 available, use

```sh
bash lab/movie.sh "$out/classes" "$out/Examples" lab "$out/Matter-Remembers.mp4"
```

[Memory](lab/Memory.mshot), [Outflow](lab/Outflow.mshot) and [AtRest](lab/AtRest.mshot) are **separate experiments** lasting 9, 10 and 8 presentation seconds. The edit restarts time between chapters. The file keys specify screen seconds, simulation seconds, yaw and elevation in degrees, zoom, field, axis, percent kept, side (0 A, 1 B, 2 both) and caption. Verify captions again after changes. Physical time maps linearly between keys. Hold the last completed record at 2, 2 or 10 simulated seconds spacing respectively. Camera and same-axis cut controls use smoothstep. Fields, captions and sides switch at keys. No temporal interpolation of matter. Frame times are i/60 for i from 0 through 1619. Camera interpolation can hold or reverse time without solving again.

The [renderer](lab/MemoryView.java) uses orthographic views, projected mesh faces, illustrative lighting for the specimen and a linear six-stop sRGB map from #392469 through #305e9b, #008d9b, #55b781 and #e4d363 to #fff4bf for diagnostics. End colours saturate outside the legend. The tray hides depths below 1 µm visually. Numerical exports retain them. Axial set shows 100p, contact is percent of initial basal area and withdrawn and retained liquid percentages refer to initial active mass. No displacement magnification, reconstructed bubbles or particle trajectories.

[Credits and AI assistance](Credits.txt) · [Evidence attribution](evidence/README.md) · [Long-term roadmap](../../docs/ROADMAP.md) · [Lipids XII](../lipids-xii/README.md)
