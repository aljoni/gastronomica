#include <metal_stdlib>
using namespace metal;

// All geometric distances are in millimetres. Linear rendering into an sRGB target.
struct Uniforms {
    float4x4 vp, sun;
    float4 eye, right, up;
    float4 scene;    // food x, prescribed plate C, visual phase, display channel
    float4 config;   // material, reversed slab, cell count, noise coordinate
    float4 effect;   // vapour amplitude, liquid flux, melted fat g, on pan
    float4 optical;  // visual-depth averages for egg, surface flux activity
    float4 probe, stretch, zones, rates;
    float4 butter, film; // block side and film radius mm, browning, damage, foam, steam, T, underside
    float4 sweep;     // mechanical intervals, axial station count, lanes per station, initial length
    float4 survey;    // map on, inspected station (-1 for all), initial width and depth
    float4 pool;      // equivalent radius, water fraction, released lipid g, depth mm
    float4 sources;   // exudate vapour intensity, added-medium share, lane offset mm
};
struct SweepRow {
    float4 geometry; // horizontal position, underside lift, slope, thickness
    float4 state;    // local width, lean share, geometric support fraction, vapour CDF
};
struct Vertex { float4 pos,normal,uv; };
struct Varying {
    float4 pos [[position]];
    float3 w,n,uv;
    float piece;
    float mat [[flat]];
};
struct Layer {
    float4 field; // T, moisture, denatured, coagulated
    float4 color; // browning, degradation, liquidFat/fat, activity
    float4 physical; // centre and upper edge fractions, mobile water fraction, protein per dry mass
    float4 network;  // gel, stiffness, dry matrix, dry protein exposure
};
float rimMask(float2 uv,float radius){
    float r=length(float2(uv.x,uv.y*sqrt(max(0.,1.-uv.x*uv.x))));
    return radius>0?smoothstep(radius-.014,radius+.014,r):0;
}
float3 warp(Vertex a,constant Uniforms &u) {
    if(a.pos.w<10 || a.pos.w==30) return float3(1.);
    float h=u.stretch.y;
    if(u.config.x==10){
        h=mix(h,u.stretch.z,1.-smoothstep(.39,.81,a.uv.x));
        h=mix(h,u.stretch.w,1.-smoothstep(17.,22.,a.uv.y));
    } else if(u.config.x==12) h=mix(h,u.stretch.z,rimMask(a.uv.xy,u.zones.x));
    return float3(u.stretch.x,h,u.stretch.x);
}
float3 world(Vertex a, constant Uniforms &u) {
    if(a.pos.w==30) return float3(-47,.08,66)+a.pos.xyz*u.butter.x;
    float3 p=a.pos.xyz*warp(a,u);
    if (a.pos.w==10 || a.pos.w==20) {
        float hz=1.+(u.zones.w-1.)*(1.-smoothstep(21.,44.,a.uv.y));
        p.xz*=hz;
        if(u.film.w>.5) p.y=.12+1.5*a.uv.z;
    }
    if (a.pos.w>=10) p.x+=u.scene.x;
    return p;
}
// Sweep the strip along the *reported* piecewise-linear underside. all knot
// coordinates are mm. The normals smooth adjacent slopes without moving the mesh.
struct SurfacePoint { float3 p,n; };
SurfacePoint surfacePoint(Vertex a,constant Uniforms &u,device const SweepRow *rows) {
    if(u.sweep.x>0 && a.pos.w>=10 && a.pos.w<30) {
        float x=saturate(a.pos.x)*u.sweep.x;
        int i=min(int(x),int(u.sweep.x)-1);
        SweepRow lo=rows[i],hi=rows[i+1];
        float4 g=mix(lo.geometry,hi.geometry,x-i);
        float halfWidth=.5*mix(lo.state.x,hi.state.x,x-i);
        // Solver thickness is measured vertically. The second visible strip is
        // the other half of an assembly with two equal transverse projections.
        float3 p=float3(u.scene.x+g.x,g.y+a.pos.y*g.w+.016,halfWidth*a.pos.z+u.sources.z*a.uv.w);
        float dx=max(.0001,hi.geometry.x-lo.geometry.x);
        float dy=g.z+a.pos.y*(hi.geometry.w-lo.geometry.w)/dx;
        float dz=a.pos.z*.5*(hi.state.x-lo.state.x)/dx;
        float3 n=a.normal.xyz/float3(dx*u.sweep.x,max(.0001,g.w),max(.0001,halfWidth));
        n.x-=n.y*dy+n.z*dz;
        return {p,normalize(n)};
    }
    float3 n=normalize(a.normal.xyz/warp(a,u));
    if(a.pos.w==10 && u.film.w>.5) n=float3(0,1,0);
    return {world(a,u),n};
}
vertex Varying surface(uint id [[vertex_id]],device const Vertex *vertices [[buffer(0)]],
                       constant Uniforms &u [[buffer(1)]],device const SweepRow *rows [[buffer(3)]]) {
    Vertex a=vertices[id];
    SurfacePoint q=surfacePoint(a,u,rows);
    return {u.vp*float4(q.p,1),q.p,q.n,a.uv.xyz,a.uv.w,a.pos.w};
}
vertex float4 shadow(uint id [[vertex_id]],device const Vertex *vertices [[buffer(0)]],
                    constant Uniforms &u [[buffer(1)]],device const SweepRow *rows [[buffer(3)]]) {
    return u.sun*float4(surfacePoint(vertices[id],u,rows).p,1);
}
constexpr sampler repeatS(coord::normalized, address::repeat, filter::linear);
constexpr sampler cmpS(coord::normalized, address::clamp_to_edge, filter::linear,compare_func::less_equal);
typedef texture2d<float> Noise;
float4 rnd(Noise t,float2 p){return t.sample(repeatS,p*(1.0/256.0));}
float noise(Noise t,float2 p){return rnd(t,p).x;}
float fbm(Noise t,float2 p){
    float v=noise(t,p)*0.53; p=float2(p.x+p.y,p.y-p.x)*1.48;
    v+=noise(t,p)*0.267; p=float2(p.x-p.y,p.y+p.x)*1.49;
    v+=noise(t,p)*0.135+noise(t,p*2.06)*0.068;
    return v;
}
float sq(float x){return x*x;}
float3 paint(float3 c){return c*c;}
float3 tonemap(float3 x){
    x=max(float3(0),x);
    const float a=2.51,b=.03,c=2.43,d=.59,e=.14;
    return saturate((x*(a*x+b))/(x*(c*x+d)+e));
}
float3 palette(float x, int view) {
    x=saturate(x);
    if(view==2) return mix(mix(float3(.19,.082,.048),float3(.95,.76,.46),smoothstep(0.,.42,x)),
                           mix(float3(.11,.7,.79),float3(.02,.19,.49),smoothstep(.70,1.,x)),smoothstep(.35,.76,x));
    return mix(mix(float3(.10,.17,.45),float3(.03,.75,.74),smoothstep(.03,.27,x)),
               mix(float3(.99,.78,.20),float3(.79,.09,.08),smoothstep(.52,.94,x)),smoothstep(.21,.52,x));
}
float visibility(depth2d<float> sm,constant Uniforms &u,float3 p,float3 n){
    float3 pos=(u.sun*float4(p+n*.23,1)).xyz;
    float2 uv=pos.xy*float2(.5,-.5)+.5;
    if(any(abs(pos.xy)>.99)) return 1.;
    float vis=0;
    const float2 offsets[8]={float2(.16,.54),float2(-.45,.02),float2(.63,-.4),float2(-.75,.7),
             float2(-.3,-.55),float2(.65,.75),float2(.1,-.99),float2(.9,.1)};
    for(int i=0;i<8;i++) vis+=sm.sample_compare(cmpS,uv+offsets[i]*.00172,pos.z-.0006);
    return vis*.125;
}
float3 fresnel(float3 f,float x) {return f+(1.-f)*powr(saturate(1.-x),5.);}
float3 brdf(float3 n, float3 v, float3 l,float3 color, float rough,float3 f0) {
    float3 h=normalize(v+l);
    float nl=saturate(dot(n,l)), nv=max(.01,dot(n,v)),nh=saturate(dot(n,h));
    float a=sq(rough),a2=a*a,k=sq(rough+1)*.125;
    float D=a2/(M_PI_F*sq(nh*nh*(a2-1)+1));
    float G=.25/((nv*(1-k)+k)*(nl*(1-k)+k));
    float3 f=fresnel(f0,dot(h,v));
    return ((1-f)*color*(1/M_PI_F)+D*G*f)*nl;
}
// Analytic rectangular studio lights: two panes, transom, warm strip and overhead bounce.
float3 studio(float3 r, float rough) {
    float2 st=r.xy/max(.04,-r.z);
    float b=rough*rough*1.8+.018;
    float2 d=abs(st-float2(-.57,.98))-float2(.84,.74);
    float window=1-smoothstep(-b,b,max(d.x,d.y));
    window*=.26+.74*smoothstep(.018,.055+b*.38,abs(st.x+.62));
    window*=.45+.55*smoothstep(.009,.04+b*.4,abs(st.y-1.32));
    float strip=(1.-smoothstep(.04,.12+b*.7,abs(r.x-.69)))*smoothstep(.08,.52,r.y)*smoothstep(.0,.35,-r.z);
    float cap=powr(max(.0,r.y),6.);
    return (float3(.21,.25,.34)*(.36+cap) + float3(3.2,3.4,3.7)*window +
         float3(2.0,1.42,.98)*strip + .25*cap) / (1+rough*rough*4);
}
Layer blend(Layer a,Layer b,float t) {
    return {mix(a.field,b.field,t),mix(a.color,b.color,t),mix(a.physical,b.physical,t),mix(a.network,b.network,t)};
}
// Interpolate in physical depth. A material index no longer encodes a uniform distance.
Layer fieldAt(device const Layer *layers,int n,int region,float z){
    int lo=n*region,hi=lo+n-1;
    if(z<=0.) return layers[lo];
    if(z>=1.) return layers[hi];
    while(hi-lo>1){
        int mid=(lo+hi)/2;
        if(z<layers[mid].physical.x) hi=mid; else lo=mid;
    }
    Layer a=layers[lo],b=layers[hi];
    return blend(a,b,saturate((z-a.physical.x)/(b.physical.x-a.physical.x)));
}
float3 flags(int region){
    return region==0?float3(.15,.74,.69):(region==1?float3(.98,.63,.18):float3(.81,.28,.36));
}
float3 castLight(float3 n, float3 v,float3 c,float rough,float metal,float spec,float vis,float ambient,float scatter){
    float3 f=mix(float3(spec),c,metal);
    float3 albedo=c*(1-metal);
    float3 l=normalize(float3(-.63,1,-.52));
    float3 warm=normalize(float3(.83,.43,.27));
    float nv=saturate(dot(n,v));
    float3 diffuse=albedo*float3(.43,.405,.40)*(.42+.58*n.y)*ambient;
    float3 s=brdf(n,v,l,albedo,max(.25,rough),f)*float3(3.28,3.05,2.70)*vis;
    s+=brdf(n,v,warm,albedo,max(.37,rough),f)*float3(.96,.72,.52)*ambient;
    float3 reflection=studio(reflect(-v,n),rough)*fresnel(f,nv);
    s+=albedo*scatter*(.2+.4*(1-nv)+.45*saturate(dot(n,-l)))*float3(1.12,.81,.60);
    return diffuse+s+reflection*mix(.38,1.,vis)*ambient;
}
// Circular menisci with displaced highlights. This is visual detail, not a second fluid model.
float4 beads(Noise map,float2 p,float chance,float phase) {
    float4 pick=rnd(map,floor(p)+.5);
    float2 xy=fract(p)-.5-(pick.xy-.5)*.48;
    float rad=(.052+.19*pick.z)*(.9+.1*sin(phase+pick.x*7));
    float d=length(xy)/rad;
    float mask=(1-smoothstep(.85,1.09,d))*step(pick.w,chance)*saturate(chance*24);
    float glint=1-smoothstep(.12,.38,length(xy/rad+float2(.35,.38)));
    return float4(xy/rad,glint,mask);
}
fragment float4 cook(Varying in [[stage_in]], constant Uniforms &u [[buffer(1)]],
                     device const Layer *layers [[buffer(2)]], device const SweepRow *rows [[buffer(3)]],
                     Noise tex [[texture(0)]],
                     depth2d<float> sm [[texture(1)]]) {
    float3 p=in.w,n=normalize(in.n),v=normalize(u.eye.xyz-p);
    if(dot(n,v)<0) n=-n;
    int mat=int(in.mat),mode=int(u.scene.w);
    float3 c=float3(.1);
    float rough=.62, metal=0, ao=1, spec=.034, scatter=0,alpha=1;
    float3 emission=0;
    float2 q=p.xz;
    float radius=length(q);
    float vis=visibility(sm,u,p,n);
    float seed=u.config.w;
    float3 original=n;
    float fine = rnd(tex,q*3.4+p.y).x;
    float oil=0;
    if(mat==0) { // slate
        float b=fbm(tex,q*.11)+.20*fine;
        c=paint(float3(.164,.163,.155)*(.55+.75*b));
        ao*=.60+.40*smoothstep(178.,250.,max(abs(q.x),abs(q.y)));
        rough=.9;
    } else if(mat==1||mat==3) {
        float r=abs(radius-151.);
        c=float3(.006,.008,.012)+.0009*fine;
        c+=float3(.12,.112,.09)*(1.-smoothstep(.12,.63,r));
        float a=atan2(q.y,q.x);
        float ring=(1-smoothstep(.05,.56,abs(radius-161.)))*step(.70,fract(a*22.918));
        c+=.065*ring;
        float level=saturate((u.scene.y-35)/205);
        emission+=float3(1.,.082,.004)*level*level*(.38*exp(-sq((radius-131)/12.))+
                 max(0.,1.-smoothstep(.65,1.25,abs(radius-140.)))*1.4);
        ao*=.23+.77*smoothstep(120.,167.,radius);
        rough=.31; spec=.016;
    } else if(mat==2) {
        c=float3(.48,.495,.52)*(.71+.43*noise(tex,float2(q.x*.06,q.y*6.)+p.y));
        rough=.28;metal=.96;
    } else if(mat==4){
        float2 pos=q+p.y*float2(.47,.72);
        float4 grain=rnd(tex,pos*5.3);
        float grit=grain.b+noise(tex,pos*1.7)*.6;
        float patch=fbm(tex,q*.054);
        float rim=smoothstep(37.,39.,p.y);
        c=float3(.021,.021,.022)*(.53+grit*.44+patch*.28);
        float lathe=sin(radius*20.)*.0015;
        c+=lathe+rim*.055;
        rough=.52+.18*grit-.23*patch-rim*.18; spec=.023;metal=.12;
        float2 f=q-float2(u.scene.x,0);
        float distance=length(f/float2(1.,u.config.x==11?.53:.86));
        float side=1-smoothstep(67.,107.,distance);
        float wetness=fbm(tex,pos*.095)*.8+fbm(tex,pos*.034)*.42;
        oil=u.sweep.x>0?0.:smoothstep(.59,.86,wetness)*side;
        rough=mix(rough,.323,oil);
        c*=1-.34*oil;
        // No permanent beads. A larger wet film responds only to measured drip.
        float pool=saturate(u.effect.y*180)*u.effect.w*side;
        float4 pocket=beads(tex,pos*.066,pool*.76,u.scene.z);
        rough=mix(rough,.16,pocket.w);
        c*=1.-.37*pocket.w;
        float4 bead=beads(tex,pos*.235,side*.54*u.optical.w+pool*.36,u.scene.z*6);
        n=normalize(n+float3(pocket.x,0,pocket.y)*pocket.w*.32);
        emission+=pocket.z*pocket.w*.42;
        n=normalize(n+float3(grain.x-.5,grain.y-.5,grain.z-.5)*(.088-.065*oil)
            +float3(bead.x,0,bead.y)*bead.w*.65);
        emission+=bead.w*bead.z*(.23+u.optical.w*.69)*(.25+.75*vis);
        ao=.96-.43*smoothstep(82.,125.,radius)*(1.-smoothstep(0.,25.,p.y));
        ao*=1.-(u.sweep.x>0?.17:.48)*(1.-smoothstep(34.,87.,distance));
        // Composite the optional added charge over the separate tissue-release pool.
        for(int layer=0;layer<2;++layer) {
            bool released=layer==0;
            float R=released?u.pool.x:u.butter.y;
            if(R<=0 || radius>=116.) continue;
            // Pools occupy an equivalent area. No resolved flow, individual drops
            // or oil penetration is implied by the seeded perimeter.
            float2 centre=released?float2(0):float2(-47,66)*(1.-smoothstep(0.,78.,R));
            float2 pc=q-centre;
            float theta=atan2(pc.y,pc.x);
            float arc=1.+.077*sin(3.*theta+.2)+.056*cos(7.*theta)+.031*sin(11.*theta+1.1);
            float aspect=(released && u.config.x==11)?mix(.70,1.,smoothstep(42.,90.,R)):.964;
            float d=length(pc*float2(aspect,1./aspect))-R*arc;
            d+=min(1.,R/8.)*((fbm(tex,q*.059)-.5)*13.+(patch-.5)*4.);
            float film=(1.-smoothstep(-.45,.65,d))*(1.-smoothstep(110.,116.,radius));
            float edge=exp(-abs(d)*1.2)*film;
            float humidity=smoothstep(.34,.74,fbm(tex,q*.075+u.scene.z*.085)+.07*sin(theta*9.));
            float boil=released?u.sources.x:u.film.x;
            float milk=released?0.:(1.-smoothstep(8.,100.,u.film.z))*.47+(.07+.38*humidity)*boil;
            float reaction=sqrt(u.butter.z);
            float sediment=pow(saturate(fbm(tex,q*.37)*1.42-.29),3.);
            float3 fat=mix(float3(.044,.022,.003),float3(.59,.379,.067),milk);
            fat=mix(fat,float3(.096,.019,.002)*(.56+sediment),saturate(reaction*1.8));
            fat=mix(fat,float3(.012,.004,.002),u.butter.w);
            if(released) {
                // Amber reflection on a dark substrate. Aqueous pools have less
                // chroma. Highlights respond to vapour activity and local light.
                float lipid=(1.-u.pool.y)*smoothstep(0.,.3,u.pool.w);
                fat=mix(c*.52,float3(.083,.041,.008),lipid);
            }
            c=mix(c,fat*(.38+.79*patch+.32*grit),film);
            c*=1.-.63*sediment*film*reaction;
            rough=mix(rough,.112+.19*milk,film);
            metal*=1.-film;
            spec=mix(spec,.036,film);
            float ripples=film*(.011+.054*boil);
            if(released) {
                ripples+=.018*film;
                float2 grad=pc/max(1.,length(pc));
                n=normalize(float3(grad.x*edge*.35,1.,grad.y*edge*.35));
                emission+=float3(.97,.73,.49)*edge*(.13+.41*patch);
            }
            n=normalize(mix(n,float3(0,1,0),film*.92)+ripples*float3(grain.x-.5,0,grain.y-.5));
            float bubbles=boil*(.23+.77*humidity);
            float4 suds=beads(tex,q*.24,bubbles,u.scene.z*5.);
            float4 froth=beads(tex,q*.65,bubbles,u.scene.z*7.);
            // Specular ring, dark centre and highlights of the larger vapour pockets.
            float4 large=beads(tex,q*.115,bubbles*.84,u.scene.z*6.);
            float rim=smoothstep(.57,.92,length(large.xy));
            c=mix(c,c*.42+float3(.44,.33,.17)*rim,large.w*film);
            n=normalize(n+float3(large.x,0,large.y)*large.w*.59*film);
            emission+=film*large.w*(large.z*.91+rim*.13);
            float sparkle=film*(suds.w+.65*froth.w);
            c+=float3(.8,.66,.4)*sparkle*(.19+.49*smoothstep(.61,.97,length(suds.xy)));
            n=normalize(n+film*(float3(suds.x,0,suds.y)*suds.w+float3(froth.x,0,froth.y)*froth.w)*.51);
            emission+=float3(1,.83,.54)*(.13*edge+film*(suds.w*suds.z+.56*froth.w*froth.z));
        }
    } else if(mat==30) {
        float2 local=p.xz-float2(-47,66);
        float soft=smoothstep(5.,35.,u.film.z);
        float stria=fbm(tex,local*float2(2.4,.17)+p.y*.6);
        float mottle=fbm(tex,local*.24+p.y*.2);
        c=mix(float3(.91,.69,.315),float3(.752,.427,.071),soft);
        c*=.80+.16*mottle+.10*stria+.04*fine;
        n=normalize(n+float3(stria-.5,0,fine-.5)*(.11-soft*.07));
        rough=.45-.255*soft;spec=.032;scatter=.16;
        ao=.54+.46*smoothstep(0.,3.,p.y);
    } else if(mat==5||mat==6){
        float2 f=mat==5 ? q-float2(351,0) : float2(-.64*p.x-.76*p.z,.76*p.x-.64*p.z);
        float lane=floor((f.x+18)/36);
        float2 warped=f+float2(1.3*sin(f.y*.033)+.74*sin(f.y*.09+lane),lane*11);
        float grain=fbm(tex,warped*float2(.93,.045));
        float stripe=sin(warped.x*2.2+grain*8);
        float edge=mat==5?min(140.-abs(f.x),176.-abs(f.y)):100.;
        float groove=1-smoothstep(1.25,2.5,abs(edge-14.));
        float g=.42+.6*grain+.07*stripe+.11*noise(tex,float2(lane,4.3))+.065*fine;
        c=paint(float3(.51,.288,.14)*g)*(1-.54*groove);
        if(mat==6) c*=float3(.74,.53,.4);
        rough=.51+.24*grain;
        ao=1-.34*(1-smoothstep(38.,92.,length(q-float2(u.scene.x,0))));
        n=normalize(n+float3(.054*(grain-.5),0,.036*(fine-.5)));
    } else if(mat==7){
        float w=abs(.971*(q.x+275)+.238*(q.y-28));
        float stripe=1.-smoothstep(1.,1.6,abs(w-46));
        stripe+=1.-smoothstep(.5,1.,abs(w-50));
        c=mix(float3(.49,.432,.34),float3(.03,.052,.054),saturate(stripe))*(fine*.52+.56);
        rough=.87;
    } else if(mat==8||mat==9){
        c=float3(.69,.63,.52);
        if(mat==9) c*=.66+fine*.68;
        rough=mat==8?.23:.75;
    } else {
        bool section=mat>=20;
        int food=section?mat-10:mat;
        int count=int(u.config.z);
        float z=u.config.y>.5?1-in.uv.z:in.uv.z;
        if(u.film.w>.5) z=u.config.y;
        float2 f=q-float2(u.scene.x,0);
        float2 coord=f/u.stretch.x+float2(.39,.63)*p.y+seed;
        float2 uv=in.uv.xy;
        bool swept=u.sweep.x>0;
        int stations=max(1,int(u.sweep.y)),lanes=max(1,int(u.sweep.z));
        float along=saturate(.5*uv.x+.5)*stations;
        int station=min(int(along),stations-1);
        float at=clamp(along-.5,0.,float(stations-1));
        int left=int(at),right=min(left+1,stations-1);
        int row=int(u.sweep.x)+1;
        float leanShare=.55;
        if(swept) {
            // Keep natural texture features and lane masks in material coordinates.
            // Only the picking and field orientation change at a turn.
            if(u.config.y>.5) uv.y=-uv.y;
            coord=uv*float2(.5*u.sweep.w,.5*u.survey.z)+float2(.39,.63)*u.survey.w*z+seed+47.*in.piece;
            leanShare=mix(rows[row+left].state.y,rows[row+right].state.y,at-left);
            if(u.survey.x>.5) {
                float contact=rows[row+station].state.z;
                float3 key=mix(float3(.047,.38,.495),float3(1.,.53,.19),contact);
                float edge=smoothstep(.47,.50,abs(fract(along)-.5));
                float selected=u.survey.y==float(station)?1.:0.;
                key=mix(key,float3(1.),edge*(.27+.47*selected));
                return float4(paint(key)*(.88+.12*abs(n.y)),1);
            }
        } else if(food==12) {uv.x=f.x*.0155; uv.y=f.y*.021;}
        float3 grit=rnd(tex,coord*3.6).xyz-.5;
        float wave=fbm(tex,coord*.26);
        float coarse=fbm(tex,coord*.066);
        float ridges=fbm(tex,coord*float2(.25,1.35)+coarse*1.7);
        float2 perturb=rnd(tex,coord*.75).xy-.5;
        float mask=0;
        int region=0;
        float yolk=0, ridge=0;
        if(food==10){
            float rad=in.uv.x;
            yolk=(1.-smoothstep(19.4,20.9,in.uv.y));
            mask=1.-smoothstep(u.zones.z-.12,u.zones.z+.11,rad+(wave-.5)*.08);
            region = yolk>.5?2:(mask>.5?1:0);
        } else if(food==11 && swept) {
            // Partition the width into interleaved lanes with unequal shares.
            // Longitudinal meanders use reference coordinates, even on a turn.
            float alongStrip=uv.x+in.piece*.76;
            float a=alongStrip*5.7+seed;
            float b=alongStrip*9.6-seed;
            float soft=ridges-.5;
            float broad=sin(a)*.12+sin(b)*.056+sin(2.21*b+seed)*.028;
            float w=uv.y+1.+.066*soft+.028*(coarse-.5)+.016*grit.y;
            float lean=2.*leanShare,lipid=2.-lean;
            float L1=lean*(.24+broad);
            float L2=lean*(.65+.09*cos(.5*a-2.1)+.033*sin(1.93*b));
            float F1=lipid*(.22+.11*sin(b-.35)+.034*cos(1.58*a));
            float F2=lipid*(.71+.14*sin(a+.7)+.08*cos(1.2*b));
            float feather=max(.009,fwidth(uv.y)*.72);
            float edgeA=smoothstep(L1-feather,L1+feather,w);
            float edgeB=smoothstep(L1+F1-feather,L1+F1+feather,w);
            float edgeC=smoothstep(L2+F1-feather,L2+F1+feather,w);
            float edgeD=smoothstep(L2+F2-feather,L2+F2+feather,w);
            float edgeE=smoothstep(lean+F2-feather,lean+F2+feather,w);
            mask=saturate(edgeA-edgeB+edgeC-edgeD+edgeE);
            region=mask>.5?1:0;
        } else if(food==11){
            float b=uv.y+.135*sin(7*uv.x+seed)+.067*sin(18*uv.x+uv.y*3)+.17*(coarse-.5)+.12*(wave-.5);
            float seam=abs(b+.22+.13*cos(uv.x*4+seed));
            float ribs=abs(b-.55+.12*cos(uv.x*5+uv.y*2));
            mask=1.-smoothstep(.17,.23,seam);
            mask=max(mask,1.-smoothstep(.12,.18,ribs));
            mask=max(mask,smoothstep(.73,.86,-b));
            mask=max(mask,(1.-smoothstep(.012,.041,abs(b-.16-sin(uv.x*5)*.11)))*.86);
            region=mask>.5?1:0;
        }
        if(food==12 && u.zones.x>0) {
            mask=rimMask(in.uv.xy,u.zones.x);
            region=mask>.5?1:0;
        }
        Layer a;
        if(swept) {
            // A field keeps its physical depth bracket at each axial station.
            Layer x=fieldAt(layers,count,left*lanes,z);
            Layer y=fieldAt(layers,count,right*lanes,z);
            if(lanes==2) {
                x=blend(x,fieldAt(layers,count,left*lanes+1,z),mask);
                y=blend(y,fieldAt(layers,count,right*lanes+1,z),mask);
            }
            a=blend(x,y,at-left);
        } else {
            a=fieldAt(layers,count,0,z);
            if(food!=12 || u.zones.x>0) a=blend(a,fieldAt(layers,count,1,z),mask);
            if(food==10) a=blend(a,fieldAt(layers,count,2,z),yolk);
        }
        float T=a.field.x, water=a.field.y, cooked=a.field.z, coag=a.field.w;
        if(mode!=0){
            float3 key=mode==3?flags(region):palette(mode==1?T/220:water,mode);
            // Heat maps are scalar colours. Restrict presentation shading to a small directional cue.
            int k=int(u.probe.y), base=(swept?station*lanes+region:region)*count;
            float lower=k==0?0:layers[base+k-1].physical.y;
            float emphasis = u.probe.z>0 && region==int(u.probe.x) && z>=lower && (k==count-1 || z<layers[base+k].physical.y) ? 1:0;
            if(swept && u.survey.y>=0. && station!=int(u.survey.y)) emphasis=0.;
            float3 rgb=mix(paint(key),float3(1),emphasis*.34);
            return float4(rgb*(.78+.22*saturate(dot(n,normalize(float3(-.5,1,.3))))),1);
        }
        float brown=a.color.x, damage=a.color.y;
        float crust=saturate(1.-exp(-brown*18));
        float dry=smoothstep(.22,.85,1-water);
        float burn=smoothstep(.02,.74,damage);
        float mobile=smoothstep(.0,.28,a.physical.z);
        float exposure=saturate(a.network.w*a.physical.w);
        burn+= (1.-burn)*exposure;
        float setMatrix=a.network.z;
        float speck=saturate(.54+1.42*(wave-.5)+.54*(ridges-.5)+grit.x*.65);
        if(food==10){
            // The lower portion of the yolk column is albumen.
            yolk*=smoothstep(u.zones.y-.018,u.zones.y+.018,z);
            float through=mix(u.optical.x,u.optical.y,mask);
            float fog=saturate(.75*cooked+.55*coag+(section?0.:1.44*through)+.65*setMatrix);
            float clouds=smoothstep(.03,.99,fog*(.97+coarse*.39)+(.22*wave-.11)*fog);
            float lip=smoothstep(.90,.997,in.uv.x+(wave-.5)*.077);
            c=mix(float3(.30,.274,.19),float3(.714,.746,.749),clouds);
            c*=.92+wave*.13;
            alpha=mix(.087+.066*mask+.095*lip,1.,clouds);
            // Dry cap and subsurface scattering have different origins. In section show local state only.
            float setY=max(a.network.x,section?0.:u.optical.z*.86);
            float capDry=max(setMatrix,(1.-mobile)*(1.-water));
            float matt=saturate(.61*setY+.54*capDry+.23*(1.-mobile));
            float3 gold=mix(float3(.94,.174,.003),float3(.95,.54,.058),max(setY,coag));
            gold=mix(gold,float3(.64,.319,.045)*(.74+coarse*.41),capDry*.83);
            gold*=1.+matt*(grit.x*.16+.2*(ridges-.5));
            gold*=float3(1,(.72+smoothstep(4.,16.,p.y)*.52)*(.93+.15*coarse),1);
            c=mix(c,gold,yolk);
            rough=mix(.115,.36,clouds);
            rough=mix(rough,.138+.55*matt,yolk);
            rough=max(rough,.7*setMatrix);
            // The visible thin edge samples the browned underside of the white.
            float baseZ=u.config.y>.5?1.:0.;
            Layer under=fieldAt(layers,count,0,baseZ);
            float lowerBrown=under.color.x;
            if(!section) burn=max(burn,lip*lip*under.color.y*(.56+.44*speck));
            float amber=(1-exp(-lowerBrown*44))*lip*(.28+1.16*speck);
            float baked=saturate(crust*1.6+amber+.67*lip*dry*smoothstep(92.,141.,T));
            c=mix(c,float3(.47,.153,.014)*(.3+.9*speck),baked);
            float4 blister=beads(tex,coord*.119,(.12+lip*.75+smoothstep(.56,.74,in.uv.x)*.23)*clouds*mobile,0.);
            float mound=length(blister.xy);
            c*=1.-.28*blister.w*smoothstep(.6,.98,mound);
            n=normalize(n+float3(blister.x,0,blister.y)*blister.w*.75);
            float4 bead=beads(tex,coord*.20,(.12+lip*.61+u.optical.w*.25)*(1-yolk)*mobile*(section?0.:1.),u.scene.z*3.);
            n=normalize(n+float3(perturb.x,0,perturb.y)*(.082-.072*yolk)+float3(bead.x,0,bead.y)*bead.w*.62);
            n=normalize(n+float3(grit.x,0,grit.y)*(.033*clouds+.004)*(1-yolk));
            n=normalize(n+float3(grit.x,0,grit.y)*(.21*matt*yolk+.16*setMatrix));
            spec=.051*(1.-.54*matt*yolk); scatter=.17;
            alpha=mix(alpha,1.,yolk);
            emission+=bead.z*bead.w*.72;
            // Render translucency as a premultiplied dielectric reflection over the actual skillet.
        } else {
            // Optical cues only. No pigment chemistry or separate lipid loss is inferred.
            float cook=saturate(.58*cooked+.58*coag);
            float3 raw=food==12?float3(.193,.009,.012):float3(.282,.032,.026);
            float3 setColor=food==12?float3(.185,.068,.037):float3(.308,.071,.033);
            float3 lean=mix(raw,setColor,cook);
            lean*=.48+.63*wave+.48*ridges+.19*grit.x;
            float fat=mask;
            if(swept && lanes==2) {
                // Optical striations carry no additional adipose inventory.
                float2 strand=float2(coord.x*.063,coord.y*.34+.82*coarse);
                float vein=abs(fbm(tex,strand)-.49);
                float glint=(1.-smoothstep(.008,.043,vein))*smoothstep(.42,.72,wave);
                fat+=.34*glint*(1.-fat);
                lean*=.77+.36*fbm(tex,strand*float2(1.1,3.1));
            }
            if(food==12){
                float2 stretched=coord*float2(.093,.173);
                float vein=abs(fbm(tex,stretched+coarse*2.4)-.508);
                float group=smoothstep(.48,.76,coarse);
                fat=(1-smoothstep(.012,.045,vein))*group*.71;
                float rim=1-smoothstep(-.79,-.62,uv.y+.17*coarse+.16*(wave-.5)+.11*sin(uv.x*5));
                float band=abs(uv.y-.45*sin(3*uv.x+seed)-.24+(wave-.5)*.26);
                fat=max(fat,max(rim,1-smoothstep(.008,.069,band)));
                fat*=section?.64:1.;
            }
            float3 lipid=mix(float3(.82,.634,.519),float3(.458,.218,.075),a.color.z*.69+dry*.24);
            c=mix(lean,lipid*(.80+.37*ridges),fat);
            float toast=saturate(crust*(.79+speck*.54))*(food==11?(.94-.42*fat):1.);
            float fold=fbm(tex,coord*float2(.23,.48)+ridges*.72);
            float fissure=smoothstep(.626,.81,fold+.43*(coarse-.5));
            float3 roast=mix(float3(.007,.001,.0004),float3(.25,.072,.009),
                              saturate(speck+.84*(coarse-.49)-fissure*.55));
            roast*=1.-.68*fissure;
            c=mix(c,roast,toast);
            float grain=fbm(tex,float2(coord.x*.34,coord.y*2.6+wave*3));
            c*=.44+1.03*grain;
            c*=1.-.42*fissure;
            // Pinpoint reflections depend on wetness and retained liquid lipid.
            // Any lipid actually transferred is observed through the separate pan pool.
            float wet=saturate(mobile*.68+a.color.z*(.35+.9*fat))*(1.-burn);
            float4 dew=beads(tex,coord*.38,mobile*.68*(1.-burn)*(section?0.:1.),u.scene.z*.7);
            n=normalize(n+float3(dew.x,0,dew.y)*dew.w*.32);
            float shine=smoothstep(.56,.86,fold+.23*grit.y+.37*(coarse-.5))*wet;
            emission+=float3(1.,.86,.66)*(dew.z*dew.w*.42*smoothstep(.18,1.,abs(original.y))+shine*.10*(1.-fissure));
            rough=clamp(.25+dry*.22+toast*.20+grit.y*.15-.13*a.color.z*fat,.15,.82);
            float gloss=smoothstep(.56,.82,wave+.32*grit.x);
            rough=mix(rough,.16,saturate(.54*gloss*wet+shine*.91+dew.w*.64));
            float bump=.29+.38*toast;
            if(swept) {
                float2 st=coord*float2(.21,.66);
                float2 textureSlope=rnd(tex,st).xy-.5;
                float vein=mask*(1.-mask);
                n=normalize(n+float3(textureSlope.x*.10,0,textureSlope.y*(.2+vein)));
                bump*=.72;
            }
            n=normalize(n+float3(grit.x*.58+perturb.y,grit.z*.45,grit.y+ridges-.5)*bump);
            spec=.023-.008*toast+.057*shine; scatter=.055+.12*(1-dry);
            ao=.84+.16*speck;
        }
        c=mix(c,float3(.012,.008,.006)*(.25+speck),burn);
        rough=mix(rough,.89,burn);
        spec*=1-.49*burn;
        ao*=.62+.38*smoothstep(.0,3.,p.y);
        if(section) {vis=1;ao=1;}
    }
    float3 light=castLight(n,v,c,rough,metal,spec,vis,ao,scatter);
    if(mat==10 && alpha<1) {
        float3 highlight=studio(reflect(-v,n),rough)*fresnel(float3(.036),saturate(dot(n,v)));
        light+=highlight*(1-alpha)*1.6;
    }
    if(mat==11||mat==12||mat==21||mat==22) light*=.60;
    // Soft front fill for the exposed virtual section, independent of field maps.
    if(mat==21 || mat==22) light+=c*(.32+.11*fine);
    float fall=1.-.13*smoothstep(90.,250.,length(p.xz-float2(u.scene.x,0)));
    return float4(tonemap((light+emission)*fall*.91),alpha);
}

struct CloudPt{float4 pos [[position]];float2 st;float alpha;float seed;};
float hash(float a){return fract(sin(a*312.7)*994.3321);}
vertex CloudPt cloud(uint v [[vertex_id]],uint i [[instance_id]],constant Uniforms &u [[buffer(1)]],
                     device const SweepRow *rows [[buffer(3)]]){
    float2 corners[6]={float2(-1,-1),float2(1,-1),float2(-1,1),float2(-1,1),float2(1,-1),float2(1,1)};
    float2 st=corners[v];
    float seed=i+u.config.w;
    float t=fract(u.scene.z*(.47+.13*hash(seed))+hash(seed+5.6));
    float a=6.28*hash(seed-1.9);
    float r=1.;
    float pick=hash(seed+42.);
    if(u.config.x==10) {
        float lo=pick<u.rates.x?u.zones.z:(pick<u.rates.x+u.rates.y?.36:0.);
        float hi=pick<u.rates.x?1.:(pick<u.rates.x+u.rates.y?u.zones.z:.36);
        r=mix(lo,hi,hash(seed-15.));
    } else if(u.zones.x>0.) {
        r=pick<u.rates.x?u.zones.x*sqrt(hash(seed+1.)):mix(u.zones.x,1.,hash(seed+1.));
    }
    r*=u.stretch.x;
    float3 p=float3(u.scene.x+cos(a)*54*r,6,sin(a)*44*r);
    if(u.sweep.x>0 && i<42) {
        int base=int(u.sweep.x)+1,j=0;
        while(j<int(u.sweep.y)-1 && rows[base+j].state.w<pick) ++j;
        SweepRow pt=rows[base+j];
        float lane=u.config.x==11 ? (i%2==0 ? u.sources.z:-u.sources.z):0.;
        p=float3(u.scene.x+pt.geometry.x+cos(a)*4.,pt.geometry.y+pt.geometry.w,lane+sin(a)*pt.state.x*.39);
    }
    if(i>=42) {
        float2 centre=float2(-47,66)*(1.-smoothstep(0.,78.,u.butter.y));
        p.xz=pick>=u.sources.y?float2(cos(a),sin(a))*u.pool.x*.88:centre+float2(cos(a),sin(a))*u.butter.y*.88;
    }
    p+=float3(18*sin(a+t*3),96,15*cos(a+t*4))*t;
    p+=(u.right.xyz*st.x+u.up.xyz*st.y*1.45)*(11+28*t);
    float alpha=sin(t*3.14159)*(i>=42?u.film.y:u.effect.x)*.027;
    return {u.vp*float4(p,1),st,alpha,seed};
}
fragment float4 mist(CloudPt in [[stage_in]],constant Uniforms &u [[buffer(1)]], Noise tex [[texture(0)]]){
    float2 st=in.st*2+float2(in.seed,-u.scene.z*1.1);
    float mask=(1.-smoothstep(.01,1.,dot(in.st,in.st)))*smoothstep(.22,.77,fbm(tex,st));
    return float4(.78,.81,.91,in.alpha*mask);
}
