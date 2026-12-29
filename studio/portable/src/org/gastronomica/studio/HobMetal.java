package org.gastronomica.studio;

import java.awt.image.BufferedImage;
import java.nio.BufferOverflowException;
import java.util.Arrays;
import org.gastronomica.research.HobView;
import static java.lang.Math.*;

/**
 * Shared kitchen adapter. Owns one room and its reusable vertex staging area.
 * The public geometry producer supplies unlit colours, never physical inputs.
 * Same Cartesian frame as HobView, mapped from (x,y,z) to (x,z,-y) in the kitchen.
 * Keep the original projector for sections, cutaways and cameras inside cabinetry.
 */
public final class HobMetal implements HobView.Backend {
    private static final int STRIDE=11;
    // NativeView has 56 MiB for the fixed kitchen and live triangles together.
    private static final int CAPACITY=(56<<20)/(3*12*Float.BYTES);
    private final NativeView view=new NativeView();
    private double[] triangles=new double[8192*STRIDE];
    private HobView.Camera camera;
    private int w,h,used;
    private boolean skipped;
    // Select once. A failed draw in locked Kitchen never cuts to a different environment.
    private final SoftwareCamera software=NativeView.READY && !Boolean.getBoolean("gastronomica.softwareKitchen")
        ?null:new SoftwareCamera();
    @Override public String device(){return software==null?"Metal":"Software";}
    private double zoom=1;
    @Override public void lens(double multiplier){zoom=multiplier;}

    public HobMetal(){
        view.model.experiment=this::upload;
    }

    @Override public boolean begin(int width,int height,HobView.Camera cam){
        used=0;
        skipped=true;
        if(cam.section() || cam.pitch()<=0 ||
           width<1 || height<1 || width>8192 || height>8192 || (long)width*height>24_000_000L)
            return false;
        double pitch=toRadians(cam.pitch()),yaw=toRadians(cam.yaw());
        double arm=cam.distance()*cos(pitch);
        double eyeX=NaturalRoom.X[3]+cam.cx()+sin(yaw)*arm;
        double eyeY=14+cam.cz()+sin(pitch)*cam.distance();
        double eyeZ=NaturalRoom.Z[3]-cam.cy()+cos(yaw)*arm;
        if(eyeY<=10 || eyeZ < -965 || eyeX < -1870 ||
           (eyeY>555 && eyeZ < -580) || (eyeX > -375 && eyeZ < -410))return false;
        w=width;h=height;camera=cam;skipped=false;
        return true;
    }

    @Override public void triangle(double ax,double ay,double az,double bx,double by,double bz,
                                   double cx,double cy,double cz,int rgb,int style){
        if(skipped)return;
        if(used==triangles.length){
            if(used>=CAPACITY*STRIDE){skipped=true;return;}
            triangles=Arrays.copyOf(triangles,min(CAPACITY*STRIDE,used*2));
        }
        double[] t=triangles;
        t[used++]=ax;t[used++]=az;t[used++]=-ay;
        t[used++]=bx;t[used++]=bz;t[used++]=-by;
        t[used++]=cx;t[used++]=cz;t[used++]=-cy;
        t[used++]=rgb;t[used++]=style;
    }

    private void upload(LabMesh room){
        double[] t=triangles;
        for(int i=0;i<used;i+=STRIDE){
            double ax=t[i],ay=t[i+1],az=t[i+2],bx=t[i+3],by=t[i+4],bz=t[i+5],
                   cx=t[i+6],cy=t[i+7],cz=t[i+8];
            double u=bx-ax,v=by-ay,w1=bz-az,p=cx-ax,q=cy-ay,r=cz-az;
            double nx=v*r-w1*q,ny=w1*p-u*r,nz=u*q-v*p;
            double len=sqrt(nx*nx+ny*ny+nz*nz);
            if(len==0)continue;
            nx/=len;ny/=len;nz/=len;
            int rgb=(int)t[i+9],style=(int)t[i+10];
            // The native pass has no face culling and orients normals towards the viewer.
            room.surface(new MaterialSurface.Point(ax,ay,az,nx,ny,nz,rgb,style),
                         new MaterialSurface.Point(bx,by,bz,nx,ny,nz,rgb,style),
                         new MaterialSurface.Point(cx,cy,cz,nx,ny,nz,rgb,style));
            // HobView emits both windings. Metal and the Detail raster draw either.
            // The shared CPU room culls back faces. Supply the reversed face here
            // so diagnostic colours and pick geometry agree on every visible side.
            if(software!=null){
                room.surface(new MaterialSurface.Point(ax,ay,az,-nx,-ny,-nz,rgb,style),
                             new MaterialSurface.Point(cx,cy,cz,-nx,-ny,-nz,rgb,style),
                             new MaterialSurface.Point(bx,by,bz,-nx,-ny,-nz,rgb,style));
            }
        }
    }

    @Override public BufferedImage finish(){
        if(skipped || used==0)return null;
        double focal=zoom*min(h*1.68,w*1.22);
        int quality=w>=1800?3:2;
        try{
            if(software!=null){
                var pose=new Shot(NaturalRoom.X[3]+camera.cx(),14+camera.cz(),NaturalRoom.Z[3]-camera.cy(),
                        camera.yaw(),camera.pitch(),camera.distance(),toDegrees(2*atan(.5*h/focal)),false,false,false);
                return software.camera(view.model,pose,w,h,null,null,null);
            }
            return view.camera(w,h,NaturalRoom.X[3]+camera.cx(),14+camera.cz(),NaturalRoom.Z[3]-camera.cy(),
                toRadians(camera.yaw()),toRadians(camera.pitch()),camera.distance(),2*atan(.5*h/focal),
                quality,null,null,null,true);
        }catch(BufferOverflowException | IllegalStateException ex){
            // Never send a partial mesh or use stale pixels. Caller retains software rendering.
            return null;
        }
    }
}
