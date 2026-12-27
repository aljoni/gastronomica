import Foundation
import MetalKit
import simd

private struct Uniforms {
    var vp, sun:simd_float4x4
    var eye,right,up,pan,grid,tool,blade,view:V4
}
final class Renderer {
    let device:MTLDevice, queue:MTLCommandQueue
    let shadow, cook, steam, occlusion:MTLRenderPipelineState
    let finish:MTLComputePipelineState
    let depthState,noWrite:MTLDepthStencilState
    let grain,sm,ambient,color,depth:MTLTexture
    let station:Storage
    private var basins=[[Float]:Storage](), utensils=[[Float]:Storage](), foods=[[Float]:Storage]()
    let width:Int, height:Int
    static let format=MTLPixelFormat.rgba16Float
    init(_ d:MTLDevice,_ path:URL,_ width:Int,_ height:Int,_ samples:Int) throws {
        device=d;self.width=width;self.height=height
        guard let q=d.makeCommandQueue() else{throw LabError("Metal command queue unavailable")}
        queue=q
        let source=try String(contentsOf:path,encoding:.utf8)
        let lib=try d.makeLibrary(source:source,options:nil)
        func pipeline(_ vertex:String,_ frag:String?,_ count:Int) throws ->MTLRenderPipelineState{
            let p=MTLRenderPipelineDescriptor()
            p.vertexFunction=lib.makeFunction(name:vertex)
            if vertex != "footprint" {p.depthAttachmentPixelFormat = .depth32Float}
            p.rasterSampleCount=count
            if let frag {
                p.fragmentFunction=lib.makeFunction(name:frag)
                let b=p.colorAttachments[0]!
                b.pixelFormat=Renderer.format
                if vertex=="cloud"{
                    b.isBlendingEnabled=true
                    b.sourceRGBBlendFactor = .sourceAlpha;b.destinationRGBBlendFactor = .oneMinusSourceAlpha
                    b.destinationAlphaBlendFactor = .oneMinusSourceAlpha;b.sourceAlphaBlendFactor = .one
                }else if vertex=="footprint"{
                    b.isBlendingEnabled=true
                    b.sourceRGBBlendFactor = .one;b.destinationRGBBlendFactor = .one
                    b.destinationAlphaBlendFactor = .one;b.sourceAlphaBlendFactor = .one
                }
            }
            return try d.makeRenderPipelineState(descriptor:p)
        }
        shadow=try pipeline("shadow",nil,1)
        occlusion=try pipeline("footprint","halo",1)
        cook=try pipeline("surface","cook",samples)
        steam=try pipeline("cloud","mist",samples)
        finish=try d.makeComputePipelineState(function:lib.makeFunction(name:"finish")!)
        let z=MTLDepthStencilDescriptor()
        z.depthCompareFunction = .lessEqual;z.isDepthWriteEnabled=true
        depthState=d.makeDepthStencilState(descriptor:z)!
        z.isDepthWriteEnabled=false
        noWrite=d.makeDepthStencilState(descriptor:z)!
        color=texture(d,width,height,Self.format,samples,.renderTarget,.memoryless)
        depth=texture(d,width,height,.depth32Float,samples,[.renderTarget,.shaderRead])
        sm=texture(d,3072,3072,.depth32Float,1,[.renderTarget,.shaderRead])
        ambient=texture(d,512,512,Self.format,1,[.renderTarget,.shaderRead])
        station=Storage(d,Mesh.kitchen())
        let noise=MTLTextureDescriptor.texture2DDescriptor(pixelFormat:.rgba8Unorm,width:256,height:256,mipmapped:true)
        noise.usage = .shaderRead
        noise.storageMode = .shared
        grain=d.makeTexture(descriptor:noise)!
        var seed=Seed(state:4259183)
        let bytes=(0..<(256*256*4)).map{_ in UInt8(seed.unit()*255)}
        grain.replace(region:MTLRegionMake2D(0,0,256,256),mipmapLevel:0,withBytes:bytes,bytesPerRow:1024)
        let prep=q.makeCommandBuffer()!
        let blit=prep.makeBlitCommandEncoder()!
        blit.generateMipmaps(for:grain)
        blit.endEncoding()
        prep.commit()
        prep.waitUntilCompleted()
        if let error=prep.error { throw error }
    }
    func target()->MTLTexture{texture(device,width,height,Self.format,1,[.renderTarget,.shaderRead])}
    func encode(_ target:MTLTexture,_ s:Record,_ mode:Int,_ cue:Cue) throws -> MTLCommandBuffer {
        let radius=s.f("radius"),h=s.f("height")
        let loaded=s.f("loaded")>0
        let blade=s.f("blade")>0
        let bodyKey=[radius,h],toolKey=[s.f("width"),s.f("length")]
        let foodKey=(0..<s.count).map{s.rows[$0*5+1].z}
        if basins[bodyKey]==nil {basins[bodyKey]=Storage(device,Mesh.basin(radius,h))}
        if blade && utensils[toolKey]==nil {utensils[toolKey]=Storage(device,Mesh.scraper(toolKey[0],toolKey[1]))}
        if loaded && foods[foodKey]==nil{foods[foodKey]=Storage(device,Mesh.pieces(s))}
        let buffer=device.makeBuffer(bytes:s.rows,length:s.rows.count*16,options:.storageModeShared)!
        let steel=device.makeBuffer(bytes:s.vessel,length:s.vessel.count*8,options:.storageModeShared)!
        let focus=V3(cue.x,cue.y,cue.z),a=cue.yaw,b=cue.pitch
        let eye=focus+V3(cos(b)*sin(a),sin(b),cos(b)*cos(a))*cue.d
        let vp=perspective(3.06,Float(width)/Float(height))*look(eye,focus)
        let base=V3(s.f("tx"),s.f("ty"),0)
        let sun=ortho(248,1400)*look(base+V3(-315,500,-260),base)
        let vapor=loaded ? saturate(s.f("evap")*5):0
        var u=Uniforms(vp:vp,sun:sun,eye:V4(eye,0),right:V4(cos(a),0,-sin(a),0),
                  up:V4(-sin(a)*sin(b),cos(b),-cos(a)*sin(b),0),
                  pan:V4(base.x,base.y,cos(s.f("pitch")),sin(s.f("pitch"))),
                  grid:V4(radius,h,s.f("nr"),s.f("ns")),
                  tool:V4(s.f("bx"),s.f("bz"),s.f("ux"),s.f("uz")),
                  blade:V4(s.f("lift"),toolKey[0],toolKey[1],Float(s.count)),
                  view:V4(Float(mode),vapor,Float(cue.id)/60,s.f("steelC")))
        func bind(_ e:MTLRenderCommandEncoder) {
            e.setVertexBytes(&u,length:MemoryLayout<Uniforms>.stride,index:1)
            e.setVertexBuffer(buffer,offset:0,index:3)
        }
        func draw(_ e:MTLRenderCommandEncoder) {
            bind(e)
            if blade {utensils[toolKey]!.draw(e)}
            if loaded {foods[foodKey]!.draw(e)}
            basins[bodyKey]!.draw(e)
            station.draw(e)
            e.endEncoding()
        }
        guard let cmd=queue.makeCommandBuffer() else{throw LabError("Metal queue failed")}
        let sp=MTLRenderPassDescriptor()
        sp.depthAttachment.texture=sm
        sp.depthAttachment.loadAction = .clear;sp.depthAttachment.storeAction = .store
        sp.depthAttachment.clearDepth=1
        let es=cmd.makeRenderCommandEncoder(descriptor:sp)!
        es.setDepthStencilState(depthState);es.setRenderPipelineState(shadow)
        es.setDepthBias(0.000035,slopeScale:0.65,clamp:0.00035)
        draw(es)
        let footprint=MTLRenderPassDescriptor(),fc=footprint.colorAttachments[0]!
        fc.texture=ambient;fc.clearColor=MTLClearColorMake(0,0,0,0)
        fc.loadAction = .clear;fc.storeAction = .store
        let ef=cmd.makeRenderCommandEncoder(descriptor:footprint)!
        if loaded {
            ef.setRenderPipelineState(occlusion)
            bind(ef)
            ef.drawPrimitives(type:.triangle,vertexStart:0,vertexCount:6,instanceCount:s.count)
        }
        ef.endEncoding()
        let pass=MTLRenderPassDescriptor(),rt=pass.colorAttachments[0]!
        rt.texture=color;rt.resolveTexture=target
        rt.loadAction = .clear;rt.clearColor=MTLClearColorMake(0.035,0.028,0.024,1)
        rt.storeAction = .multisampleResolve
        pass.depthAttachment.texture=depth
        pass.depthAttachment.loadAction = .clear;pass.depthAttachment.clearDepth=1
        pass.depthAttachment.storeAction = .store
        let e=cmd.makeRenderCommandEncoder(descriptor:pass)!
        e.setDepthStencilState(depthState);e.setRenderPipelineState(cook)
        e.setFragmentBytes(&u,length:MemoryLayout<Uniforms>.stride,index:1)
        e.setFragmentBuffer(steel,offset:0,index:2)
        e.setFragmentTexture(grain,index:0);e.setFragmentTexture(sm,index:1);e.setFragmentTexture(ambient,index:2)
        bind(e)
        if blade {utensils[toolKey]!.draw(e)}
        if loaded {foods[foodKey]!.draw(e)}
        basins[bodyKey]!.draw(e);station.draw(e)
        if vapor>0.001 && mode==0 {
            e.setDepthStencilState(noWrite)
            e.setRenderPipelineState(steam)
            e.drawPrimitives(type:.triangle,vertexStart:0,vertexCount:6,instanceCount:72)
        }
        e.endEncoding()
        cmd.commit()
        return cmd
    }
}
