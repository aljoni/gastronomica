    } else if(mat==33 || mat==34) {
        alpha=1.-smoothstep(35.,85.,u.probe.y);
        float3 t=in.uv;
        float2 grainCoord=float2(t.x,t.z+.47*t.y);
        if(mat==34) {
            float streak=fbm(tex,grainCoord*float2(.47,.036));
            float grain=noise(tex,grainCoord*float2(4.51,.164)+streak*3.);
            c=mix(float3(.026,.008,.003),float3(.18,.066,.015),streak*.89+.1*grain);
            c*=.5+.85*grain;
            rough=.38+.10*streak;
            n=normalize(n+.061*(rnd(tex,grainCoord*3.1).xyz-.5));
            spec=.021;
        } else {
            float brushed=noise(tex,grainCoord*float2(7.,.11)+t.y*.05);
            float edge=1.-smoothstep(.14,1.4,t.z);
            float tint=smoothstep(22.,36.,t.z);
            c=mix(float3(.52,.55,.58),float3(.35,.36,.38),tint)*(.83+.3*brushed);
            c+=edge*.19;
            n=normalize(n+.037*(rnd(tex,grainCoord*float2(2.6,.34)).xyz-.5));
            metal=.88;rough=.275+.067*brushed-.14*edge;
            ao*=.47+.53*smoothstep(.3,4.,p.y);
        }
    } else if(mat==31 || mat==32) {
        if(mat==32 && p.y<=.00001) discard_fragment();
        float4 data=in.surface; // upward face of the parcel, interpolated only for the smooth egg sheet
        float T=data.x,water=data.y,denat=data.z,set=data.w;
        float4 comp=in.tissue;
        float fat=comp.x,melt=comp.y,brown=comp.z,burn=comp.w;
        float id=in.key.x;
        float path=in.key.y;
        float gel=in.key.z;
        if(mode>0){
            float f=mode==1?T/180.:mode==2?water:mode==3?denat:mode==4?path/300.:
                    mode==5?fat/.35:mode==6?set:in.key.w;
            float3 key=fieldColor(f);
            if(mode==7) {
                float seed=fract(id*.61803399);
                key=.58+.33*cos(6.283*(float3(.21,.55,.89)+seed));
            }
            float shape=.79+.21*vis*(.59+.41*saturate(n.y))-.12*(1.-smoothstep(.1,1.5,p.y));
            return float4(unmap(key)*shape,1.);
        }
        if(mat==31) {
            float s=in.piece*3.7171f;
            float2 base=float2(in.uv.x+.43*in.uv.y,in.uv.z+.82*in.uv.y)*5.25;
            float2 coord=base+float2(s,1.94*s);
            float2 detail=float2(in.uv.z-.56*in.uv.x,in.uv.y*1.7+.18*in.uv.z)*5.25+s;
            float4 grit=mix(rnd(tex,coord*4.3),rnd(tex,detail*3.86),.48);
            float coarse=fbm(tex,coord*.372);
            float wave=fbm(tex,coord*.185);
            float2 stria=float2(coord.x*.9,coord.y*4.6+coarse*4.6);
            float grain=mix(fbm(tex,stria),fbm(tex,detail*float2(.86,2.19)),.37);
            float fissure=smoothstep(.564,.795,grain+.24*(coarse-.5));
            float dry=1.-smoothstep(.15,.69,water);
            float adipose=saturate(fat*3.05);
            float fatCells=.72*fbm(tex,base*float2(.68,1.04)+s+grain*.42)+.28*fbm(tex,detail*.7);
            float vein=smoothstep(.668,.799,fatCells+.17*wave+.33*(adipose-.5)+.063*grit.r);
            float lard=saturate(vein+smoothstep(.29,.44,fat)*.61);
            float3 lean=mix(float3(.174,.011,.016),float3(.534,.086,.097),coarse);
            float3 opal=mix(float3(.146,.081,.061),float3(.345,.194,.124),coarse);
            float cooked=saturate(.66*denat+.34*set);
            lean=mix(lean,opal,cooked);
            float3 gristle=mix(float3(.71,.525,.446),float3(.449,.279,.148),melt);
            c=mix(lean,gristle,lard);
            float roast=saturate(brown*(.85+.9*wave))*(1.-.34*lard);
            float3 toast=mix(float3(.029,.005,.001),float3(.296,.091,.013),coarse);
            c=mix(c,toast,roast);
            c*=.36+.66*grain+.2*grit.b+.25*coarse;
            c*=1.-.46*fissure;
            c=mix(c,float3(.011,.006,.003),burn);
            float wet=saturate((1.-dry)*.57+.75*melt*adipose)*(1.-burn);
            float gloss=smoothstep(.36,.77,coarse+.14*grit.x);
            rough=clamp(.47+.17*dry-.31*wet*gloss+.22*roast+.104*(grit.g-.5),.174,.8);
            float4 beadsHere=beads(tex,coord*.71,wet*.43,u.scene.z*.66);
            n=normalize(n+float3(grit.x-.5,grit.y-.5,grain-.5)*(.34+.35*roast)+
                        float3(beadsHere.x,0,beadsHere.y)*beadsHere.w*.38);
            emission+=beadsHere.w*beadsHere.z*.28*wet;
            ao*=.31+.62*smoothstep(.05,.68,in.uv.y);
            spec=.018+.021*wet+.025*wet*gloss;
            scatter=.113*(1.-burn)*(1.-roast);
        } else {
            // The diagnostic fields above bypass the decorative optical mapping.
            float fold=in.uv.x, crease=in.uv.y;
            float2 pos=p.xz+float2(.24,.51)*p.y;
            float cloud=fbm(tex,pos*.066);
            float macro=fbm(tex,pos*.233);
            float4 grit=rnd(tex,pos*3.4);
            float sheen=fbm(tex,pos*.44);
            float dry=1.-smoothstep(.22,.77,water);
            float opaque=saturate(.26*denat+.58*set+.16*gel);
            float3 custard=mix(float3(.491,.122,.001),float3(.85,.359,.007),.79*cloud+.21*macro);
            float3 curd=mix(float3(.82,.427,.058),float3(.977,.794,.322),saturate(.44*cloud+.45*macro+.22*fold+.10*grit.x));
            c=mix(custard,curd,opaque);
            c*=.94+.135*macro+.11*fold*gel;
            float toast=saturate(brown*(.97+.63*sheen));
            c=mix(c,float3(.31,.071,.005)*(.69+.75*macro),toast);
            c=mix(c,float3(.014,.006,.002),burn);
            float wet=(1.-dry)*(.96-.49*opaque)*(1.-burn);
            float4 cells=beads(tex,pos*.317,.16*wet+u.effect.x*.26,u.scene.z*.55);
            float4 air=beads(tex,pos*1.05,.165*wet,u.scene.z*.31);
            float rim=smoothstep(.68,.95,length(cells.xy));
            c=mix(c,c*.53+float3(.55,.39,.123)*rim,cells.w);
            c=mix(c,float3(.944,.68,.25),air.w*.43);
            n=normalize(n+float3(cells.x,0,cells.y)*cells.w*.62+
                        float3(air.x,0,air.y)*air.w*.47+(.012+.21*gel)*(grit.xyz-.5));
            n=normalize(n+(.51*gel+.108)*(rnd(tex,pos*.78).xyz-.5)*.57);
            n=normalize(n+(rnd(tex,pos*.111).xyz-.5)*(.157-.075*gel));
            emission+=float3(1.,.82,.48)*(.54*cells.z*cells.w+.52*air.z*air.w);
            rough=clamp(.125+.35*opaque+.18*dry+.071*gel*grit.y-.16*sheen*wet,.095,.74);
            spec=.014+.019*wet;
            scatter=(.14+.18*opaque)*(1.-burn)*(1.-toast);
            ao*=.65+.35*smoothstep(.0,1.7,p.y);
            ao*=1.-.47*crease;
        }
