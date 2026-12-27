import SwiftUI
import MetalKit

@main
final class LabApplication:NSObject,NSApplicationDelegate {
    var window:NSWindow!
    var model:Studio?
    static func main() {
        let app=NSApplication.shared
        let delegate=LabApplication()
        app.setActivationPolicy(.regular)
        app.delegate=delegate
        withExtendedLifetime(delegate) {app.run()}
    }
    func applicationDidFinishLaunching(_ notification:Notification) {
        let args=CommandLine.arguments
        let gallery=args.count==3 && args[1]=="--gallery"
        do {
            guard let resources=Bundle.main.resourceURL,let d=MTLCreateSystemDefaultDevice() else {
                throw LabError("A Metal device and the Lab application bundle are required.")
            }
            let renderer=try KitchenRenderer(d,resources.appendingPathComponent("Kitchen.metal"))
            let m=try Studio(renderer,resources:resources,gallery:gallery)
            model=m
            let menu=NSMenu()
            let appItem=menu.addItem(withTitle:"Lab",action:nil,keyEquivalent:"")
            let main=NSMenu()
            appItem.submenu=main
            main.addItem(withTitle:"About Gastronomica Lab", action:#selector(NSApplication.orderFrontStandardAboutPanel(_:)),keyEquivalent:"")
            main.addItem(.separator())
            main.addItem(withTitle:"Hide Gastronomica Lab", action:#selector(NSApplication.hide(_:)),keyEquivalent:"h")
            main.addItem(withTitle:"Quit Gastronomica Lab", action:#selector(NSApplication.terminate(_:)),keyEquivalent:"q")
            let file=NSMenu(title:"Experiment")
            menu.addItem(withTitle:"Experiment",action:nil,keyEquivalent:"").submenu=file
            for (idx,job) in [DocumentJob.save,.resume,.verify,.profile,.trace,.json].enumerated() {
                if idx==3 {file.addItem(.separator())}
                let item=file.addItem(withTitle:job.rawValue+"…",action:#selector(fileAction(_:)),keyEquivalent:["s","o","","","",""][idx])
                item.target=self
                item.representedObject=job.rawValue
            }
            file.addItem(.separator())
            for tool in m.researchTools {
                let item=file.addItem(withTitle:tool.title,action:#selector(researchAction(_:)),keyEquivalent:"")
                item.target=self
                item.representedObject=tool.rawValue
            }
            let studies=NSMenu(title:"Film studies (offline)")
            file.addItem(withTitle:studies.title,action:nil,keyEquivalent:"").submenu=studies
            for study in FilmStudy.allCases {
                let item=studies.addItem(withTitle:study.title,action:#selector(studyAction(_:)),keyEquivalent:"")
                item.target=self
                item.representedObject=study.rawValue
            }
            file.addItem(.separator())
            for (name,key) in [("Play or pause"," "),("Step one second","."),("Turn meat","t"),
                               ("Move between pan and board","r"),("Toggle inspection","i"),("Toggle section","c")] {
                let item=file.addItem(withTitle:name,action:#selector(control(_:)),keyEquivalent:key)
                item.keyEquivalentModifierMask=[]
                item.target=self
            }
            let win=NSMenu(title:"Window")
            menu.addItem(withTitle:"Window",action:nil,keyEquivalent:"").submenu=win
            win.addItem(withTitle:"Minimize",action:#selector(NSWindow.performMiniaturize(_:)),keyEquivalent:"m")
            win.addItem(withTitle:"Close",action:#selector(NSWindow.performClose(_:)),keyEquivalent:"w")
            NSApp.mainMenu=menu
            let available=NSScreen.main?.visibleFrame.size ?? NSSize(width:1400,height:900)
            let size=NSSize(width:min(1392,max(1080,available.width-40)),height:min(866,max(700,available.height-40)))
            let w=NSWindow(contentRect:CGRect(origin:.zero,size:size),
                  styleMask:[.titled,.resizable,.closable,.miniaturizable,.fullSizeContentView],backing:.buffered,defer:false)
            w.title="Gastronomica Lab 0.8.0"
            w.isReleasedWhenClosed=false
            w.titleVisibility = .hidden
            w.titlebarAppearsTransparent=true
            w.appearance=NSAppearance(named:.darkAqua)
            w.backgroundColor=NSColor(white:0.09,alpha:1)
            let host=NSHostingView(rootView:Workbench(m:m).ignoresSafeArea())
            host.sizingOptions=[]
            w.contentView=host
            w.minSize=NSSize(width:1080,height:700)
            window=w
            w.center()
            w.makeKeyAndOrderFront(nil)
            if !gallery { NSApp.activate(ignoringOtherApps:true) }
            if args.count==2 {
                switch args[1] {
                case "--wok": m.openResearch(.wok)
                case "--wok-smoke": m.openResearch(.wok,smoke:true)
                case "--layers": m.openResearch(.layers)
                case "--layers-check": m.openResearch(.layers,smoke:true)
                default: break
                }
            }
            if gallery {
                Task { @MainActor in
                    do {
                        try await Gallery.run(m,host,URL(fileURLWithPath:args[2]))
                        NSApp.terminate(nil)
                    } catch {
                        fputs("Gallery failed: \(error)\n",stderr)
                        m.close()
                        exit(1)
                    }
                }
            }
        } catch {
            fputs("Launch error: \(error)\n",stderr)
            if !gallery {NSAlert(error:error).runModal()}
            exit(1)
        }
    }
    @objc func researchAction(_ sender:NSMenuItem) {
        guard let key=sender.representedObject as? String,let tool=ResearchTool(rawValue:key) else {return}
        model?.openResearch(tool)
    }
    @objc func studyAction(_ sender:NSMenuItem) {
        guard let key=sender.representedObject as? String,let study=FilmStudy(rawValue:key) else {return}
        model?.openStudy(study)
    }
    @objc func control(_ sender:NSMenuItem) {
        guard let m=model,!m.busy else {return}
        switch sender.keyEquivalent {
        case " ": m.toggle()
        case ".": m.step()
        case "t": if ["steak","bacon"].contains(m.s.sample) {m.send("turn")}
        case "r": m.relocate()
        case "i": if !m.s.empty || m.s.medium != nil {m.inspect.toggle()}
        case "c": m.section()
        default: break
        }
    }
    @objc func fileAction(_ sender:NSMenuItem) {
        if let key=sender.representedObject as? String,let job=DocumentJob(rawValue:key) {model?.document(job)}
    }
    func applicationWillTerminate(_ notification:Notification) {model?.close()}
    func applicationShouldTerminateAfterLastWindowClosed(_ sender:NSApplication)->Bool {true}
}
