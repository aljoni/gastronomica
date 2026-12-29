# Reproduce the calculation

Run from this directory in a local copy. Use a POSIX shell, JDK 21, Python 3.9 or later and the standard library. Keep Python assertions enabled. Use fresh output paths, preferably on a working drive. All scientific and inspection runs below work offline. Use a complete clone or branch ZIP, including the XX receiver comparator.

## The registered programme

    sh run.sh ./Trial
    sh run.sh ./Complete full

The first command compiles the two Core classes and headless drivers, computes the controls, analytical slab, independent six-layer comparison, matched strokes, filter and receiver trials, exercises fresh processes, regenerates the literature arithmetic, renders two diagrams and writes Inspect.html. The second adds finer and alternative constitutive runs, a third diagram and comparison against the archived full assessment. Each requires a new directory. No previously calculated results are used to drive a trajectory.

The tests require the committed reference inputs. They check selected files byte for byte and compare hashes of the large records. The new inspector contains the numerical data it needs. To verify separately run the following from this directory.

    python3 -IB verify.py ./Complete
    python3 -IB match.py ./Complete
    python3 -IB inspector.py ./Complete ./Copy.html
    cmp ./Copy.html ./Complete/Inspect.html
    python3 -IB test-page.py ./Copy.html ./BrowserCheck.html

The last command creates a **separate** browser exercise. Load it in a browser with JavaScript enabled. A passing title begins with PASS browser and reports viewport and document widths. Inspect.html is the unmodified study instrument. Do not treat browser timing as simulation timing. If a different toolchain produces a byte difference, preserve it. Inspect the numerical comparisons and software versions before claiming equivalence.

## Where to look

* [Cases.csv](Cases.csv) records the interventions. Row one after the header drives the refinement and continuation studies. The [Core code](../../engine/core/src/main/java/org/gastronomica/ConfinedBed.java) uses material inputs, independent of the display name. [BedStudy](BedStudy.java) supplies geometry, thermostat conductance, start temperature and recorded observation times. N is a count and hz is steps per simulated second. Infinity selects a purely elastic frame. Labels in the packaged reader describe the committed cases.
* history.csv records whole-second totals. layers.csv stores layer states every 10 s plus switch probes at 181 and 541 s, with a sparse schedule for sweeps. The [samples](reference/samples.csv) contain 15 requested times for completed plans. Recorded loads and boundary conditions at nonzero t refer to the last interval. At zero the bath column names the upcoming command. The chart marks the boundary inactive. Face rates are last-step averages. First delivery time is the end of the first positive step. A first_s value of −1 means none. Final temperatures are means weighted by initial layer volume. Positive outlet volume is from the base. Base layer index is zero.
* See [checks](reference/checks.csv), [failures](reference/refused.csv), [step response](reference/slab.csv), [filter](reference/filter.csv), [strokes](reference/timing.csv), [numerical scores](reference/assessment.txt), [independent states](oracle/oracle.csv) and [receiver trials](receiver/Results.csv). Refused programmes retain a partial checkpoint and exact rejected interval. Their main charts end at the last shared complete profile.
* A custom experiment should use a separate copy. Add a unique 20-field row in Cases.csv, keep Reference first and run only the driver with a new directory. For instance copy the Reference row as HalfLoad and change load_Pa to 2000. Run the following commands. Inspect the resulting histories directly. A custom case needs its own analysis and updated visual labels. The fixed-reference comparison is expected to fail on changed data.

    sh study.sh ./Variant
    grep '^HalfLoad,' ./Variant/samples.csv

## Earlier controls and development failures

From the complete repository root with JDK 21, the project’s existing Gradle cache, pinned build inputs and the historical prerequisites, choose a fresh output root and run the following.

    root=$(mktemp -d)
    sh research/lipids-xx/run.sh "$root/xx" full
    sh research/lipids-xix/run.sh "$root/xix" extended
    sh research/lipids-xix/release/reproduce.sh "$root/pan" all
    (cd engine && ./gradlew --offline --no-daemon clean build :cli:installDist)
    python3 -IB tools/check.py

To reproduce the [rejected preliminary experiments](failure/Before.txt), use an empty temporary directory in a restored repository. The original solver body comes from the included preliminary snapshot. The driver retains its original input meaning. Do not use this version for subsequent science.

    tmp=$(mktemp -d)
    dir=research/lipids-xxi
    cp "$dir/failure/ConfinedBed.java.txt" "$tmp/ConfinedBed.java"
    javac --release 21 -d "$tmp" "$tmp/ConfinedBed.java" "$dir/BedStudy.java" "$dir"/failure/*.java
    java -cp "$tmp" org.gastronomica.Stress "$dir/Cases.csv" > "$tmp/Before.txt"
    java -cp "$tmp" Probe >> "$tmp/Before.txt"
    java -cp "$tmp" DryRefine >> "$tmp/Before.txt"
    cmp "$dir/failure/Before.txt" "$tmp/Before.txt"

## Platform and cost

Apple Silicon M2 Max, macOS, OpenJDK 21.0.13.1. Offline assessment also matched with the second local Python interpreter. Timings include separate shell invocations and compilation. The main stage took 7.78 s, supplementary comparisons 6.68 s, finer tests 36.49 s. Reported maximum resident sizes were 785760256, 149667840 and 642383872 bytes, respectively. These are process measurements from the host time utility, not a sum across concurrent children. The 256-layer reference alone took 16.63 s for 720 simulated seconds at 2048 steps/s. This excludes graphics and end-to-end packaging. The complete numerical output with classes, inspection page and diagnostics occupies roughly 19 MiB. The 16-layer scientific state is 1565 bytes. Explicit diffusion generally requires a step proportional to the square of the grid spacing. The largest run is a test point, not an architectural limit.
