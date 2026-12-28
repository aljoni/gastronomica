package org.gastronomica.studio;

import java.nio.file.*;
import java.util.List;
import org.gastronomica.CookingMedium;

/** Two operator observations, frozen independently of future constitutive upgrades. */
public final class LipidCheck {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Path p=Files.createDirectory(Path.of(args[0]));
        for(String key:List.of("butter","chicken")){
            for(boolean hotFirst:List.of(false,true)){
                var s=new Session();
                if(hotFirst)s.heat(3,90);
                s.add(3,key,20,30);
                if(!hotFirst)s.heat(3,90);
                var a=p.resolve(key+"-"+hotFirst+".gstudio");
                var b=p.resolve(key+"-"+hotFirst+"-after.gstudio");
                s.save(a);s.export(p.resolve(key+"-"+hotFirst+".tsv"));
                var before=s.account();
                for(var trial:List.of(s,Session.load(a))){
                    for(int dt:new int[]{1,10}){
                        try{trial.advance(dt);throw new AssertionError(key+" guard lost");}
                        catch(IllegalArgumentException guard){
                            check(guard.getMessage().equals("No bulk lipid fusion enthalpy in this zone"));
                        }
                        check(trial.seconds()==0 && trial.account().equals(before));trial.verify();
                    }
                }
                s.save(b);check(Files.mismatch(a,b)==-1);
                System.out.println("PASS "+key+" 20 g 30 C on 90 C boundary, heatFirst="+hotFirst+" 1/10 s rollback and restored rejection");
            }
        }
        // This independent Core specimen is a different formulation. Never convert a kitchen automatically.
        var m=CookingMedium.butter(.020,30);
        var ini=m;
        for(int i=0;i<=1200;i++){
            if(i%200==0){
                double latent=(m.liquidFatKg()-ini.liquidFatKg())*m.charge().fusionJPerKg();
                System.out.printf(java.util.Locale.ROOT,
                    "Core proxy only %.1f s %.6f C %.9f g solid %.9f g liquid %.9f g released %.6f J fusion %.4g J residual%n",
                    m.seconds(),m.temperatureC(),1e3*m.solidFatKg(),1e3*m.liquidFatKg(),1e3*m.filmFatKg(),latent,m.residualJ());
            }
            check(Math.abs(m.residualJ())<1e-6&&Math.abs(m.residualKg())<1e-12);
            check(Math.abs(m.solidFatKg()+m.liquidFatKg()-ini.fatKg())<1e-12);
            if(i==600)check(m.equals(CookingMedium.restore(m.save())));
            if(i<1200)m=m.advance(.05,90,20,0);
        }
        check(m.liquidFatKg()>ini.liquidFatKg());
    }
}
