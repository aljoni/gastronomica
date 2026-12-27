import Foundation
import MetalKit

/// Isolated native test. Runs after the six primary recordings exist.
/// Raw images use the scene camera, before film grading or overlays.
@main enum Probe {
    static func main() throws {
        guard let device=MTLCreateSystemDefaultDevice() else {throw LabError("Metal unavailable")}
        let dest=URL(fileURLWithPath:CommandLine.arguments[1],isDirectory:true)
        try FileManager.default.createDirectory(at:dest,withIntermediateDirectories:true)
        let r=try KitchenRenderer(device,URL(fileURLWithPath:"cache/Ice.metal"))
        r.lensY=4
        var view=Presentation()
        view.orbit=Orbit(yaw:0,pitch:1.05,distance:344)
        view.quality=2
        print("Metal",device.name,"640x360, 4x MSAA")
        for fixture in ["mince","egg"] {
            let control=try Series(fixture+"-still")
            let initial=control.get(0)
            for schedule in ["pulse","often"] {
                let active=try Series(fixture+"-"+schedule)
                precondition(initial.rows==active.get(0).rows)
                let middle=active.get(5.05)
                let sampleA=active.get(5),sampleB=active.get(5.1)
                for j in stride(from:0,to:initial.rows.count,by:6) {
                    let target=(sampleA.rows[j]+sampleB.rows[j])*0.5
                    precondition(simd_distance(middle.rows[j],target)<0.0001)
                    precondition(middle.rows[j+4].x==sampleA.rows[j+4].x)
                    precondition(middle.rows[j+5].z==sampleA.rows[j+5].z)
                }
                precondition(active.get(5.05).rows==middle.rows)
                let last=active.get(active.stats.last!["t"]!)
                precondition(last.rows != control.get(last.obs["t"]!).rows)
                print(fixture,schedule,"initial, midpoint, categorical and repeated read checks passed")
                if schedule == "pulse" {continue}
                var hashes=Set<Data>()
                for mode in DisplayField.allCases {
                    view.field=mode
                    let time:Double=mode == .support ? 5 : fixture=="egg" ? 189:141
                    let record=active.get(time)
                    let im=try r.image(640,360,record,view)
                    let data=im.dataProvider!.data! as Data
                    precondition(hashes.insert(data).inserted)
                    let copy=try r.image(640,360,active.get(time),view)
                    precondition(data==(copy.dataProvider!.data! as Data))
                    try writePNG(im,dest.appendingPathComponent(fixture+"-"+String(mode.rawValue)+".png"))
                }
                print(fixture,hashes.count,"distinct fields, all repeated renders matched at identical state")
            }
        }
    }
}
