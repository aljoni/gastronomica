# Lipid phase change before the next meat and dairy milestone

## Two inherited stops

The author reported two separate 0.1.6 bulk Pan experiments. For each, add 20 g at 30 °C to a pan with prescribed 90 °C boundary, then request +1 s. Test butter and chicken separately. Repeat with the boundary applied after admission. Neither input involves a cooking recipe. The old and current bulk path stops with “No bulk lipid fusion enthalpy in this zone”. This is an unresolved capability gap. It occurs even if no material leaves the sample. The catalogue's current melt midpoints are 30 and 25 °C respectively.

LipidCheck saves both orders, retries 1 s and 10 s on the same state and a fresh load, checks clock and budget, and compares binary saves before and after refusal. IncorporationCheck also drives the visible kitchen controls with the preheated pan. The handover contains ready-to-step examples and pause captures. Preserve these rejection tests as the legacy contract once a versioned successor can advance. The guard must also roll back concurrent stations.

## Why a single override is wrong

Batch estimates the liquid subset via a linear ±6 K interval about a mass-weighted midpoint. Its unfrozen enthalpy is sensible heat only. Kitchen.stepBulk compares the subset on both sides of each substep. Changing that subset without changing the energy relation would omit latent heat. Removing this guard, recasting tissue as liquid, or drawing a pool on the basis of temperature would explain neither the energy nor the transport. FlowLayer is an explicitly different liquid approximation, limited to sufficiently fine suspension and ignoring lipid phase change. Its fields are unsuitable for these tissue and block experiments.

## What is already reusable

* Core CookingMedium.Charge defines a transition interval, fusion energy per kg lipid and a monotone energy-temperature relation. CookingMedium implements enthalpy inversion, changing water content, evaporation, total and liquid fat, a released pool and checkpointing. The assumed butter interval is −16 to 36 °C with 75 kJ/kg lipid. It differs from the bulk fraction estimate. Substituting it at a saved boundary would change the initial condition.
* In a separate model-only comparison, start CookingMedium.butter(0.020,30) with a prescribed 90 °C pan, 20 °C air, zero overlying food area and 0.05 s steps. Of 16.22 g lipid, 14.34846 g starts liquid, **zero** released. By the 10 s sample this model has assigned 140.365 J to fusion and all lipid to a released film. The co-occurrence at 10 s is imposed by the release closure. It demonstrates a ledger and an assumption, without establishing real softening, release timing or tissue permeability. The benchmark logs 60 s, verifies save/restore and retains all lipid. Never apply that release closure to muscle.
* PhaseExchange supplies an independent finite heat bath equilibrium check under its own constraints. OilPan and PanSheet allow restricted thermal contact with a separate liquid inventory. PanSheet currently requires 5–25 g pure liquid fat and excludes changing phase. Material remaining after food removal needs a separate durable owner and explicit transfer of any carried water and non-fat solids.

## Priority for the next checkpoint

1. Define separately characterised lipid pools with fusion curves and a declared enthalpy datum. Use H = H_sensible + Σ m_l L_l [f_l(T) − f_l(T_ref)] for a reversible limit. Invert H at each substep and preserve state on failure. Benchmark zero latent heat, pure sensible segments, partial melting on a ramp, equilibrium with finite heat, cooling and closed cycles. Add hysteresis only with crystallisation data. Do not infer effective parameters from species labels.
2. Store mobile, retained and released inventories separately. Liquid held in a solid network can remain there. Movement requires a defensible drainage or mechanical law with geometry, saturation, pressure or gravity, permeability and interface conditions. Test a sealed tissue limit with melting and exactly zero release. Test finite release against an independent film and forbid double counting of phase fraction and ownership.
3. Carry the correct enthalpy and sensible component masses across interfaces. Track non-fat residue and water, account for vapour separately, then test softening and evolving contact against measured dimensions. A free pan inventory must persist through food removal, cooling, reheating and admission of a second material. Release, wetting and subsequent absorption need distinct experiments.
4. Obtain independent phase fraction versus temperature, calorimetry and cycling data. Pair matched boundary and interior temperature traces with mass, recovered free fat, retained lipid, water loss and contact geometry. Fit thermodynamics first and estimate release separately. Hold out thicknesses and heating ramps. Version the new law, parameters and packet formats, test both 20 g cases with strict budgets and restore checks, and preserve the present rejection history.

No thermal law or Studio workaround was introduced for these two cases. The new cream example cannot establish behaviour of butter or meat.
