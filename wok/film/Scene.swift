import Foundation
import MetalKit

func say(_ s:String){FileHandle.standardError.write(Data((s+"\n").utf8))}
struct Lens {var optics,edit,art:V4}
#if !TITLES
// Preview-only null title card. Deliberately opt in with NO_TITLES=1.
final class Title {
    let texture:MTLTexture
    init(_ d:MTLDevice,_ w:Int,_ h:Int){
        texture=d.makeTexture(descriptor:MTLTextureDescriptor.texture2DDescriptor(pixelFormat:.rgba8Unorm,width:1,height:1,mipmapped:false))!
    }
    func draw(_ cue:Cue,_ record:Record,_ left:Record?){}
}
#endif

struct Slot {
    let result:MTLBuffer
    let title:Title
    var done:MTLCommandBuffer?=nil
    var prior:[MTLCommandBuffer]=[]
    init(_ d:MTLDevice,_ w:Int,_ h:Int){
        result=d.makeBuffer(length:w*h*4,options:.storageModeShared)!
        title=Title(d,w,h)
    }
    mutating func send() throws{
        guard let cmd=done else{return}
        cmd.waitUntilCompleted()
        for c in prior+[cmd] {if let e=c.error{throw e}}
        let block=Data(bytesNoCopy:result.contents(),count:result.length,deallocator:.none)
        try FileHandle.standardOutput.write(contentsOf:block)
        prior.removeAll();done=nil
    }
}
@main enum Film {
    static func main() throws{
        let t0=Date(),env=ProcessInfo.processInfo.environment
        let argv=CommandLine.arguments
        guard argv.count>=5 else{throw LabError("usage: film WIDTH START[,ID...] END-EXCLUSIVE STEP")}
        let width=Int(argv[1])!,height=width*9/16
        let rows=try String(contentsOfFile:env["EDIT"] ?? "edit.csv",encoding:.utf8)
            .split(whereSeparator:{$0.isNewline}).dropFirst().map(Cue.init)
        let list=argv[2].contains(",") ? argv[2].split(separator:",").map{Int($0)!} :
            Array(stride(from:Int(argv[2])!,to:Int(argv[3])!,by:Int(argv[4])!))
        let smp=Int(env["SAMPLES"] ?? "4")!
        precondition(width%16==0 && (smp==2 || smp==4) && !list.isEmpty)
        guard let device=MTLCreateSystemDefaultDevice() else{throw LabError("Metal unavailable")}
        let cache=env["CACHE"] ?? "cache"
        let r=try Renderer(device,URL(fileURLWithPath:cache+"/Scene.metal"),width,height,smp)
        let output=r.target(),other=r.target()
        var slots=(0..<3).map{_ in Slot(device,width,height)}
        var trials=[String:Series]()
        let names=Set(list.flatMap {rows[$0].source.split(separator:"|").map(String.init)})
        for name in names.sorted(){trials[name]=try Series(name)}
        say("Rendering \(width)x\(height), \(smp)x MSAA, \(device.name), \(list.count) frames")
        var previous=""
        for (k,i) in list.enumerated(){
            try autoreleasepool {
                let j=k%3
                try slots[j].send()
                let cue=rows[i]
                precondition(cue.id==i && (0...6).contains(cue.a) && (0...6).contains(cue.b))
                if k%240==0 || previous != cue.shot{
                    let elapsed=Date().timeIntervalSince(t0)
                    say(String(format:"%05d  %.2fs  %.2f fps   ",i,elapsed,Double(k)/elapsed)+cue.shot)
                }
                previous=cue.shot
                let sources=cue.source.split(separator:"|").map(String.init)
                let pair=sources.count==2
                precondition(sources.count==1 || (pair && cue.mix==0))
                let snap=trials[sources.last!]!.get(cue.index)
                let left=pair ? trials[sources[0]]!.get(cue.index):nil
                let blend=cue.mix
                let single=blend==1
                if let left {slots[j].prior.append(try r.encode(other,left,cue.a,cue))}
                else if blend>0 && !single {slots[j].prior.append(try r.encode(other,snap,cue.b,cue))}
                slots[j].prior.append(try r.encode(output,snap,single ? cue.b:cue.a,cue))
                let title=slots[j].title
                #if TITLES
                let alpha=cue.alpha
                if alpha>0 {title.draw(cue,snap,left)}
                #else
                let alpha:Float=0
                #endif
                let diag:Float=(cue.a>0 ? 1-blend:0)+(cue.b>0 ? blend:0)
                var lens=Lens(optics:V4(cue.d+cue.bias,cue.aperture*(1-diag*0.8)*(1-blend),single ? 0:blend,diag),
                              edit:V4(cue.expose,cue.shade,cue.top,0),
                              art:V4(cue.full,alpha,pair ? 1:0,0))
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
        let dt=Date().timeIntervalSince(t0)
        say(String(format:"DONE %d frames, %.2f s, %.2f fps",list.count,dt,Double(list.count)/dt))
    }
}
