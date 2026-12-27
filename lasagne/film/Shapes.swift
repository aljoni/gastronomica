import Foundation
import simd

// Model coordinates in millimetres. The geometry outside the measured fields
// is illustrative set dressing. All procedural seeds are independent of frame.
extension Mesh {
    mutating func tag(_ first:Int,_ value:Float) {
        for i in first..<vertices.count {vertices[i].data.w=value}
    }
    mutating func weld(_ first:Int,_ columns:Int,_ rows:Int){
        for j in 0...rows {
            let a=first+j*(columns+1),b=a+columns
            let n=vertices[a].n+vertices[b].n
            if length_squared(n)>1e-6 {vertices[a].n=normalize(n);vertices[b].n=vertices[a].n}
        }
    }
    mutating func blob(_ c:V3,_ size:V3,_ code:Int,_ round:Float,_ grain:Float=0,_ seed:Float=0,_ n:Int=24){
        let start=vertices.count
        let angle=seed*9.34
        let rotation=simd_quatf(angle:angle,axis:V3(0,1,0))
        func sp(_ a:Float)->Float {copysign(pow(abs(a),round),a)}
        grid(n,n/2,code){u,v in
            let a=(u==1 ? 0:u)*2*Float.pi
            let b=(v-0.5)*Float.pi
            let r:Float=(v==0 || v==1) ? 0:sp(cos(b))
            let x=r*sp(cos(a)),z=r*sp(sin(a)),y=sp(sin(b))
            let fold=sin(5*x+seed)*sin(6*z-seed+2*y)
            let lump=1+grain*(fold+0.41*sin(10*x+3*z+seed)*cos(11*z+4*y))
            let q=V3(x*lump,y*lump,z*lump)
            return(c+rotation.act(q*size),q*size)
        }
        weld(start,n,n/2)
        for i in 0...n {
            vertices[start+i].n=V4(0,1,0,0)
            vertices[start+i+n/2*(n+1)].n=V4(0,-1,0,0)
        }
        tag(start,seed)
    }

    static func base(_ scene:Int)->Mesh{
        var m=Mesh()
        m.box(V3(0,-47,0),V3(3500,10,3500),0,0)
        if scene==1 || scene==2 {
            m.box(V3(0,-23,0),V3(460,36,406),7,3)
            m.lathe([V2(145,-5),V2(144,-3),V2(142,-3),V2(140,-5)],5)
        }else if scene != 6 {
            m.box(V3(0,scene>=5 && scene<=7 ? -20.5:-22.5,0),V3(scene==4 ? 1970:688,39,502),6,1)
            for i in 0...3 {
                let j=Float(i)
                m.box(V3(-424-j,-38+4*j,18+j),V3(205,5,631),2,2,yaw:-0.18)
            }
        }
        return m
    }

    static func stillLife(_ scene:Int)->Mesh{
        var m=Mesh()
        var rnd=Seed(state:16388)
        func bowl(_ x:Float,_ z:Float,_ r:Float,_ code:Int) {
            let at=V3(x,0,z)
            m.lathe([V2(0,-3),V2(r*0.68,-3),V2(r*0.75,-2),V2(r*0.81,3),
                     V2(r*0.88,11),V2(r*0.96,28),V2(r,45),V2(r-1,46.8),
                     V2(r-3,47),V2(r-4,46),V2(r-5,41),V2(r*0.82,13),V2(r*0.74,3),V2(0,3)],6,160,at:at)
            if code==10 || code==12 || code==17 || code==19 {
                m.grid(192,26,code){u,v in
                    let a=u*2*Float.pi,rr=max(0.0001,r*0.917*v)
                    let p=V3(rr*cos(a),31.5+0.69*pow(v,42),rr*sin(a))
                    return(at+p,p)
                }
            }
            if code==10 {
                m.blob(at+V3(0,31,0),V3(r*0.86,r*0.39,r*0.86),10,1.06,0.048,2,80)
            }
            if code==12 {
                for i in 0...2 {
                    let a=Float(i)*2.094-0.2
                    m.blob(at+V3(cos(a)*r*0.42,34,sin(a)*r*0.42),V3(19,12,19),11,0.97,0.015,Float(i),60)
                }
            }
            if code==18{
                m.box(at+V3(0,16,0),V3(54,25,42),2,18,yaw:-0.31)
            }
            if code==13 || code==14 {
                let count=code==13 ? 284:455
                for i in 0..<count {
                    let scale=rnd.unit(),angle=rnd.unit()*6.283,rad=sqrt(scale)*r*0.78
                    let y=34+rnd.unit()*16+(1-scale)*16
                    let pos=at+V3(cos(angle)*rad,y,sin(angle)*rad)
                    if code==13 {
                        m.blob(pos,V3(10,6,5),13,0.72,0.20,Float(i),18)
                    }else{
                        m.blob(pos,V3(3.55,3.9,3.6),14+i%3,0.37,0.08,Float(i),12)
                    }
                }
            }
        }
        if scene==8 {
            // Flour well and three yolks on the board.
            m.lathe([V2(0,-3),V2(129,-3),V2(108,4),V2(85,20),V2(77,26),V2(68,28),V2(55,25),
                     V2(50,21),V2(44,10),V2(25,3),V2(0,2)],10)
            m.blob(V3(0,9,0),V3(50,7,47),12,0.82,0.025,1,96)
            for i in 0...2{
                let a=Float(i)*2.094+0.13
                m.blob(V3(cos(a)*24,19,sin(a)*24),V3(19,14,19),11,1,0.012,Float(i),64)
            }
            for i in 0..<315{
                let a=rnd.unit()*6.283,rad=106+rnd.unit()*55
                let q=0.5+1.3*rnd.unit()
                m.blob(V3(cos(a)*rad,-2.6,sin(a)*rad),V3(q,q*0.57,q),10,1,0.12,Float(i),8)
            }
            m.lathe([V2(0,-166),V2(18,-166),V2(21,-163),V2(21,163),V2(18,166),V2(0,166)],7,120){p in
                V3(-161+p.x,18+p.z,p.y+42)
            }
        }else if scene==9 {
            bowl(-110,35,62,18);bowl(13,-73,78,10);bowl(85,74,78,19)
        }else{
            bowl(-176,-67,76,13);bowl(-20,-75,70,14);bowl(143,-66,84,17)
            bowl(-220,91,58,18);bowl(-80,91,75,10);bowl(78,91,65,12);bowl(220,89,66,19)
        }
        return m
    }

    static func kettle(_ white:Bool)->Mesh{
        var m=Mesh()
        let r:Float=white ? 90:120,h:Float=white ? 90:100
        // Rolled steel wall, weighted base, a turned cherry handle and rivets.
        m.lathe([V2(0,-3),V2(r-9,-3),V2(r-3,-2),V2(r+1,2),V2(r+2,8),V2(r+2,h-4),
                 V2(r+3,h-1),V2(r+2.5,h),V2(r+1,h+0.3),V2(r,h),V2(r,h-2),
                 V2(r,9),V2(r-1,5),V2(r-4,1),V2(r-8,0),V2(0,0)],5,320)
        let spin=simd_quatf(angle:0.82,axis:V3(0,1,0))
        func handle(_ p:V3)->V3{spin.act(V3(r+0.96*p.y-0.28*p.x,h-22+0.28*p.y+0.96*p.x,p.z))}
        m.lathe([V2(0,-2),V2(13,-2),V2(14,4),V2(9,20),V2(9,43),V2(14,48)],5,72,transform:handle)
        m.lathe([V2(0,43),V2(12,43),V2(13,50),V2(15,173),V2(16,205),V2(12,212),V2(0,213)],7,76,transform:handle)
        for s:Float in [-1,1]{
            m.blob(spin.act(V3(r-1,h-22,8*s)),V3(2.2,3.3,3.3),5,0.87)
        }
        let surface=white ? 26:25
        m.grid(256,104,surface){u,v in
            let a=2*Float.pi*u,rr=max(0.0001,v*r)
            let p=V3(cos(a)*rr,0,sin(a)*rr)
            return(p,p)
        }
        if white {
            m.box(V3(0,0,0),V3(54,25,42),3,27,yaw:-0.31)
        }
        var rng=Seed(state:19110)
        func pieces(_ n:Int,_ code:Int) {
            for i in 0..<n{
                let angle=2.3999632*Float(i)+rng.unit()*0.23
                let q=sqrt((Float(i)+0.5)/Float(n))*(r-6)
                let wide=0.78+0.42*rng.unit()
                let tall=0.76+0.53*rng.unit()
                let at=V3(q*cos(angle),rng.unit(),q*sin(angle))
                let start=m.vertices.count
                let mat=code==29 ? 29+i%3:code
                let size=V3(wide,tall,0.87)
                m.blob(V3.zero,size,mat,mat==28 ? 0.69:0.41,mat==28 ? 0.22:0.08,Float(i),mat==28 ? 16:12)
                for k in start..<m.vertices.count {m.vertices[k].data=V4(at,Float(i))}
            }
        }
        if white {pieces(119,32)}
        else {pieces(436,28);pieces(640,29)}
        // The stirring paths are illustrative glyphs for the recorded drive.
        if white{
            m.lathe([V2(0,51),V2(8,52),V2(9,64),V2(8,75),V2(7,222),V2(5,228),V2(0,228)],33,42)
            for i in 0..<6{
                let a=Float(i)*Float.pi/6
                m.grid(100,8,33){u,v in
                    let t=u*2*Float.pi
                    let b=v*2*Float.pi
                    let local=V3((16+0.76*cos(b))*sin(t),(28+0.76*cos(b))*cos(t)+29,0.76*sin(b))
                    return(simd_quatf(angle:a,axis:V3(0,1,0)).act(local),local)
                }
            }
        }else{
            m.blob(V3(0,21,0),V3(17,21,5),34,0.71,0)
            m.lathe([V2(0,31),V2(6,32),V2(5,65),V2(8,202),V2(9,223),V2(7,228),V2(0,229)],34,56)
        }
        return m
    }

    static func dough(_ sheet:Bool)->Mesh{
        var m=Mesh()
        if !sheet {
            m.blob(V3.zero,V3(1,1,1),21,0.88,0.02,1,112)
            for i in 0..<121{
                let phi=Float(i)*2.4,r=sqrt(Float(i))*7
                m.blob(V3(r*sin(phi),0,r*cos(phi)),V3(4,3,5),41,0.71,0.15,Float(i),12)
            }
        }else{
            for i in 0..<6{
                let start=m.vertices.count
                m.box(V3(0,0.5,0),V3(1,1,1),0.012,22)
                m.tag(start,Float(i))
            }
            func roll(_ p:V3)->V3{V3(p.x,p.z+21,p.y)}
            m.lathe([V2(0,-181),V2(9,-181),V2(10,-177),V2(9,-119),V2(17,-118),
                     V2(21,-114),V2(21,114),V2(17,118),V2(9,119),V2(10,177),V2(9,181),V2(0,181)],23,120,transform:roll)
        }
        return m
    }

    static func stack(_ data:[Cell],_ separated:Bool)->Mesh{
        var m=Mesh()
        for i in data.indices.reversed() {
            let from=m.vertices.count
            let first=i==0 || data[i].span.z != data[i-1].span.z
            let last=i+1==data.count || data[i].span.z != data[i+1].span.z
            if i+1==data.count || (separated && last) {
                let n=i+1==data.count ? 400:28
                m.grid(n,n/2,35){u,v in
                    let p=V3(300*u-150,1,200*v-100);return(p,p)
                }
            }
            if separated && first {m.grid(16,8,38){u,v in
                let p=V3(300*u-150,0,200*v-100);return(p,p)
            }}
            m.grid(420,2,36){u,v in
                let p=V3(300*u-150,v,100);return(p,p)
            }
            for side:Float in [-1,1]{
                m.grid(80,2,37){u,v in
                    let p=V3(side*150,v,200*u-100);return(p,p)
                }
            }
            m.tag(from,Float(i))
        }
        return m
    }
    static func dish()->Mesh{
        var m=Mesh()
        m.box(V3(0,-0.5,0),V3(302,1,202),0.44,9)
        for s:Float in [-1,1]{
            m.box(V3(s*150.5,25,0),V3(1,52,202),0.47,9)
            let rail=m.vertices.count
            m.box(V3(0,25,s*100.5),V3(300,52,1),0.47,9)
            m.tag(rail,s>0 ? 1:0)
            m.box(V3(s*168,47,0),V3(38,6,102),2,9)
        }
        return m
    }
    static func oven()->Mesh{
        var m=Mesh()
        m.box(V3(0,118,-295),V3(632,410,12),4,8)
        for s:Float in [-1,1]{
            m.box(V3(s*310,123,0),V3(13,410,594),4,8)
            for i in 0..<4 {m.box(V3(s*285,Float(i)*72-17,0),V3(40,9,532),4,5)}
        }
        for i in -13...13 {
            let x=Float(i)*21
            m.lathe([V2(0,-235),V2(2.8,-235),V2(2.8,235),V2(0,235)],5,24){p in V3(x+p.x,p.z-3.8,p.y)}
        }
        m.box(V3(0,-9,233),V3(573,6,6),2.5,5)
        m.box(V3(0,-9,-233),V3(573,6,6),2.5,5)
        return m
    }
}
