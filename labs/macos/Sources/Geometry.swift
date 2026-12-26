import Foundation
import simd

typealias V2 = SIMD2<Float>
typealias V3 = SIMD3<Float>
typealias V4 = SIMD4<Float>

func saturate(_ x: Float) -> Float { min(1,max(0,x)) }
func smooth(_ a: Float, _ b: Float, _ x: Float) -> Float {
    let t = saturate((x-a)/(b-a))
    return t*t*(3-2*t)
}
struct Seed {
    var state: UInt32
    mutating func unit() -> Float {
        state = state &* 1664525 &+ 1013904223
        return Float(state >> 8)/16777216
    }
}

struct Vertex {
    var p, n, data: V4
}
/// Physical display scale is millimetres. y is up. UV and the fourth datum
/// encode material coordinates, independent of orbit angle or output resolution.
struct Mesh {
    var vertices = [Vertex]()
    var indices = [UInt32]()
    mutating func grid(_ nx: Int, _ ny: Int, _ material: Int,
                       _ f: (Float,Float)->(V3,V3)) {
        let start = vertices.count
        for j in 0...ny {
            for i in 0...nx {
                let (v, params) = f(Float(i)/Float(nx),Float(j)/Float(ny))
                vertices.append(Vertex(p:V4(v, Float(material)),n:.zero,data:V4(params,0)))
            }
        }
        for j in 0...ny {
            for i in 0...nx {
                let a = start+j*(nx+1)+i
                let dx = vertices[a+(i==nx ? 0:1)].p - vertices[a-(i==0 ? 0:1)].p
                let dy = vertices[a+(j==ny ? 0:nx+1)].p - vertices[a-(j==0 ? 0:nx+1)].p
                var n = cross(V3(dx.x,dx.y,dx.z),V3(dy.x,dy.y,dy.z))
                if length_squared(n) < 1e-20 { n = V3(0,1,0) }
                vertices[a].n = V4(normalize(n),0)
                if i<nx && j<ny {
                    let q = UInt32(a), r = UInt32(a+nx+1)
                    indices.append(contentsOf:[q,r,q+1,r,r+1,q+1])
                }
            }
        }
    }
    mutating func lathe(_ profile: [V2], _ material: Int, _ sides: Int = 160,
                        at: V3 = .zero, transform: (V3)->V3 = {$0}) {
        grid(sides,profile.count-1,material) { u,v in
            let a = u*2*Float.pi
            let pt = profile[Int((v*Float(profile.count-1)).rounded())]
            return (transform(at+V3(pt.x*cos(a),pt.y,pt.x*sin(a))),V3(u,v,0))
        }
    }
    mutating func box(_ center: V3, _ size: V3, _ radius: Float, _ material: Int, yaw: Float = 0) {
        let r = min(radius,min(size.x,min(size.y,size.z))*0.49)
        let inner = size*0.5 - V3(repeating:r)
        let rotation = simd_quatf(angle:yaw,axis:V3(0,1,0))
        let divisions = r>0 ? 10 : 1
        for axis in 0..<3 {
            for side: Float in [-1,1] {
                grid(divisions,divisions,material) { u,v in
                    let a=(axis+1)%3,b=(axis+2)%3
                    var p=V3.zero
                    p[axis] = size[axis]*0.5*side
                    func coord(_ s: Float,_ k: Int) -> Float {
                        if r==0 {return (s-0.5)*size[k]}
                        let edge = min(s,1-s)
                        return (s<0.5 ? -1:1)*(0.5*size[k]-r*edge/0.4)
                    }
                    p[a]=coord(u,a);p[b]=coord(v,b)
                    if r>0 {
                        let q = simd_clamp(p,-inner,inner)
                        p = q + normalize(p-q)*r
                    }
                    return (center+rotation.act(p),V3(u,v,0))
                }
            }
        }
    }
    static func station() -> Mesh {
        var m=Mesh()
        // Countertop, induction glass, brushed steel edge, inset concentric element.
        m.box(V3(0,-43,0),V3(6400,18,6400),1,0)
        m.box(V3(0,-25,0),V3(379,18,398),6,2)
        m.box(V3(0,-13,0),V3(382,8,401),4,1)
        m.lathe([V2(97,-8.9),V2(136,-8.9)],3)
        // A filleted cast-iron skillet with two subtle pouring lips.
        let profile: [V2] = [V2(0.01,0),V2(99,0),V2(105,0.03),V2(111,0.5),V2(116,1.9),
            V2(120,4.8),V2(123,9.5),V2(126,17),V2(130,28),V2(133.5,36),
            V2(134.7,38.5),V2(135.4,39.2),V2(136.5,39.45),V2(137.8,39.3),V2(138.8,38.7),
            V2(139.2,37.6),V2(138.6,35.3),V2(135,26),V2(128,7),V2(125,0),
            V2(121,-4.8),V2(115,-8.6),V2(110,-9),V2(0.01,-9)]
        let angle:Float=0.71
        m.lathe(profile,4,256) { p in
            let q=abs(cos(atan2(p.z,p.x)+angle))
            let lip=smooth(4,39,p.y)*exp(-q*q*52)
            return V3(p.x*(1+0.057*lip),p.y-1.8*lip,p.z*(1+0.057*lip))
        }
        let rot=simd_quatf(angle:angle,axis:V3(0,1,0))
        // Hand-fitted ferrule, oiled walnut handle and end ring.
        func along(_ x:Float,_ y:Float) -> V3 {rot.act(V3(x,y,0))}
        m.box(along(148,24),V3(35,18,39),7,4,yaw:angle)
        m.box(along(172,29),V3(32,21,27),8,2,yaw:angle)
        m.box(along(241,32),V3(128,27,35),12,6,yaw:angle)
        m.box(along(180,31),V3(9,27.5,36),4,2,yaw:angle)
        m.box(along(302,32),V3(9,26,34),4,2,yaw:angle)
        for dz: Float in [-12,12] {
            m.lathe([V2(0.01,-2.4),V2(3,-2.1),V2(4.3,-0.8),V2(4.5,0),V2(4.3,2.5)],2,40) { p in
                rot.act(V3(127+p.y,23+p.x,dz+p.z))
            }
        }
        m.box(along(-163,25),V3(16,15,76),6,4,yaw:angle)
        for z:Float in [-31,31] {
            m.box(rot.act(V3(-144,24,z)),V3(39,15,14),6,4,yaw:angle)
        }
        // Thick end-grain board and a shallow perimeter channel in the material.
        m.box(V3(351,-17,0),V3(280,34,352),7,5)
        // Folded cloth. The thread pattern runs in object space.
        for i in 0...2 {
            let offset = Float(i)
            m.box(V3(-277+offset*2,-31+offset*5,28-offset*2),V3(139,5,395),2,7,yaw:-0.24)
        }
        // Edge of a ceramic pinch bowl, salt crystals.
        m.lathe([V2(0.1,0),V2(19,0),V2(26,4),V2(34,18),V2(39,36),V2(39,40),V2(37,41),
                 V2(35,40),V2(30,20),V2(24,10),V2(0.1,9)],8,80,at:V3(247,0,-111))
        m.lathe([V2(0.1,27),V2(16,26),V2(33,22)],9,80,at:V3(247,0,-111))
        return m
    }

    /// Longitudinal slices through smoothly varying, procedurally scalloped outlines.
    /// A section is a clipping plane with a new visible wall, never a cut in the solver.
    static func food(_ sample: String, seed: UInt32, depth: Float, cut: Bool, whiteDepths:V2=V2(2,5)) -> Mesh {
        var mesh=Mesh()
        var rng=Seed(state:seed)
        let phase = rng.unit()*6.28, tilt = rng.unit()*0.45 - 0.225
        let egg = sample=="egg", steak = sample=="steak"
        let kind = egg ? 10 : (steak ? 12:11)
        let slices=egg ? 200 : 164
        for piece in 0..<(kind==11 ? 2:1) {
            let phi = phase+Float(piece)*3.7
            let spanX:Float = egg ? 59 : (steak ? 65:76)
            let halfWidth:Float = egg ? 52 : (steak ? 46:15.5)
            let zOffset:Float = kind==11 ? (piece==1 ? 20:-20) : 0
            let bevel:Float = egg ? 0.9 : (steak ? 4:0.84)
            let spin = tilt+(steak ? 0.17 : (egg ? 0.04 : -0.29+0.11*Float(piece)))
            let rot=simd_quatf(angle:spin,axis:V3(0,1,0))
            func point(_ a:Float,_ b:Float,_ side:Float,_ inset:Float) -> (V3,V3) {
                let s=a*2-1, v=b*2-1
                let theta = s*1.570706
                let u=sin(theta), cap=max(0.0001,cos(theta))
                let edge=pow(cap,egg ? 1.0 : (steak ? 0.76:0.30))
                var x = u*(spanX-inset)
                var z = v*(halfWidth-inset)*edge
                var y:Float = depth, bottom:Float = 0.11
                var parameter = V3(u,v,side)
                if egg {
                    let radial = sqrt(u*u + v*v*edge*edge)
                    let angle = atan2(z,x)
                    var wobble = sin(angle*3+phi)*0.084+sin(angle*5-0.7)*0.063
                    wobble += cos(angle*9+phi)*0.042+sin(angle*14+1.8)*0.022
                    wobble += cos(angle*19-phi)*0.010 + sin(angle*31+1.5)*0.006
                    let scale = 1+smooth(0.18,1,radial)*wobble
                    x *= scale; z *= scale
                    let r=length(V2(x+5,z+4))
                    let thin=whiteDepths.x*0.77
                    let base=thin+(whiteDepths.y*0.92-thin)*(1-smooth(0.39,0.81,radial))
                    let crown=max(0,depth-whiteDepths.y*0.92)*pow(max(0,1-pow(min(1,r/21.3),2.42)),0.8)
                    y=base+crown
                    y += 0.13*sin(x*0.47+phi)*sin(z*0.34)*smooth(20,28,r)
                    y += 0.16*sin(angle*8)*smooth(0.82,0.99,radial)
                    parameter = V3(radial,r,side)
                } else if steak {
                    let g=atan2(z,x)
                    let bend=sin(4*u+phi)*4.6+sin(u*7)*2.1
                    let rr=length(V2(u,v*edge))
                    let rough=(sin(7*g+phi)*1.5+cos(13*g)*0.78+sin(g*21)*0.49)*smooth(0.6,0.98,rr)
                    z *= (1-0.22*u+0.16*sin(4*u+phi)+0.06*cos(u*10))
                    z += bend+sin(g)*rough
                    x += z*0.084+cos(g)*rough
                    y += 1.37*sin(3*u+phi)*cos(z*0.078)+0.56*sin(x*0.32)*cos(z*0.24)
                    y += 0.078*sin(x*0.94-z*0.3+phi)*sin(z*0.97)
                    y += 0.046*sin(x*1.39+z*1.25)*cos(z*1.55)
                } else {
                    z *= 1+0.10*sin(x*0.18+phi)+0.04*cos(x*0.46-phi)
                    z += sin(x*0.076+phi)*2.4+0.6*cos(x*0.28)
                    x += sin(4*v+phi)*0.95 + 0.45*cos(12*v)
                    let ripple=sin(x*0.17+v*0.9+phi)+0.22*cos(x*0.57+v*3)
                    bottom += (0.6+0.4*v*v)*max(0,ripple)*1.8
                    y += 0.27*cos(x*0.31+z*0.48)+0.22*sin(z*0.73-phi)
                    parameter = V3(u+Float(piece)*3,v,side)
                }
                let py = bottom + (y-bottom*0.1)*side
                let pos = rot.act(V3(x,py,z))+V3(0,0,zOffset)
                return (pos,parameter)
            }
            // Top and underside with a continuous edge bevel.
            let front:Float = cut ? 0.5:1
            for upper in [true,false] {
                mesh.grid(slices,kind==11 ? 54:160,kind) { a,b in
                    point(a,b*front,upper ? 1:0,bevel)
                }
            }
            func sideWall(_ edge:Int) {
                let cross = cut && edge==1
                mesh.grid(edge<2 ? slices:84,14, cross ? kind+10:kind) { a,t in
                    let q = edge==0 ? Float(0):front
                    let x = edge<2 ? a : (edge==2 ? 0:1)
                    let z = edge<2 ? q : a*front
                    let h = 0.5-0.5*cos(Float.pi*t)
                    let arc = smooth(0,0.32,min(t,1-t))
                    return point(x,z,h,cross ? bevel:bevel*(1-arc))
                }
            }
            for edge in 0...3 {sideWall(edge)}
        }
        return mesh
    }
}

/// Material coordinates for an extruded strip. The circumferential bevel and a seeded
/// lateral outline are cosmetic. The longitudinal mesh includes every mechanical knot.
/// y is a fraction through the section. No vertex here prescribes a vertical displacement.
extension Mesh {
    static func sweep(intervals:Int, copies:Int, appearance:Int, seed:UInt32, cut:Bool) -> Mesh {
        precondition(intervals>0 && copies>0)
        var mesh=Mesh()
        var rng=Seed(state:seed)
        let slices=intervals*max(1,(192+intervals-1)/intervals)
        let lanes=copies>1 ? 48:100
        for piece in 0..<copies {
            let phase=rng.unit()*2*Float.pi
            let start=mesh.vertices.count
            let front:Float=cut ? 0:1
            // A material boundary owns a single position on all incident surfaces.
            // In particular, the section wall uses exactly the visible top and base edges.
            func point(_ u:Float, _ side:Float, _ t:Float) -> (V3,V3) {
                let h=0.5-0.5*cos(Float.pi*t)
                let fillet=1-smooth(0,0.24,min(t,1-t))
                let s=2*u-1
                if copies==1 {
                    // The calculation resolves axial stations, not the outline
                    // within a station. Round the planform of the single cut in
                    // reference coordinates. Every mechanical x and y survives.
                    let cap=pow(max(0.0002,1-s*s),0.36)
                    let bend=0.114*sin(4*s+phase)+0.059*sin(7*s)
                    let wave=1-0.16*s+0.13*sin(4*s+phase)+0.045*cos(10*s)
                    let edge=sin(23*s+phase)*0.018+0.014*cos(39*s+0.51)
                    let sideWidth=cap*(1.20*wave+edge)
                    let cross=side*sideWidth*(1-fillet*0.095)+bend
                    return (V3(u,h,cross),V3(s,cross,h))
                }
                let y=side*(1-fillet*0.052)
                let lip=smooth(0.89,1,abs(s))
                let detail=sin(5*s+phase)*0.035+sin(14*s-0.2)*0.030+cos(36*s+phase)*0.014
                let cap=1-sqrt(max(0.001,1-pow(smooth(0.93,1,abs(s)),2)))
                let width=1+detail-lip*0.06-cap*0.17
                let mid=cos(5.4*s-0.8+phase)*0.075+sin(11*s+phase)*0.026
                return (V3(u,h,mid+width*y),V3(s,side,h))
            }
            for cap:Float in [0,1] {
                mesh.grid(slices,lanes,appearance) { a,b in
                    point(a,b*(front+1)-1,cap)
                }
            }
            for end:Float in [0,1] {
                mesh.grid(lanes,16,appearance) { b,t in
                    point(end,b*(front+1)-1,t)
                }
            }
            for side:Float in [-1,front] {
                mesh.grid(slices,16,side==0 ? appearance+10:appearance) { a,t in
                    point(a,side,t)
                }
            }
            for i in start..<mesh.vertices.count {
                mesh.vertices[i].data.w = Float(2*piece-copies+1)
            }
        }
        return mesh
    }
}

extension Mesh {
    /// Cutaway electric oven in mm. The walls, lamp, rails and stone depict
    /// prescribed boundaries. None of them is a second thermal inventory.
    static func chamber() -> Mesh {
        var m=Mesh()
        // Enamel lining. The top and door are open to the inspection camera.
        m.box(V3(0,-141,0),V3(3600,12,3600),3,42)
        m.box(V3(0,50,-209),V3(430,390,9),4,42)
        for side:Float in [-1,1] {
            m.box(V3(side*211,50,0),V3(10,390,418),4,42)
            m.box(V3(side*210,45,206),V3(20,378,10),3,44)
            // Pressed runner grooves, raised chrome lips and inset handle.
            for shelf in -2...4 {
                let y = Float(shelf)*48 - 24
                m.box(V3(side*203,y,0),V3(12,16,375),6,42)
                m.box(V3(side*197,y+4,0),V3(8,5,362),2.45,44)
            }
            m.box(V3(side*185,69,-198),V3(10,301,9),4,42)
        }
        // Rear vent. Raised cowl, perforated disc, bright seal and axle.
        m.box(V3(0,85,-202),V3(260,201,6),2.9,42)
        func fan(_ profile:[V2],_ tag:Int) {
            m.lathe(profile,tag,128) { p in V3(p.x,84+p.z,p.y-198) }
        }
        fan([V2(98,0),V2(96,2),V2(94,5),V2(91,6),V2(89,6),V2(88,3),V2(85,2)],42)
        fan([V2(85,2),V2(83,4),V2(82,5),V2(80,4),V2(79,1)],44)
        fan([V2(80,1),V2(58,3),V2(20,5),V2(0.01,5)],43)
        fan([V2(16,5),V2(14,9),V2(11,11),V2(0.01,12)],44)
        for side:Float in [-1,1] {
            for y:Float in [-2,172] {
                m.lathe([V2(4,0),V2(3,2),V2(0.01,2)],44,22) { p in
                    V3(side*116+p.x,y+p.z,p.y-199)
                }
            }
            // Frosted inspection lamps behind a stainless surround.
            m.box(V3(side*154,88,-201),V3(34,103,14),6,44)
            m.box(V3(side*154,88,-193),V3(25,88,9),4,45)
            for j in -2...2 {
                m.box(V3(side*154,88+Float(j)*17,-188),V3(28,1.8,2),0.86,44)
            }
        }
        // Polished rack with parallel cross members.
        for j in -11...11 {
            let a=Float(j)*15.8
            m.lathe([V2(0.01,-168),V2(1.8,-168),V2(1.8,168),V2(0.01,168)],44,12) { p in
                V3(a+p.x,p.z-19,p.y)
            }
        }
        for z:Float in [-170,170] {
            m.lathe([V2(0.01,-194),V2(3.7,-194),V2(3.7,194),V2(0.01,194)],44,20) {
                p in V3(p.y,p.z-19,p.x+z)
            }
        }
        for x:Float in [-193,193] {
            m.box(V3(x,-19,0),V3(7,7,345),3.4,44)
        }
        m.box(V3(0,-15.5,0),V3(324,3,264),1.48,41)
        for side:Float in [-1,1] {
            m.box(V3(side*160,-9,0),V3(4,15,263),1.94,41)
            m.box(V3(0,-9,side*130),V3(324,15,4),1.94,41)
            m.box(V3(side*168,-2,0),V3(17,4,121),1.92,41)
        }
        m.box(V3(0,-7,0),V3(293,14,232),4,40)
        return m
    }

    /// One axial profile on a rounded footprint. The equivalent circular
    /// face and maximum depth come from the solver, while the shoulder,
    /// surface relief and three shallow scores are fixed cosmetic detail.
    /// The mesh is cached in reference millimetres. Every view uses the
    /// same material coordinates and the current stretch at the GPU.
    static func loaf(seed:UInt32, face:Float, depth:Float, cut:Bool) -> Mesh {
        var mesh=Mesh()
        var rng=Seed(state:seed)
        _=rng.unit()
        let phase=rng.unit()*6.28318
        let radius=sqrt(face/Float.pi)
        let aspect:Float=1.095+rng.unit()*0.06
        let tilt:Float = 0.36+rng.unit()*0.18
        let nx=224, nz=cut ? 84:168
        func profile(_ a:Float,_ b:Float)->(point:V3,scar:Float) {
            let x=sin((a-0.5)*Float.pi)
            let z=sin((b-0.5)*Float.pi)*sqrt(max(0,1-x*x))
            let r2=min(1,x*x+z*z)
            let r=sqrt(r2)
            let angle=atan2(z,x)
            let waviness=sin(3*angle+phase)*0.018+cos(7*angle+0.3)*0.012
            let edge=cos(13*angle+phase)*0.005+cos(21*angle-phase)*0.002
            let size=radius*(1+r2*(waviness+edge))
            let px=x*size*aspect
            let pz=z*size/aspect
            let dome:Float = (b==0 || b==1) ? 0:pow(max(0,1-r2*r),Float(0.47))
            let irregular=sin(px*0.115+phase)*sin(pz*0.13-phase)*0.016
                + sin(px*0.64+pz*0.18)*cos(pz*0.5)*0.004
            let w=x+tilt*z+z*z*0.23+sin(z*7+phase)*0.024
            let slit=max(-1,min(1,(w*2.38).rounded()))
            let tangent=z-0.12*slit+sin(phase+slit)*0.03
            let taper=sqrt(max(0,1-pow(abs(tangent)/0.64,2)))
            let jitter=0.006*sin(pz*1.29+phase)+0.009*sin(pz*0.41)
            let d=(w-slit*0.42+jitter)/(0.025+0.082*taper)
            let fade=smooth(0,0.45,taper)*(1-smooth(0.68,0.94,r))
            let cutDepth=exp(-d*d*1.65)*fade
            let lip=exp(-pow((d+1)*2.55,2))*fade
            let score=0.035*lip-cutDepth*(0.088+0.019*cos(pz*0.88))
            let y=depth*min(1,dome*(1+irregular+score))
            return (V3(px,y+0.025,pz),cutDepth-0.6*lip)
        }
        // The clipped and whole meshes coincide at z=0, including
        // the irregular profile of the edges of the scores.
        var relief=[Float]()
        relief.reserveCapacity((nx+1)*(nz+1))
        mesh.grid(nx,nz,13) { a,b in
            let q=profile(a,cut ? b*0.5:b)
            relief.append(q.scar)
            return (q.point,V3(q.point.x,q.point.z,1))
        }
        for i in mesh.vertices.indices { mesh.vertices[i].data.w=relief[i] }
        // Triangulate the unscored flat base with the exact mantle edge.
        let front=cut ? 0.5:1
        mesh.grid(nx,2,13) { a,t in
            let left=profile(a,0).point, right=profile(a,Float(front)).point
            let p=left+(right-left)*t
            return (V3(p.x,0.025,p.z),V3(p.x,p.z,0))
        }
        if cut {
            mesh.grid(nx,1,23) { a,t in
                let q=profile(a,0.5).point
                return (V3(q.x,0.025+(q.y-0.025)*t,0),V3(q.x,0,t))
            }
        }
        return mesh
    }
}
