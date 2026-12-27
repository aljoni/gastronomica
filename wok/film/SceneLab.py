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
# Keep the Lab's BRDF and analytic light rig. Band-limit them in the
# offline renderer, without modifying the production Lab or its other films.
lighting=lighting.replace('address::repeat, filter::linear','address::repeat, filter::linear, mip_filter::linear')
lighting=lighting.replace('t.sample(repeatS,p*(1.0/256.0))','t.sample(repeatS,p*(1.0/256.0),bias(0.45))')
lighting=lighting[:lighting.index('// Circular menisci')]+Path('Footprint.metal').read_text()+'\n'
lighting=lighting.replace('float b=rough*rough*1.8+.018;', 'float b=rough*rough*1.8+.018+min(.32,.36*length(fwidth(st)));')
lighting=lighting.replace('studio(reflect(-v,n),rough)','studio(reflect(-v,n),max(.21,rough))')
assert 'mip_filter::linear' in lighting and 'max(.21,rough)' in lighting
lighting+='inline float3 fieldColor'+(stir/'Parcels.metal').read_text().split('inline float3 fieldColor',1)[1]
assert 'inline float3 fieldColor' in lighting
fog=(kitchen[kitchen.index('fragment float4 mist('):])
scene=Path('Scene.metal').read_text().replace('// <lab-lighting>',lighting).replace('// <lab-mist>',fog.replace('u.scene.z','u.view.z'))
(cache/'Scene.metal').write_text(scene+'\n'+(stir/'Finish.metal').read_text())
