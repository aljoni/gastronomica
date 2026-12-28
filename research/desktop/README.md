# Explore the Lipids III and IV experiments on the desktop

Two independent Swing viewers run locally. **III** computes the selected benchmark in memory. **IV** replays the verified spatial records. Both show conditional predictions for fixed model materials. There is no independent physical validation or food safety assessment.

## Build and open

Run these commands at the repository root with JDK 21 on PATH and a POSIX shell. The build uses only the supplied source and JDK. It creates a **new** directory. Keep the same shell for the following commands.

~~~sh
work=$(mktemp -d)
sh research/desktop/build.sh "$work/build"
java -Xmx768m -jar "$work/build/Lipids-III.jar"
~~~

Close the window to return to the shell. For IV, use a verified IV **Study** directory. If needed, reproduce it first with a complete Git clone and the [research prerequisites](../lipids-iv/README.md). The reproduction step writes the scientific output once. It can take appreciably longer than opening a viewer.

~~~sh
sh research/replay.sh IV "$work/IV"
java -Xmx512m -jar "$work/build/Lipids-IV.jar" "$work/IV/Study"
~~~

Reuse an earlier Study by skipping the replay command and substituting its path above. Supply `network.csv.gz`, `network-totals.csv` and `film.csv` together in that directory. The viewer checks the SHA-256 of each uncompressed record against embedded reference values. It also checks the schema, sample coverage, finite values and balances. A byte difference, even from changing a number's formatting, can cause refusal. Use the verified records rather than editing the checks.

These windows work independently of any installed application. The build copies the project licence, notice and attribution file beside the JARs. Preserve those files with redistributions. The JDK, fonts and generated observations are external to the build.

## Try Lipids III

1. Choose **marbled** and change the **Y plane**. Each front square is an XZ section through a 10 mm cell of a 12 × 8 × 8 block. Click it to read its local temperature, lipid inventory and delivery. Compare with **cap** or **base**.
2. Select **Crystalline lipid**, **Retained liquid**, **Mobile oil** or **Delivered oil**. Each source has an independent assumed drain. A large liquid inventory does not imply that it has reached the collector.
3. Click the chart or drag the clock to seek. **Play** advances through minute samples from a two-second integration. Display speed is independent of computation. See the [III model and boundaries](../lipids-iii/Spatial.md).

## Try Lipids IV

1. Compare **marbled** with **blocked** at 60, 90 and 120 min. The latter reduces West outlet conductance to 2% during the second hour. Choose a field and click a front square to inspect both specimens at the same position. Change **Slice** to expose other planes. **History** can show a local quantity or an overall trace. The displayed difference uses B minus A before rounding.
2. Pressure is gauge pressure. A signed face flow is positive towards the positive-axis neighbour. It describes the last numerical step, with no preceding flux at time zero. The fixed 12 × 8 × 8 specimen starts at 55 °C with lipid assumed liquid. See the [IV network assumptions](../lipids-iv/Network.md).
3. **West** and **East** show cumulative delivery by cell of origin. The percentage uses total oil delivered through the selected outlet. A cell's present contents can differ from its original material.
4. **Receiving tray** always follows the marbled reference. Each minute's deliveries enter a separate 12 × 8 depth-averaged calculation with 20 mm cells and an initial 0.15 mm oil film. Select a patch to see source fractions of the current local mass, including starter oil. The tray pools sources by outlet and composition class. Individual trajectories and feedback to the specimen are unavailable. See the [tray model](../lipids-iv/Pan.md).
5. Seek or step by minute. At 12× the playback cursor traverses one simulated minute in five seconds. The displayed sample holds the last completed minute. The viewer does not interpolate physical fields between records.

## Check without a graphical session

With the build and IV run above, supply the verified III Study too. Skip the first line when reusing an earlier III reproduction. The last argument must be a fresh directory.

~~~sh
sh research/replay.sh III "$work/III"
sh research/desktop/check.sh "$work/build" "$work/III/Study" "$work/IV/Study" "$work/checks"
~~~

The III check compares 20 numeric fields per minute across 10 fixtures against `histories.csv` using exact equality of parsed doubles. The IV check loads 556,032 voxel records, 724 summary rows and 17,376 tray records. Its accounting tolerance is 0.0001 mg for decimal serialisation. Both checks exercise Swing controls and write component images. They do not establish native window behaviour on every platform or physical accuracy.
