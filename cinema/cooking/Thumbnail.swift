// Use the very same 35-minute snapshot for the cover as for the thermal reveal.
import MetalKit
import AppKit
import CoreText
@main enum Cover {
    static func main() throws {
        let w=3840,h=2160
        let d=MTLCreateSystemDefaultDevice()!
        let base=ProcessInfo.processInfo.environment["LAB"]!
        let r=try KitchenRenderer(d,URL(fileURLWithPath:base+"/Shaders/Kitchen.metal"))
        let s=try JSONDecoder().decode(LabSnapshot.self,from:Data(contentsOf:URL(fileURLWithPath:"states/bread-before-2160.json")))
        let title=Title(d,w,h),g=title.g
        let box=CGRect(x:0,y:0,width:w,height:h)
        var v=Presentation()
        v.orbit=Orbit(yaw:-0.15,pitch:0.29,distance:181,offset:V2(0,1))
        r.lensY=44;v.quality=2;v.phase=166.5
        g.draw(try r.image(w,h,s,v),in:box)
        v.cut=true;v.field = .temperature
        g.saveGState()
        g.move(to:CGPoint(x:2000,y:0))
        g.addLine(to:CGPoint(x:3840,y:0));g.addLine(to:CGPoint(x:3840,y:2160))
        g.addLine(to:CGPoint(x:2520,y:2160));g.closePath()
        g.clip()
        g.draw(try r.image(w,h,s,v),in:box)
        g.restoreGState()
        title.line(2000,0,2407,1692,title.ivory.copy(alpha:0.85)!,5)
        let gradient=CGGradient(colorsSpace:CGColorSpace(name:CGColorSpace.sRGB)!,
            colors:[CGColor(srgbRed:0.035,green:0.026,blue:0.02,alpha:0.09),
                    CGColor(srgbRed:0.04,green:0.026,blue:0.014,alpha:0.91),
                    CGColor(srgbRed:0.04,green:0.026,blue:0.018,alpha:1)] as CFArray,locations:[0,0.67,1])!
        g.drawLinearGradient(gradient,start:CGPoint(x:0,y:1390),end:CGPoint(x:0,y:2160),options:[])
        g.setShadow(offset:CGSize(width:0,height:-4),blur:10,color:CGColor(gray:0,alpha:0.65))
        title.centered("Gastronomica",Title.book,385,1771,title.ivory,-4)
        title.centered("THE SCIENCE OF COOKING",Title.caps,83,1604,title.honey,15)
        let thumb=CGContext(data:nil,width:1600,height:900,bitsPerComponent:8,bytesPerRow:0,
            space:CGColorSpace(name:CGColorSpace.sRGB)!,bitmapInfo:CGImageAlphaInfo.noneSkipLast.rawValue)!
        thumb.interpolationQuality = .high
        thumb.draw(g.makeImage()!,in:CGRect(x:0,y:0,width:1600,height:900))
        try writePNG(thumb.makeImage()!,URL(fileURLWithPath:CommandLine.arguments[1]))
    }
}
