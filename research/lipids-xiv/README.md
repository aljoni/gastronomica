# Into the Pan · Lipids XIV

[Download the offline lab](https://raw.githubusercontent.com/aljoni/gastronomica/research/lipids-xiv/research/lipids-xiv/downloads/Into-the-Pan.zip) · [Checksum](downloads/SHA256SUMS) · [Start](lab/Start.txt) · [Controls and fields](lab/IntoThePan.md) · [Results](Verification.md) · [Equations](Model.md) · [Experiments and evidence](evidence/README.md)

![Synthetic guided block and its first deposit](plates/First-6.png)

**Could a piece of material lose some of itself to the very plate that is warming it?** A 7.2 g block changes shape under gravity. On the right edge, a guide offers liquid an exit. On the same plate the deposited material flows, exchanges heat and, under one of the two phase laws, can freeze where it landed. The block, the controlled outlet and the plate are synthetic. The calculation determines whether any material transfers and how far it goes.

The guide prescribes **where escape is possible**. This experiment has no law that predicts where an ordinary piece of butter would break open. A three-dimensional solid occupies one side and a depth-integrated layer the other. There is no flow underneath, free contact angle, boiling, splashing or food-safety prediction. The plate has one resolved temperature. The native research instrument runs independently of the released Studio application. This branch contains no new Studio build.

## Try the experiment

Extract the complete kit. A JDK 21 is needed. In the extracted folder run `sh Explore.command` on macOS or Linux, or `Explore.cmd` from Windows Command Prompt. No network or package installation is needed after obtaining the JDK and kit. Tested on Apple Silicon. Other platforms await qualification.

1. **Open** `First.gpan` to calculate the level pair. Compare sealed A with open B. Choose **Temperature** and move the section slider. The film’s opening uses this same experiment.
2. **Open** `Turn.gpan`. At 200 s change the right-hand tilt to −1.5° and select **Branch B here**. Compare with the parent. Try **Lower origin** and click a column. Colours measure a fraction of the column mass. Local source fractions are particularly sensitive to resolution.
3. **Open** `Cool.gpan` and compare film solid fraction at 720 s. The sharp equilibrium phase law is a synthetic alternative to holding liquid mobile. It does not model fat crystal kinetics.
4. **Open** `Diversion.gpan`. A hatched rectangle excludes material in B. Follow the depth distribution to 1,200 s. The additional [overhead camera](Diversion.mshot) is available separately in this checkout.

![The two inclinations change the distribution of original material](plates/Turn-9.png)

![The same support with and without a fixed excluded patch](plates/Diversion-8.png)

## Reproduce

Use a fresh output directory each time. From the root of this branch, with JDK 21 and Python 3.9+ on a POSIX system, run

```sh
cd research/lipids-xiv
sh run.sh pan-run
java -Xmx1g -cp pan-run/classes org.gastronomica.research.PanLab
```

The [script](run.sh) compiles the scientific Core and lab, checks local release and restart, runs all eleven pairs, independently decodes every observation, regenerates the source kit and five plates, and repeats the inclined-wave, rejected method, rotation and freezing studies. It compares the [record and CSV hashes](results.sha256). Reference compression, JVM math and fonts can differ on another platform. A mismatch calls for investigation. Check the [decoder report](oracle/decode.md) and compare fields before claiming numerical equivalence.

For the additional refinement and feedback experiments, after the preceding run, use

```sh
for series in body film time coupling
do
  java -Xmx640m -cp pan-run/classes org.gastronomica.research.Sweep pan-run/scales "$series"
done
python3 -IB scales.py pan-run/scales > pan-run/refinement.csv
cmp Refinement.csv pan-run/refinement.csv
java -Xmx640m -cp pan-run/classes org.gastronomica.research.Feedback pan-run/Examples/Diversion.gplate > pan-run/feedback.txt
cmp Feedback.txt pan-run/feedback.txt
```

The [experiments](lab) are UTF-8 single-line plans. For example `PAN-1 REVERSE 4 200 400 100 55 -3 24` specifies a reversing tilt, 4 cells per body axis, 200 intervals spanning 400 s, decision after record 100, 55 °C bath, new tilt −3°, and 24 film cells per axis. For thermal studies the second setting is a bath temperature. Copy a plan to a fresh filename, change a supported field, then calculate. Supplying a final record index stops early. Repeating with the same directory without that index resumes the journal.

```sh
java -Xmx1g -cp pan-run/classes org.gastronomica.research.PanRun lab/Turn.gpan new-turn 131
java -Xmx1g -cp pan-run/classes org.gastronomica.research.PanRun lab/Turn.gpan new-turn
```

![Internal temperatures on a section through the moving body](plates/First-3.8.png)

## Repeat the film

Use an existing FFmpeg with libx264 and ffprobe for encoding. The source-only lab contains the camera renderer and editable scores. Generate the original 32 s silent 3840 × 2160 film locally with

```sh
bash lab/movie.sh pan-run/classes pan-run/Examples lab Into-the-Pan.mp4
```

The native renderer samples [First](lab/First.mshot), [Turn](lab/Turn.mshot) and [Cool](lab/Cool.mshot). Camera motion is continuous. Science uses held observations, every two simulated seconds in these three projects. The final rewind contains 120 backward transitions in the presentation. The 60 Hz picture rate adds no computed states. See [visual conventions and timing checks](lab/IntoThePan.md) for the illustrative lighting, section geometry, detector threshold, field scales and camera controls. No soundtrack or external assets are needed.

![Liquid-only control against an equilibrating deposit after cooling](plates/Cool-7.png)

[Scientific limitations](Verification.md) · [Proposed physical assessment](evidence/Experiment.md) · [Precalculation choices](Plan.md) · [Previous manifold control](../lipids-xiii/README.md) · [Licence](../../LICENSE) · [Notices](../../NOTICE)

Research design, software, analysis and graphics developed with AI assistance from OpenAI Codex. Journal materials and private datasets are excluded. The evidence register describes how to repeat comparisons from the original sources.
