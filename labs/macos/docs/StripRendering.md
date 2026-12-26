# Rendering a deforming strip in Lab 0.3

Try the [eight-minute run](Movie.md). At 120 simulated seconds, pause, choose the tip camera and turn once. The mechanical solver re-equilibrates the underside against the support at the same clock reading. The cell histories survive the operation. Step forward one second at a time to inspect the subsequent relaxation. The size and speed of this response are research predictions. **No experiment has established their quantitative accuracy.**

## From a solver sample to the GPU

1. [StripTrial](../Engine/StripTrial.java) selects specimen dimensions and material lanes. The numerical assembly lives in Core. [Snapshot](../Engine/Snapshot.java) converts SI values to explicit units for the host. A piece identifier and station indices preserve material ordering across a turn. Each station carries mechanical observations, transport observables and one or two complete through-depth profiles.
2. [StripView](../Sources/StripView.swift) holds the detached observation. The main profile inspector can focus on a station independently of the complete field set used for rendering. [ShapeFrame](../Sources/Renderer.swift) keys reusable topology by layout, seed, number of intervals and section visibility. [Mesh.sweep](../Sources/Geometry.swift) builds indexed surface grids including every quarter-station knot. Its longitudinal coordinate is the initial material fraction, independent of current span. Each vertex also carries a transverse coordinate and a fractional height. The cut wall and outer skin share the same point function.
3. The first part of the `SweepRow` buffer holds the mechanical points in order. The second holds the station centres. Each row has two four-float vectors. One contains projected x, underside lift, slope and effective thickness. The other carries width, lean share, supported fraction and cumulative vapour share. Positions and dimensions are in millimetres. The material field buffer uses four four-float vectors per cell in station, lane, A-to-B cell order. At 11 stations, two lanes and 40 cells per lane this is 56,320 bytes of cell fields and 1,792 bytes of geometry, excluding uniforms, mesh and textures. These sizes describe GPU input, separate from JSON transfer and scientific storage.
4. [Kitchen.metal](../Shaders/Kitchen.metal) evaluates the same `surfacePoint` function for the main and shadow passes. Changed rows invalidate the shadow map. Normal smoothing uses neighbouring slopes and width and thickness gradients. It never moves a knot. In-flight draws retain their buffers. Camera, quality, light, elapsed presentation phase and frame rate have no route back to a scientific update.

The historical fixed and moving-column modes continue through the original mesh and `Warp` path. The strip uses its own support coordinates in all mechanical modes, including the one-way control. In that control the shape can lift while the thermal calculation still assumes full support.

## Reading the geometry

For an axial coordinate between knots, use linear interpolation of reported projected x and bottom lift, with the projected span centred on the current support. Width and thickness interpolate between station centres with constant ends. For a fractional height h the displayed y in millimetres is lift + h × thickness + 0.016. The last term avoids coincident surfaces with the skillet. It has no physical meaning. Thickness is vertical in this model. There is no added y ripple, amplification of curl or timer in this mapping.

One mechanical bacon assembly is shown as **two equal-width projections of the same solution**. Each projected width is half the total station width. The two projections have different seeded outlines and share a common bend, thermal history and liquid inventory. A nominal lateral offset of ±23 mm increases for exceptionally wide specimens to keep at least 4 mm between projections. This spacing is for visibility. The single-lane cut has a rounded planform. Taper, edge fillets, transverse meanders, fine striation and marbling are illustrative. The sampled dimensions control scale, but the decorative outline does not preserve exact area. Read the numerical widths, footprint areas, contact fractions and mass from the observations. Perspective, clipping, shadow softness and occlusion can conceal small gaps.

The material coordinate follows a point through longitudinal contraction. After inversion the depth coordinate changes from h to 1 − h and the transverse texture coordinate reverses. The solver supplies the new underside directly. A turn is instantaneous. No flight through the air, lateral repositioning physics or torsional motion is simulated. A section shows a mathematical inspection surface. The act of inspecting adds no exposed surface.

| View | Data used | Interpretation |
|---|---|---|
| Natural | Local protein state, moisture, lipid state, browning and damage | Roughness, pigmentation, specular cues and fibre detail are illustrative. |
| Temperature and moisture | Each lane's current normalised depth centres bracket the requested depth. Interpolate in depth and between axial centres, clamp at the ends. | The sloping section uses the same sampler. Display scales span 0–220 °C and 0–100% wet basis. Inspect cell values for measurements. |
| Material | The two-lane material mask apportions interleaved bands according to interpolated local lean share. | Seeded seams, small perturbations and feathering are unresolved details. The one-lane cut has one scientific material even under visible marbling. |
| Probe | Station, lane and current depth edges from the cell volume and face area | Highlighting uses the containing station’s local interval. The surrounding scalar colour can blend adjacent stations. |
| Support | Fraction of each station supported, ranging from teal at zero to amber at one | Colour is constant within a station apart from boundary and shading cues. It does not resolve microscopic contact, pressure or substation flux. The underside plot and the station gap are separate observables. |

The blend between a lane's physical depth profile and the common displayed thickness is a projection. Adjacent lanes may have different actual depths. The renderer does not infer a continuous three-dimensional constitutive field from their interpolation.

## Films, vapour and sound

The release pool and any added charge have separate observations. The renderer starts from an equivalent radius √(area / π), perturbs the perimeter and composites both on the pan. A directional aspect ratio makes smaller pools easier to see along a long piece. Depth, water fraction and vapour rate affect the release film's colour and agitation. The charge can additionally have a solid block and reacting milk solids. The pictured shorelines, overlap, droplets, specular edges and bubble sizes cannot locate individual releases or wetted contacts. The numerical pool mass and film conductance come from the worker. Molten lipid in the tissue alone creates no pool.

For each facing cell the audio and wet-contact cue use the weight

    current face area × [support + (1 − support) × wet fraction].

The contact temperature uses the sum of these weights as denominator. The mobile water fraction uses the whole footprint in the denominator, so loss of contact reduces its contribution. Both fall to zero at zero weight. The [synthesiser](Audio.md) also receives evaporation, drip, retained molten lipid and external film cues. Steam billboards sample axial sources by nonnegative local vapour rate. Separate sprites use the pool and charge vapour rates. All particles and audio are presentation approximations. The heat-source cue uses the observed plate temperature when available.

## Verification and extension

[RenderTests](../Tests/RenderTests.swift) checks knot inclusion and clearance, agreement between reported positions and GPU input within 0.00001 mm on the test specimen, reversal at unchanged time and cell history, distinct rendered fields, identical archives around inspection and unchanged next-step continuation after restoration. It also renders a single-lane assembly with an added charge. These are software and representation checks. They cannot validate food mechanics, optical accuracy or safety.

The current adapter assumes an ordered graph over x, equal initial station intervals, one piece, one or two lanes per station, a common depth count and no topology events. Numerical identity and material ordering are distinct from the visual projection identifiers. A new arrangement can reuse the row transport, shading infrastructure and profile sampler. The preset and lane assignment remain specific to the two layouts. For folded or fragmented material, expose independent piece transforms and reference coordinates, a topology revision, variable lane offsets and a conservative mapping of old material identifiers to new ones. A whole piece, loose fragments and a compacted assembly would share material descriptions. Their contact graph, exposed areas and per-piece temperatures would drive distinct observations. Multiplying the present projected copies cannot implement a mince experiment.
