# A finite gas inventory inside a moving wet slab

**Intended use** · Test whether local phase equilibrium, a vent path and setting-dependent resistance suffice to explain the measured scale of expansion. The [experiments](README.md) give substantial reasons to reject that sufficiency. This is a new projection with its own assumptions. No legacy state is reinterpreted.

## Architecture and model choice

| Existing capability | Retained behaviour and decision |
|---|---|
| [KitchenOven](../../engine/core/src/main/java/org/gastronomica/KitchenOven.java) and [whole kitchen](../ii/README.md) | Keep the existing controller, door, wall and rack histories. Drive a separate finite tin in one direction for the paired experiments. Earlier full-kitchen restart and transfer semantics remain unchanged. |
| [Moving column and chamber](../ii/batter/README.md) | The open column has no stored gas. The pure-water pocket has no spatial temperature, sorption or setting field. Keep both limiting cases. Combining two independently applied evaporation updates would spend the same water twice. |
| [Thermal transport](../../engine/docs/transport.md), [porous baking](../../engine/docs/oven.md) and [sorption](../../engine/core/src/main/java/org/gastronomica/MoistureLaw.java) | Use common constituent volume, conductivity, diffusivity, activity and steam enthalpy conventions. Solve mobile liquid on the moving mesh. Replace bulk gas-volume rules in this projection with an explicit mixture of dry air and steam. Do not superimpose an extra bulk evaporation law. |
| [Starch, protein and dough](../../engine/docs/structure.md) | Keep the thermal transformations and connected-network index. Dough shear relaxation, bending of a strip and a rigid piston test do not specify a biaxial load law for a thin expanding wall. |
| [New slab](../../engine/core/src/main/java/org/gastronomica/CellularSlab.java) and [local balance](../../engine/core/src/main/java/org/gastronomica/PoreBalance.java) | Core owns inventories, forces, transport, material memory and acceptance of a complete step. The [study](ExpansionStudy.java) owns material selection, timing, heater settings and outputs. The [viewer](viewer.py) reads only those outputs. |

[Coupled cupcake research](https://doi.org/10.1016/j.ces.2023.118802) motivates joint tests of rise, temperature and drying under more than one heat input. [Related pore work](https://doi.org/10.1016/j.jfoodeng.2024.112361) distinguishes open and closed paths. Neither supplies a matched pressure law for this experiment. The [measurement review](Measurements.md) distinguishes reported material properties from the estimates here.

A single uniform thermodynamic pocket would suppress the surface/core difference. A resolved shell with migrating bubbles, free interfaces and cracks would need local permeability, extensional response and fracture data. This intermediate method resolves through-depth gradients and an independent mechanical and vapour balance at each material element. It does **not** resolve individual bubbles or a shared expanding cavity. Each element vents in parallel directly to an ambient reservoir. This shortcut is particularly consequential deep inside. Liquid and heat can move to neighbouring elements. Intercell gas advection and steam recondensation along a tortuous pathway are absent.

## A reusable Core operation

Given a prepared Mixture, an operator can select the footprint, wall contact, resistance parameters, gas loading, mesh and external boundary on each step. The input remains unchanged. These are independent calculations, never a conserved division of the original food. A client can use the following inside a method with an existing compatible variable named input and imports from org.gastronomica.

~~~java
var tin = new CellularSlab.Vessel(.0032,.20,.03,21,100,25,.008,.85);
var network = new CellularSlab.Network(20,15000,5,.016,1500,50,.01);
var sample = new CellularSlab(input,tin,180,16,.035,network,
        Transport.defaults(),MoistureMaterial.defaults());
var hot = new CellularSlab.Forcing(Boundary.air(190,12,.9,.012,1200),190,.14);
sample.step(.25,hot);
var other = sample.branch();
other.step(.25,new CellularSlab.Forcing(Boundary.air(20,8,.9,.006,1200),20,0));
var section = other.read().layers();
~~~

The [executable client](ExpansionStudy.java) is the reference for the actual thermal program. An admitted sample must have water and dry material at a supported temperature. Reject active yeast, carbon dioxide, ethanol, ice, additional model memory and nonzero hydraulic permeability. The study assumes one homogeneous starting matrix. A mixture's separate catalogue volume or previous aeration is not a measured air inventory. Supply that inventory explicitly. An incompatible addition, transfer of a structured body, pocket resampling, disk resume of this new solver, inclusions and interaction with a second free phase remain outside the API. The existing GKI1 checkpoint does not contain this experimental body. Branching copies the tin, layers, accumulated meters and time in memory. Complete studies replay from inputs. No changes to Studio, CLI formats, or the installed Lab are required.

## State, geometry and boundaries

Use SI units. Let θ denote °C, T = θ + 273.15 K, P₀ = 101325 Pa and A the footprint. Each layer has fixed dry mass d, water w, protein b, lipid l and additive condensed volume

~~~text
C(w) = w/997 + b/1330 + l/925 + (d − b − l)/1550
R = initial C before humidification
x = pore volume / R
V = R x
Δz = (C(w) + V)/A
~~~

Densities in kg/m³ are the Core transport convention. This resolves the [0.342 mL bookkeeping discrepancy](../ii/batter/README.md) without inferring gas. Reference x starts at φ/(1−φ). Humidification takes vapour mass from the weighed water at fixed temperature, so the actual void fraction differs slightly from the input. Dry air adds mass. For the nominal run the initial gas space is 1.31893 mL, with 1.55197 mg dry air and 0.02250 mg vapour. At the chosen enthalpy reference, total starting storage differs from initial condensed enthalpy plus tin by −0.04724 J including gas internal energy. The ledger begins **after** this initialisation. It does not simulate the work and latent exchange of the mixer.

The upper face has area A. A circumference times the part of each cell below the rim determines wet side contact. Above the rim it determines free side area. Base and top areas are fixed. The base thermal resistance per area is 1/h plus half-cell thickness divided by k. Side contact uses an effective coefficient. The outside tin has its own capacity, area, emissivity and rack conductance. A grey radiating enclosure and convection act on exposed surfaces. Zero boundary emissivity disables radiation also for the tin. To isolate the system, also disable rack, film and both gas exchange paths. An insulated heat boundary alone cannot seal a vented specimen.

## One step in the moving material frame

1. Freeze widths, conductivities, boundary area, radiative coefficients and diffusivities at the old state. The composition law uses a Maxwell correction for dispersed gas and evaluates thermal polynomials between 0 and 150 °C. It is unreliable for extremely gas-rich cells. Effective D is 10⁻⁹ m²/s at 60 °C with activation energy 25 kJ/mol, temperature limited to 0–100 °C. Both are inherited assumptions. Some hot comparison cells exceed the conductivity range.
2. Diffuse liquid implicitly on dry basis X = w/d. Each half-cell resistance is Δz²/(2 D d), in s/kg. The face flux in kg/s is the X difference divided by the sum. Zero diffusivity closes the face. Conduct heat across the sum of half-cell resistances and advect water sensible enthalpy at the upstream predicted temperature. Two tridiagonal solves eliminate the shared finite metal temperature, including all side contacts. Internal flux pairs cancel.
3. Hold the resulting local energy budget and solve for temperature and pore displacement together. Heat fluxes use the predictor. The local correction accounts for evaporation, condensation, external mass exchange, elastic storage and external work. Activity uses the lagged site inventory and updated liquid. The IAPWS saturation function in MoistureLaw and the placeholder site parameters in [MoistureMaterial.defaults](../../engine/core/src/main/java/org/gastronomica/MoistureMaterial.java) close pᵥ = aᵥ pₛₐₜ(T). Instantaneous local equilibrium excludes nucleation delay and supersaturation. P = pₐ + pᵥ with pᵢ V = mᵢ Rᵢ T and gas constants 287.05 and 461.5 J/(kg K).
4. For each species, the outward amount in kg is Δt V [dₑ(pᵢ−pᵢ,ext) + f(P−P₀)yᵢ]/(RᵢT). The upstream mole fraction yᵢ is from the pocket on outflow, ambient on inflow. Equal pressure permits counterdiffusion. Film transfer additionally removes Δt A_free hₘ(pᵥ−pᵥ,ext)/(RᵥT) directly from local water. Both are signed. Film surface equilibrium uses the same local vapour pressure. The gas exchange rate and film coefficient represent distinct idealised pathways. Their effective values may overlap physically. No permeability has been measured. A cell's net water converted out of liquid is computed after liquid diffusion. Gross positive and negative conversions accumulate separately. Exported vapour includes film and vents. Subtract the respective surface meter to isolate the vent path.
5. Update [Structure](../../engine/core/src/main/java/org/gastronomica/Structure.java) using the new local moisture and temperature. Hydration limits starch gelatinisation. The existing rate has an 80 °C reference of 8.02 × 10⁻⁴ s⁻¹ and 76 kJ/mol activation with a 100 °C cap. Susceptible protein passes from native to denatured to aggregated. The reference unfolding half-time is 72 s at 80 °C with the material temperature offset and the existing 90 °C equivalent-temperature cap. No extra reaction heat, browning or fracture enthalpy is included. Only complete finite steps passing all inventories and balance checks replace the previous state.

## Resistance, setting and the first law

Use the prior connected-network calculation. With gelatinised starch and coagulated protein masses s and c, links = (s/0.015 + c/0.075)/(d+w). Below the connectivity threshold one, the connected fraction is zero. Above it use the positive root g = 1 − exp(−links g). Keep the largest connected fraction so far as S. This irreversible hypothesis means that setting increases resistance and cannot undo itself by rewetting. S is a dimensionless index. A value near one says nothing about measured strength or a continuous external shell.

For the nominal material law use K = 20 + 15000 S Pa and η = 5 exp[−0.016 (clamp(θ,10,50) − 20)] + 1500 S Pa s. Evaluate them at the beginning of each interval. The [Yorkshire rheology review](Measurements.md) supplies the scale of the weak-gel response and the logarithmic change of apparent shear viscosity with temperature. The two moduli are rounded order-of-magnitude probes from small-amplitude data. Extrapolating them to axial pore dilation is provisional. The liquid scale allows for a larger extensional resistance than shear. The set dashpot represents a trial 0.1 s ratio to the added stiffness. Neither multiplier is fitted. There is no measured relaxation spectrum here. Relief f = 50/s and partial exchange dₑ = 0.01/s are deliberately distinct fast and slow hypotheses. They describe pressure-volume flux coefficients, not a measured pressure relaxation time. Explore f and the setting increment independently at one quarter and four times their nominal values.

~~~text
Δx = x_new − x_old
σ_new = σ_old + K Δx
P_new − P₀ = σ_new + η Δx / Δt
ΔE_spring = ½ (σ_old + σ_new) R Δx
P_new ΔV = P₀ ΔV + ΔE_spring + R η Δx²/Δt + ½ R K Δx²
~~~

New network junctions start stress free at the current dilation. A higher modulus alone injects no energy. The last two terms of the last equation are the internal viscous loss and the defect of end-point pressure quadrature. Track both. Neither is subtracted again as external heat. Their size relative to one another matters for interpreting damping even when tiny compared with the entire heat input.

~~~text
H_v = 2500900 + 1735 θ                  J/kg
U_g = m_air (1006 θ − R_air T) + m_v (H_v − R_v T)
E = C_tin θ_tin + Σ (H_condensed + U_g + E_spring)
E − E_initial = Q_external + H_in − H_out − P₀ Σ(V − V_initial)
~~~

Condensed material uses ambient-pressure enthalpy, hence explicit atmospheric work only on pore displacement. Export and import carry upstream enthalpy. Gravity, condensed compressibility, interfacial energy and the small pressure correction to liquid enthalpy are omitted. The energy ledger covers the specimen and tin. The oven is an external forcing, so this cannot verify a two-way loaded oven.

## Failure envelope

The inner water root uses a bracketed Newton step in displacement with analytic pressure and sorption derivatives. The outer energy root uses a safeguarded secant step with bisection. The thermal search interval 0.01–275 °C and accepted 0 < x < 100 are numerical guards. They confer no physical validity. A failed step leaves the previous state intact. Keep smaller timesteps for rapidly evolving loads. The method is first order with lagged geometry, activity sites and setting. A balanced step can still be a poor approximation.

* In development the hot milk arm at 64 cells and 2 Hz stopped during the 64th second. A 101.4522 °C intermediate predictor wanted more than the original inner bracket of about 101 reference volumes. Its pressure mismatch was −1621 Pa. The inner search now allows trial temperatures to explore a wider pressure bracket above the saturation range. Only the energy solution is eligible for admission. The final dilation guard and balance limits remain in force. The [resolution challenge](ResolutionStudy.java) retains this run.
* Taking the difference of two nearly equal dilations before multiplying by a very stiff dashpot lost pressure precision. Solve directly in the displacement increment. The tests retain 10⁷ Pa s and 10 μs as numerical stress cases. A tight energy bracket can terminate at adjacent doubles. The residual must still be below 2 × 10⁻⁹ J locally in that case. The usual root criterion is 2 × 10⁻¹¹ J.
* An early insulated test still radiated from the tin. The boundary now disables that route and the sealed hot-vessel control tests it. Mild cooling also failed to reverse the vent pressure in an initial test. The test retains that boundary and checks a stronger conductive sink independently. Both species fluxes are checked from the recorded thermodynamic variables.
* Unloaded pores neglect overburden, wall friction, surface tension, drainage and buckling. The starting mass per footprint gives about 122 Pa of gravitational stress if supported at the base. A 100 μm sphere at the cited cold surface tension would require about 918 Pa of curvature pressure. These exceed or compete with the earliest predicted overpressures. Neither can simply be added to every element. A set skeleton may carry some load. There is no law for breakup, merging, vent formation, elastic damage, fracture or collapse. Drying is measured as a moisture field, with no assigned crust geometry.
