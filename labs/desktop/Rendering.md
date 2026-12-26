# Comparing a desktop render with Metal

A match means the two backends depict a particular experiment similarly. It tells us nothing about the physical accuracy of that experiment. The [presentation notes](Presentation.md) describe the shader translation, data layout and visual approximations.

## Reproduction

1. On an Apple Silicon Mac, run `./tools/graphics.sh` from `labs/macos` after building the native application. Use the 21 original PNGs in `labs/macos/build/frames`. The gallery of whole windows is a different set of images.
2. On a test desktop with a graphics context, run `Lab.cmd --gallery OUTPUT` from an extracted Windows package, or `./gastronomica-lab --gallery OUTPUT` from an extracted Linux package. Use an absolute output directory. Keep the output log with its driver string. Copy the PNGs without recompressing them.
3. Install Pillow 10.1 or later into an isolated Python environment. From `labs/desktop`, with that environment active, run the following command using a separate report directory.

```sh
python3 compare.py ../macos/build/frames /path/to/desktop/frames build/comparison \
    --label 'OpenGL' --check
```

[RenderCheck](src/RenderCheck.java) reproduces the inputs, presentation phase, orbit, elapsed seconds, turns, inspection and output sizes used by [RenderTests.swift](../macos/Tests/RenderTests.swift). Both render directly to offscreen targets. A passing render alone does not verify a user-facing graphics session, audio hardware or controls. Run `--window-test OUTPUT` and a separate interactive test on the intended desktop. Record the OS, hardware or software device, display context, reported MSAA and package identity.

[compare.py](compare.py) writes a CSV including SHA-256 hashes of both input files, 21 full-size side-by-side plates, and three overview sheets. For summaries alone, pass `--skip-pairs`. The third column of a sheet magnifies the absolute channel differences by four, saturating at white. The metrics use the original images. No alignment, resizing of the comparison inputs, exposure matching or gamma remapping precedes the direct pixel differences.

### Reading the checks

| Metric | Meaning | Review when |
|---|---|---|
| RGB MAE | Mean absolute difference of all 8-bit sRGB values divided by 255 | > 0.08 |
| RGB RMSE | Root mean square difference in the same units, more sensitive to local high contrast | Diagnostic only |
| Centre MAE | RGB MAE after cropping a quarter of each dimension from each side, rounded down | > 0.12 |
| Coarse luma correlation | Pearson correlation of Pillow L conversions reduced to 80 × 60 with a box filter | < 0.80 |

These are broad engineering alarms for wrong cameras, blank images, missing pieces and wrong fields. They are judgement calls, without a claim to be calibrated perceptual thresholds. All three alarms apply to each scene when `--check` is used. Missing, malformed or wrong-size inputs fail separately. The expected size is 1,050 × 787. An unchanged background can swamp a small surface discrepancy, so inspect the plates as well. Pay attention to strip lift at the turn, direction of shadows, the position of the section wall and the changing colour in a field. Film lighting and editorial grading do not participate.

For a quick check of the comparison method, comparing a Metal heat section with itself gave zero RGB error and correlation 1. Replacing one input with the natural section at the same viewpoint triggered the centre alarm (0.1994). Comparing the before-turn and after-turn strip tip triggered all three alarms. These deliberately mismatched pairs are outside the regression results.

## Development comparison on one GPU

Both paths ran on the Apple M2 Max with Metal and the Apple OpenGL 4.1 driver (91.7), 2× MSAA, at the original dimensions. The Java path used JOGL 2.6.0 and Java 21. Pillow 11.3.0 read the native sRGB and desktop RGB files. This isolates some implementation differences on a common GPU. It **does not establish Windows, Linux or ARM board compatibility**.

| Metric across 21 pairs | Lowest | Median | Highest |
|---|---:|---:|---:|
| RGB MAE | 0.00027 | 0.00047 | 0.01699 |
| RGB RMSE | 0.00513 | 0.00676 | 0.03668 |
| Centre MAE | 0.00029 | 0.00088 | 0.03196 |
| Coarse luma correlation | 0.96348 | 0.99998 | 0.99999 |

The biggest mean errors were in the steak section and bacon scenes. The plates show broad differences in the illustrated steam, which uses a floating-point hash and can drift between shader compilers. Temperature, moisture, contact and material views of the same strip showed much smaller differences. Other visible differences were concentrated around antialiased edges, small highlights and shadows. A preliminary linear 8-bit attachment produced banding in dark areas and translucent clouds. Switching to sRGB storage with linear blending reduced the raw egg RMSE from 0.00975 to 0.00525 on this GPU. The comparison includes development scenes used during the port.

## Maintaining the two backends

The desktop renderer uses an indexed reference mesh per stage, a separate butter block, and the active specimen's reference topology. The initial footprint, depths, seed, sample, cut and mechanical interval count form the specimen key. [SceneFields](src/SceneFields.java) packs each new immutable reading once. Slab dimensions update through vertex uniforms. Every mechanical knot comes from the solver. Angular smoothing affects normals, while top, base and section walls use the same positions. The mesh key changes on a section toggle, but the scientific state remains untouched. Changes to procedural shapes need corresponding edits in [Mesh.java](src/Mesh.java) and [Geometry.swift](../macos/Sources/Geometry.swift).

[Scene](src/Scene.java) caches its shadow map during camera-only motion. The frame-size policy follows the native quality levels. Economy requests 70% of framebuffer dimensions and caps width at 1,120 pixels. Standard and high request full size up to 1,664 and 2,880 pixels. Requested sample counts are 1, 2 and 4 respectively. The driver can round or limit MSAA. Mismatched colour and depth sample counts fall back to single sampling. The output pass expands the internal render to the window size. No render quality control changes numerical resolution. The gallery's short orbit measures completed offscreen draws around an already prepared scene, including the final synchronisation. Avoid interpreting that rate as interactive throughput during cooking.
