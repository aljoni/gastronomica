package org.gastronomica.studio;

import java.awt.image.*;
import java.io.IOException;
import java.nio.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.gastronomica.Observation;
import org.gastronomica.CellularSlab;
import static java.lang.Math.*;

/** Display-only camera. There is one shared Metal backend per Studio process. Each view owns its stream and pixel buffers. */
final class NativeView {
    private static native String start(String source);
    private static native boolean draw(ByteBuffer geometry,int vertices,float[] camera,
                                       int w,int h,int[] image,byte[] ids);
    private static String asset(String name)throws IOException{
        try(var in=NativeView.class.getResourceAsStream("/"+name)){
            if(in==null)throw new IOException("Missing "+name);
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    static String init(){
        try{
            if(!System.getProperty("os.name").startsWith("Mac")||!System.getProperty("os.arch").equals("aarch64"))
                return "Software only on this platform";
            Path src=Path.of(NativeView.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path path=(Files.isDirectory(src)?src:src.getParent()).resolve("libGastronomicaMetal.dylib");
            System.load(path.toString());
            return start("#include <metal_stdlib>\nusing namespace metal;\n"+asset("Finish.metal")+"\n"+asset("Scene.metal"));
        }catch(LinkageError|Exception e){return e.toString();}
    }
    static final String DEVICE=init();
    static final boolean READY=DEVICE.startsWith("OK ");
    final NaturalRoom model=new NaturalRoom();
    final float[] cam=new float[20];
    // Native.m caches one mesh per process. Two editors (or a replay)
    // can alternate camera-only draws. Identity tokens do not retain windows.
    private static Object uploaded;
    private final Object identity=new Object();
    private ByteBuffer geometry;
    private FloatBuffer stream;
    private LabMesh mesh;
    private int detail=-1,offset;
    private boolean flatPan;
    private double uploadedCut=Double.NaN;
    private BufferedImage image;
    private byte[] ids;
    private int w,h;
    private double sx,sy;
    private static void axis(float[] values,int i,double x,double y,double z){
        values[i]=(float)x;values[i+1]=(float)y;values[i+2]=(float)z;
    }
    private void configure(int density){
        if(geometry==null){
            geometry=ByteBuffer.allocateDirect(56<<20).order(ByteOrder.nativeOrder());
            stream=geometry.asFloatBuffer();
        }
        mesh=new LabMesh(density,stream);
        stream.clear();model.fixed(mesh);offset=stream.position();detail=density;
    }
    private boolean prepare(int width,int height,int a,int b,int tier,Observation[] samples,
                         CellularSlab.Reading tin,int[] targets,boolean changed){
        if(image==null||a!=w||b!=h){
            w=a;h=b;image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
            ids=new byte[Math.multiplyExact(w,h)];
        }
        sx=(double)w/width;sy=(double)h/height;
        int segments=tier==1?48:tier==2?96:160;
        if(detail!=segments||flatPan!=(model.flow!=null)||Double.isFinite(uploadedCut)!=Double.isFinite(model.tinCutZ)){
            flatPan=model.flow!=null;
            configure(segments);changed=true;
        }
        if(Double.compare(uploadedCut,model.tinCutZ)!=0)changed=true;
        if(changed){
            stream.position(offset);model.live(mesh,samples,tin,targets);
            uploadedCut=model.tinCutZ;
        }
        return changed;
    }
    // The arrangement's camera projects the same world in millimetres. Offline frames
    // bypass only the interactive display cap. Native.m permits up to 24M pixels.
    BufferedImage camera(int width,int height,double x,double y,double z,double yaw,double pitch,
                         double distance,double verticalFov,int tier,Observation[] samples,
                         CellularSlab.Reading tin,int[] targets,boolean changed){
        if(width<1||height<1||width>8192||height>8192||(long)width*height>24_000_000L||
                tier<1||tier>3)throw new IllegalArgumentException("Invalid Metal frame dimensions or tier");
        changed=prepare(width,height,width,height,tier,samples,tin,targets,changed);
        double cy=cos(yaw),ay=sin(yaw),cp=cos(pitch),ap=sin(pitch);
        axis(cam,0,x+distance*ay*cp,y+distance*ap,z+distance*cy*cp);
        axis(cam,3,cy,0,-ay);axis(cam,6,-ay*ap,cp,-cy*ap);axis(cam,9,-ay*cp,-ap,-cy*cp);
        cam[12]=(float)(h*.5/tan(verticalFov*.5));
        cam[13]=w*.5f;cam[14]=h*.5f;
        return picture(tier,changed);
    }
    // Render dimensions, scene detail and optical settings are unrelated to material grids.
    BufferedImage render(int width,int height,double yaw,double pitch,double zoom,double panX,double panY,
                         int subject,int tier,Observation[] samples,CellularSlab.Reading tin,int[] targets,boolean changed){
        double scale=tier==1?.70:tier==3?1.55:1;
        scale=min(scale,sqrt(3600000./((double)width*height)));
        int a=max(1,(int)round(width*scale)),b=max(1,(int)round(height*scale));
        changed=prepare(width,height,a,b,tier,samples,tin,targets,changed);
        double cy=cos(yaw),ay=sin(yaw),cp=cos(pitch),ap=sin(pitch);
        double dx=ay*cp,dz=cy*cp;
        double x=0,y=118,z=0,d=2580*max(1,1.64*height/width);
        if(subject>=0){
            x=NaturalRoom.X[subject];y=NaturalRoom.Y[subject]+(subject==5?12:subject==3?DirectPan.AIM:24);z=NaturalRoom.Z[subject];
            d=switch(subject){case 2->470;case 3->DirectPan.RANGE;case 5->177;default->514;};
        }
        axis(cam,0,x+d*dx,y+d*ap,z+d*dz);
        axis(cam,3,cy,0,-ay);axis(cam,6,-ay*ap,cp,-cy*ap);axis(cam,9,-dx,-ap,-dz);
        cam[12]=(float)(h*1.32*zoom);
        cam[13]=(float)(w*.5+panX*sx);cam[14]=(float)(h*.5+panY*sy);
        return picture(tier,changed);
    }
    private BufferedImage picture(int tier,boolean changed){
        cam[15]=tier-1;cam[16]=cam[17]=cam[18]=tier==1?0:1;
        int[] pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
        // JNI also locks, but our upload decision and draw must be atomic together.
        synchronized(NativeView.class){
            boolean send=changed || uploaded!=identity;
            uploaded=null;
            if(!draw(send?geometry:null,stream.position()/12,cam,w,h,pixels,ids))
                throw new IllegalStateException("Metal render failed");
            uploaded=identity;
        }
        return image;
    }
    int pick(int x,int y){
        int i=(int)((x+.5)*sx),j=(int)((y+.5)*sy);
        return x<0||y<0||i>=w||j>=h?-1:ids[j*w+i]-1;
    }
    private double dot(int offset,double x,double y,double z){
        return (x-cam[0])*cam[offset]+(y-cam[1])*cam[offset+1]+(z-cam[2])*cam[offset+2];
    }
    double screen(int i,int j,double delta){
        return screen(i,j,delta,0);
    }
    double screen(int i,int j,double delta,double dz){
        double x=NaturalRoom.X[i]+delta,y=NaturalRoom.Y[i],z=NaturalRoom.Z[i]+dz;
        double q=dot(9,x,y,z);if(q<5)return -9999;
        return j==0?(cam[13]+cam[12]*dot(3,x,y,z)/q)/sx:(cam[14]-cam[12]*dot(6,x,y,z)/q)/sy;
    }
}
