# Four views of the same release

Run [the numerical study](../README.md) first. With JDK 21 and Python 3.9 or later, the following command reads the original study output, checks the published inventory and creates a new directory.

~~~sh
python3 -IB kitchen/viii/render/render.py ../viii-results ../viii-stills
~~~

Open the 1920 × 1080 images in `HD` or the 3840 × 2160 masters in `UHD`. The renderer also saves the camera scale, the input file digests and a manifest. Java decodes each written image to check its dimensions. Rasterisation and local fonts can change image bytes. Use the numerical records for comparisons.

* **Controls** pairs the Phase VII sealed, exposure-only and all-vented releases with their finite heat counterparts. The energy and gas exchange laws change together across rows. Geometric exposure in Phase VIII also weights the uncovered fraction. This comparison cannot attribute the row difference solely to heating.
* **Seal** holds the heat transfer, source geometry, pressure footprint, internal exchange and nominal vent rate fixed. Only the additional route through a failed flank changes. The ruler measures height at the centre of the inclined projection. The quoted base lift and mean top integrate all four annuli.
* **Pressure** magnifies the same two cases at 1 ms. Colour shows gauge pressure inside open slits. White outlines identify the two cuts through the same annulus. The values below each section come from pocket 6. The work in the heading integrates all active chambers. The renderer checks exact RGB values in the decoded master at both mid-radius gap centres wherever a gap projects to more than six HD pixels.
* **Sequence** follows one coupled release at 0, 1, 5 and 10 ms. The graphs compare this arm with exposure alone at every 10 µs step. Gauge work includes energy returned to a chamber during compression. Escaped mass accumulates outflow even if ambient air subsequently enters.

All plates use the uninterrupted state at 1,200 s. The [renderer](SealAtlas.java) constructs one solid interval for each computed rigid piece, translates it by the recorded displacement and leaves the slit to the next piece empty. The [Phase VI camera](../../vi/render/Cup.java) revolves those annuli about the axis, removes the same front section and projects at 21° elevation. It uses a 64 mm bore, a 30 mm rim and the same illustrative 0.68 mm metal thickness. The [Phase VII compositor](../../vii/render/ReleaseAtlas.java) sets one 85 mm vertical ceiling. All views within a plate have the same magnification. The comparison sheet uses 0.615 times the main scale, the time series 0.64 times and the pressure detail 1.90 times. Shapes are unfiltered. Fine gaps may be smaller than a pixel. Thin vertical rules denote grid boundaries.

The calculated free motion can rise far above the guiding tin. The render does not establish that the gas remains confined or that the material follows the assumed axial paths. No asymmetric features, crust texture or physical fracture surfaces are inferred. These are experimental diagnostics without physical validation or food safety use.
