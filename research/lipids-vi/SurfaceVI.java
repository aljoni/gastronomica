package org.gastronomica;

import java.util.Locale;

/**
 * Separate synthetic porous coupon under warm air, isolated from the affine specimen.
 * Water can exchange between interior and film. The surface and interior share a
 * temperature through a finite support. Partial return to the cup carries sensible heat.
 */
public final class SurfaceVI {
    // kg per provenance channel: original substrate water, supplied water, supplied oil.
    static final double[] CP={Thermal.WATER_CP,Thermal.WATER_CP,2010};
    static final class Node {
        final double[] m=new double[3];
        final double fixture;
        double h;
        Node(double fixture){this.fixture=fixture;}
        double cap(){return fixture+CP[0]*(m[0]+m[1])+CP[2]*m[2];}
        double water(){return m[0]+m[1];}
        double mass(){return water()+m[2];}
        double t(){return h/cap();}
        void transfer(Node dst,double share){
            if(!(share>=0&&share<=1))throw new ArithmeticException("transfer");
            if(share==0||mass()==0)return;
            double temp=t();
            for(int k=0;k<3;k++){
                double amount=share*m[k],q=CP[k]*temp*amount;
                m[k]-=amount;dst.m[k]+=amount;h-=q;dst.h+=q;
            }
        }
    }
    final Node plate=new Node(40),tool=new Node(4),cup=new Node(15);
    final double[] interior={.008,0},vapor={0,0},charge={.0082,.012,.004};
    final double h0;
    double qAir,qVap,maxMass,maxHeat,runoff,poured;
    int visits;
    SurfaceVI(){
        plate.m[0]=.0002;cup.m[1]=.012;cup.m[2]=.004;
        plate.h=plate.cap()*50;tool.h=tool.cap()*50;cup.h=cup.cap()*50;
        // All interior sensible heat is included via separate equivalent capacity,
        // equilibrated immediately before and after deposition.
        h0=plate.h+tool.h+cup.h+50*CP[0]*inner();
    }
    double inner(){return interior[0]+interior[1];}
    double totalCapacity(){return plate.cap()+CP[0]*inner();}
    double h(){return plate.h+inner()*CP[0]*plate.t();}
    void setH(double value){plate.h=plate.cap()*value/totalCapacity();}
    void drain(){
        if(plate.mass()>.0012){
            runoff+=plate.mass()-.0012;
            plate.transfer(cup,1-.0012/plate.mass());
        }
    }
    void apply(){
        visits++;
        cup.transfer(tool,.1);
        poured+=.8*tool.mass();
        double internal=inner()*CP[0]*plate.t();
        tool.transfer(plate,.8);
        setH(plate.h+internal);
        drain();
    }
    void evolve(double dt,double rate,double humidity,double exchange,double area){
        // Two reservoirs approach equal loading per unit water capacity, exactly over dt.
        double total=plate.water()+inner();
        double amount=(total/11-plate.water())*(-Math.expm1(-rate*dt));
        double[] src=amount>=0?interior:plate.m;
        double available=src[0]+src[1],sensible=h();
        if(Math.abs(amount)>available)throw new ArithmeticException("dry source");
        if(amount!=0)for(int k=0;k<2;k++){
            double x=amount*src[k]/available;
            plate.m[k]+=x; interior[k]-=x;
        }
        setH(sensible);drain();
        double c=totalCapacity(),temp=plate.t();
        double q=c*(55-temp)*(-Math.expm1(-14*area*dt/c));
        setH(h()+q);qAir+=q;
        // Pure-water exposed fraction hypothesis. Excess atmospheric vapour needs a condensation law.
        double w=plate.water(),a=area*Math.min(1,w/.0005),t=plate.t();
        if(w==0||exchange==0)return;
        double delta=Thermal.saturationPa(t)-humidity*Thermal.saturationPa(55);
        if(delta<0)throw new ArithmeticException("condensation unsupported");
        double dm=Math.min(w,dt*exchange*a*delta);
        double e=h()-dm*(CP[0]*t+Thermal.latentHeatJPerKg(t));
        if(!(e>0))throw new ArithmeticException("outside liquid range");
        for(int k=0;k<2;k++){
            double x=dm==w?plate.m[k]:dm*(plate.m[k]/w);
            plate.m[k]-=x; vapor[k]+=x;
        }
        qVap+=dm*(CP[0]*t+Thermal.latentHeatJPerKg(t));setH(e);
    }
    void check(){
        for(int k=0;k<3;k++){
            double m=plate.m[k]+tool.m[k]+cup.m[k]+(k<2?interior[k]+vapor[k]:0);
            maxMass=Math.max(maxMass,Math.abs(m-charge[k]));
            if(!(plate.m[k]>=0&&tool.m[k]>=0&&cup.m[k]>=0&&(k==2||interior[k]>=0&&vapor[k]>=0)))
                throw new ArithmeticException("stock");
        }
        maxHeat=Math.max(maxHeat,Math.abs(h()+tool.h+cup.h+qVap-h0-qAir));
        if(!(maxMass<1e-12&&maxHeat<1e-7&&plate.t()>0&&plate.t()<100))throw new ArithmeticException("closure");
    }
    static void study(double dt,double rate,double humidity,double coeff,double area,boolean pour){
        SurfaceVI a=new SurfaceVI();
        int steps=(int)(600/dt);
        for(int j=0;j<steps;j++){
            if(pour&&(j*dt==60||j*dt==180||j*dt==300))a.apply();
            a.evolve(dt,rate,humidity,coeff,area);a.check();
        }
        if((rate==0 && a.inner()!=.008)||(coeff==0&&(a.vapor[0]!=0||a.vapor[1]!=0)))throw new AssertionError();
        System.out.println(dt+","+rate+","+humidity+","+coeff+","+area+","+a.visits+","+a.plate.t()+","+a.plate.water()+","+a.plate.m[2]+","+a.inner()+","+a.interior[1]+","+a.vapor[0]+","+a.vapor[1]+","+a.tool.mass()+","+a.cup.mass()+","+a.runoff+","+a.poured+","+a.qAir+","+a.qVap+","+a.maxMass+","+a.maxHeat);
    }
    public static void main(String[] args){
        Locale.setDefault(Locale.ROOT);
        // Independent closed-form controls for source-free heating and inter-compartment relaxation.
        SurfaceVI f=new SurfaceVI();
        f.evolve(60,0,0,0,.004);
        if(Math.abs(f.plate.t()-(55-5*Math.exp(-14*.004*60/(40+.0082*4180))))>1e-11)throw new AssertionError("heat");
        f=new SurfaceVI();f.evolve(60,1./90,0,0,0);f.check();
        if(Math.abs(f.plate.water()-(.0082/11+(.0002-.0082/11)*Math.exp(-60./90)))>1e-14)throw new AssertionError("exchange");
        f=new SurfaceVI();f.evolve(20,0,0,1e-6,.004);f.check();
        if(f.plate.water()!=0||f.vapor[0]!=.0002)throw new AssertionError("depletion");
        try{new SurfaceVI().evolve(1,0,1,2e-8,.004);throw new AssertionError("condensation");}
        catch(ArithmeticException e){if(!e.getMessage().contains("condensation"))throw e;}
        System.out.println("dt_s,rate_s_inv,RH,k_kg_m2sPa,area_m2,visits,T_C,film_water_kg,film_oil_kg,internal_water_kg,internal_applied_kg,vap_native_kg,vap_applied_kg,tool_kg,cup_kg,runoff_kg,poured_kg,air_J,vap_J,max_kg,max_J");
        for(double dt:new double[]{2,1,.5,.25,.125})
            for(double rate:new double[]{0,1./90})for(double rh:new double[]{.1,.4})
                for(double k:new double[]{0,2e-8})for(double a:new double[]{.002,.004})
                    for(boolean b:new boolean[]{false,true})study(dt,rate,rh,k,a,b);
    }
}
