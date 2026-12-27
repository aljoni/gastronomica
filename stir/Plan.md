# Study plan · locked before integration

Starting snapshot 8ed511a (Fire and Ice, based on Lab 0.5.0). No changes to the shipping binaries or film. We test for differences in the numerical experiment without prespecifying their sign. These are mechanism tests. No experimental validation set is held out.

## Method selection

A stirred sample can change thermal history by travelling, lifting or rotating. Bulk STIR changes molecular-scale mixing proxies but has no position. StripAssembly carries coupled panels on a fixed neighbour graph. FreezingPanel provides a conservative heat exchange precedent. Neither supplies changing topology. PanPool already closes the tissue and receiver budgets, but applies a common orientation to every column. The old renderer samples fixed foods on a shared kitchen stage.

* A free-surface Eulerian solver needs several transported composition and structural histories, a surface reconstruction and a method to avoid numerical mixing. Implausibly costly to resolve individual tissue bonds and temperature through the same small fragments.
* SPH or position-based fluids would better describe liquid pressure but require calibrated rheology, free-surface and pan interactions. Mesh and kernel resolution affect near-wall stresses. [Macklin et al.](https://mmacklin.com/uppfrta_preprint.pdf) motivate constraint-based contacts, without supplying food properties.
* [Material points and a background grid](https://alexey.stomakhin.com/research/siggraph2013_snow.pdf) could support finite strain, but would require constitutive stress, fracture and contact data this study lacks.
* Select an overdamped, single-layer Lagrangian bed with planar position constraints, breakable tensile links and columns of existing finite volumes. [Thermal DEM in a rotating drum](https://www.sciencedirect.com/science/article/pii/S0009250913002649) motivates coupling rearrangement to conduction. [Bonded particle modelling](https://www.sciencedirect.com/science/article/pii/S1365160904002874) motivates topology and the importance of grain size. Neither is a calibration for food. The [sensitivity of contact heat models](https://www.sciencedirect.com/science/article/pii/S0032591023006939) argues for reporting model dependence.

## Controls and qualification

Prescribed uniform reservoir and single layer. 150 g lean and lipid assembly, 15% total fat, 170 °C, 318 s. 100 g of whole egg, 125 °C, 120 s. Both at 8 °C, ambient 22 °C, h = 310 W/(m² K) on dry contact. Nominal 170 cm² initial bed, around 200 parcels. Compare still, one stroke per 24 s and one per 4 s on a common trajectory family. Intermittent and frequent refer to treatment intervals. A prescribed trajectory provides external work. Neglect conversion of work to heat. No gear motor, momentum or calorimetry claims.

Endpoints include mass and water, inventory of collected lipid, mean and spread of local temperature, cumulative heat, aggregation, accessible surface, pan support, displacement, connected component sizes and browning. Compare equivalent initial fields, replay bytes, a no-heat control, isolated pair and reflection, thermal time step and depth refinement, mechanical substep and resolution, a constitutive perturbation. Use the USDA 318 s yield comparison and whole-egg heating data only as development context. Do not tune against them.

For public-facing visual explanations require 100% passing regression tests, complete finite histories, continuous material IDs, bounded states, verified treatment differences, absolute combined residuals below 1 mg and 0.1 J, and honest labels for uncertainty. If signs or magnitudes change under refinement show that uncertainty. Connectivity statistics are a mesh-scale observation, never a measured curd diameter. Films may demonstrate a numerical mechanism with sensitivity disclosed, never claim predictive equivalence. No food safety use.

Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from ChatGPT and OpenAI Codex.

### Dated implementation note before the six matched recordings

The exploratory 120 s moving egg run still had substantial unaggregated protein. Keep 120 s as declared. Also follow every treatment to an exploratory 240 s endpoint to see later behaviour. First exploratory mover started too early at t=0 due to periodic wrap in the pose generator. Park it until the approach to 4 s in all matched runs. Use only complete strokes including a release, and park the blade at the end. Conduction and exposed area use the same pair-normalised shared side area. No material rates were altered.
