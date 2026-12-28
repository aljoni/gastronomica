import java.util.Locale;

/** First accepted crossing, fixed 20-mm centre aperture. No interpolated scientific state. */
final class CompareV {
    record Reading(Coupled x,double before) {}
    static Reading cross(String name,int r,double dt){
        Coupled c=new Coupled(name,r,dt);
        double before=c.centre();
        while(c.time()<Coupled.REST && c.firstMatch<0){
            before=c.centre();c.advance();
            if(c.time()%60==0)c.balance();
        }
        c.balance();
        if(!(before<70&&c.centre()>=70&&c.firstMatch==c.time()))throw new AssertionError("crossing");
        return new Reading(c,before);
    }
    static void compare(int r,double dt){
        Reading a=cross("fast",r,dt),b=cross("slow",r,dt);
        Coupled p=a.x,q=b.x;
        double[] l1=new double[2],diff=new double[2];
        double grad=0;
        for(int i=0;i<p.n;i++){
            grad+=Math.abs(p.t[i]-q.t[i]);
            for(int s=0;s<2;s++){
                double change=(p.ret[s][i]+p.mob[s][i]-q.ret[s][i]-q.mob[s][i])*RunV.scale(s);
                l1[s]+=Math.abs(change);diff[s]+=change;
            }
        }
        for(int s=0;s<2;s++){
            double err=diff[s]+p.caught(s)-q.caught(s);
            for(int i=p.n;i<p.N;i++)err+=RunV.scale(s)*(p.mob[s][i]-q.mob[s][i]);
            if(Math.abs(err)>1e-8)throw new AssertionError("mass accounting at crossing");
        }
        for(Reading result:new Reading[]{a,b}){
            Coupled c=result.x;
            System.out.println(RunV.summary(c)+","+result.before+","+l1[0]+","+l1[1]+","+diff[0]+","+diff[1]+","+grad/p.n);
        }
    }
    public static void main(String[] args){
        Locale.setDefault(Locale.ROOT);
        System.out.println(RunV.HEADER+",previous_centre_C,water_L1_g,lipid_L1_g,water_signed_g,lipid_signed_g,mean_abs_T_gap_K");
        for(double dt:new double[]{4,2,1,.5})compare(1,dt);
        for(int r=2;r<=3;r++)compare(r,.5);
    }
}
