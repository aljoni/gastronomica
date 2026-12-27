#include <metal_stdlib>
using namespace metal;
struct Lens { float4 optics; float4 edit; float4 art; };
constexpr sampler S(coord::normalized, address::clamp_to_edge, filter::linear);
inline float3 srgb(float3 x){
    x=saturate(x);
    return select(x*12.92,1.055*powr(x,float3(1./2.4))-.055,x>.0031308);
}
// The camera's 3–3200 mm projection is defined by Lab's perspective transform.
// Post-focus uses the actual Metal z buffer, leaving all simulation data alone.
inline float3 frame(texture2d<float> src,depth2d_ms<float> depth,texture2d<float> other,
        texture2d<float> art,constant Lens &l,uint2 p){
    float2 size=float2(src.get_width(),src.get_height());
    float2 uv=(float2(p)+.5)/size;
    uint2 original=p;
    // Two independent full-resolution renderings, with matched centre crops.
    if(l.art.z>.5) {
        p.x=uint(size.x*.25)+p.x%uint(size.x*.5);
    }
    float3 c=(l.art.z>.5 && uv.x<.5) ? other.read(p).rgb:src.read(p).rgb;
    float z=depth.read(p,0);
    float zmm=9600./(3200.-3197.*z);
    float defocus=abs(1.-l.optics.x/zmm);
    float radius=min(19.,l.optics.y*10.*max(0.,defocus-.042))*size.y/2160.;
    // Near-circular kernel in linear light. No time-dependent sampling pattern.
    if(radius>.45 && l.art.z<.5){
        float3 acc=c;float2 axis=float2(1,0);
        for(int i=0;i<32;i++){
            axis=float2(-.737369*axis.x-.67549*axis.y,.67549*axis.x-.737369*axis.y);
            float2 point=uv+axis*sqrt((float(i)+.5)/32.)*radius/size;
            acc+=src.sample(S,point).rgb;
        }
        c=mix(c,acc*(1./33.),smoothstep(.45,1.6,radius));
    }
    if(l.optics.z>0){
        c=mix(c,other.read(p).rgb,l.optics.z);
    }
    float2 r=(uv-float2(.515,.464))*float2(1.28,1.);
    float vig=smoothstep(.11,.9,length(r));
    float3 look=c*float3(1.047,1.,.939);
    float y=dot(look,float3(.2126,.7152,.0722));
    look=mix(float3(y),look,1.053);
    look=powr(max(look,0.),float3(1.075,1.064,1.055));
    look=look*(1.12-.125*y);
    c=mix(look,c,l.optics.w);
    c*=1.-vig*.43;
    float3 out=srgb(c)*.985+float3(.015,.012,.014);
    float t=smoothstep(.60,.94,uv.y);
    float scrim=mix(t,1.,l.art.x);
    out*=1.-scrim*l.edit.y;
    out*=1.-(1.-smoothstep(.012,.23,uv.y))*l.edit.z;
    if(l.art.z>.5 && abs(uv.x-.5)<.00064) out=float3(.105,.092,.078);
    if(l.art.y>0){
        float4 fg=art.read(original);
        out=out*(1.-fg.a*l.art.y)+fg.rgb*l.art.y;
    }
    return saturate(out*l.edit.x);
}
inline float3 ycc(float3 rgb){
    float y=dot(rgb,float3(.2126,.7152,.0722));
    return float3(y,(rgb.b-y)/1.8556,(rgb.r-y)/1.5748);
}
// Packed as two little-endian 16-bit planes, 10 significant bits, studio swing Rec.709.
kernel void finish(texture2d<float> src[[texture(0)]], depth2d_ms<float> depth[[texture(1)]],
                   texture2d<float> other[[texture(2)]],texture2d<float> art[[texture(3)]],
                   device ushort2 *result[[buffer(0)]],constant Lens &l[[buffer(1)]],
                   uint2 gid[[thread_position_in_grid]]){
    uint width=src.get_width(),height=src.get_height();
    uint2 pos=gid*uint2(2,1);
    if(pos.x>=width||pos.y>=height)return;
    float3 x=ycc(frame(src,depth,other,art,l,pos));
    float3 y=ycc(frame(src,depth,other,art,l,pos+uint2(1,0)));
    uint i=gid.y*(width/2)+gid.x;
    result[i]=ushort2(round(float2(x.x,y.x)*876.+64.))<<6;
    result[i+width/2*height]=ushort2(round((x.yz+y.yz)*448.+512.))<<6;
}
