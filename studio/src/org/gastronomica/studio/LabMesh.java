package org.gastronomica.studio;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

import static java.lang.Math.*;

/**
 * Immediate software triangles for Studio. Adapted from the indexed surfaces of
 * labs/desktop/src/Mesh.java (Lab coordinates in mm, Y up, yaw around Y).
 * Surface colours are display encodings or illustrative optical materials.
 */
final class LabMesh {
    static final int METAL=1, MATTE=2, WOOD=3, CERAMIC=4, SOLID=5, FLAT=6;
    private final int N;
    private final java.nio.FloatBuffer triangles;
    private final double[] cs,sn;
    private Vertex[] prev,row;
    private float[] depth;
    private int[] pixels;
    private BufferedImage buffer;
    private int w,h;
    private double sy,cy,sp,cp,unit,ox,oy;
    private SoftwareCamera lens;

    // Optional scene coordinates and object IDs for the kitchen. Default origin is the vessel.
    private double tx,ty,tz;
    private byte owner;
    private byte[] ids,baseIds;
    private float[] baseDepth;
    private int[] basePixels;
    void object(int station,double x,double y,double z){
        tx=x;ty=y;tz=z;owner=(byte)(station+1);
    }
    void identify(){
        if(ids==null||ids.length!=depth.length)ids=new byte[depth.length];
        else Arrays.fill(ids,(byte)0);
    }
    int stationAt(int x,int y){
        return ids==null||x<0||x>=w||y<0||y>=h?-1:ids[y*w+x]-1;
    }
    // Cache an opaque scene in this projection. New readings only repaint the live objects.
    void freeze(){
        if(baseDepth==null||baseDepth.length!=depth.length){
            baseDepth=new float[depth.length];basePixels=new int[depth.length];baseIds=new byte[depth.length];
        }
        int n=depth.length;
        System.arraycopy(depth,0,baseDepth,0,n);System.arraycopy(pixels,0,basePixels,0,n);
        if(ids!=null)System.arraycopy(ids,0,baseIds,0,n);
    }
    void restore(){
        int n=depth.length;
        System.arraycopy(baseDepth,0,depth,0,n);System.arraycopy(basePixels,0,pixels,0,n);
        if(ids!=null)System.arraycopy(baseIds,0,ids,0,n);
    }
    // Fast half-resolution presentation for 2x sampling. Average in premultiplied sRGB.
    // Only the selected object's outside edge is highlighted. No simulation field is changed.
    void roomPreview(BufferedImage canvas,int step,int selected,int hovered){
        int[] out=((DataBufferInt)canvas.getRaster().getDataBuffer()).getData();
        int offset=0,delta=(step-1)*(w+1);
        for(int y=0;y<h;y+=step){
            for(int x=0,i=y*w;x<w;x+=step,i+=step){
                int a=pixels[i];
                if(step==2){
                    int b=pixels[i+1],c=pixels[i+w],d=pixels[i+delta],mask=0xff00ff;
                    int rb=(a&mask)+(b&mask)+(c&mask)+(d&mask);
                    int ag=((a>>>8)&mask)+((b>>>8)&mask)+((c>>>8)&mask)+((d>>>8)&mask);
                    a=((rb>>>2)&mask)|((ag>>>2&mask)<<8);
                }
                int id=ids[i]-1;
                if(id>=0&&(id==selected||id==hovered)&&x>=step&&x+step<w&&y>=step&&y+step<h&&
                    (ids[i-step]!=id+1||ids[i+step]!=id+1||ids[i-step*w]!=id+1||ids[i+step*w]!=id+1))
                    a=id==hovered?0xff82d5c0:0xffffb269;
                out[offset++]=a;
            }
        }
    }

    // Orthographic shadow mapping. Reproject each visible point into the light's depth image.
    // Depth bias and penumbra are optical settings in scene mm, unrelated to the heat solver.
    void shadeFrom(LabMesh lamp){
        double c=cy*lamp.cy+sy*lamp.sy,s=sy*lamp.cy-cy*lamp.sy;
        double a=cp*lamp.cp*c+sp*lamp.sp,b=cp*c*lamp.sp-sp*lamp.cp;
        double e=sp*c*lamp.cp-cp*lamp.sp,f=sp*c*lamp.sp+cp*lamp.cp;
        int stride=lamp.w;
        for(int y=0;y<h;y++){
            double v=(y+.5-oy)/unit;
            for(int x=0,i=y*w;x<w;x++,i++){
                double d=depth[i];
                if(!Double.isFinite(d))continue;
                double u=(x+.5-ox)/unit;
                int sx=(int)(lamp.ox+lamp.unit*(u*c+s*(v*sp+d*cp)));
                int sy=(int)(lamp.oy+lamp.unit*(v*f+d*b-u*s*lamp.sp));
                if(sx<1||sx>=lamp.w-1||sy<1||sy>=lamp.h-1)continue;
                double bias=d*a+v*e-u*s*lamp.cp+6.5;
                int q=sy*stride+sx,dark=0;
                float[] t=lamp.depth;
                if(t[q]>bias)dark+=2;
                if(t[q-1]>bias)dark++;
                if(t[q+1]>bias)dark++;
                if(t[q-stride]>bias)dark++;
                if(t[q+stride]>bias)dark++;
                if(dark>0){
                    int p=pixels[i],factor=256-13*dark;
                    pixels[i]=0xff000000|((p&0xff00ff)*factor>>>8&0xff00ff)|((p&0xff00)*factor>>>8&0xff00);
                }
            }
        }
    }

    LabMesh(){this(160,null);}
    LabMesh(int segments,java.nio.FloatBuffer capture){
        triangles=capture;N=segments;
        cs=new double[N+1];sn=new double[N+1];prev=new Vertex[N+1];row=new Vertex[N+1];
        for(int j=0;j<=N;j++){
            double a=2*PI*j/N;
            cs[j]=cos(a);sn[j]=sin(a);
        }
        sn[0]=sn[N/2]=sn[N]=0;
    }

    BufferedImage begin(int width,int height,double yaw,double pitch,double scale,double centre,double elevation){
        if(w!=width||h!=height){
            w=width;h=height;
            buffer=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
            pixels=((DataBufferInt)buffer.getRaster().getDataBuffer()).getData();
            depth=new float[w*h];
        }else Arrays.fill(pixels,0);
        Arrays.fill(depth,Float.NEGATIVE_INFINITY);
        sy=sin(yaw);cy=cos(yaw);sp=sin(pitch);cp=cos(pitch);
        unit=scale;ox=w*.5-centre*scale;oy=h*.5+elevation*scale;
        return buffer;
    }

    double u(double x,double z){return ox+unit*(x*cy-z*sy);}
    double v(double x,double y,double z){return oy-unit*(y*cp-(x*sy+z*cy)*sp);}
    record Vertex(double u,double v,double d,double r,double g,double b,int rgb,int style,double ao){}

    // Dedicated CPU camera for Arrangement. Other LabMesh users remain orthographic.
    BufferedImage perspective(SoftwareCamera lens,int width,int height,Shot shot){
        this.lens=lens;
        var frame=begin(width,height,toRadians(shot.yaw()),toRadians(shot.pitch()),1,0,0);
        Arrays.fill(pixels,0xffdce4e6);
        Arrays.fill(depth,1f/16000f);
        return frame;
    }

    // Broad studio softboxes and Fresnel-like edge highlights. The field plane bypasses lighting.
    private Vertex vertex(double x,double y,double z,double nx,double ny,double nz,int rgb,int style,double ao){
        // GPU path retains world coordinates and normals until fragment evaluation.
        if(triangles!=null)return new Vertex(x+tx,y+ty,z+tz,nx,ny,nz,rgb,style,ao);
        double light=1,shine=0;
        if(style!=FLAT){
            double side=nx*cy-nz*sy,forward=nx*sy+nz*cy;
            double facing=max(0,forward*cp+ny*sp),up=ny*cp-forward*sp;
            double key=max(0,-.55*side+.70*ny+.45*forward);
            double rim=max(0,.85*side+.19*ny-.49*forward);
            light=.56+.47*key+.20*rim+.09*ny;
            if(style==METAL||style==CERAMIC){
                double rx=2*facing*side,ry=2*facing*up,rz=2*facing*facing-1;
                double a=exp(-pow((rx+.62)/.24,2))*(.38+.62*max(0,rz));
                double b=exp(-pow((rx-.72)/.075,2))*.57;
                double edge=pow(1-facing,4);
                if(style==METAL){
                    light=.44+.37*key+.15*rim+.19*ry+.16*rz;
                    shine=109*a+92*b+85*edge+51*exp(-pow((ry-.39)/.10,2));
                }else shine=44*a+38*b+23*edge;
            }else if(style>=12&&style<=43){
                double wet=((style-12)%16)/15.;
                shine=(12+38*wet)*pow(max(0,.28*side+.44*up+.848*facing),6+14*wet)
                    + (7+8*wet)*pow(1-facing,3);
            }else if(style==SOLID)shine=13*pow(1-facing,3);
            else if(style==WOOD)light*=1+.025*cos(z*.37)+.018*sin(z*.74+.005*x);
            light*=ao;shine*=ao;
        }
        x+=tx;y+=ty;z+=tz;
        if(lens!=null)return lens.vertex(x,y,z,
                min(255,(rgb>>16&255)*light+shine),min(255,(rgb>>8&255)*light+shine),
                min(255,(rgb&255)*light+shine));
        return new Vertex(u(x,z),v(x,y,z),y*sp+(x*sy+z*cy)*cp,
                min(255,(rgb>>16&255)*light+shine),min(255,(rgb>>8&255)*light+shine),
                min(255,(rgb&255)*light+shine),rgb,style,ao);
    }

    // Display surfaces carry local world geometry, normals and illustrative optics.
    private Vertex skin(MaterialSurface.Point p){
        return vertex(p.x(),p.y(),p.z(),p.nx(),p.ny(),p.nz(),p.tint(),p.glaze(),1);
    }
    void surface(MaterialSurface.Point a,MaterialSurface.Point b,MaterialSurface.Point c){
        triangle(skin(a),skin(b),skin(c));
    }
    private void emit(Vertex v){
        triangles.put((float)v.u).put((float)v.v).put((float)v.d)
            .put((float)v.r).put((float)v.g).put((float)v.b)
            .put(((v.rgb>>16)&255)/255f).put(((v.rgb>>8)&255)/255f).put((v.rgb&255)/255f)
            .put(v.style).put((float)v.ao).put(owner);
    }
    private void triangle(Vertex a,Vertex b,Vertex c){
        if(triangles!=null){emit(a);emit(b);emit(c);return;}
        if(lens!=null){lens.triangle(a,b,c);return;}
        raster(a,b,c,a.u,a.v,a.d,b.u,b.v,b.d,c.u,c.v,c.d);
    }
    void raster(Vertex a,Vertex b,Vertex c,
                double ax,double ay,double ad,double bx,double by,double bd,double cx,double cy,double cd){
        double x1=bx-ax,x2=cx-ax,y1=by-ay,y2=cy-ay;
        double area=x1*y2-y1*x2;
        if(area>=-1e-9)return; // projected back face or degenerate pole
        int x0=max(0,(int)ceil(min(ax,min(bx,cx))-.5)),xEnd=min(w-1,(int)floor(max(ax,max(bx,cx))-.5));
        int y0=max(0,(int)ceil(min(ay,min(by,cy))-.5)),yEnd=min(h-1,(int)floor(max(ay,max(by,cy))-.5));
        if(x0>xEnd||y0>yEnd)return;
        double db=y2/area,dc=-y1/area;
        double dx=x0+.5-ax,dy=y0+.5-ay;
        double lb=dx*db-dy*x2/area,lc=dx*dc+dy*x1/area;
        // Clip each scanline to the triangle, especially important for long narrow radial fans.
        for(int y=y0;y<=yEnd;y++,lb-=x2/area,lc+=x1/area){
            double lo=0,hi=xEnd-x0;
            if(db>0)lo=max(lo,-lb/db);else if(db<0)hi=min(hi,-lb/db);else if(lb< -1e-8)continue;
            if(dc>0)lo=max(lo,-lc/dc);else if(dc<0)hi=min(hi,-lc/dc);else if(lc< -1e-8)continue;
            double da=-db-dc,la=1-lb-lc;
            if(da>0)lo=max(lo,-la/da);else if(da<0)hi=min(hi,-la/da);else if(la< -1e-8)continue;
            if(lo>hi+1e-8)continue;
            int start=(int)ceil(lo-1e-8),end=(int)floor(hi+1e-8);
            double wb=lb+start*db,wc=lc+start*dc;
            int at=y*w+x0+start;
            for(int j=start;j<=end;j++,wb+=db,wc+=dc,at++){
                double wa=1-wb-wc;
                float d=(float)(ad*wa+bd*wb+cd*wc);
                if(d<=depth[at])continue;
                depth[at]=d;
                if(ids!=null)ids[at]=owner;
                double tb=wb,tc=wc;
                if(lens!=null){
                    // Perspective-correct weights. Depth stores reciprocal camera distance.
                    double k=1/(ad*wa+bd*wb+cd*wc);
                    wa*=ad*k;tb*=bd*k;tc*=cd*k;
                }
                pixels[at]=0xff000000|((int)(a.r*wa+b.r*tb+c.r*tc+.5)<<16)|
                    ((int)(a.g*wa+b.g*tb+c.g*tc+.5)<<8)|(int)(a.b*wa+b.b*tb+c.b*tc+.5);
            }
        }
    }

    // One six-sided volume element. Each side retains its own cell colour and normal.
    void column(double x,double z,double r,double angle,double lo,double hi,int rgb,int style,boolean cap){
        Vertex centre=vertex(x,hi,z,0,1,0,rgb,style,1);
        for(int i=0;i<6;i++){
            double mid=angle+(i+1)*PI/3,ax=x+r*cos(mid-PI/6),az=z+r*sin(mid-PI/6),
                bx=x+r*cos(mid+PI/6),bz=z+r*sin(mid+PI/6);
            double nx=cos(mid),nz=sin(mid);
            if(cap)triangle(centre,vertex(bx,hi,bz,0,1,0,rgb,style,1),vertex(ax,hi,az,0,1,0,rgb,style,1));
            Vertex a=vertex(ax,lo,az,nx,0,nz,rgb,style,.96),b=vertex(ax,hi,az,nx,0,nz,rgb,style,1),
                c=vertex(bx,hi,bz,nx,0,nz,rgb,style,1),d=vertex(bx,lo,bz,nx,0,nz,rgb,style,.96);
            triangle(a,b,c);triangle(a,c,d);
        }
    }
    private void strip(int i,int start){
        if(i<=start)return;
        triangle(prev[i-1],prev[i],row[i]);
        triangle(prev[i-1],row[i],row[i-1]);
    }
    private void flip(){Vertex[] tmp=prev;prev=row;row=tmp;}

    /** As in Lab's lathe, sample adjacent profile points for smooth normals. The section retains z <= 0. */
    void lathe(int rgb,int style,boolean cut,double... profile){
        if(lens!=null){
            double radius2=0;
            for(int i=0;i<profile.length;i+=2)
                radius2=max(radius2,profile[i]*profile[i]+profile[i+1]*profile[i+1]);
            if(lens.outside(tx,ty,tz,sqrt(radius2)))return;
        }
        int start=cut?N/2:0;
        for(int j=0;j<profile.length;j+=2){
            int a=max(j-2,0),b=min(j+2,profile.length-2);
            double r=profile[j],y=profile[j+1],dr=profile[b]-profile[a],dy=profile[b+1]-profile[a+1];
            double length=hypot(dr,dy);
            for(int i=start;i<=N;i++){
                row[i]=vertex(r*cs[i],y,r*sn[i],-dy/length*cs[i],dr/length,-dy/length*sn[i],rgb,style,1);
                if(j>0)strip(i,start);
            }
            flip();
        }
    }

    void disc(double radius,double y,int rgb,int style,boolean cut,double shadeAtEdge){
        if(lens!=null&&lens.outside(tx,ty+y,tz,radius))return;
        int start=cut?N/2:0;
        for(int j=0;j<=5;j++){
            double r=radius*j/5,shade=1-(1-shadeAtEdge)*pow(j/5.,4);
            for(int i=start;i<=N;i++){
                row[i]=vertex(r*cs[i],y,r*sn[i],0,1,0,rgb,style,shade);
                if(j>0)strip(i,start);
            }
            flip();
        }
    }

    /** Local ground occlusion on the visible reference plane only. Never recolour a physical field. */
    void shadow(double radius,double height){
        double width=clamp(height*.32,1.,13.),off=width*.69,reach=radius+4*width;
        int left=max(0,(int)(ox-reach*unit)),right=min(w,(int)ceil(ox+reach*unit));
        for(int y=max(0,(int)(oy-reach*unit*sp));y<min(h,oy+reach*unit*sp);y++){
            double forward=(y+.5-oy)/(unit*sp);
            for(int x=left;x<right;x++){
                int i=y*w+x;
                if(abs(depth[i]-forward*cp)>.001)continue;
                double across=(x+.5-ox)/unit;
                double r=sqrt(across*across+forward*forward);
                if(r<radius-.5)continue;
                double d=max(0,sqrt((across-off)*(across-off)+(forward+off*.4)*(forward+off*.4))-radius);
                int factor=(int)(256-91*exp(-d*d/(width*width))-58*exp(-max(0,r-radius)/1.7));
                int p=pixels[i];
                pixels[i]=0xff000000|((p&0xff00ff)*factor>>>8&0xff00ff)|((p&0xff00)*factor>>>8&0xff00);
            }
        }
    }

    void side(double r,double lo,double hi,int rgb,int style,boolean cut){
        lathe(rgb,style,cut,r,hi,r,lo);
    }

    /** Retain the exact local z <= cut part of each circular row. A row
     * starts and ends at the two analytic chord ends. Sampling the retained
     * arc itself avoids a seam between a coarse tessellation and the cap. */
    private void arc(double r,double y,double cut,double radial,double up,int rgb,int style,double ao){
        double half=acos(clamp(-cut/r,-1.,1.)),xEnd=sqrt(max(0,r*r-cut*cut));
        for(int i=0;i<=N;i++){
            double theta=half*(2.*i/N-1.);
            double x=i==0?-xEnd:i==N?xEnd:r*sin(theta);
            double z=i==0||i==N?cut:-r*cos(theta);
            row[i]=vertex(x,y,z,radial*x/r,up,radial*z/r,rgb,style,ao);
        }
    }
    /** Each radius must intersect the cutting plane. Close discs separately. */
    void sectionLathe(double cut,int rgb,int style,double... profile){
        for(int j=0;j<profile.length;j+=2){
            int a=max(j-2,0),b=min(j+2,profile.length-2);
            double dr=profile[b]-profile[a],dy=profile[b+1]-profile[a+1],length=hypot(dr,dy);
            arc(profile[j],profile[j+1],cut,-dy/length,dr/length,rgb,style,1);
            if(j>0)for(int i=1;i<=N;i++)strip(i,0);
            flip();
        }
    }
    void sectionDisc(double r,double y,double cut,int rgb,int style,boolean top,double edge){
        double up=top?1:-1;
        arc(r,y,cut,0,up,rgb,style,edge);
        // Chord midpoint lies inside every retained circular segment.
        var centre=vertex(0,y,cut,0,up,0,rgb,style,1);
        for(int i=1;i<=N;i++)if(top)triangle(centre,row[i],row[i-1]);else triangle(centre,row[i-1],row[i]);
    }
    void front(double ax,double ay,double bx,double by,double cx,double cy,double z,int rgb,int style){
        var a=vertex(ax,ay,z,0,0,1,rgb,style,1);
        var b=vertex(bx,by,z,0,0,1,rgb,style,1);
        var c=vertex(cx,cy,z,0,0,1,rgb,style,1);
        if((bx-ax)*(cy-ay)>(by-ay)*(cx-ax))triangle(a,b,c);else triangle(a,c,b);
    }

    /** Literal vertical face of a diametral cut. No thickness inflation. */
    void plane(double a,double b,double lo,double hi,int rgb){
        var p=vertex(a,lo,0,0,0,1,rgb,FLAT,1);
        var q=vertex(b,lo,0,0,0,1,rgb,FLAT,1);
        var r=vertex(b,hi,0,0,0,1,rgb,FLAT,1);
        var s=vertex(a,hi,0,0,0,1,rgb,FLAT,1);
        triangle(p,q,r);triangle(p,r,s);
    }

    /** Small tapered leaves for the background planter. Double-sided decorative triangles. */
    void leaf(double angle,double radius,double height,double width,int tint){
        double c=cos(angle),s=sin(angle);
        for(int j=0;j<=8;j++){
            double t=j/8.,y=height*t+radius*.46*sin(PI*t);
            for(int i=0;i<=2;i++){
                double u=(i-1)*width*sin(PI*t),r=t*radius;
                row[i]=vertex(c*r-s*u,y-.31*abs(u),s*r+c*u,
                    -.62*c-.25*(i-1)*s,.68,-.62*s+.25*(i-1)*c,tint,MATTE,.64+.36*t);
                if(j>0&&i>0){
                    strip(i,0);triangle(row[i],prev[i],prev[i-1]);triangle(row[i-1],row[i],prev[i-1]);
                }
            }
            flip();
        }
    }

    // Lab rounded-box parameterisation. Use a bevel band at each side and one flat span.
    void box(double x,double y,double z,double sx,double sy,double sz,double bevel,double angle,int rgb,int style){
        if(lens!=null&&lens.outside(tx+x,ty+y,tz+z,.5*sqrt(sx*sx+sy*sy+sz*sz)))return;
        double[] size={sx,sy,sz},p=new double[3],n=new double[3];
        double c=cos(angle),s=sin(angle);
        double r=min(bevel,.49*min(sx,min(sy,sz)));
        for(int k=0;k<3;k++)for(int sign=-1;sign<=1;sign+=2){
            int a=(k+1)%3,b=(k+2)%3;
            int steps=5;
            for(int j=0;j<=steps;j++){
                for(int i=0;i<=steps;i++){
                    p[k]=sign*.5*size[k];p[a]=sign*coord(i,size[a],r);p[b]=coord(j,size[b],r);
                    for(int t=0;t<3;t++)n[t]=p[t]-clamp(p[t],r-.5*size[t],.5*size[t]-r);
                    double len=sqrt(n[0]*n[0]+n[1]*n[1]+n[2]*n[2]);
                    for(int t=0;t<3;t++){
                        n[t]/=len;p[t]+=n[t]*(r-len);
                    }
                    row[i]=vertex(x+c*p[0]+s*p[2],y+p[1],z-s*p[0]+c*p[2],
                            c*n[0]+s*n[2],n[1],-s*n[0]+c*n[2],rgb,style,1);
                    if(j>0)strip(i,0);
                }
                flip();
            }
        }
    }

    private static double coord(int i,double length,double r){
        return (i<=2?-1:1)*(.5*length-r*min(i,5-i)*.5);
    }
}
