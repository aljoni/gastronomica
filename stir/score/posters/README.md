# Musical edition covers

The two 16:9 stills are unique camera views into the recorded frequent-stirring runs. On the M2 Max, Lab's native Metal renderer drew them at **3840 × 2160, 4× MSAA** using the same kitchen, stable-ID geometry, surface materials, utensil and steam effects as the films. The film's focus and colour pass writes directly to an sRGB target. Core Graphics and Core Text supply the edge shading, type and ornament. The JPEGs each use a 0.95 compression factor and remain below 2 MB.

| Cover | Simulated time | Observation | Music credit |
|---|---:|---|---|
| Breaking Apart | 157.4 s | mince-often | Bach · Goldberg Variations, VIII · Kimiko Ishizaka, piano |
| The Art of Scrambling | 197.2 s | egg-often | Chopin · Minute Waltz · Olga Gurevich, piano |

For a fresh output folder, from the source root on Apple Silicon macOS with the Swift toolchain, Python 3, Metal and the [recordings](../../film/Art.md) available, run

```sh
bash stir/score/posters/render.sh /absolute/path/to/new-covers
```

The script builds in separate temporary storage. Set `STATES` to an absolute path to use an alternative copy of the original recording directory. The stills have their own camera positions, visual phase and focus. They illustrate simulated material state. No scientific results can be inferred from their colour, lighting, droplet patterns or sub-parcel surface detail. Experimental model only. No food safety assessment.
