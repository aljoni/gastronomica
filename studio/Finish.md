# Studio daylight renderer

This page records the inherited implementation. For the 0.1.5 spatial pan, optical mapping and further tin refinement see [Spatial cooking](SpatialCooking.md).

The native renderer provides a synchronous offscreen image and a matching
station picker for Apple Silicon. It has no simulation clock. Every world
position is in millimetres with Y up and positive Z toward the front.
Camera motion reuses the previous vertex buffer and fixed daylight depth map.

## Provenance

Copyright 2026 Alex Nicholson. The project licenses its original software
under Apache 2.0. See the checkout's LICENSE, NOTICE and THIRD_PARTY.md.
Preserve the project licence and notices with distributions. Finish.metal
and Scene.metal identify their Studio adaptations below. The renderer
contains no film frames, sound, third-party imagery or measurement data.

The renderer adapts the existing source paths listed below.




| Source path | Material reused or adapted |
| --- | --- |
| `labs/macos/Shaders/Kitchen.metal`, lines 99–154 and 172–185 | Four-octave noise weights, Schlick Fresnel, GGX light response, analytic studio reflections, warm fill and filmic shoulder. The eight shadow offsets in Scene.metal derive from Lab's visibility function. |
| `lasagne/film/Kitchen.metal`, lines 209–291 and 468–474 | Directional fibres, colour and roughness variation for wood, metal and ceramic, screen-space normal variance for specular stability and 0.81 exposure. |
| `lasagne/film/share.py`, lines 21–31 | The film's own assembly of Lab lighting with footprint-aware reflection filtering. |
| `wok/film/Footprint.metal`, lines 1–8 | Fade unresolved grain toward its mean using the projected material footprint. |

SHA-256 of the four local source inputs, in table order.

```
c8cdb3e085952b27a217487b6e3358de988630725b88a89a423dc8e4918194ce
6e29cd661532f27c70ebf441b7096b3b6f1a51b598723f6d9b63970128a1a638
8e9a18505924066a17f5c1d0611735fc50228ad9e6039cc93c2982fc3810a017
91fe4a111821222cb385c440fdf9131c7847a7361cfbbc3d1c72387633a8d178
```

Studio replaces the film's sampled noise texture with a deterministic lattice.
Its analytic reflection cards follow the galley's side opening at X = −1900
and rear glazing at Z = −1040. The cards approximate lighting and remain
independent of other moving objects. Glass is opaque and reflective. Light
strips do not supply heat. Material 5 uses the caller's colour with soft
scattering and no procedural food texture. Material 6 bypasses lighting
and returns the input colour for scientific views.

## Build and call

Run in the directory containing Native.m with an arm64 JDK 21 and Apple
command line tools. Set OUT to a dedicated destination directory.

```sh
xcrun clang -arch arm64 -fobjc-arc -O3 -dynamiclib -mmacosx-version-min=13.0 \
  -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/darwin" \
  -framework Foundation -framework Metal Native.m -o "$OUT/libGastronomicaMetal.dylib"
```

The Java loader concatenates `#include <metal_stdlib>`, a newline,
`using namespace metal;`, a newline, Finish.metal and Scene.metal, in order.
`NativeView.start` compiles that string through the Metal runtime. Success
returns `OK ` followed by the device name. On failure the caller receives a
diagnostic. No offline Metal compiler or external shader asset is needed.

* Pass a direct little-endian ByteBuffer of triangles beginning at byte zero.
  The stride is 48 bytes. Each vertex provides 12 floats in the order
  XYZ, unit normal XYZ, encoded RGB, material, occlusion and station ID.
  RGB and occlusion are fractions. ID 0 is background, 1–6 identify stations.
  The buffer must stay unchanged through the call.
* A null buffer requests the last uploaded mesh of the same count. Upload
  whenever any vertex changes. There is one synchronized backend per library.
  Native draw rejects incomplete triangles and limits frames to 8,192 pixels
  per dimension and 24 million pixels overall, with up to six million vertices.
* The twenty floats give eye, right, up, forward, focal length in pixels,
  principal point X and Y, shadow setting, texture, reflection, lighting and
  one reserved value. The positive forward range is 5 to 16,000 mm.
  The fixed sun uses direction (−0.93, 1.22, 0.78), normalized. Shadow settings
  0, 1 and 2 select off, four filtered taps at 2048² and eight at 4096².
  Basic lighting bypasses the enhanced finish. Back faces remain visible.
* The fragment shader returns encoded RGB into BGRA8Unorm. The CPU receives
  top-down opaque ARGB integers and unsigned station bytes from the same
  depth-tested pass. The colour attachment performs no second sRGB conversion.

## Local verification

The Apple M2 Max compiled the combined shader with Metal's runtime compiler.
The separate offline Metal toolchain component was unavailable. A standalone
style pass tested 11,264 pixels across all eleven materials twice, checked
finite bounded output, exact flat colours and identical repeated images.

A JDK 21 smoke test with JNI checking enabled exercised invalid source,
two overlapping triangles with opposite winding, projection and occlusion,
opaque colour and station IDs, odd target dimensions, resize, all eleven
styles, three shadow settings, camera-only buffer reuse and invalid input
sizes. This checks the bridge on one device. Full-scene appearance and
performance depend on the caller's geometry and selected quality.
