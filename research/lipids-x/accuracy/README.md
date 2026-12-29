# How small is enough?

Select the cheapest passing run from a finite menu. The target vector was frozen before running the grid search. This is retrospective mesh selection with dynamic cells **within** each run. It is specific to the analytical [Lipids IX reversal problem](../../lipids-ix/adaptive/README.md). There is no experimental flow measurement here.

## Run

Use the same C++17 conservative transfer kernel and exact rational reference in the previous study. From here use a new destination.

~~~sh
sh run.sh "$PWD/results"
python3 -IB repeat.py "$PWD/results"
# Optional larger sensitivity run with five more grids
sh run.sh "$PWD/extended" --large
~~~

Change [targets.json](targets.json) in a separate copy. Use distinct positive multiples of 512, keep 8192 and 16384 for the supplied tests. The work limit filters selection after a complete search. It does not cap the cost of running the search. No passing configuration gives a null choice. Use a fresh output path for each run. The default and extended paths use about 16 MiB each here. Before increasing the grid, allow at least 1 KiB per fine-equivalent position as a conservative planning estimate for a single process, plus interpreter and output space. Budget more if changing the implementation. The million-position cases run sequentially.

## Decision rule

Three advected origins and enthalpy pass a heater and reverse. At reversal the nested method retains solid and liquid attribution separately. There is no physical return transformation. Every 1/32 traversal, the adaptive mesh uses neighbouring bin ranges of either origins, enthalpy or both to select pitch 1, 2, 4 or 8 in 64 bins. This changes the number of active cells. It preserves bin origin masses and total enthalpy within the previous guards. Re-evaluating an equilibrium phase law after averaging can still shift apparent liquid during heating. The table records this as cumulative absolute projection change in mg. The inherited guard count records numerical fallback activity.

Compare **all 65 recorded times** with analytical integrals. Within each time sum absolute errors across 64 bins for each label and each label's liquid, also for energy. For temperature take mean absolute bin error. Track apparent A mass in a moving window where the true A mass is zero. Take the maximum across times and applicable labels for each metric, then divide by the specified target. Require all five ratios ≤1. The targets (0.5 mg, 0.15 mg, 0.001 J, 0.003 K, 0.0001 mg) are investigator choices to exercise different scales. The work proxy adds active updates and remap visits with equal weights. It does not predict seconds exactly.

## Results

* With dose 384 and 320 steps per leg the first passing uniform run used 16,384 cells. The [least-cost passing trial](choice.json) used origin-based adaptation at the same nominal pitch. 3,840–5,632 active cells, 192 splits, 188 merges and 3,799,424 counted visits versus 10,485,760, a 63.8% reduction. The worst ratio was 0.8500, set by 0.12750 mg of liquid attribution error. The first passing uniform calculation had about 49 times smaller temperature error, even though both were below the requested limit. A heat-only sensor failed even at 32,768.
* Applying the same choice at 352 steps and dose 350 gave a worst ratio of 0.89474. This is a changed synthetic test. It cannot guarantee any different intervention or all times between records. The calibration fold alone determines selection. Importantly, tag-only marking can miss a thermal front. Its success on this schedule is not a universal recommendation.
* At fixed joint pitch 8192 the worst ratios **increased** from 1.419 to 1.821, 2.044 and 2.567 for 160, 320, 640 and 1280 steps per leg. Repeated remapping and alignment affect the result. Smaller steps alone did not deliver a more accurate history.
* At joint pitch 1,048,576 the largest mesh actually contained 505,856 cells. The worst ratio fell to 0.01329. Changing pitch to 1,047,552 gave 0.01426. The first took 12.59 s at about 262 MiB peak resident memory. It answered how far numerical mixing falls without assuming exact grid alignment. Inspect [all metrics](accuracy.csv) and [single-process timings](resources.csv).
* Six new alternating M2 Max launches per policy, 256 simulated seconds each, yielded medians of 0.145 s adaptive and 0.368 s uniform including process launch and CSV capture. Each repeated its own output byte for byte. Numerical work and memory can be substantially reduced on this example. The cost of searching every candidate is extra.

The useful next experiment is to drive a local estimator from independent error indicators before the reference is known, reserve a budget for rejected steps and test under different source and heater trajectories. No general-purpose automatic accuracy guarantee follows from these results.
