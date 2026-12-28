# Lipids V · Water and lipid in a fixed specimen

Open **Inspector.html** locally in a browser with JavaScript, Canvas and `DecompressionStream` support. The page contains all six three-hour histories in one compressed record. No server, network, Python installation or running solver is required to view it. Playback cannot add an intervention, change the model or alter a saved experiment.

## Compare two histories

The page starts at 90 minutes with **Step to 90 °C** on the left and **75 min ramp** on the right. Both specimens started at 55 °C. At each time the centre reading averages eight central cells. It can differ from the temperature at the individual probe. Choose either history directly or use **Swap A/B** to reverse the comparison. The plotted difference is B minus A, calculated before display rounding.

| Recorded history | Case ID | Change from the reference |
|---|---|---|
| Step to 90 °C | fast | Reference with dispersed enriched cells and air set to 90 °C at the start |
| 75 min ramp | slow | Air rises from 55 to 90 °C over the first 75 minutes |
| Lipid paths closed | oilsealed | Lipid can become mobile in a cell but cannot cross specimen faces |
| Water paths closed | watersealed | Water can become mobile in a cell but cannot cross specimen faces |
| Fat-rich cap | cap | All enriched cells occupy the top layer |
| West restriction | blocked | The West outlet operates at 2% conductance from 60 to 120 minutes |

At 150 minutes all six specimens lose plate contact and stop feeding the wells. The air returns to 55 °C. The plate can still exchange heat with liquid in the wells, which can continue delivering to the cups. A dashed vertical line marks this boundary on each trace.

### Three useful checks

1. Choose **Mobile lipid** and compare the reference with **Lipid paths closed**. Move to X = 5, Y = 3, Z = 2. At 90 min this is cell 233 in both runs. Read the two mobile inventories, then select **Lipid in cups** under System. The inventories and the catches answer different questions.
2. Choose **West restriction** for B. Set Field to **Gauge pressure** and System to **West well pressure**. Seek to 60 and 120 minutes, then advance one sample at a time. Compare the West and East cups and stored masses below the plots. A well pressure describes a storage node beneath the specimen. A cell pressure describes the chosen reference location.
3. Compare **Fat-rich cap** with the reference. Rewind and choose **Enriched origin · lipid**. Switch the plane to Z and move through the layers. Advance to the hold and compare the local mass of this origin with its share of each cup. Enriched sites differ between these two runs, even at the same cell index.

## Move, slice and read

Drag either block to rotate both, or focus it and use the arrow keys. **Reset view** restores the initial camera. The signed axis labels under a block indicate which sides face the viewer. Select any exposed face or flat section square to probe the same coordinate in both specimens. The X, Y and Z sliders also move the probe. Cell indices start at zero. X varies fastest. Z increases upwards. Each cell is a 10 mm cube in a fixed 12 × 8 × 8 reference grid. Cell centres are half a pitch from their nearest faces.

**Plane** names the normal first, followed by the axes of the section. For instance, Y · XZ shows X horizontally and Z vertically. The highlighted slider moves the section. With **Cut** enabled, the renderer removes cells between the camera and the selected layer. Rotating through that layer reverses which side is visible. The dashed box marks the full reference extent. With **Cut** off, the complete outer shell may hide the selected cell. The flat section stays visible and aligned with the probe.

Both runs use one colour scale. **All times** spans both complete histories. **This sample** rescales the pair at each recorded boundary. Net flows use symmetric limits about zero. A constant field uses the middle colour. The renderer paints each exposed face with its own recorded value. Rotation changes the projection only.

| Quantity | Meaning |
|---|---|
| T, α, pressure | Cell temperature in °C, hypothetical irreversible change on a 0 to 1 scale, gauge pressure in Pa |
| Wr, Wm, Lr, Lm | Retained and mobile water, then retained and mobile liquid lipid, in mg per cell |
| Wtag, Ltag in the grid | Water and lipid from initially enriched cells, currently retained or mobile at the selected site, in mg |
| Wout, Lout | Net outward water and lipid flow across all faces during the last solver step in mg/s. Negative means net inflow. At zero time there is no preceding step |
| Wtag, Ltag in System | Cumulative delivery from the enriched class to the two external cups, in g |
| West and East | Cumulative water and lipid in each cup, including enriched subsets, in g. Each well reports combined liquid storage in g and gauge pressure in Pa |

Enriched mass is a subset of the relevant inventory or delivery. Adding it again would double count it. Each cup share uses its own cumulative water or lipid total. For both cups together the denominator is the sum for that liquid. A dash in a share column means no collection. The two well pressures have no combined value. Origin labels identify pooled classes. They cannot establish an individual source cell, a trajectory or a droplet history.

## Clock and record

Use **Play** or **Pause**, the first and last sample buttons, or the adjacent previous and next buttons. Seeking with the timeline or a history pauses playback. The timeline advances one five-minute record at a time. Space toggles playback when the page body has focus. Hiding the page pauses playback.

The clock counts simulated seconds. The separate displayed-sample label identifies the latest completed record. At 12×, one 300 s interval takes 25 real seconds. At the initial 300× it takes one second. Playback speed is unrelated to solver throughput. Both charts hold samples as steps. The cell trace follows changes to Field and can then be selected independently. No state is interpolated between the 37 samples. The finer history in the study directory is outside this replay.

**Cell CSV** and **System CSV** export both chosen runs across all 37 samples. **Grid CSV** under the final disclosure exports both 768-cell grids at the displayed sample. The CSVs use recorded numerical values before display rounding, the case ID, arm and time in seconds. Grid and probe rows include indices and cell-centre coordinates in mm. The original **view.json** download preserves the source bytes. Its SHA-256 appears alongside the download and is checked on opening when Web Crypto is available.

The page visualises conditional numerical predictions. The reference geometry is fixed. The transformation law is hypothetical. There is no evaporation, resolved tissue deformation, individual particle tracking or empirical validation of the transport model.

## Rebuild

From the repository root, use Python 3.9 or later with the standard library. Supply the directory containing view.json and a new output filename.

~~~sh
python3 -IB research/lipids-v/inspector.py /absolute/path/to/View /absolute/path/to/Inspector.html
~~~

The builder checks the six case identifiers, geometry, field order, five-minute clock, cell count, finite readings, nonnegative inventories, origin subsets and bounds and monotonicity of α. It independently compares the centre reading with the eight central temperatures, reconciles phase and origin deliveries with the two cup totals, and checks combined liquid mass across the grid, wells and cups against the opening record. Absolute serialization tolerances are 0.0001 °C for the centre, 0.0001 mg for local subsets and 0.0001 g for system quantities. These checks concern the displayed record. The separate solver audits cover phase, origin, thermal and mechanical balances.
