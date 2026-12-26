# Coupled strip experiments on the command line

Use Java 21 from the project root. The strip runner writes one JSON object per inspection and a final reading at end of input. It calls the same `StripAssembly` as other Core clients.

```sh
./gradlew :cli:installDist
runner=cli/build/install/gastronomica/bin/gastronomica
"$runner" --strip examples/laminate.strip > laminate.jsonl
"$runner" --strip --step .125 examples/laminate.strip > refined.jsonl
```

[The example](../examples/laminate.strip) is a synthetic mechanical test. One lane has two layers. A parallel lane has a softer mechanical response. Their materials use existing ingredient profiles for convenient contrast. The moduli, permeability and contractions are hypotheses, with no measured parameters for this assembly. Its initial mass is 15.168 g. After 30 s the nominal supported area fraction is about 0.805. Immediately on turning it is about 0.749 at unchanged time and food mass. A changed boundary can also change the reconstructed surface temperature instantly. The cell temperatures change when time advances. These are simulation outputs, unsuitable for food safety decisions.

## Input

Use UTF-8, one command per line. Blank lines and text from `#` to end of line are ignored. Use `-` for standard input. Set `--ingredients PATH` to extend the [catalogue](ingredients.md). The optional `--json` flag is redundant in strip mode. `--step` limits the coupling interval to 0.01–1 s, default 0.25 s. Each advance uses equal subintervals with the final time requested. Supply the same step size and command boundaries for reproducible replay. Existing [CLI scenarios](cli.md) run without `--strip`.

Begin with one strip, one to eight side-by-side lanes and one or more layers per lane. Finish the definition with one start command.

```text
strip LENGTH_M THICKNESS_M STATIONS GRAVITY_M_S2 COLLAPSE AREA_EXPONENT
lane WIDTH_M RAW_PA SET_PA CRYSTAL_PA PARALLEL TRANSVERSE ANGLE_RAD DRAIN_PER_S
layer ID KG TEMP_C CELLS PERMEABILITY_M2
start oneway|dry|pool PLATE_C H
start finite PLATE_C H CAPACITY_J_K POWER_W LOSS_W_K
```

* The script repeats a reference cross-section across 1–64 equal-length stations. Set normal gravity to zero for the free curvature control. The last two strip fields control [volume loss and area change](deformation.md). Both zero disables that mechanism. Thermal strain from the mechanical law can still bend a strip.
* Each lane takes the [mechanical law](strip-mechanics.md) in declaration order. Supply effective raw and fully transformed moduli and solid-lipid modulus increment in Pa, additional contractions as fractions, orientation relative to the long axis in radians and a reference lipid drainage rate in s⁻¹. Zero rate closes that outlet. No food name selects these parameters.
* Layer order runs from face A, initially down, to B. Enter a catalogue ingredient and the **total mass of that layer over the entire length**, in kg. Each station receives equal mass and each cell within a layer gets an equal share. Use 2–512 equal-depth cells in total per lane. Thickness and the cell count determine layer thickness. Choose masses and widths consistently with intended density. For example, the first layer in the example represents 0.12 × 0.02 × 0.002 m³ at 1040 kg/m³. Core validates the initial density. The [moisture law](moisture.md) uses its defaults with the supplied permeability, where zero disables pressure-driven water transport. Transport and reaction settings use Core defaults.
* `oneway` solves for displacement while assuming full thermal contact. `dry` feeds contact back into the boundary. In both cases water leaving the food is exported and lipid drainage is disabled. `pool` enables the shared liquid receiver and film feedback. `finite` adds a uniform plate with the supplied heat capacity, heater power and loss coefficient. The starting plate temperature also sets the initial target. In other modes the plate temperature is prescribed.
* Temperatures use °C, lengths metres and heat transfer coefficients H W/(m² K). The default air boundary is equivalent to `air 22 10 .9 .004 1200`. Broad faces see through-thickness transport. Adjacent lanes and stations share mechanics and optional pan liquid. They have no direct lateral thermal or moisture flux.

After start, use any of these commands in processing order.

| Command | Effect |
|---|---|
| `rest SECONDS` | Advance under the current conditions, including heating if on the plate. |
| `turn` | Invert the piece and solve equilibrium at unchanged time. Material indices persist. |
| `remove`, `return` | Expose both faces to air or place the piece back on the plate. The flat mechanical support remains. |
| `plate TEMP_C H` | Set plate target and dry contact coefficient. A finite plate evolves thermally. |
| `air TEMP_C H EMISSIVITY TRANSFER_M_PER_S VAPOR_PA` | Change ambient and radiant temperature, convection, emissivity, mass transfer and vapour partial pressure. |
| `butter KG TEMP_C` | Add a single [fresh charge](medium.md) in pool or finite mode. |
| `inspect LABEL` | Output a reading. Labels may include spaces. |
| `save PATH` | Write a new binary GSTR checkpoint without overwriting files. |

As an alternative to creating a strip, begin a script with `restore PATH`. This restores the assembly, its boundaries, orientation, liquid inventories and previous transfer observations. The runner's step option applies to subsequent commands. Use the Java API for initial variation along the length, general per-cell material definitions, independent station counts across pieces or full cell-level scientific output.

## Reading an observation

* `seconds`, `piece`, `referenceM`, `feedback` and `environment` describe the simulation clock, piece, reference length and thermal settings. `massKg` counts food only. `supported` is the area-weighted nominal support fraction, including when off the pan or in one-way mode.
* `shape.points` contains the solved underside nodes in metres. `shape.stations` carries strain, curvature in m⁻¹, gap, midpoint lift, dimensions, rigidity and reaction in N. Check `shape.limited` for the moderate-rotation bound.
* `transfer[j]` describes the last accepted coupling interval at station j, including signed inward heat flux in W/m² and wet fraction. It remains unchanged at an instantaneous turn. The first reading has zero cumulative elapsed time and zero transfer if inspected before advancing.
* `columns[j][k]` gives mass, water, heat-capacity-weighted mean temperature, interpolated geometric centre temperature, instantaneous reconstructed face probes and individual [moisture balances](moisture.md) for station j and lane k. A and B keep their original material labels.
* `pool` is null with exporting boundaries. Otherwise it reports actual plate conditions, collected water and lipid, evaporation and balance residuals. `pool.charge` separately tracks any added medium. The receiver's water residual excludes the independent lipid inventory. Do not count liquid transferred from food to the receiver as external loss.

Errors go to standard error with command line numbers where available. Check the exit status before analysing a streamed file. A later failure can leave valid earlier observations on standard output.
