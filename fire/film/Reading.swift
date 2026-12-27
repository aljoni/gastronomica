import Foundation
struct Cue {
    let id,index:Int
    let source,shot,card:String
    let yaw,pitch,d,x,y,z,bias,aperture:Float
    let a,b:Int
    let mix,alpha,expose,shade,drift,full,top:Float
    init(_ row:Substring){
        let v=row.split(separator:",")
        func f(_ i:Int)->Float{Float(v[i])!}
        id=Int(v[0])!;source=String(v[4]);index=Int(v[5])!;shot=String(v[1])
        yaw=f(7);pitch=f(8);d=f(9);x=f(10);y=f(11);z=f(12);bias=f(13);aperture=f(14)
        a=Int(v[15])!;b=Int(v[16])!;mix=f(17);card=String(v[18])
        alpha=f(19);expose=f(20);shade=f(21);drift=f(22);full=f(23);top=f(24)
    }
}
struct Record {
    let obs:[String:Double],nx:Int,nz:Int
    var flip:Bool { obs["turned"]==1 }
    var on:Bool { obs["on"]==1 }
    var layers=[V4](), rows=[V4]()
}
final class Series {
    let stats:[[String:Double]]
    let raw:Data
    let nx:Int,nz:Int
    var previous:Record?
    init(_ name:String)throws{
        let base="states/"+name
        let lines=try String(contentsOfFile:base+".csv",encoding:.utf8).split(separator:"\n")
        let head=lines[0].split(separator:",").map(String.init)
        stats=lines.dropFirst().enumerated().map { i,line in
            let numbers=line.split(separator:",").map{Double($0)!}
            precondition(numbers.count==head.count && numbers[0]==Double(i))
            return Dictionary(uniqueKeysWithValues:zip(head,numbers))
        }
        raw=try Data(contentsOf:URL(fileURLWithPath:base+".f32"),options:.alwaysMapped)
        nx=Int(stats[0]["xCells"]!);nz=Int(stats[0]["zCells"]!)
        precondition(raw.count==nx*nz*80*stats.count)
    }
    func get(_ t:Int)->Record{
        if let a=previous, a.obs["t"]==Double(t){return a}
        var r=Record(obs:stats[t],nx:nx,nz:nz)
        r.layers.reserveCapacity(4*nx*nz)
        raw.withUnsafeBytes { (ptr:UnsafeRawBufferPointer) in
            let vectors=ptr.bindMemory(to:V4.self)
            for j in 0..<nx {
                for k in 0..<nz {
                    let base=((t*nx+j)*nz+k)*5
                    if k==0 {
                        r.rows.append(V4(0,0,0,vectors[base+4].x))
                        r.rows.append(V4.zero)
                    }
                    for m in 0..<4 {r.layers.append(vectors[base+m])}
                }
            }
        }
        previous=r
        return r
    }
}
