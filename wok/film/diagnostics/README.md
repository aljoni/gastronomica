# Reflection and end-frame diagnostics

**Known visual limitation · open.** The approved film still shows minor reflection flicker during movement. Its precise cause remains unknown. Keep this issue separate from the numerical coating instability corrected in the [experiment](../../expected/README.md). Neither the colour pass nor the sampled pulse count feeds the solver.

## A repeatable renderer comparison

[Original renderer](before.csv) · [filtered renderer](filtered.csv) · [publication inputs](final.csv) · [sampling method](../Production.md)

The first two series hold the pilot states and camera fixed. Compare the same 48 consecutive UHD pictures in each of ten ranges. Frame numbers start at zero and endExclusive is excluded. The third series uses corrected fluid transport, so changes between the second and third can include different physical states. The first two series isolate a combined rendering change, without separating the individual causes. In the oil shot, pulses per million sampled triples fell from 3,828 to 450. Motion and occlusion can also create pulses. A reduction in this metric does not certify perceptual stability.

Frame 1744 repeated exactly six times within each pass. [Before](before-repeat.txt) · [After filtering](filtered-repeat.txt) · [Final](final-repeat.txt). A fixed-view repeat tests determinism. It cannot catch shimmer that requires camera or object motion. Preserve the frames, state hashes, camera file and sampling settings for later investigation. The native sequences, matched crops and both sets of recordings remain in the production archive. Git stores the diagnostic numbers and rendering code.

## The last black frame

The two 6,600-frame masters agree through frame 6060. Picture differences begin at 6061 within the two different credit cards. Both decoded ProRes endpoints have exactly 64/512/512 in 10-bit limited-range Y′CbCr and all 8,294,400 pixels decode to RGB black. The delivery MP4s differ in their preceding credit frames through packet 6597. Their last two compressed picture packets match, including the [last packet digests](black-rgb.txt), but the last pictures depend on earlier reference pictures. Equality of packet bytes alone cannot prove equality of decoded samples.

[Decoded plane counts](picture-comparison.txt) show a real, small difference in the MP4s. Converting limited-range BT.709 to full-range RGB24 with FFmpeg, 5,759 of 8,294,400 pixels differ between the two last pictures. Maximum absolute channel difference is 3/255. Both images have maximum channel value 3. The strict final-frame hash test in [Compare.py](../Compare.py) therefore fails for MP4. It remains intact. The [independent inspection](../InspectEnds.py) reports the actual decoded levels. Both complete films have identical timing and the different tails do not affect the shared experiment. No black patch, fade modification, replacement or re-encode was made.

For a retained pair of the approved MP4s, examine packet dependencies with `ffprobe -v error -select_streams v:0 -read_intervals 108% -show_packets -show_entries packet=pts,flags,data_hash -show_data_hash sha256 -of csv=p=0 FILE.mp4`. For the RGB check, decode the final 0.3 s with `ffmpeg -v error -xerror -sseof -0.3 -i FILE.mp4 -fps_mode passthrough -an -vf "select=eq(n\,17),scale=in_color_matrix=bt709:in_range=tv:out_range=full,format=rgb24" -f rawvideo frame.rgb`. Compare the two 3840 × 2160 × 3 byte arrays using signed arithmetic. Decoder and colour conversion implementations can differ.
