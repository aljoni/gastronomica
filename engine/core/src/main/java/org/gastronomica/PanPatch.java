package org.gastronomica;

import static java.lang.StrictMath.*;

/**
 * Centre the XV 60 mm square on the metal disk. Each row holds the fraction
 * of one complete 2 mm square in each floor annulus. Apply its transpose
 * to joules. The floor remains axisymmetric even when the load is not.
 */
public final class PanPatch {
    private final double[][] weight;
    private final int rings;
    private static volatile PanPatch recent;
    /** The cache holds geometry only. */
    public static PanPatch of(int rings) {
        PanPatch v=recent;
        if(v==null || v.rings!=rings){v=new PanPatch(rings);recent=v;}
        return v;
    }
    private static double integral(double r,double x) {
        return .5*(x*sqrt((r-x)*(r+x))+r*r*asin(x/r));
    }
    // Quadrant symmetry. Dimensions in cell widths. No central cell straddles an axis.
    private static double area(int x,int y,double r) {
        if(r<=hypot(x,y))return 0;
        if(r>=hypot(x+1,y+1))return 1;
        double a=x,b=x+1;
        if(r>y+1)a=min(b,max(a,sqrt((r-y-1)*(r+y+1))));
        b=min(b,sqrt((r-y)*(r+y)));
        if(b<=a)return a-x;
        return a-x+integral(r,b)-integral(r,a)-y*(b-a);
    }
    private PanPatch(int count) {
        if(count<1 || count*225.*8>Runtime.getRuntime().maxMemory()*.15)
            throw new IllegalArgumentException("Check radial projection memory");
        rings=count;weight=new double[225][rings];
        for(int j=0;j<225;j++){
            double prev=0;
            for(int i=0;i<rings;i++){
                double f=area(j%15,j/15,(i+1)*50./rings);
                if(!(f>=prev && f<=1))throw new ArithmeticException("Nonmonotone overlap");
                weight[j][i]=f-prev;prev=f;
            }
            if(prev!=1)throw new ArithmeticException("Incomplete radial overlap");
        }
    }
    private double[] row(int i){return weight[(i%30>=15?i%30-15:14-i%30)+15*(i/30>=15?i/30-15:14-i/30)];}
    public double[] read(double[] c) {
        if(c.length!=rings)throw new IllegalArgumentException("Mismatched rings");
        double[] q=new double[900];
        for(int i=0;i<900;i++){
            double[] a=row(i);
            q[i]=c[0];
            for(int j=0;j<rings;j++)q[i]+=a[j]*(c[j]-c[0]);
        }
        return q;
    }
    public double[] watts(double[] debit,double dt){
        if(!(dt>0 && Double.isFinite(dt)) || debit.length!=900)throw new IllegalArgumentException("Check step and debits");
        double[] w=new double[rings];
        for(int i=0;i<900;i++)if(debit[i]!=0){
            double[] a=row(i);
            for(int j=0;j<rings;j++)w[j]+=a[j]*debit[i]/dt;
        }
        return w;
    }
}
