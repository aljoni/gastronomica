import org.gastronomica.cli.Ribbon;
public class Probe {
 public static void main(String[] args){
 System.out.println("eggG,gapMm,knead,halfS,stepS,hydration,gluten,moisture,lengthMm,trimG,peakStress,massErrKg,heatErrJ");
 for (double[] c:new double[][]{{150,1.1,.8,1.5,1},{150,1.1,.8,1.5,.5},{150,1.1,.8,1.5,.25},{150,1.1,0,1.5,1},{150,1.1,.8, .75,1},{150,1.1,.8,3,1},{130,1.1,.8,1.5,1},{170,1.1,.8,1.5,1},{150,.90,.8,1.5,1},{150,1.3,.8,1.5,1}}){
 try{
 var r=Ribbon.run(c[0],c[1],c[2],c[3],c[4]);
 var z=r.series().getLast();var o=z.food();double e=r.inputJ()-o.heatCapacityJPerK()*o.temperatureC();
 var t=r.trim().food();
 double m=t.massKg()+r.pieces().stream().mapToDouble(p->p.food().massKg()).sum()-(c[0]+300)/1000;
 if (!(Math.abs(e)<1e-8 && Math.abs(m)<1e-12))throw new AssertionError();
 for(double a:c)System.out.print(a+",");
 System.out.println(o.texture().hydration()+","+o.texture().gluten()+","+o.moisture()+","+z.lengthMm()+","+1000*t.massKg()+","+r.series().stream().mapToDouble(Ribbon.Sample::stress).max().getAsDouble()+","+m+","+e);
 }catch(IllegalArgumentException ex){if(c[1]!=1.3)throw ex;System.err.println("1.30 mm trial retained: "+ex);}
 }
 }
}
