# Lipids I–VII · Research library

## [Lipids VII · Can the outlet mimic the material?](lipids-vii/README.md)

Change the valve on a deformable column, test a weak tracer connection and inspect 3D warm specimens at the same central temperature. These are computational experiments. Physical validation remains open. [Measurements](lipids-vii/evidence/README.md) · [Resolution limits](lipids-vii/Resolution.md) · [Verification](lipids-vii/Qualification.md)

[Four offline inspectors · ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/8182718c187b02aafc3b7e49e6e5df2518f8af9d/research/lipids-vii/downloads/Lipids-VII.zip) · [Branch Lab source · ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/8182718c187b02aafc3b7e49e6e5df2518f8af9d/research/lipids-vii/downloads/Column-Lab-Source.zip) · [SHA-256](https://raw.githubusercontent.com/aljoni/gastronomica/8182718c187b02aafc3b7e49e6e5df2518f8af9d/research/lipids-vii/downloads/SHA256SUMS)

Extract the reader ZIP and open **Start.html**. To change the outlet and compute a new history, use the separate source kit with Python 3.9+ and a JDK 21.

## Lipids I–VI · From melting to transport

**Where did the liquid in the collector come from?** We can conserve every gram and still infer an unreliable source. In [the marked-region test](lipids-vi/tracer/README.md), a mixed-cell computation assigned 6.452, 1.981 and 0.650 mg to the target on successively finer grids. Reconstructing transport with the same face transfers, uniform within-cell mobile storage and zero dispersion left no resolvable arrival. Neither calculation reveals a microscopic path in tissue.

[Start with the findings](lipids-vi/README.md) · [Material-coordinate mechanics](lipids-vi/Mechanics.md) · [Apparatus and measurement design](lipids-vi/pressure/Evidence.md) · [Validation plan for tissue](lipids-iii/Validation.md) · [Related work on drying and contact](https://github.com/aljoni/gastronomica/tree/research/dehydration-contact)

[Open the VI study offline](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-VI.zip) · [Branch Lab source kit](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Branch-Lab-Source.zip) · [SHA-256](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/SHA256SUMS)

**Explore the records** · [Nine standalone browser inspectors](Inspectors.md) · [Lipids VI Branch Lab](lipids-vi/desk/Workspace.md) · [III and IV desktop instruments](desktop/README.md)

## Six questions and their numerical checks

| Study | What can be tested? | Public source snapshot | Files |
|---|---|---|---:|
| [I](lipids/README.md) | When does a 20 g heating problem leave the available thermal data? About 83 ms in the specified limit. This is a domain exit, not a melting time. | [dcc2f837](https://github.com/aljoni/gastronomica/commit/dcc2f8374feeb0a532ebb26884365859025362ba) | 11 |
| [II](lipids-ii/README.md) | Can a measuring device mask differences in the material releasing oil? | [5979d686](https://github.com/aljoni/gastronomica/commit/5979d68617aa011f1726a8fe84afc14782ff8542) | 20 |
| [III](lipids-iii/README.md) | Can a heated specimen retain its entire lipid charge once the crystals have disappeared? | [dcdc9ae5](https://github.com/aljoni/gastronomica/commit/dcdc9ae58a677aa9c6a736e69813aec9e16126dd) | 20 |
| [IV](lipids-iv/README.md) | How does a shared resistive pathway change the catch and its apparent origins? | [e94e92f1](https://github.com/aljoni/gastronomica/commit/e94e92f1d73370b04de34fc3551c08d59bdaff17) | 20 |
| [V](lipids-v/README.md) | Can different heating histories leave different water and lipid distributions at a comparable central temperature? | [b2282f93](https://github.com/aljoni/gastronomica/commit/b2282f933896975987f53e74c7cdead4eae182cf) | 74 |
| [VI](lipids-vi/README.md) | Which source assignments survive a change of transport operator? Can outlet pressure distinguish the mechanisms? What changes if the footprint can contract? | [70c1f2e3](https://github.com/aljoni/gastronomica/commit/70c1f2e390da152d2d14dd34f3f5e3223f0ade37) | 135 |

## Reproduce a study

Use a complete Git clone, a POSIX shell, tar, JDK 21 with javac, Python 3.9+ and shasum. From a writable staging directory with space for the source, classes, solver outputs and checks, run

~~~sh
git clone --single-branch -b research/lipids-vi https://github.com/aljoni/gastronomica.git
cd gastronomica
work=$(mktemp -d)
sh research/replay.sh I "$work/first"
sh research/replay.sh VI "$work/sixth"
~~~

Use one of I, II, III, IV, V, VI and a **new absolute path** for each run. [The driver](replay.sh) extracts the pinned scientific sources to Source, calculates into Study, and checks all hashes. It leaves the snapshot ID, temporary source archive, results and comparison log in place. Check the exit status before using results. The III run includes the full independent replay. For VI alone the [direct recipe](lipids-vi/README.md#run-and-inspect) works from the branch tip without Git history. For a small starting point, inspect I before running the finer grids. No graphics, personal files, private storage supervisor or network access are required during computation.

**Why pin versions?** The provenance records in II–IV hash every Core source at the time. Adding later classes changes those hashes. Keep the snapshot when following an older chapter's local instructions. Original parent IDs in study records identify historical inputs to the project. Use the linked public snapshots for checkout. Presentation-only wording about a private study in the V viewer survives because that HTML is a reference file. VI retains the full validation of the six recorded histories, including the field and inventory tests. Its numerical manifest omits only the earlier local viewer HTML. The separately reproducible public viewer preserves the same field record. Research tools are independent of Studio.

### What counts as evidence?

* The worksheets link primary experimental observations, distinguish calculated quantities and assumptions, and preserve negative results. See [milk-fat evidence](lipids/Butter-evidence.md), [tissue measurements](lipids-v/TissueEvidence.csv), [dairy measurements](lipids-v/DairyEvidence.csv) and [the phase ledger](lipids-vi/phase/README.md).
* The 3D VI fixture starts warm at 55 °C with already-liquid lipid. It permits one pressure-coupled horizontal strain with fixed height. The [evaporation study](lipids-vi/Surface.md) is separate. No general tissue deformation, cold roast, individual tracer path, validated cooking prediction or safety assessment follows from these calculations.
* The checksum comparisons refer to a declared toolchain. Runtime, class digests, compression and floating-point differences matter. Preserve mismatched runs for diagnosis. A matching digest checks reproduction, with no implication of independent physical validation.
* These methods, tests and notes were developed with AI assistance. The [project notice](../NOTICE), [licence](../LICENSE) and [third-party scope](../THIRD_PARTY.md) apply. Cited publications and their data retain their own terms. No papers, commercial assets or third-party software packages are bundled in these additions.
