// Included in cache/Ice.metal by adapt.py. Inputs are immutable observations.
struct Parcel {
    float4 world; // x,z,radius,depth
    float4 pose; // gap,heading,T,wet kg/kg
    float4 protein; // unfolded,coagulated,brown,degraded
    float4 emulsion; // total lipid fraction,melted share,Tmean,mean set
    float4 bond; // id,count,speed,path
    float4 contact; // down T,down brown,support,mass
};

inline float2 turn(float2 p,float a){
    float c=cos(a),s=sin(a);
    return float2(c*p.x-s*p.y,s*p.x+c*p.y);
}

// A compactly supported blend of height estimates, never integrated back into Core.
kernel void estimate(device float4 *h [[buffer(1)]],device const Parcel *samples [[buffer(2)]],
                     device const uint *tiles [[buffer(3)]],constant float4 &g [[buffer(4)]],
                     uint2 cell [[thread_position_in_grid]]) {
    float2 uv=float2(cell)/(g.x-1.),xy=(uv*2.-1.)*g.z;
    uint2 tc=min(uint2(uv*g.y),uint2(g.y-1));
    uint index=tc.x+tc.y*uint(g.y);
    float depth=0,amp=0,peak=0,nearest=0,density=0,network=0,wrinkles=0;
    for(uint j=tiles[index]; j<tiles[index+1]; j++){
        uint id=tiles[j]; Parcel m=samples[id];
        float2 p=(xy-m.world.xy)/m.world.z;
        float r2=dot(p,p);
        if(r2>=8.125)continue;
        // Liquid bridges join continuously. The gel fraction controls optical
        // relief and kernel narrowing. Neither the mesh nor noise determines set.
        float gel=m.emulsion.w;
        float seed=id*.9774f;
        float2 q=turn(p,-m.pose.y);
        float fold=sin(q.y*5.1f+seed+.94f*sin(q.x*3.3+seed));
        fold=.67*fold+.33*sin(q.y*10.1+q.x*1.81+seed*4.1);
        float fine=sin(5.*q.x+2.*seed)*sin(6.*q.y+q.x+2.2*seed);
        float contour=sin(5.3*q.y-1.8*seed+.9*sin(q.x*3.4))*.19
                     +cos(3.4*q.x-3.1*seed)*.21+.156*fine+.112*sin(9.3*q.y+seed*6.+q.x*3.);
        float r=dot(q*float2(.72,1.28),q);
        float warped=r*(1.+contour);
        float liquid=max(0.,1.-r2*.125);
        float radius=mix(r2,warped,gel*.83);
        float fall=max(0.,1.-radius*mix(.229,.471,gel));
        float w=fall*fall*fall;
        if(w>peak){peak=w;nearest=id;}
        float relief=gel*(.195*fold+.125*fine+.124*cos(13.26*seed));
        density+=mix(.625*liquid*liquid*liquid*liquid,max(0.,1.-radius*.635),gel);
        depth+=w*(m.world.w*(1.+relief)+m.pose.x);
        amp+=w;network+=w*gel;wrinkles+=w*fold;

    }
    depth/=max(amp,.0001);
    float gel=network/max(amp,.0001);
    float column=smoothstep(mix(.238,.046,gel),mix(.83,.82,gel),density);
    float level=depth*mix(column,powr(column,1.082),gel);
    float crease=gel*(1.-smoothstep(.145,.89,peak));
    level*=1.-.182*crease;
    h[cell.y*uint(g.x)+cell.x]=float4(level,nearest,wrinkles/max(.001,amp),crease);
}
kernel void buildSheet(device Vertex *surface [[buffer(0)]],device const float4 *h [[buffer(1)]],
                       constant float4 &g [[buffer(4)]],uint2 cell [[thread_position_in_grid]]) {
    uint stride=uint(g.x),i=cell.x+cell.y*stride;
    float4 at=h[i];
    float2 xy=(float2(cell)/(g.x-1.)*2.-1.)*g.z;
    float3 n=float3(0,1,0);
    if(all(cell>0) && all(cell<stride-1)){
        float dl=h[i-1].x-h[i+1].x,dr=h[i-stride].x-h[i+stride].x;
        n=normalize(float3(dl,g.z*4./(g.x-1.),dr));
    }
    surface[i]={float4(xy.x,at.x-.014,xy.y,32.),float4(n,0),float4(at.z,at.w,at.x,at.y)};
}

inline float3 utensil(float3 p,constant Uniforms &u) {
    float2 dir=u.zones.xy,side=float2(-dir.y,dir.x);
    float2 q=side*p.x-dir*p.z;
    return float3(q.x,p.y,q.y);
}

inline float3 fieldColor(float value){
    float x=saturate(value);
    float3 cold=float3(.18,.10,.43),mid=float3(.18,.78,.68),hot=float3(.996,.72,.24);
    return x<.5?mix(cold,mid,2.*x):mix(mid,hot,(x-.5)*2.);
}
inline float3 unmap(float3 x){return select(x/12.92,powr((x+.055)/1.055,float3(2.4)),x>.04045);}
