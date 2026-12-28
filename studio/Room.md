# Software kitchen room and shared controls

This page records the inherited implementation. For the 0.1.5 spatial pan, optical mapping and further tin refinement see [Spatial cooking](SpatialCooking.md).

This page describes the original 0.1.2 orthographic view retained under **Graphics → Software**. The new [Metal room](natural.md) uses perspective. In either view, enable **Labels** to see the temperature markers.

The room and detail views consume detached readings from the same session. They have no simulation clock, heating law or material inventory of their own.

## Controls

- Click an object or its label to select its station. Double-click to inspect it. The scene uses a depth-tested object ID for picking. Labels remain clickable when a vessel is partly hidden.
- Drag to orbit across the open front, Shift-drag to pan and scroll to zoom about the pointer. Double-click the background to reset. Overhead gives a plan view. Zooming can move labels outside the image.
- With focus in the room, use 1–6 for Worktop, Board, Bowl, Pan, Oven and Tin respectively. Enter opens the selected detail and Home resets framing.

## Reading the scene

Mint text reports bulk temperature or, for the separate tin, metal temperature. Amber temperatures are requested boundary settings above 20 °C. A circle arrow marks stirring. Hover for details. The hob ring and appliance lights indicate commands. They do not measure physical surface temperatures.

The five bulk readings use the volume-equivalent display cylinders described in [Viewport.md](Viewport.md). A tall cylinder can extend past a vessel. Its shape carries no inference about spreading, texture or overflow. The separate tin uses its session radius and computed layer bounds. Only its outer surface is visible here. Inspect a section to probe the axial field.

The room is an orthographic cutaway. Appliance shells, the tin pedestal, furniture, finishes, shadows and decorations are illustrative, with no simulated heat exchange between nearby objects. The oven tray is visible through omitted panels regardless of exposure. This conveys no physical door state. Plants, jars, utensils and linens are scenery.

## Rendering

The same software mesh rasteriser serves both views. The room adds local origins, per-pixel station IDs, directional shadow mapping and cached opaque scenery. Each redraw of live content restores the static colour and depth buffers, then draws the supplied observations. Ordinary still views use 2 × 2 samples per pixel. Camera drags and large canvases over 900,000 pixels use one. Selection and hover outlines are display marks. No new native or third-party dependency is required.
