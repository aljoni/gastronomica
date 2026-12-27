# Reproduce the film experiments with Java 21

Gastronomica CLI 0.8.0 records the matched numerical experiments behind *Fire and Ice*, *Breaking Apart* and *The Art of Scrambling*. The commands below run the same [freezing panel recorder](../../fire/Trial.java) and [moving bed recorder](../../stir/Study.java) as the cinematic research scripts. They need no display, Metal, Python, recordings, music or network access once you have the CLI and Java 21. These are unvalidated research models. Never use the output to assess food safety or suitability for consumption.

## Start from a CLI distribution

Extract the CLI ZIP, keep `bin` and `lib` together, and work from the extracted directory that contains them. Give each command a **new directory**. The launcher creates missing parents. To read a small result first, run `bin/gastronomica --study egg egg-quick --summary`. This retains all CSV data and skips the larger binary fields. For the complete recordings, run these commands.

**macOS and Linux** · Run through `sh` if extraction did not retain the executable bit.

```sh
sh bin/gastronomica --study list
sh bin/gastronomica --study fire runs/fire
sh bin/gastronomica --study mince runs/mince
sh bin/gastronomica --study egg runs/egg
sh bin/gastronomica --study egg runs/egg-again --replay runs/egg
```

**Windows PowerShell**

```powershell
.\bin\gastronomica.bat --study list
.\bin\gastronomica.bat --study fire runs\fire
.\bin\gastronomica.bat --study mince runs\mince
.\bin\gastronomica.bat --study egg runs\egg
.\bin\gastronomica.bat --study egg runs\egg-again --replay runs\egg
```

**Building from source** · Keep the repository layout. From `engine/`, run `./gradlew :cli:installDist` or `.\gradlew.bat :cli:installDist` on Windows. The same commands then work inside `cli/build/install/gastronomica/`. The CLI compiles the two experiment files into its own JAR, alongside its adapter in the Java package `org.gastronomica`. The classpath supplies Core separately. The library has no dependency on that adapter or the film tools. For a manual Java build include both recorder sources when compiling the CLI.

## What to expect

| ID | Matched experiment | Files before manifest | Full / summary, approx. |
|---|---|---:|---:|
| [fire](../../fire/README.md) | 296.8 g, 28 mm slab. Both halves at 4 °C versus right half at −18 °C. Plate 220 °C, turn at 240 s, remove at 480 s, stop at 780 s. | 5 / 3 | 154 / 2 MiB |
| [mince](../../stir/Findings.md#mince--318-s) | 150 g at 8 °C. Plate 170 °C, compare three blade schedules at 318 s. | 15 / 9 | 229 / 16 MiB |
| [egg](../../stir/Findings.md) | 100 g at 8 °C. Plate 125 °C, compare three blade schedules at 120 s and extend to 240 s. | 15 / 9 | 171 / 11 MiB |

For **fire**, read `control.csv` and `split.csv`. At `t=0` in the split case, the column `R_iceG` gives approximately 83.15 g. At 780 s, about 2.62 g remains even though the material right half's mean mid-depth reading exceeds zero. The same schedule without a cold start leaves no ice. The initial temperature field is an idealised input. See the [phase relation and temperature limits](../../fire/Cold-evidence.md).

For **mince** and **egg**, read the CSVs ending in `-still.csv`, `-pulse.csv` and `-often.csv`. The configurations use seed 19383, 187 persistent parcels and six cells through depth. The latter two runs start a sweep at 4 s and repeat at 24 s or 4 s intervals. In each main CSV, `t` is elapsed simulation time in seconds. The cooking clock runs independently of the edit.

- At 318 s, `mince-still.csv` and `mince-often.csv` give approximately 130.73 and 126.95 g under `massG`. Their mean temperature difference changes sign on depth refinement. Predicted `poolFatG` is only about 0.31 g. The published comparison used a different heating and drainage protocol and found much larger fat losses.
- At 120 s, `egg-still.csv` and `egg-often.csv` give `coagulated` near 0.246 and 0.164. At the secondary endpoint of 240 s, the order reverses to about 0.645 and 0.770. These are fractions of protein. A connected group need not be a solid curd. See the [mechanical model](../../stir/Mechanics.md) for the uncalibrated contact, fracture and gel approximations.

## Verify a run

```text
gastronomica --study fire|egg|mince OUTPUT [--summary] [--replay PREVIOUS]
```

Use `--replay` last. The blade studies read each earlier `-tool.csv` at 50 Hz and re-solve the thermochemistry from the initial specimen. The fire study repeats the prescribed thermal history. Both compare every requested output byte against the corresponding file in `PREVIOUS`. A full replay requires full inputs. To compare just the summary files of a full or summary run, use `--summary --replay PREVIOUS`. The command emits errors on standard error, returns nonzero on failure and leaves any partial results for diagnosis. A successful recording writes `SHA256SUMS` last. Do not point the command at an existing directory.

The manifest records SHA-256 for the generated data, in filename order. Verify against these reference manifests for the full nominal experiments, independent of the local repeat.

- [Fire and Ice](../../docs/expected/fire.sha256) · [Breaking Apart](../../docs/expected/mince.sha256) · [The Art of Scrambling](../../docs/expected/egg.sha256)

With a source checkout, start at the repository root and replace `RUN` below with your actual output directory. A successful comparison prints nothing.

```sh
cmp docs/expected/egg.sha256 RUN/SHA256SUMS
```

```powershell
Compare-Object (Get-Content docs\expected\egg.sha256) (Get-Content RUN\SHA256SUMS)
```

For a summary recording, compare only the reference lines without `.f32`. Files use UTF-8 with LF line endings or little-endian IEEE 754 binary32 fields. Preserve the original bytes when moving files between systems. Opening and saving the CSVs in a spreadsheet may change them. When hashes differ, compare filenames, JDK, architecture, the first differing row and residuals. A digest verifies a particular byte sequence. Reproduction on another runtime can be sensitive to floating-point differences. Numerical agreement alone does not validate real food behaviour.

## Inspect the full fields

The [fire reader](../../fire/README.md#read-the-evidence) documents the spatial field axes. The [stirring guide](../../stir/README.md) covers both motion experiments, including group, trajectory and depth records. The full sensitivity sets require the additional source commands in those guides. Neither sensitivity variants nor film rendering are needed for the primary CLI runs.

The optional offline viewers use Python 3 from the repository root. If the example output directories live under `runs/` there, the commands below generate both HTML pages. The stirring viewer expects all six recordings in a single directory. The staging step needs an extra 400 MiB of free space and creates a fresh folder.

```sh
python3 fire/graphs.py runs/fire.html --states runs/fire
python3 -c "from pathlib import Path; from shutil import copyfile; d=Path('runs/matched'); d.mkdir(); [copyfile(p,d/p.name) for n in ('egg','mince') for p in (d.parent/n).glob(n+'-*') if p.suffix in ('.csv','.f32')]"
python3 stir/view.py runs/matched runs/stirring.html
```

Use `python` in place of `python3` where appropriate. Open the resulting HTML files in a browser. The viewers sample the numerical records for display. Quantitative checks should use the complete CSV and binary data.
