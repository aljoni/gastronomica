# A receiving surface, five oil labels and two transfers

The marbled run sends **31.280121 g oil and 5553.7812 J sensible energy** to a separate tray. The tray starts with its own 5.184 g charge. It contains 36.464121 g when the three-hour history ends. The proposed basting experiment then moves 1.625875 g of that inventory to another wetted patch, with four source contributions and a trace of starter.

All results below are **conditional predictions** or numerical checks. No frying trial, wetting calibration, direct pressure feedback, chemical analysis or food safety assessment is implied.

## The boundary between two experiments

[CatchIV](CatchIV.java) reports incremental mass and enthalpy at each open outlet, aggregated by original region and exit well. The upstream ledger counts these exports. The downstream ledger counts the same increments as imports. A combined total must cancel those two entries. Neither upstream material remaining in the wells nor any water accompanies these deliveries. The clocked handoff assumes ideal insulated collection over each minute and release at the end of that minute. The delay can approach 60 s. Placement is a controlled external operation. Upstream lift or fall, catch storage geometry, transit temperature differences, splashes and actuator efficiency are unresolved. External loading work at the tray accounts for the actual increase of gravitational potential. Upstream backpressure is governed by the wells and their outlets alone. The depth of this tray does not change that pressure.

The two 40 × 40 mm receiving patches are centred at (60,80) and (180,80) mm. West and east are exit labels, independent of original composition or where the liquid entered the upstream circuit. Each delivery spreads uniformly over its designated patch on admission. Pressure then drives lateral redistribution. Source labels 0 and 1 represent background and enriched material. For each source the ledger preserves a separate amount from each well. A fifth label tracks the pre-existing oil. All five labels move as one liquid. Mobile oil temperature is a mixed-cell property. Sensible heat attributed to a particular incoming region is known at entry. It loses a unique history after thermal equilibration.

## Depth-averaged conservation

[ReceivingFilm](../../engine/core/src/main/java/org/gastronomica/ReceivingFilm.java) uses a no-slip horizontal bed, a shear-free surface, negligible inertia, no dry patches and no-flux side boundaries. Vertical temperature and composition are homogenised. [Huppert's lubrication approximation](https://doi.org/10.1017/S0022112082001797) and [Oron, Davis & Bankoff](https://doi.org/10.1103/RevModPhys.69.931) motivate the gravitational term. In two horizontal coordinates with liquid depth h, density ρ, viscosity μ and g=9.80665 m/s²,

    q = −ρg h³ ∇h / (3μ)  [m²/s]       ∂h/∂t = −∇·q.

For adjacent square cells of pitch d, the oriented mass integrated over one face and step is

    Δmᵢⱼ = Δt ρ²g (hᵢ⁴−hⱼ⁴)/(12 μface)  [kg].

The face length cancels the derivative spacing. μface is the arithmetic mean of adjacent viscosities. Every edge debits and credits the same mass and donor fraction of every label and sensible energy. This first-order advection introduces numerical mixing. No physical dye diffusion is assumed. The model tracks contributions to a patch without claiming trajectories. An exact map of original tissue cells through the tray would additionally require the source vector of each entry packet and the subsequent tray mixing weights. Individual upstream cells cannot be recovered from the two aggregate labels alone.

Let A=d², Eᵢ=mᵢcpTᵢ after advection, Pᵢ the plate temperature at the start of the step, C its areal heat capacity, kδ its sheet conductance, H the vertical oil coupling and B the coupling to a controlled bath at Tᵦ. One step exchanges

    Qᵢ = Δt H A (Pᵢ−Eᵢ/(mᵢ cp))
    Eᵢ' = Eᵢ + Qᵢ
    C A (Pᵢ'−Pᵢ) = Δt [kδ Σⱼ(Pⱼ−Pᵢ) + B A (Tᵦ−Pᵢ)] − Qᵢ .

There is no additional film-to-air or lateral Fourier heat flux in the oil. Added sensible heat has the upstream liquid datum at 0 °C. All liquid remains mobile. The plate represents a separate, finite downstream receiver.

For gravity alone the update is a convex combination of neighbour depths under the stated bound. The depth maximum cannot increase and the minimum cannot decrease in the absence of interventions. Set Δt at most 0.8 divided by the largest of 4ρg hmax³/(3 μmin d²), HA/(mmin cp) and (4kδ + A(H+B))/(CA). Equal substeps also respect a requested ceiling. Invalid inputs, transfers below resolvable depth and excessive substep counts are refused. No clipping of mass, negative labels or work. Seconds per step concern prediction accuracy. Playback is independent.

Mechanical storage is V=Σ mᵢg hᵢ/2 relative to a flat bed. Per step the discrete viscous loss is g[Σedges Δmᵢⱼ(hᵢ−hⱼ) − Σcells (δmᵢ)²/(2ρA)] with δm the net update. It equals the drop of the quadratic potential and is removed by an external sink. Count it separately from heat. In the reference, initial 3.813 µJ plus 198.908 µJ loading work balances 188.731 µJ stored and 13.990 µJ dissipated.

## Design register and limits

| Input | Value and applicability |
|---|---|
| Oil | 900 kg/m³, 2010 J/(kg K), nominal 0.020 Pa s. Transferred [Lipids III design estimates](../lipids-iii/Decant.md). Fixed density and heat capacity. No phase change. |
| Tray | 240 × 160 mm. 12 × 8 cells and 24 × 16 refinement. Fixed prewet 0.15 mm over the full area. Both plate and oil start at 70 °C. Chosen initial condition, no inference of self-wetting. |
| Plate coupling | C = 12,000 J/(m² K), kδ = 0.06 W/K, H = 15, B = 20 W/(m² K), bath 80 °C. Design contrasts with 460.8 J/K total heat capacity and C/B = 600 s time scale. No identification with particular cookware or measured interfacial resistance. |
| Clock | 0.5 s ceiling, 0.125 s temporal control. The standard run uses 21,872 substeps. Sample every 60 s including the just-applied delivery. Each sensitivity trial starts from a fresh control. |
| Thermal dependence | [Goodrum et al.](https://doi.org/10.1016/S0961-9534%2802%2900136-8) measured animal-fat apparent viscosities at several temperatures and shear rates. The separate sensitivity interpolates log μ linearly through the 1/s pure-tallow fit evaluations 0.030800 and 0.016223 Pa s at 54.4 and 85 °C from [the earlier register](../lipids-iii/Decant.md). The code rejects excursions in that trial. It has no shear response. Incoming packets in the reference span approximately 58.72–89.41 °C, beyond this restricted range, so the main tray retains the constant trial viscosity. |
| Free surface | [Bonn et al.](https://doi.org/10.1103/RevModPhys.81.739) discuss wetting dynamics. [Fedorchenko and Hrubý](https://doi.org/10.1063/5.0035547) observed thermocapillary dry spots in heated sunflower oil. Neither gives a transferable bovine wetting calibration. Gravity dominates a capillary curvature gradient only for sufficiently large horizontal scale L compared with √(σ/ρg). The shear-driven flux h²∇σ/(2μ) can compete with gravity even on a shallow slope. Neither curvature nor a surface-tension gradient is computed here. No emergent dry contact, contact-angle law or merging drop boundaries. |

The viscosity-only experiment releases 1.44 g at 60 °C over a central 40 mm square into a separate 0.2 mm starter at 60 °C above an 80 °C plate. At 120 s the RMS distance of that addition from centre is 35.903 mm for constant μ, 35.757 mm for the heated secant and 34.554 mm for the secant with plate transfer disabled. Mean oil temperatures are 78.886, 78.871 and 60 °C. A single radius cannot estimate thermal and rheological laws simultaneously.

## What changes and what stays uncertain?

| Three-hour case | Peak depth mm | Plate range K | Oil mean °C | Oil from opposite well on each half, summed mg |
|---|---:|---:|---:|---:|
| Main | 1.129080 | 0.09735 | 80.24878 | 0.25078 |
| 10 mm pitch | 1.129080 | 0.10060 | 80.24893 | 0.18700 |
| Short steps | 1.129080 | 0.09738 | 80.24894 | 0.25079 |
| Six equal pulses per minute | 1.067584 | 0.10234 | 80.22207 | 0.25112 |
| No oil–plate exchange | 1.129080 | 0 | 85.72688 | 0.25078 |
| No lateral plate conduction | 1.129080 | 0.85881 | 80.24885 | 0.25078 |

The cumulative plate-to-oil exchange changes sign between 78 and 79 minutes. At 3 h the net transfer is 401.506 J **from oil to plate**. Many arrivals exceed the bath temperature. The average temperature alone hides the plate heterogeneity. With constant viscosity the hydraulic solution is independent of heat, verified by equal depths and source contrasts under both thermal controls.

The six-pulse alternative retrospectively divides each known minute's mass and energy between six evenly spaced admissions. This is a different input schedule. It cannot recover the true sub-minute history. A large peak change under that operation, despite close timestep agreement, exposes a sampling limitation. A second limitation is the approximately 25% difference in opposite-half provenance on doubling spatial resolution. Almost symmetric loading suppresses the signal. The mixtures of adjacent cells and tiny numerical tails must not be interpreted as observed crossings. The file column distinction_g is Σ |westᵢ−eastᵢ| over cells after binning both origins by well. It measures spatial segregation at the recording scale.

## Future basting begins with a conservative transaction

[PanIV](PanIV.java) branches **after** the recorded experiment. Stage 0 is the ending tray plus a separate, already wetted 40 × 40 mm test patch 60 mm higher. The patch carries its own additional 0.216 g starter, oil and support both at 60 °C. Draw half of each cell at the west landing site and add to four corresponding target cells. Repeat from the east site at the same simulated time. Stage 3 then evolves both for 30 s with no further intake, retaining the tray bath and insulating the target from its bath.

| Cumulative at patch | Transferred g | Sensible J | Required ideal work µJ | Patch oil mean °C |
|---|---:|---:|---:|---:|
| After west draw | 0.812937 | 133.554 | 475.026 | 77.172 |
| After both draws | 1.625875 | 267.108 | 954.554 | 79.185 |
| After 30 s | 1.625875 | 267.108 | 954.554 | 75.852 |

An earlier single-draw control followed by a 30 s dwell reached 72.198 °C. It is an alternative history. The two-draw patch receives 0.349438 g west background, 0.463498 g west enriched, 0.349995 g east background and 0.462943 g east enriched, with only a numerical trace of the donor starter. The resulting tray contains 34.838247 g and the patch 1.841875 g, including its own starter. During the dwell the patch oil loses 12.339 J to the finite target support.

For a draw δm, the signed external work is δm g times the difference between mean added and removed layer heights, including bed elevation. Both local loading ledgers use the local bed datum. Add the cross-bed lift term once to compare combined potentials. The work column is the cumulative combined amount repeated on both bed rows. A transaction checks source, destination, remaining wet depth and compatibility before debiting. There is no retention, splash, transfer time or heat loss on the tool. The receiver is another film on a finite plate, **not yet a food surface**. No benefit to cooking is assigned.

Future DCW actions require a recorded event ID, step and ordering, validated source and target geometry, a common evolving origin dictionary, per-phase and tool inventories, draw and delivery weights, boundary work, travel time and thermal exchange. Commit coupled updates atomically at the fixed solver step and preserve the parent branch. A new food surface requires an independently supported deposition, absorption and re-release law carrying all tracers. Calibration requires mirrored tracer challenges with known pulse histories, depth and surface temperature maps, contact-angle hysteresis, viscosity at operating shear and oil-specific surface tension versus temperature. Independently assay retained and spilled material.

## Verification

The Core tests check static equilibrium, agreement with the inherited one-dimensional solver when invariant across one axis, thermal exchange, lateral conduction, transfer failures, near-depletion, interpolation bounds and numerical invariance to the number of labels.

An additional weak cosine perturbation in both dimensions about 1 mm has continuum projected amplitude ratio exp[−ρg h₀³ π²(1/Lx²+1/Ly²)t/(3μ)] ≈ 0.37418661 after 12 s in linear theory. Relative initial amplitude is 10⁻⁴. With 0.005 s timesteps, absolute deviations from that ratio fall from 0.015635 to 0.003847, 0.000905 and 0.000170 as the grid grows from 6 × 4 to 48 × 32. At fixed 24 × 16, reducing steps from 0.04 to 0.005 s reduces error against the semidiscrete linear solution from 0.000602 to 0.0000751. The independent discrete eigenvalue check differs by at most 6.60 × 10⁻¹⁰ across 16 cases. Nonlinearity remains in the Java solution.

After CatchIV, run java PanIV OUT using the study classpath, then python3 -IB research/lipids-iv/film-iv.py OUT. The [independent audit](film-iv.py) checks all 17,376 fields against the inlet and integrated ledgers. Five 60 s blocks are solved again in Python starting at the previous recorded field, using fourth powers and donor tag sums. Maximum deviations over those endpoints were below 2.85 × 10⁻¹³ K and 2.03 × 10⁻¹⁵ g per label. The worst combined heat residual across transfer stages was below 3.21 × 10⁻¹⁰ J. These are numerical checks. No corresponding laboratory experiment has been performed.
