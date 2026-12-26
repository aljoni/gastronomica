import AppKit
import MetalKit

struct LabError: LocalizedError {
    let why: String
    init(_ value:String){ why=value }
    var errorDescription:String? { why }
}

enum DisplayField: Int, CaseIterable {
    case appearance,temperature,moisture,material
    var title:String { ["Natural","Temperature","Moisture","Material"][rawValue] }
    var symbol:String { ["circle.lefthalf.filled","thermometer.medium","drop","square.3.layers.3d"][rawValue] }
}

struct Orbit {
    var yaw:Float = 0, pitch:Float = 0.99, distance:Float = 342
    var offset:V2 = .zero
    var station=false
    static let oven = Orbit(yaw:0.025,pitch:0.235,distance:470,offset:V2(0,-12))
    static let loaf = Orbit(yaw:-0.13,pitch:0.52,distance:289)
    static let crumb = Orbit(yaw:0.045,pitch:0.196,distance:239,offset:V2(0,-7))
    static let overhead = Orbit(yaw:0,pitch:1.565,distance:329)
    // The tip lens sits just inside the skillet lip, looking along the support plane.
    static let stripTip = Orbit(yaw:-0.02,pitch:0.14,distance:80,offset:V2(-41,21))
    static let section = Orbit(yaw:0.08,pitch:0.36,distance:242)
    static let wide = Orbit(yaw:-0.09,pitch:1.11,distance:699,offset:V2(118,0),station:true)
    mutating func drag(_ d:V2) {
        yaw-=d.x*0.008
        pitch=simd_clamp(pitch+d.y*0.007,0.14,1.565)
    }
    mutating func zoom(_ d:Float) { distance=simd_clamp(distance*exp(-d),72,950) }
}
struct Presentation {
    var orbit=Orbit()
    var field=DisplayField.appearance
    var cut=false, contact=false, highlight=false
    var region=0, cell=0
    var station = -1
    var contactMap=false
    var quality=1
    var phase:Float=0
}

/// Only physical dimensions, topology, layout and seed invalidate the mesh.
/// Available bulk volume and aeration stay on the snapshot as separate estimates.
/// Future adapters can emit multiple pieces or new shape keys without changing camera or GPU lifetime.
struct ShapeFrame: Equatable {
    struct Patch: Equatable {
        var material:String
        var depthMm:Double
        var faceMm2:Double
        var edgesMm:[Double]
    }
    var sample:String
    var seed:UInt32
    var patches:[Patch]
    var section:Bool
    var topologyRevision:UInt64=0
    private var intervals=0, copies=0
    init(_ s:LabSnapshot, section:Bool, reference:Bool=false) {
        sample=s.sample
        seed=s.seed
        self.section=section
        if let strip=s.strip {
            // Station selection affects the inspector only. The beam topology and
            // material coordinates are shared by every view and do not vary with probe.
            intervals=strip.points.count-1
            copies=s.sample=="bacon" ? 2:1
            patches=[]
            return
        }
        patches=s.regions.map { r in
            if reference {
                let dz=r.initialDepthMm/Double(r.cells.count)
                return Patch(material:r.name,depthMm:r.initialDepthMm,faceMm2:r.initialFaceMm2,
                             edgesMm:(0...r.cells.count).map{Double($0)*dz})
            }
            let face = r.faceMm2 ?? 0
            var edges=[0.0]
            for cell in r.cells {
                let dx = face>0 ? (cell.volumeMm3 ?? 0)/face : 0
                edges.append(edges.last! + (dx>0 ? dx : r.depthMm/Double(r.cells.count)))
            }
            return Patch(material:r.name,depthMm:r.depthMm,faceMm2:face,edgesMm:edges)
        }
    }
    func mesh() -> Mesh {
        if intervals>0 {
            return Mesh.sweep(intervals:intervals,copies:copies,appearance:sample=="bacon" ? 11:12,
                              seed:seed,cut:section)
        }
        guard !patches.isEmpty else {return Mesh()}
        if sample=="dough" {
            return Mesh.loaf(seed:seed,face:Float(patches[0].faceMm2),depth:Float(patches[0].depthMm),cut:section)
        }
        let expected:Double = sample=="steak" ? 10000 : (sample=="bacon" ? 9000 : 9700)
        let area=patches.map(\.faceMm2).reduce(0,+)
        let scale=area>0 ? Float(sqrt(area/expected)):1
        let depth=Float(patches.map(\.depthMm).max() ?? 1)
        let whites:V2 = sample=="egg" ? V2(Float(patches[0].depthMm),Float(patches[1].depthMm)):V2.zero
        var result=Mesh.food(sample,seed:seed,depth:depth,cut:section,whiteDepths:whites)
        // Lateral shape within the footprint is illustrative. A new physical footprint
        // rescales both horizontal dimensions. The adapter never writes to the solver.
        if abs(scale-1)>0.0001 {
            for i in result.vertices.indices {
                result.vertices[i].p.x *= scale
                result.vertices[i].p.z *= scale
                result.vertices[i].n.x /= scale
                result.vertices[i].n.z /= scale
            }
        }
        return result
    }
}

/// Map transport dimensions onto a stable reference topology. No mass-to-shape inference.
struct Warp: Equatable {
    var stretch=V4(repeating:1)
    var zones=V4.zero
    var rates=V4.zero
    init(_ s:LabSnapshot) {
        guard s.strip==nil && !s.regions.isEmpty else {return}
        let area=s.regions.reduce(0){$0+($1.faceMm2 ?? $1.initialFaceMm2)}
        let initial=s.regions.reduce(0){$0+$1.initialFaceMm2}
        stretch.x=Float(sqrt(area/initial))
        for (i,r) in s.regions.enumerated() {
            stretch[i+1]=Float(r.depthMm/r.initialDepthMm)
            rates[i]=Float(r.localVaporGPS/max(1e-14,s.evaporationGPS))
        }
        if s.rim { zones.x=Float(sqrt((s.regions[0].faceMm2 ?? 0)/area)) }
        if s.sample=="egg" {
            let dome=s.regions[2]
            let support=2*Double(dome.cells.count)/dome.initialDepthMm
            for (i,c) in dome.cells.enumerated() {
                let f=min(1,max(0,support-Double(i)))
                zones.y+=Float(f*(c.volumeMm3 ?? 0)/(dome.faceMm2 ?? 1)/dome.depthMm)
            }
            // Radius of the inner white and relative radius of the yolk patch.
            zones.z=Float(sqrt(1-(s.regions[0].faceMm2 ?? 0)/area))
            zones.w=Float(sqrt((s.regions[2].faceMm2 ?? 0)/area/(1200/9700.0)))
        }
        if s.sample=="bacon" {
            // Interleaved tissue axes are unresolved, use the slab-equivalent depth.
            stretch.y=Float(1000*s.volumeMl/area/s.thicknessMm)
        }
    }
}

/// One GPU row for each mechanical knot followed by one row for each material station.
/// The shape uses all solver subnodes. Local thickness and width interpolate between
/// station centres. Slope affects shading only. No display smoothing moves a solved knot.
struct SweepRow:Equatable {
    var geometry:V4 // x, underside, slope, depth
    var state:V4    // width, lean fraction, support fraction, cumulative vapour share
    static let none=SweepRow(geometry:.zero,state:.zero)

    /// In-plane layout only. Mesh.sweep's two-strip outline stays within
    /// 1.18 half-widths of its axis. Keep at least 4 mm between projections.
    static func offset(_ strip:StripView) -> Float {
        let width=strip.stations.map(\.widthMm).max() ?? 0
        return max(23,2.05+0.59*Float(width))
    }

    static func make(_ strip:StripView) -> [SweepRow] {
        let points=strip.points, regions=strip.stations
        precondition(points.count>1 && !regions.isEmpty)
        let rate=regions.map { station in station.regions.reduce(0.0) { $0+max(0,$1.localVaporGPS) } }
        let total=rate.reduce(0,+)
        var acc=0.0
        let stations=regions.enumerated().map { (i,r) -> SweepRow in
            acc+=rate[i]
            let cdf=total>0 ? acc/total:Double(i+1)/Double(regions.count)
            return SweepRow(geometry:V4(Float(r.xMm-strip.spanMm/2),Float(r.liftMm),Float(r.slope),
                                         Float(r.thicknessMm)),state:V4(Float(r.widthMm),Float(r.lean),
                                                                       Float(r.contact),Float(cdf)))
        }
        let nodes=points.enumerated().map { (i,p) -> SweepRow in
            let a=points[max(0,i-1)],b=points[min(points.count-1,i+1)]
            let slope=(b.liftMm-a.liftMm)/max(1e-9,b.xMm-a.xMm)
            let u=Double(i)*Double(regions.count)/Double(points.count-1)-0.5
            let lo=min(max(0,Int(floor(u))),regions.count-1)
            let f=saturate(Float(u-Double(lo)))
            let l=stations[lo],h=stations[min(regions.count-1,lo+1)]
            let d=l.geometry.w+f*(h.geometry.w-l.geometry.w)
            let w=l.state+f*(h.state-l.state)
            return SweepRow(geometry:V4(Float(p.xMm-strip.spanMm/2),Float(p.liftMm),Float(slope),d),state:w)
        }
        return nodes+stations
    }
}
private struct GPUScene {
    var vp, sun:simd_float4x4
    var eye,right,up,scene,config,effect,optical,probe,stretch,zones,rates,butter,film:V4
    var sweep,survey,pool,sources:V4
    var bake:V4
}
private struct Storage {
    let vertices, indices:MTLBuffer
    let count:Int
    init(_ device:MTLDevice,_ mesh:Mesh) {
        vertices=device.makeBuffer(bytes:mesh.vertices,length:MemoryLayout<Vertex>.stride*mesh.vertices.count,options:.storageModeShared)!
        indices=device.makeBuffer(bytes:mesh.indices,length:4*mesh.indices.count,options:.storageModeShared)!
        count=mesh.indices.count
    }
    func draw(_ enc:MTLRenderCommandEncoder) {
        enc.setVertexBuffer(vertices,offset:0,index:0)
        enc.drawIndexedPrimitives(type:.triangle,indexCount:count,indexType:.uint32,indexBuffer:indices,indexBufferOffset:0)
    }
}
private func look(_ eye:V3, _ target:V3) -> simd_float4x4 {
    let z=normalize(eye-target),x=normalize(cross(V3(0,1,0),z)),y=cross(z,x)
    return simd_float4x4(rows:[V4(x,-dot(eye,x)),V4(y,-dot(eye,y)),V4(z,-dot(eye,z)),V4(0,0,0,1)])
}
private func ortho(_ extent:Float, _ far:Float)->simd_float4x4 {
    simd_float4x4(diagonal:V4(1/extent,1/extent,-1/far,1))
}
private func perspective(_ f:Float,_ aspect:Float)->simd_float4x4 {
    let far:Float=3200,near:Float=3
    let z=far/(near-far)
    return simd_float4x4(columns:(V4(f/aspect,0,0,0),V4(0,f,0,0),V4(0,0,z,-1),V4(0,0,near*z,0)))
}
private func texture(_ d:MTLDevice,_ w:Int,_ h:Int,_ fmt:MTLPixelFormat,_ samples:Int=1,
                     _ usage:MTLTextureUsage = .renderTarget,_ storage:MTLStorageMode = .private) -> MTLTexture {
    let td=MTLTextureDescriptor.texture2DDescriptor(pixelFormat:fmt,width:w,height:h,mipmapped:false)
    td.storageMode=storage
    td.usage=usage
    td.sampleCount=samples
    if samples>1 { td.textureType = .type2DMultisample }
    return d.makeTexture(descriptor:td)!
}

extension LabSnapshot {
    var footprintContact:(temperature:Double,moisture:Double) {
        var t=0.0,w=0.0,a=0.0
        if let strip {
            for station in strip.stations {
                for r in station.regions {
                    let c=turned ? r.cells.last!:r.cells.first!
                    let face=r.faceMm2 ?? 0
                    // Contact-weighted temperature. Lifted tissue cannot drive
                    // contact sizzling with steam emitted from its exposed side.
                    let weight=face*(station.contact+(1-station.contact)*station.wet)
                    t+=weight*c.temperatureC;w+=weight*max(0,c.mobileG)/c.massG;a+=weight
                }
            }
            return (t/max(1e-9,a), w/max(1e-9,strip.areaMm2))
        }
        for r in regions {
            let c=turned ? r.cells.last!:r.cells.first!
            let weight=r.faceMm2 ?? 1
            t+=weight*c.temperatureC;w+=weight*max(0,c.mobileG)/c.massG;a+=weight
        }
        return (t/max(1,a),w/max(1,a))
    }
    var sampleCode:Int {
        switch sample {
        case "egg":return 10
        case "bacon":return 11
        case "dough":return 13
        case "oven","empty":return 0
        default:return 12
        }
    }
}

final class KitchenRenderer {
    let device:MTLDevice
    private let queue:MTLCommandQueue
    private let shadowPSO:MTLRenderPipelineState
    private var surfaces=[MTLRenderPipelineState]()
    private var plumes=[MTLRenderPipelineState]()
    private let zState:MTLDepthStencilState, noWrite:MTLDepthStencilState
    private let noise,sm:MTLTexture
    private var msaa,depth:MTLTexture?
    private let station:Storage, pat:Storage
    private lazy var chamber = Storage(device,Mesh.chamber())
    private var lastBlock:Float = 0
    private var lastContact=false
    private var current:ShapeFrame?
    private var food:Storage?
    private var previous:ShapeFrame?, previousFood:Storage?
    private var shadowX:Float?=nil
    private var warp=Warp?.none
    private var lastReading:LabSnapshot?
    private var fieldBuffer,sweepBuffer:MTLBuffer?
    private var rows=[SweepRow]()
    private var integrated=V4.zero
    static let format=MTLPixelFormat.bgra8Unorm_srgb
    static let scale:[Float]=[0.70,1.0,1.0]
    static let maxWidth=[1120,1664,2880]
    static let samples=[1,2,4]
    init(_ d:MTLDevice,_ shader:URL) throws {
        device=d
        guard let q=d.makeCommandQueue() else {throw LabError("Metal command queue unavailable")}
        queue=q
        let lib=try d.makeLibrary(source:String(contentsOf:shader,encoding:.utf8),options:nil)
        func pipeline(_ vertex:String,_ frag:String?,_ samples:Int) throws -> MTLRenderPipelineState {
            let p=MTLRenderPipelineDescriptor()
            p.vertexFunction=lib.makeFunction(name:vertex)
            p.depthAttachmentPixelFormat = .depth32Float
            p.rasterSampleCount=samples
            if let frag {
                p.fragmentFunction=lib.makeFunction(name:frag)
                let b=p.colorAttachments[0]!
                b.pixelFormat=KitchenRenderer.format
                b.isBlendingEnabled=true
                b.sourceRGBBlendFactor = .sourceAlpha
                b.destinationRGBBlendFactor = .oneMinusSourceAlpha
                b.destinationAlphaBlendFactor = .oneMinusSourceAlpha
                b.sourceAlphaBlendFactor = .one
            }
            return try d.makeRenderPipelineState(descriptor:p)
        }
        shadowPSO=try pipeline("shadow",nil,1)
        let z=MTLDepthStencilDescriptor()
        z.depthCompareFunction = .lessEqual
        z.isDepthWriteEnabled=true
        zState=d.makeDepthStencilState(descriptor:z)!
        z.isDepthWriteEnabled=false
        noWrite=d.makeDepthStencilState(descriptor:z)!
        noise=texture(d,256,256,.rgba8Unorm,1,.shaderRead,.shared)
        sm=texture(d,2048,2048,.depth32Float,1,[.renderTarget,.shaderRead])
        station=Storage(d,Mesh.station())
        var block=Mesh()
        block.box(V3(0,0.5,0),V3(repeating:1),0.055,30,yaw:0.29)
        pat=Storage(d,block)
        var seed=Seed(state:4259183)
        let bytes=(0..<(256*256*4)).map{_ in UInt8(seed.unit()*255)}
        noise.replace(region:MTLRegionMake2D(0,0,256,256),mipmapLevel:0,withBytes:bytes,bytesPerRow:1024)
        for count in Self.samples {
            surfaces.append(try pipeline("surface","cook",count))
            plumes.append(try pipeline("cloud","mist",count))
        }
    }
    func target(_ width:Int,_ height:Int)->MTLTexture {
        texture(device,width,height,Self.format,1,[.renderTarget,.shaderRead],.shared)
    }
    private func fields(_ s:LabSnapshot) {
        if lastReading == s { return }
        lastReading=s
        let positions=s.strip.map(SweepRow.make) ?? [.none]
        if rows != positions {
            rows=positions
            sweepBuffer=device.makeBuffer(bytes:rows,length:rows.count*MemoryLayout<SweepRow>.stride,options:.storageModeShared)!
            shadowX=nil
        }
        let regions=s.allRegions
        var values=[V4]()
        values.reserveCapacity(4*regions.count*(regions.first?.cells.count ?? 0))
        integrated = .zero
        let dough=s.sample=="dough"
        for (index,r) in regions.enumerated() {
            var opacity:Double=0, edge:Double=0
            for c in r.cells {
                // Material channels are packed per optical model. Dough has
                // no rendered lipid. That slot carries the gas fraction.
                let set=dough ? c.setFraction ?? c.coagulated:c.coagulated
                let fraction=dough ? c.aeration ?? 0:c.liquidFatG/max(1e-15,c.fatG)
                let network=dough ? c.gelatinised ?? c.gel:c.gel
                values.append(V4(Float(c.temperatureC),Float(c.moisture),Float(c.denatured),Float(set)))
                values.append(V4(Float(c.browning),Float(c.degradation),Float(fraction),Float(c.activity)))
                let dz=(c.volumeMm3 ?? 0)/(r.faceMm2 ?? 1)/r.depthMm
                edge+=dz
                values.append(V4(Float(c.centerMm/r.depthMm),Float(edge),Float(c.mobileG/c.massG),
                                 Float(c.proteinG/max(1e-15,c.massG-c.waterG))))
                values.append(V4(Float(network),Float(c.stiffness),Float(c.crust),Float(c.decomposition)))
                opacity += dz*(index==2 ? c.gel:c.denatured*0.38+c.coagulated*0.62)
            }
            if index<3 {integrated[index]=Float(opacity)}
        }
        // A bound buffer is required even when the environment is empty.
        if values.isEmpty {values=Array(repeating:.zero,count:4)}
        fieldBuffer=device.makeBuffer(bytes:values,length:values.count*16,options:.storageModeShared)!
    }
    @discardableResult
    func encode(_ output:MTLTexture,_ s:LabSnapshot,_ view:Presentation,
                drawable:MTLDrawable?=nil,callback:((Double)->Void)?=nil) throws -> MTLCommandBuffer {
        let quality=view.quality, samples=Self.samples[quality]
        let width=output.width,height=output.height
        if depth?.width != width || depth?.height != height || depth?.sampleCount != samples {
            depth=texture(device,width,height,.depth32Float,samples,.renderTarget,.memoryless)
            msaa=samples==1 ? nil : texture(device,width,height,Self.format,samples,.renderTarget,.memoryless)
        }
        let shape=ShapeFrame(s,section:view.cut,reference:true)
        let motion=Warp(s)
        if warp?.stretch != motion.stretch || warp?.zones != motion.zones { shadowX=nil }
        warp=motion
        if shape != current {
            let next=shape.patches.isEmpty && s.strip==nil ? nil : (shape==previous ? previousFood : Storage(device,shape.mesh()))
            previous=current;previousFood=food;current=shape;food=next;shadowX=nil
        }
        fields(s)
        let baking=s.sample=="oven" || s.sample=="dough"
        let inside=s.sample=="oven" || (baking && s.onPan)
        let stage=inside ? chamber:station
        let x:Float=(s.onPan || s.regions.isEmpty) ? 0:351
        let o=view.orbit
        let strip=s.strip, pool=s.vessel ?? s.strip?.pool
        let maxDepth=strip?.stations.map(\.thicknessMm).max() ?? s.currentDepthMm
        let focusHeight:Float = baking ? max(19,Float(maxDepth)*0.43):Float(maxDepth)*0.33
        let focus=V3(x+o.offset.x,focusHeight+Float(strip?.maxLiftMm ?? 0)*0.28,o.offset.y)
        let eye=focus+V3(cos(o.pitch)*sin(o.yaw),sin(o.pitch),cos(o.pitch)*cos(o.yaw))*o.distance
        let aspect=Float(width)/Float(height)
        let vp=perspective(3.06*min(1,aspect/1.15),aspect)*look(eye,focus)
        let lightTarget=V3(x,0,0)
        let sun=ortho(298,1300)*look(lightTarget+V3(-315,500,-260),lightTarget)
        let contact=s.footprintContact
        let heat=Float(saturate(Float((contact.temperature-60)/70)))
        let steam=saturate(Float(s.evaporationGPS*15))
        let wetHeat=s.onPan ? heat*saturate(Float(contact.moisture*2)) : 0
        integrated.w=saturate(wetHeat)
        let bath=s.medium
        let edge=Float(cbrt(bath?.blockVolumeM3 ?? 0)*1000)
        let radius=Float(sqrt((bath?.filmAreaM2 ?? 0)/Double.pi)*1000)
        let added=Float((bath?.vaporKgPerS ?? 0)*1000)
        let released=Float(pool?.vaporGPS ?? 0)
        let vapor=saturate((added+released)*9)
        let sources=V4(saturate(released*9),added/max(1e-10,added+released),strip.map(SweepRow.offset) ?? 0,0)
        var sweep=V4.zero,survey=V4.zero,poolState=V4.zero
        if let strip {
            let first=strip.stations[0]
            sweep=V4(Float(strip.points.count-1),Float(strip.stations.count),
                     Float(first.regions.count),Float(strip.referenceMm))
            let area=first.regions.reduce(0.0){$0+$1.initialFaceMm2}
            let lanes=s.sample=="bacon" ? 2.0:1.0
            survey=V4(view.contactMap ? 1:0,Float(view.station),
                      Float(area*Double(strip.stations.count)/strip.referenceMm/lanes),Float(s.thicknessMm))
        }
        if let pool {
            // The vessel and its remaining exudate can outlive the specimen.
            poolState=V4(Float(sqrt(pool.areaMm2/Double.pi)),Float(pool.waterG/max(1e-12,pool.lipidG+pool.waterG)),
                         Float(pool.lipidG),Float(pool.depthMm))
        }
        if edge != lastBlock || lastContact != view.contact {shadowX=nil}
        lastBlock=edge;lastContact=view.contact
        var u=GPUScene(vp:vp,sun:sun,eye:V4(eye,0),right:V4(cos(o.yaw),0,-sin(o.yaw),0),
                       up:V4(-sin(o.yaw)*sin(o.pitch),cos(o.pitch),-cos(o.yaw)*sin(o.pitch),0),
                       scene:V4(x,Float(pool?.panC ?? s.panC),view.phase,Float(view.field.rawValue)),
                       config:V4(Float(s.sampleCode),s.turned ? 1:0,Float(s.regions.first?.cells.count ?? 0),Float(s.seed%65363)*0.001),
                       effect:V4(steam,Float(s.dripGPS),Float(s.liquidFatG),s.onPan ? 1:0),
                       optical:integrated,probe:V4(Float(view.region),Float(view.cell),view.highlight ? 1:0,view.cut ? 1:0),
                       stretch:motion.stretch,zones:motion.zones,rates:motion.rates,
                       butter:V4(edge,radius,Float(bath?.browning ?? 0),Float(bath?.degradation ?? 0)),
                       film:V4(Float(bath?.foam ?? 0),vapor,Float(bath?.temperatureC ?? pool?.temperatureC ?? 0),view.contact ? 1:0),
                       sweep:sweep,survey:survey,pool:poolState,sources:sources,
                       bake:V4(inside ? 1:0,Float(sqrt((s.regions.first?.faceMm2 ?? 0)/Double.pi)),
                               Float(maxDepth),Float(s.regions.first?.initialDepthMm ?? 0)))
        guard let cmd=queue.makeCommandBuffer() else {throw LabError("Metal queue failed")}
        if shadowX != x {
            let sp=MTLRenderPassDescriptor()
            sp.depthAttachment.texture=sm
            sp.depthAttachment.loadAction = .clear;sp.depthAttachment.storeAction = .store
            sp.depthAttachment.clearDepth=1
            let e=cmd.makeRenderCommandEncoder(descriptor:sp)!
            e.setDepthStencilState(zState)
            e.setRenderPipelineState(shadowPSO)
            e.setDepthBias(0.00012,slopeScale:0.65,clamp:0.00048)
            e.setVertexBytes(&u,length:MemoryLayout<GPUScene>.stride,index:1)
            e.setVertexBuffer(sweepBuffer,offset:0,index:3)
            stage.draw(e);food?.draw(e);if edge>0 {pat.draw(e)}
            e.endEncoding()
            shadowX=x
        }
        let pass=MTLRenderPassDescriptor()
        let rt=pass.colorAttachments[0]!
        rt.texture=msaa ?? output
        rt.loadAction = .clear;rt.clearColor=MTLClearColorMake(0.035,0.028,0.024,1)
        if samples>1 {rt.resolveTexture=output;rt.storeAction = .multisampleResolve}
        else { rt.storeAction = .store }
        pass.depthAttachment.texture=depth
        pass.depthAttachment.loadAction = .clear;pass.depthAttachment.clearDepth=1
        pass.depthAttachment.storeAction = .dontCare
        let e=cmd.makeRenderCommandEncoder(descriptor:pass)!
        e.setDepthStencilState(zState)
        e.setRenderPipelineState(surfaces[quality])
        e.setVertexBytes(&u,length:MemoryLayout<GPUScene>.stride,index:1)
        e.setFragmentBytes(&u,length:MemoryLayout<GPUScene>.stride,index:1)
        e.setFragmentBuffer(fieldBuffer,offset:0,index:2)
        e.setVertexBuffer(sweepBuffer,offset:0,index:3)
        e.setFragmentBuffer(sweepBuffer,offset:0,index:3)
        e.setFragmentTexture(noise,index:0);e.setFragmentTexture(sm,index:1)
        stage.draw(e);food?.draw(e);if edge>0 {pat.draw(e)}
        if (steam>0.001 || vapor>0.001) && view.field == .appearance && survey.x==0 {
            e.setDepthStencilState(noWrite)
            e.setRenderPipelineState(plumes[quality])
            e.drawPrimitives(type:.triangle,vertexStart:0,vertexCount:6,instanceCount:vapor>0.001 ? 68:42)
        }
        e.endEncoding()
        if let drawable {cmd.present(drawable)}
        if let callback {cmd.addCompletedHandler { callback(($0.gpuEndTime-$0.gpuStartTime)*1000) }}
        cmd.commit()
        return cmd
    }
    func image(_ w:Int,_ h:Int,_ s:LabSnapshot,_ v:Presentation) throws -> CGImage {
        let out=target(w,h)
        let cmd=try encode(out,s,v)
        cmd.waitUntilCompleted()
        if let error=cmd.error { throw error }
        var pixels=[UInt8](repeating:0,count:w*h*4)
        out.getBytes(&pixels,bytesPerRow:w*4,from:MTLRegionMake2D(0,0,w,h),mipmapLevel:0)
        let provider=CGDataProvider(data:Data(pixels) as CFData)!
        let flags=CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.noneSkipFirst.rawValue
        return CGImage(width:w,height:h,bitsPerComponent:8,bitsPerPixel:32,bytesPerRow:w*4,
                       space:CGColorSpace(name:CGColorSpace.sRGB)!,bitmapInfo:CGBitmapInfo(rawValue:flags),
                       provider:provider,decode:nil,shouldInterpolate:true,intent:.defaultIntent)!
    }
}
func writePNG(_ image:CGImage,_ path:URL) throws {
    guard let data=NSBitmapImageRep(cgImage:image).representation(using:.png,properties:[:]) else { throw LabError("PNG encoding failed") }
    try data.write(to:path)
}
