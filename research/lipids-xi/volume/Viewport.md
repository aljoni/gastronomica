# Reading the volume

This is a native, offline Java 21 view of one recorded cell field. Each sample describes a whole computational cell. The cube is the fixed computational domain. Its outline is a guide to orientation. There is no inference of a free surface, microscopic structure, motion between records or experimental validation.

## Inspecting a cell

* For numerical inspection choose **Slice**. X sections show Y across and Z up, Y sections show X across and Z up, Z sections show X across and Y up. Each displayed cell takes its actual recorded value, including in the dry scaffold if available.
* **Cut** exposes the selected layer from the viewer's side. The section is opaque and sits at that layer's camera-facing boundary. Orbiting to the opposite side changes which side of the domain is removed. In both sectional modes, only the exposed plane can be picked. An edge-on section has zero projected area. Use Slice or orbit to see it.
* **Volume** integrates contributions from multiple cells. A click selects the cell making the largest positive opacity contribution on that ray. Equal contributions favour the nearer cell. A ray crossing only dry cells selects nothing. **Amber** uses a different visual weighting so the selected cell can change. Use the numerical readout for quantities.
* The ring marks the projected centre of the selected cell, on the exposed face in sectional modes. It can remain visible through other material. The XYZ key shows the projected positive axes when there is room. An axis pointing nearly at the camera can be omitted.
* Toggle off cell lines and probe marks for an unobstructed section. In Volume and Amber, grid accents highlight proximity to a cell edge on the entry face, weighted by the same opacity contribution as that cell. They trace numerical resolution only.

## Reproduction

Supply arrays in index order `x + n*(y + n*z)`, with all indices zero based and each side containing n cells. Keep arrays stable while drawing. Camera yaw and elevation are in degrees, looking from −Y at zero yaw and elevation. Positive elevation moves the camera toward +Z. The projection is orthographic. Width is scaled by zoom times 0.926 of the shorter canvas dimension per cube diagonal (per cube side for Slice). Pixel centres sample the recorded field with no spatial or temporal smoothing. Each row can be computed independently. A different pixel count does not change the simulation.

For the exposed plane, map the scalar linearly between the supplied display limits. Values beyond them use the endpoint colours for display only. Interpolate equally spaced sRGB stops `#172843 #314674 #6e5682 #b15f71 #e98458 #fec473 #fff4c0` and round to the nearest 8-bit channel. Unavailable scalars use `#56717c`. Volume uses the same palette before compositing. Its final colour cannot be inverted to recover a cell value.

Volume traces each ray in front-to-back order through a piecewise constant grid. For a chord of length d cell widths through a cell with saturation S, the contribution weight is incident transmission times `1 − exp(−6 S d/n)`. Subtract that weight from incident transmission to get outgoing transmission. Dry cells are transparent. Composite colours in linear light with remaining transmission applied to a radial blue backdrop. The transfer back to sRGB uses an 8193-entry table. At equal saturation, subdividing a chord into smaller cells preserves aggregate opacity up to floating-point roundoff.

Amber is **illustrative lighting**. It uses saturation alone. Replace `6 S` by `16 S² + 4 S` above. A top light has intensity `exp(−12 A/n)`, where A sums saturation above in +Z plus half the cell saturation. A side light uses `exp(−17 B/n)`, with B summed toward −X plus half the cell saturation. The functions in `VolumeView.Optics` combine these in linear light. All opacity, lighting and colour parameters are display choices. They measure neither the optical properties nor the temperature of any oil.

## Headless checks

From the directory containing the two Java files, choose a fresh output directory and run

```sh
javac --release 21 -encoding UTF-8 -d classes VolumeView.java VolumeViewCheck.java
java -Djava.awt.headless=true -cp classes org.gastronomica.research.VolumeViewCheck
```

These synthetic fixtures verify the display geometry, cell selection, scalar colours, homogeneous optical integration and deterministic frame replay. Fonts and rasterisation of Java2D guides can vary by platform. These tests do not establish solver accuracy or validate a material.
