import Foundation
import simd

extension Mesh {
    // 0–9 are fixed kitchen parts. 10–19 move with the steel. The handle and
    // rivets are illustrative. Collision geometry is the inner paraboloid.
    static func kitchen()->Mesh{
        var m=Mesh()
        m.box(V3(0,-74,0),V3(6800,12,6800),1,0)
        m.box(V3(0,-54,0),V3(445,29,442),7,1)
        m.box(V3(0,-43,0),V3(447,7,444),3,2)
        m.lathe([V2(142,-41),V2(145,-38),V2(144,-36),V2(120,-34),V2(113,-11),V2(106,-11),V2(100,-28),V2(52,-33)],1)
        m.lathe([V2(76,-31),V2(80,-16),V2(70,-16),V2(68,-31)],3)
        for i in 0..<8 {
            let a=Float(i)*Float.pi/4
            m.box(V3(cos(a)*121,-16,-sin(a)*121),V3(47,21,11),4,1,yaw:a)
        }
        for i in 0...3 {
            let t=Float(i)
            m.box(V3(-334+t*2,-64+t*5,18-t*2),V3(142,5,448),2,4,yaw:-0.17)
        }
        return m
    }

    static func basin(_ radius:Float, _ height:Float)->Mesh{
        var m=Mesh()
        func point(_ r:Float)->V2{ V2(r,height*r*r/(radius*radius)) }
        var profile=(0...128).map{point(max(0.001,radius*Float($0)/128))}
        for i in 1...12 {
            let a=Float(i)*Float.pi/12
            profile.append(V2(radius+0.9-0.9*cos(a),height+0.9*sin(a)))
        }
        for i in (0..<128).reversed(){
            let r=radius*Float(i)/128
            let n=normalize(V2(2*height*r/(radius*radius),-1))
            profile.append(point(r)+n*1.5)
        }
        m.lathe(profile,10,320)
        let rot=simd_quatf(angle:0.58,axis:V3(0,1,0))
        let tangent=simd_quatf(angle:-1.24,axis:V3(0,0,1))
        let anchor=V3(radius-4,height-17,0)
        func at(_ p:V3)->V3 {rot.act(anchor+tangent.act(p))}
        m.lathe([V2(1,-5),V2(17,0),V2(17,21),V2(14,36),V2(13,56),V2(12,62)],11,86,transform:at)
        m.lathe([V2(16,40),V2(17,42),V2(18,68),V2(17,72),V2(13,73)],12,86,transform:at)
        m.lathe([V2(14,68),V2(16,72),V2(15,92),V2(15,132),V2(17,178),V2(18,195),
                 V2(17,204),V2(15,208),V2(8,210),V2(0,211)],13,86,transform:at)
        m.lathe([V2(16,180),V2(18,181),V2(18,185),V2(16,186)],12,86,transform:at)
        for side:Float in [-1,1]{
            let x=radius-15
            m.lathe([V2(0,-2),V2(4,-2),V2(5,0),V2(4.5,1),V2(3.5,1.65),V2(0,2)],12,42){p in
                let v=simd_quatf(angle:0.74,axis:V3(0,0,1)).act(p)
                return rot.act(V3(x,point(x).y+0.48,side*10)+v)
            }
            m.box(rot.act(V3(-radius-10,height-7,side*39)),V3(40,10,11),4,11,yaw:0.58)
        }
        m.box(rot.act(V3(-radius-31,height-7,0)),V3(16,14,94),6,11,yaw:0.58)
        for i in m.vertices.indices {
            let p=m.vertices[i].p
            let q=rot.inverse.act(V3(p.x,p.y,p.z))
            m.vertices[i].data=V4(tangent.inverse.act(q-anchor),0)
        }
        return m
    }
    // Local (across, vertical, behind) coordinates. The blade follows the
    // recorded footprint, clearance, 0.30 slope and the local steel contour.
    static func scraper(_ width:Float,_ length:Float)->Mesh{
        var m=Mesh()
        for side:Float in [-1,1]{
            m.grid(28,18,21){ u,v in
                let p=V3((u-0.5)*width,side<0 ? -0.8:0,length*v)
                return (p,p)
            }
            m.grid(18,1,21){u,v in
                let p=V3(side*width*0.5,(v-1)*0.8,u*length)
                return(p,p)
            }
            m.grid(28,1,21){u,v in
                let p=V3((u-0.5)*width,(v-1)*0.8,side<0 ? 0:length)
                return (p,p)
            }
        }
        func grip(_ p:V3)->V3 {
            V3(p.x,0.78*p.y+0.626*p.z+3,length+0.626*p.y-0.78*p.z-5)
        }
        m.lathe([V2(0,-4),V2(9,-2),V2(9,3),V2(5,17),V2(5,108),V2(10,114),V2(10,129)],22,48,transform:grip)
        m.lathe([V2(9,128),V2(10,129),V2(11,171),V2(13,255),V2(11,266),V2(0,270)],23,48,transform:grip)
        for i in m.vertices.indices {
            let p=m.vertices[i].p
            m.vertices[i].data=V4(p.x,p.y,p.z,0)
        }
        return m
    }

    static func pieces(_ record:Record)->Mesh{
        var m=Mesh()
        var rng=Seed(state:428761)
        for i in 0..<record.count{
            let start=m.vertices.count
            let kind=Int(record.rows[i*5+1].z.rounded())
            let phi=rng.unit()*6.283
            let bend:Float=(kind==0 ? 0.09:kind==3 ? 0.435:0.16)*(rng.unit()>0.5 ? 1:-1)
            let span:Float=1.04+0.19*rng.unit()
            let cut:Float=(rng.unit()-0.5)*0.54
            let taper:Float=(rng.unit()-0.5)*0.42
            let arch:Float=(rng.unit()-0.5)*0.5
            let coarse:Float=kind==0 ? 0.127:0.049
            let hp:Float=kind==0 ? 0.53:kind==3 ? 0.385:0.41
            func signed(_ a:Float,_ x:Float)->Float{copysign(pow(abs(a),x),a)}
            m.grid(40,24,20){ u,v in
                let a=(u==1 ? 0:u)*Float.pi*2, b=sin((v-0.5)*Float.pi)*(Float.pi*0.5)
                let cap:Float=v==0 || v==1 ? 0:pow(abs(cos(b)),0.31)
                let X=signed(cos(a),hp)*cap
                let Z=signed(sin(a),hp)*cap
                let Y=signed(sin(b),0.31)
                let roll=sin(3*X+phi)+0.35*sin(8*X-phi)
                let wave=sin(5*Z-phi)*sin(6*X+2*Y+phi)
                let x=span*X+Z*cut*(0.77+0.23*X)+coarse*wave
                let z=Z*(0.84/span)*(1+taper*X+0.088*roll+coarse*wave)+bend*(X*X-0.39)
                let rib=sin(12*Z+0.86*X+phi)
                let y=Y*(0.96+coarse*wave+0.059*rib)+(0.037+coarse)*roll+arch*Z+0.126*X*Z
                return (V3(x,y,z),V3(X,Y,Z))
            }
            // Weld the UV seam and poles for normal interpolation. Grid wraps
            // clockwise about y, so the stored normals point into the mesh.
            for row in 0...24 {
                let first=start+row*41
                if row==0 || row==24 {
                    let n=V4(0,row==0 ? 1:-1,0,0)
                    for k in first...(first+40) {m.vertices[k].n=n}
                } else {
                    let n=normalize(m.vertices[first].n+m.vertices[first+40].n)
                    m.vertices[first].n=n
                    m.vertices[first+40].n=n
                }
            }
            for j in start..<m.vertices.count {
                m.vertices[j].data.w=Float(i)
            }
        }
        return m
    }
}
