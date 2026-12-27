"""Derive an offline renderer from the intact Lab renderer. Fail on source drift."""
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
g=sub(g,'let spin = tilt+(steak ? 0.17 : (egg ? 0.04 : -0.29+0.11*Float(piece)))','let spin:Float = steak ? 0 : tilt')
Path('cache/Geometry.swift').write_text(g)
r=(root/'Sources/Renderer.swift').read_text()
r=replace(r,'/// Only physical dimensions','private struct GPUScene','')
r=replace(r,'extension LabSnapshot','final class KitchenRenderer','')
r=replace(r,'    private var current:', '    static let format=', '''
    private var shadowX:Float?
    private var lensCache:[Bool:Storage]=[:]
    var lensY:Float=0
    var depthImage:MTLTexture {depth!}
''')
r=sub(r,'private let queue:MTLCommandQueue','let queue:MTLCommandQueue')
r=replace(r,'    private func fields(', '        let quality=view.quality', '''
    func encode(_ output:MTLTexture, _ s:Record, _ view:Presentation) throws -> MTLCommandBuffer {
        let callback:((Double)->Void)?=nil
        let drawable:MTLDrawable?=nil
        if lensCache[view.cut]==nil {
            lensCache[view.cut]=Storage(device,Mesh.food("steak",seed:1845,depth:28,cut:view.cut))
        }
        let food=lensCache[view.cut]
        let fieldBuffer=device.makeBuffer(bytes:s.layers,length:s.layers.count*16,options:.storageModeShared)!
        let sweepBuffer=device.makeBuffer(bytes:s.rows,length:s.rows.count*16,options:.storageModeShared)!
        shadowX=nil
''')
r=sub(r,'samples,.renderTarget,.memoryless)\n            msaa','samples,[.renderTarget,.shaderRead],.private)\n            msaa')
r=sub(r,'pass.depthAttachment.storeAction = .dontCare','pass.depthAttachment.storeAction = .store')
r=replace(r,'        let shape=ShapeFrame','        let eye=focus','''        let stage=station
        let x:Float=s.on ? 0:351
        let o=view.orbit
        let focus=V3(x+o.offset.x,lensY,o.offset.y)
''')
r=replace(r,'        let contact=s.footprintContact','        guard let cmd=queue.makeCommandBuffer()','''        let steam=saturate(Float(s.obs["evapGps"]!*15))
        let vapor:Float=0
        let survey=V4.zero
        var u=GPUScene(vp:vp,sun:sun,eye:V4(eye,0),right:V4(cos(o.yaw),0,-sin(o.yaw),0),
                up:V4(-sin(o.yaw)*sin(o.pitch),cos(o.pitch),-cos(o.yaw)*sin(o.pitch),0),
                scene:V4(x,Float(s.obs["panC"]!),view.phase,Float(view.field.rawValue)),
                config:V4(12,s.flip ? 1:0,Float(s.nz),1.845),
                effect:V4(steam,Float(s.obs["dripGps"]!),Float(s.obs["fatG"]!),s.on ? 1:0),
                optical:.zero,probe:V4(0,0,0,view.cut ? 1:0),stretch:V4(repeating:1),zones:.zero,rates:.zero,
                butter:.zero,film:.zero,sweep:V4(0,Float(s.nx),1,130),survey:survey,pool:.zero,sources:.zero,bake:.zero)
''')
r=r.replace(';if edge>0 {pat.draw(e)}','')
Path('cache/FilmRenderer.swift').write_text(sub(r,'_ s:LabSnapshot','_ s:Record'))
s=(root/'Shaders/Kitchen.metal').read_text()
s=sub(s,'    if(u.sweep.x>0 && a.pos.w>=10', '''    // Height is sampled from the current deformed mesh in material coordinates.
    if(a.pos.w==12 || a.pos.w==22) {
        float col=clamp((a.uv.x*.5+.5)*u.sweep.y-.5,0.,u.sweep.y-1.);
        int j=int(col), k=min(j+1,int(u.sweep.y)-1);
        float scale=mix(rows[j].geometry.w,rows[k].geometry.w,col-j)/28.;
        float3 p=world(a,u);p.y*=scale;
        float3 n=a.normal.xyz;n.y/=scale;
        n.x-=n.y*a.uv.z*(rows[k].geometry.w-rows[j].geometry.w)*u.sweep.y/130.;
        return {p,normalize(n)};
    }
    if(u.sweep.x>0 && a.pos.w>=10''')
s=sub(s,'    float4 network;  // gel, stiffness, dry matrix, dry protein exposure','    float4 network;  // ice / water, gel, dry matrix, dry protein exposure')
s=sub(s,'        Layer a;\n        if(swept)', '''        Layer a;
        if(food==12){
            a=blend(fieldAt(layers,count,left,z),fieldAt(layers,count,right,z),at-left);
        } else if(swept)''')
s=sub(s,'float3 key=mode==3?flags(region):palette(mode==1?T/220:water,mode);','''float3 key;
            if(mode==3){
                float f=saturate(a.network.x);
                key=mix(float3(.055,.088,.158),float3(.04,.67,.846),sqrt(f));
                key=mix(key,float3(.91,.99,1.),smoothstep(.30,.96,f));
            } else if(mode==1) {
                float3 c0=float3(.18,.10,.43), c1=float3(.09,.50,.81), c2=float3(.18,.78,.68);
                float3 c3=float3(.996,.85,.42),c4=float3(1.,.42,.14),c5=float3(.70,.084,.104);
                key=T<0?mix(c0,c1,saturate((T+20.)/20.)):T<20?mix(c1,c2,T/20.):
                    T<60?mix(c2,c3,(T-20.)/40.):T<100?mix(c3,c4,(T-60.)/40.):mix(c4,c5,saturate((T-100.)/80.));
            } else key=palette(water,mode);''')
s=sub(s,'            ao=.84+.16*speck;', '''            ao=.84+.16*speck;
            // Illustrative scattering from LOCAL ice, no deposited frost inventory.
            float glazed=saturate(a.network.x);
            float flecks=smoothstep(.42,.84,grit.z*.46+wave*.64+ridges*.41);
            c=mix(c,float3(.47,.635,.73)*(.59+.51*wave+.32*grit.x),
                  glazed*(.48+.41*flecks));
            n=normalize(n+glazed*grit.xzy*.33);
            rough=mix(rough,.58,glazed);
            scatter+=.10*glazed;''')
s=sub(s,'        bool swept=u.sweep.x>0;', '''        if(food==12) coord=float2(in.uv.x*65.,in.uv.y*(u.config.y>.5?-46.:46.))+float2(.39,.63)*28.*z+seed;
        bool swept=u.sweep.x>0;''')
Path('cache/Ice.metal').write_text(s)
