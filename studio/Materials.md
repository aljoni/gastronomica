# From an intervention to an image

**Studio 0.1.5 · historical arm64 preview** · [Operate the spatula](Direct.md) · [Physical model](Bed.md) · [Session format](SpatialRecord.md)

In the Kitchen, select the spatial pan and switch **Mesh** on and off. Change graphics or rotate the camera while paused. This only changes the representation. A committed sweep is an explicit one-second operation. The **Inspect** plan retains the raw hexagons, a stable parcel ID and four depth readings. Mesh and field probes are the appropriate views for checking a discrepancy.

## What comes from the solver?

| Quantity | 0.1.4 | 0.1.5 ordinary kitchen |
|---|---|---|
| Centre, angle and blade motion | Oriented hexagons at computed centres | Centres unchanged. The reconstructed free edge is isotropic. Mesh preserves orientation. Tip positions determine a prescribed sweep, recorded in mm. Only the settled endpoint is shown after release. |
| Volume, depth and layer order | Column area times layer thickness, exact hexagonal prism | Same volume per column. The appearance cap interpolates depth over a revised footprint. Layer order follows flipping. Mesh retains all four heights. |
| Gap and contact | Bottom at the instantaneous gap | Same support plane. A recorded peak gap is not a current gap. Mean thermal contact is a measurement of the preceding interval. There is no resolved contact pressure. |
| Structural graph | Group label and counts, no direct material joins in the room | A read-only Core snapshot now also reports intact and previously torn neighbours, and mass-weighted thermal gel. The surface considers direct links and near-touching unset material separately. |
| Local temperature, water and transformations | Plan field, top colour, water and setting dependent gloss | Probe and field scales retained. Natural colour uses the constituent fractions, local protein change, starch transformation and browning proxy through depth. Moisture and setting drive the coating. Temperature by itself never paints a hot spot. |
| Lighting, pigment, opacity, surface finish | Illustrative | Illustrative. No optical constants were measured. The upper colour approximates transmission through layers. The final pass is opaque. |

The working experiment is still PanSheet-v1. There is no chamber, new shrinkage model or new force law in this application. The two new masks are reconstructed from existing bond records. Neither adds a solver decision or a persisted field. Physical behaviour and display colouring use composition and fields. No ingredient name selects a surface or a stroke outcome.

## Geometric reconstruction

[MaterialSurface.java](src/org/gastronomica/studio/MaterialSurface.java) works in mm. Each column has pitch p, thickness H, planar centre and basal gap. Its reference volume is √3 p² H / 2. It owns part of a support disc of radius 0.58 p, just outside the hexagon corners. Two intersecting discs of radii r and s at distance d split ownership at the radical axis (d²+r²−s²)/(2d) from the first centre. Cutting by every relevant half-plane prevents footprints from overlapping. A 96-sided inscribed boundary limits the display to the floor. The renderer does not move the column centres.

Shared endpoints are permitted on the same basal plane for each pair under one of two **display assumptions**.

- A direct surviving junction and centres within 1.04 mean pitches.
- Both thermal gel fractions zero and centres within 1.002 mean pitches. This represents apparent wet contact only. No mechanical junction is created.

A recorded tear vetoes both tests. No indirect graph path authorises a join. These distances sit inside the thermal stencil's 1.10-pitch cutoff. They have no calibration as liquid free surfaces. Beyond the criterion, extra facing extent is clipped at half pitch or the nearer ownership plane. A torn interface that is still touching can look closed. The renderer does not insert a crack. Third neighbours can shorten a shared chord. This is a height-field approximation with an unresolved free boundary, not a watertight measured solid.

The footprint is a convex hull of admitted chord ends and a 48-sided free disc. A bounded radius search from 0.38 to 0.58 pitches approximates the target area while preserving the common endpoints. When other constraints prevent this, the area discrepancy is retained in the diagnostics. At shared vertices use the mean of the adjacent top heights. A free-edge optical bevel lowers the boundary by at most 0.15 mm or 6% depth, whichever is smaller. The inner ring at fraction f = 0.81 and centre have a common height h. In each radial sector the mean height is

    (1 + f + f²) h / 3 + (2 − f − f²) (h1 + h2) / 6

where h1 and h2 are that sector's outer heights. Solve the area-weighted sum for h to preserve **each** target volume. The four triangles in the perimeter strip use a symmetric middle vertex. Independently sum projected triangle areas times mean height. Mesh remains available if the geometry falls outside the interpolation domain. Neither footprint nor height correction changes the solver contact area or mass. The coating, side shading, bevel and light cards are illustrative.

[SurfaceCheck](test/SurfaceCheck.java) follows five 210-second runs including the initial states. Across 1,055 samples the worst per-column relative volume error was below 3 × 10⁻¹⁵ in double precision before GPU conversion. The largest area deviation was 6.74% rounded upward and the largest centre-height correction was 0.350 mm. These numbers describe the reconstruction. A match in volume cannot establish shape. Hexagonal packing, scalloped edges, flat areas and occasional seams remain visible. No curds, wrinkles, bubbles, new flow, browning spots or settling animation are introduced.

## Optical and interaction limits

The colour range and response to moisture adapt the scrambling [coating](../stir/film/Coating.metal). The camera, filtered room lighting, shadow and rough dielectric materials reuse [Lab and Lasagne techniques](Finish.md). Optics use fixed spatial samples. They have no video, clock or random seed. Heating changes the computed layer composition and setting fields. Reading from bottom to top, a colour is mixed into the lower background by a weight 1 − exp(−k h), with h in mm and illustrative k = 0.08 + 1.38 (1 − moisture) + 1.05 max(coagulation, gelatinisation) per mm. The plan retains its original palette. Software and Metal Light use cheaper lighting. No display setting changes geometry in the scientific calculation. The raw plan is the appropriate way to read a local extreme.

The blade prescribes displacement, lift and possible overturn under reduced contact rules. During each second, cumulative sweep input, link thresholds, lateral heat exchange and time off the pan can change individual histories. The algorithm has no freely spreading liquid film, resolved viscosity field, capillary free boundary, overlapping pile mechanics, inter-parcel liquid flow or force/impulse measurement. The bowl still uses a bulk stir. Existing thermal deformation and geometry stay active. The conditional dehydration study is deliberately separate.

## How sensitive is the spatial pan?

The [comparison driver](pan_refine.py) compiles isolated test copies, never replacement binaries. It changes one scale at a time, preserving mass, initial area, prescribed trajectory, 0.9 s ramp timing and 0.1 s release. Each configuration repeats all five [controlled experiments](Bed.md) including undisturbed and early controls, six late sweeps, regular sweeps and a flour suspension. The ordinary 37-column control must reproduce bed.csv. The following subset reports the six late sweeps at 180 s, with 80 g initially at 20 °C, insulated bulk stir and a 125 °C boundary.

| Parcels × depth | Motion / heat Hz | Mean °C | Coagulated % | Turns | Links broken / formed | Groups |
|---|---|---:|---:|---:|---:|---:|
| 19 × 4 | 100 / 10 | 84.69 | 67.01 | 0 | 0 / 42 | 1 |
| 37 × 4 | 100 / 10 | 83.65 | 65.36 | 0 | 41 / 90 | 4 |
| 61 × 4 | 100 / 10 | 81.99 | 78.86 | 69 | 106 / 166 | 12 |
| 37 × 8 | 100 / 10 | 82.71 | 65.96 | 0 | 39 / 90 | 4 |
| 37 × 12 | 100 / 10 | 82.30 | 66.15 | 0 | 39 / 90 | 4 |
| 37 × 4 | 200 / 10 | 83.75 | 65.52 | 0 | 33 / 90 | 1 |
| 37 × 4 | 400 / 10 | 83.75 | 65.52 | 0 | 33 / 90 | 1 |
| 37 × 4 | 100 / 50 | 83.65 | 65.38 | 0 | 41 / 90 | 4 |

The overturn threshold depends on pitch through π p / 2 accumulated slip. The graph and outer boundary also change with parcel count. Finer planar sampling therefore changes the model's mechanical length scale. A small mean-temperature difference does not imply stable topology. Higher motion rate gives a different surviving network even at fixed pitch. A useful next experiment holds a separately characterised fold length fixed while refining pitch and compares blade travel, contact fractions and temperature histories against physical measurements. The existing defaults remain in force. No grid-converged curd size or physically validated appearance is claimed.

## Reproduction

Use the [build instructions](README.md). From the source root, supply a new destination for each command that writes files. The timing trial measures the Core second and the surface audit separately from camera performance. The package uses the normal production configuration.

~~~sh
python3 -IB studio/pan_refine.py ../pan-sensitivity
cp="$out/input/*:$out/test"
java -Xmx512m -cp "$cp" org.gastronomica.studio.SurfaceCheck > ../surface.csv
java -Xmx512m -cp "$cp" org.gastronomica.studio.SurfaceCheck timing
# Optional historical fixture check, requires original samples
java -Xmx512m -cp "$cp" org.gastronomica.studio.SurfaceCheck "$older/Experiments" ../imports
~~~

This optional comparison needs archived test fixtures outside the release. Here older names the original 0.1.4 handover. Copies are used to test overwrite refusal. With a graphical Apple Silicon session follow [the matching direct checks](Direct.md). The model cannot establish food safety or suitability for consumption.
