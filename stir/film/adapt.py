"""Build the read-only moving-parcel renderer from Lab's station, light rig and camera."""
from pathlib import Path
import os
root=Path(os.environ["LAB"])
def sub(s,a,b):
    assert s.count(a)==1,a
    return s.replace(a,b)
def replace(s,a,b,v):
    i=s.index(a);j=s.index(b,i)
    return s[:i]+v+s[j:]
g=(root/'Sources/Geometry.swift').read_text()
Path('cache/Geometry.swift').write_text(g[:g.index('    /// Longitudinal slices')]+'}\n')
r=(root/'Sources/Renderer.swift').read_text()
r=replace(r,'/// Only physical dimensions','private struct GPUScene','')
r=replace(r,'    case appearance,','}\n\nstruct Orbit','    case appearance,temperature,moisture,protein,movement,fat,coagulation,cluster,support\n')
r=replace(r,'extension LabSnapshot','final class KitchenRenderer','')
r=replace(r,'    private let station:', '    static let format=', '''
    private var shadowX:Float?
    private let station:Storage, utensil:Storage
    private var solids:[Int:Storage]=[:]
    private let estimators:[MTLComputePipelineState]
    private lazy var sheet=Sheet(device)
    var lensY:Float=0
    var depthImage:MTLTexture {depth!}
''')
r=sub(r,'private let queue:MTLCommandQueue','let queue:MTLCommandQueue')
r=replace(r,'        var block=Mesh()', '        var seed=Seed', '''
        utensil=Storage(d,Mesh.tool())
        estimators=try ["estimate","buildSheet"].map{try d.makeComputePipelineState(function:lib.makeFunction(name:$0)!)}
''')
r=replace(r,'    private func fields(', '        let quality=view.quality', '''
    func encode(_ output:MTLTexture, _ s:Record, _ view:Presentation) throws -> MTLCommandBuffer {
        let callback:((Double)->Void)?=nil
        let drawable:MTLDrawable?=nil
        if !s.liquidRecipe && solids[s.count]==nil {solids[s.count]=Storage(device,Mesh.mince(s.count))}
        let fieldBuffer=device.makeBuffer(bytes:s.rows,length:s.rows.count*16,options:.storageModeShared)!
        let sweepBuffer=fieldBuffer
        func drawScene(_ e:MTLRenderCommandEncoder){
            station.draw(e)
            if s.liquidRecipe {sheet.draw(e)} else {solids[s.count]!.draw(e)}
            if s.f("blade")>0.5 && s.f("by")<85 {utensil.draw(e)}
        }
        shadowX=nil
''')
r=sub(r,'samples,.renderTarget,.memoryless)\n            msaa','samples,[.renderTarget,.shaderRead],.private)\n            msaa')
r=sub(r,'pass.depthAttachment.storeAction = .dontCare','pass.depthAttachment.storeAction = .store')
r=replace(r,'        let shape=ShapeFrame','        let eye=focus','''        let x:Float=0
        let o=view.orbit
        let focus=V3(x+o.offset.x,lensY,o.offset.y)
''')
r=replace(r,'        let contact=s.footprintContact','        guard let cmd=queue.makeCommandBuffer()','''        let steam=saturate(s.f("evapGps")*10)
        let vapor:Float=0
        let survey=V4.zero
        let water=s.f("poolWaterG"),fat=s.f("poolFatG"),area=s.f("poolAreaMm2")
        let pool=V4(sqrt(area/Float.pi),water/max(1e-8,water+fat),fat,(water+fat/0.91)*1000/max(area,1e-6))
        let dir=V4(s.f("ux"),s.f("uz"),0,0)
        let tip=V4(s.f("bx"),s.f("by"),s.f("bz"),0)
        var u=GPUScene(vp:vp,sun:sun,eye:V4(eye,0),right:V4(cos(o.yaw),0,-sin(o.yaw),0),
                up:V4(-sin(o.yaw)*sin(o.pitch),cos(o.pitch),-cos(o.yaw)*sin(o.pitch),0),
                scene:V4(0,s.f("panC"),view.phase,Float(view.field.rawValue)),
                config:V4(0,0,Float(s.count),1.845),
                effect:V4(steam,s.f("dripGps"),fat,1),
                optical:.zero,probe:tip,stretch:V4(repeating:1),zones:dir,rates:.zero,
                butter:.zero,film:.zero,sweep:.zero,survey:survey,pool:pool,sources:.zero,bake:.zero)
''')
r=sub(r,'        if shadowX != x {','        if s.liquidRecipe { sheet.encode(cmd,estimators,s,fieldBuffer) }\n        if shadowX != x {')
r=r.replace('stage.draw(e);food?.draw(e);if edge>0 {pat.draw(e)}','drawScene(e)')
Path('cache/FilmRenderer.swift').write_text(sub(r,'_ s:LabSnapshot','_ s:Record'))
s=(root/'Shaders/Kitchen.metal').read_text()
s=sub(s,'struct Varying {',Path('Parcels.metal').read_text()+'\nstruct Varying {\n    float4 surface,tissue;\n    float4 key [[flat]];')
s=replace(s,'    if(u.sweep.x>0 && a.pos.w>=10', 'vertex Varying surface(', '''    if(a.pos.w==31.) {
        Parcel p=((device const Parcel*)rows)[uint(a.uv.w)];
        float2 loc=turn(a.pos.xz,p.pose.y)*p.world.z+p.world.xy;
        float2 N=turn(a.normal.xz,p.pose.y)/p.world.z;
        return {float3(loc.x,.02+p.pose.x+a.pos.y*p.world.w,loc.y),normalize(float3(N.x,a.normal.y/p.world.w,N.y))};
    }
    if(a.pos.w==33. || a.pos.w==34.)
        return {utensil(a.pos.xyz,u)+u.probe.xyz,normalize(utensil(a.normal.xyz,u))};
    return {a.pos.xyz,a.normal.xyz};
}
''')
s=sub(s,"if(vertices[id].pos.w>=42)","if(vertices[id].pos.w>=42 || (vertices[id].pos.w>=33 && u.probe.y>35.))")
s=sub(s,'    return {u.vp*float4(q.p,1),q.p,q.n,a.uv.xyz,a.uv.w,a.pos.w};','''    float4 field=0,tissue=0,key=0;
    if(a.pos.w==31 || a.pos.w==32) {
        Parcel p=((device const Parcel*)rows)[uint(a.uv.w)];
        float z=a.pos.w==31?saturate(a.pos.y):1.;
        float T=p.pose.z;
        float brown=mix(p.contact.y,p.protein.z,z);
        field=float4(T,p.pose.w,p.protein.x,p.protein.y);
        tissue=float4(p.emulsion.xy,brown,p.protein.w);
        key=float4(p.bond.x,p.bond.w,p.emulsion.w,p.contact.z);
    }
    return {field,tissue,key,u.vp*float4(q.p,1),q.p,q.n,a.uv.xyz,a.uv.w,a.pos.w};''')
s=replace(s,'    } else if(mat==30) {','    } else if(mat==5||mat==6)',Path('Coating.metal').read_text())
s=replace(s,'    } else {\n        bool section=mat>=20;', '    float3 light=u.bake.x', '    }\n')
s=sub(s,'    if(mat==11||mat==12||mat==21||mat==22) light*=.60;','    if(mat==31) light*=.62; else if(mat==32) light*=.72;')
s=replace(s,'    float r=1.;\n    float pick=hash(', '    p+=float3(18*sin', '''    uint k=min(uint(hash(seed+42.)*u.config.z),uint(u.config.z)-1);
    Parcel food=((device const Parcel*)rows)[k];
    float3 p=float3(food.world.x,food.pose.x+food.world.w,food.world.y);
''')
s=sub(s,'i>=42?u.film.y:u.effect.x','u.effect.x')
Path('cache/Ice.metal').write_text(s)
