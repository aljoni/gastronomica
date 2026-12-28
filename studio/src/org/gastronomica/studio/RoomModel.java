package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import org.gastronomica.Component;
import org.gastronomica.Observation;

import static java.lang.Math.*;
import static org.gastronomica.studio.LabMesh.*;

/**
 * An illustrative galley cutaway, in mm, Y up. The batch and tin functions below are the
 * only food geometry. These reuse the same conventions as the single-station Viewport.
 */
final class RoomModel {
    static final int[] X={-668,0,668,-668,0,668};
    static final int[] Z={462,462,462,-342,-342,-342};
    static final int[] Y={28,24,7,18,54,24};
    private static final int OAK=0xb8794e, TEAL=0x21605f, BRASS=0xd6a069,
        IVORY=0xeae1c7, GRAPHITE=0x29373d, STEEL=0xb4bebe;
    private LabMesh mesh;

    private void block(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,2,0,color,MATTE);
    }
    private void trim(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,5,0,color,METAL);
    }
    private void wood(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,5,0,color,WOOD);
    }
    private void sky(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,.25,0,color,FLAT);
    }
    private void cabinet(double z,boolean island){
        int shade=island?0x294f51:0x335359,frame=island?0x376362:0x345a61;
        double edge=z+242;
        block(0x152f32,0,-364,z,2015,90,434);
        block(0x172f31,0,-181,z,2044,311,474);
        for(int j=-2;j<=2;j++){
            double x=j*406;
            for(int k=0;k<2;k++){
                double y=k==0?-97:-247,h=k==0?123:167;
                block(shade,x,y,edge,401,h,14);
                for(int s:new int[]{-1,1}){
                    block(frame,x+s*184,y,edge+9,29,h,8);
                    block(frame,x,y+s*(h/2-11),edge+9,342,22,8);
                    trim(BRASS,x+s*55,y+h/2-34,edge+25,10,9,29);
                }
                trim(BRASS,x,y+h/2-34,edge+43,143,12,12);
            }
        }
        block(island?TEAL:shade,-1023,-179,z,16,314,480);
        block(island?TEAL:shade,1023,-179,z,16,314,480);
        if(island){
            wood(0x915939,0,-23,z,2100,26,552);
            for(int j=-4;j<=4;j++){
                int[] boards={0xc18b5b,0xc18a59,0xd39866,0xce9465};
                mesh.box(0,-8,z+j*61,2100,16,61,1,0,boards[(j+4)%4],WOOD);
            }
        }else{
            block(0xb9b4a7,0,-21,z,2100,28,554);
            mesh.box(0,-5,z,2101,10,555,4,0,0xe6dfc9,MATTE);
        }
    }
    private void back(){
        // White subway tile, a window, warm shelves and cookware for spatial orientation.
        block(0x808f90,0,18,-637,2100,869,38);
        for(int row=0;row<5;row++)for(int j=-6;j<6;j++){
            int x=182*j+91+(row%2)*91;
            int lo=max(-1048,x-91),hi=min(1048,x+91);
            if(hi<=lo)continue;
            block((row+j)%4==0?0xe6dfc9:0xdad8c9,(lo+hi)/2.,45+row*90,-611,hi-lo-3,86,13);
        }
        int edge=0x506060;
        wood(0x9c6748,0,455,-635,2110,15,57);
        for(int s:new int[]{-1,1})wood(0x956342,s*1046,224,-633,22,461,55);
        // Window glazing and graded daylight. No thermal or outdoor weather inputs.
        int[] glass={0xa1ced1,0xabd5d7,0xb2dcde,0xc1e4e2,0xd1ece7,0xe2f3ec,0xedf8ef,0xfffdf0};
        for(int k=0;k<8;k++)sky(glass[k],0,115+39*k,-599,634,39.1,9);
        block(edge,0,98,-582,669,27,43);block(edge,0,426,-582,669,25,43);
        block(edge,0,267,-586,662,9,21);
        for(int j=-1;j<=1;j++)block(edge,j*320,262,-579,20,335,40);
        wood(OAK,0,88,-562,705,24,103);
        // Canopy over the hob with a thin task light.
        block(0x30474a,-668,408,-572,335,96,96);
        trim(0xa8aaa8,-668,359,-529,572,38,183);
        block(GRAPHITE,-668,345,-528,534,20,162);
        sky(0xffdc9c,-668,341,-445,504,6,8);
        for(int side:new int[]{1,-1}){
            block(0x2a4445,668+side*207,274,-584,16,109,32);
            trim(BRASS,668+side*207,238,-544,19,9,117);
        }
        wood(0xb27746,668,325,-539,604,26,149);
        // A set of jars with lids on the shelf.
        for(int k=0;k<4;k++){
            int h=78+(k%3)*15;
            int[] tint={0xc98059,0xf0debc,0x609e98,0xf0debc};
            mesh.object(-1,496+110*k,338,-534);
            mesh.lathe(tint[k],CERAMIC,false,0,h,30,h,40,h-12,41,h-18,41,5,37,0,0,0);
            mesh.lathe(0xb77c45,WOOD,false,0,h+9,36,h+9,37,h,0,h);
        }
        mesh.object(-1,0,0,0);
    }

    // Set dressing only. No virtual specimens, liquid, heating or active utensils.
    private void decor(){
        mesh.object(-1,934,0,-439);
        mesh.lathe(0xbd6343,CERAMIC,false,63,115,69,115,69,102,65,99,47,0,0,0);
        mesh.lathe(0xe8a165,CERAMIC,false,68,93,67,81);
        mesh.disc(63,106,0x573225,MATTE,false,.83);
        mesh.object(-1,934,105,-439);
        int[] tint={0x699135,0x90b656,0x477a3c,0x97c94d,0xa5c957,0x589146,0x467b42};
        for(int j=0;j<25;j++)mesh.leaf(2.39996*j,118-3.4*j,45+5.4*j,23+(j%4)*3,tint[j%7]);
        mesh.object(-1,0,0,0);
        // Folded tea towel over the near edge of the work surface.
        int cloth=0xece1bf;
        block(cloth,-362,5,629,183,10,235);
        block(cloth,-362,-94,742,183,201,11);
        for(int s:new int[]{-1,1})for(int j=0;j<2;j++){
            double x=-362+s*(61+12*j);
            block(0x8a4839,x,10,629,5,1.5,234);
            block(0x8a4839,x,-94,748,5,200,1.5);
        }
        for(int j=0;j<2;j++)block(0xa96347,-362,-159-10*j,748,182,4,1.5);
    }

    private void crock(){
        mesh.object(-1,-963,0,-505);
        mesh.disc(50,123,0x633724,MATTE,false,.75);
        mesh.lathe(0xdf9362,CERAMIC,false,49,121,53,128,57,127,60,123,57,9,53,0,0,0);
        mesh.lathe(0xf8d494,MATTE,false,60,107,60,92);
        for(int k=-1;k<=1;k++){
            int a=k==-1?0xa9683e:k==0?0xd69f5e:0xbe8455;
            wood(a,k*26,130,k*15,13,147+k*26,12);
            mesh.box(k*26,219+k*13,k*15,36,62,14,6,k*.51+.2,a,WOOD);
        }
        mesh.object(-1,0,0,0);
    }

    private void hob(){
        mesh.object(3,X[3],0,Z[3]);
        block(0x161f25,0,4,0,506,10,422);
        mesh.lathe(0x909d9e,MATTE,false,152,10,156,10);
        mesh.lathe(0x4c5d5e,MATTE,false,163,10,165,10);
        for(int i=0;i<3;i++){
            mesh.object(3,X[3]-202,9,Z[3]+(i-1)*57);
            mesh.lathe(STEEL,METAL,false,0,21,14,21,17,18,17,0,0,0);
            block(GRAPHITE,0,21,-8,3,2,12);
        }
        mesh.object(3,X[3],Y[3],Z[3]);
        pan();
    }
    private void ovens(){
        // Open top and front so the oven rack remains visible. The side returns are sectioned.
        mesh.object(4,X[4],0,Z[4]);
        block(GRAPHITE,0,22,0,484,44,409);
        block(0x263437,0,142,-189,484,216,29);
        block(0x161e21,0,153,-169,436,158,13);
        for(int j=0;j<5;j++)trim(0x7a817e,0,102+j*23,-158,301,7,12);
        for(int k:new int[]{-1,1}){
            block(GRAPHITE,k*228,142,-153,27,216,69);
            block(0x323d3f,k*228,65,30,27,69,296);
            trim(STEEL,k*227,100,30,28,7,299);
            trim(0x808689,k*228,47,181,29,94,14);
            trim(STEEL,k*191,22,209,27,27,25);
        }
        trim(STEEL,0,255,-176,487,12,47);
        trim(STEEL,0,3,204,472,6,6);
        mesh.object(4,X[4],Y[4],Z[4]);
        oven();
        // Separate experimental exposure pedestal. Preserve the tin's actual diameter.
        mesh.object(5,X[5],0,Z[5]);
        block(0x3a4d4d,0,10,0,237,20,214);
        trim(STEEL,0,20,0,236,6,213);
        for(int k=-3;k<=3;k++)block(0x536262,k*22,23,0,9,1,174);
        mesh.object(5,X[5],Y[5],Z[5]);
        double r=Session.TIN_RADIUS_MM,rim=Session.TIN_RIM_MM;
        mesh.disc(r,0,STEEL,METAL,false,.73);
        mesh.lathe(STEEL,METAL,false,r,0,r,rim-.1,r+.08,rim+.32,r+.38,rim+.49,r+.91,rim+.48,
            r+1.25,rim+.22,r+1.25,rim-.23,r+.88,rim-.47,r+.88,.12,r+.75,-.49,r+.19,-.88,0,-.88);
    }

    void fixed(LabMesh m){
        mesh=m;
        mesh.object(-1,0,0,0);
        block(0x2c4244,0,-430,49,2140,45,1444);
        for(int k=0;k<10;k++)
            wood((k&1)==0?0x9c7758:0xbb8e64,0,-410,-600+143*k,2130,9,143);
        back();
        cabinet(-342,false);cabinet(462,true);
        decor();crock();hob();ovens();
        for(int i=0;i<3;i++){
            mesh.object(i,X[i],Y[i],Z[i]);
            if(i<2)board(i==1);else bowl();
        }
    }
    boolean parcels;
    int sheetAt=-1;
    org.gastronomica.CookingMedium film;
    org.gastronomica.PanSheet.Reading sheet;
    org.gastronomica.FlowLayer.Reading flow;
    void live(LabMesh m,Observation[] readings,CellularSlab.Reading tin,int[] targets){
        mesh=m;
        for(int slot=0;slot<5;slot++){
            mesh.object(slot,X[slot],Y[slot],Z[slot]);
            if(slot==3&&flow!=null)FlowSurface.draw(mesh,flow,parcels);
            else if(slot==sheetAt&&sheet!=null){
                if(!parcels)IngredientSurface.layer(mesh,film);
                SheetDisplay.draw(mesh,sheet,parcels);
            }else if(readings[slot]!=null)IngredientSurface.draw(mesh,slot,readings[slot],true);
        }
        if(tin!=null){
            mesh.object(5,X[5],Y[5],Z[5]);
            double radius=Session.TIN_RADIUS_MM;
            for(var layer:tin.layers())
                mesh.side(radius,1000*layer.lowM(),1000*layer.highM(),0xe8c896,SOLID,false);
            mesh.disc(radius,1000*tin.layers().getLast().highM(),0xe8c896,SOLID,false,.96);
        }
        // These are switch indicators. They encode the command, never a calculated hot surface.
        mesh.object(3,X[3],0,Z[3]);
        if(targets[3]>20)mesh.lathe(0xff884c,FLAT,false,144,10,150,10);
        mesh.object(4,X[4],0,Z[4]);
        sky(targets[4]>20?0xffb359:0x5c6b6c,0,22,205,77,12,4);
        mesh.object(5,X[5],0,Z[5]);
        sky(tin!=null&&targets[5]>20?0xffb359:0x5c6b6c,0,10,107,37,8,4);
    }

    private static int mix(int p,int q,double t){
        t=clamp(t,0,1);
        int c=0;
        for(int k=0;k<24;k+=8)c|=(int)round(((p>>k)&255)*(1-t)+((q>>k)&255)*t)<<k;
        return c;
    }

    private void board(boolean wood){
        int base=wood?0xa76c3e:0x566469;
        mesh.box(0,-13,0,316,21,215,7,0,base,wood?WOOD:METAL);
        mesh.box(0,-2.6,0,316,5.2,215,2.5,0,wood?0xcc925d:0x67797b,wood?WOOD:MATTE);
        for(int s:new int[]{-1,1}){
            mesh.box(0,.07,s*98,296,.14,1.4,.05,0,wood?0x835836:0x465157,MATTE);
            mesh.box(s*148,.07,0,1.4,.14,197,.05,0,wood?0x825635:0x465157,MATTE);
        }
        if(wood){
            for(int i=-4;i<=4;i++)
                mesh.box(0,-13,22*i,316.2,11,19,2,0,(i&1)==0?0xdb9d63:0xa76b37,WOOD);
        }else{
            for(int x:new int[]{-126,126})for(int z:new int[]{-75,75})
                mesh.box(x,-25,z,24,5,21,2,0,0x182327,MATTE);
        }
    }
    private void bowl(){
        int steel=0xafb9be;
        mesh.disc(77,0,0x557983,CERAMIC,false,.56);
        mesh.lathe(0x81a9b1,CERAMIC,false,
            77,0, 83,1, 90,4, 96,10, 101,18, 105,28, 109,42, 111,55,
            112,65,113,66,116,66,116,61,114,43,109,22,100,4,94,-3,82,-6,68,-7,0,-7);
        mesh.lathe(steel,METAL,false,112,64,112.6,66.5,113.5,67.4,116,67.6,117,66.2,117.2,63,116,61);
    }
    private void pan(){
        // Lab's 278 mm skillet profile and angled handle. Mount and feet are visual references.
        int iron=0x34393c, steel=0xb1b6b9;
        // FlowLayer's horizontal numerical support extends to 106 mm.
        // Preserve the former profile for all other kitchen experiments.
        double floor=flow!=null?106:99,turn=flow!=null?108:105;
        mesh.disc(floor,0,0x505558,MATTE,false,.67);
        mesh.lathe(iron,MATTE,false,
            floor,0,turn,.03,111,.5,116,1.9,120,4.8,123,9.5,126,17,130,28,133.5,36,
            134.7,38.5,135.4,39.2,136.5,39.45,137.8,39.3,138.8,38.7,139.2,37.6,
            138.6,35.3,135,26,128,7,125,0,121,-4.8,115,-8.6,110,-9,0,-9);
        mesh.lathe(steel,METAL,false,134.6,38.6,135.4,39.35,136.5,39.6,137.8,39.45,138.8,38.85,139.2,37.6);
        double a=.54;
        mesh.box(147*cos(a),23,-147*sin(a),39,18,39,6,a,iron,MATTE);
        mesh.box(171*cos(a),29,-171*sin(a),32,21,27,7,a,steel,METAL);
        mesh.box(236*cos(a),32,-236*sin(a),128,27,35,12,a,0x69402c,WOOD);
        for(double b:new double[]{181,292})
            mesh.box(b*cos(a),32,-b*sin(a),8,27.5,36,3,a,steel,METAL);
        for(int s:new int[]{-1,1})
            mesh.box(127*cos(a)+12*s*sin(a),22,12*s*cos(a)-127*sin(a),5,9,9,2,a,steel,METAL);
    }
    private void oven(){
        int steel=0x96a6ad;
        for(int j=-9;j<=9;j++)mesh.box(17*j,-10,0,4,4,252,1.9,0,steel,METAL);
        for(int s:new int[]{-1,1}){
            mesh.box(0,-13,s*126,328,7,7,3,0,steel,METAL);
            mesh.box(s*164,-11,0,7,7,259,3,0,steel,METAL);
        }
        mesh.box(0,-4,0,284,8,214,3,0,0x47535b,MATTE);
        for(int s:new int[]{-1,1}){
            mesh.box(0,6,s*105,286,15,6,2,0,0x69787c,METAL);
            mesh.box(s*140,6,0,6,15,210,2,0,0x69787c,METAL);
        }
    }
}
