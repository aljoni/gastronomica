# Breath of the Wok

A 36 cm steel shell, two ways of distributing heat and 91 pieces that can slide, pile up and lose contact. Watch the same material through every movement. An experiment prescribes what the burner, utensil and vessel do. Each parcel carries its own thermal and chemical history.

**Local research branch.** The released Lab 0.6.0 and Java 0.8.0 packages predate this work. The local builds retain the base version numbers. Identify them by commit and digest. No production release is implied.

[Results and charts](expected/README.md) · [Physics and references](Model.md) · [Contact solver](Motion.md) · [Live research window](../labs/wok/README.md) · [Film workflow](film/Production.md)

![Four equal-load experiments, temperature, losses and support](expected/motion.svg)

### Replay one trial

Run from the root of this source tree with JDK 21 on PATH. No graphics, recording downloads, Gradle or audio are needed. Start with an unused directory.

```sh
bash wok/build.sh /tmp/wok-example/classes
java -Xmx512m -cp /tmp/wok-example/classes org.gastronomica.Trial toss /tmp/wok-example/run
java -Xmx512m -cp /tmp/wok-example/classes org.gastronomica.Trial toss /tmp/wok-example/replay /tmp/wok-example/run
```

The second invocation reads the first action file, simulates from the initial state and checks every output byte. Physical predictive accuracy is unknown. **Do not use this research for food safety or suitability for consumption.**

### Reproduce the complete experiment

Use Bash, JDK 21 and Python 3.10+ with NumPy. Choose a fresh destination with at least 5 GB of space. These commands include the excluded flat stress test.

```sh
bash wok/run.sh /tmp/wok-study
python3 wok/analyse.py /tmp/wok-study/states /tmp/wok-study/results --replay /tmp/wok-study/replay
(cd engine && ./gradlew build :cli:installDist)
python3 labs/wok/run.py --test
python3 labs/wok/run.py
```

[run.sh](run.sh) checks all 48 files against [reference digests](expected/inputs.sha256) and repeats four matched treatments at two time steps. [Sensitivity.java](Sensitivity.java) independently evaluates the coating at every thermal update. [analyse.py](analyse.py) reconstructs ledger, geometry and timing checks. Its optional `--pilot` input adds the historical failure comparison only. With no pilot data the current science and film inputs are fully reproducible. See the [paired results](expected/refinement.csv). The exact-hash reference uses Apple Silicon and JDK 21. Investigate any differences before using outputs from another toolchain. A byte comparison is deliberately strict.

### What is prescribed?

[Trial.java](Trial.java) defines the entire command schedule. Initial temperature is 22 °C in the steel. The absorbed input is 1,650 W until 86 s, then 950 W. At 86 s, add 12 g oil at 22 °C except in `dry`. At 90 s, insert the 184.203 g assembly at 8 °C. Stop at 270 s. The camera sometimes slows or skips physical time. All four motion controls start with the same seeded placement.

| Run key | Change from the repeated blade and vessel treatment |
|---|---|
| `toss` | Both. Sweep from 93 s, rock from 96 s, repeat each every six seconds |
| `still` | Gravity and contacts only |
| `stir` | Sweep only |
| `only` | Vessel motion only |
| `centre` | Central input, stop at 60 s empty. Compare to ring heating at the same instant |
| `dry` | Omit the oil, keep friction fixed |
| `fine` | 18 × 32 steel cells, up from 12 × 24 |
| `depth` | Twelve depth cells in each parcel, up from six |
| `time` | 120 Hz thermal, 600 Hz mechanical, retain 60 Hz recordings |
| `friction` | Raise the shared friction coefficient from 0.25 to 0.40 |
| `plane` | Stationary horizontal surface, compare with `still` |
| `flat` | Moving flat surface. The rim guard dominates. Exclude from open-pan inference |

At each recorded tick apply insertion and coating events, write the state, then advance under that tick's command. The final tick has no following interval. `powerW` in a snapshot refers to the preceding interval. Zeroes before loading stand for missing food. For each run, `-actions.csv` holds commands, `.csv` holds observations including prescribed pose and tool positions, `-parcels.csv` carries per-ID cumulative totals each second, and `.f32` carries the 60 Hz [binary field layout](film/Scene.md). The live window records actions in memory. Use these files for persistent study histories.

### How much changes under refinement?

In the base step comparison, motion cut mean contact from 115.79 to 76.70 seconds and reduced net mass loss from 8.70 to 4.89 g. Halving both steps gave 124.96 to 81.57 seconds and 9.02 to 4.79 g. The mean temperature difference between these two treatments was +2.40 °C and +2.05 °C respectively. The combined trajectory changed from 139 to 231 face changes. A stable film-depth update and a closed ledger do not establish convergence of the food motion. These outcomes describe one seeded assembly. The visible colour and the two most extreme histories cannot establish aroma, doneness or a preferred technique.

Conceived and directed by Alex Nicholson. Developed and produced with substantial assistance from ChatGPT and OpenAI Codex.
