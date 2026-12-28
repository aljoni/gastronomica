package org.gastronomica.studio;

import org.gastronomica.PanSheet.*;
import static java.lang.Math.*;

/** Diagnostic geometry, units mm. Raw columns and plan colours. Natural view delegates to MaterialSurface. */
final class SheetDisplay {
    private SheetDisplay(){}
    static int blend(int a,int b,double t){
        int c=0;
        for(int i=0;i<=16;i+=8)c|=(int)round((a>>i&255)*(1-t)+(b>>i&255)*t)<<i;
        return c;
    }
    static double sat(double v){return max(0,min(1,v));}
    // Adapted from stir/film/Coating.metal. Warm tint is optical, not a measured pigment.
    static int tint(double protein,double fat,double set,double gel,double brown){
        double warm=sat(min(fat/.087,protein/.105));
        int raw=blend(0xc6ac85,0xec961b,warm);
        int opaque=blend(0xf2ddbc,0xffde78,warm);
        return blend(blend(raw,opaque,sat(max(set,gel))),0x693318,sat(brown));
    }
    static int color(Cell v,int field){
        if(field==0)return tint(v.protein(),v.fat(),v.coagulated(),v.gelatinized(),v.brown());
        if((field==3&&v.protein()<=0)||(field==4&&v.starch()<=0))return 0x717777;
        double f=sat(switch(field){
            case 1->v.temperatureC()/160;
            case 2->v.moisture();
            case 3->v.coagulated();
            case 4->v.gelatinized();
            default->v.brown();
        });
        return scale(f);
    }
    static int scale(double f){
        return f<.5?blend(0x483875,0x1daba4,2*f):blend(0x1daba4,0xffdb80,2*f-1);
    }
    static int glaze(double moisture,double set,double gel){
        return 12+(int)round(15*sat((moisture-.22)/.55)*(1-.54*sat(max(set,gel))));
    }
    static void draw(LabMesh mesh,Reading sheet,boolean parcels){
        if(parcels)draw(mesh,sheet);
        else MaterialSurface.draw(mesh,sheet);
    }
    static void draw(LabMesh mesh,Reading sheet){
        for(var p:sheet.parcels()){
            double y=p.gap()*1000;
            for(int i=0;i<p.cells().size();i++){
                var c=p.cells().get(i);
                double upper=y+c.thickness()*1000;
                mesh.column(p.x()*1000,p.z()*1000,p.pitch()*1000/sqrt(3),p.angle(),y,upper,
                    color(c,0),glaze(c.moisture(),c.coagulated(),c.gelatinized()),i==p.cells().size()-1);
                y=upper;
            }
        }
    }
}
