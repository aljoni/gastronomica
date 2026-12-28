// Fixed shoulder atlas in a moving orthographic camera.
// Standard C++17. Output is native 3840 x 2160, interleaved 16-bit RGB.
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <iostream>
#include <vector>

using namespace std;
constexpr int W=3840, H=2160, S=4, L=W/S, K=H/S;
struct RGB {
    float r,g,b;
    RGB operator+(RGB x) const {return {r+x.r,g+x.g,b+x.b};}
    RGB operator-(RGB x) const {return {r-x.r,g-x.g,b-x.b};}
    RGB operator*(float x) const {return {r*x,g*x,b*x};}
    RGB operator*(RGB x) const {return {r*x.r,g*x.g,b*x.b};}
};
using Image=vector<RGB>;
struct Camera {
    double st,ct,sp,cp,scale,ox,oy;
    double xp(double x,double y) const {return ox+(x*cp+y*sp)*scale;}
    double yp(double x,double y,double z) const {return oy+((x*sp-y*cp)*st-z*ct)*scale;}
};
struct Strip {double arm,p;};
vector<Camera> cams;
vector<Strip> strips;
double len,sweepExtent,mag;

inline double sq(double t){return t*t;}
inline float spot(double t){return exp(-sq(t));}
inline RGB light(double x,double f,double depth,double t,int i,double angle) {
    // The long key and amber edge reflect at different apparent angles.
    const float glint=spot((x-.65-.32*t+.095*angle)/.11);
    const float inc=spot((f+.27)/.21),edge=spot((1-x)/.025);
    const float dim=spot((x-.22-.4*t-.08*angle)/.24);
    const RGB mint={.09f,.76f,.79f};
    RGB c = RGB{.015f,.195f,.234f}*(.36+.6*dim) + mint*(.12*inc)
        + RGB{1,.26f,.05f}*(.5*edge+.95*depth)
        + RGB{1,.60f,.18f}*(1.25*glint+1.6*inc*depth);
    c=c*((.11+.89*pow(1-t,1.85))*(.2+1.8*pow(x,.55)));
    if(i==0||i==165||i==150) c=c*2+mint*.23;
    c=c+RGB{1,.84f,.46f}*(3*glint*glint*glint*glint*glint)
        +RGB{.01f,.36f,.40f}*(.6*spot((x-.18-.14*angle)/.08));
    c=c*(1-.88*spot((x-.89+.065*angle)/.083))
        +RGB{1,.35f,.066f}*(1.7*spot((x-.987)/.013));
    if(i==0) c=c*1.75+RGB{.83f,.47f,.2f}*.58;
    if(i==150) c=c*1.25;
    return c*RGB{1,float(1+.05*angle),float(1+.19*angle)};
}

void curves(Image &film,int frame,bool refl) {
    const int div=refl ? S : 1,w=W/div,h=H/div;
    const Camera p=cams[frame],c=cams[frame+1],q=cams[frame+2];
    const double cameraShift=(c.st-.242)/.72;
    const double zsign=refl ? -1 : 1;
    fill(film.begin(),film.end(),RGB{});
    for(int i=int(strips.size())-1;i>=0;--i){
        const double t=i/double(strips.size()-1),y=sweepExtent*t;
        const auto strip=strips[i];
        const double scale=c.scale/div;
        const double x0=c.xp(0,y)/div,x1=c.xp(len,y)/div;
        const double thick=2.4*(i==0?.88:(i==165||i==150?.56:.30))/div;
        const double base=sq(thick)+sq(.48)+sq(t*t*2.4/div);
        const double heightScale=strip.p*mag/24e9;
        const double shutter=.27/div;
        const int margin=refl ? 14 : 36;
        for(int col=max(0,int(x0)-margin);col<min(w,int(x1)+margin+1);++col){
            const double X=col+.5;
            const double x=clamp((X-x0)/(scale*c.cp),0.,len);
            const double d=len-x,u=max(0.,strip.arm-d);
            const double z=heightScale*u*u*u*d;
            const double slope=heightScale*u*u*(3*d-u);
            const double f=(c.sp*c.st-zsign*slope*c.ct)/c.cp;
            const double nx=clamp(X,x0,x1);
            const double ny=c.yp(x,y,zsign*z)/div;
            const double cy=ny+(X-nx)*f;
            // Convolve local transverse coverage with the camera velocity.
            const double vx=(q.xp(x,y)-p.xp(x,y))*.5*shutter;
            const double vy=(q.yp(x,y,zsign*z)-p.yp(x,y,zsign*z))*.5*shutter;
            const double norm=1/sqrt(1+f*f);
            const double vn=(vy-f*vx)*norm,vt=(vx+f*vy)*norm;
            const double variance=base+vn*vn;
            const double width=sqrt(variance);
            const double limit=4*width/norm;
            const double factor=thick/width;
            const double capCov=vn*vt/variance,capWidth=sqrt(2*(base+vt*vt-vn*vt*capCov));
            const RGB c0=light(x/len,f,z/14.,t,i,cameraShift);
            const int top=max(0,int(cy-limit)),bottom=min(h,int(cy+limit+1));
            const bool left=X < x0+margin,right=X > x1-margin;
            for(int r=top;r<bottom;++r){
                const double normal=(r+.5-cy)*norm;
                float a=factor*exp(-.5*normal*normal/variance);
                if(left||right) {
                    const double along=(X-(left ? x0 : x1))/norm+f*normal;
                    const double distance=(along-normal*capCov)*(left ? 1 : -1);
                    a*=.5*erfc(-distance/capWidth);
                }
                auto &pixel=film[r*w+col];
                pixel=pixel*(1-.8f*a)+c0*a;
            }
        }
    }
}

void gaussian(Image &img,double sy,double sx) {
    Image copy(img.size());
    for(int ax=0;ax<2;++ax) {
        const double sigma=ax?sx:sy;
        const int half=ceil(3.5*sigma);
        vector<float> coeff;
        double sum=0;
        for(int i=-half;i<=half;i++){
            double z=exp(-.5*sq(i/sigma)); coeff.push_back(z); sum+=z;
        }
        for(float &z:coeff) z/=sum;
        fill(copy.begin(),copy.end(),RGB{});
        for(int n=-half;n<=half;++n) {
            int shift=ax?n:L*n;
            float k=coeff[n+half];
            // The projection stays well away from both vertical image edges.
            for(int i=max(0,-shift);i<min(L*K,L*K-shift);i++)
                copy[i]=copy[i]+img[i+shift]*k;
        }
        img.swap(copy);
    }
}

inline RGB up(const RGB *top,const RGB *bot,int x,float u,float v) {
    RGB a=top[x]+(top[x+1]-top[x])*u;
    RGB b=bot[x]+(bot[x+1]-bot[x])*u;
    return a+(b-a)*v;
}

float transfer[65537];
inline uint16_t code(float val,float dither){
    // Lookup the precomputed exponential highlight rolloff in sRGB.
    float t=min(65535.f,max(0.f,val*4096.f));
    int j=int(t);
    float mix=transfer[j]+(transfer[j+1]-transfer[j])*(t-j);
    return uint16_t(clamp(mix+dither+.5f,0.f,65535.f));
}

int main(){
    int first,last,stride,count;
    if(!(cin>>first>>last>>stride>>count>>len>>sweepExtent>>mag)||count!=166||
       stride<=0||first<0||last>456||last<=first||len!=21||sweepExtent!=42||mag!=9000) return 2;
    strips.resize(count); cams.resize(458);
    for(auto &s:strips) cin>>s.arm>>s.p;
    for(auto &c:cams) cin>>c.st>>c.ct>>c.sp>>c.cp>>c.scale>>c.ox>>c.oy;
    if(!cin) return 2;
    for(int j=0;j<=65536;j++){
        double q=1-exp(-j/4096.);
        transfer[j]=65535*(q<.0031308?12.92*q:1.055*pow(q,1/2.4)-.055);
    }
    Image mainImage(W*H),bloom(L*K),warm(L*K),ref(L*K),bg(L*K);
    for(int y=0;y<K;y++) for(int x=0;x<L;x++){
        const double u=(x+.5)/L,v=(y+.5)/K;
        auto bulb=[=](double a,double b,double c,double d){return spot((u-a)/c)*spot((v-b)/d);};
        bg[y*L+x]=RGB{.0008f,.0017f,.0045f}
            +RGB{.002f,.01f,.016f}*bulb(.4,.48,.34,.41)
            +RGB{.005f,.001f,.0008f}*bulb(.24,.4,.14,.34)
            +RGB{.003f,.006f,.010f}*bulb(.76,.4,.20,.30);
    }
    vector<uint16_t> rgb(3*W*H);
    const auto start=chrono::steady_clock::now();
    for(int f=first;f<last;f+=stride){
        curves(mainImage,f,false); curves(ref,f,true);
        gaussian(ref,5.4,1.8);
        fill(bloom.begin(),bloom.end(),RGB{});
        for(int j=0;j<H;j++) for(int i=0;i<W;i++){
            auto &value=bloom[j/S*L+i/S];
            value=value+mainImage[j*W+i]*(1.f/(S*S));
        }
        warm=bloom;
        gaussian(bloom,1.15,1.15);
        gaussian(warm,9,9);
        for(int j=0;j<K;j++){
            float k=.23*exp(-max(0.,(j+.5)/K-.48)*5);
            for(int i=0;i<L;i++){
                auto pos=j*L+i;
                bloom[pos]=bg[pos]+ref[pos]*k+(bloom[pos]+warm[pos])*.23;
            }
        }
        for(int j=0;j<H;j++){
            float y0=clamp((j+.5f)/S-.5f,0.f,K-1.001f);
            int y=int(y0); float v=y0-y;
            auto top=&bloom[y*L],bot=top+L;
            for(int i=0;i<W;++i){
                int k=j*W+i;
                float x0=clamp((i+.5f)/S-.5f,0.f,L-1.001f);
                int x=int(x0);
                RGB a=mainImage[k]+up(top,bot,x,x0-x,v);
                // A spatially stationary dither. No frame-indexed grain.
                uint32_t h=k*2654435769u;
                h=(h^(h>>16))*2246822519u;
                float noise=64.f/65535*((h>>16)+(h&65535)-65535.);
                rgb[k*3]=code(a.r,noise);
                rgb[k*3+1]=code(a.g,noise);
                rgb[k*3+2]=code(a.b,noise);
            }
        }
        if(fwrite(rgb.data(),sizeof(uint16_t),rgb.size(),stdout)!=rgb.size()) return 3;
        if((f-first)%24==0||f+stride>=last)
            cerr<<"frame "<<f<<" / cumulative seconds "<<chrono::duration<double>(chrono::steady_clock::now()-start).count()<<"\n";
    }
    return 0;
}
