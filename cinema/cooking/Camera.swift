import Foundation
import AppKit
import MetalKit

typealias Path = URL
func say(_ s:String){ FileHandle.standardError.write(Data((s+"\n").utf8)) }
struct Cue {
    let id,index:Int
    let source,shot,card,observation:String
    let yaw,pitch,d,x,y,z,bias,aperture:Float
    let a,b:Int
    let mix,alpha,expose,shade,drift:Float
    init(_ row:Substring){
        let v=row.split(separator:",")
        func f(_ i:Int)->Float{Float(v[i])!}
        id=Int(v[0])!;source=String(v[1]);index=Int(v[2])!;shot=String(v[4])
        yaw=f(5);pitch=f(6);d=f(7);x=f(8);y=f(9);z=f(10);bias=f(11);aperture=f(12)
        a=Int(v[13])!;b=Int(v[14])!;mix=f(15);card=String(v[16])
        alpha=f(17);expose=f(18);shade=f(19);drift=f(20);observation=String(v[21])
    }
}
final class Reads {
    private var finalOven:LabSnapshot?
    private var data=Data(),start=[Int](),last = -1,source="",prev:LabSnapshot?
    func get(_ c:Cue) throws ->LabSnapshot{
        if c.observation=="bread-before-2160" {
            if let item=finalOven{return item}
            let bytes=try Data(contentsOf:Path(fileURLWithPath:"states/bread-before-2160.json"))
            let item=try JSONDecoder().decode(LabSnapshot.self,from:bytes)
            precondition(item.seconds==2160 && item.onPan && item.foodSeconds==2100)
            finalOven=item; return item
        }
        if source != c.source {
            source=c.source;last = -1
            data=try Data(contentsOf:Path(fileURLWithPath:"states/\(source).jsonl"),options:.alwaysMapped)
            start=[0]; data.withUnsafeBytes{ (v:UnsafeRawBufferPointer) in
                for i in 0..<v.count where v[i]==10 {start.append(i+1)}
            }
        }
        if c.index==last{return prev!}
        let item=try JSONDecoder().decode(LabSnapshot.self,from:data[start[c.index]..<start[c.index+1]])
        guard item.seconds==Double(c.index) else {throw LabError("Clock mismatch")}
        last=c.index; prev=item;return item
    }
}
struct Lens {var optics,edit,art:V4}
struct Slot {
    let result:MTLBuffer
    let title:Title
    var done:MTLCommandBuffer?=nil
    var prior:[MTLCommandBuffer]=[]
    var frame = -1
    init(_ device:MTLDevice,_ w:Int,_ h:Int){
        result=device.makeBuffer(length:w*h*4,options:.storageModeShared)!
        title=Title(device,w,h)
    }
    mutating func send() throws {
        guard let cmd=done else{return}
        cmd.waitUntilCompleted()
        for c in prior+[cmd] { if let e=c.error{throw e} }
        let block=Data(bytesNoCopy:result.contents(),count:result.length,deallocator:.none)
        try FileHandle.standardOutput.write(contentsOf:block)
        prior.removeAll();done=nil
    }
}
@main enum Film {
    static func main() throws {
        let t0=Date()
        let argv=CommandLine.arguments
        let width=Int(argv[1])!,height=width*9/16
        let rows=try String(contentsOfFile:"edit.csv",encoding:.utf8).split(separator:"\n").dropFirst().map(Cue.init)
        let list=argv[2].contains(",") ? argv[2].split(separator:",").map{Int($0)!} : Array(stride(from:Int(argv[2])!,to:Int(argv[3])!,by:Int(argv[4])!))
        let smp=Int(ProcessInfo.processInfo.environment["SAMPLES"] ?? "4")!
        precondition(width%16==0 && (smp==2 || smp==4) && rows.count==12288)
        guard let device=MTLCreateSystemDefaultDevice() else {throw LabError("Metal not available")}
        let path=Path(fileURLWithPath:ProcessInfo.processInfo.environment["LAB"]!+"/Shaders/Kitchen.metal")
        let r=try KitchenRenderer(device,path)
        let library=try device.makeLibrary(source:String(contentsOfFile:"Finish.metal",encoding:.utf8),options:nil)
        let pipeline=try device.makeComputePipelineState(function:library.makeFunction(name:"finish")!)
        let output=r.target(width,height),other=r.target(width,height)
        var slots=(0..<3).map{_ in Slot(device,width,height)}
        let seq=Reads()
        say("Rendering \(width)x\(height), \(smp)x MSAA, \(device.name), \(list.count) frames")
        var previous=""
        for (k,i) in list.enumerated() {
            try autoreleasepool {
                let j=k%3
                try slots[j].send()
                let cue=rows[i]
                precondition(cue.id==i)
                if k%240==0 || previous != cue.shot{
                    let elapsed=Date().timeIntervalSince(t0)
                    say(String(format:"%05d  %.2fs  %.2f fps   ",i,elapsed,Double(k)/elapsed)+cue.shot)
                }
                previous=cue.shot
                let snap=try seq.get(cue)
                let op=Orbit(yaw:cue.yaw,pitch:cue.pitch,distance:cue.d,offset:V2(cue.x,cue.z))
                r.lensY=cue.y
                func draw(_ mode:Int,_ target:MTLTexture) throws ->MTLCommandBuffer{
                    var v=Presentation()
                    v.orbit=op;v.field=DisplayField(rawValue:(mode%10)%4)!
                    v.quality=smp==4 ? 2:1;v.phase=Float(i)/60
                    v.cut=mode>=10;v.contactMap=mode==4
                    return try r.encode(target,snap,v)
                }
                if cue.mix>0 {slots[j].prior.append(try draw(cue.b,other))}
                slots[j].prior.append(try draw(cue.a,output))
                let title=slots[j].title
                if cue.alpha>0 {title.draw(cue,snap)}
                let diag:Float=(cue.a%10>0 ? 1-cue.mix:0)+(cue.b%10>0 ? cue.mix:0)
                var lens=Lens(optics:V4(cue.d+cue.bias,cue.aperture*(1-diag*0.8)*(1-cue.mix),cue.mix,diag),
                              edit:V4(cue.expose,cue.shade,0,0),
                              art:V4(cue.card=="open" ? 1:0, cue.alpha,0,0))
                let cmd=r.queue.makeCommandBuffer()!
                let e=cmd.makeComputeCommandEncoder()!
                e.setComputePipelineState(pipeline)
                e.setTexture(output,index:0); e.setTexture(r.depthImage,index:1)
                e.setTexture(other,index:2);e.setTexture(title.texture,index:3)
                e.setBuffer(slots[j].result,offset:0,index:0)
                e.setBytes(&lens,length:MemoryLayout<Lens>.stride,index:1)
                e.dispatchThreads(.init(width:width/2,height:height,depth:1),threadsPerThreadgroup:.init(width:16,height:8,depth:1))
                e.endEncoding();cmd.commit()
                slots[j].done=cmd;slots[j].frame=i
            }
        }
        for j in 0..<3 {try slots[(list.count+j)%3].send()}
        let dt=Date().timeIntervalSince(t0)
        say(String(format:"DONE %d frames, %.2f s, %.2f fps",list.count,dt,Double(list.count)/dt))
    }
}
