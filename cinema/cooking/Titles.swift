import CoreText
import AppKit
import MetalKit
final class Title {
    let texture:MTLTexture
    let g:CGContext
    let storage:MTLBuffer
    init(_ d:MTLDevice,_ w:Int,_ h:Int){
        let row=(w*4+255) & ~255
        storage=d.makeBuffer(length:h*row,options:.storageModeShared)!
        let desc=MTLTextureDescriptor.texture2DDescriptor(pixelFormat:.bgra8Unorm,width:w,height:h,mipmapped:false)
        desc.storageMode = .shared;desc.usage = .shaderRead
        texture=storage.makeTexture(descriptor:desc,offset:0,bytesPerRow:row)!
        g=CGContext(data:storage.contents(),width:w,height:h,bitsPerComponent:8,bytesPerRow:row,space:CGColorSpace(name:CGColorSpace.sRGB)!,bitmapInfo:CGBitmapInfo.byteOrder32Little.rawValue|CGImageAlphaInfo.premultipliedFirst.rawValue)!
        g.scaleBy(x:CGFloat(w)/3840,y:CGFloat(h)/2160)
    }
    let ivory=CGColor(srgbRed:1,green:0.968,blue:0.90,alpha:1)
    let honey=CGColor(srgbRed:1,green:0.788,blue:0.504,alpha:1)
    let pale=CGColor(srgbRed:0.946,green:0.92,blue:0.876,alpha:1)
    static let book="Baskerville", italic="Baskerville-Italic", sans="AvenirNext-Medium", caps="AvenirNext-DemiBold"
    static let history:[(Int,CGFloat)]={
        let raw=try! String(contentsOfFile:"states/observations.csv",encoding:.utf8)
        return raw.split(whereSeparator:{$0.isNewline}).compactMap{row in
            guard row.hasPrefix("bread,") else{return nil}
            let p=row.split(separator:",",omittingEmptySubsequences:false)
            guard p[1] != "before",p[5]=="oven",let d=Double(p[12]) else{return nil}
            return (Int(p[2])!,CGFloat(d))
        }
    }()
    func line(_ x:CGFloat,_ y:CGFloat,_ x2:CGFloat,_ y2:CGFloat,_ color:CGColor,_ w:CGFloat=3){
        g.setLineWidth(w);g.setStrokeColor(color)
        g.move(to:CGPoint(x:x,y:y));g.addLine(to:CGPoint(x:x2,y:y2));g.strokePath()
    }
    func txt(_ str:String,_ font:String,_ pt:CGFloat,_ x:CGFloat,_ y:CGFloat,_ color:CGColor,_ spaced:CGFloat=0,_ align:CGFloat=0) {
        let name=CTFontCreateWithName(font as CFString,pt,nil)
        let attrs:[NSAttributedString.Key:Any]=[.font:name,.kern:spaced,.foregroundColor:color]
        let obj=NSAttributedString(string:str,attributes:attrs)
        let shape=CTLineCreateWithAttributedString(obj)
        let w=CGFloat(CTLineGetTypographicBounds(shape,nil,nil,nil))
        let a=x-align*w
        precondition(a>=60 && a+w<=3780,"Overset: \(str)")
        g.textPosition=CGPoint(x:a,y:y)
        CTLineDraw(shape,g)
    }
    func centered(_ str:String,_ font:String,_ pt:CGFloat,_ y:CGFloat,_ color:CGColor,_ spaced:CGFloat=0){
        txt(str,font,pt,1920,y,color,spaced,0.5)
    }
    func mark(_ y:CGFloat,_ amount:CGFloat=1){
        let w:CGFloat=285*amount
        for sign:CGFloat in [-1,1]{line(1920+sign*39,y,1920+sign*w,y,honey,2.4)}
        g.saveGState();g.translateBy(x:1920,y:y);g.rotate(by:.pi/4)
        g.setFillColor(honey);g.fill(CGRect(x:-10,y:-10,width:20,height:20));g.restoreGState()
    }
    func rise(_ c:Cue) {
        let x:CGFloat=2440,y:CGFloat=207,w:CGFloat=1110,h:CGFloat=189
        let pr=Self.history.prefix(while:{$0.0<=c.index})
        var dx=x,dy=y
        line(x,y-1,x+w,y-1,ivory.copy(alpha:0.5)!,2)
        line(x,y+h,x+w,y+h,ivory.copy(alpha:0.26)!,2)
        g.setLineWidth(6);g.setStrokeColor(honey);g.setLineCap(.round)
        for (n,q) in pr {
            dx=x+w*CGFloat(n-60)/900;dy=y+h*(q-45)/15
            if n==60{g.move(to:CGPoint(x:dx,y:dy))}else{g.addLine(to:CGPoint(x:dx,y:dy))}
        }
        g.strokePath();g.setFillColor(ivory);g.fillEllipse(in:CGRect(x:dx-12,y:dy-12,width:24,height:24))
        txt("45",Self.sans,48,x-32,y-12,ivory,1,1)
        txt("60 mm",Self.sans,48,x-32,y+h-12,ivory,1,1)
        txt("0",Self.sans,48,x,y-59,ivory)
        txt("15 min",Self.sans,48,x+w,y-59,ivory,0,1)
    }
    func draw(_ c:Cue,_ s:LabSnapshot) {
        g.clear(CGRect(x:0,y:0,width:3840,height:2160))
        g.saveGState();defer{g.restoreGState()}
        g.setShadow(offset:CGSize(width:0,height:-3),blur:10,color:CGColor(gray:0,alpha:0.62))
        let t=CGFloat(c.drift),off=CGFloat(1-c.alpha)
        if c.card=="open" {
            g.translateBy(x:0,y:36*(t-0.5))
            centered("Gastronomica",Self.book,295,1087,ivory,-3)
            mark(949,1+t*0.33)
            centered("THE SCIENCE OF COOKING",Self.caps,54,790,honey,13)
            return
        }
        if c.card=="credits" {
            g.translateBy(x:0,y:t*26-13)
            centered("Gastronomica",Self.book,246,1642,ivory,-2)
            centered("An open-source computational food science engine",Self.italic,85,1496,pale)
            mark(1370,1+t*0.24)
            centered("Conceived and directed by Alex Nicholson",Self.sans,65,1228,ivory,1)
            centered("Developed and produced with AI assistance    ·    Apache License 2.0",Self.sans,55,1126,pale,1)
            centered("github.com/aljoni/gastronomica",Self.caps,79,883,honey,1.5)
            centered("Experimental simulation with procedural visualisation.",Self.sans,56,629,pale)
            centered("Baking predictions are unvalidated. Do not use to assess food safety.",Self.sans,56,540,pale)
            centered("Erik Satie     /     Gymnopédie No. 1     ·     Recording by Teknopazzo     ·     CC0",Self.italic,61,280,pale)
            return
        }
        func f(_ v:Double,_ precision:Int=1)->String{String(format:"%.*f",precision,v)}
        func pct(_ value:Double)->String{f(100*value,0)+"%"}
        func clock(_ value:Int)->String{String(format:"%02d:%02d",value/60,value%60)}
        var small="",large="",detail=""
        let r=s.regions.first
        switch c.card {
        case "egg":small="I    /    EGG";large="Albumen turns opaque";detail="Pan    \(f(s.panC,0)) °C"
        case "gel":
            small="THICK ALBUMEN    /    MID-LAYER";large="Protein denaturation"
            detail=pct(s.regions[1].cells[20].denatured)
        case "eggHeat":
            small="TEMPERATURE    /    SECTION";large="Through the yolk"
            detail="Dome centre    \(f(s.regions[2].midC)) °C"
        case "bacon":
            small="II    /    STREAKY BACON";large="Uneven contraction";detail="Pan    \(f(s.panC,0)) °C"
        case "lift":
            small="AFTER THE TURN";if !s.turned{small="BEFORE THE TURN"}
            large="Maximum lift";detail=f(s.strip!.maxLiftMm)+" mm"
        case "contact":small="SUPPORT    /    ORANGE IN CONTACT";large="Pan contact";detail=pct(s.strip!.contact)+" of area"
        case "lipid":small="TRANSFER TO THE PAN";large="Released fat";detail=f(s.strip!.lipidG,2)+" g"
        case "butter":small="III    /    THE PAN";large="Butter, before the steak";detail="Added    "+f(s.medium!.initialKg*1000,0)+" g at "+f(s.medium!.initialTemperatureC,0)+" °C"
        case "medium":small="BEEF    /    BUTTER";large="Pan temperature";detail=f(s.vessel!.panC,0)+" °C"
        case "dry":small="SEPARATE TRIAL    /    DRY PAN";large="Direct contact";detail="Fixed    "+f(s.panC,0)+" °C"
        case "steakHeat":small="TEMPERATURE    /    SECTION";large="Beneath the sear";detail="Centre    "+f(r!.midC)+" °C"
        case "rest":small="OFF THE HEAT";large="Carryover";detail="Centre    "+f(r!.midC)+" °C"
        case "oven":small="IV    /    THE OVEN";large="Radiation, air and stone";detail="Prescribed    "+f(s.panC,0)+" °C"
        case "dough":
            small="WHEAT    /    "+f(s.oven!.grams,0)+" g PREPARATION"
            large="Proofed dough";detail=pct(s.oven!.hydration)+" hydration    ·    "+f(s.oven!.proofSeconds/60,0)+" min proof"
        case "rise":
            small="SIMULATED BAKE    /    "+clock(c.index-60)
            large="Oven spring    "+f(s.currentDepthMm)+" mm";rise(c)
        case "drying":
            small="SIMULATED BAKE    /    "+clock(c.index-60)
            large="Water at the crown";detail=f(100*r!.cells.last!.moisture)+"% by mass"
        case "loaf":small="35 MINUTES    /    IN THE OVEN";large="The crust";detail=f(s.volumeMl/s.initialMl,2)+" × initial volume"
        case "breadHeat":small="TEMPERATURE    /    SECTION";large="The warm centre";detail=f(r!.midC)+" °C"
        case "water":small="WATER BY MASS    /    SECTION";large="Crumb and crust"
            detail=pct(r!.cells[20].moisture)+" mid-layer    ·    "+pct(r!.cells.last!.moisture)+" crown"
        case "set":small="STRUCTURE    /    SECTION";large="A set crumb";detail="Ivory  ·  set     /     Amber  ·  crust"
        case "cool":small="COOLING    /    "+clock(c.index-2160);large="Out of the oven";detail="Centre    "+f(r!.midC)+" °C"
        default:break
        }
        g.translateBy(x:0,y:-18*off)
        if ["eggHeat","steakHeat","breadHeat","water"].contains(c.card){legend(water:c.card=="water")}
        line(224,338,338,338,honey,3)
        txt(small,Self.caps,52,377,322,honey,5)
        txt(large,Self.book,114,218,173,ivory,-1)
        if !detail.isEmpty{txt(detail,Self.sans,75,3616,184,ivory,1,1)}
    }
    // Scale keys follow Kitchen.metal palette(), before the weak lighting cue on the field.
    func legend(water:Bool) {
        let n=120
        func blend(_ a:V3,_ b:V3,_ w:Float)->V3{a+(b-a)*w}
        g.saveGState()
        g.setShadow(offset:.zero,blur:0,color:nil)
        for i in 0..<n{
            let x=Float(i)/Float(n-1)
            let c=water ?
                blend(blend(V3(0.19,0.082,0.048),V3(0.95,0.76,0.46),smooth(0,0.42,x)),blend(V3(0.11,0.7,0.79),V3(0.02,0.19,0.49),smooth(0.70,1,x)),smooth(0.35,0.76,x)) :
                blend(blend(V3(0.1,0.17,0.45),V3(0.03,0.75,0.74),smooth(0.03,0.27,x)),blend(V3(0.99,0.78,0.20),V3(0.79,0.09,0.08),smooth(0.52,0.94,x)),smooth(0.21,0.52,x))
            g.setFillColor(CGColor(srgbRed:CGFloat(c.x),green:CGFloat(c.y),blue:CGFloat(c.z),alpha:1))
            g.fill(CGRect(x:2820+i*5,y:323,width:6,height:28))
        }
        g.restoreGState()
        txt("0",Self.sans,46,2788,320,ivory,0,1)
        txt(water ? "100%" : "220 °C",Self.sans,46,3616,320,ivory,0,1)
    }
}
