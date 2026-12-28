package org.gastronomica.studio;

import org.gastronomica.*;
import static java.lang.Math.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.studio.SheetDisplay.*;
import org.gastronomica.studio.MaterialSurface.Point;

/** Detached observation in, display geometry in millimetres out. See Ingredients.md.
 * Never consults a catalogue name, the event order or a clock. */
final class IngredientSurface {
    private IngredientSurface(){}
    enum Form { POOL, TISSUE, LOBE, BLOCK, MOUND, PORTION }
    static final LevelSurface BOWL=new LevelSurface(
        new double[]{.077,.083,.090,.096,.101,.105,.109,.111,.112},
        new double[]{0,.001,.004,.010,.018,.028,.042,.055,.065});
    static final LevelSurface PAN=new LevelSurface(
        new double[]{.099,.105,.111,.116,.120,.123,.126,.130,.1335,.1347},
        new double[]{0,.00003,.0005,.0019,.0048,.0095,.017,.028,.036,.0385});
    static Form form(Observation a) {
        double m=a.massKg(),f=a.kg(FAT)/m,p=a.kg(PROTEIN)/m;
        if(a.iceKg()>0||f>.65&&a.liquidFatKg()<m*.60)return Form.BLOCK;
        if(p>.15&&a.particleSizeM()>=.005&&a.moisture()>.35)return Form.TISSUE;
        if(f>.22&&p>.12&&a.particleSizeM()<.001)return Form.LOBE;
        if(a.moisture()<.25&&a.kg(STARCH)>m*.25)return Form.MOUND;
        if(a.moisture()>.55||a.liquidFatKg()>.75*m)return Form.POOL;
        return Form.PORTION;
    }
    static LevelSurface.Fill level(int slot,Observation a){
        if(slot!=2&&slot!=3||a.massKg()<=0||form(a)!=Form.POOL)return null;
        var dish=slot==2?BOWL:PAN;
        return a.volumeM3()>dish.capacityM3()?null:dish.fill(a.volumeM3());
    }
    static String note(int slot,Observation a){
        if(a==null||a.massKg()<=0)return "Bulk shapes are illustrative. Tin resolves depth.";
        var fill=level(slot,a);
        if(fill!=null)return Look.fmt("Level fill   ·   %.3f mm deep   ·   %.1f mm radius   /   Assumes a wetted floor. No resolved flow.",1000*fill.depthM(),1000*fill.radiusM());
        if(form(a)==Form.TISSUE)return "Bulk tissue   /   Illustrative marbling and cut. Fat distribution is unresolved.";
        if(form(a)==Form.POOL&&(slot==2||slot==3))return "Above display capacity   /   Portion marker only. No overflow solver.";
        return "Illustrative portion   /   One bulk composition. No resolved internal boundaries.";
    }
    // Optical proxy. Effective mm⁻¹ extinction over a constant reference backing.
    static int wet(int backing,double mm,double moisture,double protein,double fat,double set,double gel,double brown){
        double opaque=1-pow(1-sat(max(set,gel)),1.75);
        double pigment=sat(min(fat/.095,protein/.10));
        int raw=blend(0xe2d9b8,0xff9f12,pigment);
        int cooked=blend(0xfff6e8,0xffe285,pigment);
        int dye=blend(blend(raw,cooked,opaque),0x5d2913,sat(brown));
        double extinction=.025+max(0,1-moisture)*.48+.50*pigment+2.35*opaque;
        return blend(backing,dye,-expm1(-mm*extinction));
    }
    static void draw(LabMesh mesh,int slot,Observation a,boolean metal){
        double m=a.massKg(),volume=a.volumeM3()*1e9;
        if(m<=0||volume<=0)return;
        double f=a.kg(FAT)/m,p=a.kg(PROTEIN)/m,set=a.texture().coagulated(),gel=a.texture().gelatinized();
        double brown=a.sensory().browning(),limit=slot==2?75:slot==3?97:92;
        var form=form(a);
        double r=min(limit,cbrt(volume/(PI*.43))),h=volume/(PI*r*r);
        int finish=16+glaze(a.moisture(),set,gel);
        if(form==Form.TISSUE){
            tissue(mesh,a,limit,volume,f);
            return;
        }
        if(form==Form.BLOCK){
            double w=min(limit*1.5,cbrt(volume*2.5));
            double d=.72*w,b=volume/(w*d);
            mesh.box(0,.5*b,0,w,b,d,min(3,min(b,d)*.12),-.20,
                a.iceKg()>0?0xc6e1e7:blend(0xffe398,0x926037,brown),33);
            return;
        }
        if(form==Form.POOL) {
            var fill=level(slot,a);
            if(fill!=null){
                r=metal?fill.radiusM()*1000:limit;
                h=metal?fill.depthM()*1000:volume/(PI*r*r);
            }
            int ground=slot==2?0x537e86:0x393939;
            int color=wet(ground,h,a.moisture(),p,f,set,gel,brown);
            if(a.liquidFatKg()>.75*m){
                color=blend(ground,0xffc84c,.24+.62*(-expm1(-.45*h)));finish=44;
            } else if(a.moisture()>.99){
                color=blend(ground,0x8bb9ce,.14+.4*(-expm1(-.04*h)));finish=45;
            } else if(a.kg(LACTOSE)>.02*m&&p<.06)color=blend(0xeee7d3,0xb87938,brown);
            // A full wet radius is a hydrostatic comparison, not a simulated contact patch.
            if(fill==null || !metal)mesh.side(r,0,h,color,finish,false);
            mesh.disc(r,h,color,finish,false,.88);
            return;
        }
        if(form==Form.MOUND){
            mesh.lathe(0xe5d8b7,29,false,0,3*h,r,0);return;
        }
        int c=form==Form.LOBE ? wet(0x603211,2*h,a.moisture(),p,f,set,gel,brown):blend(0xe8c38a,0x814122,brown);
        // Illustrative oblate cap. No membrane or separate regions in bulk mode.
        double[] profile=new double[50];
        for(int i=0;i<=24;i++){
            double t=PI*i/48;
            profile[2*i]=r*sin(t);
            profile[2*i+1]=1.5*h*cos(t);
        }
        mesh.lathe(c,finish,false,profile);
    }
    static void layer(LabMesh mesh,CookingMedium film){
        if(film==null)return;
        double r=1000*sqrt(film.filmAreaM2()/PI);
        // A footprint marker. The bath uses preferential overlap, not a solved contact map.
        mesh.disc(r,.012,0xb88b38,44,false,.87);
    }

    // Generic tissue cut. Curved boundary and vein pattern are optical hypotheses.
    // No subgrid partition, local heating, exudation or melting is inferred.
    private static void tissue(LabMesh mesh,Observation a,double limit,double volume,double fat){
        double r=min(limit,cbrt(volume/1.05));
        int n=112;
        double[] x=new double[n+1],z=new double[n+1];
        double area=0;
        for(int j=0;j<=n;j++){
            double t=2*PI*j/n,b=1/(pow(pow(abs(cos(t)),2.9)+pow(abs(sin(t)),2.9),1/2.9));
            double q=.84*r*b*(1+.06*sin(3*t)+.045*cos(5*t));
            x[j]=q*cos(t);z[j]=q*.68*sin(t);
            if(j>0)area+=(x[j-1]*z[j]-x[j]*z[j-1])*.5;
        }
        double h=volume/area;
        double p=sat((fat/917)/(fat/917+(1-fat)/1060));
        double loss=sat(a.texture().denatured());
        int flesh=blend(blend(0x922827,0x987259,loss),0x502113,a.sensory().browning());
        int light=blend(0xffdfb5,0xe1bc7a,sat(a.liquidFatKg()/a.massKg()*4));
        Point[] prev=new Point[n+1];
        int style=16+glaze(a.moisture(),loss,0);
        for(int ring=0;ring<=50;ring++){
            double u=min(1,ring/48.);
            Point[] row=new Point[n+1];
            for(int j=0;j<=n;j++){
                double X=x[j]*u,Z=z[j]*u;
                double crest=ring<=47?1:ring==48?.95:ring==49?.86:0;
                double edge=ring<47?0:ring==47?.16:ring==48?.60:1;
                double ridge=sin(.205*X+.17*Z+.72*sin(Z*.21)+.38*cos(X*.32));
                double vein=abs(ridge)*(.82+.28*sin(.11*X-.21*Z));
                double grain=.5+.5*sin(.96*Z-.35*X+.42*sin(X*.14));
                double seam=sat((1.48*p+.012-vein)*10)*sat(p*28);
                double outer=sat(.05+1.9*cos(2*PI*j/n+.41));
                double cap=sat((u-1+p*.9)*38)*outer;
                int dye=blend(blend(flesh,0x611421,.21*grain),light,max(cap,seam));
                row[j]=new Point(X,crest*h,Z,edge*x[j]/r,1-edge,edge*z[j]/(.68*r),dye,style);
                if(j>0&&ring>0){
                    if(ring>1)mesh.surface(prev[j-1],prev[j],row[j-1]);
                    mesh.surface(row[j-1],prev[j],row[j]);
                }
            }
            prev=row;
        }
    }
}
