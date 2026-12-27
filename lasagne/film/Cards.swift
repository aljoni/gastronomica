    // This file completes the shared Title class at build time.
    static let creditLines:[String]={
        guard let path=ProcessInfo.processInfo.environment["MUSIC_CREDITS"], !path.isEmpty else{return []}
        let lines=try! String(contentsOfFile:path,encoding:.utf8).split(whereSeparator:{$0.isNewline}).map(String.init)
        precondition(lines.count==4)
        return lines
    }()
    func fitted(_ s:String,_ font:String,_ pt:CGFloat,_ x:CGFloat,_ y:CGFloat,_ width:CGFloat,_ color:CGColor,_ align:CGFloat=0) {
        guard !s.isEmpty else{return}
        let face=CTFontCreateWithName(font as CFString,pt,nil)
        let obj=NSAttributedString(string:s,attributes:[.font:face])
        let measured=CGFloat(CTLineGetTypographicBounds(CTLineCreateWithAttributedString(obj),nil,nil,nil))
        let size=min(pt,pt*width/max(1,measured))
        precondition(size>=41,"Caption too long: "+s)
        txt(s,font,size,x,y,color,0,align)
    }
    func legend(_ mode:Int) {
        let units:[String]
        switch mode {
        case 1:units=["0","90","180 °C"]
        case 2:units=["0","60","120 °C"]
        case 5:units=["≤60","85","≥110 °C"]
        default:units=["0","50","100 %"]
        }
        g.saveGState();defer{g.restoreGState()}
        g.setShadow(offset:.zero,blur:0,color:nil)
        for i in 0..<400{
            let a=CGFloat(i)/200,t=a>1 ? a-1:a
            let x:[CGFloat]=a>1 ? [0.18,0.78,0.68]:[0.18,0.10,0.43]
            let y:[CGFloat]=a>1 ? [0.996,0.72,0.24]:[0.18,0.78,0.68]
            func mix(_ j:Int)->CGFloat{x[j]+t*(y[j]-x[j])}
            g.setFillColor(CGColor(srgbRed:mix(0),green:mix(1),blue:mix(2),alpha:1))
            g.fill(CGRect(x:2640+CGFloat(i)*2.2,y:158,width:3,height:26))
        }
        for i in 0..<3 {txt(units[i],Self.sans,51,2640+CGFloat(i*440),222,ivory,0,0.5)}
    }
    func plot(_ chart:Graph, _ c:Cue){
        let tags=c.tags
        centered(tags[0],Self.caps,50,1905,honey,6)
        fitted(tags[1],Self.book,131,1920,1711,3400,ivory,0.5)
        centered(tags[2],Self.sans,61,1578,pale)
        let rows=chart.coord
        let x0=rows.first![0],x1=rows.last![0]
        let y0=Double(chart.names[3])!,y1=Double(chart.names[4])!
        func x(_ t:Double)->CGFloat{532+CGFloat((t-x0)/(x1-x0))*2776}
        func y(_ val:Double)->CGFloat{613+CGFloat((val-y0)/(y1-y0))*775}
        for i in 0...4{
            let val=y0+Double(i)*0.25*(y1-y0)
            line(x(x0),y(val),x(x1),y(val),ivory.copy(alpha:0.23)!,2.4)
            txt(f(val,Int(chart.names[5])!),Self.sans,49,x(x0)-38,y(val)-18,pale,0,1)
            let tt=x0+Double(i)*0.25*(x1-x0)
            line(x(tt),y(y0),x(tt),y(y1),ivory.copy(alpha:0.16)!,2)
            txt(f(tt,Int(chart.names[6])!),Self.sans,50,x(tt),y(y0)-77,pale,0,0.5)
        }
        centered(chart.names[0],Self.sans,46,431,pale,1)
        let until=x0+Double(smooth(0.03,0.78,c.drift))*(x1-x0)
        for j in 1...2 {
            let col=j==1 ? honey:cold
            g.beginPath()
            g.move(to:CGPoint(x:x(x0),y:y(rows[0][j])))
            var end=rows[0]
            for row in rows.dropFirst() {
                if row[0]>until {break}
                g.addLine(to:CGPoint(x:x(row[0]),y:y(row[j])))
                end=row
            }
            g.setStrokeColor(col);g.setLineWidth(8);g.setLineJoin(.round);g.strokePath()
            g.setFillColor(col);g.fillEllipse(in:CGRect(x:x(end[0])-13,y:y(end[j])-13,width:26,height:26))
            fitted(chart.names[j],Self.caps,63,j==1 ? 1180:2660,303,1330,col,0.5)
        }
        fitted(tags[3],Self.italic,61,1920,148,3490,pale,0.5)
    }
    func draw(_ c:Cue,_ graph:Graph?){
        g.clear(CGRect(x:0,y:0,width:3840,height:2160))
        g.saveGState();defer{g.restoreGState()}
        g.setShadow(offset:CGSize(width:0,height:-3),blur:10,color:CGColor(gray:0,alpha:0.77))
        let phase=CGFloat(c.drift),ii=Self.italic,ss=Self.sans,bb=Self.book,cap=Self.caps
        let tags=c.tags
        switch c.card {
        case "thumb","open":
            let thumb=c.card=="thumb"
            g.translateBy(x:0,y:thumb ? 0:42*(phase-0.5))
            centered("G A S T R O N O M I C A",cap,thumb ? 82:68,thumb ? 1822:1428,ivory,12)
            mark(thumb ? 1670:1276,1+phase*0.21)
            centered("The Art of Lasagne",ii,thumb ? 384:341,thumb ? 465:851,ivory,-5)
            centered("A VIRTUAL EXPERIMENT",cap,58,thumb ? 217:629,honey,11)
        case "chapter":
            centered(tags[0],cap,61,1380,honey,9)
            mark(1226,1+phase*0.22)
            fitted(tags[1],ii,236,1920,910,3380,ivory,0.5)
            fitted(tags[2],ss,66,1920,710,3320,pale,0.5)
        case "thought":
            centered(tags[0],cap,53,1580,honey,8)
            fitted(tags[1],ii,174,1920,1298,3390,ivory,0.5)
            mark(1129,1+phase*0.20)
            fitted(tags[2],ss,76,1920,920,3340,ivory,0.5)
            fitted(tags[3],ss,74,1920,760,3340,pale,0.5)
            fitted(tags[4],ii,95,1920,507,3320,honey,0.5)
        case "graph":plot(graph!,c)
        case "credits":
            centered("Gastronomica",bb,176,1824,ivory,-3)
            centered("The Art of Lasagne",ii,105,1670,honey)
            mark(1559,1+phase*0.21)
            centered("Conceived and directed by Alex Nicholson",ss,68,1398,ivory)
            centered("Developed with substantial AI assistance from OpenAI Codex and ChatGPT",ss,57,1281,pale)
            if Self.creditLines.isEmpty {
                centered("Computed in Gastronomica Core",bb,94,1035,ivory)
                centered("Illustrative material detail, stirring, vapour and sound",ss,59,905,honey)
                centered("The section shows the recorded cells of a one-dimensional model.",ss,56,793,pale)
            }else{
                for i in 0..<4{
                    fitted(Self.creditLines[i],ss,55,1920,1105-CGFloat(i)*118,3380,i%2==0 ? ivory:honey,0.5)
                }
            }
            centered("Experimental models    ·    No physical validation of the finished dish",ss,53,505,pale)
            centered("Do not use these results to assess food safety or suitability for consumption.",ss,54,393,ivory)
            centered("github.com/aljoni/gastronomica",cap,58,193,honey)
        case "clean":break
        default:
            line(212,344,316,344,honey,3)
            txt(tags[0],cap,48,354,326,honey,4)
            let side = !tags[2].isEmpty && c.amount<0.001
            fitted(tags[1],bb,100,208,163,side ? 2100:3355,ivory)
            if side {fitted(tags[2],ss,62,3622,175,1220,pale,1)}
            if !tags[3].isEmpty {
                fitted(tags[3],cap,52,213,1944,1680,ivory)
                fitted(tags[4],ss,52,3620,1944,1610,pale,1)
            }
            if c.mode>0 && c.amount>0.001 {
                g.setAlpha(CGFloat(c.amount));legend(c.mode)
            }
        }
    }
}
