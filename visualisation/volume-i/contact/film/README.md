# Orbit of the contact atlas

This silent camera study shows one frozen instant from [the strip calculation](../README.md). The camera descends from 72° to 8° elevation while its azimuth changes from 77° to 24°. At a low angle the almost planar grid reveals a ridge rising just 1.92535 µm above the support in the stiffest case.

**Keep the 9,000× clearance disclosure with this sequence.** All 166 profiles share the same drying endpoint at 10,800 s. The receding axis compares assumed reference elastic scales, 200 to 2 kPa. Each curve shows 21 mm at one end of the strip. The calculation holds the entire geometry fixed. Only the camera, focus and presentation lighting change with viewpoint. There is no interpolation between experimental states or interpretation of the receding axis as time.

## Build

Use a little-endian POSIX host with Bash, C++17, Python 3.11+ with the parent study's three scientific packages, and FFmpeg plus ffprobe with ProRes support. The original render used Apple clang 21.0.0 and FFmpeg 9.0.2. Run these commands in this folder with an unused output path and build directory.

~~~sh
bash make.sh contact-orbit.mov work
python3 -IB verify.py contact-orbit.mov
~~~

Set PYTHON and CXX to select the Python interpreter and compiler. Keep about 2 GiB available. The 456 native 3840 × 2160 RGB frames pass directly to the encoder. The calculation produces 19 seconds of film at 24 progressive frames/s. There is no soundtrack or caption layer in this source shot. On interruption the incomplete movie remains in the build folder. Choose a fresh build directory for a rerun. An individual interval can also be inspected independently. For example, regenerate the 12 s frame by zero-based index.

~~~sh
set -o pipefail
python3 -IB orbit.py work/render --start 288 --stop 289 |
  ffmpeg -v error -n -f rawvideo -pixel_format rgb48le -video_size 3840x2160 \
    -framerate 24 -i pipe:0 -frames:v 1 -update 1 frame-288.png
~~~

## What the camera computes

* The Python front end checks the pinned endpoint and exports the mechanical constants for each of the 166 scales. The C++ rasterizer evaluates the same analytical shoulder at the camera column, with the same vertical exaggeration as the print. The apparent overlaps are projections of distinct curves. The original study's limits on elasticity, surface roughness and thermal contact still apply.
* Each pose is a three-dimensional orthographic projection. The camera fit uses the actual projected bounds of the atlas. Cubic interpolation of camera parameters follows a smoothed estimate of screen-space travel to reduce abrupt changes of apparent speed. It never interpolates physical data.
* Each line has a transverse Gaussian profile, a view-dependent metallic colour treatment and a filtered endpoint. A Gaussian shutter approximation uses projected camera velocity with a standard deviation of 0.27 frame intervals. The reflection and bloom are purely illustrative and use a quarter-width, quarter-height buffer. Main curves render at full resolution. A fixed spatial dither has no time dependence.
* The RGB grade uses the print's highlight roll-off and sRGB curve. FFmpeg preserves that display grade, applies the BT.709 matrix, and writes limited-range 10-bit 4:2:2 ProRes HQ with Rec.709 delivery tags. There is no scientific colour scale. Numeric geometry and the reference table are independent of the grade.
* The verifier checks all presentation times and durations to 1 µs, confirms the single video stream, decodes every frame and compares consecutive reduced luma planes. Inspect the oblique line crossings, profile tips and gradient backgrounds at full scale as well. Camera calculations may differ slightly across platforms. Compare frames before compression in the same colour space and investigate any visible contour shift or mean absolute error above one 8-bit code value. ProRes is lossy. Its bitstream can vary across encoder builds.

## Production checks

The reference render took 129.33 s including compilation and encoding. The first output had an explicit colour matrix but lacked the requested primaries and transfer flags. A metadata-only copy set these in both the ProRes packets and the movie container without re-encoding. The reproduction script now sets them directly on the input frames to the encoder. A clean one-frame build of frame 288 with that change and the corresponding decoded frame of the original corrected master had identical YUV data, SHA-256 `97d92abfbf468e04a34f887021c048053ca9c7ea7f7af47861f06815087c378b` in raw yuv422p10le order.

All 456 frames decoded. Each neighbouring pair differed. At 960 × 540 area reduction the largest change in mean luma was 0.102 on a 0–255 scale. We inspected decoded frames 0, 144, 288 and 455 and a native crop of the crossing lines. On frame 288 the direct BT.709 inverse of the 10-bit planes, using nearest-neighbour horizontal chroma expansion, gave 44.85 dB RGB PSNR against the uncompressed 8-bit reference. A separate 8-bit FFmpeg conversion read the very darkest gradients roughly two codes lower. Use high precision for grading.
