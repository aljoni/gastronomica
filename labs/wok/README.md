# Breath of the Wok · Live research window

Lab 0.7.0 includes a separate interactive scientific workbench. In Lab, choose **Experiment → Live wok (research)…**. On macOS this command is also in the header’s ellipsis menu. Pause your old session first if you want its clock to remain still. Closing the research window discards its local session. The installed 0.6.0 release does not contain this tool.

You can also launch just this window from the repository root. Use a graphical desktop, Python 3.9+ and a **JDK 21** with `javac` on PATH or set `JAVA_HOME` to the JDK. On Windows substitute `py -3` for `python3`.

```sh
python3 labs/wok/run.py
```

This command builds from the current Java sources into a temporary folder. It needs no downloaded movies, Python packages, Metal, OpenGL or Gradle cache. The [macOS build](../macos/docs/Build.md) includes the panel in its own JAR and adds Java’s desktop module to the private runtime for `WokExperiment`. A [desktop build](../desktop/README.md) includes the shared sources in its Lab JAR. The original Lab worker, experiment format and retained pan and oven sessions are independent of this window.

## Try a short comparison

1. Start with the paused empty wok at 180 °C under the ring profile. Select 1,800 W and step twice with **+1 s**. The input is absorbed heat per second, independent of the measured steel temperature. Try **Off** to follow cooling.
2. Choose **12 g**, click **Add oil**, step another second and inspect the film map. Hover over a cell to read its temperature and coating thickness. You can put in the sample dry by skipping this charge. There is one optional charge before insertion.
3. **Insert sample** starts all 91 parcels at the same instant. Click any parcel or use the left and right arrows to follow a persistent ID. The trace retains up to 12 simulated seconds of display samples.
4. Select **Stir** or press **S**. Advance through one three-second cycle with **+1 s** three times. Select **Toss** or press **T** and inspect **Elevation** and **Contact**. Use the period key for a single 1/60 s step or Space to play or pause. Each press requests one cycle, including settling time. The action starts when the clock advances. You can pause during a motion. To avoid discontinuities you must finish the cycle before choosing another action.
5. Pause and choose **Verify replay**. A new solver executes the recorded input sequence in memory. The check compares final statistics, all parcel and steel arrays and the action clock exactly. It leaves the original state in place. To compare a flat control or centre heating use **New session…**, keeping all other settings and step counts unchanged. Reset starts clean with the selected geometry, profile and starting temperature.
6. The shell calculation has a limited temperature range. A cold load in a very cool vessel can cross the lower boundary. Excessive power can also stop a run. Hover over the stop message to see the solver error, then reset and test more moderate settings. The window does not extrapolate past a model failure.

## Reading a projection

| Field | Interpretation |
|---|---|
| Material | Two pepper colours share one composition. Colour identifies a group and remains constant when the parcel heats. |
| Steel °C and Oil film | Local finite-volume steel temperature or co-thermal coating depth in the vessel frame. The film colour saturates at 0.5 mm. Use the pointer for the numerical value. The rings are distance guides. |
| Food °C | Parcel mean. The selected probe distinguishes the currently down-facing and up-facing cells. The face traces can exchange sides when a parcel turns. |
| Contact | Steel marks direct contact under the solver’s local boundary law. Lifted means carried by the implement. Flight denotes an unsupported component. Stack denotes indirect support through neighbouring parcels. Percentages count parcels, independently of area. |
| Elevation | All parcel centres projected along z in the laboratory frame, including rigid vessel translation and pitch. The reference curve shows the central vessel meridian. A parcel away from that plane can project above the curve while still in contact. The marker size in this view is illustrative. |
| Water and Browning | The parcel’s water mass fraction and the upper cell’s modelled browning indicator. Neither describes flavour or aroma. |

Other than elevation, the maps are overhead projections in moving vessel coordinates. Circular markers show the nominal contact proxies. Overlap is possible, especially in piles. The pale outline and white line follow the selected row. The translucent tool rectangle is the prescribed blade’s projected footprint. The probe’s path length is the model’s cumulative vessel-relative three-dimensional travel. The displayed line joins recent projections only. The input clock always advances at 60 solver calls per simulated second. A slow computer can reduce real-time playback speed, and accelerated play can omit display samples. Neither changes the numerical time step.

The shared Swing/Java2D window is a diagnostic tool. The main Lab’s natural Metal and OpenGL views keep their previous capabilities. The wok’s native cinematic imagery and procedural sound are separate, offline products. Live controls do not implement interactive camera work, arbitrary blade drawing, audio, experiment-file import or export. Use the controlled research scripts for archived recordings and full-resolution comparisons. The live replay journal lasts only until reset or close.

## macOS package

Lab 0.8.0 uses the project’s standard application identifier and a versioned application filename. The Homebrew JDK can depend on an existing Homebrew installation for `java.desktop`. For a self-contained package, use the matching Apple Silicon Temurin JDK listed in [the runtime notice](Runtime.txt), verify the digest and point `JAVA_HOME` at the extracted `Contents/Home`. Build in a separate checkout.

```sh
(cd labs/macos && ./build.sh --source)
bash labs/wok/package-mac.sh /tmp/Gastronomica-Lab-0.8.0-macos-arm64.zip
```

Supply a new output path. The packaging script checks the application identifier and version, Core and CLI digests, runtime version, signature and dynamic library references. It transfers the signed contents without extra Finder metadata and keeps relative licence links. Verify the checksum, then extract in a separate local folder with Finder and open **Gastronomica Lab 0.8.0.app**. To remove it, quit all Lab windows and remove that extracted folder after saving any experiments you wish to keep elsewhere. The app is signed ad hoc without Developer ID or notarisation. Keep normal macOS protections enabled. Do not install over an earlier release. For a launch check, run the extracted app’s `Contents/MacOS/Lab` executable with `--wok-smoke`. It opens both native and research windows, verifies the loaded observation and exits. Use `--wok` to start with both windows visible for exploration. The [lasagne panel](../lasagne/README.md) has analogous `--layers-check` and `--layers` modes.

## Checks

```sh
python3 labs/wok/run.py --test
```

The headless test drives the same controls and Core, paints each mode, checks parcel selection and time isolation, repeats the motion history, and switches to a flat cooling control. Both Lab test scripts include this exercise when built with the research engine. Headless tests do not establish GPU, sound or display compatibility.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex. Experimental software. No food safety or consumption assessment.
