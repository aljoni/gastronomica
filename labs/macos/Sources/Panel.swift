import SwiftUI

struct Plot:View {
    let values:[[Double]]
    let maxY:Double
    var times:[Double]?=nil
    var extent:Double?=nil
    var cursor:Int?=nil
    var unit="°C"
    var body:some View {
        HStack(spacing:8) {
            VStack(alignment:.trailing) {
                Text(fmt(maxY,0)+unit);Spacer();Text(fmt(maxY/2,maxY.truncatingRemainder(dividingBy:2)==0 ? 0:1));Spacer();Text("0")
            }.foregroundStyle(ash).font(.system(size:10).monospacedDigit()).frame(width:38,alignment:.trailing)
            Canvas { ctx,size in
                for i in 0...4 {
                    let y=CGFloat(i)*size.height*0.25
                    var p=Path();p.move(to:CGPoint(x:0,y:y));p.addLine(to:CGPoint(x:size.width,y:y))
                    ctx.stroke(p,with:.color(line),style:StrokeStyle(lineWidth:1,dash:[4,3]))
                }
                guard !values.isEmpty else {return}
                let n=values.count
                func x(_ i:Int)->Double {
                    if let t=times, let extent { return t[i]/extent*size.width }
                    if let t=times, let a=t.first, let b=t.last, b>a {
                        return (t[i]-a)/(b-a)*size.width
                    }
                    return Double(i)/Double(max(1,n-1))*size.width
                }
                func y(_ v:Double)->Double {(1-min(1,max(0,v/maxY)))*size.height}
                if let cursor {
                    ctx.fill(Path(CGRect(x:x(cursor)-3,y:0,width:6,height:size.height)),with:.color(.white.opacity(0.22)))
                }
                for (i,_) in values[0].enumerated() {
                    let color=unit=="%" ? sky:accent[i]
                    var path=Path()
                    for j in 0..<n {
                        let p=CGPoint(x:x(j),y:y(values[j][i]))
                        if j==0 {path.move(to:p)} else {path.addLine(to:p)}
                    }
                    ctx.stroke(path,with:.color(color),style:StrokeStyle(lineWidth:1.8,lineJoin:.round))
                    let k=cursor ?? (n-1)
                    ctx.fill(Path(ellipseIn:CGRect(x:x(k)-3,y:y(values[k][i])-3,width:6,height:6)),with:.color(color))
                }
            }.padding(.vertical,7).padding(.trailing,4)
        }.frame(height:90)
    }
}

struct Panel:View {
    @ObservedObject var m:Studio
    @State private var conditions=false
    @State private var water=false
    @State private var portion=15.0
    @State private var fridge=4.0
    @State private var options=false
    var r:LabRegion { m.active }
    var snap:LabSnapshot {m.s}
    var body:some View {
        VStack(spacing:0) {
            ScrollView {
                VStack(alignment:.leading,spacing:19) {
                    if m.inspect && !snap.empty { inspection } else if m.inspect, let b=snap.medium {bathReadings(b)} else { controls }
                }.padding(22)
            }.id(snap.sample + String(m.inspect))
            separator()
            HStack {
                glyph("flask",12)
                Text("Experimental model  ·  No food safety assessment").font(.system(size:11))
            }.foregroundStyle(ash).frame(height:37)
        }.background(ink)
    }

    @ViewBuilder var controls:some View {
        HStack(alignment:.firstTextBaseline) {
            small(snap.oven != nil ? "Oven temperature" : snap.vessel != nil || snap.strip?.mode=="finite" ? "Plate target":"Pan temperature")
            Spacer()
            Text(fmt(m.config.pan,0)+"°C").font(.system(size:27,weight:.medium,design:.rounded)).monospacedDigit().foregroundStyle(ember)
        }
        VStack(spacing:4) {
            Slider(value:$m.config.pan,in:5...260,step:1).onChange(of:m.config.pan){_,_ in m.requestHeat()}
            HStack(spacing:5) {
                ForEach([60,120,180,220,260],id:\.self) { n in
                    Button {m.config.pan=Double(n);m.adjust()} label:{
                        Text("\(n)°").frame(maxWidth:.infinity,minHeight:27)
                    }.buttonStyle(Press(selected:Double(n)==m.config.pan)).background(line.opacity(0.52),in:RoundedRectangle(cornerRadius:6))
                }
            }
        }.padding(.top,-11)
        if snap.oven != nil { bakingControls }
        else {
            if let p=snap.vessel {
                detail("Finite plate   "+fmt(p.panC)+" °C",fmt(p.powerW,0)+" W max")
            }
            if snap.empty {
                butterControls
                small("Introduce a specimen")
                HStack {
                    ForEach(["egg","bacon","steak"],id:\.self) { food in
                        Button {m.send(SampleSetup(food).insert)} label:{
                            Text(food.capitalized).frame(maxWidth:.infinity,minHeight:35)
                        }.buttonStyle(Press(selected:true))
                    }
                }
                Text("Insert with preset dimensions. The plate and any butter retain their current state.").font(.caption).foregroundStyle(ash)
            } else { panActions }
            panSettings
        }
    }
    @ViewBuilder var panActions:some View {
        HStack(spacing:8) {
            if snap.sample=="egg" {
                Button {m.view.orbit = .overhead} label:{
                    Label("Top view",systemImage:"viewfinder").frame(width:105,height:39)
                }.buttonStyle(Press(selected:true))
            } else {
                Button {m.send("turn")} label:{
                    Label("Turn",systemImage:"arrow.triangle.2.circlepath").frame(width:105,height:39)
                }.buttonStyle(Press(selected:true))
            }
            Button {m.relocate()} label:{
                Label(snap.onPan ? "Move to board":"Return to pan",systemImage:snap.onPan ? "arrow.up.right":"arrow.down.left")
                    .frame(maxWidth:.infinity,minHeight:39)
            }.buttonStyle(Press(selected:true))
        }
        if snap.vessel != nil || snap.sample=="steak" && (snap.strip==nil || snap.strip?.pool != nil) { butterControls }
        if let strip=snap.strip { stripStatus(strip) }
        temperatures
    }
    @ViewBuilder var temperatures:some View {
        separator()
        regionSelect
        if snap.strip != nil { detail("Middle station", "Physical depth probe") }
        let readings=m.trace.map{$0.face[m.view.region]}
        if let current=readings.last {
            HStack(spacing:0) {
                ForEach(0..<3,id:\.self){ i in
                    VStack(alignment:.leading,spacing:7) {
                        HStack(spacing:5) {
                            Circle().fill(accent[i]).frame(width:7,height:7)
                            Text(["Bottom","Centre","Top"][i]).font(.system(size:12)).foregroundStyle(ash)
                        }
                        Text(fmt(current[i])+"°").font(.system(size:20,weight:.medium,design:.rounded)).monospacedDigit()
                    }.frame(maxWidth:.infinity,alignment:.leading)
                }
            }
            VStack(spacing:4) {
                Plot(values:readings,maxY:ceiling(readings.flatMap{$0}.max() ?? 0),times:m.trace.map(\.time))
                HStack {
                    Text(elapsed(m.trace.first!.time))
                    Spacer()
                    Text("Simulated time")
                    Spacer()
                    Text(elapsed(m.trace.last!.time))
                }.font(.system(size:10.5).monospacedDigit()).foregroundStyle(ash).padding(.leading,44)
            }
        }
    }
    @ViewBuilder var panSettings:some View {
        separator()
        DisclosureGroup(isExpanded:$conditions) {
            VStack(spacing:13) {
                slider("Ambient",value:$m.config.air,range:5...50,unit:" °C",live:true)
                slider("Contact coefficient",value:$m.config.h,range:0...1200,unit:" W/m²K",by:10,live:true)
                Text("Heat transfer at the pan interface. On the board both faces exchange heat with air.").font(.caption).foregroundStyle(ash)
            }.padding(.top,11)
        } label:{Label("Environment",systemImage:"thermometer.medium").fontWeight(.medium)}
        if snap.vessel==nil { sampleOptions }
    }
    @ViewBuilder var sampleOptions:some View {
        separator()
        DisclosureGroup(isExpanded:$m.editing) {
            VStack(spacing:13) {
                Picker("Geometry",selection:$m.config.moving) {
                    Text("Fixed").tag(false);Text("Moving").tag(true)
                }.pickerStyle(.segmented)
                if m.config.food != "egg" && m.config.moving {
                    Picker("Contact",selection:$m.config.mechanics) {
                        Text("Shrinkage only").tag("none")
                        Text("Bend · no feedback").tag("oneway")
                        Text("Bend · dry gaps").tag("dry")
                        Text("Coupled · pool").tag("coupled")
                        Text("Coupled · finite pan").tag("finite")
                    }
                    if m.config.mechanics != "none" {
                        Text("11 stations · through-depth cells per lane. Dry modes export drip. Pool modes collect released liquids.").font(.caption).foregroundStyle(ash)
                    }
                }
                if m.config.food=="steak" && m.config.moving && m.config.mechanics=="none" {
                    Toggle("Two zones · edge heat trial",isOn:$m.config.rim)
                }
                if m.config.food=="egg" {
                    slider("Dome height",value:$m.config.depth,range:9...21,unit:" mm",by:0.5)
                } else {
                    slider("Thickness",value:$m.config.depth,range:m.config.food=="steak" ? 12...50:2...7,unit:" mm",by:0.5)
                }
                slider("Initial temperature",value:$m.config.initial,range:1...60,unit:" °C")
                slider("Cells per column",value:$m.config.cells,range:8...96,unit:"")
                HStack {
                    Text("Seed");Spacer()
                    TextField("0",value:$m.config.seed,format:.number.grouping(.never)).accessibilityLabel("Sample seed")
                        .monospacedDigit().frame(width:106).multilineTextAlignment(.trailing)
                    Button {m.config.seed=UInt32.random(in:0...UInt32.max)} label:{glyph("shuffle").padding(5)}.buttonStyle(Press(selected:true))
                }
                Button {m.fresh()} label:{
                    Text("Start fresh sample").frame(maxWidth:.infinity,minHeight:36)
                }.buttonStyle(Press(strong:true))
            }.padding(.top,10)
        } label:{Label("New sample",systemImage:"plus.circle").fontWeight(.medium)}
        Text("\(snap.regions[0].cells.count) cells / column    ·    Seed \(String(snap.seed))").foregroundStyle(ash).font(.system(size:11))
    }
    @ViewBuilder var bakingControls:some View {
        if snap.empty {
            Text("Prescribed air, walls and tray. Setpoints apply immediately. Play advances the empty oven clock.").font(.caption).foregroundStyle(ash)
            separator()
            small("Proofed wheat dough")
            slider("Batch",value:$m.config.grams,range:50...1500,unit:" g",by:10)
            slider("Water / flour",value:$m.config.hydration,range:45...95,unit:"%")
            slider("Proof",value:$m.config.proofMinutes,range:0...240,unit:" min",by:5)
            slider("Initial height",value:$m.config.depth,range:10...120,unit:" mm")
            Button {m.send(m.config.insert)} label:{
                Label("Insert dough",systemImage:"arrow.down.to.line").frame(maxWidth:.infinity,minHeight:38)
            }.buttonStyle(Press(strong:true))
            DisclosureGroup(isExpanded:$m.editing) {
                VStack(spacing:13) {
                    slider("Preparation",value:$m.config.initial,range:5...35,unit:" °C")
                    slider("Cells",value:$m.config.cells,range:8...96,unit:"")
                    TextField("Appearance seed",value:$m.config.seed,format:.number.grouping(.never))
                    Text("Salt 2% and dry yeast 1% of flour mass. Kneaded 8 minutes before proof.").font(.caption).foregroundStyle(ash)
                }.padding(.top,10)
            } label:{Label("Preparation",systemImage:"slider.horizontal.3")}
        } else {
            Button {m.relocate()} label:{
                Label(snap.onPan ? "Remove to cool":"Return to oven",systemImage:snap.onPan ? "arrow.up.right":"arrow.down.left")
                    .frame(maxWidth:.infinity,minHeight:38)
            }.buttonStyle(Press(selected:true))
            temperatures
            let middle=r.depthMm/2
            let core=r.cells.min {abs($0.centerMm-middle) < abs($1.centerMm-middle)}!
            let top=r.cells.last!
            VStack(spacing:7) {
                measure("Volume",fmt(snap.volumeMl,0)+" mL  ·  "+fmt(snap.volumeMl/snap.initialMl,2)+"×")
                measure("Core / top water",percent(core.moisture)+" / "+percent(top.moisture))
                measure("Set · core / top",percent(core.setFraction ?? 0)+" / "+percent(top.setFraction ?? 0))
                measure("Top crust index",fmt(top.crust,2))
            }
        }
        separator()
        DisclosureGroup(isExpanded:$conditions) {
            VStack(spacing:13) {
                slider("Room",value:$m.config.air,range:5...50,unit:" °C",live:true)
                slider("Air convection",value:$m.config.convection,range:0...60,unit:" W/m²K",live:true)
                slider("Tray contact",value:$m.config.h,range:0...500,unit:" W/m²K",by:5,live:true)
                slider("Water vapour",value:$m.config.vaporPa,range:0...20000,unit:" Pa",by:100,live:true)
                Text("Cooling exposes both faces to room air. The oven keeps running independently.").font(.caption).foregroundStyle(ash)
            }.padding(.top,11)
        } label:{Label("Oven and cooling",systemImage:"thermometer.medium")}
    }
    @ViewBuilder var butterControls:some View {
        if let b=snap.medium {
            VStack(spacing:7) {
                HStack {
                    Label("Butter in pan",systemImage:"drop.fill").foregroundStyle(ember)
                    Spacer()
                    Text(fmt(b.temperatureC)+" °C").monospacedDigit()
                }
                detail(fmt(b.massKg*1000,2)+" g in pan",fmt(b.filmVolumeM3*1e6,2)+" mL spread")
                detail("Solid fat  "+fmt(b.solidFatKg*1000,2)+" g","Vapour  "+fmt(b.vaporKgPerS*1000,3)+" g/s")
            }
        } else {
            HStack {
                Button {m.send("butter \(portion) \(fridge)")} label:{
                    Label("Add butter",systemImage:"plus").padding(.horizontal,12).frame(height:31)
                }.buttonStyle(Press(selected:true)).disabled(m.busy)
                Spacer()
                Button {options.toggle()} label:{
                    HStack(spacing:6) {
                        Text("\(fmt(portion,0)) g · \(fmt(fridge,0)) °C")
                        glyph("slider.horizontal.3",12)
                    }.padding(.horizontal,9).frame(height:31)
                }.buttonStyle(Press(selected:options)).help("Adjust butter portion")
            }
            if options {
                slider("Portion",value:$portion,range:2...40,unit:" g")
                slider("Butter temperature",value:$fridge,range:1...25,unit:" °C")
                Text("One portion per run. Only finite mode allows the plate temperature to respond.").font(.caption).foregroundStyle(ash)
            }
        }
    }
    func bathReadings(_ b:PanMedium)->some View {
        VStack(spacing:7) {
            small("Pan medium · separate balance")
            measure("Temperature",fmt(b.temperatureC)+" °C")
            measure("Initial portion",fmt(1000*b.initialKg)+" g · "+fmt(b.initialTemperatureC)+" °C")
            measure("Current mass",fmt(1000*b.massKg,3)+" g")
            measure("Block / pool",fmt(1e6*b.blockVolumeM3,2)+" / "+fmt(1e6*b.filmVolumeM3,2)+" mL")
            measure("Solid fat",fmt(1000*b.solidFatKg,3)+" g")
            measure("Molten fat",fmt(1000*b.liquidFatKg,3)+" g")
            measure("Molten film fat",fmt(1000*b.filmLiquidFatKg,3)+" g")
            measure("Nonfat milk solids",fmt(1000*b.solidsKg,3)+" g")
            measure("Protein / lactose",fmt(1000*b.proteinKg,4)+" / "+fmt(1000*b.lactoseKg,4)+" g")
            measure("Maillard equivalent",fmt(1e6*b.maillardKg,4)+" mg")
            measure("Water remaining",fmt(1000*b.waterKg,3)+" g")
            measure("Evaporated",fmt(1000*b.evaporatedKg,3)+" g")
            measure("Drip received",fmt(1000*b.dripKg,3)+" g")
            measure("Film area",fmt(1e4*b.filmAreaM2,2)+" cm²")
            measure("Nominal butter coverage",percent(b.coverage))
            measure("Boiling / flash",fmt(1000*b.boilingKgPerS,4)+" g/s")
            measure("Foam · proxy",percent(b.foam))
            measure("Browning / damage",fmt(b.browning,3)+" / "+fmt(b.degradation,3))
            measure("Pan / air heat",fmt(b.panJ,1)+" / "+fmt(b.airJ,1)+" J")
            measure("To specimen · signed",fmt(b.toFoodJ,2)+" J")
            measure("Water in / vapour out",fmt(b.dripJ,1)+" / "+fmt(b.vaporJ,1)+" J")
            measure("Stored enthalpy",fmt(b.enthalpyJ,1)+" J")
            measure("Energy residual",String(format:"%.2g J",b.residualJ))
            measure("Mass residual",String(format:"%.2g g",b.residualKg*1000))
        }
    }
    var regionSelect:some View {
        HStack {
            small(m.inspect ? "Probe region":"Temperature")
            Spacer()
            if snap.regions.count==1 {Text(r.name).foregroundStyle(ash)}
            else {
                Picker("",selection:$m.view.region) {
                    ForEach(snap.regions.indices,id:\.self) { i in Text(snap.regions[i].name).tag(i) }
                }.labelsHidden().fixedSize()
            }
        }
    }
    func ceiling(_ value:Double)->Double {max(50,25*ceil(value/25))}
    func slider(_ title:String,value:Binding<Double>,range:ClosedRange<Double>,unit:String,by:Double=1,live:Bool=false)->some View {
        VStack(spacing:4) {
            HStack {Text(title); Spacer();Text(fmt(value.wrappedValue,by<1 ? 1:0)+unit).monospacedDigit().foregroundStyle(ember)}
            Slider(value:value,in:range,step:by).onChange(of:value.wrappedValue){_,_ in if live {m.requestHeat()}}
        }
    }
    func measure(_ title:String,_ value:String)->some View {
        HStack(alignment:.firstTextBaseline) {
            Text(title).foregroundStyle(ash);Spacer();Text(value).monospacedDigit()
        }.font(.system(size:12.5))
    }
    func percent(_ value:Double)->String {fmt(value*100)+"%"}
    func detail(_ a:String,_ b:String)->some View {
        HStack{Text(a);Spacer();Text(b)}.font(.system(size:11)).foregroundStyle(ash)
    }
    @ViewBuilder var inspection:some View {
        let c=r.cells[m.view.cell], n=r.cells.count
        let dx=(c.volumeMm3 ?? 0)/(r.faceMm2 ?? 1), depth=c.centerMm
        if let strip=snap.strip { mechanicsReadings(strip);separator() }
        if let b=snap.medium { bathReadings(b);separator() }
        regionSelect
        VStack(spacing:8) {
            Picker("",selection:$water) {Text("Temperature").tag(false);Text("Moisture").tag(true)}.labelsHidden().pickerStyle(.segmented)
            Plot(values:r.cells.map{[water ? $0.moisture*100:$0.temperatureC]},
                 maxY:water ? 100:ceiling(r.cells.map(\.temperatureC).max()!),times:r.cells.map(\.centerMm),extent:r.depthMm,cursor:m.view.cell,unit:water ? "%":"°C")
            detail("A   ·   0 mm","B   ·   \(fmt(r.depthMm)) mm")
            Slider(value:Binding(get:{Double(m.view.cell)},set:{m.view.cell=Int($0.rounded())}),in:0...Double(n-1),step:1)
            detail("Cell \(m.view.cell+1) / \(n)","\(fmt(depth,2)) mm from A")
            Toggle("Highlight cell on field maps",isOn:$m.view.highlight).font(.caption).frame(maxWidth:.infinity,alignment:.leading)
        }
        VStack(spacing:8) {
            measure("Face A / B · film estimate",fmt(r.surfaceAC)+" / "+fmt(r.surfaceBC)+" °C")
            if let o=snap.oven,let g=c.gelatinised,let setting=c.setFraction,let gas=c.bubbleG {
                measure("Starch gelatinised",percent(g))
                measure("Local set fraction",percent(setting))
                measure("Cell bubble CO₂",fmt(gas*1000,3)+" mg")
                measure("CO₂ vented since loading",fmt(o.ventedG*1000,2)+" mg")
                measure("Initial batch / hydration",fmt(o.grams,0)+" g  ·  "+percent(o.hydration))
                measure("Prior proof",fmt(o.proofSeconds/60)+" min")
            }
            measure("Midplane",fmt(r.midC)+" °C")
            measure("Cell average",fmt(c.temperatureC)+" °C")
            measure("Peak",fmt(c.peakC)+" °C")
            measure("Water · wet basis",percent(c.moisture))
            measure("Matrix associated",fmt(c.associatedG,4)+" g")
            measure("Mobile liquid",fmt(c.mobileG,4)+" g")
            measure("Releasable subset",fmt(c.excessG,4)+" g")
            measure("Activity estimate",fmt(c.activity,4))
            measure("Vapour partial pressure",fmt(c.pressurePa/1000,2)+" kPa")
            measure("Vapour mass","Unavailable")
        }
        separator()
        small("Local transformations")
        VStack(spacing:8) {
            measure("Denatured protein",percent(c.denatured))
            measure("Coagulated protein",percent(c.coagulated))
            measure("Gel network · proxy",percent(c.gel))
            measure("Mobility · proxy",percent(c.mobility))
            measure("Stiffness · proxy",percent(c.stiffness))
            measure("Dry matrix · proxy",percent(c.crust))
            measure("Maillard / caramel",fmt(c.maillardG*1000,3)+" / "+fmt(c.caramelG*1000,3)+" mg")
            measure("Dry protein dose",r.completeDose ? String(format:"%.3g",c.decomposition):"Partial history")
            measure("Browning index",fmt(c.browning,4))
            measure("Degradation index",fmt(c.degradation,4))
            measure("Fat · solid estimate",fmt(c.fatG-c.liquidFatG,4)+" g")
            measure("Fat · total",fmt(c.fatG,4)+" g")
            measure("Fat · molten estimate",fmt(c.liquidFatG,4)+" g")
            measure("Lipid out · this cell","Unavailable")
        }
        separator()
        small("Structure & composition")
        VStack(spacing:8) {
            measure("Cell mass",fmt(c.massG,4)+" g")
            measure("Protein",fmt(c.proteinG,4)+" g")
            measure("Water",fmt(c.waterG,4)+" g")
            measure("Cell depth",fmt(dx,3)+" mm")
            measure("Density",fmt(c.densityKgM3,0)+" kg/m³")
            measure("Conductivity",fmt(c.conductivityWPerMK,3)+" W/mK")
            measure("Column · start → now",fmt(r.initialDepthMm,2)+" → "+fmt(r.depthMm,2)+" mm")
            measure("Column vapour out",fmt(r.localVaporGPS*1000,3)+" mg/s")
            measure("Column drip out",fmt(r.localDripGPS*1000,3)+" mg/s")
            if snap.rim { measure("Interzone heat",fmt(r.linkJ,2)+" J") }
            measure("Column area",r.faceMm2.map{fmt($0,0)+" mm²"} ?? "Unavailable")
            measure("Transport volume",c.volumeMm3.map{fmt($0)+" mm³"} ?? "Unavailable")
            measure("Bulk estimate",c.bulkVolumeMm3.map{fmt($0)+" mm³"} ?? "Unavailable")
            measure("Porosity estimate",percent(c.porosity))
            measure("Aeration estimate",c.aeration.map(percent) ?? "Unavailable")
        }
        separator()
        small("Whole sample")
        VStack(spacing:8) {
            measure("Volume · start → now",fmt(snap.initialMl,2)+" → "+fmt(snap.volumeMl,2)+" mL")
            if snap.rim { measure("Edge heat",fmt(snap.edgeJ,2)+" J") }
            measure("Initial mass",fmt(snap.initialG,2)+" g")
            measure("Current mass",fmt(snap.massG,2)+" g")
            measure("Evaporation",fmt(snap.evaporationGPS,4)+" g/s")
            measure("Evaporated",fmt(snap.evaporatedG,3)+" g")
            measure("Condensed",fmt(snap.condensedG,3)+" g")
            if let strip=snap.strip { measure("Lipid out",fmt(strip.lipidG,3)+" g"); measure("Lipid enthalpy out",fmt(strip.lipidJ,2)+" J") }
            measure("Water dripped",fmt(snap.dripG,3)+" g")
            measure("Boundary heat",fmt(snap.heatJ/1000,3)+" kJ")
            measure("Vapour enthalpy out",fmt(snap.vaporJ/1000,3)+" kJ")
            measure("Drip enthalpy out",fmt(snap.dripJ,2)+" J")
            measure("Stored sensible",fmt(snap.storedJ/1000,3)+" kJ")
            measure("Energy residual",String(format:"%.2g J",snap.residualJ))
            measure("Mass residual",String(format:"%.2g g",snap.residualG))
        }
        Text(snap.oven != nil ? "A is the tray side. B is the crown. Both cool in air after removal. The setting estimate limits gas and water driven depth changes. All fields come from one vertical column." : "A and B track material faces. Film temperatures are reconstructed. Moving geometry assumes partial collapse. Structure and dry protein exposure are dimensionless estimates, without measured moduli or char yield. Only the two-zone trial includes lateral heat.").font(.caption).foregroundStyle(ash)
    }
}

extension Panel {
    func stripStatus(_ s:StripView)->some View {
        VStack(spacing:8) {
            HStack {
                Label(s.title,systemImage:"waveform.path").foregroundStyle(ember)
                Spacer()
                if snap.sample=="bacon" {
                    Button {m.view.orbit = .stripTip} label:{Text("Tip").font(.caption).padding(6)}
                        .buttonStyle(Press(selected:true)).help("Inspect left tip")
                }
                Button {m.view.orbit=Orbit(yaw:-0.05,pitch:0.42,distance:239,offset:V2(0,4))} label:{
                    Text("Low angle").font(.caption).padding(6)
                }.buttonStyle(Press(selected:true))
            }
            detail("Lift  "+fmt(s.maxLiftMm,2)+" mm","Support  "+percent(s.contact))
            if let p=s.pool {
                if p.capacityJPerK>0 {measure("Actual plate · "+fmt(p.powerW,0)+" W max",fmt(p.panC,2)+" °C")}
                detail("Fat  "+fmt(p.lipidG,3)+" g","Water  "+fmt(p.waterG,3)+" g")
            }
            Toggle("Support map",isOn:$m.view.contactMap).font(.caption).frame(maxWidth:.infinity,alignment:.leading)
            if m.view.contactMap {
                LinearGradient(colors:[Color(red:0.047,green:0.38,blue:0.494),Color(red:1,green:0.529,blue:0.192)],startPoint:.leading,endPoint:.trailing)
                    .frame(height:4).clipShape(Capsule())
                detail("0%  ·  Gap","Support  ·  100%")
            }
            if s.mode=="oneway" {Text("Full thermal contact imposed. Lift is diagnostic.").font(.caption).foregroundStyle(ash)}
            if s.limited {Text("Rotation limit active").font(.caption).foregroundStyle(ember)}
        }
    }

    @ViewBuilder func mechanicsReadings(_ s:StripView)->some View {
        let j=m.view.station<0 ? s.stations.count/2:m.view.station
        let q=s.stations[j]
        stripStatus(s)
        VStack(spacing:7) {
            small("Material station  \(j+1) / \(s.stations.count)")
            Slider(value:Binding(get:{Double(j)},set:{m.view.station=Int($0.rounded())}),in:0...Double(s.stations.count-1),step:1)
            Plot(values:s.stations.map{[$0.contact*100]},maxY:100,cursor:j,unit:"%")
            detail("Support along strip","Averaged per station")
            measure("Arc / span",fmt(s.lengthMm)+" / "+fmt(s.spanMm)+" mm")
            measure("Mean gap",fmt(q.gapMm,3)+" mm")
            measure("Axial strain",percent(q.strain))
            measure("Curvature",fmt(q.curvaturePerM,2)+" m⁻¹")
            measure("Free curvature",fmt(q.naturalPerM,2)+" m⁻¹")
            measure("Reaction",fmt(q.reactionN*1000,2)+" mN")
            measure("Support",percent(q.contact))
            measure("Film share · last step",percent(q.wet))
            measure("Dry h · last step",fmt(q.conductance)+" W/m²K")
            measure("Heat in · last step",fmt(q.fluxWm2/1000,2)+" kW/m²")
            Text("Support is a proximity estimate. Inverting changes the equilibrium immediately. Flux records the last advanced interval.").font(.caption).foregroundStyle(ash)
        }
        if let p=s.pool {
            VStack(spacing:7) {
                small("Released liquid · separate pool")
                measure("Pool temperature",p.waterG+p.lipidG>0 ? fmt(p.temperatureC)+" °C":"Empty")
                measure("Film area",fmt(p.areaMm2/100,2)+" cm²")
                measure("Water received",fmt(p.dripG,3)+" g")
                measure("Water evaporated",fmt(p.evaporatedG,3)+" g")
                measure("Pan → pool",fmt(p.panJ,1)+" J")
                measure("Pool → food",fmt(p.toFoodJ,1)+" J")
                measure("Pool residual",String(format:"%.2g J",p.residualJ))
                if p.capacityJPerK>0 {
                    measure("Heater input",fmt(p.suppliedJ/1000,2)+" kJ")
                    measure("Plate residual",String(format:"%.2g J",p.plateResidualJ))
                }
            }
        }
    }
}
