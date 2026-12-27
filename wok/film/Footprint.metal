// Projected footprint in texture cells. Filter out subpixel slope detail,
// leaving the mean macro normal and the integrated roughness.
float footprintWidth(float2 p) {
    return max(length(dfdx(p)),length(dfdy(p)));
}
float resolved(float2 p) {
    return 1.-smoothstep(.32,1.32,footprintWidth(p));
}
float4 beads(Noise map,float2 p,float chance,float phase) {
    // LOD 0 for the immutable identity of each candidate. Derivatives of
    // floor(p) must never select the seed, even on a moving silhouette.
    float4 pick=map.sample(repeatS,(floor(p)+.5)/256.,level(0.));
    float2 xy=fract(p)-.5-(pick.xy-.5)*.48;
    float rad=(.052+.19*pick.z)*(.9+.1*sin(phase+pick.x*7));
    float d=length(xy)/rad;
    float w=footprintWidth(p)/rad;
    float aa=clamp(.48*w,.12,.59);
    float choose=smoothstep(pick.w-.065,pick.w+.065,chance)*smoothstep(0.,.065,chance);
    float mask=(1.-smoothstep(1.-aa,1.+aa,d))*choose*(1.-smoothstep(.34,1.65,w));
    float glint=1.-smoothstep(max(0.,.24-aa),.26+aa,length(xy/rad+float2(.35,.38)));
    return float4(xy/rad,glint/(1.+3.*w*w),mask);
}
