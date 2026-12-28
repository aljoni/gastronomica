# Two histories

Follow a thermometer to the same mark by two different routes. In this warm porous specimen the ramp takes **2,382 s longer** than the step. The reliefs look much alike because the largest difference in this section is smaller than one 0.5 °C layer. Compare the dark central island, then the stepped edges toward the plate.

| Left to right | Air programme | First crossing | Central mean | Range in this section |
|---|---|---:|---:|---:|
| Step | 55 to 90 °C immediately | 4,399.5 s | 70.00027 °C | 69.253–85.854 °C |
| Ramp | 55 to 90 °C over 4,500 s | 6,781.5 s | 70.00073 °C | 69.312–85.678 °C |

These are first completed half-second steps at or above 70 °C in a central material aperture of 6 × 6 × 6 cells. No time interpolation matches the two readings. The central mean is three-dimensional. Each relief shows only **one x–z section** through this aperture. The model represents a [synthetic porous bed](../../../research/lipids-vii/thermal/README.md), with no independent physical validation or food safety interpretation.

## Read the relief

The models correspond in **reference material coordinates**. Zero-based y index 12 is at 41⅔ mm from the reference edge. The plane is just to one side of the 40 mm midplane. Reading left to right follows increasing x. The upper face recedes into the page. The nearer, redder edge faces the heated plate. Each relief covers the 36 × 24 cell centres from first to last, omitting the outer half pitch on each edge. Reference pitch is 10/3 mm. Neither the true affine lateral strain nor the 3D specimen shape is encoded by the sculpted height.

The field between centres is bilinear. We cut 34 leaves at upper bounds from 86 down to 69.5 °C. A leaf exists only where the interpolated temperature is below its bound. The visible top of each stack therefore identifies a half-open 0.5 °C bin. **Cooler areas stand higher** in this graphic. The gold trim outlines every fourth leaf (86, 84, …, 70 °C), including where its edge coincides with the rectangle. The trim itself has no physical width. The display does not resolve structure within a computational cell. The angularity of the innermost contour reflects the available samples.

Ink colours are piecewise linear between nine sRGB anchors at equal spacings from 69 to 86 °C. Each bin samples its midpoint. From cool to warm the RGB triples are (14,36,62), (10,71,99), (8,113,133), (62,155,155), (182,197,144), (246,197,115), (227,135,65), (177,71,42), (129,36,43). The camera and scale are identical on both sides. Shadows, gilding, edge highlights and paper grain are illustrative. Read numerical values from the [source records](../fields/README.md). Direct inversion of a lit pixel colour would be unreliable.

Across the 864 registered samples, ramp minus step ranges from −0.37173 °C at (x, z) = (4, 5) to +0.07907 °C at (18, 16). The unweighted section mean difference is −0.16067 °C. Of the samples, 294 fall in different half-degree bins. A bin change can result from an arbitrarily small shift near a threshold. The difference is a property of these discretised calculations. There is no claim that the exact local differences have converged with refinement.

## Rebuild and verify

First follow [field extraction](../fields/README.md). From the repository root use the Python environment for this volume and a C++17 compiler supporting POSIX threads. The compiler is `c++` by default. To select another compiler set `CXX` to its executable. Choose an unused filename on a writable, executable filesystem supporting hard links.

~~~sh
python3 -IB visualisation/volume-i/histories/render.py "$out/fields" "$out/Two-Histories.png"
python3 -IB visualisation/volume-i/histories/render.py "$out/fields" "$out/Study.png" --preview
~~~

The full command renders natively at 3840 × 2160 with 4 × 4 subpixel samples. The optional independent study is 1600 × 900 with 2 × 2 samples. Both require the exact four reference digests for the two crossing grids and headers. The renderer uses a temporary directory beside the proposed image for the executable and float raster. Allow 200 MiB of working space and about 1 GiB available memory. On Apple Silicon the repeat took 13.95 s including compilation and PNG compression, with a peak reported resident size of 534 MiB. Timing varies with system load.

[carve.cpp](carve.cpp) traces orthographic rays in coordinates scaled to a 1600 × 900 page. Relief centres are (400, 490) and (1200, 490) before displacement. Rotation is 15°, vertical projection factor 0.87 and pitch 17.6 page units. The base thickness projects to 8 units vertically and each extra leaf to 4.1. Rays clip against the bounds of each slab before testing its bilinear patches. Each patch along a ray is quadratic. We bisect the first entry for 16 iterations. This also handles a ray entering and leaving the solid through different edges within one slab, correcting a corner gap found in early drafts. Embedded tests exercise the planar and saddle patches, corner clipping and sRGB transfer.

[render.py](render.py) selects the two records, invokes the headless CPU renderer, adds a common paper finish (NumPy generator seed 142006) and writes an 8-bit RGB PNG with sRGB tag. Antialiasing averages samples in linear light. No downloaded geometry, texture or fonts are used. Tested with Python 3.14.9, NumPy 2.6.0, SciPy 1.18.1 and Pillow 13.0.0.

Two fresh local compilations produced the same clean PNG SHA-256, `e43853d9ef31b87a044ceb17a096baf688245e506d79db7896b02ca955b26ee2`. PNG compression, floating-point math and noise generation may differ across environments. Require identical data hashes, element indices, crossing times and bin counts independently of the image. With the same seeded grain, compare decoded RGB pixels to the clean master. Investigate mean absolute differences over 0.5 per channel on a scale of 0–255 or any coherent contour displacement. Inspect the gold rims and clipped rear corners at native size even if the mean passes. Image tolerances are visual review criteria only.
