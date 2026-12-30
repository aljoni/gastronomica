# Arrangement camera and offline output

## Practical controls

Use a station preset to frame a subject. Drag to orbit, Shift-drag to move the target, scroll to dolly and vary the lens angle with Option-scroll on macOS or Alt-scroll on Windows and Linux. Double-click to follow the programmed camera again. Record a key before rendering a manual move. The export uses the programmed track in arrangement A. The comparison monitor and any unsaved view override are excluded.

Choose the two ends of a range on the experiment timeline. In the render sheet, **Selection** maps the range to presentation seconds. **Entire score** includes every programmed hold, including one at the end. The two text boxes accept a sub-second trim in presentation time. The out point is exclusive. For example, the range 2.5 to 3.5 at 60 fps contains 60 images, starting at 2.5 and ending at 3.483333… seconds. Allow a new file name for MP4 or the name of a new directory for PNG. Existing targets are refused. The image sequence starts with frame-00000000.png.

The camera keys can show a model readout, a local Flow cell and the recorded blade footprint. Choose clean output to hide camera annotations and scientific view cards. A camera-keyed export also follows the programmed view cards and their transitions. Changes of these switches occur at keys. A tick label is the time of the current solved kitchen state. The food readout names the occupied station nearest the look-at target in plan. A layered pan reports the matrix separately from its oil. The Flow probe projects the sampled cell centre on the pan plane and reports its current depth-averaged temperature and thickness. Empty or unresolved cells, probes outside the frame and non-pan probes have no such label. A live frame probe may report a value between saved trace samples.

## Geometry

Shot stores a world-space target T in mm, with Y up and +Z toward the open side of the kitchen. Let θ be yaw, φ the angle of elevation, d the distance and α the vertical field of view. The position is

```
E = T + d (sin θ cos φ, sin φ, cos θ cos φ)
forward = (T − E) / d
right   = (cos θ, 0, −sin θ)
up      = (−sin θ sin φ, cos φ, −cos θ sin φ)
focal length in pixels = frame height / (2 tan(α / 2))
```

The keys store angles in degrees. The projection uses radians. The rig maintains an upright horizon without roll. Distance is 10–12,000 mm, vertical field 1–150°, and the inherited clipping planes are 5 and 16,000 mm. There is no camera collision solver. Check paths through walls, cookware and the cooking material. Cropping and occlusion are possible.

The outgoing mode controls each interval. Cut holds the first pose to the next key. Linear interpolates target, distance and angles with shortest-path yaw. Smooth uses the same parameters at u²(3−2u), where u is the fraction of elapsed presentation time in the interval. Dolly also smooths time, but interpolates the visible height H of the plane perpendicular to the camera through T. The lens angle is recomputed as 2 atan(H/(2d)). Matched endpoints use the same H, so a fixed frontoparallel subject plane keeps its apparent size as the viewpoint translates. Objects at other depths change size and perspective. Manually mismatching endpoint heights deliberately varies the framing. Moving the target or rotating the rig also changes the projected shape of a fixed object. The physical calculation is independent of the rig.

## Sweeping a tin section

In the **Tin-section** example, seek to 100 experiment seconds and play through the six-second presentation hold. The camera moves around the stationary material. A **Cutaway** key with source **Tin** clips the 3D vessel and the food together. The panel shows the corresponding chord at equal horizontal and vertical scales. A **Natural** view or clean rendering restores intact geometry. Other view cards show diagnostics over an intact kitchen. In particular, the Flow pan has only depth-averaged fields.

For a slice fraction u the local cutting plane is z = (2u − 1)R, with R the inner tin radius. Geometry at larger z is hidden. The retained arc has endpoints x = ±√(r² − z²) for each ring of radius r. At a tangent there is zero thermal face area. The section sweeps from the back of the tin toward the viewer, so a camera on the opposite side may see only the shell. The metal lip and base are illustrative. Each planar material cap spans the actual calculated lower and upper layer surfaces and uses the inset temperature palette without lighting. All lateral positions on the same layer have the same temperature by construction. The 3D reconstruction assumes a laterally uniform 1D column. The section removes no mass, recreates no hidden structure and generates no new material samples.

The cut turns on at its view key. A change to another chart switches the mesh at the dark midpoint of the caption transition. A return to Natural restores the uncut mesh at the end of the outgoing fade. This is a diagnostic edit. Geometry cannot be physically cut with this tool.

## Output and limits

The offscreen camera defaults to Metal Standard when the Apple Silicon Metal backend is available. A process-wide transaction covers deciding which mesh to upload and drawing it. Every view owns its own geometry and output memory. The export dimensions bypass the ordinary kitchen preview pixel budget. The result is rendered at the selected 16∶9 size of 1280×720, 1920×1080 or 3840×2160. Metal tiers affect visual detail, shading and shadows only.

**Software** selects the Java perspective renderer for the Arrangement monitor or export. The two menus are independent. If Metal cannot initialise, Software is the only choice. The Kitchen workspace keeps its original orthographic software renderer. The Arrangement path uses the same NaturalRoom scene, solved material surfaces, perspective rig, moving tin section, scientific cards, probe and blade as the accelerated view. It uses 64-segment circular profiles, per-vertex illustrative lighting, near-plane clipping, reciprocal depth and perspective-correct colour interpolation. It omits the Metal finishing effects, textures and shadow pass. Expect different appearance, especially at sharp edges. Only static room geometry is cached at fixed pose. Material geometry is redrawn from each supplied session. Moving the camera may slow preview without changing physical sampling. For engineering exports select `--tier 0` for Software, or 1 through 3 for Metal Light through Fine where available.

Frame i samples p = in + i/fps. Frame count is ceil((out − in) fps), accounting for floating-point roundoff at a whole-frame boundary. This may extend the encoded duration by less than one frame. Presentation time maps to physical time through ShowClock. The kitchen sample is the last completed whole tick. Camera pose and recorded blade progress can change between ticks. Motion around a hold never advances the kitchen. Playback speed and render cost have no effect on output timestamps.

Silent H.264 MP4 uses a local FFmpeg executable with libx264, preset medium and CRF 16. No executable is downloaded or bundled. Set `GASTRONOMICA_FFMPEG` to a trusted absolute executable path in the launching environment to override discovery. An invalid override leaves PNG available. Without an override, Unix discovery checks /opt/homebrew/bin, /usr/local/bin and /usr/bin first. Discovery then checks absolute directories on PATH for ffmpeg or ffmpeg.exe on Windows. Relative directories and project files cannot specify an encoder. Executable discovery does not test codec support. Check `ffmpeg -encoders` for libx264 or use PNG. The colour pipeline converts encoded full-range sRGB to limited-range Y′CbCr using a BT.709 matrix, BT.709 primaries and sRGB transfer. MP4 is a lossy viewing copy. PNG retains the original RGB pixels. Both outputs are illustrative views of an experimental model. Preserve the DCW file and scientific records as the source of numerical evidence.

Export stages data in a unique sibling directory with prefix .gastronomica-render-. It checks free space before each frame, reserving 2 GiB plus a 128 MiB frame allowance. This is a stop condition, not an estimate of the complete output size. A worker reports completed inputs, waits for encoder closure and publishes the result in one move. Normal cancellation and handled failures remove their partial output. Force-quit, loss of power or disconnection can leave an incomplete staging directory. In that case, inspect the destination, keep the project and restart from the original range into a new path. There is no automatic partial-job recovery. The render sheet blocks other application edits and guards quitting during the job.

## Engineering checks

After building the test classes, invoke these entry points with a fresh, nonexistent directory and the supplied Cream.tsv path.

- `org.gastronomica.studio.SoftwareCameraCheck` runs headless with no Metal or FFmpeg requirement. It checks perspective at seven dolly poses, independent monitors, a changed state, overlays, variable sections, state preservation and a two-frame PNG export. CPU frame timings are short local samples. They do not qualify other operating systems, desktop responsiveness or a guaranteed playback rate.

For the accelerated and interactive checks use a Mac desktop session with Metal and local FFmpeg.

- `org.gastronomica.studio.CineCheck` checks 301 matched Dolly poses, the near and target rulers projected through Metal uniforms, cut semantics, frame bounds, cancellation, failure, destination protection, simultaneous views, deterministic PNG runs and unchanged kitchen state across renders. The short Dolly-UHD and Stroke-HD files exercise native 4K and 1080p at 60 Hz.
- `org.gastronomica.studio.RenderDialogCheck` drives the actual export controls and worker using the demonstration arrangement. It exercises presentation trims, a hold with changing perspective, clean sequence, MP4, cancellation and the quit guard. The test bypasses the native destination picker.
- Inspect stream dimensions, frame count and colour tags with `ffprobe -v error -count_frames -show_streams FILE.mp4`. Check full decode with `ffmpeg -v error -xerror -i FILE.mp4 -f null -`. Identical pixels can be compared within a controlled configuration. Metal hardware, compiler, mathematical libraries, text rasterisation and codec versions can change delivered pixels or bytes.

## Regenerating integrated engineering clips

Run `org.gastronomica.studio.SectionCheck NEW_DIRECTORY Tin-section.dcw` for the independent cutaway checks. The test samples 101 planes for each of four angular resolutions. It checks the retained area against R² acos(−z/R) + z√(R² − z²), layer bounds and colours, the clipping plane, CPU and available Metal rendering, reverse seeks and an unchanged kitchen. The engineering TSV records the active 3D cut in local millimetres in `tin_cut_z_mm`. A blank field denotes an intact vessel.

The test entry point `org.gastronomica.studio.RenderStudy` takes a trusted saved DCW, a fresh output path and optional range and output arguments. It verifies the A digest after opening, calls the same frame callback as the live render dialog, records the presentation time, physical clock, solved tick, camera and active view of each image beside the export and rechecks the final numerical state. The view column identifies the newly active key, including during transitions. In clean mode it describes the programmed track before disabling overlays. The application itself does not create the test audit TSV.

Example arguments for the three local test clips follow. A trim in simulated seconds includes a hold at its starting boundary. A trim in presentation seconds addresses any point inside it. Choose `--show` instead of `--sim` for presentation-time trims. Other flags include `--clean` or `--png`, which requires a fresh output directory.

```
Cream-timing.dcw Cream-HD60.mp4 --sim 49 64.8 --width 1920 --fps 60 --tier 2
Tin-section.dcw Tin-HD60.mp4 --sim 80 106 --width 1920 --fps 60 --tier 2
Cream-timing.dcw Cream-UHD60.mp4 --sim 51 56 --seconds 1 --width 3840 --fps 60 --tier 3
```
