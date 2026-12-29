package org.gastronomica.research;

import java.util.Arrays;
import java.io.PrintWriter;
import java.util.List;
import java.util.ArrayList;
import org.gastronomica.TiltingFilm;
import org.gastronomica.TiltingFilm.Fluid;

/** Public experiment recipe. Used verbatim by independent clients. */
public final class Strip {
    private Strip(){}
    public static final String ID="inversion/1";
    public static final double LENGTH=.12, WIDTH=.03, HEIGHT=.001, PLATE=16;
    public static final int END=120;
    public record Plan(int cells,double degrees,int turn,double startC,double supportC,
                       double contact,double safety,String law) {
        public Plan {
            if(cells<2 || cells%2!=0 || turn<1 || turn>END+1 || !(Math.abs(degrees)<=.6)
               || !(safety>0 && safety<=.95) || !(contact>=0 && contact<=100))
                throw new IllegalArgumentException("Check strip inputs");
            var f=material(law);
            f.viscosity(startC);
            f.viscosity(supportC);
        }
        public TiltingFilm init(){
            double[] h=new double[cells],temp=new double[cells];
            Arrays.fill(h,HEIGHT); Arrays.fill(temp,startC);
            return new TiltingFilm(material(law),LENGTH,WIDTH,h,temp,supportC,PLATE,contact);
        }
    }
    public static Fluid material(String law){
        return switch(law){
            case "primary" -> new Fluid(916.4,2179,.162,30,50,.041671,.021416);
            case "fixed" -> new Fluid(916.4,2179,.162,30,50,.028772,.028772);
            case "second" -> new Fluid(916.4,2179,.162,30,40,.021,.0142);
            case "cold" -> new Fluid(928.71,2179,.162,6,40,.0522,.0142);
            default -> throw new IllegalArgumentException("unknown law");
        };
    }
    public record Cell(double depthMM,double tempC,double leftMG,double rightMG,double fluxMGs){}
    public record Frame(double degrees,TiltingFilm.Budget ledger,List<Cell> cells) {
        public double leftGrams(){
            double g=0;
            for(int i=0;i<cells.size()/2;i++){
                Cell c=cells.get(i);
                g+=(c.leftMG+c.rightMG)/1000;
            }
            return g;
        }
    }
    public static List<Frame> record(Plan p){
        var film=p.init();
        var result=new ArrayList<Frame>();
        for(int s=0;s<=END;s++){
            film.advanceTo(s,1,p.safety);
            double tilt=s<p.turn?p.degrees:-p.degrees;
            if(s==0 || s==p.turn)film.tilt(tilt);
            var cells=new ArrayList<Cell>(p.cells);
            for(int i=0;i<p.cells;i++) cells.add(new Cell(1000*film.depth(i),film.temperature(i),
                    1e6*film.originA(i),1e6*film.originB(i),1e6*film.flux(i)));
            result.add(new Frame(tilt,film.budget(),List.copyOf(cells)));
        }
        return List.copyOf(result);
    }

    public static void csv(PrintWriter w,List<Frame> frames){
        w.println("s,cell,angle_deg,h_mm,T_C,left_mg,right_mg,flux_mg_s,plate_C,liquid_J,potential_J,work_J,loss_J,residual_J,steps");
        for(var f:frames){
            var b=f.ledger;
            int i=0;
            for(var c:f.cells)w.println(b.timeS()+","+(i++)+","+f.degrees+","+c.depthMM+","+c.tempC+","+
                c.leftMG+","+c.rightMG+","+c.fluxMGs+","+b.plateC()+","+b.liquidJ()+","+b.potentialJ()+","+
                b.workJ()+","+b.dissipatedJ()+","+b.residualJ()+","+b.steps());
        }
        if(w.checkError())throw new IllegalStateException("incomplete export");
    }
}
