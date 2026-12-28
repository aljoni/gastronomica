# Inspect recorded experiments offline

## [Lipids VII · Can the outlet mimic the material?](lipids-vii/README.md)

Change the valve on a deformable column, test a weak tracer connection and inspect 3D warm specimens at the same central temperature. These are computational experiments. Physical validation remains open. [Measurements](lipids-vii/evidence/README.md) · [Resolution limits](lipids-vii/Resolution.md) · [Verification](lipids-vii/Qualification.md)

[Four offline inspectors · ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/8182718c187b02aafc3b7e49e6e5df2518f8af9d/research/lipids-vii/downloads/Lipids-VII.zip) · [Branch Lab source · ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/8182718c187b02aafc3b7e49e6e5df2518f8af9d/research/lipids-vii/downloads/Column-Lab-Source.zip) · [SHA-256](https://raw.githubusercontent.com/aljoni/gastronomica/8182718c187b02aafc3b7e49e6e5df2518f8af9d/research/lipids-vii/downloads/SHA256SUMS)

Extract the reader ZIP and open **Start.html**. To change the outlet and compute a new history, use the separate source kit with Python 3.9+ and a JDK 21.

[Change an outlet in Branch Lab](lipids-vi/desk/Workspace.md) · [Compute III or replay IV in a desktop window](desktop/README.md) · [Read the models and limits](README.md)

## Download an experiment

Choose an archive below and extract it before opening its HTML files. The offline editions include the scientific record. No installation is needed to replay it. Use Branch Lab if you want to change the outlet and calculate a new history.

| Study | Download | Inside |
|---|---|---|
| I | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-I.zip) · 0.71 MiB | Butter in section |
| II | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-II.zip) · 0.86 MiB | Heating, release and creep plus a film viewer |
| III | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-III.zip) · 6.20 MiB | Individual cells and the outlet comparison |
| IV | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-IV.zip) · 3.20 MiB | Shared pathways and the receiving tray |
| V | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-V.zip) · 13.88 MiB | Two liquids on a fixed grid |
| VI | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Lipids-VI.zip) · 13.42 MiB | Material coordinates, West restriction and saved branches |
| VI calculator | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Branch-Lab-Source.zip) · 0.07 MiB | Source only. Requires Python and JDK 21 |
| Related studies | [Download ZIP](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/Drying-and-contact.zip) · 5.68 MiB | Drying, contraction and thermal contact |

[Check the SHA-256 digest before extraction](https://raw.githubusercontent.com/aljoni/gastronomica/df6cd3037ce7d7c6854741d7458065743da5317b/offline/SHA256SUMS) · [Versioned download archive](https://github.com/aljoni/gastronomica/tree/df6cd3037ce7d7c6854741d7458065743da5317b/offline)

Open an extracted HTML page in a recent browser with JavaScript, Canvas and `DecompressionStream` enabled. The pages contain their own data and work without a network connection, server, solver or Studio installation. Some pages expand several tens of megabytes in memory. Open one at a time on smaller devices. If an embedded preview blocks scripts or downloads, save and open the file in a regular browser.

**Start with V-Inspector.html.** Compare step heating and a 75-minute ramp at 90 minutes. Pick a square on a section and change the field from temperature to pressure. The two probes address the same reference cell. The centre reading averages eight cells. The difference between readings is a prediction under the chosen assumptions.

| Page | Try this | Scientific boundary |
|---|---|---|
| I-Butter | Compare weak and strong contact, then move the depth probe | A confined thermal layer. The separate 83 ms limit concerns thermal evidence at a hot face. It does not time physical collapse. |
| II-Inspector | Compare heating, extraction and creep | Three distinct fixtures with different assumptions |
| II-Film | Move the probe to a dry site | Depth-averaged oil in a level trough after transfer |
| III-Inspector | Switch between the spatial specimen and butter trials | Each specimen site has its own drainage path |
| III-Outlet | Change the collection apparatus | The reported catch depends on downstream resistance |
| IV-Inspector | Compare origins at the west and east outlets | The stored spatial samples are ten minutes apart. Source attribution does not track individual molecules. |
| IV-Receiver | Inspect a patch on the tray | Depth-averaged film with discrete deliveries and no pressure feedback to the specimen |
| V-Inspector | Inspect the six fixed-grid histories | Starting at 55 °C with liquid lipid, assuming fixed specimen dimensions |
| VI-Inspector | Compare constrained movement and fixed geometry | One shared horizontal strain at fixed height. This is a reduced deformation benchmark. |

Playback visits recorded predictions. The display clock and connecting lines add no numerical resolution. These studies provide computational checks only. They establish neither physical validation nor food safety.

## Build your own pages

From a complete clone of [the research branch](https://github.com/aljoni/gastronomica/tree/research/lipids-vi), follow the [replay prerequisites](README.md#reproduce-a-study). Use Python 3.9+ with the standard library. For a first study run the following commands from the repository root.

~~~sh
work=$(mktemp -d)
sh research/replay.sh I "$work/IRun" &&
python3 -IB research/build-inspectors.py "$work/first-pages" "I=$work/IRun/Study" &&
(cd "$work/first-pages" && shasum -a 256 -c SHA256SUMS)
~~~

To rebuild all nine pages in a separate working area, use the complete studies. The fine-grid simulations and checks can take time.

~~~sh
(
  set -eu
  work=$(mktemp -d)
  printf 'Working in %s\n' "$work"
  set --
  for phase in I II III IV V VI
  do
    sh research/replay.sh "$phase" "$work/${phase}Run"
    set -- "$@" "$phase=$work/${phase}Run/Study"
  done
  python3 -IB research/build-inspectors.py "$work/pages" "$@"
  cd "$work/pages"
  shasum -a 256 -c SHA256SUMS
)
~~~

If you already have complete studies, skip the replays and pass any subset of `PHASE=/path/to/Study` arguments. Use a new destination outside the studies. The builder verifies each study against the branch's published reference hashes before it writes anything. Pages I and II are copied intact. In the V display copy only, the heading “Private numerical study” becomes “Computational research”. Its source record and the original reference HTML remain unchanged. III, IV and VI are packaged from their study data. The helper writes the page checksums last. Preserve failed runs for diagnosis. Toolchains, compression libraries and line endings can affect byte identity.

Inspect the source, assumptions and references in the [research guide](README.md). These studies and viewers were developed with AI assistance. Keep the [project notice](../NOTICE), [licence](../LICENSE) and [third-party notes](../THIRD_PARTY.md) with distributions and retain the V change notice. The code licence does not relicense cited publications or their data.

## Package verified reading copies

To assemble the six browser archives and the small Branch Lab source kit, use the complete pages directory from the preceding recipe. Choose a fresh output path. This step does not run any calculations.

~~~sh
python3 -IB research/package-inspectors.py /path/to/new-packages --pages /path/to/pages
(cd /path/to/new-packages && shasum -a 256 -c SHA256SUMS)
~~~

For the source kit alone, omit `--pages`. It contains the seven scientific Java source files, the validator, the study manifest, viewer, calculator and notices. Install Python 3.9+ and JDK 21 locally to calculate a branch. The script compiles from source. It does not install a system service. See the [Branch Lab instructions](lipids-vi/desk/Workspace.md).

The optional drying archive uses the independent [dehydration and contact branch](https://github.com/aljoni/gastronomica/tree/research/dehydration-contact). Follow its reproduction instructions and append `--drying /path/to/three-pages --drying-source /path/to/dehydration-checkout` when packaging. Always use trusted study outputs, check the published hashes and retain both projects' own notices. ZIP timestamps are fixed for reproduction. The runtime and compression library may affect archive bytes. Compare the extracted SHA256SUMS separately when diagnosing differences.
