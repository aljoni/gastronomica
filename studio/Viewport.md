# Studio 3D station view

This page records the inherited implementation. For the 0.1.5 spatial pan, optical mapping and further tin refinement see [Spatial cooking](SpatialCooking.md).

Drag to orbit, scroll to zoom and double-click to reset. Overhead looks straight down. Changing station or switching between Whole and Section resets framing. A scale bar follows the orthographic camera. The camera and probe only affect display. Rendering uses the selected station’s detached Core reading and has no simulation clock.

## Reading the geometry

- The five bulk stations use a cylinder to show the current observed volume. Its aspect ratio and footprint are display choices. For volume V in mm³, radius r is the smaller of (V / (0.43 π))^(1/3) and a display limit of 75 mm in the bowl, 97 mm in the pan or 92 mm elsewhere. Height is V / (π r²). Tall proxies can extend above the vessel. This conveys neither overflow nor a prediction of spreading, meniscus, separation or food shape. Each scientific field is uniform throughout a bulk sample.
- The tin revolves the one-dimensional cellular column at the session radius. Each cell spans its actual lower and upper boundaries in millimetres. The section omits the front half along a diameter, with the vertical axis pointing up. All positions at a given depth share one reading. There is no resolved radial structure. The probe outline is visible when the section faces the viewer and the camera is below overhead. Cells are numbered from 1 at the bottom. In the illustrative view the probe reports cell thickness.
- The mesh uses 160 segments per full circle. Polygon area falls short of ideal circular area by approximately 0.026%. Curved edges, cookware finishes, lighting and shadows are illustrative. The bulk tint uses moisture, lipid fraction and a browning index. The tin uses a single neutral material. These colours carry no measured optical or food-safety meaning.

## Reading the fields

Temperature colours span 0–200 °C. Water spans 0–100% using bulk moisture or cell water mass divided by water plus dry mass. The third field shows bulk fat mass fraction or the tin cell’s structural support index on a 0–100% scale. A setting index does not measure strength. Palette endpoints saturate outside the range while numeric values use the original readings. Scientific fields use flat colour so lighting adds no variation.

The Java software renderer adapts the desktop Lab pan profile, lathed and rounded meshes and orbit conventions from `labs/desktop/src/Mesh.java` and `View.java`. It uses depth testing and back-face culling. Ordinary views sample at twice the canvas width and height. Above 1.3 million scene pixels the buffer uses the canvas dimensions. No new graphics dependencies are required.
