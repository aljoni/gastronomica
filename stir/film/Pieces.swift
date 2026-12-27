import Foundation
import simd
import Metal

// UVW adheres to the material. Each record supplies the scale, orientation,
// projected centre and supporting height. Sub-parcel ribbons have no mass.
extension Mesh {
    static func mince(_ count:Int)->Mesh {
        var m=Mesh()
        var rand=Seed(state:0x7905ac85)
        for id in 0..<count {
            let start=m.vertices.count
            let a=rand.unit()*6.283, b=rand.unit()*6.283, c=rand.unit()*6.283
            let cs=cos(a),sn=sin(a)
            let bulk=0.45+0.26*rand.unit()
            let aspect=0.84+0.37*rand.unit()
            func spin(_ x:Float,_ y:Float,_ z:Float)->(V3,V3) {
                let p=V3(x*cs-z*sn,y,x*sn+z*cs)
                return (p,V3(x,y,z))
            }
            m.grid(27,13,31) { u,v in
                let t=6.2831853*u, phi=(v-0.5)*3.139
                let shape=pow(max(0,cos(phi)),0.47)
                let y=sin(phi)*0.5+0.5
                var r=0.935+0.12*sin(3*t+b+phi*0.71)+0.065*cos(6*t+c-phi*1.2)
                r+=0.063*sin(9*t+a+phi)+0.05*cos(13*t-a+phi*2.1)
                let x=shape*r*cos(t)*aspect, z=shape*r*sin(t)/aspect
                let h=bulk*y*(1+0.14*cos(6*x+b)*sin(5*z+c))
                return spin(x,h,z)
            }
            let lanes=rand.unit()<0.56 ? 3:4
            for lane in 0..<lanes {
                let shift=(Float(lane)+0.5)/Float(lanes)*1.59-0.795
                let phase=rand.unit()*6.28
                let phase2=rand.unit()*6.28
                let thick=(0.84+0.29*rand.unit())/Float(lanes)
                let extent=(1.01-0.24*abs(shift))*(0.84+0.39*rand.unit())
                let crest=0.65+0.19*rand.unit()-abs(shift)*0.10
                let wobble=rand.unit()*0.29+0.073
                m.grid(13,23,31) { u,v in
                    let t=6.2831853*u, x=(2*v-1)
                    let tap=pow(max(0.001,sin(.pi*v)),0.205)
                    var radius=thick*tap*(1+0.096*sin(x*10+b)+0.068*cos(5*t+x*7+c))
                    radius*=1+0.082*sin(x*13+phase+3*t)
                    let xx=x*extent+0.13*sin(phase)+0.075*cos(t+x*5+phase)
                    let zz=shift+wobble*sin(x*2.6+b)+0.12*sin(x*5+phase)+sin(t)*radius
                    let h=crest-0.213*x*x+0.091*sin(x*3.7+phase2)
                    let y=max(0.001,h+0.69*radius*cos(t)+0.044*sin(9*x+t+phase))
                    return spin(xx,y,zz)
                }
            }
            for i in start..<m.vertices.count {m.vertices[i].data.w=Float(id)}
        }
        return m
    }
    // The blade and the recorded positions use millimetres. Leading edge is z=0.
    static func tool()->Mesh {
        var m=Mesh()
        m.box(V3(0,0.75,19),V3(64,1.5,38),0.61,33)
        for i in m.vertices.indices {
            let x=m.vertices[i].p.x, z=m.vertices[i].p.z
            m.vertices[i].p.y += z*6.5/38
            m.vertices[i].p.x = x*(1-0.21*smooth(12,37,z))
            m.vertices[i].n.z -= m.vertices[i].n.y*(6.5/38)
        }
        // Restrained brushed-metal shank and walnut grip, two recessed pins.
        func along(_ t:Float,_ y:Float=0)->V3 { V3(0,y,t) }
        let start=m.vertices.count
        m.box(along(23),V3(17,2.5,48),1.13,33)
        m.box(along(48),V3(20,7.4,12),2.75,33)
        m.box(along(120),V3(21.5,13.8,144),6.1,34)
        m.box(along(54),V3(22,14.6,7),6.2,33)
        for z:Float in [75,161] {
            m.lathe([V2(0.01,7.09),V2(2.4,7.08),V2(2.8,6.91),V2(2.8,6.5)],33,32,at:along(z))
        }
        let q=simd_quatf(angle:-1.118,axis:V3(1,0,0))
        for i in start..<m.vertices.count {
            let v=m.vertices[i]
            let p=V3(0,7.15,36.5)+q.act(V3(v.p.x,v.p.y,v.p.z))
            m.vertices[i].p=V4(p,v.p.w)
            m.vertices[i].n=V4(q.act(V3(v.n.x,v.n.y,v.n.z)),0)
        }
        for i in m.vertices.indices {
            let p=m.vertices[i].p
            m.vertices[i].data=V4(p.x,p.y,p.z,0)
        }
        return m
    }
}

// The liquid surface has fixed topology in a pan-centred grid. Each frame's
// height, normal, associated material and coverage are computed on the GPU.
final class Sheet {
    let surface,indices,height:MTLBuffer
    let count:Int
    let tiles=16, side=513
    let extent:Float=114
    init(_ d:MTLDevice){
        let n=side*side
        surface=d.makeBuffer(length:n*MemoryLayout<Vertex>.stride,options:.storageModePrivate)!
        height=d.makeBuffer(length:n*16,options:.storageModePrivate)!
        var ii=[UInt32]()
        ii.reserveCapacity((side-1)*(side-1)*6)
        for j in 1..<side {
            for i in 1..<side {
                let a=UInt32((j-1)*side+i-1),b=a+UInt32(side)
                ii.append(contentsOf:[a,b,a+1,a+1,b,b+1])
            }
        }
        indices=d.makeBuffer(bytes:ii,length:ii.count*4,options:.storageModeShared)!
        count=ii.count
    }
    func draw(_ e:MTLRenderCommandEncoder){
        e.setVertexBuffer(surface,offset:0,index:0)
        e.drawIndexedPrimitives(type:.triangle,indexCount:count,indexType:.uint32,indexBuffer:indices,indexBufferOffset:0)
    }
    func encode(_ cmd:MTLCommandBuffer,_ pipelines:[MTLComputePipelineState],_ rec:Record,_ rows:MTLBuffer){
        var bins=Array(repeating:[UInt32](),count:tiles*tiles)
        for j in 0..<rec.count {
            let q=rec.rows[j*6]
            let e=q.z*2.88
            func cell(_ v:Float)->Int {max(0,min(tiles-1,Int((v+extent)*Float(tiles)/(extent*2))))}
            for y in cell(q.y-e)...cell(q.y+e) {
                for x in cell(q.x-e)...cell(q.x+e) { bins[y*tiles+x].append(UInt32(j)) }
            }
        }
        var order=Array(repeating:UInt32(0),count:bins.count+1)
        for j in 0..<bins.count {
            order[j]=UInt32(order.count);order.append(contentsOf:bins[j])
        }
        order[bins.count]=UInt32(order.count)
        let ib=cmd.device.makeBuffer(bytes:order,length:order.count*4,options:.storageModeShared)!
        for pipe in pipelines {
            let e=cmd.makeComputeCommandEncoder()!
            e.setComputePipelineState(pipe)
            e.setBuffer(surface,offset:0,index:0);e.setBuffer(height,offset:0,index:1)
            e.setBuffer(rows,offset:0,index:2);e.setBuffer(ib,offset:0,index:3)
            var grid=V4(Float(side),Float(tiles),extent,0)
            e.setBytes(&grid,length:16,index:4)
            e.dispatchThreads(.init(width:side,height:side,depth:1),threadsPerThreadgroup:.init(width:16,height:8,depth:1))
            e.endEncoding()
        }
    }
}
