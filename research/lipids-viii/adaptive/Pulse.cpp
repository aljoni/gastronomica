// Synthetic closed-column control. Length counts cumulative liquid, not solid cells.
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <utility>
#include <iomanip>
#include <iostream>
#include <limits>
#include <stdexcept>
#include <string>
#include <vector>
using namespace std;
namespace {
constexpr int blocks=64;
constexpr double K=1./8192, mass=512, sensor=.01;
using Stock=array<double,3>;
using Grid=array<int,blocks>;
constexpr Stock totals={48,64,400};
void ensure(bool b,const string& why){if(!b) throw runtime_error(why);}
struct Sum{
    double s=0,r=0;
    void add(double a){double z=s+a; r+=fabs(s)>=fabs(a)?(s-z)+a:(a-z)+s;s=z;}
    double value()const{return s+r;}
};
struct Budget{
    double drift=0,partition=0,flux=0;
    int step=0;
};
// Positive elimination of I - theta*dt*L on arbitrary cell widths.
struct Mesh {
    int n,k;
    Grid pitch;
    array<int,blocks+1> edge{};
    vector<Stock> c,u;
    vector<double> h,fw,bw,series,inv;
    double theta=0;
    Mesh(int n,int k,Grid pitch):n(n),k(k),pitch(pitch){
        for(int b=0;b<blocks;b++){
            int p=pitch[b];
            ensure((p==1||p==2||p==4||p==8)&&n%(blocks*p)==0,"unaligned block");
            edge[b+1]=edge[b]+n/(blocks*p);
            h.insert(h.end(),n/(blocks*p),double(p)/n);
        }
        const auto size=h.size();
        c.resize(size);u.resize(size);fw.resize(size);bw.resize(size);
        series.resize(size);inv.resize(size);
    }
    void setWeights(double t){
        if(theta==t) return;
        theta=t;
        double g=0;
        for(int i=0;i<edge.back();i++){
            inv[i]=1/h[i];
            fw[i]=g/(h[i]+g);
            if(i+1==edge.back())break;
            double a=2*t*K/k/(h[i]+h[i+1]);
            bw[i]=a/(h[i]+g+a);
            g=(h[i]+g)*bw[i]; // left series conductance for next row
            series[i]=g/t;
        }
    }
    void initial(){
        for(int b=0;b<blocks;b++) for(int i=edge[b];i<edge[b+1];i++)
            c[i][b>=56?1:(b>=40&&b<46?0:2)]=1;
    }
    void check(Budget& audit){
        // Check all independent channels. No complement, renormalisation or tail clipping.
        array<Sum,3> sums{};
        double maxgap=0;
        for(int i=0;i<edge.back();i++){
            auto x=c[i];
            if(!(x[0]>=0&&x[1]>=0&&x[2]>=0&&x[0]<=1+1e-11&&x[1]<=1+1e-11&&x[2]<=1+1e-11))
                {
                    cerr<<"step="<<audit.step<<" cell="<<i<<" ABC=("<<setprecision(17)
                        <<x[0]<<","<<x[1]<<","<<x[2]<<") ";
                    throw runtime_error("inadmissible concentration");
                }
            maxgap=max(maxgap,fabs(x[0]+x[1]+x[2]-1));
            for(int s=0;s<3;s++)sums[s].add(h[i]*x[s]);
        }
        audit.partition=max(audit.partition,maxgap);
        for(int s=0;s<3;s++)audit.drift=max(audit.drift,fabs(mass*sums[s].value()-totals[s]));
        if(!(audit.partition<=1e-11&&audit.drift<=mass*1e-12&&audit.flux<=1e-11))
            {
                cerr<<"step="<<audit.step<<" drift="<<audit.drift<<" partition="<<audit.partition
                    <<" local_balance="<<audit.flux<<" ";
                throw runtime_error("ledger tolerance exceeded");
            }
    }
    static double average(double a,double b,double ratio,int stable){
        if(!stable)return (1-ratio)*a+ratio*b;
        if(stable==2)return ratio>.5 ? fma(1-ratio,a-b,b) : fma(ratio,b-a,a);
        return a<=b ? a+ratio*(b-a) : b+(1-ratio)*(a-b);
    }
    void advance(double t,Budget& audit,bool flux,int stable){
        setWeights(t);
        const int N=edge.back();
        u[0]=c[0];
        for(int i=1;i<N;i++)
            for(int s=0;s<3;s++)
                u[i][s]=average(c[i][s],u[i-1][s],fw[i],stable);
        Stock q{};
        for(int i=N-1;i>=0;i--){
            for(int s=0;s<3;s++){
                const double old=c[i][s];
                const double v=u[i][s];
                const double qleft=i?series[i-1]*(u[i-1][s]-v):0;
                if(i)u[i-1][s]=average(u[i-1][s],v,bw[i-1],stable);
                double nextFromState=(v-(1-t)*old)/t;
                double nextFromFlux=old+(qleft-q[s])*inv[i];
                c[i][s]=flux?nextFromFlux:nextFromState;
                const double mismatch=fabs(nextFromState-nextFromFlux);
                audit.flux=max(audit.flux,mismatch);
                q[s]=qleft;
            }
        }
        check(audit);
    }
    // Solve for oriented face inventories z=nQ. This keeps adjacent updates paired
    // even on large meshes. External fluxes are exactly zero.
    void faces(double t,Budget& audit){
        const int N=edge.back();
        if(theta!=t){
            theta=t;
            double ratio=0;
            for(int i=0;i<N;i++){
                inv[i]=1/(n*h[i]);
                if(i+1==N)break;
                double left=t*inv[i],right=t/(n*h[i+1]);
                double invConductance=(h[i]+h[i+1])*k/(2*n*K);
                fw[i]=1/(invConductance + left*(1-ratio)+right);
                ratio=bw[i]=fw[i]*right;
            }
        }
        Stock z{};
        for(int i=0;i<N-1;i++)for(int s=0;s<3;s++){
            double diff=c[i][s]-c[i+1][s];
            z[s]=u[i][s]=(diff+t*inv[i]*z[s])*fw[i];
        }
        z={};
        Stock after{};
        for(int i=N-1;i>=0;i--)for(int s=0;s<3;s++){
            double left=i?u[i-1][s]+bw[i-1]*z[s]:0;
            double change=(left-z[s])*inv[i];
            double mean=c[i][s] + t*change;
            if(i+1<N){
                double coeff=(h[i]+h[i+1])*k/(2*n*K);
                audit.flux=max(audit.flux,fabs(mean-after[s]-z[s]*coeff));
            }
            after[s]=mean;
            c[i][s]+=change;
            z[s]=left;
        }
        check(audit);
    }
    // Eliminate differences from the old state. At cell i store the
    // forward solve v_i-c_i. At a reverse visit replace it by u_i-c_i.
    // Adjacent comparisons therefore subtract old values first.
    void changes(double t,Budget& audit){
        setWeights(t);
        const int N=edge.back();
        u[0]={};
        for(int i=1;i<N;i++)
            for(int s=0;s<3;s++)
                u[i][s]=fw[i]*((c[i-1][s]-c[i][s])+u[i-1][s]);
        Stock q{};
        for(int i=N-1;i>=0;i--){
            for(int s=0;s<3;s++){
                const double inc=u[i][s],old=c[i][s];
                double qleft=0;
                if(i){
                    double right=(old-c[i-1][s])+inc;
                    qleft=series[i-1]*(u[i-1][s]-right);
                    u[i-1][s]=average(u[i-1][s],right,bw[i-1],1);
                }
                c[i][s]+=inc/t;
                audit.flux=max(audit.flux,fabs(inc/t-(qleft-q[s])*inv[i]));
                q[s]=qleft;
            }
        }
        check(audit);
    }
    Grid choose(const string& mode)const{
        Grid result{};
        if(mode=="uniform"){ result.fill(1);return result; }
        // Treat the surroundings of each observation block as a local error indicator.
        // Scale by concentration range. No continuum solution enters the adaptation.
        for(int b=0;b<blocks;b++){
            double score=0;
            for(int s=0;s<(mode=="one"?1:3);s++){
                double low=1,high=0;
                for(int i=edge[max(0,b-1)];i<edge[min(blocks,b+2)];i++){
                    low=min(low,c[i][s]); high=max(high,c[i][s]);
                }
                score=max(score,high-low);
            }
            if(mode=="tight")result[b]=score>.8?1:score>.01?2:score>.0005?4:8;
            else result[b]=score>.01?1:score>.00001?2:score>1e-8?4:8;
        }
        return result;
    }
    Stock bin(int b)const{
        array<Sum,3> row{};
        Stock x{};
        for(int i=edge[b];i<edge[b+1];i++)
            for(int s=0;s<3;s++) row[s].add(h[i]*c[i][s]);
        for(int s=0;s<3;s++)x[s]=row[s].value()*mass;
        return x;
    }
    double tubeA(int j)const{
        // x here counts y from the right wall. At tau=1 this is the outer quarter.
        double w=double(min(j,2*k-j))/(4.*k),x=0;
        Sum r;
        for(int i=edge.back()-1;i>=0&&x<w;i--){
            r.add(c[i][0]*min(h[i],w-x));x+=h[i];
        }
        return mass*r.value();
    }
};
struct Changes {
    Stock mix{};
    int64_t split=0,merge=0;
    int64_t visits=0;
    double maxBin=0;
};
void remap(Mesh& src,const Grid& g,Changes& m,Budget& audit){
    if(g==src.pitch)return;
    Mesh dst(src.n,src.k,g);
    for(int b=0;b<blocks;b++){
        int in=src.edge[b],out=dst.edge[b];
        auto a=src.pitch[b],z=g[b];
        // Exact nested overlap with constant concentration in each donor.
        if(a>=z){
            m.split+=a!=z;
            for(int j=out;j<dst.edge[b+1];j++)
                dst.c[j]=src.c[in+(j-out)/(a/z)];
        }else{
            m.merge++;
            int ratio=z/a;
            for(int j=out;j<dst.edge[b+1];j++,in+=ratio){
                for(int s=0;s<3;s++){
                    Sum avg;
                    for(int i=in;i<in+ratio;i++)avg.add(src.c[i][s]);
                    double value=avg.value()/ratio;
                    dst.c[j][s]=value;
                    for(int i=in;i<in+ratio;i++)
                        m.mix[s]+=.5*mass*src.h[i]*fabs(src.c[i][s]-value);
                }
            }
        }
        auto l=src.bin(b),r=dst.bin(b);
        for(int s=0;s<3;s++)m.maxBin=max(m.maxBin,fabs(l[s]-r[s]));
    }
    ensure(m.maxBin<=1e-10,"block remap not conservative");
    dst.check(audit);
    m.visits+=src.edge.back()+dst.edge.back();
    src=std::move(dst);
}
void selftest(){
    Grid g{},graded{};
    g.fill(1);
    for(int b=0;b<blocks;b++)graded[b]=1<<(b%4);
    Budget audit;Changes stats;
    Mesh m(1024,256,g);
    m.initial(); m.check(audit);
    auto initial=m.c;
    remap(m,graded,stats,audit);remap(m,g,stats,audit);
    ensure(initial==m.c,"aligned remap not exact");
    ensure(m.tubeA(m.k)==0,"no-dispersion arrival");
    remap(m,graded,stats,audit);
    for(auto& row:m.c)for(int s=0;s<3;s++)row[s]=totals[s]/mass;
    auto start=m.c;
    for(int j=1;j<=32;j++)m.changes(j<=2?1:.5,audit);
    ensure(start==m.c,"equilibrium changed");
    cout<<"ok\n";
}
int integer(const string& s){
    size_t len=0;
    int n=stoi(s,&len);ensure(len==s.size(),"expected integer");return n;
}
void run(const string& mode,int n,int k,int refresh,int passes,const string& scheme){
    ensure(n>=64&&n%64==0&&n<=numeric_limits<int>::max()/2,"invalid fine count");
    ensure(k>0&&k<=numeric_limits<int>::max()/2&&refresh>0&&k%refresh==0,"invalid timestep or refresh");
    ensure(passes>=0&&passes<=numeric_limits<int>::max()/8,"invalid cyclic remap count");
    ensure(mode=="uniform"||mode=="all"||mode=="one"||mode=="tight","unknown mesh");
    ensure(passes==0||mode=="uniform","cyclic control requires uniform mesh");
    ensure((mode=="uniform"&&passes==0)||n%512==0,"adaptive blocks must nest");
    ensure(scheme=="smooth"||scheme=="implicit"||scheme=="cn"||scheme=="flux"||scheme=="stable"||scheme=="face"||scheme=="nearest"||scheme=="delta"||scheme=="be"||scheme=="raw","unknown integrator");
    Grid g{};g.fill(1);
    Mesh m(n,k,g);
    m.initial();
    Budget audit;Changes stats;
    m.check(audit);
    int minN=n,maxN=0,above=0;
    int64_t work=0;
    double first=-1,last=-1,maxA=0,backB=0;
    auto plan=[&](int j){
        Grid selected=m.choose(mode);
        remap(m,selected,stats,audit);
        cout<<"mesh,"<<j;
        for(int pitch:selected)cout<<','<<pitch;
        cout<<'\n';
        minN=min(minN,m.edge.back());maxN=max(maxN,m.edge.back());
    };
    plan(0);
    stats.merge=0; // count dynamic coarsening separately from initial allocation
    for(int j=1;j<=2*k;j++){
        if(j>1&&(j-1)%(k/refresh)==0&&mode!="uniform")plan(j-1);
        audit.step=j;work+=m.edge.back();
        if(scheme=="delta"||scheme=="be"||scheme=="raw")
            m.changes(scheme=="be"||(scheme=="delta"&&j<=2)?1:.5,audit);
        else if(scheme=="face")m.faces(j<=2?1:.5,audit);
        else m.advance(scheme=="implicit"||(scheme!="cn"&&j<=2)?1:.5,audit,scheme=="flux",scheme=="nearest"?2:scheme=="stable");
        if(j==1)for(int i=1;i<m.edge.back();i++)backB=max(backB,m.c[i-1][1]-m.c[i][1]);
        double read=m.tubeA(j);
        maxA=max(maxA,read);
        if(read>=sensor){
            if(!above) {ensure(first<0,"unexpected recrossing");first=(128.*j)/k;}
            above=1;
        }else if(above){last=(128.*j)/k;above=0;}
        if(j==k && passes){
            Grid coarse{};coarse.fill(8);
            for(int p=0;p<passes;p++){
                remap(m,coarse,stats,audit);remap(m,g,stats,audit);
            }
        }
        if(j==k || j==2*k){
            for(int b=0;b<blocks;b++){
                auto x=m.bin(b);
                cout<<"bin,"<<j/k<<','<<b<<','<<x[0]<<','<<x[1]<<','<<x[2]<<'\n';
            }
        }
    }
    ensure(first>0&&last>first,"threshold not bracketed");
    cout<<"end,"<<work<<','<<minN<<','<<maxN<<','<<audit.drift<<','<<audit.partition<<','<<audit.flux
        <<','<<stats.maxBin<<','<<stats.split<<','<<stats.merge<<','<<stats.visits<<','<<stats.mix[0]
        <<','<<stats.mix[1]<<','<<first<<','<<last<<','<<maxA<<','<<backB<<'\n';
}
}
int main(int argc,char** argv){
    try{
        if(argc==2&&string(argv[1])=="--test"){selftest();return 0;}
        ensure(argc==7,"usage: Pulse MODE N K REFRESH PASSES SCHEME");
        cout<<setprecision(17);
        run(argv[1],integer(argv[2]),integer(argv[3]),integer(argv[4]),integer(argv[5]),argv[6]);
        return 0;
    }catch(const exception& e){cerr<<e.what()<<'\n';return 2;}
}
