# Full-scale galley view

This page records the inherited implementation. For the 0.1.5 spatial pan, optical mapping and further tin refinement see [Spatial cooking](SpatialCooking.md).

## Geometry and coordinates

The room is an architectural cutaway in millimetres. X increases to the viewer’s right from the default front view, Y points up from the work surface, and Z increases towards the viewer. The front and ceiling are open. Room dimensions are illustrative design choices.

Two 600 mm deep counters at Y = 0 flank a 900 mm aisle. The floor is at Y = −900 mm. The island is 2,220 mm wide, centred on Z = 800 mm. The rear counter is 3,800 mm wide, centred on Z = −700 mm. The side walls are at X = ±1,900 mm. A front camera inside these planes keeps the sight lines clear. Extreme camera positions can hide stations behind furniture.

| Station | ID | X (mm) | Y (mm) | Z (mm) |
|---|---:|---:|---:|---:|
| Worktop | 0 | −668 | 28 | 800 |
| Board | 1 | 0 | 24 | 800 |
| Bowl | 2 | 668 | 7 | 800 |
| Pan | 3 | −668 | 18 | −700 |
| Oven | 4 | 0 | 54 | −700 |
| Tin | 5 | 668 | 24 | −700 |

The X, Y and Z arrays in `NaturalRoom` supply these points for projection and selection. Each point marks the centre of the sample’s lower face. The room geometry outside station fixtures uses ID −1.

The main light aperture at X = −1,900 extends approximately from Z = −750 to 3,200 and Y = 90 to 1,650 mm. A luminous rear pane faces the room at Z = −1,040 mm. The hob, open oven shell, independent tin pedestal, side light, overhead extractor, window, furnishings and cabinet proportions are visual references. Omitted oven panels reveal the rack in every state. Their absence has no effect on simulated exposure.

## Relationship to the computation

`fixed` emits the architectural shell, instruments and illustrated cookware. `live` consumes a detached set of readings from the same Core session as the station views. It has no separate timeline. The single-station and room views share the desktop Lab skillet profile and the same diagnostic display conventions.

- Bulk samples retain the volume-equivalent cylinder used in [the individual station view](Viewport.md). Pure water fitting in the pan or bowl uses the same calculated volume with a wider illustrative footprint as described in [the guide](README.md). The aspect ratio, radius limits, smooth surfaces and optical tints are display choices. A protruding cylinder indicates the limit of that representation. No overflow, motion, mixing pattern or lateral heat gradient can be inferred from its shape.
- The independent tin uses the session’s radius and rim dimensions, with each layer drawn between its actual lower and upper bounds. There is no resolved radial field. The rim can hide the contents at grazing angles.
- Appliance lights encode requested settings above 20 °C. They supply no measured temperature, radiative flux or thermal coupling. The herb pot, jars, dishes, boards in storage, cloth and utensils add no ingredients or active objects to the session.

The display materials use the existing metal, matte, wood, ceramic, solid and flat tags, extended by stone (7), glass (8), tile (9), cloth (10) and luminous (11). Lighting, reflections and finish are illustrative. Their appearance does not constitute evidence about cooking or suitability for consumption.

## Geometry checks

A separate Java 21 perspective projection exercised five front and oblique camera positions at 3∶2 aspect ratio. Projected centres hit all six expected station IDs with empty and loaded vessels in each camera position, 60 checks in total. The loaded case used five bulk observations and a twelve-cell tin reading after 240 s of shared kitchen time. The reference 160-sector tessellator submitted 226,584 static triangles and 15,960 live triangles with each temperature indicator active, including degenerate faces before culling. No nonfinite vertices were detected. Counts depend on the renderer’s tessellation.

These checks cover the source geometry and sample placement. They do not establish GPU picking, native performance, cross-platform compatibility or physical validation.
