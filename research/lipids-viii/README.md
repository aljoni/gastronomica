# Lipids VIII · What does a sample remember?

**Removing liquid changes what is left to melt.** A single temperature cannot tell us how much of each fraction is still there. We tested that problem with isolated lipid inventories, measured gel cycles, a pressure rig and three competing tracers. The most useful results include experiments the models failed.

[Download the four offline instruments](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-viii/research/lipids-viii/downloads/Lipids-VIII.zip) · [SHA-256](downloads/SHA256SUMS) · [Scientific scope and integration assessment](Next-alpha.md) · [Data credits](Credits.txt)

Extract the ZIP, then open **Start.html** with JavaScript enabled. All four pages run locally. No Studio installation, network or graphics processor is required. These research instruments are independent of the public Studio release.

[![Current and historical peak temperatures in the same thermal array](plates/Memory.jpg)](plates/Memory.png)

*At 360 s, the hottest cell is at 12.78 °C. Some cells reached 28.40 °C earlier. The peaks need not coincide. Four planes are separated for viewing. Temperatures are calculated in a fixed fixture. The material cannot recrystallise in this scenario.*

## Try the experiments

| Study | First thing to try | What the evidence establishes |
|---|---|---|
| [01 · After the draw](phase/README.md) | At 240 s inspect the basal section. Change to liquid drawn and seek across 180 s. Recalculate B with a final 22 °C bath. Compare with Restore recording. | A conservative, history-dependent calculation is possible when the convertible mass and transferred energy are tracked separately. The withdrawal is imposed. Mapping an intact curve onto a fractionated sample or mixture remains unsafe. |
| [02 · After the first reversal](porous/README.md) | Compare the two fitted memory models with a withheld gel specimen on its second cycle. | For 15 physical specimens the stress–strain loop got smaller between cycles one and two. Both memory laws got the sign wrong every time. Stress fit alone missed that failure. |
| [03 · When the flow reverses](receiver/README.md) | Jump between 165 and 365 s and read the two signed flows. | At 165 s collection continues while the specimen takes liquid back in this synthetic rig. Chamber storage matters. Several rigs are indistinguishable from their outlet alone. |
| [04 · Who gets the finer grid?](adaptive/README.md) | Switch from the A-only to the all-label comparison. Inspect B and the evolution of the grid. | At similar numbers of cell updates, one-sided adaptation worsens B by 7.16×. Monitoring all three labels reduces both errors about fivefold in this control. A conservative remap can change a later departure time by 0.625 s. |

Starting point [Lipids VII](../lipids-vii/README.md) · [Opening record](Notebook.md) · [Experimental priorities](Next-alpha.md) · [Qualification](Verification.md). Software and research developed with AI assistance. No independent validation of predictive cooking physics, safety determination or new application distribution.

## Reproduce

Use a fresh checkout of this research branch. The main suite needs a POSIX shell, JDK 21, Python 3.9+ and a C++17 compiler. Node 18+ runs additional calculation and inspector checks when available. On the reference Mac the default run used under 200 MiB of output. Reserve additional space for compilation and temporary files. The complete gel refit needs the separately supplied archive, NumPy and SciPy. No implicit downloads.

~~~sh
git clone --single-branch --branch research/lipids-viii https://github.com/aljoni/gastronomica.git
cd gastronomica/research/lipids-viii
sh reproduce.sh "$PWD/run"
unzip run/Inspectors.zip -d run/pages
~~~

Open `run/pages/Start.html`. A complete run ends with “Inspectors ready”. Incomplete folders are not results. Keep any failed run. Use a new output path to retry or use the documented thermal checkpoint interface for continuation. The numerical studies verify their own reference values. Run only the relevant component if desired. Change the documented **experiment** arguments in each component guide without editing its regression references.

For the raw mechanical comparison, obtain the [Zenodo ZIP](https://doi.org/10.5281/zenodo.18171138) as in [the protocol](porous/README.md). In a local Python environment containing NumPy and SciPy run the following from this directory. The first command refits the primary controls and sensitivities. Omit it if reproducing only the computational studies. The plate additionally uses NumPy and Pillow. The optional browser test needs Playwright and Chromium, available as a local Node module or through `PLAYWRIGHT_MODULE` and `CHROMIUM_EXE`.

~~~sh
SCI_PYTHON="$(command -v python3)" sh reproduce.sh "$PWD/full" /path/to/raw.zip
python3 -IB phase/plate.py "$PWD/run/phase" "$PWD/run/Memory"
node browser.cjs "$PWD/run/pages"
~~~

[Inspectable source](phase/ArrayTrial.java) · [Core](../../engine/core/src/main/java/org/gastronomica/MeltSpectrum.java) · [Evidence for gels](porous/README.md) · [Evidence for fats](phase/README.md) · [Measurement design](receiver/README.md) · [Resolution study](adaptive/README.md)

The research kit includes the repository licence and notices. Reuse of measured or adapted data requires its own attribution. No supplementary paper figures, raw experimental ZIP, private dependency or installed application are included.
