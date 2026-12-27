# Continuing an occupied kitchen with communicating cavities

[ConnectedRestart](ConnectedRestart.java) puts four independently owned vessels on the same kitchen clock. The experiment tests how an ongoing material calculation survives a checkpoint, a change of exposure and an alternative history. A second Java process resumes the states. A separate [Python check](restart_check.py) reads recorded observations and reconstructs contact routes, inventories and energy terms. Both trajectories use the same Core. Agreement here provides computational verification only.

## What the kitchen owns

| Owner | Body frame | Preparation |
|---|---|---|
| column | GCS1 | [Phase IV column](../iv/SeparationStudy.java), 16 axial cells |
| rings | GRA1 | [Phase V annular model](../v/SpatialStudy.java), four rings of 16 axial cells |
| main | GRA2 | [Connected preparation](ConnectedStudy.java), four rings of 16 cells, four axial damage bands per ring |
| moved | GRA2 | Identical initial frame to main, separately admitted and later moved |

Each admission books a separate material inventory and finite cup. The two GRA2 preparations have identical bytes until their exposure histories diverge. Branching the entire kitchen duplicates the numerical experiment with independent accounts. No specimen is divided.

The [kitchen](../../engine/core/src/main/java/org/gastronomica/Kitchen.java) retains the GKI1 and GKI2 formats. Its GKI2 envelope includes the clock, ownership, pending order, operation receipts, chamber and occupied vessels. The GRA2 frame extends the spatial state with its [cavity law](../../engine/core/src/main/java/org/gastronomica/CavitySystem.java), face stress, energy and reaction histories, coupling energy, pressure maximum, active routes, event counts and cumulative gas traffic. The embedded material frames carry geometry, thermal and gas inventories, fracture and adhesion history. Restoration checks saved links against geometry and recovers connected-component labels from that graph. Component labels describe current connectivity. Material ring and cell indices persist through mergers and separations.

Use `Kitchen.restore(bytes)` then `k.bodyFrame(id)` for the stored occupant. `AnnularBody.restore(k.bodyFrame(id))` gives an independent spatial copy. Check `cavityLaw()` before calling `faces()`, `links()` or `communication()`. Earlier annular frames lack this extension. Inspect columns with `k.body(id)`, annular profiles with `k.rings(id)` and whole-vessel balances with `k.bodyBalance(id)`. Hold the exact source revision with its manifest. Schema and CRC checks are intended for trusted local research checkpoints. Future commands remain subject to the compatibility checks at execution.

## Controlled history

Use the reference preparation and oven operating conditions from the standalone study. The chamber has 1,800 s of preheat at the 210 °C setting and a 10 s loading interval before kitchen time zero. The empty preheat cup supplies the metal starting temperature, then remains outside. The chamber runs at 8 Hz, preparations at 4 Hz and the kitchen clock at 1 Hz. Each preparation reads the chamber before its substep. This is an imposed one-way boundary. Four cups do not increase the load on the chamber controller. The budget counts the resulting external heat and gas exchange at each preparation.

| Elapsed seconds | Event |
|---:|---|
| 0 | Admit the chamber and all four occupied vessels. |
| 480 | Save `mid.gki` with six exposure changes pending. Branch before opening the door. Test rejected operations on a separate copy. |
| 480–500 | In the intervention only, open the door. Save `pulse.gki` with the closing command pending, then close after 20 s. |
| 660, 700, 820 | Move the second connected preparation to the prescribed room boundary, save `rest.gki` in the control at 700 s, then return that preparation to the oven. |
| 960 | Move the second preparation back to the room. |
| 1200 | Transfer main, column and rings to the room in that order. The chamber keeps advancing. |
| 1500 | Save `closed.gki` and `opened.gki`. |

An invalid division after a door change and a move must roll back the batch byte for byte. A future unsupported export must roll back elapsed time and the full agenda as well. The [focused tests](../../engine/core/src/test/java/org/gastronomica/KitchenCavityTest.java) include warm admission with existing gas traffic, different clock rates, queued and mixed schemas, branching, and an incompatible active aperture even after recomputing both enclosing CRCs. This integration supports whole-vessel exposure changes. Blending, subdividing and remeshing connected preparations remain unsupported.

## Read the evidence

* `prior-*.csv` covers 0–460 s. The `closed-` and `opened-` series each cover 480–1500 s inclusive. Observations are 20 s apart. The first process uses advances of up to seven ticks. The second restores the shared checkpoint and compares both continuations byte for byte with different grouping. It also restores the door and rest checkpoints separately and advances each directly to its terminal tick.
* `accounts` records clocks, owners, signed exchanges, event counts and frame hashes. The chamber has a prehistory. Only changes after admission enter the kitchen flow ledger. Chamber vapour and thermal stores are included. The reported kitchen boundary heat deducts atmospheric expansion work. `bodies` records species totals and material state, including the sum of cell enthalpy, gas internal energy and matrix elastic energy. Add cup heat, fracture energy, spatial distortion, face and gravitational stores once. The gas contribution uses the existing Core convention of gas enthalpy minus pressure–volume work.
* `channels` contains cumulative intercell traffic, counts, the current maximum linked pressure difference, historical pressure maximum from graph updates, and stored energies. `face_J` includes `coupling_J`. Internal traffic is an absolute integral and can count the same mass repeatedly. It does not enter the external budget. `faces` includes reclosed damaged sites. Gas mass, pressure, temperature and gas volume belong to the entire associated cell including pores. Slit volume is already included in gas volume. Mechanical reactions belong to the mechanical solve, while reported pressure includes subsequent gas exchange. The two can differ.
* `law.csv` gives the reference assumptions. The checker constructs inter-ring routes from vertical overlap exceeding the seal length and caps each aperture at the throat length. It checks exposed edges against adjacent heights or the rim. In `ports`, node index = 16 × ring + cell. Negative destinations −1 and −2 denote inward and outward atmospheric routes and do not join components. Flood fill labels each open component by its smallest node. Closed sites have group −1.
* The checker recomputes pressure–volume consistency for the affected cells and reconstructs the lateral energy from differences in opening volume divided by initial band volume. The initial band volumes follow from the independently assigned 3.5% gas fraction and initial gas stock. Gravitational storage uses the model's fixed initial dead load. Face spring work and individual cell energies use the recorded constitutive state. Comparing inventories with those terms tests accounting, without independently validating the constitutive laws.

At 480 s the reference preparation had four damaged sites, two active inter-ring links and two communicating components. Three openings and one closure had already occurred. At 700 s in the control, the main preparation had four components and the resting preparation had two. Across the sampled histories, the maximum absolute kitchen residuals were 5.28 × 10⁻¹⁶ kg or less and 8.34 × 10⁻⁸ J or less. The 16 comparisons with Phase IV and V cover depth at 600, 1200 and 1500 s and mass at 1200 s for each arm and earlier model, at published precision. The full run also compares the main preparation at 76 control times and 52 intervention times with the standalone simulation.

## Pressure at the mechanical solve and at the recorded endpoint

[EndpointProbe](EndpointProbe.java) asks whether one can read the final gas pressure as the force balancing the recorded structural stress. **The two come from different stages of a step.** First the mechanical solve balances matrix and gap responses. Then the global shape and lateral energy correction changes temperature. A final split gas sweep can exchange mass and enthalpy without repeating that mechanical solve. The checkpoint stores that full endpoint for the next step.

Each of five 1,500 s calculations uses the same 4 Hz preparation and chamber protocol as the standalone study. A site-step is a quarter-second interval at a material site with a rupture already present at the start, including reclosed faces. Newly created surfaces enter the comparison on the next step. The probe reconstructs end pressure twice from consecutive exported material readings. It uses the matrix stress increment and, separately, the new face spring stress, viscous term, neighbour coupling with previous neighbour strains, fixed load and unilateral contact reaction. The viscosity coefficient is on its 50 °C plateau for the damaged sites used here. The probe requires both reconstructions to agree within 10⁻⁵ Pa. Their largest discrepancy was below 1.46 × 10⁻¹⁰ Pa. This checks the local discrete force equation under the assigned laws.

| Arm | Site-steps | Mean absolute gas–mechanical difference (Pa) | Maximum (Pa) | Time of maximum (s) | Above 1 kPa |
|---|---:|---:|---:|---:|---:|
| closed | 36,115 | 117.02 | 2,211.68 | 741.00 | 943 |
| opened | 35,972 | 120.36 | 2,232.53 | 748.25 | 763 |
| blocked | 34,710 | 0.000002 | 0.000144 | 929.50 | 0 |
| wide | 35,679 | 295.93 | 5,960.67 | 900.50 | 2,215 |
| internal | 35,906 | 115.64 | 3,599.55 | 962.50 | 1,256 |

These differences are a numerical consequence of split updates. They are distinct from pressure differences across two neighbouring gaps. With the added ports blocked, the remaining mismatch is small. The 1 kPa count describes the observed discrepancy and carries no physical acceptance threshold. The means weight each eligible site-step equally. They do not weight by area or gas volume. This comparison cannot determine the real pressure field in a batter.

### Additional work terms

Let g be a site's gap volume, V its initial condensed band volume and ε = g/V. Let J be the pair coefficient in the stored lateral energy J(εᵢ − εⱼ)²/2. At a given step the neighbour strain is held at its previous value during each local solve. The difference between the sum of local endpoint forces times displacement increments and the exact change in lateral storage has the following positive contribution per linked material pair.

~~~text
Q_link = J (Δεᵢ + Δεⱼ)² / 2
Q_close = reaction_pressure × previous_gap_volume
~~~

Here the links are structural couplings between corresponding material bands. They may exist even when no gas route connects the two cells. The closure term follows from a nonnegative reaction active only at zero new gap. Both terms have units of joules. For each step the probe reconstructs the following accounting identity across all ruptured sites.

~~~text
Σ(mechanical gauge pressure × Δg)
  = Δ(face spring + lateral + gravity storage)
    + face viscous dissipation
    + face spring end-point quadrature defect
    + Σ Q_link + Σ Q_close .
~~~

The worst absolute per-step difference across all five arms was below 5 × 10⁻¹⁶ J. For the closed arm, Core's existing spring quadrature meter reached 0.00397424 J for matrix and faces combined, including 0.00184666 J for the faces. The independently evaluated neighbour and contact terms were 0.000159109 J and 0.000030039 J respectively. They explain differences between endpoint pressure work and the increment of recoverable energy for this integration scheme. They must **not** be added as extra losses to the kitchen energy account. The calculation makes no inference about a physical dissipation law at impact.

### Diagnostic files

* `endpoint.csv` gives each complete arm. `endpoint-blocks.csv` contains 375 consecutive 20 s summaries. Within each row, counts, integrals and extrema refer to that interval. End-state depth, mass, storage and link counters are snapshots. Missing maxima and means denote no eligible sites. `mechanical_Pa` and `final_Pa` are absolute pressures at the site and instant of the largest absolute discrepancy. `endpoint.txt` reports the largest reconstruction errors.
* `face-loads.csv` records all 49 damaged sites across the five arms at 1200 s, with zero-based ring and cell indices. The solved **gauge** pressure is spring + viscous + lateral + dead − reaction, in Pa. Final gauge pressure is the gas reading less 101325 Pa. `pre_area_m2` is the annular footprint during the mechanical solve. `post_area_m2` is the footprint at the subsequent recorded geometry. The old and new gap volumes refer to either side of this step. These are local pressures conjugate to changes in gap volume. Pressure times area gives a diagnostic force scale. It does not establish a shell, a load path to the vessel, or global vertical equilibrium. Repeated sites through the depth cannot simply be counted as separate supporting areas.

## Reproduce

Run [the full protocol](run.py) to include the standalone comparison. For focused checks use JDK 21, Python 3.9 or later, a POSIX shell and a fresh output directory. From the repository root run

~~~sh
d=../connected-continuation
mkdir "$d" && mkdir "$d/classes"
find engine/core/src/main/java -name '*.java' | sort > "$d/files"
javac --release 21 -encoding UTF-8 -Xlint:all -Werror -d "$d/classes" @"$d/files" \
  kitchen/iii/ExpansionStudy.java kitchen/iv/SeparationStudy.java kitchen/v/SpatialStudy.java \
  kitchen/vi/ConnectedStudy.java kitchen/vi/ConnectedRestart.java kitchen/vi/EndpointProbe.java
cp6="$d/classes:engine/core/src/main/resources"
java -Xmx400m -cp "$cp6" ConnectedRestart prepare "$d/kitchen"
java -Xmx400m -cp "$cp6" ConnectedRestart resume "$d/kitchen"
python3 -B kitchen/vi/restart_check.py "$d/kitchen"
java -Xmx400m -cp "$cp6" EndpointProbe "$d"
~~~

For the standalone comparison, append the full study's `traces.csv` path to the Python command on first use. The focused run alone omits that comparison. The [existing CLI commands](../v/Restart.md#reproduction) work with the local Phase VI build. Continue `mid.gki` or `rest.gki` to absolute tick 1500 and compare the resulting bytes to `closed.gki`. For `pulse.gki`, compare to `opened.gki`. Older binaries cannot resume GRA2.

Research only. No assessment of food safety or suitability for consumption. Conceived and directed by Alex Nicholson. Developed with substantial AI assistance from OpenAI Codex and ChatGPT.
