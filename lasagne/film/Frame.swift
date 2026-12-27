import Foundation
import MetalKit
import simd

func say(_ s:String){FileHandle.standardError.write(Data((s+"\n").utf8))}
struct Lens {var optics,edit,art:V4}

// The film is a consumer of the immutable export. All frame times,
// interpolation and scientific labels are fixed before launching Metal.
struct Cue {
    let id:Int, shot:String, source:String, tick:Double, secs:Float
    let yaw,pitch,d,x,y,z,bias,aperture,alpha,expose,shade,drift,full,top:Float
    let card:String, scene:Int, mode:Int, amount,cut,spread:Float
    let tags:[String], index:Int, fields:Int, graph:String
    let prop:[V4]
    init(_ row:Substring) {
        let v=row.split(separator:",",omittingEmptySubsequences:false)
        precondition(v.count == 63,"Bad edit schema \(v.count)")
        func f(_ n:Int)->Float{Float(v[n])!}
        id=Int(v[0])!;shot=String(v[1]);source=String(v[4]);tick=Double(v[5])!
        secs=Float(id)/60
        yaw=f(7);pitch=f(8);d=f(9);x=f(10);y=f(11);z=f(12);bias=f(13);aperture=f(14)
        alpha=f(15);expose=f(16);shade=f(17);drift=f(18);full=f(19);top=f(20)
        card=String(v[21]);scene=Int(v[22])!;mode=Int(v[23])!;amount=f(24);cut=f(25);spread=f(26)
        index=Int(v[27])!;fields=Int(v[28])!;graph=String(v[29])
        tags=v[30..<35].map{String($0).replacingOccurrences(of:"|",with:",")}
        prop=(0..<7).map{n->V4 in let k=35+n*4;return V4(f(k),f(k+1),f(k+2),f(k+3))}
    }
}
struct Cell {
    // lo, hi in mm, layer, illustrative palette. Next 8 values are states.
    var span, field, change:V4
}
struct Graph {
    let names:[String]
    let coord:[[Double]]
    init(_ path:String) throws{
        let lines=try String(contentsOfFile:path,encoding:.utf8).split(whereSeparator:{$0.isNewline})
        names=lines[0].split(separator:",",omittingEmptySubsequences:false).map(String.init)
        coord=lines.dropFirst().map{$0.split(separator:",").map{Double($0)!}}
        precondition(!coord.isEmpty && coord.first!.count==3)
    }
}
final class Edit {
    let dir:String
    let records:[Substring], cells:Data
    var graphs=[String:Graph]()
    init(_ path:String) throws{
        dir=URL(fileURLWithPath:path).deletingLastPathComponent().path
        records=Array(try String(contentsOfFile:path,encoding:.utf8).split(whereSeparator:{$0.isNewline}).dropFirst())
        cells=try Data(contentsOf:URL(fileURLWithPath:dir+"/cells.f32"),options:.alwaysMapped)
        precondition(MemoryLayout<Cell>.stride==48 && cells.count%48==0)
    }
    func graph(_ cue:Cue) throws -> Graph?{
        if cue.graph.isEmpty{return nil}
        if graphs[cue.graph]==nil{graphs[cue.graph]=try Graph(dir+"/"+cue.graph+".csv")}
        return graphs[cue.graph]!
    }
    func profile(_ cue:Cue)->[Cell]{
        let a=cue.index,b=a+cue.fields
        precondition(a>=0 && b*48<=cells.count && a<b)
        return cells.withUnsafeBytes{ptr in Array(ptr.bindMemory(to:Cell.self)[a..<b])}
    }
}
@main enum Film {
    static func main() throws {
        let started=Date(),env=ProcessInfo.processInfo.environment
        let argv=CommandLine.arguments
        guard argv.count==5 else{throw LabError("usage: film WIDTH START[,ID...] END-EXCLUSIVE STEP")}
        let edit=try Edit(env["EDIT"]!)
        let list=argv[2].contains(",") ? argv[2].split(separator:",").map{Int($0)!} :
            Array(stride(from:Int(argv[2])!,to:Int(argv[3])!,by:Int(argv[4])!))
        let width=Int(argv[1])!,height=width*9/16
        precondition(width%16==0 && !list.isEmpty)
        guard let device=MTLCreateSystemDefaultDevice() else{throw LabError("Metal unavailable")}
        let cache=env["CACHE"]!
        let r=try Renderer(device,URL(fileURLWithPath:cache+"/Scene.metal"),width,height,4)
        let output=r.target(),other=r.target()
        var slots=(0..<3).map{_ in Slot(device,width,height)}
        say("Rendering \(width)x\(height), native 4× MSAA, \(device.name), \(list.count) frames")
        var previous=""
        for (k,i) in list.enumerated() {
            try autoreleasepool {
                let j=k%3
                try slots[j].send()
                let cue=Cue(edit.records[i])
                precondition(cue.id==i && (0...5).contains(cue.mode))
                if k%300==0 || previous != cue.shot {
                    let dt=Date().timeIntervalSince(started)
                    say(String(format:"%05d  %.2fs  %.2f fps   ",i,dt,Double(k)/dt)+cue.shot)
                }
                previous=cue.shot
                let data=edit.profile(cue)
                slots[j].prior.append(try r.encode(output,data,cue))
                let title=slots[j].title
                if cue.alpha>0{title.draw(cue,try edit.graph(cue))}
                var lens=Lens(optics:V4(cue.d+cue.bias,cue.aperture*(1-cue.amount*0.87),0,cue.amount),
                              edit:V4(cue.expose,cue.shade,cue.top,0),
                              art:V4(cue.full,cue.alpha,0,0))
                let cmd=r.queue.makeCommandBuffer()!
                let e=cmd.makeComputeCommandEncoder()!
                e.setComputePipelineState(r.finish)
                e.setTexture(output,index:0);e.setTexture(r.depth,index:1)
                e.setTexture(other,index:2);e.setTexture(title.texture,index:3)
                e.setBuffer(slots[j].result,offset:0,index:0)
                e.setBytes(&lens,length:MemoryLayout<Lens>.stride,index:1)
                e.dispatchThreads(.init(width:width/2,height:height,depth:1),threadsPerThreadgroup:.init(width:16,height:8,depth:1))
                e.endEncoding();cmd.commit()
                slots[j].done=cmd
            }
        }
        for j in 0..<3 {try slots[(list.count+j)%3].send()}
        let dt=Date().timeIntervalSince(started)
        say(String(format:"DONE %d frames, %.2f s, %.2f fps",list.count,dt,Double(list.count)/dt))
    }
}
