"""Reuse the released Lab's lens, GPU storage, lighting and finishing implementation."""
from pathlib import Path
import sys
cache=Path(sys.argv[1])
lab=Path('../../labs/macos')
stir=Path('../../stir/film')
def excerpt(text,start,end):
    i=text.index(start)
    return text[i:text.index(end,i)]
geometry=(lab/'Sources/Geometry.swift').read_text()
renderer=(lab/'Sources/Renderer.swift').read_text()
swift=geometry[:geometry.index('    static func station()')]+'}\n'
swift+='import MetalKit\n'
swift+=excerpt(renderer,'struct LabError:', 'enum DisplayField:')
swift+=excerpt(renderer,'private struct Storage {','extension LabSnapshot').replace('private ','')
(cache/'Lab.swift').write_text(swift)
kitchen=(lab/'Shaders/Kitchen.metal').read_text()
lighting=excerpt(kitchen,'constexpr sampler repeatS','Layer blend(')
lighting+=excerpt(kitchen,'float3 castLight(', '// A distribution of irregular')
lighting+='inline float3 fieldColor'+(stir/'Parcels.metal').read_text().split('inline float3 fieldColor',1)[1]
assert 'inline float3 fieldColor' in lighting
fog=(kitchen[kitchen.index('fragment float4 mist('):])
scene=Path('Scene.metal').read_text().replace('// <lab-lighting>',lighting).replace('// <lab-mist>',fog.replace('u.scene.z','u.view.z'))
(cache/'Scene.metal').write_text(scene+'\n'+(stir/'Finish.metal').read_text())
