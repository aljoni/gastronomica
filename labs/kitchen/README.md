# The British Kitchen · Oven inspector

Open a pair of simulated oven histories independently of the renderer. From this research checkout, build with Java 21 and run the export with Python 3.9 or later. Use a fresh recording directory and output filename.

```sh
(cd engine && ./gradlew :cli:installDist)
java -cp "engine/cli/build/install/gastronomica/lib/*" org.gastronomica.cli.Main --kitchen pair oven-pair
python3 labs/kitchen/view.py oven-pair oven-comparison.html
```

For existing data, run just the Python line with the actual folder instead of `oven-pair`. On Windows, build from `engine` with `.\gradlew.bat :cli:installDist` and run the remaining lines at the checkout root. Open the resulting HTML locally in a browser with JavaScript enabled. The single file contains both numerical series and their original SHA-256 fingerprints. No third-party packages, server, network, Java runtime or GPU are required for inspection. This is a standalone research view. It does not change the installed Lab.

Select a field or table row. Drag the graph or use the arrow keys on the time slider. The detail control isolates 450–570 s. The upper graph shows both histories. The lower graph subtracts the control that stays closed during baking from the open-door run at the same bake second. The reported extreme is the first sample with the largest absolute difference in the visible window, with its sign preserved. Check units and axis scales when switching fields. Display precision does not imply physical accuracy.

## Input contract

`closed.csv` and `opened.csv` must contain the same kitchen clock and 1,201 observations from bake second 0 through 1200. Door and heater states describe the following interval. The intervention is open from 480 s up to, but excluding, 500 s. The reader checks headers, finite values, basic physical bounds, this schedule and equal pre-intervention histories. It never overwrites an existing export. A successful import does not verify the solver, replay or numerical convergence.

- The capacity-weighted mean and uppermost cell temperature describe distinct probes. The depth control allows shrinkage from water loss. The model cannot predict steam lift or collapse.
- Heater input and cumulative net enthalpy leaving by air turnover appear in kJ and include preheating and loading. Balance residuals remain in J and kg. Inspect the original CSVs for unrounded values.
- The curves join one-second observations. Shorter extrema may be missed. This comparison has no matched physical validation. Never use these results to assess food safety or suitability for consumption.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.

## Other research inspectors

The [offline runner](../../kitchen/README.md) generates all three inspectors. To rebuild the two liquid views from existing CSV recordings, use fresh output filenames.

~~~sh
python3 -B labs/kitchen/egg.py recordings/egg Egg.html
python3 -B labs/kitchen/seed.py recordings/haricot recordings/entry Haricot.html
~~~

The egg view records the state immediately before and after lift at 200 s. The open-pore profiles retain the white support below the yolk. Use the matched heat-only and pinned-film arms to test interpretation. The hydration view separates the effective whole-particle hypothesis from an additional outer resistance. Compare the earlier curve fit against the independent sample. These readouts consume records only. They do not modify installed applications, control live cookware or infer texture from a rendered frame.
