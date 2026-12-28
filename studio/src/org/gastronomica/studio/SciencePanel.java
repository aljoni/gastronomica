package org.gastronomica.studio;

import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.gastronomica.CellularSlab;
import org.gastronomica.FlowLayer;
import org.gastronomica.Observation;
import org.gastronomica.PanSheet;

import static java.lang.Math.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.studio.Look.*;

/**
 * Opaque model diagnostics. A physical sample and a display-plane cut are
 * independent. The brush never advances, mutates or interpolates a Session.
 */
final class SciencePanel {
    private static final double W=252,H=300;
    private static final int AX=126,AY=128,SPAN=145;
    private static final Color EMPTY=c(0x242f34),DARK=c(0x10171a);
    private static final Color[] TEMP=palette(0x4559af,0x429fd9,0x51c6bc,0xe2df86,0xf6a253,0xdf573d,0xffd3cc);
    private static final Color[] WATER=palette(0x533762,0x4f78ae,0x38babd,0x9eead9,0xe5ffed);
    private static final Color[] GOLD=palette(0x4c417d,0x8369a6,0xc0758d,0xe6a467,0xffec9a);
    private static final Color[] DEPTH=palette(0x444475,0x5c89b7,0x79d5be,0xbdf29e,0xffeca9);

    private static Color[] palette(int... stops){
        var colors=new Color[256];
        for(int i=0;i<colors.length;i++){
            double t=i*(stops.length-1.)/255;
            int k=min((int)t,stops.length-2),rgb=0;
            for(int shift=0;shift<=16;shift+=8){
                int lo=(stops[k]>>shift)&255,hi=(stops[k+1]>>shift)&255;
                rgb|=(int)round(lo+(hi-lo)*(t-k))<<shift;
            }
            colors[i]=c(rgb);
        }
        return colors;
    }
    private record Scale(String label,String unit,double high,Color[] palette){
        Color ink(double v){return Double.isFinite(v)?palette[(int)round(255*clamp(v/high,0.,1.))]:EMPTY;}
        String format(double v){return Double.isFinite(v)?fmt("%.2f %s",v,unit):"—";}
    }
    private static final Scale HEAT=new Scale("Temperature","°C",150,TEMP);
    static int temperatureRgb(double c){return HEAT.ink(c).getRGB()&0xffffff;}
    private final Graphics2D g;
    private final Session state;
    private final String source,mode,note;
    private final double slice,px,pz;
    private final boolean probe;
    private final Scale scale;
    private SciencePanel(Graphics2D g,Session s,List<String> a,double slice){
        this.g=g;state=s;mode=a.get(0);source=a.get(6);note=a.get(7);this.slice=clamp(slice,0.,1.);
        px=Double.parseDouble(a.get(8));pz=Double.parseDouble(a.get(9));probe=Boolean.parseBoolean(a.get(10));
        scale=switch(mode){
            case "Moisture" -> new Scale(source.equals("Tin")?"Water / condensed mass":"Water by mass","%",100,WATER);
            case "Composition" -> new Scale(switch(source){
                case "Flow" -> "Emulsion by mass";
                case "Tin" -> "Protein / condensed mass";
                default -> "Lipid by mass";
            },"%",100,GOLD);
            case "Setting" -> new Scale(switch(source){
                case "Tin" -> "Structural support index";
                case "Flow" -> "Matrix setting";
                default -> "Protein coagulation";
            },"%",100,GOLD);
            case "Flow" -> new Scale("Local layer depth","mm",12,DEPTH);
            default -> HEAT;
        };
    }
    static void draw(Graphics2D brush,int width,int height,Session s,Score.Cue cue,double slice){
        if(width<1||height<1)return;
        Graphics2D g=quality(brush);
        try{
            g.clipRect(0,0,width,height);g.setComposite(AlphaComposite.Src);
            g.setColor(DARK);g.fillRect(0,0,width,height);g.setComposite(AlphaComposite.SrcOver);
            double factor=min(width/W,height/H);
            g.translate((width-W*factor)/2,(height-H*factor)/2);g.scale(factor,factor);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            new SciencePanel(g,s,cue.args(),slice).paint();
        }finally{g.dispose();}
    }
    private void text(String value,int x,int y,int width,int size,boolean bold,Color ink){
        g.setFont(font(size,bold));g.setColor(ink);g.drawString(fit(g,value,width),x,y);
    }
    private void align(String value,int x,int y,int width,int size,Color ink){
        g.setColor(ink);g.setFont(font(size,true));
        String s=fit(g,value,width);
        g.drawString(s,x-g.getFontMetrics().stringWidth(s),y);
    }
    private void sub(String s){text(s,11,50,231,10,false,SUB);}
    private void rule(int y){g.setColor(GRID);g.setStroke(new BasicStroke(.75f));g.drawLine(11,y,241,y);}
    private void stat(String key,String value,int y){
        text(key,11,y,126,11,false,SUB);align(value,241,y,103,11,INK);
    }
    private void footer(String one,String two){
        text(one,11,253,231,11,true,INK);text(two,11,269,231,10,false,SUB);
    }
    private void unknown(String why){
        sub("No compatible field on this tick");
        text("Unavailable",15,128,224,18,true,WARM);
        text(why,15,150,224,11,false,INK);
        footer("No inferred spatial values","Choose a compatible model and time.");
    }
    private void paint(){
        g.setColor(COOL);g.fillRect(0,0,252,2);
        text("MODEL    /    "+source.toUpperCase(java.util.Locale.ROOT),11,16,160,10,true,COOL);
        align(clock(state.seconds()),241,16,76,10,INK);
        String title=switch(mode){
            case "Energy" -> "Heat and energy";
            case "Evaporation" -> "Water transfer";
            case "Cutaway" -> source.equals("Flow")?"Thermal reveal":"Thermal section";
            case "Composition" -> source.equals("Bulk pan")?"Composition":scale.label;
            default -> scale.label;
        };
        text(title,10,36,232,16,true,INK);
        boolean ok=switch(source){
            case "Flow" -> state.flowing();
            case "Sheet" -> state.bed()!=null;
            case "Tin" -> state.slab()!=null;
            case "Bulk pan" -> state.panStation()!=3&&state.at(3)!=null;
            default -> false;
        };
        if(!ok)unknown("This source is absent or inactive.");
        else if(mode.equals("Energy")||mode.equals("Evaporation"))ledger(mode.equals("Energy"));
        else if(mode.equals("Flow")&&!source.equals("Flow"))unknown("Requires the Flow pan inventory.");
        else if(source.equals("Flow"))flow(state.flow());
        else if(source.equals("Tin"))tin(state.slab());
        else if(source.equals("Sheet"))sheet(state.bed());
        else if(mode.equals("Cutaway"))unknown("Bulk material has no spatial layers.");
        else bulk(state.at(3));
        rule(278);text(note.equals("-")?"Calculated state   /   Experimental":note,11,292,230,10,true,COOL);
    }
    private void legend(){
        int begin=12,end=240;
        var aa=g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        for(int i=begin;i<end;i++){
            g.setColor(scale.ink(scale.high*(i-begin)/(end-begin-1.)));g.fillRect(i,212,1,6);
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,aa);
        g.setFont(font(10,false));g.setColor(SUB);
        int steps=scale.high==150?3:4;
        for(int i=0;i<=steps;i++){
            double value=scale.high*i/(double)steps;
            String number=(int)value==value?Integer.toString((int)value):fmt("%.1f",value);
            String label=(i==0&&scale.high==150?"≤":"")+number+(i==steps?(scale.high==100?" %":"+ "+scale.unit):"");
            int w=g.getFontMetrics().stringWidth(label);
            g.drawString(label,clamp(begin+(end-begin)*i/steps-w/2,begin,end-w),232);
        }
    }
    private void pan(){
        g.setStroke(new BasicStroke(1f));
        g.setColor(EMPTY);g.fill(new Ellipse2D.Double(AX-SPAN*.5,AY-SPAN*.5,SPAN,SPAN));
        g.setColor(GRID);g.draw(new Ellipse2D.Double(AX-SPAN*.5,AY-SPAN*.5,SPAN,SPAN));
        text("+x",207,131,30,10,true,SUB);text("+z ↓",12,192,42,10,true,SUB);
    }
    private double value(FlowLayer.Cell c){
        if(c.massKg()<=0)return Double.NaN;
        return switch(mode){
            case "Moisture" -> 100*c.moisture();
            case "Composition" -> 100*c.emulsion();
            case "Setting" -> c.emulsion()>=1?Double.NaN:100*c.setting();
            case "Flow" -> 1000*c.depth();
            default -> c.temperatureC();
        };
    }
    private void flow(FlowLayer.Reading r){
        boolean reveal=mode.equals("Cutaway");
        sub(fmt("%d × %d  ·  %.2f mm cells  ·  depth averages",r.n(),r.n(),1000*r.dx()));
        pan();
        double u=SPAN/.212,d=r.dx()*u;
        double edge=AX+SPAN*(slice-.5);
        Graphics2D map=(Graphics2D)g.create();
        if(reveal)map.clip(new Rectangle2D.Double(0,0,edge,210));
        map.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        int i=(int)floor(.001*px/r.dx()+r.n()*.5),j=(int)floor(.001*pz/r.dx()+r.n()*.5);
        var picked=i<0||j<0||i>=r.n()||j>=r.n()?null:r.cells().get(j*r.n()+i);
        for(var c:r.cells()){
            if(c.massKg()<=0)continue;
            map.setColor(scale.ink(value(c)));
            map.fill(new Rectangle2D.Double(AX+c.x()*u-d*.5,AY+c.z()*u-d*.5,d,d));
        }
        map.dispose();
        if(reveal){
            g.setColor(INK);g.setStroke(new BasicStroke(1));g.draw(new Line2D.Double(edge,56,edge,201));
        }
        if(probe&&picked!=null&&(!reveal||px<=212*slice-106)){
            double x=AX+picked.x()*u,z=AY+picked.z()*u;
            var ring=new Ellipse2D.Double(x-4,z-4,8,8);
            g.setStroke(new BasicStroke(3));g.setColor(BG);g.draw(ring);
            g.setStroke(new BasicStroke(1.25f));g.setColor(Color.WHITE);g.draw(ring);
        }
        legend();
        String one=probe?fmt("(%+.1f, %+.1f) mm    %s",px,pz,picked==null?"—":scale.format(value(picked))):
                fmt("%.2f g total    ·    %.2f g emulsion",1000*r.kg(),1000*r.emulsionKg());
        footer(one,switch(mode){
            case "Cutaway" -> "2D reveal only   ·   no depth profile";
            case "Flow" -> fmt("Depth only   ·   %d cells touched in last s",r.touched());
            case "Temperature" -> fmt("Heat capacity weighted mean   %.2f °C",r.meanC());
            case "Setting" -> fmt("Matrix setting   %.2f%%   ·   no curd model",100*r.setting());
            case "Composition" -> fmt("Retained emulsion   %.3f g",1000*r.emulsionKg());
            default -> "Wet basis    ·    dark cells have no value";
        });
    }

    /** Chord through the fixed circular footprint, with physical depth unchanged. */
    static double chord(double fraction,double radius){
        double off=(clamp(fraction,0.,1.)*2-1)*radius;
        return 2*sqrt(max(0,radius*radius-off*off));
    }
    private double value(CellularSlab.Layer layer){
        double condensed=layer.dryKg()+layer.waterKg();
        return switch(mode){
            case "Moisture" -> 100*layer.waterKg()/condensed;
            case "Composition" -> 100*layer.proteinKg()/condensed;
            case "Setting" -> 100*layer.support();
            default -> layer.c();
        };
    }
    private void tin(CellularSlab.Reading tin){
        boolean moving=mode.equals("Cutaway");
        double f=moving?slice:.5,r=Session.TIN_RADIUS_MM,rim=Session.TIN_RIM_MM;
        double width=chord(f,r),off=(2*f-1)*r;
        var layers=tin.layers();double height=layers.getLast().highM()*1000;
        sub(fmt("%d layers  ·  1D column, uniform laterally",layers.size()));
        // Locator in plan. The lower section uses equal horizontal and vertical scales.
        double cx=32,cy=79,xscale=20/r;
        var disk=new Ellipse2D.Double(cx-20,cy-20,40,40);
        g.setColor(EMPTY);g.fill(disk);g.setStroke(new BasicStroke(1f));g.setColor(SUB);g.draw(disk);
        g.setColor(WARM);g.setStroke(new BasicStroke(2,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER));
        g.draw(new Line2D.Double(cx-width*xscale/2,cy+off*xscale,cx+width*xscale/2,cy+off*xscale));
        text(fmt("z %+.1f   ·   chord %.1f mm",off,width),62,75,178,10,true,INK);
        text(fmt("Layer stack  %.2f mm   ·   1:1",height),62,91,178,10,false,SUB);
        int base=198;double u=90/max(rim,height);
        double left=AX-width*u/2,right=AX+width*u/2;
        g.setColor(GRID);g.setStroke(new BasicStroke(.7f));
        for(int i=0;i<=3;i++){
            double y=base-i*10*u;
            g.draw(new Line2D.Double(32,y,220,y));
            text(""+(i*10),12,(int)round(y+3),18,9,false,SUB);
        }
        text("mm",224,112,25,9,true,SUB);
        if(width>0){
            double yTop=base-rim*u;
            var aa=g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
            for(var layer:layers){
                double top=base-layer.highM()*1000*u,bottom=base-layer.lowM()*1000*u;
                g.setColor(scale.ink(value(layer)));
                g.fill(new Rectangle2D.Double(left,top,width*u,bottom-top));
            }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,aa);
            g.setStroke(new BasicStroke(1.4f));
            g.setColor(SUB);
            var shape=new Path2D.Double();shape.moveTo(left,yTop);shape.lineTo(left,base);
            shape.lineTo(right,base);shape.lineTo(right,yTop);g.draw(shape);
        }else text("Tangent   ·   zero section width",43,154,182,11,true,INK);
        legend();
        footer("Base   "+scale.format(value(layers.getFirst()))+"     Top   "+scale.format(value(layers.getLast())),
                fmt("Tin metal   %.2f °C    ·    Ø %.0f mm",tin.tinC(),r*2));
    }
    private double value(PanSheet.Cell c){
        return switch(mode){
            case "Moisture" -> 100*c.moisture();
            case "Composition" -> 100*c.fat();
            case "Setting" -> c.protein()>0?100*c.coagulated():Double.NaN;
            default -> c.temperatureC();
        };
    }
    // Intersect the numerical hexagonal column with a horizontal line in plan.
    private static double[] segment(double[] xs,double[] zs,double z){
        double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
        for(int i=0;i<6;i++){
            int j=(i+1)%6;
            if((zs[i]<=z)==(zs[j]<=z))continue;
            double x=xs[i]+(xs[j]-xs[i])*(z-zs[i])/(zs[j]-zs[i]);
            lo=min(lo,x);hi=max(hi,x);
        }
        return new double[]{lo,hi};
    }
    private void sheet(PanSheet.Reading r){
        boolean cut=mode.equals("Cutaway");
        var ordered=new ArrayList<>(r.parcels());
        ordered.sort(Comparator.comparingDouble(p->p.depth()+p.gap()));
        double h=ordered.getLast().depth()+ordered.getLast().gap();
        double u=cut?204/.212:SPAN/.212,v=min(8*u,118/max(h,1e-9)),z=.212*(slice-.5);
        sub(cut?fmt("z  %+.1f mm    ·    vertical scale %.2f×",z*1000,v/u):
                "Upper cells    ·    numerical footprints");
        if(!cut)pan();
        else{
            g.setColor(GRID);g.setStroke(new BasicStroke(1));g.drawLine(23,188,229,188);
            text("−106 mm",23,202,73,10,false,SUB);align("+106 mm",229,202,73,10,SUB);
        }
        int n=0;
        for(var p:ordered){
            double[] xs=new double[6],zs=new double[6];var path=new Path2D.Double();
            for(int i=0;i<6;i++){
                double angle=p.angle()+PI/6+i*PI/3;
                xs[i]=p.x()+p.pitch()/sqrt(3)*cos(angle);zs[i]=p.z()+p.pitch()/sqrt(3)*sin(angle);
                if(i==0)path.moveTo(AX+u*xs[i],AY+u*zs[i]);else path.lineTo(AX+u*xs[i],AY+u*zs[i]);
            }
            if(cut){
                var e=segment(xs,zs,z);if(!(e[1]>e[0]))continue;n++;
                double base=188-p.gap()*v;
                for(var c:p.cells()){
                    base-=c.thickness()*v;
                    g.setColor(scale.ink(value(c)));
                    g.fill(new Rectangle2D.Double(AX+u*e[0],base,u*(e[1]-e[0]),c.thickness()*v));
                }
            }else{
                path.closePath();
                g.setColor(scale.ink(value(p.cells().getLast())));g.fill(path);
                g.setColor(BG);g.setStroke(new BasicStroke(.45f));g.draw(path);
            }
        }
        if(cut&&n==0)text("No parcels on this plane",56,121,178,11,true,INK);
        legend();
        footer(cut?fmt("%d of %d parcels intersected",n,ordered.size()):fmt("%d parcels    ·    %.2f g",ordered.size(),r.massKg()*1000),
                Session.SLOTS.get(state.panStation())+"    ·    upper overlaps drawn last");
    }
    private void bulk(Observation o){
        if(o.massKg()<=0){unknown("No remaining pan material.");return;}
        sub("One bulk state   ·   no spatial profile");
        if(mode.equals("Composition")){
            int i=0;
            var list=o.compositionKg().entrySet().stream().filter(e->e.getValue()>0)
                    .sorted((a,b)->Double.compare(b.getValue(),a.getValue())).toList();
            double shown=0;
            for(var e:list){
                if(i>=6)break;
                stat(e.getKey().name(),fmt("%.4f g",1000*e.getValue()),81+i*21);i++;shown+=e.getValue();
            }
            if(i<list.size())stat("Other pools",fmt("%.4f g",(o.massKg()-shown)*1000),81+i*21);
            rule(226);
        }else{
            double v=switch(mode){
                case "Temperature"->o.temperatureC();
                case "Moisture"->100*o.moisture();
                default->o.kg(PROTEIN)>0?100*o.texture().coagulated():Double.NaN;
            };
            text(scale.format(v),12,128,226,33,true,INK);
            if(Double.isFinite(v)){
                int x=12+(int)round(227*clamp(v/scale.high(),0.,1.));
                g.setColor(INK);g.fillPolygon(new int[]{x-4,x,x+4},new int[]{205,211,205},3);
            }
            if(!Double.isFinite(v))text("Protein unavailable",12,153,214,11,false,SUB);
            legend();
        }
        footer(fmt("%.3f g in pan",1000*o.massKg()),"Calculated bulk properties");
    }
    private void ledger(boolean energy){
        var total=state.account();
        if(energy){
            sub("Whole kitchen   ·   totals in joules");
            stat("Material input",joules(total.inputJ()),78);
            stat("Boundary",joules(total.boundaryJ()),99);
            stat("Electrical",joules(total.electricJ()),120);
            stat("Conversion",joules(total.conversionJ()),141);
            stat("Exported (out)",joules(total.exportedJ()),162);
            stat("Stored",joules(total.storedJ()),183);rule(194);
            stat("Residual",fmt("%+.3e J",total.energyErrorJ()),213);
            footer("All stations and inventories","Signed terms   ·   no local flux field");
            return;
        }
        if(source.equals("Tin")){
            var a=state.slab().balance();sub("Tin   ·   cumulative reservoir transfers");
            stat("Evaporated",mass(a.evaporatedKg()),82);stat("Condensed",mass(a.condensedKg()),107);
            stat("Vapour out",mass(a.outVaporKg()),132);stat("Vapour in",mass(a.inVaporKg()),157);
            rule(174);stat("Net vapour out",mass(a.outVaporKg()-a.inVaporKg()),195);
            footer("Phase change and venting","Includes both directions of transfer");
        }else if(source.equals("Flow")){
            var a=state.flowBudget();sub("Pan   ·   cumulative since projection");
            stat("Matrix loss",mass(a.matrixWaterLossKg()),85);stat("Emulsion loss",mass(a.dispersedWaterLossKg()),115);
            rule(135);stat("Water lost",mass(a.matrixWaterLossKg()+a.dispersedWaterLossKg()),163);
            stat("Vapour energy",joules(a.vaporJ()),193);
            footer("Two finite inventories","No resolved evaporation map");
        }else{
            var a=state.at(source.equals("Sheet")?state.panStation():3);
            sub("Batch   ·   cumulative portion ledger");
            stat("Retained water",mass(a.kg(org.gastronomica.Component.WATER)),98);
            stat("Evaporated",mass(a.ledger().evaporatedKg()),131);
            stat("Vapour energy",joules(a.ledger().vaporEnthalpyJ()),164);
            footer("Batch totals","Excludes any separate oil film");
        }
    }
    private static String mass(double kg){return fmt("%.4f g",1000*kg);}
    private static String joules(double joules){return fmt("%+.3f J",joules);}
}
