// Orthographic scientific reliefs. Each layer follows an isotherm of the same section.
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <charconv>
#include <thread>
#include <vector>

using D = double;
using std::abs;
using std::min;
using std::max;
constexpr D pi=3.141592653589793;
constexpr D yaw=15*pi/180, tilt=.87, pitch=17.6, lift=4.1, base=8, cy=490;
const D cs=std::cos(yaw),sn=std::sin(yaw);
D sat(D a){return std::clamp(a,0.,1.);}
D smooth(D a){a=sat(a);return a*a*(3-2*a);}
D sq(D a){return a*a;}
struct Color{
    D r,g,b;
    Color operator+(Color a) const {return {r+a.r,g+a.g,b+a.b};}
    Color operator*(D s) const {return {r*s,g*s,b*s};}
};
Color mix(Color a, Color b, D t){return a*(1-t)+b*t;}
constexpr Color ink[]={{14,36,62},{10,71,99},{8,113,133},{62,155,155},{182,197,144},
                       {246,197,115},{227,135,65},{177,71,42},{129,36,43}};
Color palette(D v){
    D q=sat((v-69)/17)*8; int j=min(7,int(q));
    return mix(ink[j],ink[j+1],q-j);
}
struct Field {
    D a[24][36];
    struct Sample{D t,dx,dy;};
    Sample at(D x,D y) const{
        int j=std::clamp(int(x),0,34), k=std::clamp(int(y),0,22);
        D u=sat(x-j),v=sat(y-k);
        D p=a[k][j],q=a[k][j+1],r=a[k+1][j],s=a[k+1][j+1];
        D f=(1-u)*p+u*q,g=(1-u)*r+u*s;
        return {(1-v)*f+v*g,(1-v)*(q-p)+v*(s-r),g-f};
    }
};
struct Edge{ D d, nx, ny; };
Edge edge(D x,D y, Field::Sample a,D threshold){
    D norm=max(1e-12,std::sqrt(sq(a.dx)+sq(a.dy)));
    D gx=a.dx/norm,gy=a.dy/norm,d=(a.t-threshold)/norm;
    if(abs(x-17.5)-17.5>d){ d=abs(x-17.5)-17.5; gx=x<17.5?-1:1;gy=0; }
    if(abs(y-11.5)-11.5>d){ d=abs(y-11.5)-11.5; gy=y<11.5?-1:1;gx=0; }
    return {d*pitch,cs*gx-sn*gy,sn*gx+cs*gy};
}
D key_angle(Edge o){return -.815*o.nx-.58*o.ny;}
Color foil(Edge o,D x,D y){
    D a=key_angle(o);
    D band=.55+.45*std::sin(x*.033+y*.008+1.7*o.nx);
    return mix({180,113,51},{255,237,180},sat(.48+.36*a+.34*band))
            +Color{50,55,69}*sq(std::cos(8*a+band));
}
Color cap(Edge e, Edge next, D x,D y,int layer) {
    D a=key_angle(e);
    D d=max(-e.d,0.);
    D r=max(next.d,0.);
    Color tone=palette(85.75-.5*layer);
    D rim=std::exp(-d/.6);
    D fill=1-.27*std::exp(-r/5.3)-.18*std::exp(-r/.9);
    D cast=smooth((3.2-r-4.2*key_angle(next))/4.5);
    fill*=1-.21*cast;
    D grad=1-.036*y/350-.016*x/315;
    Color albedo=tone*(fill*grad);
    albedo=albedo*(1+rim*(.10+.21*a))+Color{26,24,19}*rim;
    if(layer%4==0&&d<1.85){
        D bevel=.76+.22*std::cos((d-.6)/1.5*pi)+.06*std::sin(d*6);
        albedo=mix(albedo,foil(e,x,y)*bevel,smooth((1.85-d)*4.8));
    } else if(d<.4){
        albedo=mix(albedo,{255,238,207},.36*smooth((.4-d)*3.3));
    }
    return albedo;
}
Color side(Edge e, D x,D y,int layer,D h){
    D key=key_angle(e);
    D bright=(.56+.27*key+.10*sq(key))*(1-.57*sq(h));
    Color tone=palette(85.75-.5*layer)*bright;
    tone=tone+Color{12,9,7}*(1-h);
    D rim=std::exp(-13*h);
    if(layer%4==0){
        tone=mix(tone,foil(e,x,y)*(.56+.28*key),smooth((.24-h)*12));
    }
    return tone+Color{28,27,22}*rim;
}
// First intersection of a descending viewing ray with one closed cut.
// The slab thickness is less than one projected sample pitch. A clipped
// line can therefore cross at most one grid line per axis.
D hit(D u,D v,D du,D dv,D cut,const Field& field){
    const D first=max({0.,(u-35)/du,(v-23)/dv});
    const D last=min({1.,u/du,v/dv});
    if(first>last)return 2.;
    const D p=(u-std::floor(u))/du;
    const D r=(v-std::floor(v))/dv;
    D start=first;
    for(D end : {min(p,r),max(p,r),last}){
        end=min(end,last);
        if(end<start)continue;
        D x=u-du*start, y=v-dv*start;
        D span=end-start;
        int j=std::clamp(int(x-du*span*.5),0,34);
        int k=std::clamp(int(y-dv*span*.5),0,22);
        D a=field.a[k][j], b=field.a[k][j+1];
        D c=field.a[k+1][j], d=field.a[k+1][j+1];
        // Within this cell, T along the ray is quadratic in depth.
        D m=a-b-c+d;
        D C=a-cut+(b-a)*(x-j)+(c-a)*(y-k)+m*(x-j)*(y-k);
        if(C<0)return start;
        D B=-du*((b-a)+m*(y-k))-dv*((c-a)+m*(x-j));
        D A=du*dv*m;
        D limit=A>0?std::clamp(-B/(2*A),0.,span):span;
        if(C+limit*(B+limit*A)<0){
            D lo=0., hi=limit;
            for(int it=0;it<16;it++){
                D t=.5*(hi+lo);
                if(C+t*(B+t*A)<0)hi=t;
                else lo=t;
            }
            return start+hi;
        }
        if(end==last)break;
        start=end;
    }
    return 2.;
}

Color pixel(D x,D y,D page,const Field& field) {
    D x0=(cs*x+sn*y/tilt)/pitch+17.5;
    D y0=(-sn*x+cs*y/tilt)/pitch+11.5;
    const D tx=sn/(pitch*tilt),ty=cs/(pitch*tilt);
    const D top=base+33*lift;
    if(x0+tx*top>=0 && y0+ty*top>=0 && x0<=35 && y0<=23){
        for(int layer=33;layer>=0;--layer){
            D height=base+layer*lift, thickness=layer?lift:base;
            D u=x0+tx*height,v=y0+ty*height;
            if(u<0||v<0)break;
            D cut=86.-.5*layer;
            D t=hit(u,v,tx*thickness,ty*thickness,cut,field);
            if(t>1)continue;
            u-=t*tx*thickness;
            v-=t*ty*thickness;
            auto sample=field.at(u,v);
            Edge e=edge(u,v,sample,cut);
            if(t>0)return side(e,x,y,layer,t);
            return cap(e,edge(u,v,sample,cut-.5),x,y,layer);
        }
    }
    D illumination=1.-.048*(sq((page-660)/1120)+sq((y+160)/610));
    Color paper={247,242,231};
    for(auto centre : {400.,1200.}){
        if(abs(page-centre)>500)continue;
        for(auto a : {2., 11., 26.}){
        D xx=x0+(cs*(page-centre-x)-(cs*.53+sn)*a)/pitch;
        D yy=y0+(-sn*(page-centre-x)-(cs-sn*.53)*a)/pitch;
        D dx=max(0.,abs(xx-17.5)-17.5)*pitch;
        D dy=max(0.,abs(yy-11.5)-11.5)*pitch;
        D span=a*.93+3;
        illumination*=1.-(a<4?.35:a<12?.17:.16)*std::exp(-(dx*dx+dy*dy)/(span*span));
        }
    }
    return paper*illumination;
}
D radiance(D s){
    s=sat(s/255);
    return s<=.04045?s/12.92:std::pow((s+.055)/1.055,2.4);
}
D display(D s){
    return 255*(s<=.0031308?12.92*s:1.055*std::pow(s,1/2.4)-.055);
}

bool test(){
    Field f{};
    auto close=[](D a,D b){ return abs(a-b)<2e-5; };
    for(int j=0;j<24;j++)for(int i=0;i<36;i++)f.a[j][i]=70.+i*.25;
    // Linear section, +x crop, rear corner entered between two outside endpoints.
    if(!close(f.at(10.25,7.4).t,72.5625))return false;
    if(!close(hit(10.125,6.,.25,.3,72.5,f),.5))return false;
    if(!close(hit(35.05,.15,.1,.2,81.,f),.5))return false;
    if(hit(35.05,.05,.1,.2,81.,f)<=1.)return false;
    // Saddle with both endpoints hotter than the cut and a cooler interior.
    f.a[0][0]=f.a[1][1]=71.;f.a[0][1]=f.a[1][0]=69.;
    if(!close(hit(.9,.9,.8,.8,70.16,f),.25))return false;
    return close(display(radiance(132)),132);
}
int integer(const char* s){
    int data=0;
    const char* end=s+std::strlen(s);
    auto result=std::from_chars(s,end,data);
    return (result.ec==std::errc{} && result.ptr==end)?data:0;
}
int main(int argc,char** argv){
    if(!test())return 1;
    if(argc!=4)return 2;
    int w=integer(argv[1]), aa=integer(argv[2]),threads=integer(argv[3]);
    if(w<320 || w>7680 || w%16 || aa<1 || aa>8 || threads<1 || threads>16)return 2;
    int h=w*9/16;
    Field f[2];
    for(auto &t:f)for(auto &row:t.a)for(auto &v:row)
        if(std::scanf("%lf",&v)!=1 || !(v>=69 && v<86))return 3;
    std::vector<float> buffer(size_t(w)*h*3);
    std::vector<std::thread> pool;
    for(int id=0;id<threads;id++)pool.emplace_back([&,id]{
        for(int j=id;j<h;j+=threads)for(int i=0;i<w;i++){
            Color col={};
            for(int b=0;b<aa;b++)for(int a=0;a<aa;a++){
                D x=(i+(a+.5)/aa)*1600/w;
                D y=(j+(b+.5)/aa)*1600/w;
                int panel=i>=w/2;
                Color c=pixel(x-(400+panel*800),y-cy,x,f[panel]);
                col=col+Color{radiance(c.r),radiance(c.g),radiance(c.b)};
            }
            auto q=&buffer[(size_t(j)*w+i)*3];
            q[0]=display(col.r/(aa*aa));
            q[1]=display(col.g/(aa*aa));
            q[2]=display(col.b/(aa*aa));
        }
    });
    for(auto &t:pool)t.join();
    if(std::fwrite(buffer.data(),sizeof(float),buffer.size(),stdout)!=buffer.size())return 5;
    return std::fflush(stdout)!=0;
}
