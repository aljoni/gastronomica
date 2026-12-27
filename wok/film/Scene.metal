#include <metal_stdlib>
using namespace metal;
struct Uniforms {
    float4x4 vp, sun;
    float4 eye,right,up;
    float4 pan;   // XY translation, cos(pitch), sin(pitch)
    float4 grid;  // radius, height, rings, sectors
    float4 tool;  // leading edge centre xz and unit stroke direction xz
    float4 blade; // lift, width, length, number of food parcels
    float4 view;  // mode, vapour intensity, presentation seconds, mean steel temperature
};
struct Parcel{
    float4 pos;       // x, z, height, angle
    float4 size;      // radius, half depth, material code, touches surface
    float4 state;     // upper, lower, mean C and whole moisture mass fraction
    float4 reaction;  // upper and lower browning, protein, mass
    float4 motion;    // speed, cumulative travel, gap, blade/flight category
};
struct Vertex {float4 pos,normal,uv;};
struct Varying {
    float4 pos [[position]];
    // Shade the covered sample locations rather than a shared pixel centre.
    float3 p [[sample_perspective]];
    float3 local [[sample_perspective]];
    float3 n [[sample_perspective]];
    float3 uv [[sample_perspective]];
    float4 field [[flat]],food [[flat]],motion [[flat]];
    float2 key [[flat]];
};
inline float3 world(float3 p,constant Uniforms &u,bool normal=false){
    p.xy=float2(p.x*u.pan.z-p.y*u.pan.w,p.x*u.pan.w+p.y*u.pan.z);
    if(!normal)p.xy+=u.pan.xy;
    return p;
}
float3 localSurface(Vertex a,constant Uniforms &u,device const Parcel *rows,thread float3 &n) {
    float3 p=a.pos.xyz;
    n=a.normal.xyz;
    int mat=int(a.pos.w);
    float h=u.grid.y/(u.grid.x*u.grid.x);
    if(mat==20){
        Parcel f=rows[uint(a.uv.w)];
        float2 g=2.*h*f.pos.xy;
        float3 normal=normalize(float3(-g.x,1,-g.y));
        float2 head=float2(cos(f.pos.w),sin(f.pos.w));
        float3 tangent=normalize(float3(head.x,dot(g,head),head.y));
        float3x3 frame=float3x3(tangent,normal,cross(tangent,normal));
        float3 stretch=f.size.xyx;
        n=normalize(frame*(n/stretch));
        p=frame*(p*stretch)+f.pos.xzy;
    } else if(mat>=21){
        float2 forward=u.tool.zw,across=float2(-forward.y,forward.x);
        float2 end=u.tool.xy-forward*u.blade.z;
        float2 q=u.tool.xy-forward*p.z+across*p.x;
        float2 gradient=2.*h*q;
        float2 normal=across*n.x-forward*n.z;
        if(mat==21) {
            p.y+=u.blade.x+dot(q,q)*h+.30*p.z;
            normal-=n.y*(gradient-.3*forward);
        } else p.y+=u.blade.x+dot(end,end)*h+.30*u.blade.z;
        p.xz=q;
        n=normalize(float3(normal.x,n.y,normal.y));
    }
    return p;
}
vertex Varying surface(uint id [[vertex_id]],device const Vertex*vertices[[buffer(0)]],
                       constant Uniforms&u[[buffer(1)]],device const Parcel*rows[[buffer(3)]]){
    Vertex a=vertices[id];
    float3 n;
    float3 local=localSurface(a,u,rows,n);
    float3 p=local;
    if(a.pos.w>=10.){p=world(local,u);n=world(n,u,true);}
    float4 field=0,food=0,motion=0;
    if(a.pos.w==20.) {
        Parcel f=rows[uint(a.uv.w)];
        field=f.state;
        food=float4(f.reaction.xyz,f.size.z);
        motion=float4(f.motion.zw,f.size.w,f.motion.y);
    }
    return {u.vp*float4(p,1.),p,local,n,a.uv.xyz,field,food,motion,float2(a.pos.w,a.uv.w)};
}
vertex float4 shadow(uint id [[vertex_id]],device const Vertex *vertices [[buffer(0)]],
                    constant Uniforms &u [[buffer(1)]],device const Parcel *rows [[buffer(3)]]) {
    Vertex a=vertices[id];
    float3 n;
    float3 p=localSurface(a,u,rows,n);
    if (a.pos.w>=10.) p=world(p,u);
    return u.sun*float4(p,1.);
}

// Additive short-range irradiance and contact darkening around recorded positions.
// This is purely local shading. No additional fluid or material motion is defined.
struct Stamp {float4 pos [[position]];float2 st;float4 tint;};
constant float2 corners[6]={float2(-1,-1),float2(1,-1),float2(-1,1),float2(-1,1),float2(1,-1),float2(1,1)};
vertex Stamp footprint(uint v[[vertex_id]],uint i[[instance_id]],constant Uniforms&u[[buffer(1)]],
                       device const Parcel*rows[[buffer(3)]]){
    Parcel f=rows[i];
    float2 st=corners[v];
    float2 p=f.pos.xy+st*f.size.x*2.6;
    float3 tint=f.size.z==0 ? float3(.49,.14,.05):f.size.z==1 ? float3(.94,.075,.005):
        f.size.z==2 ? float3(.95,.47,.022):float3(.65,.52,.38);
    return {float4(p/u.grid.x,0,1),st,float4(tint,1)*exp(-max(0.,f.motion.z)*.086)};
}
fragment float4 halo(Stamp in [[stage_in]]){
    float d=dot(in.st,in.st);
    return in.tint*float4(float3(exp(-d*4.6)),exp(-d*7.3))*(1.-smoothstep(.65,1.,d));
}
// <lab-lighting>
constexpr sampler clamped(coord::normalized,address::clamp_to_edge,filter::linear);
inline float2 steel(float2 q,constant Uniforms &u,device const float2 *values){
    int nr=int(u.grid.z),ns=int(u.grid.w);
    float r=length(q)/u.grid.x*u.grid.z-.5;
    float angle=atan2(q.y,q.x)*float(ns)/(2.*M_PI_F)-.5;
    int j=(int(floor(angle))+ns)%ns,k=(j+1)%ns;
    int i=clamp(int(floor(r)),0,nr-1)*ns,m=min(i+ns,(nr-1)*ns);
    float2 lo=mix(values[i+j],values[i+k],fract(angle));
    float2 hi=mix(values[m+j],values[m+k],fract(angle));
    return mix(lo,hi,fract(max(0.,r)));
}
float4 keyColor(float3 c,float vis,float3 n){
    return float4(unmap(c)*(.81+.19*vis*(.58+.42*saturate(n.y))),1.);
}

fragment float4 cook(Varying in [[stage_in]],constant Uniforms &u [[buffer(1)]],
                     device const float2*values[[buffer(2)]],Noise tex[[texture(0)]],
                     depth2d<float> sm [[texture(1)]],texture2d<float> occlusion[[texture(2)]]) {
    float3 p=in.p,n=normalize(in.n),v=normalize(u.eye.xyz-p);
    if(dot(n,v)<0)n=-n;
    int mat=int(in.key.x),mode=int(u.view.x);
    float3 c=float3(.1);
    float rough=.62,metal=0.,ao=1.,spec=.034,scatter=0.;
    float3 emission=0;
    float2 q=in.local.xz;
    float radius=length(q);
    float vis=visibility(sm,u,p,n);
    float phase=u.view.z;
    if(mat==10){
        float2 data=steel(q,u,values);
        if(mode==1 || mode==5) return keyColor(fieldColor(mode==1?data.x/300.:data.y),vis,n);
        float2 pos=q+in.local.y*float2(.17,.54);
        float4 grit=rnd(tex,pos*5.58);
        float stain=fbm(tex,pos*.055);
        float marks=fbm(tex,pos*.21);
        float depth=data.y;
        float r=radius/u.grid.x;
        float fringe=smoothstep(u.grid.y-1.,u.grid.y+.2,in.local.y);
        float2 radial=normalize(q+.00001);
        float spin=radius*.78+.033*stain;
        float fade=1.-smoothstep(.12,.51,fwidth(spin));
        float grooves=noise(tex,float2(spin*2.,.5));
        float circles=sin(6.283*spin+2.*grooves)*fade;
        float oxide=smoothstep(.78,1.81,.86*r+stain+.24*marks);
        float3 steelColor=mix(float3(.055,.048,.041),float3(.026,.039,.055),oxide);
        c=steelColor*(.40+.53*stain+.45*marks+.19*grit.y+.054*circles);
        c+=fringe*float3(.20,.20,.21);
        rough=.455-.14*stain+.155*marks+.052*grit.y-.19*fringe;
        metal=.58+fringe*.29;
        float2 bumps=(grit.xy-.5)*.062*resolved(pos*5.58)+radial*(circles*.013+.035*(grooves-.5)*fade);
        n=normalize(n+float3(bumps.x,0,bumps.y));
        float4 sphere=occlusion.sample(clamped,q/u.grid.x*float2(.5,-.5)+.5);
        float damp=exp(-1.55*sphere.a);
        ao=(.68+.32*r)*(.2+.8*damp);
        vis*=.38+.62*damp;
        float film=smoothstep(.001,.091,depth*(.36+stain+.28*marks));
        {
            float puddle=smoothstep(.04,.34,depth);
            float4 bead=beads(tex,pos*.157,film*(1.-puddle)*.38,phase*.33);
            float4 bubbles=beads(tex,pos*.69,film*u.view.y*saturate(sphere.a*1.7),phase*7.);
            float ridge=1.-smoothstep(.035,.12,depth);
            float2 tilt=radial*(noise(tex,pos*.3)-.5)*(.032*ridge+.012)*film;
            n=normalize(n+float3(tilt.x,0.,tilt.y)+float3(bead.x,0,bead.y)*bead.w*.35+
                           float3(bubbles.x,0,bubbles.y)*bubbles.w*.75);
            rough=mix(rough,mix(.229,.100,puddle)+.046*marks,film);
            spec=mix(spec,.057,film);
            metal=mix(metal,.27,film);
            c=mix(c,c*float3(.63,.51,.35),film)+sphere.rgb*.036*film;
            // The oil coats the steel. The accumulated film changes gloss and
            // transmission tint, never the collision plane or food trajectory.
            float3 oilColor=mix(float3(1.),float3(1.,.83,.53),puddle*.67);
            emission+=oilColor*.027*puddle*(.78+.22*marks)*vis;
            emission+=float3(.99,.86,.68)*(.30*bead.z*bead.w+.55*bubbles.z*bubbles.w);
        }
    } else if(mat==20){
        int kind=int(in.food.w);
        if(mode>=2 && mode!=5){
            float x=mode==2?in.field.z/180.:mode==4?in.field.w:in.food.x;
            float3 diagnostic=fieldColor(x);
            if(mode==3){
                diagnostic=in.motion.z>.5 ? float3(.996,.72,.24):in.motion.y>1.5 ?
                    float3(.353,.192,.749):in.motion.y>.5?float3(.184,.824,.675):float3(.522,.525,.561);
            }
            return keyColor(diagnostic,vis,n);
        }
        float3 uv=in.uv;
        float id=in.key.y;
        float wet=in.field.w;
        float heat=saturate((in.field.z-15.)/90.);
        float brown=mix(in.food.y,in.food.x,smoothstep(-.8,.8,uv.y));
        float denat=in.food.z;
        float2 coord=float2(uv.x+.22*uv.y,uv.z+.43*uv.y)*float2(14.,7.)+id*17.1;
        float4 grit=rnd(tex,coord*4.76);
        float hash=fract(id*.61803);
        float blotch=fbm(tex,coord*.19);
        float detail=fbm(tex,coord*.63);
        float fine=resolved(coord*4.76);
        float3 bump=(grit.xyz-.5)*(.13*fine);
        float side=1.-smoothstep(.70,1.,abs(uv.x));
        if(kind==0){
            float2 st=float2(coord.x*.41,coord.y*3.6+blotch*5.+.44*detail);
            float fibers=fbm(tex,st);
            float marbling=fbm(tex,coord*float2(.20,.54)+.86*fibers);
            float fat=smoothstep(.619,.802,marbling+.19*(blotch-.5))*.92;
            float3 raw=mix(float3(.112,.008,.010),float3(.432,.063,.064),blotch);
            float3 cooked=mix(float3(.094,.047,.031),float3(.36,.186,.115),blotch);
            c=mix(raw,cooked,saturate(denat));c=mix(c,mix(float3(.78,.566,.48),float3(.53,.305,.162),heat),fat);
            c*=.14+.88*fibers+.28*detail+.17*grit.b;
            float fissure=smoothstep(.6,.85,fibers+.14*grit.x);
            c*=1.-.59*fissure;
            rough=.26+.21*blotch+.043*grit.y-.114*wet;
            bump+=float3((grit.x-.5)*fine,blotch-.5,(fibers-.5)*resolved(st))*.42;
            spec=.026+.017*wet;
            scatter=.072;
        } else if(kind==1 || kind==2){
            float skin=smoothstep(-.34,.67,uv.y*(fract(id*.754877)<.46?-1.:1.))*(.12+.88*side)*(1.-smoothstep(.67,.95,abs(uv.z)));
            float pith=smoothstep(.44,.97,(abs(uv.z)+abs(uv.x))*.54+blotch*.53)*(1.-skin);
            float membrane=fbm(tex,coord*float2(.27,1.1)+.47*blotch);
            float ribs=smoothstep(.54,.77,membrane+.109*grit.y)*(1.-skin);
            float3 pulp=kind==1?float3(.79,.094,.007):float3(.91,.493,.027);
            float3 outer=kind==1?float3(.50,.013,.005):float3(.84,.38,.002);
            c=mix(pulp,outer,skin)*(.58+.57*blotch+.15*hash+.11*detail);
            c=mix(c,float3(.91,.525,.11),ribs*.30+pith*.22);
            c*=.51+.73*detail+.24*blotch+.18*grit.x;
            c*=1.-.36*smoothstep(.3,.65,pith);
            c*=1.-.19*heat;
            spec=.032+.016*skin;
            rough=.337-.148*skin+.047*grit.y-.12*(membrane-.51);
            scatter=.14-.07*skin;
            bump*=1.16-.78*skin;
            bump+=float3(detail-.5,0,membrane-.5)*.106;
        } else {
            float2 st=coord*float2(.18,1.2);
            float rings=cos((6.+6.*hash)*uv.z+.47*sin(3.*uv.x+hash*4.)+hash*7.);
            float edge=smoothstep(.68,1.,abs(uv.x));
            float line=smoothstep(.94,.999,rings);
            float striations=fbm(tex,st);
            c=mix(float3(.718,.737,.578),float3(.414,.338,.196),heat*.85);
            c*=.52+.44*striations+.23*blotch+.26*detail;
            c*=1.-.29*edge;
            c=mix(c,c*float3(.36,.51,.22),smoothstep(.69,.99,hash)*smoothstep(.28,.98,uv.z));
            c*=1.-.47*line;
            c+=float3(.14,.119,.072)*smoothstep(.45,.88,-rings);
            rough=.26-.079*heat+.064*grit.z;
            spec=.036;
            scatter=.211;
            bump*=.51;
            bump.z+=.089*rings+.17*line;
        }
        float toast=saturate(brown*(.43+1.07*blotch+.29*grit.z));
        c=mix(c,float3(.121,.035,.006)*(.48+.74*detail),toast);
        rough+=toast*.14;
        float4 dew=beads(tex,coord*.46,.51*wet,phase*.53);
        n=normalize(n+bump+float3(dew.x,0,dew.y)*dew.w*.34);
        rough=mix(rough,.15,dew.w);
        emission+=float3(.96,.91,.79)*dew.z*dew.w*.22;
        float4 localAO=occlusion.sample(clamped,q/u.grid.x*float2(.5,-.5)+.5);
        ao=.42+.58*smoothstep(-1.,.76,uv.y+.11*in.motion.x);
        ao*=1.-.31*saturate(localAO.w-.60)*exp(-.084*max(0.,in.motion.x));
        vis*=.68+.32*ao;
    } else if(mat==13||mat==23){
        float2 coord=mat==13?float2(in.uv.x+.17*in.uv.z,in.uv.y):float2(in.uv.x,in.uv.z);
        float rings=fbm(tex,coord*float2(.31,.029));
        float stria=noise(tex,coord*float2(3.75,.36)+rings*3.);
        c=mix(float3(.026,.008,.004),float3(.21,.067,.015),rings*.84+.16*stria);
        c*=.48+.89*stria;
        rough=.32+.13*rings;
        spec=.023;
        n=normalize(n+.055*(rnd(tex,coord*2.83).xyz-.5));
    } else if(mat==12||mat==21||mat==22){
        float2 coord=mat==12?float2(in.uv.x+in.uv.z*.48,in.uv.y):float2(in.uv.x,in.uv.z+.58*in.uv.y);
        float grain=noise(tex,coord*float2(5.5,.17));
        c=mix(float3(.58,.602,.637),float3(.31,.33,.35),grain);
        c*=mat==21?.795:1.;
        metal=.89;
        rough=.29+.08*grain;
        if(mat==21) {
            float edge=1.-smoothstep(.12,1.3,min(abs(in.uv.z),u.blade.y*.5-abs(in.uv.x)));
            c+=.16*edge;
            rough-=edge*.15;
        }
        n=normalize(n+.029*(rnd(tex,coord*float2(3.22,.41)).xyz-.5));
    } else if(mat==4){
        float2 weave=float2(dot(q,float2(.9856,.169)),dot(q,float2(-.169,.9856)));
        float2 f=weave*3.8;
        float b=sin(f.x)*cos(f.y);
        c=float3(.063,.11,.12)*(.8+.18*b+.26*noise(tex,q*.53));
        float edge=abs(abs(weave.x+325.)-54.);
        c+=.116*(1.-smoothstep(2.,3.,edge));
        c+=.079*(1.-smoothstep(.4,1.1,abs(edge-6.)));
        c*=.85+.29*fbm(tex,weave*.13);
        rough=.81;
    } else if(mat==0){
        c=float3(.041,.039,.035)*(.53+.72*fbm(tex,q*.1)+.23*noise(tex,q*4.1));rough=.84;
    } else{
        float f=fbm(tex,q*.15+p.y);
        c=mat==1 ? float3(.027,.028,.03):mat==2 ? float3(.012,.013,.015):float3(.041,.039,.036);
        c*=.7+.57*f;rough=mat==2?.331:.52;metal=mat==2?.55:.36;
        ao=mat==11 ? 1.:.31+.69*smoothstep(117.,213.,radius);
    }
    // Geometric specular AA. Filter the distribution of unresolved
    // slopes into GGX alpha squared instead of clipping outgoing radiance.
    float3 dx=dfdx(n),dy=dfdy(n);
    float variance=min(.019,.13*(dot(dx,dx)+dot(dy,dy)));
    rough=sqrt(sqrt(sq(sq(rough))+variance));
    float3 light=castLight(n,v,c,rough,metal,spec,vis,ao,scatter);
    if(mat==20)light*=.75;
    if(mode>0 && (mat!=20 || mode==1 || mode==5)) light*=.58;
    float fall=1.-.18*smoothstep(80.,283.,length(p.xz));
    return float4(tonemap((light+emission)*fall*.86),1.);
}
struct CloudPt{float4 pos [[position]];float2 st;float alpha;float seed;};
float hash(float a){return fract(sin(a*312.7)*994.3321);}
vertex CloudPt cloud(uint v [[vertex_id]],uint i [[instance_id]],constant Uniforms &u [[buffer(1)]],
                     device const Parcel *rows [[buffer(3)]]){
    float2 st=corners[v];
    float seed=i+1.845;
    float t=fract(u.view.z*(.47+.13*hash(seed))+hash(seed+5.6));
    float a=6.28*hash(seed-1.9);
    uint k=min(uint(hash(seed+42.)*u.blade.w),uint(u.blade.w)-1);
    Parcel food=rows[k];
    float3 p=world(food.pos.xzy,u);
    p+=float3(18*sin(a+t*3),132,15*cos(a+t*4))*t;
    p+=(u.right.xyz*st.x+u.up.xyz*st.y*1.45)*(9+23*t);
    float alpha=sin(t*3.14159)*u.view.y*.018;
    return {u.vp*float4(p,1),st,alpha,seed};
}
// <lab-mist>
