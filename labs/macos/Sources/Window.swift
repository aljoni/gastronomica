import SwiftUI

extension Color {
    init(_ hex:Int) {
        self.init(red:Double(hex>>16)/255, green:Double(hex>>8&255)/255,blue:Double(hex&255)/255)
    }
}
let ink=Color(0x17181a),chrome=Color(0x202124),ash=Color(0xadb0b5),paper=Color(0xf5f2ed)
let line=Color.white.opacity(0.10),ember=Color(0xff994d),mint=Color(0x71d6c2),sky=Color(0x86bafb)
let accent=[ember,mint,sky]
func fmt(_ x:Double,_ dp:Int=1)->String {String(format:"%.*f",dp,x)}
func elapsed(_ x:Double)->String {
    let n=Int(x)
    return n<3600 ? String(format:"%02d:%02d",n/60,n%60):String(format:"%d:%02d:%02d",n/3600,n/60%60,n%60)
}
func small(_ s:String)->Text {Text(s.uppercased()).font(.system(size:10.5,weight:.semibold)).tracking(1.35).foregroundColor(ash)}
func glyph(_ icon:String,_ size:CGFloat=14)->some View {Image(systemName:icon).font(.system(size:size,weight:.medium))}
func separator()->some View {Rectangle().fill(line).frame(height:1)}
func bar()->some View {Rectangle().fill(line).frame(width:1,height:20)}

struct Press:ButtonStyle {
    var selected=false, strong=false
    func makeBody(configuration:Configuration)->some View {
        configuration.label.font(.system(size:13,weight:.medium))
            .foregroundStyle(strong ? ink:(selected ? .white:Color(0xd7d7da)))
            .background(strong ? ember:(selected ? Color.white.opacity(0.14):.clear),in:RoundedRectangle(cornerRadius:8))
            .overlay(RoundedRectangle(cornerRadius:8).fill(Color.white.opacity(configuration.isPressed ? 0.19:0)))
            .contentShape(Rectangle())
    }
}
extension View {
    func island(_ gap:CGFloat=4)->some View {
        padding(gap).background(Color(0x161719).opacity(0.94),in:RoundedRectangle(cornerRadius:12))
            .overlay(RoundedRectangle(cornerRadius:12).strokeBorder(line))
    }
}
struct Workbench:View {
    @ObservedObject var m:Studio
    @State private var sound=false
    @State private var info=false
    var body:some View {
        VStack(spacing:0) {
            header
            separator()
            HStack(spacing:0) {
                VStack(spacing:0) {
                    ZStack {
                        MetalStation(m:m)
                        if let frame=m.capture {Image(decorative:frame,scale:1).resizable().allowsHitTesting(false)}
                        overlay
                    }
                    .clipped()
                    separator()
                    playback
                }
                Rectangle().frame(width:1).foregroundStyle(line)
                Panel(m:m).frame(width:344)
            }
        }
        .background(ink).foregroundStyle(paper).tint(ember).font(.system(size:13))
        .preferredColorScheme(.dark)
        .disabled(m.busy)
        .alert("Gastronomica Lab",isPresented:Binding(get:{m.error != nil},set:{if !$0 {m.error=nil}})) {
            Button("OK"){m.error=nil}
        } message:{Text(m.error ?? "")}
    }
    var header:some View {
        ZStack {
            HStack(spacing:9) {
                glyph("flame.fill",21).foregroundStyle(ember)
                Text("Gastronomica").font(.system(size:19,weight:.semibold,design:.rounded))
                Text(m.researchTools.isEmpty ? "LAB":"LAB · RESEARCH").font(.system(size:10,weight:.bold)).tracking(1).foregroundStyle(ember)
                    .padding(.horizontal,6).padding(.vertical,3).background(ember.opacity(0.12),in:RoundedRectangle(cornerRadius:4))
                Spacer()
                Button {sound.toggle()} label:{glyph(m.volume==0 ? "speaker.slash":"speaker.wave.2").frame(width:30,height:31)}
                    .buttonStyle(Press()).help("Sound level").popover(isPresented:$sound) {
                        HStack {glyph("speaker"); Slider(value:$m.volume,in:0...1); glyph("speaker.wave.3")}.padding().frame(width:220)
                    }
                Menu {
                    Button("Save experiment…"){m.document(.save)}
                    Button("Open checkpoint…"){m.document(.resume)}
                    Button("Replay and verify…"){m.document(.verify)}
                    ForEach(m.researchTools,id:\.self) { tool in
                        Button(tool.title){m.openResearch(tool)}
                    }
                    Menu("Film studies (offline)") {
                        ForEach(FilmStudy.allCases,id:\.self) { study in
                            Button(study.title) {m.openStudy(study)}
                        }
                    }
                    Divider()
                    Button("Export snapshot JSON…"){m.document(.json)}
                    Button("Export cell profiles CSV…"){m.document(.profile)}
                    Button("Export history CSV…"){m.document(.trace)}
                    Divider()
                    Picker("Rendering quality",selection:$m.view.quality) {
                        Text("Eco · 1×").tag(0);Text("Balanced · 2× MSAA").tag(1);Text("Fine · 4× MSAA").tag(2)
                    }
                    Button("About this experiment"){info=true}
                } label:{glyph("ellipsis.circle",17).frame(width:28,height:31)}
                .menuStyle(.borderlessButton).menuIndicator(.hidden).fixedSize().help("Experiments, exports and quality")
                .popover(isPresented:$info) { guide }
                bar().padding(.horizontal,4)
                Button {m.inspect.toggle()} label:{
                    HStack {glyph("waveform.path.ecg");Text(m.inspect ? "Controls":"Inspect")}
                        .frame(width:103,height:34)
                }.buttonStyle(Press(selected:true,strong:m.inspect)).disabled(m.s.empty && m.s.medium==nil)
            }.padding(.leading,86).padding(.trailing,20)
            HStack(spacing:3) {
                ForEach(["empty","oven"],id:\.self) { k in
                    let hot=k=="oven" ? m.s.oven != nil:m.s.vessel != nil
                    Button {m.select(k)} label:{
                        HStack(spacing:6) {
                            glyph(k=="oven" ? "oven":"frying.pan")
                            Text(k=="oven" ? "Oven":"Pan")
                        }.frame(width:78,height:32)
                    }.buttonStyle(Press(selected:hot)).help("Start a new empty environment")
                }
                Divider().frame(height:19)
                ForEach(["egg","bacon","steak"],id:\.self) { k in
                    Button { if m.s.sample != k || m.s.vessel != nil {m.select(k)} } label:{
                        HStack(spacing:7) {
                            SampleMark(type:k).stroke(m.s.sample==k && m.s.vessel == nil ? ember:ash,style:StrokeStyle(lineWidth:1.45,lineCap:.round,lineJoin:.round)).frame(width:21,height:18)
                            Text(k.capitalized)
                        }.frame(width:76,height:32)
                    }.buttonStyle(Press(selected:m.s.sample==k && m.s.vessel == nil)).help("Start a fresh \(k) experiment")
                }
            }.padding(3).background(Color.black.opacity(0.29),in:RoundedRectangle(cornerRadius:10))
        }.frame(height:62).background(chrome)
    }
    var guide:some View {
        VStack(alignment:.leading,spacing:12) {
            Text("Gastronomica Lab   0.8.0").font(.headline)
            Text("Drag to orbit, scroll or pinch to zoom, double-click to reset. Pan and Oven start empty. Insert food from the right panel to keep the current environment. Header buttons start fresh experiments. Save first to keep the current run.")
            Text("Space   Play or pause\n.           Advance one second\nT          Turn bacon or steak\nR          Move to board or return\nI           Inspect\nC          Cross-section")
            Text("The Experiment menu opens separate research windows for live wok sessions and recorded lasagne studies. These keep their own clocks.")
            Text("Core 0.10.0 solves through-depth columns. Strip modes couple them through bending and support contact. Strain, drainage and contact laws are provisional. Colour, steam and sound are qualitative. Temperatures and transport are experimental. Never use this model to determine food safety.").foregroundStyle(ash)
        }.lineSpacing(3).padding(20).frame(width:343)
    }
    var playback:some View {
        HStack(spacing:13) {
            Button {m.toggle()} label:{
                glyph(m.playing ? "pause.fill":"play.fill",16).foregroundStyle(ink).frame(width:43,height:43).background(ember,in:Circle())
            }.buttonStyle(.plain).help("Play or pause   Space")
            Button {m.step()} label:{glyph("forward.end.fill").frame(width:27,height:35)}
                .buttonStyle(Press()).help("Step one simulated second").accessibilityLabel("Step one second").disabled(m.playing).opacity(m.playing ? 0.4:1)
            Text(elapsed(m.s.seconds)).monospacedDigit().font(.system(size:22,weight:.medium,design:.rounded))
            Spacer()
            HStack(spacing:2) {
                ForEach([1,4,12,32],id:\.self){ n in
                    Button {m.speed=Double(n)} label:{Text("\(n)×").frame(width:46,height:29)}.buttonStyle(Press(selected:m.speed==Double(n)))
                }
            }.padding(3).background(Color.black.opacity(0.25),in:RoundedRectangle(cornerRadius:10))
            Spacer()
            Button {m.reset()} label:{Label("Reset",systemImage:"arrow.counterclockwise").padding(6)}
                .buttonStyle(Press()).help("Fresh sample with current settings")
        }.padding(.horizontal,23).frame(height:76).background(chrome)
    }
    var overlay:some View {
        ZStack {
            VStack {
                LinearGradient(colors:[.black.opacity(0.65),.clear],startPoint:.top,endPoint:.bottom).frame(height:141)
                Spacer()
                LinearGradient(colors:[.clear,.black.opacity(0.49)],startPoint:.top,endPoint:.bottom).frame(height:115)
            }.allowsHitTesting(false)
            VStack(spacing:10) {
                HStack(alignment:.top) {
                    VStack(alignment:.leading,spacing:6) {
                        HStack(spacing:7){
                            Circle().fill(m.playing ? mint:ember).frame(width:7,height:7)
                            Text((m.playing ? "RUNNING":"PAUSED")+(m.s.empty ? (m.s.medium != nil ? "   /   BUTTER":"   /   EMPTY") : m.s.oven != nil ? (m.s.onPan ? "   /   BAKING":"   /   COOLING") : m.s.onPan ? "   /   ON PAN":"   /   RESTING"))
                                .font(.system(size:10.5,weight:.semibold)).tracking(1.4)
                        }
                        Text(["egg":"Fried egg","bacon":"Streaky bacon","steak":"Beef steak","empty":"Pan","oven":"Oven","dough":"Wheat dough"][m.s.sample] ?? "")
                            .font(.system(size:32,weight:.medium,design:.serif))
                        if m.s.oven != nil {
                            Text(m.s.empty ? "Prescribed air, walls and tray  ·  \(fmt(m.s.panC,0)) °C" : "\(fmt(m.s.massG)) g   ·   \(fmt(m.s.currentDepthMm)) mm   ·   Specimen \(elapsed(m.s.foodSeconds ?? 0))")
                                .monospacedDigit().foregroundStyle(Color(0xe1e1e1))
                        } else if m.s.empty {
                            Text("Finite plate   ·   \(fmt(m.s.vessel?.panC ?? 0)) °C")
                        } else {
                        Text("\(fmt(m.s.massG)) g   ·   \(fmt(m.s.currentDepthMm)) mm   ·   Face \(m.s.turned ? "B":"A") down   ·   \(m.s.strip?.title ?? (m.s.moving ? (m.s.rim ? "Rim trial":"Moving"):"Fixed"))")
                            .monospacedDigit().font(.system(size:12.5)).foregroundStyle(Color(0xe1e1e1))
                        }
                    }.shadow(radius:4).allowsHitTesting(false)
                    Spacer()
                    HStack(spacing:2) {
                        camera("arrow.up.left.and.arrow.down.right","Station",m.s.oven != nil && m.s.onPan ? .oven:.wide)
                        camera("square.dashed.inset.filled","Overhead",.overhead)
                        camera("viewfinder","Reset camera",m.homeView)
                    }.island()
                }
                Spacer()
                if let message=m.status {Text(message).padding(7).island()}
                if m.view.contactMap && m.s.strip != nil {
                    Text("Support  ·  Teal 0%    Orange 100%").font(.caption).padding(8).island()
                } else if m.view.field != .appearance { legend }
                if !m.s.empty {
                HStack {
                    HStack(spacing:1) {
                        ForEach(DisplayField.allCases,id:\.self){ f in
                            Button {m.view.contactMap=false;m.view.field=f} label:{
                                HStack(spacing:6){glyph(f.symbol,13);Text(f.title)}.padding(.horizontal,10).frame(height:33)
                            }.buttonStyle(Press(selected:f==m.view.field))
                        }
                    }.island()
                    Spacer()
                    if m.s.sample=="egg" {
                        Button {m.contactView()} label:{
                            HStack{glyph("square.stack.3d.down.forward");Text("Underside")}.padding(.horizontal,10).frame(height:33)
                        }.buttonStyle(Press(selected:m.view.contact,strong:m.view.contact)).island()
                    }
                    Button {m.section()} label:{
                        HStack{glyph("square.split.2x1");Text("Section")}.padding(.horizontal,12).frame(height:33)
                    }.buttonStyle(Press(selected:m.view.cut,strong:m.view.cut)).island()
                }
                }
            }.padding(23)
        }
    }
    func camera(_ icon:String,_ title:String,_ camera:Orbit)->some View {
        Button { var v=camera; if !m.s.onPan && v.station {v.offset.x -= 351};m.view.orbit=v } label:{
            glyph(icon,15).frame(width:33,height:32)
        }.buttonStyle(Press()).help(title).accessibilityLabel(title)
    }
    var legend:some View {
        let heat=m.view.field == .temperature
        let keys=heat ? [0x192b73,0x08bfbd,0xfcca33,0xc91714]:[0x30150c,0xf2c275,0x1cb3c9,0x05307d]
        return HStack {
            if m.view.field == .material && m.s.oven != nil {
                Text("Blue · unset     Cream · set     Amber · dry crust")
            } else if m.view.field == .material {
                ForEach(m.s.regions.indices,id:\.self){ i in
                    Circle().fill([Color(0x26bdb0),Color(0xfaa12e),Color(0xcf475c)][i]).frame(width:9,height:9)
                    Text(m.s.regions[i].name)
                }
            } else {
                Text("0")
                LinearGradient(colors:keys.map{Color($0)},startPoint:.leading,endPoint:.trailing).frame(width:173,height:7).clipShape(Capsule())
                Text(heat ? "220 °C":"100% water")
            }
        }.font(.system(size:12,weight:.medium)).padding(.horizontal,9).padding(.vertical,4).island()
    }
}

// A common 24 × 20 drawing grid for the three outline marks.
struct SampleMark:Shape {
    let type:String
    func path(in rect:CGRect)->Path {
        var p=Path()
        switch type {
        case "egg":
            p.move(to:CGPoint(x:12,y:2))
            p.addCurve(to:CGPoint(x:20,y:15),control1:CGPoint(x:19,y:3),control2:CGPoint(x:26,y:12))
            p.addCurve(to:CGPoint(x:3,y:8),control1:CGPoint(x:11,y:23),control2:CGPoint(x:-3,y:17))
            p.addQuadCurve(to:CGPoint(x:12,y:2),control:CGPoint(x:6,y:2))
            p.addEllipse(in:CGRect(x:8,y:6,width:7,height:7))
        case "bacon":
            for i in 0..<3 {
                let y=CGFloat(6+5*i)
                p.move(to:CGPoint(x:2,y:y))
                p.addCurve(to:CGPoint(x:22,y:y-3),control1:CGPoint(x:11,y:y-8),control2:CGPoint(x:14,y:y+3))
            }
        default:
            p.addRoundedRect(in:CGRect(x:1,y:3,width:22,height:14),cornerSize:CGSize(width:8,height:8))
            p.addEllipse(in:CGRect(x:5,y:7,width:6,height:6))
            p.move(to:CGPoint(x:13,y:14));p.addLine(to:CGPoint(x:18,y:8))
        }
        return p.applying(CGAffineTransform(scaleX:rect.width/24,y:rect.height/20))
    }
}
