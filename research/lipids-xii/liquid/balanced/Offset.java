package org.gastronomica.research;

import org.gastronomica.FreeLiquid;
import java.util.Locale;

/** Counterexample to enforcing a symmetric outcome in the diagnostic build. */
public final class Offset {
    private Offset() {}
    public static void main(String[] args){
        FreeLiquid l=new FreeLiquid(6,true);
        FreeLiquid r=new FreeLiquid(6,true);
        l.shiftInitially(-.005);r.shiftInitially(.005);
        for(int i=0;i<12;i++){
            double step=.18*(i+1)/36-.18*i/36;
            l.advance(step,0);r.advance(step,0);
        }
        double a=l.ledger().centreY(),b=r.ledger().centreY();
        System.out.printf(Locale.ROOT,"0.06 s displaced pair y = %.12g and %.12g m%n",a,b);
        if(!(a<.029 && b>.031 && Math.abs(a+b-.06)<1e-11 &&
                Math.abs(l.ledger().centreZ()-r.ledger().centreZ())<1e-11))
            throw new AssertionError("An offset must remain visible and reflect correctly.");
    }
}
