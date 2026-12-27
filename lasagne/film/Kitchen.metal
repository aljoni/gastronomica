#include <metal_stdlib>
using namespace metal;
struct Uniforms {
    float4x4 vp,sun;
    float4 eye,right,up;
    float4 view;        // scene, visible evaporation, film clock, field
    float4 layout;      // field mix, diagnostic cut, exploded gap, cell count
    float4 material;    // Celsius, water and fat fractions, mobile fat fraction
    float4 progress;    // gel, hydration, denatured, browning
    float4 mixture;     // kg, particle mm, viscosity proxy, dispersion
    float4 stove;       // display level mm, presentation phase, stir, vessel C
    float4 pasta;       // width, length, thickness in mm and network
    float4 guide;       // stage-dependent controls, vapour strength, softness, extra
    float4 added;       // meat, vegetables, tomato, milk incorporated
};
struct Cell {float4 span,field,change;};
struct Vertex {float4 pos,normal,uv;};
struct Varying {
    float4 pos [[position]];
    float3 p [[sample_perspective]],uv [[sample_perspective]],n [[sample_perspective]];
    float4 field [[flat]],change [[flat]],key [[flat]],edge [[flat]];
};
inline float2 rotate2(float2 p,float a){
    return float2(p.x*cos(a)-p.y*sin(a),p.x*sin(a)+p.y*cos(a));
}
inline float flow(float2 xy,float spin,float stir){
    float r=length(xy);
    float2 q=rotate2(xy,spin*.51);
    float w=cos(.20*q.x+.027*q.y)*sin(.21*q.y);
    return (.20*w+.25*sin(.42*r-spin*1.4))*stir-.7*stir*exp(-r*r*.002);
}
inline float3 place(Vertex a,constant Uniforms&u,device const Cell *samples,thread float3 &n,thread float3 &uv){
    float3 p=a.pos.xyz;
    n=a.normal.xyz;uv=p;
    int mat=int(a.pos.w);
    float h=u.stove.x,s=u.stove.y,k=u.stove.z;
    if(mat==25 || mat==26){
        if(mat==26 && u.guide.x<.5){
            float factor=sqrt(saturate(u.material.w));
            p.xz=p.xz*factor+float2(-23.,11.)*(1.-factor);
            if(factor<.0005)return float3(0.,-125.,0.);
        }
        float r=length(p.xz);
        float rim=(mat==25?120.:90.)-r;
        float3 grad=float3(.16,0,.16);
        float2 q=p.xz;
        float slope=flow(q,s,k);
        p.y=max(.10,h)+min(h,.73)*slope+min(1.,h)*.63*exp(-rim*.71);
        grad.x=(flow(q+float2(.33,0),s,k)-slope)*2.1;
        grad.z=(flow(q+float2(0,.33),s,k)-slope)*2.1;
        n=normalize(float3(-grad.x,1.,-grad.z));
        uv.xz=rotate2(q,-s*(.56-.0018*r));
    }else if(mat==27){
        float f=powr(max(0.,1.-u.material.w),.33333);
        p*=f;p+=float3(-23.,f*12.55,11.);
        if(f<.001)p.y=-50.;
    }else if(mat>=28&&mat<=32){
        bool meat=mat==28,powder=mat==32;
        float enabled=meat?u.added.x:powder?u.guide.x:u.added.y;
        float2 q=a.uv.xz;
        float r=length(q);
        float spin=s*(.56-.0018*r)+.057*sin(s*.6+r*.043)*k;
        float size=meat?clamp(u.mixture.y*.38,2.4,8.):powder?
            2.+3.*(1.-u.mixture.w):2.55;
        float2 centre=rotate2(q,spin);
        if(meat)centre*=.97;
        float relief=meat?1.-.74*u.added.z:powder?1.-u.mixture.w:.91-.62*u.added.x-.31*u.added.z;
        p.xz=rotate2(p.xz,spin);n.xz=rotate2(n.xz,spin);
        p*=size;
        float y=h+size*(a.uv.y*1.16+relief-1.64)+flow(centre,s,k);
        if(powder) y-=size*1.1*u.mixture.w;
        p+=float3(centre.x,y,centre.y);
        if(enabled<.001)p.y=-55.;
    }else if(mat==33||mat==34){
        p.xy=rotate2(p.xy,-.32);
        n.xy=rotate2(n.xy,-.32);
        float a=s+.8;
        p.xz=rotate2(p.xz+float2(mat==33?45.:72.,0),a);
        n.xz=rotate2(n.xz,a);
        if(k<.01 || u.guide.w<.5)p.y-=400.;
    }else if(mat==21){
        float hydration=u.progress.y;
        float cohesion=u.pasta.w;
        float3 scale=float3(67.+18.*(1.-cohesion),29.-7.*cohesion,56.);
        float wave=sin(9.*p.x+2.*p.z)*sin(11.*p.z-p.y)+.41*cos(22.*p.x+15.*p.z);
        float coarse=.098*(1.-hydration)+.022*(1.-cohesion);
        p.y*=1.+wave*coarse;
        p*=scale;
        p.y+=scale.y-5.;
        n=normalize(n/scale);
    }else if(mat==41){
        p.y-=1.7+6.*u.progress.y;
    }else if(mat==22){
        float len=u.pasta.y,width=u.pasta.x,thick=u.pasta.z;
        float index=a.uv.w;
        float w=u.guide.x>.5 ? clamp(len-index*300.,0.,300.):len;
        float centre=u.guide.x>.5 ? (index*300.+w*.5-len*.5+index*6.):0.;
        if((u.guide.x<=.5 && index>0.) || w<.001)return float3(-900.,-555.,-555.);
        p*=float3(w,thick,width);
        p.x+=centre;
        uv=p;
        float edge=powr(abs(p.z)/(width*.5),6.);
        p.z+=edge*.48*sin(p.x*.143)*cos(p.x*.052);
        p.y+=.11*edge*sin(p.x*.073)-2.98;
        n=normalize(n/float3(w,thick,width));
    }else if(mat==23){
        p.y+=u.pasta.z-3.;
        p.x+=u.guide.z;
        if(u.guide.w<.5)p.y-=100.;
    }else if(mat>=35 && mat<=38){
        uint i=uint(a.uv.w);
        Cell cell=samples[i];
        p.y=mix(cell.span.x,cell.span.y,p.y)+u.layout.z*cell.span.z;
        p.z=(p.z+100.)*(1.-u.layout.y*.50)-100.;
        uv=p;
        uv.y-=u.layout.z*cell.span.z;
        // The cut surface has a shallow illustrative relief in the viewing
        // direction. Never displace recorded interfaces in their depth axis.
        if(mat==36){
            float g=smoothstep(0.,.7,min(p.y,h-p.y))*smoothstep(0.,3.,150.-abs(p.x));
            float a=.92*p.x+1.3*p.y,b=2.23*p.y-.47*p.x;
            float strength=.114*g*(1.-smoothstep(0.,.3,u.layout.z))*(1.-u.layout.x)*u.layout.y;
            p.z+=strength*sin(a)*cos(b);
            n=normalize(float3(-strength*(.92*cos(a)*cos(b)+.47*sin(a)*sin(b)),
                -strength*(1.3*cos(a)*cos(b)-2.23*sin(a)*sin(b)),1.));
        }
        if(mat==35 && i+1==uint(u.layout.w)){
            float2 q=p.xz;
            float a0=.22*q.x+.091*q.y,b=.32*q.y-.14*q.x;
            float g=(1.-u.layout.x)*min(.13,.68*(cell.span.y-cell.span.x));
            float rim=smoothstep(0.,6.,min(150.-abs(q.x),min(100.+q.y,100.-u.layout.y*100.-q.y)));
            float sig=.56*sin(a0)*cos(b)+.44*(sin(q.x*1.65+.31*q.y)*sin(2.29*q.y+.56*q.x));
            p.y+=g*rim*sig;
            n=normalize(float3(-g*.22*cos(a0)*cos(b),1.,g*.32*sin(a0)*sin(b)));
        }
    }else if(mat==9){
        if(u.layout.y>0.){
            // Clip with a smooth deformation of the vessel walls so their
            // ends remain closed up to the section. Front rail recedes below.
            if(a.uv.w>.5)p.y=mix(p.y,-1.,u.layout.y);
            p.z=(p.z+101.)*(1.-u.layout.y*.4975)-101.;
        }
    }
    return p;
}
vertex Varying surface(uint id [[vertex_id]],device const Vertex *mesh [[buffer(0)]],
          constant Uniforms &u[[buffer(1)]],device const Cell *samples[[buffer(3)]]){
    Vertex a=mesh[id];float3 n,uv;
    float3 p=place(a,u,samples,n,uv);
    float4 f=u.material,c=u.progress,key=float4(a.pos.w,a.uv.w,0,0);
    float4 edge=float4(0.);
    if(a.pos.w>=35 && a.pos.w<=38){
        uint low=uint(a.uv.w),high=low;
        Cell rec=samples[low];
        if(a.pos.w==36 || a.pos.w==37) {
            while(low>0 && samples[low-1].span.z==rec.span.z)low--;
            while(high+1<uint(u.layout.w) && samples[high+1].span.z==rec.span.z)high++;
            edge=float4(samples[low].span.x,samples[high].span.y,
                    low>0 ? samples[low-1].span.w:-1.,
                    high+1<uint(u.layout.w) ? samples[high+1].span.w:-1.);
        }
        f=rec.field;c=rec.change;key.zw=rec.span.zw;
    }
    return {u.vp*float4(p,1),p,uv,n,f,c,key,edge};
}
vertex float4 shadow(uint id [[vertex_id]],device const Vertex *mesh [[buffer(0)]],
          constant Uniforms &u[[buffer(1)]],device const Cell *samples[[buffer(3)]]){
    Vertex a=mesh[id];float3 n,uv;
    float3 p=place(a,u,samples,n,uv);
    return u.sun*float4(p,1);
}
// %lighting%
// Low contrast texture is evaluated in material space. Every octave uses an
// antialiased footprint and time-invariant seeds. No per-frame jitter.
inline float3 fibre(Noise t,float2 q,float denat,float brown,float wet){
    float f=fbm(t,float2(q.x*.41,q.y*1.22)+.86*noise(t,q*.34));
    float lean=fbm(t,q*.55+f*.71);
    float fat=smoothstep(.65,.89,lean+.11*f);
    float3 raw=mix(float3(.153,.006,.009),float3(.539,.068,.040),f);
    float3 cooked=mix(float3(.11,.028,.015),float3(.29,.11,.055),f);
    float3 z=mix(raw,cooked,denat);
    z=mix(z,float3(.74,.42,.28),fat*(.76-.41*denat));
    z=mix(z,float3(.055,.009,.002),saturate(brown));
    return z*(.33+.64*lean+.28*f+.25*wet);
}
// A resolved fleck on the exposed cut face. Spatial seeds are immutable.
// The same millimetre field follows a layer through the entire shot.
inline float4 flecks(Noise map,float2 pos,float angle){
    float2 q=rotate2(pos,angle);
    float4 seed=map.sample(repeatS,(floor(q)+.5)/256.,level(0.));
    float2 offset=(fract(q)-.5-(seed.xy-.5)*.31);
    float2 v=offset/float2(.20+.138*seed.z,.105+.15*seed.y);
    float w=footprintWidth(q);
    float aa=clamp(2.75*w,.18,.72);
    float cover=(1.-smoothstep(.36-aa,.49+aa,length(v)-.43))*(1.-smoothstep(.09,.48,w));
    return float4(rotate2(v,-angle),seed.w,cover);
}
inline float3 redSauce(Noise tex,float2 q,float water,float denat,float brown){
    float w=fbm(tex,q*.136),r=fbm(tex,q*.57+2.*w);
    float t=fbm(tex,q*.415-2.*r);
    float lumps=smoothstep(.46,.67,w+.28*r-.08);
    float3 base=mix(float3(.153,.011,.002),float3(.54,.061,.004),w);
    float3 clumps=fibre(tex,q,denat,brown,water)*float3(1.22,.78,.50);
    float3 sauce=mix(base,clumps,lumps*.93);
    sauce=mix(sauce,float3(.752,.134,.014),smoothstep(.74,.86,t)*.7);
    sauce=mix(sauce,float3(.813,.497,.173),smoothstep(.815,.881,r)*.74);
    return sauce*(.29+.47*water+.69*r+.23*t);
}
fragment float4 cook(Varying in [[stage_in]],constant Uniforms &u [[buffer(1)]],Noise tex [[texture(0)]],depth2d<float> sm[[texture(1)]]){
    float3 p=in.p,n=normalize(in.n),v=normalize(u.eye.xyz-p);
    if(dot(n,v)<0)n=-n;
    int mat=int(in.key.x);
    float3 c=float3(.1),lightAdd=0;
    float rough=.54,metal=0.,ao=1.,spec=.031,scatter=0.;
    float vis=visibility(sm,u,p,n);
    float2 q=in.uv.xz+in.uv.y*float2(.17,.51);
    float w=in.field.y,denat=in.change.z,brown=in.change.w;
    float grit=fbm(tex,q*.256);
    float4 fine=rnd(tex,q*4.17);
    float3 bump=(fine.xyz-.5)*resolved(q*4.17);
    float4 dye=float4(0);
    bool film=false;
    if(mat==0){
        c=float3(.043,.038,.033)*(.37+.75*grit+.24*fine.z);
        ao=.46+.54*smoothstep(265.,405.,length(p.xz));
    }else if(mat==1||mat==7||mat==23||mat==34){
        bool big=mat==1;
        float2 cord=big ? q:mat==23 ? in.uv.xz:float2(p.x+p.z*.38,p.y);
        if(mat==34)cord=float2(p.x+p.z*.3,p.y);
        float2 st=cord*(big ? float2(.017,.18):float2(.27,.038));
        float wood=fbm(tex,st+1.14*fbm(tex,st*.19));
        float grain=noise(tex,st*7.9+wood*2.);
        float ring=.5+.5*cos(wood*13.+2.1*grain);
        c=mix(float3(.048,.012,.003),float3(.40,.152,.036),.51*wood+.28*grain+.21*ring);
        if(mat==23)c*=float3(2.61,3.17,4.);
        if(big){
            float seam=abs(fract((q.y+14.)/84.)-.5);
            c*=.62+.36*grit+.38*fine.z;
            c*=.59+.41*smoothstep(.001,.005,seam);
            c*=1.-.11*smoothstep(.0,.03,seam)*step(.5,fract((q.y+14.)/168.));
            float dust=fbm(tex,q*.035)+.21*grit+.10*fine.g;
            if(u.view.x>=3. && u.view.x<5. || u.view.x==8.){
                c=mix(c,float3(.56,.436,.29),smoothstep(.741,.97,dust)*.84);
            }
            if(u.view.x>=5. && u.view.x<8.){
                float aoDistance=max(abs(p.x)-153.,abs(p.z)-104.);
                ao*=.30+.70*smoothstep(-5.,13.,aoDistance);
            }
        }
        rough=big ? .51:.35;spec=.021;
        n=normalize(n+bump*.034);
    }else if(mat==2){
        float weave=sin(q.x*3.)*cos(q.y*3.)*resolved(q*.81);
        c=float3(.014,.074,.086)*(.65+.48*grit+.1*weave);
        float2 cloth=rotate2(q,.18);
        float stripe=abs(fract((cloth.y+8.)/21.)-.5);
        c+=float3(.46,.342,.229)*(1.-smoothstep(.044,.079,stripe));
        rough=.85;
    }else if(mat==3||mat==4||mat==5||mat==8||mat==33){
        float2 steel=mat==5 ? float2(length(p.xz)*.78,p.y*1.81):q;
        float line=noise(tex,steel*2.91);
        c=mix(float3(.194,.194,.194),float3(.460,.474,.490),.72*grit+.28*line);
        rough=.357+.084*line;metal=.84;
        n=normalize(n+.021*bump);
        if(mat==3||mat==8){
            c=mat==3 ? float3(.016,.017,.019):float3(.067,.040,.030);
            rough=.43;metal=.41;
            if(mat==8){
                float ring=length(float2(p.x,p.y-95.))*0.15;
                c*=.5+.24*cos(ring*6.28)+.29*grit;
                lightAdd=float3(.20,.048,.009)*powr(saturate((p.x+250.)/560.),5.);
            }
        }
        if(mat==5&&u.view.x<3.){
            float r=u.view.x==2 ? 90.:120.;
            ao=.36+.64*smoothstep(2.,76.,p.y);
            c+=float3(.064,.028,.007)*smoothstep(12.,95.,u.stove.w);
            if(u.view.w==1.)dye=float4(fieldColor(u.stove.w/180.),u.layout.x);
        }
    }else if(mat==6||mat==9){
        c=mat==6 ? float3(.50,.435,.362):float3(.027,.083,.077);
        float edge=mat==6 ? smoothstep(44.,47.,p.y):smoothstep(48.,51.,p.y);
        if(mat==9){
            float lathe=noise(tex,float2(in.uv.x*.11+in.uv.z*.12,in.uv.y*3.75));
            c=mix(float3(.18,.181,.166),float3(.42,.421,.399),.3+.51*lathe+.19*edge);
            metal=.82;rough=.454+.024*lathe;
        }
        else rough=.275+.052*grit;spec=.052;
        // Brushing modulates colour and roughness at close range. Resolve
        // the mirror direction with a broader spatial slope on the rails.
        n=normalize(n+(mat==9 ? .00081*bump+.0036*float3(grit-.5,0.,grit-.5):.018*bump));
    }else if(mat>=35 && mat<=38){
        // z / y is a planar diagnostic section. Within-cell flecks are not
        // additional predictions. No thermal interpolation across boundaries.
        bool face=mat==36||mat==37;
        int kind=int(in.key.w);
        float layer=in.key.z;
        float2 st=face?float2(mat==36?in.uv.x:in.uv.z,in.uv.y):in.uv.xz;
        float2 d=st+float2(layer*47.9,layer*76.4);
        float f=fbm(tex,d*.40),r=fbm(tex,d*1.44+.6*f);
        float m=fbm(tex,d*.16);
        if(kind==0){
            c=redSauce(tex,d,w,denat,brown);
            float4 pieces=flecks(tex,d*float2(.36,.48)+.088*r,.46);
            float4 bits=flecks(tex,d*float2(.62,.84)+.035*f,-.33);
            float3 veg=pieces.z<.18 ? float3(.68,.37,.115):pieces.z<.37 ?
                       float3(.66,.102,.004):float3(.073,.016,.004);
            c*=.51+.66*r+.58*(f-.27);
            c=mix(c,veg*(.44+1.2*f),pieces.w*.82);
            c=mix(c,float3(.69,.121,.023)*(.51+.63*m),bits.w*.51);
            float2 slope=.39*(pieces.xy*pieces.w+bits.xy*bits.w);
            n=normalize(n+.21*bump+float3(f-.5,m-.5,r-.5)*.39+
                (face?float3(slope,0.):float3(slope.x,0.,slope.y)));
            float4 pearls=beads(tex,d*1.31,w,.1);
            lightAdd+=float3(.34,.169,.06)*pearls.w*pearls.z;
            scatter=.054;rough=.27+.124*(1.-w);
        }else if(kind==1){
            c=mix(float3(.50,.318,.135),float3(.838,.702,.473),.25+.75*w);
            c*=.49+.52*f+.30*r;
            float4 pearls=beads(tex,d*.87,w,.2);
            float2 slope=pearls.xy*pearls.w*.22;
            n=normalize(n+float3(slope,0.)+.16*float3(m-.5,r-.5,f-.5));
            lightAdd+=float3(.31,.27,.21)*pearls.w*pearls.z;
            scatter=.20;rough=.298;
        }else if(kind==2){
            c=mix(float3(.71,.358,.048),float3(.65,.432,.157),in.change.x)*(.58+.56*f+.31*r);
            c*=.59+.53*w;scatter=.13;rough=.42;
        }else{
            float melt=in.field.w;
            float shred=noise(tex,d*float2(.36,1.71)+.49*f);
            float cavity=smoothstep(.62,.91,m+f*.19);
            // A grated surface becomes less particulate as the recorded fat
            // mobilises. Keep the material light if the browning index is zero.
            float jagged=fbm(tex,d*.88+m*.45);
            float shaved=noise(tex,float2(.23*d.x+1.14*d.y,.87*d.x-.45*d.y)+m*2.2);
            float fleck=smoothstep(.19,.84,.54*shaved+.46*jagged);
            c=mix(float3(.84,.67,.39),float3(.63,.333,.072),melt*.69);
            c*=.53+.31*r+.19*shred+.20*f+.18*fleck;
            c*=mix(.61+.76*fleck, .85+.23*jagged,melt);
            // Deliberately avoid borrowing a darker palette from the ragù.
            // Shreds recede with mobile lipid. No modelled crust colour.
            float4 curl=flecks(tex,rotate2(d,-.46)*float2(.154,.68)+.059*shaved,.06);
            float4 grate=flecks(tex,rotate2(d,.63)*float2(.216,.78)+.051*r,-.12);
            float2 relief=.43*(curl.xy*curl.w+grate.xy*grate.w)*(.94-.32*melt);
            n=normalize(n+(face?float3(relief,0.):float3(relief.x,0.,relief.y)));
            c*=.69+.33*shaved+.35*fleck-.24*cavity;
            c=mix(c,float3(.89,.663,.312)*(.56+.54*shred),
                  saturate(curl.w+grate.w)*(.77-.27*melt));
            float gleam=dot(relief,float2(.48,.75));
            c*=max(.38,1.-gleam);
            lightAdd+=float3(.23,.19,.089)*saturate(-gleam)*melt;
            float patches=saturate(brown*(.49+1.6*m));
            c=mix(c,float3(.164,.041,.009),patches);
            c*=.68+.45*w;
            n=normalize(n+bump*.079+float3(f-.5,m-.5,r-.5)*.237+float3(fleck-.5,0.,jagged-.5)*(.51-.25*melt));
            scatter=.16;rough=.46-.17*melt;
            film=!face;
        }
        float2 grain=(rnd(tex,d*2.24).xy-.5)*resolved(d*2.24);
        if(face){
            // Very shallow irregular optical seams, limited to 0.25 mm
            // either side. Quantitative false colour bypasses them entirely.
            float lo=st.y-in.edge.x,hi=in.edge.y-st.y;
            int near=int(lo<hi?in.edge.z:in.edge.w);
            float seam=1.-smoothstep(.015,.243,min(lo,hi));
            float smear=seam*smoothstep(.28,.704,f+.34*(r-.5));
            float3 pressed=near==0 ? float3(.214,.034,.005):near==1 ? float3(.781,.551,.342):
                           near==2 ? float3(.599,.289,.048):float3(.699,.507,.211);
            if(near>=0 && u.layout.z<.22)c=mix(c,pressed,smear*.81*(1.-smoothstep(0.,.22,u.layout.z)));
            c*=(.66+.41*r+.15*f)*(1.-.28*seam*(.91-r));
            n=normalize(n+float3(grain*.15,0.)+float3(f-.5,(lo<hi ? -.25:.25)*seam,0.)*.54);
            ao=.81+.26*grit;
        }
        if(u.view.w>0.){
            float val=u.view.w==5. ? (in.field.x-60.)/50.:u.view.w==2. ? in.field.x/120.:u.view.w==3. ? w:u.view.w==4. ? in.change.x:in.change.y;
            dye=float4(fieldColor(val),u.layout.x);
        }
    }else if(mat==21||mat==22||mat==41){
        float2 coords=float2(q.x*.31,q.y*.74);
        float f=fbm(tex,coords+grit*.71);
        float moisture=u.progress.y;
        float stretch=u.pasta.w;
        c=mix(float3(.88,.693,.411),float3(.794,.400,.064),saturate(.31+.62*moisture));
        c*=.51+.63*f+.34*fine.x;
        float pinhole=smoothstep(.72,.83,fbm(tex,q*2.03));
        c*=1.-.26*pinhole;
        c*=1.-.24*smoothstep(.65,.89,f);
        if(mat==21)c=mix(c,float3(.756,.63,.435),smoothstep(.46,.71,grit+.38*(1.-moisture))*.87);
        n=normalize(n+(.091-.052*stretch)*bump+float3(f-.5,0,grit-.5)*(.26-.17*moisture));
        scatter=.17;rough=.57-.18*moisture;
    }else if(mat==25||mat==26){
        float a=fbm(tex,q*.14),b=fbm(tex,q*.53+a*.3);
        float emi=u.view.y;
        float spin=u.stove.y;
        float2 flowq=q*(.12+.021*emi);
        float4 bubble=beads(tex,flowq,emi*.94,u.view.z*6.);
        float swirl=sin(.47*length(q)+.30*a+.04*q.x);
        if(mat==25){
            float3 oil=float3(.28,.117,.011)*(.72+.45*a);
            float3 broth=mix(oil,float3(.149,.056,.008),u.added.x*.72);
            c=mix(broth,redSauce(tex,q,w,denat,brown),u.added.z);
            rough=.285+.052*b;
            c+=float3(.121,.038,.004)*smoothstep(.64,.82,a);
            float2 relief=float2(a-.5,b-.5)*mix(.048,.27,u.added.z);
            n=normalize(n+float3(relief.x,0.,relief.y));
            ao=.72+.28*smoothstep(2.,29.,120.-length(p.xz));
        }else{
            float t=u.mixture.w;
            float thick=saturate(.32*log(1.+u.mixture.z));
            float3 fat=float3(.65,.371,.036);
            float3 roux=mix(fat,float3(.60,.378,.129),u.guide.x)*(.69+.46*a+.18*b);
            c=mix(roux,float3(.838,.700,.483),u.added.w);
            c+=.046*(a-.5)+.039*swirl*thick;
            n=normalize(n+float3(a-.5,0,b-.5)*(.044+.071*(1.-t)));
            scatter=.19;rough=.257+.096*thick;
            ao=.67+.33*smoothstep(1.,24.,90.-length(p.xz));
            c*=.86+.14*smoothstep(.13,.90,t);
        }
        c*=1.-.19*bubble.w;
        n=normalize(n+float3(bubble.x,0,bubble.y)*bubble.w*.24);
        lightAdd+=float3(.29,.22,.14)*bubble.w*bubble.z;
        film=true;
    }else if(mat==13||mat==28){
        bool raw=mat==13;
        float2 coord=float2(in.uv.x+.25*in.uv.y,.83*in.uv.z+.24*in.uv.y);
        if(!raw)coord=coord*5.+in.key.y*17.;
        float rip=fbm(tex,coord*.74);
        c=fibre(tex,coord,raw?0.:denat,raw?0.:brown,raw?.71:w);
        if(!raw)c=mix(c,redSauce(tex,coord,w,denat,brown),u.added.z*.79);
        n=normalize(n+.11*bump+.25*float3(rip-.5,0,grit-.5));
        rough=.39-.083*w;scatter=.105;
        ao=.36+.64*smoothstep(-1.8,1.6,p.y-u.stove.x);
    }else if((mat>=14&&mat<=16)||(mat>=29&&mat<=31)){
        int t=mat>28?mat-29:mat-14;
        float2 coord=mat>28 ? in.uv.xz*3.1+13.*in.key.y:q;
        float f=fbm(tex,coord*.61);
        float rings=.5+.5*sin(4.1*coord.x+grit*.57);
        c=t==0 ? float3(.85,.121,.006):t==1 ? float3(.704,.59,.363):float3(.28,.384,.055);
        c*=.58+.45*f+.26*rings+.15*fine.x;
        if(mat>28){
            c*=1.-.37*u.guide.z;
            c=mix(c,float3(.27,.028,.003),u.added.z*.77);
        }
        rough=.341;scatter=.16;
        n=normalize(n+.08*bump);
        ao=.40+.60*smoothstep(-1.8,1.6,p.y-u.stove.x);
    }else{
        switch(mat) {
            case 10:case 32:
                c=float3(.723,.623,.497)*(.39+.78*grit+.49*fine.x);
                rough=.83;scatter=.063;
                n=normalize(n+bump*.29);break;
            case 11:c=float3(.928,.267,.005)*(.88+.23*grit);rough=.231;scatter=.242;break;
            case 12:c=float3(.512,.374,.136)*(.76+.37*grit);rough=.267;break;
            case 17:c=redSauce(tex,q,.87,.0,.0);rough=.315;break;
            case 18:case 27:c=float3(.92,.688,.269)*(.71+.49*grit);rough=.379;scatter=.171;break;
            case 19:c=float3(.847,.76,.628);rough=.298;scatter=.202;break;
            default:c=float3(.42,.15,.013);break;
        }
    }
    if(film){
        float4 dew=beads(tex,q*.36,clamp(.25*w+.96*in.field.z,.06,.61),.19*u.view.z);
        n=normalize(n+float3(dew.x,0,dew.y)*dew.w*.16);
        lightAdd+=float3(.157,.143,.106)*dew.w*dew.z;
    }
    if((mat==25||mat==26||mat==27||mat>=28&&mat<=32)&&u.view.w==1.)
        dye=float4(fieldColor(in.field.x/180.),u.layout.x);
    float3 dx=dfdx(n),dy=dfdy(n);
    float spread=clamp(.19*(dot(dx,dx)+dot(dy,dy)),0.,.033);
    rough=powr(max(.006,sq(sq(rough))+spread),.25);
    float3 outColor=castLight(n,v,c,rough,metal,spec,vis,ao,scatter);
    if(u.view.x==6.)outColor*=float3(1.12,.839,.640);
    outColor=tonemap((outColor+lightAdd)*.81);
    return float4(mix(outColor,unmap(dye.rgb)*(.90+.10*vis),dye.w),1);
}
struct CloudPt{float4 pos [[position]];float2 st;float alpha;float seed;};
constant float2 corners[6]={float2(-1,-1),float2(1,-1),float2(-1,1),float2(-1,1),float2(1,-1),float2(1,1)};
float hash(float a){return fract(sin(a*312.7)*994.3321);}
vertex CloudPt cloud(uint v [[vertex_id]],uint i [[instance_id]],constant Uniforms &u[[buffer(1)]]){
    float2 st=corners[v];
    float seed=i+1.845;
    float t=fract(u.view.z*(.31+.13*hash(seed))+hash(seed+5.6));
    float a=6.28*hash(seed-1.9),r=sqrt(hash(seed+42.));
    float3 p=float3(74.*r*cos(a),u.stove.x+2.,74.*r*sin(a));
    p+=float3(18.*sin(a+t*3.),148.,15.*cos(a+t*4.))*t;
    p+=(u.right.xyz*st.x+u.up.xyz*st.y*1.45)*(9.+28.*t);
    float alpha=sin(t*3.14159)*u.view.y*.036*(1.-u.layout.x);
    return {u.vp*float4(p,1),st,alpha,seed};
}
// %mist%
