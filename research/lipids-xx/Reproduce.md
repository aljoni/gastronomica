# Run Lipids XX offline

> **Correction · 30 December 2026** — Only the reader entry changed in the [original output manifest](https://github.com/aljoni/gastronomica/blob/70b03454189b5aa9bfc598d3ea28ddb39cdfe367/research/lipids-xx/reference/outputs.sha256). Numerical targets are unchanged. [Original wording](https://github.com/aljoni/gastronomica/blob/70b03454189b5aa9bfc598d3ea28ddb39cdfe367/research/lipids-xx/Reproduce.md) · [GS-2026-002](https://github.com/aljoni/gastronomica/blob/main/docs/ERRATA.md#gs-2026-002)

Use a clone of this research branch. From its root enter **research/lipids-xx**. Use a JDK 21, a POSIX shell, Python 3.9+ with its standard library and shasum. Use fresh output paths, on a volume with enough free space. The commands assume a new path under the current directory. Substitute an absolute path for an external scratch area.

~~~sh
sh run.sh "$PWD/quick-check"
sh run.sh "$PWD/full-check" full
sh run.sh "$PWD/extended-check" full fine
~~~

Choose one. The quick run rebuilds the dense column, selection and receiver studies, verifies the numerical references, regenerates the plots, checks the recorded bounds and writes **dense/Inspect.html**. Open that file locally. No server or network needed. The plots appear under **figures**. The full run additionally regenerates the four original journals, invokes the independent binary reader and replays the body and coupling sweep through 8³. The last command also repeats the 10³ Direct extension. The largest run can take many minutes. Allow roughly 150 MB working space and a JVM heap up to 1 GiB for the full path. Neither Studio nor any graphics runtime is required for numerical work.

For a custom experiment, use a disposable copy. Change a numeric setting in Cases.csv and run the following from the same directory.

~~~sh
sh column.sh "$PWD/custom"
~~~

The experiments named in the inspector have reference-specific labels. Keep them unchanged. To add a case, copy a case row with a new alphanumeric identifier, retain the same column order and change a supported input. Compare **history.csv**, **cells.csv** and **endpoints.csv** directly. The page recognises the reference cases. To add a named view also supply the corresponding label in inspector.html.in. The material constants and area are in Study.java. Use a sufficiently small timestep. The calculation refuses to advance when the current heat-capacity bound fails. Never replace reference output to pass a comparison.

* [Cases](Cases.csv) uses s, °C, g, kg/m³, W/(m² K), steps/s and fractional removal per second. The bath is hot until off_s, cold from off_s until return_s and hot again until 720 s. Times name step boundaries. The standard case is 32 layers. The eight-layer metered case is the independent numerical reference. All histories have an unheated top.
* Output **cells.csv** has 0-based layer index i, centre temperature, cumulative withdrawal w, conversion coordinate f, H in J and thickness in metres. Qbath_J and Qout_J on those rows are repeated *whole-column* totals. Qbath_J is cumulative net heat from the bath. The historical name Qout_J denotes cumulative enthalpy carried by withdrawn liquid (collected_J in history.csv), in joules. Do not sum those across layers. **history.csv** contains one-second observations for the 18 named cases. **endpoints.csv** additionally includes the refinement cases. Liquid fraction with zero convertible share uses a zero reporting convention. **selection.csv** contains the independent holds. **ledger.csv** reports sampled maxima.
* For the inspector regression, run **python3 -IB test-page.py quick-check/dense/Inspect.html quick-check/Smoke.html** and open the resulting fixture in a browser with local scripts enabled. The tab title changes to **PASS 98 selections** after the checks. Inspect the production page separately. Both pages work offline.
* [Raw reproducibility targets](reference/outputs.sha256) are intentionally strict for this environment. A difference on another VM or runtime requires investigation, including a numerical comparison with [the tolerances](Criteria.md). The internal checks use no relaxation to obtain cross-machine byte equality. CSV line endings must be retained.
* In the full checkout, run **python3 -IB tools/check.py** from the root. Use a populated Gradle cache and JDK 21 in **engine** for **./gradlew --offline --no-daemon clean build :cli:installDist**. Historical scripts from root are **sh research/lipids-xix/run.sh /fresh/output extended** and **sh research/lipids-xix/release/reproduce.sh /another/fresh/output all**. For a fresh online build omit **--offline** to obtain the pinned build dependencies.
* Identify the edition with **git rev-parse HEAD**. Record this revision, toolchain, inputs and any differences. Work in a copy to preserve original files.

[Report](README.md) · [Checks and exceptions](Verification.md) · [Mathematics](Model.md)
