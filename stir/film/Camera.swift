import Foundation
import AppKit
import MetalKit

typealias Path = URL
func say(_ s:String){ FileHandle.standardError.write(Data((s+"\n").utf8)) }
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
        let name=argv[5]
        precondition(["egg","mince"].contains(name))
        let width=Int(argv[1])!,height=width*9/16
        let rows=try String(contentsOfFile:"edit-"+name+".csv",encoding:.utf8).split(separator:"\n").dropFirst().map(Cue.init)
        let list=argv[2].contains(",") ? argv[2].split(separator:",").map{Int($0)!} : Array(stride(from:Int(argv[2])!,to:Int(argv[3])!,by:Int(argv[4])!))
        let smp=Int(ProcessInfo.processInfo.environment["SAMPLES"] ?? "4")!
        precondition(width%16==0 && (smp==2 || smp==4) && !rows.isEmpty)
        guard let device=MTLCreateSystemDefaultDevice() else {throw LabError("Metal not available")}
        let path=Path(fileURLWithPath:"cache/Ice.metal")
        let r=try KitchenRenderer(device,path)
        let library=try device.makeLibrary(source:String(contentsOfFile:"Finish.metal",encoding:.utf8),options:nil)
        let pipeline=try device.makeComputePipelineState(function:library.makeFunction(name:"finish")!)
        let output=r.target(width,height),other=r.target(width,height)
        var slots=(0..<3).map{_ in Slot(device,width,height)}
        let control=try Series(name+"-still"), moving=try Series(name+"-often"), pulse=try Series(name+"-pulse")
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
                let pair=cue.source=="pair"
                let track=cue.source=="still" ? control : cue.source=="pulse" ? pulse : moving
                let snap=track.get(cue.index)
                let op=Orbit(yaw:cue.yaw,pitch:cue.pitch,distance:cue.d,offset:V2(cue.x,cue.z))
                r.lensY=cue.y
                func draw(_ mode:Int,_ target:MTLTexture,_ reading:Record) throws ->MTLCommandBuffer{
                    var v=Presentation()
                    v.orbit=op;v.field=DisplayField(rawValue:mode)!
                    v.quality=smp==4 ? 2:1;v.phase=Float(i)/60
                    v.cut=mode>=10;v.contactMap=mode==4
                    return try r.encode(target,reading,v)
                }
                if pair {slots[j].prior.append(try draw(cue.a,other,control.get(cue.index)))}
                else if cue.mix>0 {slots[j].prior.append(try draw(cue.b,other,snap))}
                slots[j].prior.append(try draw(cue.a,output,snap))
                let title=slots[j].title
                if cue.alpha>0 {title.draw(cue,control,pulse,moving,track,name=="egg")}
                let diag:Float=(cue.a%10>0 ? 1-cue.mix:0)+(cue.b%10>0 ? cue.mix:0)
                var lens=Lens(optics:V4(cue.d+cue.bias,cue.aperture*(1-diag*0.8)*(1-cue.mix),cue.mix,diag),
                              edit:V4(cue.expose,cue.shade,cue.top,0),
                              art:V4(cue.full, cue.alpha,pair ? 1:0,0))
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
