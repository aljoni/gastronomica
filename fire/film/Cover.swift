import MetalKit
import AppKit
import CoreText

/// Poster rendered from a single state with the same shader as the film.
@main enum Cover {
    static func main() throws {
        let w=3840, h=2160
        let d=MTLCreateSystemDefaultDevice()!
        let r=try KitchenRenderer(d,URL(fileURLWithPath:"cache/Ice.metal"))
        let time=Int(CommandLine.arguments[2])!
        let s=try Series("split").get(time)
        let title=Title(d,w,h),g=title.g
        let box=CGRect(x:0,y:0,width:w,height:h)
        var v=Presentation()
        v.orbit=Orbit(yaw:-0.05,pitch:Float(CommandLine.arguments[3])!,distance:Float(CommandLine.arguments[4])!,offset:V2(0,0))
        r.lensY=Float(CommandLine.arguments[5])!
        v.quality=2;v.phase=46;v.cut=CommandLine.arguments[6]=="section"
        v.field=CommandLine.arguments[7]=="heat" ? .temperature : .appearance
        g.draw(try r.image(w,h,s,v),in:box)
        let gradient=CGGradient(colorsSpace:CGColorSpace(name:CGColorSpace.sRGB)!,
            colors:[CGColor(gray:0.05,alpha:0), CGColor(srgbRed:0.051,green:0.033,blue:0.025,alpha:0.8),
                CGColor(srgbRed:0.034,green:0.023,blue:0.022,alpha:0.98)] as CFArray,locations:[0,0.59,1])!
        g.drawLinearGradient(gradient,start:CGPoint(x:0,y:1190),end:CGPoint(x:0,y:2160),options:[])
        g.setShadow(offset:CGSize(width:0,height:-5),blur:9,color:CGColor(gray:0,alpha:0.7))
        title.centered("GASTRONOMICA",Title.caps,85,1930,title.honey,20)
        title.txt("Fire",Title.book,483,1620,1466,title.ivory,-8,1)
        title.txt("and",Title.italic,296,1920,1492,title.honey,-7,0.5)
        title.txt("Ice",Title.book,483,2215,1466,title.cold,-8)
        let out=URL(fileURLWithPath:CommandLine.arguments[1])
        let rep=NSBitmapImageRep(cgImage:g.makeImage()!)
        try rep.representation(using:.jpeg,properties:[.compressionFactor:0.91])!.write(to:out)
    }
}
