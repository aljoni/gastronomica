// Three independently transported origin labels and specific enthalpy.
// Periodic plug motion in a manufactured thermal fixture. See README.
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <iomanip>
#include <iostream>
#include <limits>
#include <stdexcept>
#include <string>
#include <vector>

using namespace std;
using Tick=int64_t;
using Field=array<double,7>; // On passive return separate each tag, store sensible H.
using Layout=array<int,64>; // pitch in fine cells
using Values=array<double,9>; // mg of A,B,C, J, total liquid mg, liquid A,B,C mg, mean C
constexpr double total=512; // mg
constexpr double H0=6; // kJ/kg
constexpr double massLimit=5.12e-10; // mg
constexpr double heatLimit=2e-11; // J
void require(bool ok,const char* text){if(!ok)throw invalid_argument(text);}

struct Acc {
    double sum=0,correction=0;
    void add(double x){
        double v=sum+x;
        correction+=abs(sum)>=abs(x)?(sum-v)+x:(x-v)+sum;
        sum=v;
    }
    double value()const{return sum+correction;}
};

struct Cell {
    Tick l,h;
    Field q,slope;
};

double melted(double e){
    if(e<=14)return 0;
    if(e>=46)return 1;
    return (e-14)/32;
}

struct Budget {
    double partition=0, mass=0, heat=0, remap=0, remapJ=0,projectionMg=0,returnDrift=0;
    Tick updates=0, visits=0, merges=0, splits=0;
    int least=numeric_limits<int>::max(),most=0;
};

class Conveyor {
    string mode,scheme;
    int n,k,r;
    Tick u,period,shift;
    double power;
    Layout layout;
    vector<Cell> cells,work;
    Budget ledger;
    int step=0;
    bool separate=false,nested=false,raw=false;
    Tick guards=0;
    Field fixed{};
    int channels()const{return separate?7:4;}
    static double liquid(const Field& q){return q[4]+q[5]+q[6];}
    static double enthalpy(const Field& q){return q[3]+20*liquid(q);}
    void retain(){
        array<Acc,7> sums{};
        for(Cell& c:cells){
            double f=melted(c.q[3]);
            for(int i=0;i<3;i++){
                c.q[i+4]=c.q[i]*f;
                c.q[i]*=1-f;
            }
            c.q[3]-=20*f;
            for(int i=0;i<7;i++)sums[i].add(c.h*c.q[i]);
        }
        for(int i=0;i<7;i++)fixed[i]=total/period*sums[i].value();
        separate=true;
        check();
    }

    void grid(vector<Cell>& z,const Layout& p){
        z.clear();
        for(int j=0;j<64;j++){
            const Tick w=p[j]*u;
            const Tick edge=(j+1)*(period/64);
            require(n%(64*p[j])==0,"bad pitch");
            for(Tick x=j*(period/64);x<edge;x+=w)z.push_back({x,w,{},{}});
        }
    }
    void initialise(){
        layout.fill(1);
        grid(cells,layout);
        for(auto& c:cells){
            int j=c.l/(period/64);
            bool a=j>=11&&j<21,b=j>=33&&j<39;
            c.q={double(a),double(b),double(!a&&!b),H0};
        }
    }

    static Field parent(const Field& q){
        return {q[0]+q[4],q[1]+q[5],q[2]+q[6],q[3]};
    }
    static double grade(double a,double c,double b,double ratio){
        double s=(b-a)*ratio;
        double limit=min(max(a,b)-c,c-min(a,b));
        return limit<=0?0:copysign(min(limit,abs(s)),s);
    }
    void family(const Cell& a,Cell& c,const Cell& b,double ratio){
        Field lo=parent(a.q),hi=parent(b.q),q=parent(c.q);
        double factor=1;
        for(int j=0;j<3;j++){
            double d=(hi[j]-lo[j])*ratio;
            c.slope[j]=d;
            if(d!=0)factor=min(factor,abs(grade(lo[j],q[j],hi[j],ratio)/d));
        }
        if(!raw){
            // Inward rounding of one common slope coefficient, before any transfer.
            for(int j=0;j<3;j++)if(abs(c.slope[j]*factor)>q[j]){
                factor=nextafter(factor,0.0);
                ++guards;
            }
        }
        for(int j=0;j<3;j++){
            double s=c.slope[j]*factor;
            require(abs(s)<=q[j],"invalid family slope");
            // Subdivide the origin slope in proportion to each phase.
            // Add opposite limited slopes for the conditional liquid composition.
            double ratioSlope=q[j]>0?s/q[j]:0;
            double ds=ratioSlope*c.q[j],dl=ratioSlope*c.q[j+4];
            double room=min(c.q[j]-abs(ds),c.q[j+4]-abs(dl));
            require(room>=0,"no room for composition slope");
            double r=q[j]>0?c.q[j+4]/q[j]:0;
            double r0=lo[j]>0?a.q[j+4]/lo[j]:r,r1=hi[j]>0?b.q[j+4]/hi[j]:r;
            double extra=grade(r0,r,r1,ratio)*(q[j]-abs(s));
            double v=copysign(min(room,abs(extra)),extra);
            c.slope[j]=ds-v;
            c.slope[j+4]=dl+v;
        }
        c.slope[3]=grade(lo[3],q[3],hi[3],ratio);
    }
    void slopes(){
        const size_t m=cells.size();
        for(size_t i=0;i<m;i++){
            Cell& c=cells[i];
            if(scheme=="pc"){c.slope={};continue;}
            const Cell& a=cells[i==0?m-1:i-1];
            const Cell& b=cells[i+1==m?0:i+1];
            double ratio=double(c.h)/(a.h+2*c.h+b.h);
            if(nested&&separate){family(a,c,b,ratio);continue;}
            // One common compression of the three centred slopes protects partition.
            // The limiter is applied to proposed slopes, never to evolved states.
            double factor=1;
            for(int j=0;j<channels();j++){
                double s=(b.q[j]-a.q[j])*ratio;
                c.slope[j]=s;
                double local=1;
                if(s!=0){
                    double bound=min(max(a.q[j],b.q[j])-c.q[j],c.q[j]-min(a.q[j],b.q[j]));
                    if(bound<=0)local=0;
                    else if(bound<abs(s))local=bound/abs(s);
                }
                if(j!=3)factor=min(factor,local);
                else c.slope[j]*=local;
            }
            for(int j=0;j<channels();j++)if(j!=3)c.slope[j]*=factor;
        }
    }
    double gain(Tick l,Tick w)const{
        // Exact swept overlap integral. Heater width >= one forward step.
        const Tick a=period/2,b=period*5/8;
        const Tick end=l+w;
        if(end<=a||l>=b+shift)return 0;
        Tick lo=max(l,a),hi=min(end,b+shift);
        double area=0;
        if(lo<a+shift){
            Tick m=min(hi,a+shift);
            area+=.5*double((lo-a)+(m-a))*(m-lo);
            lo=m;
        }
        if(lo<b&&lo<hi){
            Tick m=min(hi,b);
            area+=double(shift)*(m-lo);
            lo=m;
        }
        if(lo<hi)area+=.5*double((b+shift-lo)+(b+shift-hi))*(hi-lo);
        return power*area/(double(period)*w);
    }
    void transfer(const Layout& newLayout,Tick dx){
        bool moving=dx!=0;
        slopes();
        if(!moving || work.size()!=cells.size() || work.front().h!=cells.front().h)grid(work,newLayout);
        Tick pos=dx>0?period-dx:-dx;
        size_t i=size_t(upper_bound(cells.begin(),cells.end(),pos,
                        [](Tick x,const Cell& c){return x<c.l;})-cells.begin()-1);
        for(Cell& d:work){
            Field y={};
            Tick left=d.h;
            while(left>0){
                const Cell& s=cells[i];
                Tick count=min(left,s.l+s.h-pos);
                require(count>0,"overlap failed");
                double x=double(2*(pos-s.l)+count-s.h)/s.h;
                for(int j=0;j<channels();j++){
                    double sample=s.q[j]+s.slope[j]*x;
                    require(sample>=0,"negative reconstructed subcell");
                    y[j]+=sample*count;
                }
                pos+=count;
                left-=count;
                if(pos==s.l+s.h){
                    ++i;
                    if(i==cells.size()){i=0;pos=0;}
                }
            }
            for(int j=0;j<channels();j++)d.q[j]=y[j]/d.h;
            if(dx>0)d.q[3]+=gain(d.l,d.h);
        }
        require(pos==(dx>0?period-dx:-dx),"periodic coverage");
        swap(cells,work);
        // A remap can change widths while retaining length. Invalidate cached grid.
        if(!moving)work.clear();
        layout=newLayout;
    }

    void check(){
        array<Acc,7> sums{};
        for(const Cell& c:cells){
            double partition=0;
            for(int j=0;j<channels();j++){
                double q=c.q[j];
                require(isfinite(q)&&q>=0,"nonfinite or negative component");
                sums[j].add(q*c.h);
                if(j!=3)partition+=q;
            }
            require(c.q[3]>0&&enthalpy(c.q)<60,"outside calorimetric interval");
            ledger.partition=max(ledger.partition,abs(partition-1));
        }
        Field stock{};
        for(int j=0;j<channels();j++){
            stock[j]=total/period*sums[j].value();
            if(separate&&j!=3)
                ledger.returnDrift=max(ledger.returnDrift,abs(stock[j]-fixed[j]));
        }
        for(int j=0;j<3;j++)
            ledger.mass=max(ledger.mass,abs(stock[j]+stock[j+4]-array<double,3>{80,48,384}[j]));
        ledger.heat=max(ledger.heat,abs((enthalpy(stock)-total*(H0+power*(3./64)*min(step,k)/k))*.001));
        require(ledger.returnDrift<=massLimit,"phase drift");
        require(ledger.partition<=1e-11,"label partition");
        require(ledger.mass<=massLimit,"origin drift");
        require(ledger.heat<=heatLimit,"heat drift");
    }

    array<Values,64> bins()const{
        array<array<Acc,9>,64> sums{};
        for(const Cell& c:cells){
            int j=c.l/(period/64);
            double m=total*c.h/period,f=separate?liquid(c.q):melted(c.q[3]);
            for(int d=0;d<3;d++){
                sums[j][d].add(m*(c.q[d]+c.q[d+4]));
                sums[j][d+5].add(m*(separate?c.q[d+4]:c.q[d]*f));
            }
            sums[j][3].add(m*enthalpy(c.q)*.001);
            sums[j][4].add(m*f);
            sums[j][8].add(m*(10+(enthalpy(c.q)-20*f)*.5)/(total/64));
        }
        array<Values,64> result{};
        for(int i=0;i<64;i++)for(int j=0;j<9;j++)result[i][j]=sums[i][j].value();
        return result;
    }

    Layout select()const{
        Layout result;
        result.fill(1);
        if(mode=="uniform")return result;
        array<Field,64> lows,highs;
        for(auto& v:lows)v.fill(100);
        for(auto& v:highs)v.fill(-100);
        for(const auto& c:cells){
            int j=c.l/(period/64);
            for(int i=0;i<4;i++){
                double v=i==3?enthalpy(c.q):c.q[i]+c.q[i+4];
                lows[j][i]=min(lows[j][i],v);
                highs[j][i]=max(highs[j][i],v);
            }
        }
        for(int j=0;j<64;j++){
            double score=0;
            int begin=mode=="heat"?3:0,end=mode=="one"?1:mode=="tags"?3:4;
            for(int i=begin;i<end;i++){
                double lo=100,hi=-100;
                for(int b=-1;b<=1;b++){
                    int p=(j+64+b)%64;
                    lo=min(lo,lows[p][i]);
                    hi=max(hi,highs[p][i]);
                }
                score=max(score,(hi-lo)/(i==3?48:1));
            }
            result[j]=score>.01?1:score>1e-4?2:score>1e-7?4:8;
        }
        return result;
    }
    void remesh(const Layout& choice,bool count){
        if(choice==layout)return;
        for(int j=0;j<64&&count;j++){
            ledger.splits+=choice[j]<layout[j]; ledger.merges+=choice[j]>layout[j];
        }
        auto before=bins();
        ledger.visits+=cells.size();
        transfer(choice,0);
        ledger.visits+=cells.size();
        check();
        auto after=bins();
        for(int j=0;j<64;j++){
            for(int i=0;i<3;i++)ledger.remap=max(ledger.remap,abs(before[j][i]-after[j][i]));
            ledger.remapJ=max(ledger.remapJ,abs(before[j][3]-after[j][3]));
            ledger.projectionMg+=abs(before[j][4]-after[j][4]);
        }
        require(ledger.remap<=1e-10&&ledger.remapJ<=1e-12,"nonconservative remesh");
    }

    double sensor()const{
        // Non-aligned [33/100, 38/100) window measured in material coordinates.
        const Tick offset=shift*min(step,2*k-step);
        const Tick lo=33*period+100*offset,hi=38*period+100*offset;
        Acc a{};
        for(auto& c:cells){
            Tick width=min(hi,100*(c.l+c.h))-max(lo,100*c.l);
            if(width>0)a.add(width*(c.q[0]+c.q[4]));
        }
        return total/period*a.value()/100;
    }
    void record()const{
        auto z=bins();
        cout<<"frame,"<<step<<","<<cells.size()<<","<<sensor();
        for(int p:layout)cout<<","<<p;
        cout<<"\n";
        for(int j=0;j<64;j++){
            cout<<"bin,"<<step<<","<<j;
            for(double x:z[j])cout<<","<<x;
            cout<<"\n";
        }
    }
public:
    Conveyor(string policy,string method,int size,int steps,int refresh,double source)
      :mode(policy),scheme(method),n(size),k(steps),r(refresh),u(Tick(8)*steps),period(Tick(size)*u),shift(Tick(3)*size),power(source){
        require(n>0&&n%(mode=="uniform"?64:512)==0&&k>=3&&r>0&&k%r==0,"unaligned setup");
        require(mode=="uniform"||mode=="one"||mode=="tags"||mode=="heat"||mode=="joint","unknown policy");
        require(scheme=="pc"||scheme=="linear","unknown reconstruction");
        require(power>=0&&power<=400,"source out of test range");
        initialise();
    }
    void run(bool project,bool carry,bool tree,bool direct){
        raw=direct;
        nested=tree;
        check();
        for(;step<2*k;){
            if(step==k){
                Values p{};
                for(const auto& b:bins())for(int j=0;j<9;j++)p[j]+=b[j];
                cout<<"peak";
                p[8]/=64;
                for(double x:p)cout<<","<<x;
                cout<<"\n";
                if(carry)retain();
            }
            if(project&&step==k){
                require(n%512==0&&mode=="uniform","projection needs aligned uniform grid");
                Layout p{},q{};
                p.fill(8);q.fill(1);
                remesh(p,true);remesh(q,true);
            }
            if(step%(k/r)==0){
                remesh(select(),step>0); record();
            }
            ledger.least=min(ledger.least,int(cells.size()));
            ledger.most=max(ledger.most,int(cells.size()));
            ledger.updates+=cells.size();
            transfer(layout,step<k?shift:-shift);
            step++;
            check();
        }
        record();
        cout<<"end,"<<ledger.least<<","<<ledger.most<<","<<ledger.updates<<","<<ledger.visits
            <<","<<ledger.splits<<","<<ledger.merges<<","<<ledger.partition<<","<<ledger.mass
            <<","<<ledger.heat<<","<<ledger.remap<<","<<ledger.remapJ<<","<<ledger.projectionMg<<","<<ledger.returnDrift<<","<<guards<<"\n";
    }
};

int main(int argc,char** argv){
    try{
        cout<<setprecision(17);
        require(argc==9,"usage: Conveyor uniform|one|heat|tags|joint pc|linear N k r project_0_or_1 thermal_load carry|equilibrate|nested|direct");
        auto integer=[](const char* s){
            size_t end;
            int n=stoi(s,&end);
            require(end==string(s).size(),"bad integer");
            return n;
        };
        int n=integer(argv[3]),k=integer(argv[4]),r=integer(argv[5]),p=integer(argv[6]);
        require(n>0&&k>0&&k<=numeric_limits<int>::max()/2&&
                Tick(n)*k<numeric_limits<Tick>::max()/1600,"index capacity exceeded");
        require(p==0||p==1,"bad projection");
        size_t end;
        double thermal=stod(argv[7],&end);
        require(end==string(argv[7]).size()&&isfinite(thermal),"bad thermal load");
        string method=argv[8];
        require(method=="carry"||method=="equilibrate"||method=="nested"||method=="direct","unknown return method");
        Conveyor(argv[1],argv[2],n,k,r,thermal).run(p,method!="equilibrate",method=="nested"||method=="direct",method=="direct");
        return 0;
    }catch(const exception& e){
        cerr<<"Refused: "<<e.what()<<"\n";
        return 2;
    }
}
