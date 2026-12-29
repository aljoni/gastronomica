# Does a liquid layer improve thermal contact?

**It depends on what it replaces.** An 80 µm liquid layer with the synthetic strip properties conducts 1,875 W/(m² K). It conducts better than a weak 500 W/(m² K) direct interface, worse than a stronger 2,500 W/(m² K) one. Replacing a gas with liquid at equal thickness increases the conductance by a factor of 5.68 in this example. These are controlled heat paths with fixed geometry and prescribed uniform initial temperatures. They make no prediction about frying.

[All 16 comparisons](Paths.csv) · [Temperature reduction errors](Slab.csv) · [Heat paths](paths.py) · [Slab reference](slab.py)

## Conditions and evidence

The common area is 20 × 20 mm. The lid is isothermal with capacity 12 J/K. The initial temperature is 20 °C. At zero elapsed time the lower surface steps to 48 °C and stays there for 12 s. This uses the flooded experiment's heating interval, area and storage. In these separate controls the lid is held fixed. No pressure gradient, belt, inclination, incoming fluid, lateral transport, viscous heat, phase change, radiation or normal work is present. No energy passes through the rails. The bath has prescribed temperature. Its calculated heat input excludes the energy required to operate a real heater.

* The synthetic liquid in [Clearance.java](../../../engine/core/src/main/java/org/gastronomica/Clearance.java) has conductivity k = 0.15 W/(m K), density 900 kg/m³ and specific heat capacity 2,000 J/(kg K). These are assumptions with no measured uncertainty. The comparison changes thickness across independent copies. Their layer masses differ. Mechanical motion of a filled slit requires the separate coupled calculation.
* [Huber and Harvey, NIST gas conductivity table](https://tsapps.nist.gov/publication/get_pdf.cfm?pub_id=907540) give 26.4 mW/(m K) for air at 300 K and nominally 100 kPa. The table gives a general uncertainty below 3% for most entries. It does not give a case-specific error here. For a rigid gas volume use the 300 K near-atmospheric density of 40.634 mol/m³ and molar constant-volume capacity of 20.80 J/(mol K) in [Lemmon et al., Table A2](https://trc.nist.gov/refprop/Documents/Air.pdf). Use these nearby reference properties unchanged as an approximation over 20–48 °C. Assume a fixed gas inventory at fixed volume, with any normal stress borne by external supports. Pressure, buoyant circulation, vapour exchange and gas mechanics are outside this reference.
* [Houšová and Topinka, 1985](https://doi.org/10.1016/0260-8774%2885%2990002-0) reported effective coefficients spanning 200–1,200 W/(m² K) in four-minute contact cooking of minced patties, varying with pressure, temperature, material and time. The abstract supplies no transferable uncertainty for this apparatus. The 500 and 1,200 examples sample that order of magnitude. The 2,500 case deliberately tests a stronger path. No patty measurement calibrates the simulated surfaces. Extra boundary resistances and variations in deposited conductivity below are uncalibrated sensitivities.
* All reference values above are individual numerical facts with links to their sources. No third-party tables, files or illustrations are redistributed.

## Heat and storage

For area A, fraction f covered, thickness h and added area-specific resistance R shared equally between the two layer boundaries, let g = 2fA/(h/k + R), direct bypass d = (1−f)A H and layer capacity c = fAhρcₚ. Use the corresponding volumetric capacity for the gas. H is the local direct-contact coefficient. The fixed-endpoint conductance is G = d + g/2 in W/K. For the transient calculation, denote the lid and layer temperatures by X and Y, the bath by B.

    12 dX/dt = d(B−X) + g(Y−X)
     c dY/dt = g(B−Y) − g(Y−X)
     dQ/dt  = d(B−X) + g(B−Y)

The two-capacity system has an exact solution using two decaying exponentials. For each node the amplitudes follow from its initial value and derivative. Integrate the input terms independently and compare Q against the changes in both inventories within 10⁻⁹ J. Direct-only cases use a single exponential. Ideal contact is a singular upper limit with instantaneous lid heating and a 336 J impulse. It has no finite peak heat flux in this lumped model.

| Test | Description | G, W/K | Lid at 12 s, °C |
|---|---|---:|---:|
| A | Ideal thermal constraint | ∞ | 48 |
| B | Finite contact at 500 or 2,500 W/(m² K) | 0.200 or 1.000 | 25.076 or 37.699 |
| C | Liquid, 80 µm | 0.750 | 34.746 |
| C | Same liquid plus 0.0005 m² K/W per boundary | 0.261 | 26.397 |
| D | Gas, 80 µm | 0.132 | 23.462 |
| E | Half liquid, half direct at 500 or 2,500 | 0.475 or 0.875 | 30.572 or 36.315 |
| F | Liquid, 125 or 500 µm | 0.480 or 0.120 | 30.626 or 22.959 |
| G | Immobile layer with unchanged properties | 0.750 | 34.746 |

The 80 µm liquid takes up 1.231 J while the lid gains 176.952 J. A 125 µm layer matches the steady conductance of a direct coefficient of 1,200, yet yields a lid 0.048 K cooler at 12 s because the layer has capacity. With R = 0 the transition in steady conductance occurs at h = k/H. More generally the layer improves a path if h/k + R < 1/H. Contact area and added resistances can change the conclusion.

A linear 80–160 µm wedge conducts Ak ln(2)/(80 µm) = 0.51986 W/K between isothermal faces under the thin-column approximation. A uniform 120 µm layer of equal volume conducts 0.500 W/K. Midpoint columns verify the wedge integral on five meshes. This geometric comparison leaves displacement, squeezing and transport to the moving model.

Immobilising the resting layer while retaining all its thermal properties gives exactly the same result. Halving or doubling the assumed deposit conductivity changes the lid to 28.724 or 41.734 °C. This is a counterexample to identifying mobility from a temperature trace alone. It includes neither latent heat nor a prediction of deposition.

## How accurate is one temperature through the gap?

Solve the separate depth-resolved continuum problem for static liquid with perfect thermal joins, constant properties, an isothermal bath and a lumped lid. In scaled coordinate ξ from bath to lid and time u = kt/(ρcₚh²), the normalised deficit θ = (B−T)/(B−20) obeys θᵤ = θξξ, with θ(0) = 0, θᵤ(1) = −δθξ(1), δ = Ahρcₚ/12. The initial deficit is one. Separation of variables gives modes sin(λξ) exp(−λ²u), where λ tan λ = δ. Projecting the initial field using the layer integral plus the lid endpoint weighted by 1/δ gives amplitude 4/(2λ + sin 2λ). The script bisects one root per interval (nπ, nπ+π/2) and compares 32 with 64 terms to 10⁻¹⁰ K at the stated times.

At 80 µm the single-layer temperature is 0.623 K low against the resolved mean at 0.06 s, even though the lid differs by only 0.0097 K. At 200 µm the early layer error reaches −5.187 K. At 12 s the 80 µm lid bias is −0.00134 K. A small final lid error can coexist with poor early liquid temperatures. This matters if viscosity, phase or mechanical support respond to those temperatures. The static limit gives no error bound on an advecting slit.

## Repeat and compare

From this directory with Python 3.9+ standard library run

```sh
python3 -IB paths.py | cmp Paths.csv -
python3 -IB slab.py | cmp Slab.csv -
```

The scripts include equilibrium bounds, energy, invalid inputs, equal-conductance storage, matched immobile, area partition, wedge, timestep and spectral tests. For the independent Core comparison use Rig(64, 0.00008, 0, 0.02, 0), zero initial lift, Drive(0, 0, 0, 0, 0, 48, 0.0), and 12 s split into N equal advances. The direct backward Euler solve in paths.py agrees with Core within 10⁻¹⁰ K for both temperatures. With N = 600, 1200, 2400 and 4800 the lid reads 34.739767, 34.742863, 34.744412 and 34.745186 °C. The continuous two-capacity limit is 34.745961 °C. The finite step and through-gap reduction have distinct errors. These checks were prepared with AI assistance.
