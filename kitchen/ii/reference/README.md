# British Kitchen · numerical references

These are calculated values for the [integrated protocol](../Integrated.java) and three component studies. The accepted [Phase I source](https://github.com/aljoni/gastronomica/tree/e38eed14ae3706c0ec52f0f7c05e0523be84fe63/kitchen) remains in this branch's ancestry. The [Phase II computational checkpoint](https://github.com/aljoni/gastronomica/tree/a569cdb210867d480e32ad21d2ebfda9ce39c59a/kitchen/ii) precedes the addition of this public index and compact evidence.

## Check a reconstruction

From the repository root, use a new destination with JDK 21 and Python 3.9+ installed.

~~~sh
python3 -B kitchen/ii/run.py ../kitchen-run
python3 -B kitchen/ii/compare.py ../kitchen-run
~~~

The [published SHA256SUMS](SHA256SUMS) describes **the 52 outputs inside a newly generated run**, including the offline inspectors, checkpoint images and complete numerical traces. The [Phase I digests](../reference.sha256) describe the 338 precursor files that the runner independently checks. Neither manifest describes the Git working tree. Byte identity was tested on Apple Silicon with OpenJDK 21.0.13.1 and CPython 3.9.6. If another toolchain gives a different digest, inspect the differences before drawing conclusions. The checker never refreshes the expected values.

## Read the evidence

* [Sampled trajectories](samples.csv) contain selected columns and intervention times from all four runs. The independent time refinement begins at the start of the soak. The open and held cases branch from the same saved state 400 seconds after oven admission. Blanks mean no active reading. Time is in seconds from admission, centre_X in kg water per kg initial dry solids. See the [model and balance conventions](../README.md).
* [Event ledger](world/reference/closed-events.csv) and [owner records](world/reference/closed-owners.csv) describe the uninterrupted reference arm. The [independent audit](world/audit.txt) reports signed discrepancies, rest periods, transfer states, step sensitivity and account reconstruction across all four runs.
* [Door comparisons](batter/doors.csv) use prescribed Phase I oven histories. [Separate tests](../batter/README.md) identify unresolved gas retention and mechanical failure.
* [Ice contact](phase/timing.csv), [step refinement](phase/convergence.csv) and [partitioned fat controls](phase/partition.csv) distinguish computed equilibrium from rate uncertainty. [Interface limits](../phase/README.md) exclude direct butter or ice addition into the suspension.
* [Seed errors](seed/scores.csv) preserve out-of-sample disagreement. [Similarity controls](seed/similarity.csv) test identifiability. Read the [measurement provenance and limitations](../seed/README.md) before comparing models. The selected coat hypothesis transfers poorly. The passive acid marker provides no measure of hardness.

## Verification record

The recovered computation passed 359 Core and 64 CLI Java cases with no omissions, including all 393 Phase I cases. The independent run restored inside the experiment at 400, 780 and 980 seconds and checked complete continuation bytes. The installed CLI reached the identical final file from the beginning and from all three snapshots. The earlier 22 historical digests, Fire and Ice, both mechanical studies, the three wok controls and the 19-file lasagne replay also matched. All four offline viewers were checked locally. These results establish reproducibility on the stated host. No new cross-platform package qualification, predictive food validation or food safety assessment is implied.
