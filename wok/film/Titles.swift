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

    static let music=ProcessInfo.processInfo.environment["SCORE"]=="1"
    static let graph:([[Double]],[String])={
        let s=try! Series("toss")
        let end=s.get(270)
        let order=(0..<end.count).sorted{end.rows[5*$0+2].z < end.rows[5*$1+2].z}
        let ids=[order.first!,order.last!]
        let names=["Beef","Pepper","Pepper","Onion"]
        let labels=ids.map{names[Int(end.rows[5*$0+1].z)]+"    /    "+String($0)}
        let values=(90...270).map { second -> [Double] in
            let r=s.get(Double(second))
            return ids.map{Double(r.rows[5*$0+2].z)}
        }
        precondition(values.joined().allSatisfy{ $0>=0 && $0<=100 })
        return (values,labels)
    }()
    func legend(_ field:Int) {
        if field==3 {
            let keys=["On steel","Supported","Blade","In flight"]
            let cols:[CGColor]=[CGColor(srgbRed:0.996,green:0.72,blue:0.24,alpha:1),
                CGColor(gray:0.65,alpha:1),CGColor(srgbRed:0.18,green:0.82,blue:0.675,alpha:1),
                CGColor(srgbRed:0.56,green:0.38,blue:1,alpha:1)]
            for i in 0..<4 {
                let x=CGFloat([2160,2540,2980,3300][i])
                g.setFillColor(cols[i]);g.fillEllipse(in:CGRect(x:x,y:169,width:40,height:40))
                txt(keys[i],Self.sans,54,x+61,169,ivory)
            }
            return
        }
        let opts=[1:["0","150","300 °C"],2:["0","90","180 °C"],4:["0","50","100 %"],5:["0","0.5","1+ mm"]]
        guard let labels=opts[field] else{return}
        let start:CGFloat=2650
        g.saveGState(); g.setShadow(offset:.zero,blur:0,color:nil)
        for i in 0..<400{
            let a=CGFloat(i)/200,t=a>1 ? a-1:a
            let x:[CGFloat]=a>1 ? [0.18,0.78,0.68]:[0.18,0.1,0.43]
            let y:[CGFloat]=a>1 ? [0.996,0.72,0.24]:[0.18,0.78,0.68]
            func mix(_ j:Int)->CGFloat{x[j]*(1-t)+y[j]*t}
            g.setFillColor(CGColor(srgbRed:mix(0),green:mix(1),blue:mix(2),alpha:1))
            g.fill(CGRect(x:start+CGFloat(i)*2.2,y:159,width:3,height:24))
        }
        g.restoreGState()
        for i in 0..<3{txt(labels[i],Self.sans,51,start+CGFloat(i*440),221,ivory,0,0.5)}
    }
    func trace(){
        let (rows,labels)=Self.graph
        centered("STIR AND TOSS    /    TWO INDIVIDUAL HISTORIES",Self.caps,48,1855,honey,7)
        centered("One wok, two very different journeys",Self.book,134,1659,ivory,-2)
        centered("Mean temperature within each piece    ·    °C",Self.sans,59,1530,pale)
        func x(_ i:Int)->CGFloat {510+CGFloat(i)*15.8}
        func y(_ temp:Double)->CGFloat {586+CGFloat(temp)*7.92}
        for j in stride(from:0,through:100,by:20){
            let yy=y(Double(j))
            line(x(0),yy,x(180),yy,ivory.copy(alpha:0.20)!,2)
            txt(String(j),Self.sans,48,x(0)-42,yy-17,pale,0,1)
        }
        for i in stride(from:0,through:180,by:30){
            line(x(i),y(0),x(i),y(100),ivory.copy(alpha:0.15)!,2)
            txt(clock(i),Self.sans,49,x(i),y(0)-81,pale,1,0.5)
        }
        for i in 0...1 {
            let col=i==0 ? cold:honey
            g.beginPath();g.move(to:CGPoint(x:x(0),y:y(rows[0][i])))
            for j in 1...180{g.addLine(to:CGPoint(x:x(j),y:y(rows[j][i])))}
            g.setStrokeColor(col);g.setLineWidth(9);g.strokePath()
            g.setFillColor(col);g.fillEllipse(in:CGRect(x:x(180)-14,y:y(rows[180][i])-14,width:28,height:28))
            let label=labels[i]
            txt(label+"      "+f(rows[180][i])+" °C",Self.caps,67,CGFloat(1160+1520*i),319,col,0,0.5)
        }
        centered("Time since loading    ·    Final extremes in this run    ·    Sensitive to time step",Self.italic,59,155,pale)
    }
    func draw(_ c:Cue,_ r:Record,_ left:Record?){
        g.clear(CGRect(x:0,y:0,width:3840,height:2160))
        g.saveGState();defer{g.restoreGState()}
        g.setShadow(offset:CGSize(width:0,height:-3),blur:10,color:CGColor(gray:0,alpha:0.78))
        let phase=CGFloat(c.drift),ii=Self.italic,ss=Self.sans,bb=Self.book,cap=Self.caps
        func v(_ key:String,_ n:Int=1)->String{f(r.obs[key]!,n)}
        let tag="Breath of the Wok"
        if c.card=="thumb"{
            centered("G A S T R O N O M I C A",cap,83,1815,ivory,14)
            mark(1670)
            centered(tag,ii,411,450,ivory,-4)
            centered(Self.music ? "MUSICAL EDITION    /    THE GONG STRIKES ONE" : "A VIRTUAL EXPERIMENT",cap,62,220,honey,10)
            return
        }
        if c.card=="open"{
            g.translateBy(x:0,y:42*(phase-0.5))
            centered("G A S T R O N O M I C A",cap,68,1400,ivory,10)
            mark(1254,1+phase*0.28)
            centered(tag,ii,335,853,ivory,-5)
            centered("A VIRTUAL EXPERIMENT",cap,56,638,honey,11)
            return
        }
        if c.card=="credits"{
            centered("Gastronomica",bb,179,1800,ivory,-3)
            centered(tag,ii,101,1662,honey)
            mark(1550,1+phase*0.2)
            centered("Conceived and directed by Alex Nicholson",ss,68,1398,ivory)
            centered("Developed and produced with substantial AI assistance from ChatGPT and OpenAI Codex",ss,51,1296,pale)
            if Self.music {
                centered("MM3023    /    Incidental Tune",bb,86,1105,ivory)
                centered("The Gong Strikes One    ·    Hong Kong Music Miniatures    /    Demo Performances",ss,54,1000,honey)
                centered("Lee King Chi   ·   Steel-stringed zheng          Tong Hoi Wun   ·   Pipa",ss,55,895,ivory)
                centered("Kong Chan   ·   Dizi          Nero Lee   ·   Erhu",ss,55,798,ivory)
                centered("CC0 composition    ·    Demo recording used under the project’s reuse terms",ss,46,692,pale)
            }else{
                centered("Heat, contact and motion recorded in Gastronomica Core",bb,83,1007,ivory)
                centered("Material detail, vapour and cooking sounds are procedural.",ss,56,876,pale)
            }
            centered("Experimental models    ·    Illustrative surfaces and sound    ·    No physical validation",ss,50,478,pale)
            centered("Do not use these results to assess food safety or suitability for consumption.",ss,53,376,ivory)
            centered("github.com/aljoni/gastronomica",cap,59,205,honey)
            return
        }
        if c.card=="trace"{trace();return}
        if c.card=="verdict"{
            centered("THE LIMITS OF THE EXPERIMENT",cap,54,1560,honey,8)
            centered("What gives a wok its breath?",ii,190,1245,ivory,-1)
            mark(1090,1+phase*0.25)
            centered("The model predicts very little browning in these wet pieces.",ss,76,891,ivory)
            centered("It cannot resolve oil smoke, flame chemistry or aroma.",ss,71,746,pale)
            centered("Wok hei remains an open question.",ii,99,493,honey)
            return
        }
        if let l=left {
            let heat=c.card=="power",ct=c.card=="time"
            for (i,data) in [l,r].enumerated(){
                let x=CGFloat(960+i*1920)
                let label=heat ? (i==0 ? "CENTRAL HEAT":"RING HEAT"):(i==0 ? "UNDISTURBED":"STIR AND TOSS")
                txt(label,cap,51,x,1927,i==0 ? ivory:honey,6,0.5)
                let value=data.obs[heat ? "peakC":ct ? "onS":"foodC"]!
                txt(f(value)+(ct ? " s":" °C"),bb,116,x,1774,ivory,-1,0.5)
            }
        }
        var eyebrow="SIMULATION    /    "+clock(Int(c.index))+"    /    "
        var large="",side=""
        switch c.card{
        case "steel":eyebrow+="CARBON STEEL    /    1.65 kW ABSORBED";large="A ring of heat forms"
        case "power":eyebrow+="EQUAL INPUT POWER";large="Peak steel temperature"
        case "oil":eyebrow+="12 g OF OIL";large="Gravity draws the film inward"
        case "pieces":eyebrow+="BEEF    /    PEPPER    /    ONION";large="91 pieces enter at 8 °C";side=v("massG")+" g in the wok"
        case "slope":eyebrow+="BEFORE THE FIRST STROKE";large="Pieces slide and stack";side=f(r.obs["contact"]!*100,0)+"% touch steel"
        case "blade":eyebrow+="THE FIRST SWEEP";large="The blade lifts one layer";side=v("areaCm2",0)+" cm² in direct contact"
        case "motion":eyebrow+="PRESCRIBED MOTION";large="The wok tilts as it moves";side="Slow motion"
        case "flight":eyebrow+="LOSS OF SUPPORT";large="Which pieces leave the surface?"
        case "return":eyebrow+="LANDING";large="Contact restores a path for heat";side=v("areaCm2",0)+" cm²"
        case "thermal":eyebrow+="THROUGH EACH PIECE";large="Mean temperature"
        case "scrape":eyebrow+="A FRESH FACE";large="The blade can turn a piece";side=v("turns",0)+" turns so far"
        case "release":eyebrow+="INSTANT BLADE WITHDRAWAL";large="A brief loss of support"
        case "water":eyebrow+="THE WATER LEFT INSIDE";large="Moisture by mass"
        case "arc":eyebrow+="TOSS BURST    /    SLOW MOTION";large="Most pieces stay supported";side=f(100*r.obs["air"]!,0)+"% in flight"
        case "compare":eyebrow+="FOOD    /    MASS-WEIGHTED MEAN";large="Where the heat went"
        case "time":eyebrow+="THREE MINUTES IN THE WOK";large="Mean time touching steel";side="Water lost     "+f(left!.obs["lostG"]!,2)+" g    /    "+v("lostG",2)+" g"
        default:break
        }
        line(212,342,322,342,honey,3)
        txt(eyebrow,cap,48,355,325,honey,4)
        txt(large,bb,96,207,166,ivory,-1)
        if !side.isEmpty {txt(side,ss,57,3622,180,pale,0,1)}
        if c.b>0 && (c.a==c.b || c.mix>0.45){legend(c.b)}
    }
}
