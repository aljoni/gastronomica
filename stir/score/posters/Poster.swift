import AppKit
import CoreText
import MetalKit

/// Two independently framed stills from the numerical studies. Grade directly
/// into sRGB for a JPEG cover, without the intermediate YUV movie conversion.
struct Shot {
    let egg:Bool, second:Double, yaw:Float, pitch:Float, distance:Float, x:Float, y:Float, z:Float, focusOffset:Float
    var source:String { egg ? "egg-often":"mince-often" }
    var file:String { (egg ? "The-Art-of-Scrambling":"Breaking-Apart")+"-Musical.jpg" }
}

struct CoverLens {
    var optics,edit,art:V4
}
@main enum Posters {
    static let w=3840,h=2160
    static let shots=[
        Shot(egg:false,second:157.4,yaw:-0.29,pitch:0.715,distance:180,x:-61,y:7,z:-5,focusOffset:-8),
        Shot(egg:true,second:197.2,yaw:0.28,pitch:0.835,distance:173,x:-49,y:7,z:17,focusOffset:-2)
    ]
    static func main() throws {
        let out=URL(fileURLWithPath:CommandLine.arguments[1],isDirectory:true)
        guard let device=MTLCreateSystemDefaultDevice() else {throw LabError("Metal is unavailable")}
        let r=try KitchenRenderer(device,URL(fileURLWithPath:"cache/Ice.metal"))
        let grade=try String(contentsOfFile:"Finish.metal",encoding:.utf8)+"""

        kernel void still(texture2d<float> src [[texture(0)]], depth2d_ms<float> depth [[texture(1)]],
                          texture2d<float> spare [[texture(2)]],texture2d<float> text [[texture(3)]],
                          texture2d<float,access::write> out [[texture(4)]], constant Lens &l [[buffer(1)]],
                          uint2 pos [[thread_position_in_grid]]) {
           float3 rgb=frame(src,depth,spare,text,l,pos);
           out.write(float4(rgb,1.),pos);
        }
        """
        let lib=try device.makeLibrary(source:grade,options:nil)
        let pipe=try device.makeComputePipelineState(function:lib.makeFunction(name:"still")!)
        let surface=r.target(w,h)
        let desc=MTLTextureDescriptor.texture2DDescriptor(pixelFormat:.bgra8Unorm,width:w,height:h,mipmapped:false)
        desc.storageMode = .shared;desc.usage = .shaderWrite
        let photo=device.makeTexture(descriptor:desc)!
        let title=Title(device,w,h)
        let spare=r.target(w,h)
        print(device.name,"Metal",w,h,"4× MSAA")
        for s in shots {
            let record=try Series(s.source).get(s.second)
            var view=Presentation()
            view.orbit=Orbit(yaw:s.yaw,pitch:s.pitch,distance:s.distance,offset:V2(s.x,s.z))
            r.lensY=s.y
            view.quality=2;view.phase=Float(s.second)
            let cmd=try r.encode(surface,record,view)
            let pass=r.queue.makeCommandBuffer()!, e=pass.makeComputeCommandEncoder()!
            var lens=CoverLens(optics:V4(s.distance+s.focusOffset,2.05,0,0),edit:V4(1.022,0,0,0),art:.zero)
            e.setComputePipelineState(pipe)
            for (i,t) in [surface,r.depthImage,spare,title.texture,photo].enumerated(){e.setTexture(t,index:i)}
            e.setBytes(&lens,length:MemoryLayout<CoverLens>.stride,index:1)
            e.dispatchThreads(.init(width:w,height:h,depth:1),threadsPerThreadgroup:.init(width:16,height:8,depth:1))
            e.endEncoding();pass.commit();pass.waitUntilCompleted()
            if let error=cmd.error ?? pass.error {throw error}
            photo.getBytes(title.storage.contents(),bytesPerRow:w*4,from:MTLRegionMake2D(0,0,w,h),mipmapLevel:0)
            decorate(title,s.egg)
            let rep=NSBitmapImageRep(cgImage:title.g.makeImage()!)
            let url=out.appendingPathComponent(s.file)
            var ok=false
            for q in [0.95,0.93,0.90,0.88,0.86,0.84,0.82,0.78] {
                let result=rep.representation(using:.jpeg,properties:[.compressionFactor:q])!
                if result.count>=2_000_000 {continue}
                try result.write(to:url,options:.withoutOverwriting)
                print(s.source,s.second,s.file,result.count,"bytes. Quality",q)
                ok=true; break
            }
            precondition(ok)
        }
    }
    static func decorate(_ title:Title,_ egg:Bool) {
        let g=title.g
        let cs=CGColorSpace(name:CGColorSpace.sRGB)!
        let midnight=CGColor(srgbRed:0.039,green:0.033,blue:0.029,alpha:1)
        func shade(_ x0:Int,_ y0:Int,_ x1:Int,_ y1:Int,_ amounts:[CGFloat]){
            let colors=amounts.map{midnight.copy(alpha:$0)!}
            let gradient=CGGradient(colorsSpace:cs,colors:colors as CFArray,locations:nil)!
            g.drawLinearGradient(gradient,start:CGPoint(x:x0,y:y0),end:CGPoint(x:x1,y:y1),options:[.drawsBeforeStartLocation,.drawsAfterEndLocation])
        }
        shade(0,1240,3260,980,[0.943,0.907,0.827,0.536,0.095,0.012])
        shade(0,0,0,760,[0.58,0.122,0])
        shade(0,2160,0,1610,[0.41,0.125,0])
        let accent=egg ? title.honey:CGColor(srgbRed:1,green:0.677,blue:0.415,alpha:1)
        let ivory=title.ivory
        let l:CGFloat=220
        g.setShadow(offset:CGSize(width:0,height:-4),blur:14,color:CGColor(gray:0,alpha:0.75))
        title.txt("GASTRONOMICA",Title.caps,95,l+10,1830,accent,23)
        title.txt(egg ? "The Art of":"Breaking",Title.book,egg ? 397:478,l,1270,ivory,-9)
        title.txt(egg ? "Scrambling":"Apart",Title.italic,egg ? 453:539,egg ? l-2:l+42,823,ivory,-11)
        let y:CGFloat=580
        title.line(l+10,y,l+98,y,accent,4)
        g.saveGState();g.translateBy(x:l+134,y:y);g.rotate(by:.pi/4)
        g.setFillColor(accent);g.fill(CGRect(x:-14,y:-14,width:28,height:28));g.restoreGState()
        title.line(l+170,y,l+640,y,accent,4)
        title.txt(egg ? "Chopin   ·   Minute Waltz":"Bach   ·   Goldberg Variations, VIII",Title.caps,99,l+10,382,accent,-1)
        title.txt(egg ? "Olga Gurevich, piano":"Kimiko Ishizaka, piano",Title.sans,87,l+10,245,title.pale,2)
    }
}
