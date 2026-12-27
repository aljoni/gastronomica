import Foundation
import MetalKit
import simd

private struct Uniforms {
    var vp, sun:simd_float4x4
    var eye,right,up,view,layout:V4
    var material,progress,mixture,stove,pasta,guide,added:V4
}
final class Renderer {
    let device:MTLDevice, queue:MTLCommandQueue
    let shadow, cook, steam:MTLRenderPipelineState
    let finish:MTLComputePipelineState
    let depthState,noWrite:MTLDepthStencilState
    let grain,sm,color,depth:MTLTexture
    private var cache=[String:Storage]()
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
            p.depthAttachmentPixelFormat = .depth32Float
            p.rasterSampleCount=count
            if let frag {
                p.fragmentFunction=lib.makeFunction(name:frag)
                let b=p.colorAttachments[0]!
                b.pixelFormat=Renderer.format
                if vertex=="cloud"{
                    b.isBlendingEnabled=true
                    b.sourceRGBBlendFactor = .sourceAlpha;b.destinationRGBBlendFactor = .oneMinusSourceAlpha
                    b.destinationAlphaBlendFactor = .oneMinusSourceAlpha;b.sourceAlphaBlendFactor = .one
                }
            }
            return try d.makeRenderPipelineState(descriptor:p)
        }
        shadow=try pipeline("shadow",nil,1)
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
    func encode(_ target:MTLTexture,_ data:[Cell],_ c:Cue) throws -> MTLCommandBuffer {
        func geometry(_ key:String,_ constructor:()->Mesh)->Storage{
            if let g=cache[key] {return g}
            let g=Storage(device,constructor())
            cache[key]=g
            return g
        }
        var list=[Storage]()
        if c.scene>=5 && c.scene<=7{
            // Next cell and layer indices are distinct. A physical layer
            // can contain multiple numerical cells of different thickness.
            let n=data.count
            let end=data.last!.span.y
            let exploded=c.spread>0.001
            let key="stack-\(n)-\(exploded)-\(data.last!.span.z)"
            list.append(geometry(key){Mesh.stack(data,exploded)})
            list.append(geometry("dish"){Mesh.dish()})
            if c.scene==6{list.append(geometry("oven"){Mesh.oven()})}
            precondition(end>0 && end<200)
        }else if c.scene==1 || c.scene==2 {
            list.append(geometry("pot\(c.scene)"){Mesh.kettle(c.scene==2)})
        }else if c.scene==3 || c.scene==4{
            list.append(geometry("dough\(c.scene)"){Mesh.dough(c.scene==4)})
        }else{
            list.append(geometry("arrangement\(c.scene)"){Mesh.stillLife(c.scene)})
        }
        list.append(geometry("base\(c.scene)"){Mesh.base(c.scene)})
        let buffer=device.makeBuffer(bytes:data,length:data.count*MemoryLayout<Cell>.stride,options:.storageModeShared)!
        let focus=V3(c.x,c.y,c.z),a=c.yaw,b=c.pitch
        let eye=focus+V3(cos(b)*sin(a),sin(b),cos(b)*cos(a))*c.d
        let vp=perspective(3.06,Float(width)/Float(height))*look(eye,focus)
        let extent:Float=c.scene==4 ? 840:410
        let sun=ortho(extent,2500)*look(V3(-630,1000,-520),.zero)
        let p=c.prop
        let vapor=p[5].y
        var u=Uniforms(vp:vp,sun:sun,eye:V4(eye,0),right:V4(cos(a),0,-sin(a),0),
                  up:V4(-sin(a)*sin(b),cos(b),-cos(a)*sin(b),0),
                  view:V4(Float(c.scene),vapor,c.secs,Float(c.mode)),
                  layout:V4(c.amount,c.cut,c.spread,Float(data.count)),
                  material:p[0],progress:p[1],mixture:p[2],stove:p[3],
                  pasta:p[4],guide:p[5],added:p[6])
        func draw(_ enc:MTLRenderCommandEncoder){
            enc.setVertexBytes(&u,length:MemoryLayout<Uniforms>.stride,index:1)
            enc.setVertexBuffer(buffer,offset:0,index:3)
            for m in list {m.draw(enc)}
        }
        guard let cmd=queue.makeCommandBuffer() else{throw LabError("Metal queue failed")}
        let sp=MTLRenderPassDescriptor()
        sp.depthAttachment.texture=sm
        sp.depthAttachment.loadAction = .clear;sp.depthAttachment.storeAction = .store
        sp.depthAttachment.clearDepth=1
        let es=cmd.makeRenderCommandEncoder(descriptor:sp)!
        es.setDepthStencilState(depthState);es.setRenderPipelineState(shadow)
        es.setDepthBias(0.00003,slopeScale:0.70,clamp:0.00024)
        draw(es); es.endEncoding()
        let pass=MTLRenderPassDescriptor(),rt=pass.colorAttachments[0]!
        rt.texture=color;rt.resolveTexture=target
        rt.loadAction = .clear;rt.clearColor=MTLClearColorMake(0.034,0.025,0.021,1)
        rt.storeAction = .multisampleResolve
        pass.depthAttachment.texture=depth
        pass.depthAttachment.loadAction = .clear;pass.depthAttachment.clearDepth=1
        pass.depthAttachment.storeAction = .store
        let e=cmd.makeRenderCommandEncoder(descriptor:pass)!
        e.setDepthStencilState(depthState);e.setRenderPipelineState(cook)
        e.setFragmentBytes(&u,length:MemoryLayout<Uniforms>.stride,index:1)
        e.setFragmentTexture(grain,index:0);e.setFragmentTexture(sm,index:1)
        draw(e)
        if vapor>0.001 && c.amount<1 {
            e.setDepthStencilState(noWrite)
            e.setRenderPipelineState(steam)
            e.drawPrimitives(type:.triangle,vertexStart:0,vertexCount:6,instanceCount:102)
        }
        e.endEncoding()
        cmd.commit()
        return cmd
    }
}
