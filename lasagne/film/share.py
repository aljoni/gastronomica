"""Pull the tested viewer components from this checkout. No edits to released files."""
from pathlib import Path
import sys
d=Path(sys.argv[1])
def read(n):return Path(n).read_text(encoding='utf-8')
def between(s,start,end):
    a=s.index(start)
    return s[a:s.index(end,a)]
lab='../../labs/macos/'
wok='../../wok/film/'
stir='../../stir/film/'
swift=read(lab+'Sources/Geometry.swift').split('    static func station()')[0]+'}\n'
ren=read(lab+'Sources/Renderer.swift')
swift+='import MetalKit\n'+between(ren,'struct LabError:','enum DisplayField:')
swift+=between(ren,'private struct Storage {','extension LabSnapshot').replace('private ','')
swift+=between(read(wok+'Scene.swift'),'struct Slot {','@main enum Film')
(d/'Lab.swift').write_text(swift,encoding='utf-8')
titles=read(wok+'Titles.swift').split('    static let music=')[0]+read('Cards.swift')
(d/'Title.swift').write_text(titles,encoding='utf-8')
kit=read(lab+'Shaders/Kitchen.metal')
lighting=between(kit,'constexpr sampler repeatS','Layer blend(')
lighting+=between(kit,'float3 castLight(','// Circular menisci')
lighting=lighting.replace('address::repeat, filter::linear','address::repeat, filter::linear,mip_filter::linear')
lighting=lighting.replace('t.sample(repeatS,p*(1.0/256.0))','t.sample(repeatS,p*(1.0/256.0),bias(.56))')
lighting=lighting.replace('float b=rough*rough*1.8+.018;', 'float b=rough*rough*1.8+.045+min(.36,.47*length(fwidth(st)));')
lighting=lighting.replace('studio(reflect(-v,n),rough)','studio(reflect(-v,n),max(.28,rough))')
lighting+=read(wok+'Footprint.metal')
lighting+='inline float3 fieldColor'+read(stir+'Parcels.metal').split('inline float3 fieldColor',1)[1]
assert 'mip_filter::linear' in lighting and 'max(.28,rough)' in lighting
mist=kit[kit.index('fragment float4 mist('):].replace('u.scene.z','u.view.z')
scene=read('Kitchen.metal').replace('// %lighting%',lighting).replace('// %mist%',mist)
# Reuse the actual native focus, dual frame presentation and P210 conversion.
finish=read(stir+'Finish.metal')
(d/'Scene.metal').write_text(scene+'\n'+finish,encoding='utf-8')
