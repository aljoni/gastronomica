# A strip under a prescribed gap

## What changes

[The batch client](../engine/cli/src/main/java/org/gastronomica/cli/Ribbon.java) weighs 300 g of the catalogue wheat flour at 22 °C. At 15 s it adds 150 g whole egg at 12 °C. Use the [component catalogue](../engine/core/src/main/resources/org/gastronomica/ingredients.tsv) for the starting composition and the [Core kinetics](../engine/docs/structure.md) for hydration and work. Mix for 60 s at 0.75 intensity, then knead for 480 s at 0.8. Hold insulated for 1,800 s. Intensities are dimensionless inputs. The work term changes the network index. We have no mechanical power measurement, so no frictional heating or mechanical energy store enters the thermal budget. Temperatures equilibrate instantly across the mixed batch. There is no resolved hydration gradient until the sheet enters the stack.

[Whole-egg durum pasta experiments](https://doi.org/10.17113/ftb.64.02.26.9220) informed the 2:1 mass ratio. Their material, mixing, delay, geometry and rolling histories differ. Our rest duration, pass count, strain history, width guide and cutting schedule are experimental choices. After resting we prescribe a 200 mm wide preform, uniform initial thickness 12 mm. The guide fixes width. Each of eight passes lasts 4 s, followed by 8 s at a held gap. Equal increments of log compression take the strip to 1.10 mm. We cut at 300 mm intervals and retain the remnant separately. The ten-second cutting interval represents prescribed handling. The numerical split is applied after that hold. There is no knife force or stress release solve.

## Mechanics and transfer

The [forming API](../engine/core/src/main/java/org/gastronomica/forming/Sheet.java) takes any homogeneous bulk mixture of finite positive packed volume. Composition gives the model volume V. Length is V/(width × gap) in metres. The operator prescribes final loaded thickness and prevents elastic recovery. The longitudinal stretch is the inverse thickness ratio. This is a kinematic test conditional on the ability to form a coherent ribbon. A low network index cannot trigger tearing. It would be misleading to treat the existence of a sheet in this model as evidence of successful kneading.

The stress diagnostic s is stress divided by an unknown modulus. It is positive in compression. For a single Maxwell mode with constant true strain rate over Δt and τ = half-life/ln 2, solve ds/dt = dε/dt − s/τ exactly.

    ε = ln(initial gap / current gap)
    r = Δt / τ
    s(new) = s(old) exp(−r) + Δε [−expm1(−r)] / r

This is also the held-gap solution for Δε = 0. Use [the 1.5 s shear half-life](https://www.sciencedirect.com/science/article/abs/pii/0166662281800534) as a sensitivity centre. Its transfer to large egg-dough deformation is unverified. The ideal transverse cut splits every extensive pool and ledger in proportion to length while retaining common temperature, chemistry, clock, strain and stress ratio. Strain and stress are recorded in the cut table. They are diagnostics only. Temperature, composition, network, water and reaction histories continue into the oven. Bulk checkpoints are GAST v1 even though their filenames end in .gmst. GMST v5 refers to the separate nonuniform porous checkpoint protocol.

## Attempts to reject the model

The nominal end state has moisture 33.77% by mass, temperature 17.22 °C, hydration index 0.5981 and network index 0.5017. Without kneading, the last two become 0.5734 and 0.0156. The imposed geometry remains identical. Reducing the preparation step from 1 s to 0.25 s changes the network index by −0.0000945. The 1.6024 m ribbon supplies five 84.249 g sheets and 28.756 g trim. With only 130 g egg just 4.015 g is left. At 1.30 mm the nominal loading reaches only 1.356 m. This trial fails before assembly. The 0.90 mm control leaves 105.35 g trim and therefore changes oven mass as well as diffusion distance.

At half-lives 0.75, 1.5 and 3 s, the peak stress ratio is 0.0788, 0.1367 and 0.2079 respectively. Roller force cannot be inferred. A second check asks whether the kernel would represent even small oscillatory shear. The ideal mode predicts storage modulus divided by loss modulus equal to ωτ. Compare that shape against the whole-egg central power-law fits in [Table 1 of the pasta study](https://doi.org/10.17113/ftb.64.02.26.9220), at 25 °C and 0.02% strain. [The calculation](rheology.py) evaluates and divides the published fits, © 2026 Berk, Öncü Glaue and Ünlütürk, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). See [the source and adaptation record](Frequency-data.md).

| Angular frequency (rad/s) | Published fit ratio | One mode at 1.5 s |
|---:|---:|---:|
| 0.1 | 1.694 | 0.216 |
| 1 | 2.118 | 2.164 |
| 10 | 2.648 | 21.640 |

The apparent agreement at 1 rad/s fails at both ends. At low frequency the one-mode extension even gives the wrong dominant response. Matching the endpoints separately would require incompatible half-lives of 11.74 and 0.184 s. A spectrum of relaxation times or a power-law response merits testing against new material-specific measurements. Neither the small-strain fit nor an arbitrary fitted shear spectrum would justify predicting large-strain rolling loads. Retain the constrained geometry and the failed check. See the [unit tests](../engine/core/src/test/java/org/gastronomica/forming/SheetTest.java) for the analytical relaxation, partition and independence checks.

Run the standalone study using Java 21 from this checkout after installing the CLI locally.

~~~sh
java -cp 'engine/cli/build/install/gastronomica/lib/*' lasagne/Probe.java > ribbon.csv 2> rejected.txt
python3 lasagne/rheology.py > relaxation.csv
~~~

Experimental research only. No assessment of safety, flavour or suitability for consumption.

## Interpreting the recording

In this version the pasta CSV records the schedule stage in both the stage and action columns. The prescribed intensity is zero when `knead=0`. In that case the bulk operation during the scheduled kneading period is rest. The forming stage labels also describe the protocol. See the [isolated small-amplitude comparison](Viscoelasticity.md) for the full frequency sweep. This comparison has no feedback into this recording.
