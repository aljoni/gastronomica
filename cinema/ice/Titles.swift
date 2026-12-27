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
    func graph(_ c:Cue,_ a:Series,_ b:Series) {
        let x:CGFloat=486,y:CGFloat=525,w:CGFloat=2900,h:CGFloat=925
        let end=b.stats.count-1
        func X(_ i:Int)->CGFloat{x+w*CGFloat(i)/CGFloat(end)}
        func Y(_ v:Double)->CGFloat{y+h*CGFloat((v+20)/70)}
        centered("AFTER FIVE MINUTES OFF HEAT",Self.caps,48,1876,honey,9)
        centered("Three paths through the centre",Self.book,120,1707,ivory,-1)
        centered("Mean temperature at mid-depth    /    °C",Self.sans,57,1595,pale)
        for temp in [-20,0,20,40] {
            let row=Y(Double(temp))
            line(x,row,x+w,row,ivory.copy(alpha:temp==0 ? 0.65:0.22)!,temp==0 ? 4:2)
            txt(f(Double(temp),0),Self.sans,51,x-52,row-14,pale,0,1)
        }
        for (i,n) in [(0,"Pan"),(240,"Turn"),(480,"Rest"),(end,"End")]{
            let t=X(i)
            line(t,y,t,y+h,ivory.copy(alpha:0.42)!,2)
            txt(n+"   "+clock(i),Self.caps,50,t,y-83,ivory,1,0.5)
        }
        let series=[(a,"L_midC","Control",ivory),(b,"L_midC","Chilled half",honey),(b,"R_midC","Frozen start",cold)]
        for (j,s) in series.enumerated(){
            let (v,k,title,color)=s
            g.setLineWidth(8);g.setStrokeColor(color);g.setLineJoin(.round)
            let last=min(end,Int(Double(end)*Double(c.drift)*1.65))
            for i in 0...last{
                let p=CGPoint(x:X(i),y:Y(v.stats[i][k]!))
                if i==0{g.move(to:p)}else{g.addLine(to:p)}
            }
            g.strokePath()
            let vx=445+CGFloat(j)*1079
            g.setFillColor(color)
            g.fillEllipse(in:CGRect(x:X(last)-14,y:Y(v.stats[last][k]!)-14,width:28,height:28))
            line(vx,280,vx+85,280,color,9)
            txt(title+"   "+f(v.stats[end][k]!)+" °C",Self.caps,62,vx+128,258,color)
        }
    }
    func scale(_ ice:Bool) {
        let x:CGFloat=2390,y:CGFloat=185,w:CGFloat=1165
        let colors:[V3]=[V3(0.18,0.10,0.43),V3(0.09,0.50,0.81),V3(0.18,0.78,0.68),V3(0.996,0.85,0.42),V3(1,0.42,0.14),V3(0.70,0.084,0.104)]
        let ticks:[Float]=ice ? [0,25,50,75,100]:[-20,0,20,60,100,180]
        func loc(_ p:Float)->Float{(p-ticks.first!)/(ticks.last!-ticks.first!)}
        func mix(_ a:V3,_ b:V3,_ t:Float)->V3{a+(b-a)*t}
        g.saveGState()
        g.setShadow(offset:.zero,blur:0,color:nil)
        for i in 0..<400 {
            let u=Float(i)/399
            let a:V3
            if ice {
                a=mix(mix(V3(0.055,0.088,0.158),V3(0.04,0.67,0.846),sqrt(u)),V3(0.91,0.99,1),smooth(0.3,0.96,u))
            } else {
                var j=0
                while j<4 && u>loc(ticks[j+1]){j+=1}
                a=mix(colors[j],colors[j+1],(u-loc(ticks[j]))/(loc(ticks[j+1])-loc(ticks[j])))
            }
            g.setFillColor(CGColor(srgbRed:CGFloat(a.x),green:CGFloat(a.y),blue:CGFloat(a.z),alpha:1))
            g.fill(CGRect(x:x+CGFloat(i)*w/400,y:y,width:w/400+1,height:31))
        }
        g.restoreGState()
        for v in ticks {
            let label=f(Double(v),0)+(v==ticks.last! ? (ice ? "%" : " °C"):"")
            txt(label,Self.sans,49,x+w*CGFloat(loc(v)),y+64,ivory,0,0.5)
        }
    }
    func draw(_ c:Cue, _ ref:Series,_ trial:Series){
        g.clear(CGRect(x:0,y:0,width:3840,height:2160))
        g.saveGState();defer{g.restoreGState()}
        g.setShadow(offset:CGSize(width:0,height:-3),blur:10,color:CGColor(gray:0,alpha:0.68))
        let t=CGFloat(c.drift),i=c.index, a=ref.stats[i],b=trial.stats[i]
        func s(_ key:String,_ n:Int=1)->String{f(b[key]!,n)}
        func heat(_ key:String)->String{s(key)+" °C"}
        let ice=s("R_iceG")+" g of ice"
        if c.card=="open" || c.card=="poster" {
            g.translateBy(x:0,y:34*(t-0.5))
            centered("G A S T R O N O M I C A",Self.caps,68,1370,ivory,10)
            mark(1238,1.12+t*0.38)
            let big:CGFloat = c.card=="poster" ? 483:368
            txt("Fire",Self.book,big,1674,814,ivory,-6,1)
            txt("and",Self.italic,big*0.54,1920,831,honey,-1,0.5)
            txt("Ice",Self.book,big,2170,814,cold,-6)
            centered("A VIRTUAL EXPERIMENT",Self.caps,52,604,ivory,12)
            return
        }
        if c.card=="credits" {
            g.translateBy(x:0,y:t*26-13)
            centered("Gastronomica",Self.book,236,1772,ivory,-3)
            centered("Fire and Ice",Self.italic,103,1614,cold)
            mark(1492,1+t*0.2)
            centered("Conceived and directed by Alex Nicholson",Self.sans,64,1356,ivory,1)
            centered("Developed and produced with AI assistance    ·    ChatGPT and Codex",Self.sans,54,1253,pale)
            centered("Frédéric Chopin    ·    Prelude in E minor, Op. 28, No. 4",Self.book,84,1058,ivory)
            centered("Piano    Jeannette Fang     ·     Musopen    /    CC0 1.0 Universal",Self.sans,56,950,pale)
            centered("github.com/aljoni/gastronomica",Self.caps,70,751,honey)
            centered("Experimental model    /    Procedural ice, steam and sound",Self.sans,53,540,ivory)
            centered("The frozen half is an initial condition. No nitrogen exposure was simulated.",Self.sans,52,440,pale)
            centered("Predictions are unvalidated. Do not use to assess food safety.",Self.sans,52,340,pale)
            return
        }
        if c.card=="trace"{graph(c,ref,trial);return}
        let mono=Self.caps
        if c.source=="pair" {
            for (x,l,col) in [(CGFloat(950),"CONTROL",ivory),(CGFloat(2890),"SPLIT START",cold)]{
                txt(l,mono,51,x,1924,col,9,0.5)
            }
            var left="",right="",footer=""
            switch c.card{
            case "twins":
                left="Both halves   "+f(a["L_midC"]!,0)+" °C";right=s("L_midC",0)+" °C    /    "+s("R_midC",0)+" °C"
                footer=f(b["L_massG"]!+b["R_massG"]!)+" g each     ·     "+s("R_depthMm",0)+" mm thick     ·     Identical composition"
            case "pan":
                left="Same pan temperature";right=s("panC",0)+" °C  ·  prescribed"
                footer="CONTACT HEATING      /      "+clock(i)+"   SIMULATED"
            case "matched":
                left=f(a["L_midC"]!)+" °C";right=heat("L_midC")+"     /     "+heat("R_midC")
                footer="TEMPERATURE    /    HALF-DEPTH MEANS       ·       "+clock(i)
            case "board":
                left=f(a["L_massG"]!+a["R_massG"]!)+" g";right=f(b["L_massG"]!+b["R_massG"]!)+" g"
                footer="OFF THE PAN      /      MASS REMAINING      ·      "+clock(i)
            default:
                left=f(a["L_denatured"]!*100,0)+"%";right=f(b["L_denatured"]!*100,0)+"%     /     "+f(b["R_denatured"]!*100,0)+"%"
                footer="PROTEIN DENATURATION    /    MODEL ESTIMATE      ·      "+clock(i)
            }
            txt(left,Self.book,99,960,294,ivory,-1,0.5)
            txt(right,Self.book,99,2880,294,iceColor(c.card),-1,0.5)
            let box=CGRect(x:720,y:100,width:2400,height:116)
            g.setFillColor(CGColor(gray:0.034,alpha:0.92))
            g.fill(box)
            centered(footer,mono,48,143,pale,3)
            return
        }
        var small="",large="",detail=""
        var legend:Int=0
        switch c.card {
        case "line":
            small="THE INITIAL CONDITION"; large="One cut. Two temperatures."
            detail="Idealised start    ·    No nitrogen exposure"
        case "initial":
            small="RIGHT HALF    /    ICE AS A SHARE OF WATER";large=f(b["R_iceShare"]!*100,0)+"% frozen"
            if c.mix>0.6 || c.a==13 {legend=3}
        case "seam":
            small="TEMPERATURE    /    "+clock(i);large=heat("L_midC")+"     /     "+heat("R_midC")+"   at mid-depth";legend=1
        case "front":
            small="ICE FRACTION    /    "+clock(i);large=ice+" remain on the right";legend=3
        case "before":
            small="FIRST FACE DOWN    /    "+clock(i);large="Before the turn";detail="Right half    "+ice
        case "after":
            small="FIRST FACE UP    /    "+clock(i);large="Both halves have browned";detail="Right half    "+ice
        case "colour":
            small="FIRST FACE    /    AT THE TURN    ·    GRID SENSITIVE";large="A small lead on the left"
            detail="Browning index      "+f(trial.stats[240]["L_brownA"]!,3)+"   /   "+f(trial.stats[240]["R_brownA"]!,3)
        case "heat":
            small="RIGHT HALF    /    "+clock(i);large=f(b["R_latentJ"]!/1000)+" kJ absorbed in thawing"
            if c.a==11 || c.mix>0.6{legend=1}else{detail=ice}
        case "last":
            small="SECOND FACE DOWN    /    "+clock(i);large="Heat crosses the divide"
            detail=f(b["R_linkJ"]!/1000,2)+" kJ   net to the right"
        case "rest":
            small="TEMPERATURE    /    "+clock(i)+"    /    RESTING";large="Right half    "+heat("R_midC")+" at mid-depth";legend=1
        case "pocket":
            small="RIGHT HALF    /    "+clock(i)+"    /    ICE FRACTION";large=ice+" remain";legend=3
            centered("A mean above zero can hide pockets of ice.",Self.italic,81,1869,ivory)
        default:break
        }
        line(215,333,327,333,honey,3)
        txt(small,mono,47,361,318,honey,5)
        txt(large,Self.book,106,210,157,ivory,-1)
        if legend>0{scale(legend==3)}
        if !detail.isEmpty{txt(detail,Self.sans,68,3620,175,pale,0,1)}
    }
    private func iceColor(_ s:String)->CGColor {s=="pan" ? honey:cold}
}
