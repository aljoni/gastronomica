// Studio • same world and projection as the Java labels. The Java loader supplies
// metal_stdlib, namespace metal and Finish.metal before this file.
struct GKVertex {
    packed_float3 p, n, rgb;
    float style, ao, id;
};
struct GKVarying {
    float4 clip [[position]];
    float3 p, n, rgb;
    float ao;
    uint style [[flat]];
    uint owner [[flat]];
};
struct GKPixel {
    float4 color [[color(0)]];
    uint owner [[color(1)]];
};

inline float3 gkSun() { return normalize(float3(-.93f,1.22f,.78f)); }
inline float4 gkLightClip(float3 p) {
    float3 l=gkSun();
    float3 right=normalize(cross(float3(0,1,0),l)), up=cross(l,right);
    float3 d=p-float3(0,330,430);
    return float4(dot(d,right)/3020.f,dot(d,up)/3020.f,.5f-dot(d,l)/8800.f,1.f);
}
vertex float4 gkShadow(uint i [[vertex_id]], device const GKVertex *mesh [[buffer(0)]]) {
    return gkLightClip(mesh[i].p);
}
vertex GKVarying gkVertex(uint i [[vertex_id]],device const GKVertex *mesh [[buffer(0)]],
                         constant float *q [[buffer(1)]]) {
    GKVertex a=mesh[i];
    float3 d=float3(a.p)-float3(q[0],q[1],q[2]);
    float x=dot(d,float3(q[3],q[4],q[5])), y=dot(d,float3(q[6],q[7],q[8]));
    float z=dot(d,float3(q[9],q[10],q[11]));
    float4 clip=float4((2.f/q[20])*(q[12]*x+q[13]*z)-z,
                       z-(2.f/q[21])*(q[14]*z-q[12]*y),
                       (z-5.f)*(16000.f/15995.f),z);
    return {clip,float3(a.p),float3(a.n),float3(a.rgb),a.ao,uint(a.style+.5f),uint(a.id+.5f)};
}
inline float gkVisibility(depth2d<float> map,float3 p,float3 n,float quality) {
    if(quality<.5f) return 1.f;
    constexpr sampler compare(coord::normalized,address::clamp_to_edge,filter::linear,compare_func::less_equal);
    float unit=1.f/float(map.get_width());
    float slope=1.f-saturate(dot(n,gkSun()));
    float3 pos=gkLightClip(p+n*((.20f+.55f*slope)*6040.f*unit)).xyz;
    if(any(abs(pos.xy)>.995f) || pos.z<=0.f || pos.z>=1.f) return 1.f;
    float2 uv=pos.xy*float2(.5f,-.5f)+.5f;
    float depth=pos.z-(.15f+.38f*slope)*unit;
    const float2 taps[8]={float2(.16f,.54f),float2(-.45f,.02f),float2(.63f,-.4f),float2(-.75f,.70f),
        float2(-.3f,-.55f),float2(.65f,.75f),float2(.1f,-.99f),float2(.9f,.1f)};
    float vis=0.f;
    int count=quality>1.5f ? 8 : 4;
    float radius=quality>1.5f ? 1.72f : 1.05f;
    for(int k=0;k<count;k++) vis+=map.sample_compare(compare,uv+taps[k]*(unit*radius),depth);
    return vis/float(count);
}
fragment GKPixel gkFragment(GKVarying f [[stage_in]],constant float *q [[buffer(1)]],
                            depth2d<float> map [[texture(0)]]) {
    float3 view=normalize(float3(q[0],q[1],q[2])-f.p);
    float3 n=dot(f.n,f.n)>1.e-10f ? normalize(f.n) : float3(0,1,0);
    if(dot(n,view)<0.f) n=-n;
    float shadow=gkVisibility(map,f.p,n,q[15]);
    float3 color=finish(f.p,n,view,f.rgb,int(f.style),saturate(f.ao),shadow,gkSun(),
                        q[16]>.5f,q[17]>.5f,q[18]>.5f);
    return {float4(color,1.f),f.owner};
}
