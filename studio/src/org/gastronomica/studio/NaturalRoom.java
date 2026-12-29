package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import org.gastronomica.Component;
import org.gastronomica.Observation;

import static java.lang.Math.*;
import static org.gastronomica.studio.LabMesh.*;

/**
 * Full-size galley. Millimetres, Y up from worktop, +Z towards the open front.
 * Only live() represents food. Architecture, light fittings and equipment are illustrative.
 */
final class NaturalRoom {
    static final int[] X={-668,0,668,-668,0,668};
    static final int[] Z={800,800,800,-700,-700,-700};
    static final int[] Y={28,24,7,18,54,24};
    private static final int STONE=7, GLASS=8, TILE=9, CLOTH=10, LUMINOUS=11;
    private static final int OAK=0xbb8053, WALNUT=0x885234, DEEP=0x273e40, BRASS=0xc99458,
        IVORY=0xe9dfc7, GRAPHITE=0x29373d, STEEL=0xb4bebe, SAND=0xe0d5bd, IVY=0x355a56;
    private LabMesh mesh;
    double tinCutZ=Double.NaN; // local mm. A finite value enables a diagnostic section.

    private void block(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,2,0,color,MATTE);
    }
    private void trim(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,4,0,color,METAL);
    }
    private void wood(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,4,0,color,WOOD);
    }
    private void glow(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,.4,0,color,LUMINOUS);
    }
    private void glass(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,2,0,color,GLASS);
    }
    private void cloth(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,2,0,color,CLOTH);
    }
    private void stone(int color,double x,double y,double z,double w,double h,double d){
        mesh.box(x,y,z,w,h,d,2.5,0,color,STONE);
    }

    private void architecture(){
        // Leave the front and ceiling off. A framed side opening lets the upper-left key in.
        int plaster=0xdad3bd,edge=0x364744;
        int[] boards={0xad8059,0xb1845c,0xb48b65,0xa77b55,0xaf8159};
        for(int j=0;j<30;j++)
            mesh.box(0,-914,-915+170*j,3900,28,169.9,.75,0,boards[(j*3)%5],WOOD);
        block(plaster,1944,491,1100,88,2782,4200);
        block(0xc3bca6,1890,-822,1100,22,156,4200);
        block(plaster,-1944,-405,1100,88,990,4200);
        block(plaster,-1944,990,-875,88,1800,250);
        block(plaster,-1944,1790,1225,88,280,3950);
        for(int j=0;j<=4;j++)
            block(edge,-1911,870,-750+987*j,44,1560,34);
        for(int y:new int[]{106,1170,1634})
            block(edge,-1911,y,1225,46,34,3950);
        wood(0xae815b,-1886,85,1225,150,26,3950);
        block(0xd6cebc,-1888,-822,1100,24,156,4200);
        // Back wall wraps an actual reveal. Frosted luminous glazing stands in for exteriors.
        block(plaster,-763,495,-1055,2276,2790,110);
        block(plaster,1813,495,-1055,176,2790,110);
        block(plaster,1050,-370,-1055,1350,1060,110);
        block(plaster,1050,1575,-1055,1350,630,110);
        glow(0xe2f2f1,1050,710,-1044,1348,1098,8);
        for(int j=0;j<=3;j++){
            int x=375+j*450;
            block(edge,x,710,-1015,j==0||j==3?41:28,1106,55);
            trim(0x849390,x+10,710,-984,3,1097,5);
        }
        for(int y:new int[]{167,931,1250})block(edge,1050,y,-1011,1386,29,52);
        stone(0xe5dbca,1050,155,-975,1424,30,197);

        // Offset, softly bevelled glazed tile rows. Grout and wood are optical materials.
        int[] glazed={0x99b1a5,0xa1b7a9,0x96afa6,0x9bb5aa,0x95b1a7,0x9eb3a8};
        for(int j=0;j<9;j++){
            int limit=j<2?1900:355;
            for(int x=-1900-(j%2)*118;x<limit;x+=236){
                int a=max(-1900,x),b=min(x+236,limit);
                if(b-a<6)continue;
                int color=glazed[Math.floorMod((x+1910)/10+3*j,glazed.length)];
                mesh.box((a+b)*.5,36+j*72,-992,b-a-2.4,69.4,15,1.5,0,color,TILE);
            }
        }
        // Keep grout visible below the sill and the approach to the side return finished.
        for(int j=2;j<9;j++)mesh.box(1820,36+j*72,-992,156,69.4,15,1.5,0,0x96aea4,TILE);
    }

    private void pull(double x,double y,double z,double span){
        for(int s:new int[]{-1,1})trim(BRASS,x+s*span*.38,y,z+16,13,15,32);
        trim(BRASS,x,y,z+33,span,13,13);
    }
    private void cabinetry(int count,double pitch,double z,boolean island){
        double width=count*pitch;
        int face=island?IVY:0x956244;
        block(0x162527,0,-841,z,width-96,118,480);
        if(island)block(0x202c2b,0,-413,z-5,width,756,541);
        else{
            // Keep the sink bowl clear of the cabinet carcass.
            block(0x202c2b,0,-498,z-5,width,585,541);
            block(0x202c2b,-411,-119,z-5,width-822,170,541);
            block(0x202c2b,1810,-119,z-5,123,170,541);
        }
        for(int j=0;j<count;j++){
            double x=(j-(count-1)/2.)*pitch;
            for(int k=0;k<3;k++){
                double y=k==0?-128:k==1?-355:-638;
                double h=k==0?170:279;
                if(island){
                    block(face,x,y,z+271,pitch-4,h,21);
                    for(int s:new int[]{-1,1}){
                        block(0x3b635e,x+s*(pitch/2-23),y,z+285,41,h,9);
                        block(0x3b635e,x,y+s*(h/2-20),z+285,pitch-86,39,9);
                    }
                }else wood(face,x,y,z+273,pitch-4,h,24);
                pull(x,y+h/2-49,z+285,168);
            }
        }
        for(int s:new int[]{-1,1}){
            if(island)block(face,s*(width/2+7),-414,z,16,755,553);
            else wood(WALNUT,s*(width/2+7),-414,z,16,755,553);
        }
        if(island){
            // Continuous oiled oak block.
            wood(0xae7145,0,-20,z,2220,40,600);
        }else{
            // Cut the sink opening out at the far right of the limestone counter.
            stone(SAND,-413,-18,z,2974,36,600);
            stone(SAND,1813,-18,z,174,36,600);
            stone(SAND,1400,-18,z-238,652,36,124);
            stone(SAND,1400,-18,z+242,652,36,116);
        }
    }
    private void wallCabinets(){
        // Shaker doors and an integrated hood above the selected hob.
        wood(0x70432e,-1140,1100,-836,1510,955,307);
        for(int i=0;i<4;i++){
            int x=-1704+i*376;
            wood(0xa36a45,x,1100,-670,372,937,25);
            for(int j:new int[]{-1,1}){
                wood(0xb77b50,x+j*161,1100,-654,49,935,9);
                wood(0xb77b50,x,1100+j*443,-654,273,49,9);
            }
            trim(BRASS,x+(i%2==0?130:-130),703,-642,16,62,19);
        }
        wood(WALNUT,-1140,611,-831,1519,25,317);
        glow(0xffdfad,-1420,596,-763,847,7,15);
        trim(0x888d88,-698,597,-793,588,33,380);
        glass(0x263335,-698,596,-600,586,27,7);
        glow(0xffe7b9,-698,578,-640,514,6,15);

        // A floating, wall-fixed pair of shelves beside the oven.
        for(int y:new int[]{443,824}){
            wood(OAK,-7,y,-862,662,31,231);
            for(int sign:new int[]{-1,1}){
                trim(0x64442d,sign*259,y-70,-974,21,131,17);
                trim(0x765032,sign*259,y-23,-867,21,13,201);
            }
        }
        for(int k=0;k<3;k++){
            int h=117+(k%3)*38;
            int[] tint={0xad5c44,0xe6d8bf,0x3e706e};
            mesh.object(-1,-183+172*k,459,-854);
            mesh.lathe(tint[k],CERAMIC,false,0,h,46,h,59,h-12,60,h-18,60,6,55,0,0,0);
            mesh.lathe(0x965f3b,WOOD,false,0,h+16,52,h+16,56,h+10,56,h,0,h);
        }
        for(int k=0;k<4;k++){
            mesh.object(-1,-115,840+k*18,-859);
            mesh.lathe(IVORY,CERAMIC,false,0,8,68,8,91,24,97,26,96,20,66,0,0,0);
        }
        mesh.object(-1,0,0,0);
    }

    private void sink(){
        int metal=0x758383;
        trim(metal,1400,-192,-696,652,15,360);
        for(int sign:new int[]{-1,1}){
            trim(metal,1400+321*sign,-95,-696,12,190,362);
            trim(metal,1400,-95,-696+175*sign,652,190,13);
            trim(STEEL,1400+327*sign,1,-696,23,6,378);
            trim(STEEL,1400,1,-696+181*sign,663,6,18);
        }
        mesh.object(-1,1380,-183,-674);
        mesh.disc(35,0,0x1d282c,MATTE,false,.95);
        mesh.object(-1,1400,0,-906);
        mesh.lathe(0x899598,METAL,false,0,358,15,358,16,60,24,51,24,4,32,4,32,0,0,0);
        trim(STEEL,0,350,92,32,33,213);
        trim(STEEL,0,325,183,32,50,31);
        trim(STEEL,53,44,0,82,15,19);
        mesh.object(-1,0,0,0);
    }

    private void decor(){
        // A ceramic herb planter, storage crock and tea towel serve only as room landmarks.
        mesh.object(-1,912,0,-808);
        mesh.lathe(0xb56043,CERAMIC,false,67,128,72,131,78,127,78,110,72,108,55,0,0,0);
        mesh.lathe(0xe6a273,CERAMIC,false,72,103,70,92);
        mesh.disc(69,114,0x573225,MATTE,false,.83);
        mesh.object(-1,912,110,-808);
        int[] tint={0x6c9439,0x96af50,0x3f6a35,0x7aa944,0x9abc53,0x519146,0x396833};
        for(int j=0;j<31;j++)mesh.leaf(2.39996*j,131-3.4*j,54+5.8*j,26+(j%4)*4,tint[j%7]);
        mesh.object(-1,0,0,0);
        // Fold the striped linen over the island between drawer pulls.
        int linen=0xeee3c7;
        cloth(linen,-458,5,1015,150,10,185);
        cloth(linen,-458,-109,1106,150,225,11);
        for(int s:new int[]{-1,1})for(int j=0;j<2;j++){
            double x=-458+s*(51+11*j);
            cloth(0x8a4839,x,10,1015,5,1.5,184);
            cloth(0x8a4839,x,-109,1112,5,225,1.5);
        }
        for(int j=0;j<2;j++)cloth(0xa96347,-458,-187-11*j,1112,149,4,1.5);
        // Upright boards are visual storage only.
        mesh.box(-1452,211,-950,316,422,25,12,-.075,0x99603a,WOOD);
        mesh.box(-1358,160,-892,225,320,19,9,.15,0xc6945a,WOOD);
        mesh.object(-1,-1590,0,-783);
        mesh.lathe(0x57716c,CERAMIC,false,0,317,28,317,28,232,56,201,63,189,63,7,56,0,0,0);
        mesh.lathe(0xb68154,WOOD,false,0,331,24,331,24,317);
        mesh.object(-1,0,0,0);
    }

    private void crock(){
        mesh.object(-1,-1117,0,-813);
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


    // Per-view replacement, installed before building the immutable room. Null in all legacy rooms.
    java.util.function.Consumer<LabMesh> experiment;
    private void hob(){
        mesh.object(3,X[3],0,Z[3]);
        // Brushed steel rim and smoked glass, double track and control bank.
        trim(0x898f91,0,3,0,551,6,455);
        glass(0x131c22,0,6,0,546,6,450);
        mesh.lathe(0x879194,MATTE,false,153,9.6,154.7,9.6);
        mesh.lathe(0x677575,MATTE,false,163,9.6,164.5,9.6);
        for(int i=0;i<3;i++){
            mesh.object(3,X[3]-213,9,Z[3]+(i-1)*70);
            mesh.lathe(STEEL,METAL,false,0,24,18,24,20,21,20,4,22,1,22,0,0,0);
            block(GRAPHITE,0,24,-8,3,1.5,12);
            mesh.lathe(0x7e8e90,MATTE,false,26,.44,27.7,.44);
        }
        mesh.object(3,X[3],Y[3],Z[3]);
        if(experiment==null)pan();
        else{
            // The top of the glass is at 9 mm. Illustrative 1 mm support for a 4 mm base.
            mesh.object(3,X[3],0,Z[3]);
            mesh.lathe(0x1c2024,MATTE,false,0,10,99,10,99,9);
        }
    }

    private void ovens(){
        // A compact countertop cutaway. Front glass, top and upper sides are omitted.
        mesh.object(4,X[4],0,Z[4]);
        trim(0x737c7e,0,18,0,512,36,450);
        block(0x222a2f,0,35,0,498,7,426);
        block(0x263437,0,164,-202,512,265,41);
        block(0x161e21,0,165,-179,439,222,13);
        for(int j=0;j<7;j++)trim(0x707777,0,94+j*23,-170,271,7,12);
        for(int k:new int[]{-1,1}){
            trim(0x747e7f,k*238,165,-178,36,272,91);
            block(0x343e42,k*238,68,38,36,73,340);
            trim(STEEL,k*238,105,38,39,6,346);
            trim(0x858b89,k*238,55,215,34,101,22);
            trim(STEEL,k*194,21,228,27,25,22);
            for(int l=0;l<2;l++)trim(STEEL,k*219,45+l*31,6,8,6,314);
            glow(0xffd78b,k*192,167,-169,9,148,8);
        }
        trim(STEEL,0,301,-175,512,13,99);
        glass(0x152023,0,20,226,343,31,6);
        trim(STEEL,0,3,225,494,6,6);
        mesh.object(4,X[4],Y[4],Z[4]);
        oven();
        // Independent tin exposure. The neutral base is a display support.
        mesh.object(5,X[5],0,Z[5]);
        block(0x343d42,0,10,0,223,20,201);
        trim(STEEL,0,20,0,221,6,200);
        mesh.disc(82,23.25,0x738181,METAL,false,.8);
        mesh.lathe(0x415050,MATTE,false,73,23.5,75,23.5);
        for(int sign:new int[]{-1,1})trim(0xb2b9b7,sign*85,10,100,17,10,11);
        if(Double.isFinite(tinCutZ))return; // draw only the sectioned vessel in live()
        mesh.object(5,X[5],Y[5],Z[5]);
        mesh.disc(Session.TIN_RADIUS_MM,0,STEEL,METAL,false,.73);
        var profile=java.util.Arrays.copyOf(TIN_WALL,TIN_WALL.length+2);
        profile[profile.length-1]=TIN_WALL[TIN_WALL.length-1];
        mesh.lathe(STEEL,METAL,false,profile);
    }

    // Existing illustrative metal profile from the inner floor to the underside.
    private static final double[] TIN_WALL=tinWall();
    private static double[] tinWall(){
        double r=Session.TIN_RADIUS_MM,h=Session.TIN_RIM_MM;
        return new double[]{r,0,r,h-.1,r+.08,h+.32,r+.38,h+.49,r+.91,h+.48,
            r+1.25,h+.22,r+1.25,h-.23,r+.88,h-.47,r+.88,.12,r+.75,-.49,r+.19,-.88};
    }
    /** Display-only chord through the actual 1D model revolved about the tin axis. */
    static void sectionTin(LabMesh mesh,CellularSlab.Reading tin,double z){
        double r=Session.TIN_RADIUS_MM;
        if(!(abs(z)<=r))throw new IllegalArgumentException("Section outside tin");
        final int end=TIN_WALL.length-2;
        mesh.sectionLathe(z,STEEL,METAL,TIN_WALL);
        mesh.sectionDisc(TIN_WALL[end],TIN_WALL[end+1],z,STEEL,METAL,false,1);
        // Fill the metal cross-section without covering the food. The lip
        // (profile points 1–7) and lower wall (0, 7–10) have separate fans.
        double[] xs=new double[TIN_WALL.length/2],ys=new double[xs.length];
        for(int i=0;i<xs.length;i++){
            double rad=TIN_WALL[i*2];
            xs[i]=sqrt(max(0,rad*rad-z*z));ys[i]=TIN_WALL[i*2+1];
        }
        for(int side:new int[]{-1,1}){
            for(int i=3;i<xs.length;i++){
                int anchor=i<=7?1:0;
                mesh.front(side*xs[anchor],ys[anchor],side*xs[i-1],ys[i-1],side*xs[i],ys[i],z,STEEL,METAL);
            }
            mesh.front(side*xs[0],ys[0],side*xs[1],ys[1],side*xs[7],ys[7],z,STEEL,METAL);
        }
        double baseX=xs[xs.length-1],baseY=ys[ys.length-1],x=xs[0];
        mesh.front(-x,0,x,0,baseX,baseY,z,STEEL,METAL);
        mesh.front(-x,0,-baseX,baseY,baseX,baseY,z,STEEL,METAL);
        if(z<=-r)return;
        if(tin==null){mesh.sectionDisc(r,0,z,STEEL,METAL,true,.73);return;}
        for(var layer:tin.layers()){
            double lo=layer.lowM()*1000,hi=layer.highM()*1000;
            mesh.sectionLathe(z,0xe8c896,SOLID,r,hi,r,lo);
            int color=SciencePanel.temperatureRgb(layer.c());
            if(x>0){
                mesh.front(-x,lo,x,lo,x,hi,z,color,FLAT);
                mesh.front(-x,lo,x,hi,-x,hi,z,color,FLAT);
            }
        }
        mesh.sectionDisc(r,1000*tin.layers().getLast().highM(),z,0xe8c896,SOLID,true,.96);
    }

    void fixed(LabMesh m){
        mesh=m;
        mesh.object(-1,0,0,0);
        architecture();cabinetry(6,624,-700,false);cabinetry(4,542,800,true);
        wallCabinets();sink();decor();crock();hob();ovens();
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
        if(experiment!=null){
            mesh.object(3,X[3],14,Z[3]);
            experiment.accept(mesh);
            return;
        }
        for(int slot=0;slot<5;slot++){
            mesh.object(slot,X[slot],Y[slot],Z[slot]);
            if(slot==3&&flow!=null)FlowSurface.draw(mesh,flow,parcels);
            else if(slot==sheetAt&&sheet!=null){
                if(!parcels)IngredientSurface.layer(mesh,film);
                SheetDisplay.draw(mesh,sheet,parcels);
            }else if(readings[slot]!=null)IngredientSurface.draw(mesh,slot,readings[slot],true);
        }
        if(Double.isFinite(tinCutZ)){
            mesh.object(5,X[5],Y[5],Z[5]);
            sectionTin(mesh,tin,tinCutZ);
        }else if(tin!=null){
            mesh.object(5,X[5],Y[5],Z[5]);
            double radius=Session.TIN_RADIUS_MM;
            for(var layer:tin.layers())
                mesh.side(radius,1000*layer.lowM(),1000*layer.highM(),0xe8c896,SOLID,false);
            mesh.disc(radius,1000*tin.layers().getLast().highM(),0xe8c896,SOLID,false,.96);
        }
        // These are switch indicators. They encode the command, never a calculated hot surface.
        mesh.object(3,X[3],0,Z[3]);
        if(targets[3]>20)mesh.lathe(0xff884c,LUMINOUS,false,144,9.8,150,9.8);
        mesh.object(4,X[4],0,Z[4]);
        if(targets[4]>20)glow(0xffb359,0,22,230,77,6,3);
        mesh.object(5,X[5],0,Z[5]);
        if(tin!=null&&targets[5]>20)glow(0xffb359,0,10,101,37,6,3);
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
