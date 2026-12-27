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
    let cold=CGColor(srgbRed:0.53,green:0.87,blue:1,alpha:1)
    func f(_ v:Double,_ n:Int=1)->String{String(format:"%.*f",n,v).replacingOccurrences(of:"-",with:"−")}
    func clock(_ t:Int)->String{String(format:"%02d:%02d",t/60,t%60)}

    func legend(_ field:Int) {
        let labels=[1:("0","90","180 °C"),2:("0","50","100%"),3:("0","50","100%"),4:("0","150","300+ mm"),5:("0","17.5","35+%"),6:("0","50","100%")]
        guard let l=labels[field] else{return}
        let start:CGFloat=2710
        for i in 0..<400 {
            let a=CGFloat(i)/200, t=a>1 ? a-1:a
            let x: [CGFloat]=a>1 ? [0.18,0.78,0.68]:[0.18,0.1,0.43]
            let y: [CGFloat]=a>1 ? [0.996,0.72,0.24]:[0.18,0.78,0.68]
            func c(_ j:Int)->CGFloat{x[j]*(1-t)+y[j]*t}
            g.setFillColor(CGColor(srgbRed:c(0),green:c(1),blue:c(2),alpha:1))
            g.fill(CGRect(x:start+CGFloat(i)*2.2,y:175,width:3,height:23))
        }
        for (i,v) in [l.0,l.1,l.2].enumerated(){
            txt(v,Self.sans,50,start+CGFloat(i*440),240,ivory,0,0.5)
        }
    }

    func trace(_ tracks:[Series],_ egg:Bool){
        let key=egg ? "coagulated":"denatured"
        centered("THREE TREATMENTS    /    ONE STARTING MATERIAL",Self.caps,48,1860,honey,7)
        centered(egg ? "A change in the order":"Same pan. Different histories.",Self.book,140,1662,ivory,-2)
        centered(egg ? "Aggregated share of total protein   ·   model estimate":"Denatured share of total protein   ·   model estimate",Self.sans,61,1541,pale)
        let maxT=tracks[0].stats.last!["t"]!
        let x0:CGFloat=488, w:CGFloat=2820
        func x(_ t:Double)->CGFloat{x0+w*CGFloat(t/maxT)}
        func y(_ f:Double)->CGFloat{596+CGFloat(f)*811}
        for pct in [0,25,50,75,100]{
            let yy=y(Double(pct)/100)
            line(x0,yy,x0+w,yy,ivory.copy(alpha:0.25)!,2)
            txt("\(pct)%",Self.sans,49,x0-43,yy-16,pale,0,1)
        }
        for sec in egg ? [0,60,120,180,240]:[0,60,120,180,240,318]{
            let xx=x(Double(sec))
            line(xx,596,xx,1407,pale.copy(alpha:egg && sec==120 ? 0.60 : 0.13)!,2)
            txt(clock(sec),Self.sans,47,xx,517,pale,1,0.5)
        }
        for (i,t) in tracks.enumerated(){
            let rows=t.stats
            let color=[ivory,honey,cold][i]
            g.beginPath();g.move(to:CGPoint(x:x(0),y:y(rows[0][key]!)))
            for j in stride(from:1, to:rows.count, by:2) {
                let row=rows[j];g.addLine(to:CGPoint(x:x(row["t"]!),y:y(row[key]!)))
            }
            let last=rows.last![key]!
            g.addLine(to:CGPoint(x:x(maxT),y:y(last)))
            g.setLineWidth(9);g.setStrokeColor(color);g.strokePath()
            g.setFillColor(color);g.fillEllipse(in:CGRect(x:x(maxT)-14,y:y(last)-14,width:28,height:28))
            let xx=CGFloat(830+i*1090)
            txt(["Still","Every 24 s","Every 4 s"][i]+"     "+f(100*last)+"%",Self.caps,66,xx,335,color,0,0.5)
        }
        centered(egg ? "Planned endpoint at 02:00     ·     Extended observation through 04:00":"Elapsed time on the prescribed pan     ·     Whole sample, weighted by protein",Self.italic,62,156,pale)
    }

    func draw(_ c:Cue,_ still:Series,_ pulse:Series,_ often:Series,_ track:Series,_ egg:Bool) {
        g.clear(CGRect(x:0,y:0,width:3840,height:2160))
        g.saveGState();defer{g.restoreGState()}
        g.setShadow(offset:CGSize(width:0,height:-3),blur:10,color:CGColor(gray:0,alpha:0.74))
        let j=Int(floor(c.index*10+1e-8)),o=track.stats[j],t=CGFloat(c.drift)
        let tag=egg ? "The Art of Scrambling":"Breaking Apart"
        let ii=Self.italic,ss=Self.sans,book=Self.book,cap=Self.caps
        let time=clock(Int(c.index.rounded()))
        func v(_ key:String,_ n:Int=1)->String{f(o[key]!,n)}
        if c.card=="open"{
            g.translateBy(x:0,y:38*(t-0.5))
            centered("G A S T R O N O M I C A",cap,67,1376,ivory,10)
            mark(1240,1+t*0.3)
            centered(tag,ii,egg ? 312:374,844,ivory,-5)
            centered(egg ? "II    /    WHOLE EGG":"I    /    MINCED BEEF",cap,54,618,honey,11)
            return
        }
        if c.card=="credits"{
            g.translateBy(x:0,y:24*(t-0.5))
            centered("Gastronomica",book,218,1690,ivory,-4)
            centered(tag,ii,111,1535,cold)
            mark(1405,1+t*0.18)
            centered("Conceived and directed by Alex Nicholson",ss,67,1246,ivory)
            centered("Developed with substantial AI assistance from ChatGPT and OpenAI Codex",ss,52,1138,pale)
            centered("github.com/aljoni/gastronomica",cap,66,950,honey)
            centered("Virtual experiment    /    Procedural surfaces, steam and sound",ss,54,689,ivory)
            centered("Motion and fracture are model approximations. Predictions are unvalidated.",ss,52,576,pale)
            centered("Do not use this film to assess food safety or suitability for consumption.",ss,52,463,pale)
            return
        }
        if c.card=="trace" {trace([still,pulse,often],egg);return}
        if c.source=="pair" {
            let thermal=c.card=="heat"
            let key=thermal ? "topC" : c.card=="primary" ? "coagulated":"massG"
            for (i,series) in [still,often].enumerated(){
                let x=CGFloat(960+i*1920)
                let value=series.get(c.index).obs[key]!
                txt(i==0 ? "UNDISTURBED":"EVERY 4 SECONDS",cap,51,x,1927,i==0 ? ivory:cold,6,0.5)
                let number=thermal ? f(value)+" °C" : key=="massG" ? f(value)+" g":f(100*value)+"%"
                txt(number,book,114,x,1780,ivory,-1,0.5)
            }
        }
        let label=["pulse":"EVERY 24 s","still":"UNDISTURBED","often":"EVERY 4 s","pair":"MATCHED TIME"][c.source]!
        var eyebrow=label+"    /    "+time
        var large="",aside=""
        switch c.card {
        case "raw":
            eyebrow="MATCHED START    /    "+v("panC",0)+" °C PAN"
            large=egg ? "One hundred grams of beaten egg":"One hundred and fifty grams of mince"
            aside="Still    /    24 s    /    4 s"
        case "edge":
            large=egg ? "A blade slips beneath the liquid":"A blade lifts the first clump"
            aside="Contact   "+f(o["contactMm2"]!/100,0)+" cm²"
        case "foot":
            large="The footprint changes"
            aside="Orange   supported     /     Violet   lifted"
        case "early":
            large=egg ? "Distance travelled":"Fat at the upper face"
        case "pulse":
            large=egg ? "A slower rhythm":"Tension breaks the links"
            aside=egg ? "Mean   "+v("meanC")+" °C":v("broken",0)+" links broken"
        case "heat":
            large="Mean upper-face temperature"
        case "bonds":
            large=egg ? "Protein aggregation at the surface":"A map of connected fragments"
            if !egg {aside="Colour identifies a group"}
        case "primary":
            if egg {large="Share of protein aggregated";aside="Planned endpoint"}
            else {large="Denaturation at the upper face"}
        case "clump":
            large=egg ? "A map of modelled links":"Moisture at the upper face"
            if egg {aside="Colour identifies a group"}
        case "macro":
            large=egg ? "Curd detail is illustrative":"Colour can be deceptive"
            aside=egg ? "Motion follows recorded parcels":"Very little Maillard reaction"
        case "compare":
            large="Mass remaining in the mince"
            if egg {large="Mass remaining in the egg"}
            aside=egg ? "Extended observation":"Excludes released liquid"
        case "verdict":
            eyebrow="LIMITS OF THE MODEL    /    "+time
            large=egg ? "Curd size depends on the link model":v("poolFatG",2) + " g of fat released"
            aside=egg ? "No measured curd diameters":"USDA   ≈ 8 g    /    different protocol"
        default:break
        }
        line(212,342,322,342,honey,3)
        txt(eyebrow,cap,48,355,325,honey,5)
        txt(large,book,98,207,166,ivory,-1)
        if !aside.isEmpty { txt(aside,ss,57,3622,184,pale,0,1) }
        if [1,2,3,4,5,6].contains(c.b) { legend(c.b) }
    }
}
