# Offline film studies

Choose **Experiment → Film studies (offline)** in Lab 0.8.0. The reports open in a JavaScript-enabled browser using only local files. Pause before opening a study if you want the live workbench to stay at its current time. Changing the report time leaves the simulation untouched.

| Film | What to explore | How to recompute |
|---|---|---|
| The Science of Cooking | Five histories, including the dry and butter treatments. Step through both samples at a turn. | [Recorded worker commands](../../cinema/experiments.json) and [reproduction script](../../cinema/reproduce.py) |
| Fire and Ice | Compare a control with the two halves of a slab. Inspect the ice field and residual ice at the endpoint. | [Frozen study](../../fire/README.md) · `gastronomica --study fire new-folder` |
| Breaking Apart | Track one parcel, compare groups and inspect heating for three motion schedules. | [Mechanical experiments](../../stir/README.md) · `gastronomica --study mince new-folder` |
| The Art of Scrambling | Compare aggregation, contact, mass and individual trajectories. Connected groups are a proxy for curds. | [Mechanical experiments](../../stir/README.md) · `gastronomica --study egg new-folder` |

Each CLI command requires CLI 0.10.0 and its own new output directory. Use `gastronomica --study list` for available presets. These studies display recorded numerical observations. They do not add editable three-dimensional workbench models. A reproduced experiment confirms computation only. Predictions are experimental and cannot assess food safety or suitability for consumption.

**Breath of the Wok** has a separate [live diagnostic window](../wok/README.md) under **Experiment → Live wok (research)…**. See the [controlled trials](../../wok/README.md) for the precise film histories.

## Open without the desktop application

Run this command from the repository root with Python 3.10+ and the standard library.

```sh
python3 labs/studies/build.py offline
```

Open `offline/Cooking.html`, `Fire.html`, `Mince.html` or `Egg.html` in your browser. The last two link to the same `Stir.html` with different starting selections. Keep the five pages together. Packaged copies are in `studies` under the portable application directory or `Contents/Resources` inside the Mac app.

## Independently verify or regenerate

The three compressed JSON files contain only simulation data and associated report metadata. [The packager](build.py) reads the [cooking chart](cooking.html) and uses the actual [freezing](../../fire/graphs.py) and [mechanical](../../stir/view.py) presentation templates. The cooking chart retains selected columns at one-second intervals plus both sides of each intervention. Fire and Ice retains full scalar histories with sampled, quantised field slices. The mechanical report uses quantised map samples and recorded histories. Use the original experiment outputs for analysis.

From a clean checkout, use Bash, JDK 21 and Python 3.10+ to rerun the studies. This takes more time and disk space than opening an existing report. The scripts below use their default output locations.

```sh
python3 cinema/reproduce.py observations
bash fire/record.sh
python3 fire/graphs.py Fire.html
bash stir/record.sh
python3 stir/view.py stir/film/states Stir.html
python3 labs/studies/build.py --verify observations/observations.csv Fire.html Stir.html
```

The final command compares the serialised data byte for byte after decompressing the packaged copies. It reports SHA-256 values of uncompressed JSON so different zlib versions do not confound the check. Use `--capture` in place of `--verify` only when deliberately regenerating all three checked-in data sets after reviewing the scientific differences. Compression uses a zero timestamp and no source filename.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex.
