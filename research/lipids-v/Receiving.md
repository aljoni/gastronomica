# Lipids V · What reaches a second surface?

The reference run delivered **5.435555 g** in three pours. At three hours the test patch held **3.750828 g** including **0.353076 g** of its original liquid. Of the liquid still there from the collection cups, **0.128299 g** had passed through the tool onto the patch at least twice. Counting every pour as new material would miss both runoff and recirculation.

These are numerical results for three insulated vessels and a prescribed handling schedule. The patch is an inert test surface with its own finite support. This calculation makes no change to the specimen, outlet pressure, recovery history or upstream thermal state. It gives no estimate of food uptake, evaporation or the effect of basting on cooking.

## Boundary and clock

[RunV](RunV.java) records the two cups together in `water_g`, `lipid_g`, `tag_water_g`, `tag_lipid_g` and `exit_J`. The last field is the **total** sensible enthalpy exported by [Coupled](Coupled.java), summed across liquids and outlets. For every consecutive pair of records [receiving.py](receiving.py) differences those five fields, converts g to kg and adds just one packet. The enriched fraction belongs to the corresponding phase total. The complement is background. No individual outlet or phase temperature can be recovered from these fields.

Packets wait in ideal insulated collection until the later record. There are 181 intervals per history in this run. The extra reading when the centre first reaches 70 °C divides one minute into two shorter intervals. All 181 are used, including continuing well discharge after 9,000 s. This timing approximation can delay admission by up to 60 s. In a combined budget the downstream import cancels the upstream export. Adding the historical cup totals again would count the same liquid twice.

Each case starts from the same receiver, tool and patch conditions. In both arms first exchange heat up to the event time, then admit any packet, then perform the scheduled transfer in the basting arm alone. Record states after the operation. In the unchanged arm the receiver still collects and exchanges heat. The tool remains empty and the patch keeps its starter at 60 °C. Both arms stop at 10,800 s.

## Parameter register

The liquid heat capacities and sensible heat datum are inherited from the upstream numerical model for consistency. All downstream dimensions of the experiment below are **hypothetical design inputs**. No observations were used to select or fit them.

| Vessel | Support heat capacity J/K | Conductance W/K | Initial support K | Initial liquid kg |
|---|---:|---:|---:|---|
| Receiver | 120 | 0.08 | 343.15 | Empty |
| Tool | 24 | 0.20 | 328.15 | Empty |
| Patch | 32 | 0.04 | 333.15 | 0.0005 water and 0.0002 lipid at 333.15 K |

Start one cycle at each of 4,800, 7,200 and 9,000 s. Each move takes the stated fraction of **all** donor liquid and the same fraction of every mass label and of its sensible enthalpy.

| Seconds after start | Action | Donor fraction |
|---:|---|---:|
| 0 | Draw from receiver into tool, mixing with previous residue | 0.20 |
| 12 | Deposit from tool onto patch, leaving the balance on the tool | 0.90 |
| 48 | Return mixed patch runoff, including starter, to receiver | 0.25 |

The loaded tool exchanges heat with its own support during the 12 s dwell. The remaining liquid stays there through the next draw or the end. Runoff occurs 36 s after deposition. There is no loss in transit. The schedule prescribes splits and times without resolving hydraulic selection, tool geometry, gravity, actuator work or droplet trajectories. This lumped experiment uses a common elevation and replaces the spatial tray in [Lipids IV](../lipids-iv/Pan.md). Its temperatures and transfers do not update that tray.

## Liquid and support budgets

Water and lipid keep distinct masses. Each vessel has one liquid temperature by assumption, with instant thermal equilibration on mixing. A uniform draw samples both phases proportionally. This rule makes no prediction about separation or emulsification. Define the liquid heat capacity C = 4180 m<sub>w</sub> + 2010 m<sub>l</sub> in J/K for masses in kg. Sensible enthalpy H in J uses 273.15 K as zero, so T = H/C is in °C. An empty vessel has no liquid temperature and exchanges no heat.

For support capacity S, support temperature P in °C and conductance G, the isolated two-body exchange over a fixed-mass interval Δt is exact for constant C, S and G.

    b = 1/C + 1/S
    Q = (P − T) [1 − exp(−G b Δt)] / b
    H′ = H + Q
    P′ = P − Q/S

Positive Q heats the liquid. There is no separate phase heat history after mixing. Summing H and all support energy changes must give initial patch enthalpy plus cumulative `exit_J`. In the reference basting arm the three liquid inventories hold 4,932.0402 J and their supports have gained 908.7747 J. Their sum equals 149.5200 J starter plus 5,691.2949 J imported within rounding.

Every phase carries three disjoint origins, background, enriched and patch resident. Each has subgroups indexed by the count of completed tool-to-patch deliveries. New cup liquid and starter both begin at zero. Only deposition increments this count. An original resident can therefore leave and return without becoming a cup contribution. The count follows the liquid on runoff. These are pooled inventories, with no inference of individual trajectories.

## Conditional results

In the reference history (`fast`), the second draw of 2.036026 g joined 0.088912 g left on the tool. The next delivery was 90% of that combined stock. The last column below gives the temperature of the poured packet before mixing on the patch.

| Draw time s | Draw g | Deposit g | Left on tool g | Runoff g | Deposit °C |
|---:|---:|---:|---:|---:|---:|
| 4,800 | 0.889118 | 0.800206 | 0.088912 | 0.375051 | 64.798 |
| 7,200 | 2.036026 | 1.912444 | 0.212494 | 0.759399 | 70.269 |
| 9,000 | 2.812956 | 2.722905 | 0.302545 | 1.250276 | 72.346 |

At 10,800 s the unchanged patch in **every** history has zero cup contribution. The table gives cup contributions on the basted patch only. The repeat columns are subsets. The final column gives the temperature of **all** liquid there, including the starter.

| History | Water g | Lipid g | Repeat water mg | Repeat lipid mg | Patch °C |
|---|---:|---:|---:|---:|---:|
| fast | 2.975183 | 0.422569 | 115.622 | 12.677 | 63.607 |
| slow | 1.469170 | 0.164075 | 30.068 | 2.082 | 61.400 |
| oilsealed | 3.162774 | 0 | 124.093 | 0 | 63.553 |
| watersealed | 0 | 0.508279 | 0 | 18.242 | 59.854 |
| cap | 3.580102 | 0.092238 | 137.151 | 2.090 | 64.215 |
| blocked | 2.758959 | 0.351760 | 97.155 | 8.089 | 63.277 |

Of the reference cup contributions on the patch, 43.745 mg water and 297.510 mg lipid came from enriched sites. Across all six arms with intervention, the fixed transfer fractions leave 252.197 mg resident water and 100.879 mg resident lipid there. Of these totals, 41.259 and 16.504 mg respectively have left and returned. This invariance follows from the prescribed fractions.

In `watersealed` the first runoff sent 125 mg of resident water to the receiver. The second draw thus carried 25 mg water even though the cups had delivered none. All three pours in this case were below 60 °C after tool contact, at 55.152, 56.239 and 57.627 °C. Under these settings adding recovered liquid can cool the patch. No temperature effect on the specimen follows from that result.

## Reproduce and check

From the source root, run with Python 3.9 or later and the standard library. The output directory must be new, outside the input tree, with an existing parent.

~~~sh
python3 -IB research/lipids-v/receiving.py /absolute/path/to/View/history.csv /absolute/path/to/Baste
~~~

* `summary.json` gives the input SHA-256, settings, endpoint liquid temperatures and maximum absolute errors for 12 arms.
* `transactions.csv` gives the 54 moved packets, with delivery counts updated on deposition.
* `states.csv` gives 396 inventories at opening, nine event times and closing. Each vessel reports liquid and support temperatures, liquid J and accumulated heat from its own support. Blank liquid temperature means dry.

For each phase, `tag_` is enriched mass, `resident_` is original patch material and `resident_returned_` is the part of that material delivered at least once. `applied_cup_` measures cup material delivered at least once and `repeat_cup_` the part delivered at least twice. These columns overlap. Never sum them as additional mass. Tiny enriched traces below the upstream balance uncertainty have no resolved physical interpretation.

After each dwell, feed and move, the program compares the stocks by phase and origin with the original cumulative record plus starter. It checks mass weighted by visit count against the separate ledger of all deposits and balances the combined heat. A second calculation compares each vessel’s enthalpy and support change with net transfers between saved states. At every cycle boundary it independently applies this whole-cycle map to total, enriched and resident inventories, after including any new catch in the receiver.

    [ receiver′ ]   [ 0.845  0.225  0.25 ] [ receiver ]
    [ tool′     ] = [ 0.020  0.100  0    ] [ tool     ]
    [ patch′    ]   [ 0.135  0.675  0.75 ] [ patch    ]

Column sums are one. A separate second-visit check uses 0.18 × 0.25 × 0.18 of the first cycle's cumulative cup mass. Starter that has never left the patch is 0.75³ of its initial mass. Further checks cover a dry tool, zero conductance, analytic two-body temperatures, zero and complete transfers, complete recirculation and invalid inputs. Failures stop the run before results are written.

Across the 12 arms the largest stock or visit discrepancy was below 7.38 × 10⁻¹⁸ kg. The whole-cycle map agreed within 5.21 × 10⁻¹⁸ kg. The largest system and local heat discrepancies were below 3.64 × 10⁻¹² J and 2.96 × 10⁻¹² J respectively. Acceptance thresholds are 10⁻¹³ kg and 10⁻⁸ J. These checks test the numerical bookkeeping. The imposed fractions, equilibration and conductances still need measurements before application to a real surface.
