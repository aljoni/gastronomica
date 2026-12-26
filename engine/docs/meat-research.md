# Heating muscle tissue

**0.4 update.** The [new mode](moisture.md) separates external vapour, internal flow, excess mobile liquid and pressure-driven drainage. [The pork comparison](moisture-results.md) shows large remaining yield errors. The baseline below refers to `SpatialFood`. Kinetic muscle transitions and deformation remain priorities.

A piece of meat can release liquid even inside an impermeable bag. A model that predicts only evaporated water cannot account for that loss from the tissue. **The first research priority is to distinguish fluid expelled from a contracting matrix from water leaving the system as vapour.** A matched centre temperature alone cannot establish that either mass flux is correct.

## What the spatial model represents

* The [catalogue](ingredients.md) supplies representative beef and chicken compositions. Each cell conducts heat, exchanges water with neighbouring cells by effective diffusion and can undergo local transformations. The mesh stays fixed. Contact, air flow and radiation enter through boundary coefficients supplied by the host. The model does not infer pan contact, turning, fibre orientation or shrinkage.
* The [protein model](structure.md) tracks a susceptible portion of total protein. Its unfolding and subsequent aggregation are surrogates based on shifted ovalbumin kinetics. Both fractions use total protein as denominator. They cannot identify individual muscle proteins. Firmness is a relative index without a calibration to shear force, sensory tenderness or juiciness.
* `liquidFatKg` estimates the liquid subset of local fat over a 12 K melting interval. Lipid stays in the cell. There is no melting enthalpy, drainage or rendered-fat yield. The [CO₂ model](retention.md) concerns fermentation gas. It supplies no pressure field for steam or expelled juice. Spatial evaporation and vented boiling remove water. A cell's drainage ledger can record internal redistribution, so it cannot measure whole-piece drip.

## Proposed extensions in priority order

### 1. Couple protein transitions to liquid release

[Vaskoska et al.](https://doi.org/10.1016/j.foodchem.2020.128544) found muscle-dependent responses using calorimetry and infrared microscopy. [Purslow et al.](https://doi.org/10.1016/j.foodres.2016.09.010) observed distinct transverse and longitudinal contraction during heating. [Bertram et al.](https://doi.org/10.1016/j.meatsci.2004.03.004) examined how pH, ionic strength and heating affect water in isolated myofibrils.

Partition existing protein mass into measured myosin-rich, actin-rich, connective and residual fractions. Fit separate local rates to multiple heating ramps and isothermal holds. A candidate irreversible model integrates each rate over the cell's actual thermal history. A calorimetric peak alone cannot determine that rate. Measure retained water per kilogram of dry matrix against these transitions, salt concentration and pH. Transfer excess water to a mobile subset of the same water pool.

[Van der Sman's swelling-pressure model](https://doi.org/10.1016/j.meatsci.2013.03.027) motivates testing Darcy flow driven by pressure gradients. Compare this with the existing effective diffusion law before combining them. Both could describe the same transport. Measure permeability parallel and perpendicular to fibres. Start with one direction aligned with the mesh. If contraction changes the conduction distance materially, update cell widths and face areas while conserving mass and enthalpy.

### 2. Distinguish melting, escape and evaporation

[Wijarnprecha et al.](https://doi.org/10.1039/D2FO00581F) observed distinct fat melting profiles and protein structures surrounding the lipid. Test an enthalpy curve from calorimetry and a separate release law for mobile lipid. Track water, fat and dissolved solids collected outside the tissue. Charge their sensible enthalpy at exit. Charge vaporization energy only where water changes phase. A sealed container must retain collected liquid inside the wider system.

### 3. Separate connective-tissue weakening from fibre setting

[Multiple heating rates](https://doi.org/10.1016/j.ijbiomac.2018.02.132) and [extended holds with tensile and shear measurements](https://doi.org/10.1016/j.meatsci.2019.03.016) support tracking time as well as temperature. Test sequential collagen unfolding and solubilization against distinct measurements. Compare soluble collagen, connective-tissue strength and whole-sample shear force separately. Their changes need not coincide. Introduce a resistant collagen fraction only if independent observations can distinguish it.

## Experimental checks

Measure heat transfer independently with a reference body. Compare matched sealed and exposed samples with recorded geometry, fibre direction, depth temperatures, dimensions over time, section moisture and separately collected liquid and lipid. Reserve entire animals or batches and a second heating protocol before fitting. Report temperature errors in K, dimensional strain, separate water and fat balances in g, and shear error in N with test orientation and replicate spread. These are proposed experiments. Gastronomica cannot determine food safety or fitness for consumption.
