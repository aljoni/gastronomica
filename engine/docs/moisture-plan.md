# Internal prospective protocol for 0.4.0

> Protocol summary. Earlier study inputs, scorers and outcome files remain outside this release. See [availability](history.md).

The five [0.3 studies](spatial-plan.md) are development data. Compare all their original rows. Inspect mechanisms by perturbing one assumption at a time, retaining adverse findings. No optimisation. No fresh score is a basis for changing a parameter, a score or a reported cohort.

## Numerical gates

Before comparing predictions to new measurements require the following in the shipped tests.

* Constant-property insulated slab cosine modes for heat and liquid alone. Three successive grids must reduce maximum error monotonically, reaching <0.01 K for heat and <0.001 kg/kg dry for liquid. Reduce the step with the square of the grid spacing. Check time refinement separately against a fine step on a fixed grid.
* Check mass and energy to 10⁻¹⁰ kg and 10⁻⁵ J absolute in ordinary bench-size experiments. Count the entire outgoing steam enthalpy once. Demonstrate equilibrium, preservation of symmetry, sign of a humidity reversal, internal latent heat transfer, independent drainage, positivity, state restoration, invalid-state rejection and a heterogeneous interface.
* Show a coupled grid and time study with an external film. Report observed differences, without treating the finest run as experimental truth. Use the original legacy model and a refined porous calculation in the prospective comparison.

## Separation

Separate readers select and transcribe complete published series. They see outcomes. Only methods, input conditions, initial values, sampling and endpoint definitions are passed to the modelling work before locking predictions. No measured responses from these three papers enter model construction or the prediction program. This internal split is not external preregistration or a randomized sample. Verify digest for the protocol, equations in source, catalogue, prediction and score programs, tests and actual target-free predictions before opening the outcome files. The digest alone cannot establish chronology.

## Series and missing-input conventions

For both spatial engines set the step to 1 s, D60 to 10⁻⁹ m²/s, Ea to 25 kJ/mol, use the inherited conductivity law, disable local chemistry and structure kinetics to isolate transport. Keep the WHC closure active for the draining case. No density or exchange coefficient is fitted. The fine column doubles every cell count and halves the step. Initial conditions uniform, ends of disks and edges of slabs ignored except for the two plan faces. No cooling stage is scored separately.

* **Carrot** — [Sarpong et al., Fig. 1](https://doi.org/10.1007/s10068-018-0457-3). Peeled disks 2.5 mm thick, 25 mm diameter, 65 g batch, 83.05% water, scale catalogue carrot dry fractions, 1040 kg/m³. Start 22 °C. 20 cells, both faces in 2 m/s air at 60, 70 and 80 °C each with chamber RH 10, 20 and 30%. Use the legacy flat-plate Nusselt approximation over one diameter (air k=0.029 W/m/K, ν=1.9×10⁻⁵ m²/s, Pr=0.71), Lewis analogy with 1050 J/m³/K, enclosure emissivity .9. Predict X/X₀ and central-cell °C after 30, 60, 90 minutes. Probe depth unspecified. Simple comparator is the analytical initially uniform plane sheet with zero surface moisture and D fixed at air temperature, and lumped Newton heating with convection alone.
* **Pork** — [Kurp et al., Table 1](https://doi.org/10.3390/app12052365). Vacuum-packed trimmed loin, 25 mm, 72.45% initial water, pH 5.78. Assume 22% protein, 1% minerals, remainder lipid, 1050 kg/m³, 100 cm² footprint, 32 cells, start at 4 °C, circulating bath effective h=500 W/m²/K including film. Both surfaces closed to vapour, drain to pouch with zero backpressure. No chamber vacuum simulation. Start each hold at first 30 s check within 0.1 K of bath at centre (paper reports reaching setpoint, threshold unknown). At 60 and 65 °C use 2, 3, 4 h holds. At 70 and 75 °C use 1, 1.5, 2 h. Compare loss as % initial mass and remaining wet-basis water %. Measurements follow cooling and storage. Assume no further transport on cooling, no solutes lost. Transfer chicken WHC curve unchanged, without using measured final pork values. Simple comparator assumes instant full drainage to equilibrium WHC at bath temperature capped at initial hydration.
* **Biscuits** — [Roldán et al., Tables 1–4](https://doi.org/10.1016/j.fochx.2026.103579). Standard refined flour only. Raw diameter 60 mm, thickness 3 mm. 160 g catalogue flour, 64 g anhydrous shortening, 70 g sucrose, 2 g salt, 30 g water, 2.4 g leaveners treated as inert minerals. Uniform after rest, 22 °C, 1050 kg/m³. Reuse the 0.3 cookie boundary assumptions exactly, 24 cells. All five ovens 160 through 200 °C at 10 °C intervals for 600 s plus 180 °C at 360, 480, 720 and 840 s. Repeated central condition counted once. Compare whole wet-basis moisture % at oven exit with measured post-cooling value. Simple comparator is the mean of the three legacy experimental cookie wet percentages, transferred without correcting for time or geometry.

## Scoring

Calculate errors on all **87** study/probe/time/unit keys. Primary metric MAE within each of the five series, secondary signed prediction minus observation bias, RMSE, maximum absolute error and strata. Percentage endpoints in percentage points, moisture ratio dimensionless. No pooled score across units, no tolerance for declaring validation success, no weighting by reported uncertainty, no dropping dry or off-scale predictions. Individual points within a curve and paired endpoints are dependent. Temperature and moisture origins, digitization error and limitations must accompany the results. If extraction or protocol issues arise, preserve the original predictions and disclose them.
