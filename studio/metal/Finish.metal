// Gastronomica Studio • live kitchen materials. Copyright 2026 Alex Nicholson.
// Apache License 2.0. Modified from Lab and The Art of Lasagne, see Finish.md.
// Fragment-only helper. Input and returned colour are encoded sRGB. All lighting
// and reflectance calculations below use linear RGB. Distances are millimetres.

inline float3 gkLinear(float3 c) {
    return select(c/12.92f, powr((c+.055f)/1.055f,float3(2.4f)), c>.04045f);
}
inline float3 gkDisplay(float3 c) {
    return select(c*12.92f,1.055f*powr(c,float3(1.f/2.4f))-.055f,c>.0031308f);
}
inline float3 gkTone(float3 x) {
    x=max(x,0.f);
    return saturate((x*(2.51f*x+.03f))/(x*(2.43f*x+.59f)+.14f));
}

// Fixed material-space random lattice. Filter each octave towards its mean
// before it becomes subpixel. No time, camera angle, or frame counter in the seed.
inline float gkHash(float2 p) {
    float3 a=fract(p.xyx*float3(.1031f,.1030f,.0973f));
    a+=dot(a,a.yzx+33.33f);
    return fract((a.x+a.y)*a.z);
}
inline float gkNoise(float2 q,float footprint) {
    if (footprint>=1.32f) return .5f;
    float2 p=floor(q), f=fract(q);
    f=f*f*(3.f-2.f*f);
    float x=mix(gkHash(p),gkHash(p+float2(1,0)),f.x);
    float y=mix(gkHash(p+float2(0,1)),gkHash(p+1.f),f.x);
    return mix(mix(x,y,f.y),.5f,smoothstep(.32f,1.32f,footprint));
}
inline float gkFbm(float2 q,float footprint) {
    float v=.530f*gkNoise(q,footprint);
    q=float2(q.x+q.y,q.y-q.x)*1.48f;
    v+=.267f*gkNoise(q,footprint*2.09f);
    q=float2(q.x-q.y,q.y+q.x)*1.49f;
    return v+.135f*gkNoise(q,footprint*4.41f)+.068f*gkNoise(q*2.06f,footprint*9.09f);
}
inline float3 gkFresnel(float3 f0,float cosine) {
    float x=saturate(1.f-cosine), x2=x*x;
    return f0+(1.f-f0)*(x2*x2*x);
}

// Lab's GGX light, with a safe half vector for grazing, opposing directions.
inline float3 gkBrdf(float3 n,float3 v,float3 l,float3 albedo,float rough,float3 f0) {
    float3 h=(v+l)*rsqrt(max(dot(v+l,v+l),1.e-7f));
    float nl=saturate(dot(n,l)), nv=max(.01f,dot(n,v)), nh=saturate(dot(n,h));
    float a=rough*rough, a2=a*a, k=(rough+1.f)*(rough+1.f)*.125f;
    float divisor=nh*nh*(a2-1.f)+1.f;
    float D=a2/(M_PI_F*divisor*divisor);
    float G=.25f/((nv*(1.f-k)+k)*(nl*(1.f-k)+k));
    float3 f=gkFresnel(f0,dot(h,v));
    return ((1.f-f)*albedo*(1.f/M_PI_F)+D*G*f)*nl;
}

inline float gkPanel(float2 uv,float2 extent,float blur) {
    float2 d=abs(uv)-extent;
    return 1.f-smoothstep(-blur,blur,max(d.x,d.y));
}

// Analytic reflection cards in the galley frame. At grazing angles progressively
// broaden the reflection by roughness and by the pixel's projected footprint.
inline float3 gkRoom(float3 p,float3 r,float rough) {
    float a=max(.28f,rough);
    float sideDist=max(0.f,p.x+1900.f)/max(.045f,-r.x);
    float2 side=p.zy+sideDist*r.zy-float2(1225.f,870.f);
    float w=24.f+(.06f+.85f*a*a)*sideDist+min(650.f,.47f*length(fwidth(side)));
    float daylight=gkPanel(side,float2(1975,780),w)*smoothstep(.04f,.39f,-r.x);
    float divider=abs(fract(side.x/980.f+.5f)-.5f)*980.f;
    daylight*=1.f-(1.f-smoothstep(12.f,16.f+w,divider))*(26.f/(26.f+w));

    float backDist=max(0.f,p.z+1040.f)/max(.045f,-r.z);
    float2 rear=p.xy+backDist*r.xy-float2(1050,710);
    float b=16.f+(.042f+.68f*a*a)*backDist+min(480.f,.47f*length(fwidth(rear)));
    float frost=gkPanel(rear,float2(675,550),b)*smoothstep(.04f,.32f,-r.z);
    frost*=1.f-(1.f-smoothstep(5.f,12.f+b,abs(rear.y-287.f)))*(36.f/(36.f+b));

    // A soft warm reflector opposite the key keeps brass, porcelain and
    // brushed metal readable even when both real windows are out of view.
    float strip=(1.f-smoothstep(.035f,.13f+a*a,abs(r.x-.72f)))
              *smoothstep(.05f,.42f,r.y)*smoothstep(0.f,.42f,-r.z);
    float cap=max(0.f,r.y);
    cap*=cap; cap=cap*cap*cap;
    float3 bounce=mix(float3(.14f,.081f,.044f),float3(.30f,.32f,.36f),smoothstep(-.22f,.25f,r.y));
    bounce+=float3(.47f,.443f,.392f)*cap;
    return bounce+((float3(3.2f,3.4f,3.7f)*daylight+float3(2.40f,2.58f,2.65f)*frost+
                    float3(2.f,1.42f,.98f)*strip)/(1.f+4.f*a*a));
}

inline float3 finish(float3 p,float3 n,float3 view,float3 rgb,int style,float ao,float shadow,float3 toLight,bool detail,bool reflection,bool lighting) {
    if(style==6) return rgb;
    if(style==11) return saturate(rgb*1.045f);
    n=normalize(n);
    if(dot(n,view)<0.f) n=-n;
    if(!lighting) return saturate(rgb*(.55f+.45f*saturate(dot(n,toLight)))*ao*(.58f+.42f*shadow));
    float3 c=gkLinear(saturate(rgb));
    float rough=.62f, metal=0.f, spec=.024f, scatter=0.f;
    float mm=detail ? max(length(dfdx(p)),length(dfdy(p))) : 1000.f;
    float2 q=p.xz+p.y*float2(.17f,.51f);
    float2 face=abs(n.y)>.62f ? p.xz : (abs(n.z)>abs(n.x) ? p.xy : p.zy);
    float2 bump=0.f;
    float grain=gkNoise(q*.58f,mm*.58f)-.5f;
    float fine=gkNoise(q*3.72f,mm*3.72f)-.5f;

    if(style==1) {
        // Broad workshop polish over a much finer brushing. Preserve the
        // base hue, including coloured metal, in the reflected component.
        float2 axis=abs(n.y)>.65f ? p.xz : float2(p.x+.38f*p.z,p.y);
        float line=gkNoise(axis*float2(.062f,3.7f),mm*3.7f)-.5f;
        float cloud=gkFbm(q*.047f,mm*.047f)-.5f;
        c*=1.f+.095f*grain+.14f*line+.09f*cloud;
        rough=.304f+.085f*line+.058f*cloud;
        metal=.885f;
        bump=float2(.012f*fine,.023f*line);
    } else if(style==2) {
        // Painted joinery or dark, finely textured iron.
        float patch=gkFbm(q*.054f,mm*.054f)-.5f;
        float grit=gkNoise(q*1.7f,mm*1.7f)-.5f;
        c*=1.f+.075f*patch+.085f*grit+.035f*fine;
        rough=.59f+.11f*grit-.1f*patch;
        bump=.041f*float2(grit,fine);
    } else if(style==3) {
        // Long fibres, irregular growth bands and pores, anchored in mm.
        float2 st=face*float2(.017f,.18f);
        float warp=gkFbm(st*.19f,mm*.0342f);
        float wood=gkFbm(st+1.14f*warp,mm*.18f);
        float fibre=gkNoise(st*7.9f+wood*2.f,mm*1.42f);
        float ring=cos(wood*13.f+2.1f*fibre)*(1.f-smoothstep(.2f,1.6f,mm*.50f));
        float broad=gkFbm(face*float2(.0027f,.019f),mm*.019f)-.5f;
        float stain=.51f*(wood-.5f)+.28f*(fibre-.5f)+.105f*ring+.36f*broad;
        c*=max(float3(.28f),1.f+stain*float3(.95f,1.27f,1.44f));
        rough=.50f-.075f*wood+.08f*grain;
        spec=.024f;
        bump=float2(.018f*grain,.036f*(fibre-.5f)+.016f*ring);
    } else if(style==4 || style==9) {
        // Glaze orange peel and slight tile waviness. No painted grout lines.
        float2 uv=style==9 ? face : q;
        float wax=gkFbm(uv*.036f,mm*.036f)-.5f;
        float dimple=gkNoise(uv*.091f+15.4f,mm*.091f)-.5f;
        float amount=style==9 ? .065f : .033f;
        bump=float2(wax,dimple)*amount+.008f*float2(grain,fine);
        c*=1.f+wax*.056f;
        spec=.044f;rough=(style==9 ? .32f : .285f)+.045f*grain;
    } else if(style>=12 && style<=43) {
        // Illustrative wet sheen from local water and setting, adapted from
        // stir/film/Coating.metal. No implied bubble, wrinkle or relief.
        float wet=float((style-12)%16)/15.f;
        // Band-limited optical modulation only. No height, cracks or pores.
        // Broad kitchen reflections survive at all supported sampling scales.
        c*=1.f + (.015f*grain+.008f*fine)*(1.f-.4f*wet);
        rough=mix(.52f,.17f,wet)+.027f*grain;
        spec=.014f+.019f*wet;
        scatter=.14f+.12f*(1.f-wet);
        if(style>=28) {
            // Broad and fine optical colour variation, adapted from Coating.metal.
            // These samples alter the optical coating only. No droplets or geometry.
            float haze=gkNoise(q*.085f,mm*.085f)-.5f;
            float tone=gkNoise(q*.235f,mm*.235f)-.5f;
            c*=1.f+float3(.10f,.24f,.18f)*haze+.10f*tone;
            bump=(.032f+.068f*(1.f-wet))*float2(grain+.4f*tone,
                gkNoise(q*.46f+24.f,mm*.46f)-.5f+.5f*haze);
            rough=clamp(rough+.08f*tone,.17f,.6f);
        }
    } else if(style==44 || style==45) {
        // Static level surface. Diffuse backing already includes depth tint.
        // Low optical roughness with analytic highlight filtering. No simulated waves.
        spec=style==44?.036f:.021f;
        rough=.16f;
        scatter=.035f;
    } else if(style==5) {
        // The caller supplies one colour per observed state. No procedural
        // food pigment, particle texture, crust, droplets or implicit gradient.
        rough=.38f;spec=.029f;scatter=.115f;
    } else if(style==7) {
        // Sparse veins in a chalky mineral matrix.
        float drift=gkFbm(face*.005f,mm*.005f);
        float islands=gkFbm(face*.012f+2.3f*drift,mm*.012f);
        float matrix=gkFbm(face*.14f,mm*.14f);
        float width=.024f+min(.09f,mm*.004f);
        float vein=(1.f-smoothstep(.003f,width,abs(islands-.36f+.049f*(matrix-.5f))))*(.024f/width);
        c*=1.f+.125f*(islands-.5f)+.108f*(matrix-.5f)+.13f*grain;
        c*=1.f-float3(.17f,.165f,.143f)*vein;
        rough=.45f+.075f*grain;spec=.036f;
        bump=.024f*float2(matrix-.5f,fine);
    } else if(style==8) {
        // Opaque coated glass, including the dark hob.
        rough=.207f;spec=.048f;
        bump=.004f*float2(grain,fine);
    } else if(style==10) {
        float weave=sin(3.f*face.x)*cos(3.f*face.y)*(1.f-smoothstep(.21f,1.1f,mm));
        c*=1.f+.17f*weave+.25f*grain+.13f*(gkFbm(q*.06f,mm*.06f)-.5f);
        rough=.88f;spec=.014f;
        bump=.075f*float2(weave,grain);
    }
    float3 t=normalize(cross(abs(n.y)>.88f ? float3(0,0,1) : float3(0,1,0),n));
    n=normalize(n+t*bump.x+cross(n,t)*bump.y);
    float3 dx=dfdx(n),dy=dfdy(n);
    float spread=clamp(.19f*(dot(dx,dx)+dot(dy,dy)),0.f,.033f);
    rough=sqrt(sqrt(max(.006f,rough*rough*rough*rough+spread)));

    float3 f=mix(float3(spec),c,metal);
    float3 albedo=c*(1.f-metal);
    float nv=saturate(dot(n,view));
    float3 warm=normalize(float3(.83f,.43f,.27f));
    float3 shade=mix(float3(.193f,.138f,.103f),float3(.39f,.422f,.45f),saturate(.5f+.5f*n.y));
    float3 light=albedo*shade*ao;
    light+=gkBrdf(n,view,toLight,albedo,max(.265f,rough),f)*float3(3.28f,3.05f,2.70f)*shadow;
    light+=gkBrdf(n,view,warm,albedo,max(.37f,rough),f)*float3(.96f,.72f,.52f)*ao;
    if(reflection) light+=gkRoom(p,reflect(-view,n),rough)*gkFresnel(f,nv)*mix(.44f,1.f,shadow)*ao;
    else light+=f*.35f*ao;
    light+=albedo*scatter*(.2f+.4f*(1.f-nv)+.45f*saturate(dot(n,-toLight)))*float3(1.12f,.81f,.60f)*ao;
    if(style>=28 && style<=45){
        // Diffuse bounce from the work light and a broad, filtered strip reflection.
        // World directions are fixed. No input from the clock or capture index.
        float3 r=reflect(-view,n);
        float3 l=normalize(float3(-.17f,.91f,-.37f));
        float halo=exp(-max(0.f,1.f-dot(r,l))/(.009f+.26f*rough*rough));
        float w=.070f+rough*.17f+min(.08f,fwidth(r.x));
        float strip=(1.f-smoothstep(.032f,.032f+w,abs(r.x+.16f)))*
                    (1.f-smoothstep(.16f,.23f+rough*.2f,abs(r.z+.37f)))*saturate(r.y);
        light+=albedo*float3(.43f,.375f,.33f)*saturate(.24f+.76f*n.y);
        if(reflection)light+=float3(1.f,.995f,.923f)*gkFresnel(f,nv)*
                            (2.65f*halo+4.15f*strip)/(1.f+11.f*rough*rough);
    }
    return saturate(gkDisplay(gkTone(light*.81f)));
}

inline float3 finish(float3 p,float3 n,float3 view,float3 rgb,int style,float ao,float shadow,float3 toLight) {
    return finish(p,n,view,rgb,style,ao,shadow,toLight,true,true,true);
}
