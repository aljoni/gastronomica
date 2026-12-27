#!/bin/bash
set -eu
: "${LAB:?Set LAB to the released labs/macos directory}"
mkdir -p cache
python3 - <<'PY'
import pathlib,os
d=pathlib.Path(os.environ['LAB'])
r=(d/'Sources/Renderer.swift').read_text()
# Offline-only bridge, leave interactive code, shape, field and lighting implementations intact.
for a,b in [
('    private let queue:MTLCommandQueue','    let queue:MTLCommandQueue\n    var lensY:Float=0\n    var depthImage:MTLTexture {depth!}'),
('focusHeight+Float(strip?.maxLiftMm ?? 0)*0.28','lensY'),
('samples,.renderTarget,.memoryless)\n            msaa','samples,[.renderTarget,.shaderRead],.private)\n            msaa'),
('pass.depthAttachment.storeAction = .dontCare','pass.depthAttachment.storeAction = .store')]:
    assert r.count(a)==1,a
    r=r.replace(a,b)
pathlib.Path('cache/FilmRenderer.swift').write_text(''.join(l for l in r.splitlines(keepends=True) if 'let focusHeight:Float' not in l))
PY
xcrun swiftc -swift-version 5 -target arm64-apple-macos14.0 -O -module-cache-path cache "$LAB"/Sources/{LabBridge,StripView,Geometry}.swift cache/FilmRenderer.swift Titles.swift Camera.swift -o cache/film
