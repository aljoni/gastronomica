import Foundation
import simd

struct Record {
    let obs:[String:Double]
    let rows:[V4]
    let vessel:[V2]
    var count:Int {rows.count/5}
    func f(_ key:String)->Float {Float(obs[key]!)}
}

// Joined, immutable CSV and little-endian binary records. The clock is physical time.
// Discrete changes take effect at observations. Interpolation never creates an extra parcel.
final class Series {
    let stats:[[String:Double]]
    let start:Int
    let n:Int, cells:Int, stride:Int
    let dt:Double
    let data:Data
    init(_ name:String) throws {
        let base=(ProcessInfo.processInfo.environment["STATES"] ?? "states")+"/"+name
        let lines=try String(contentsOfFile:base+".csv",encoding:.utf8).split(whereSeparator:{$0.isNewline})
        let keys=lines[0].split(separator:",").map(String.init)
        stats=lines.dropFirst().map { l in
            let nums=l.split(separator:",",omittingEmptySubsequences:false)
            precondition(nums.count==keys.count)
            var d=[String:Double]()
            for (k,x) in zip(keys,nums) {if let n=Double(x){d[k]=n}}
            return d
        }
        precondition(stats.count>1)
        let s=stats[0]
        n=Int(s["count"]!)
        cells=Int(s["nr"]!*s["ns"]!)
        stride=n*20+cells*2
        dt=stats.last!["t"]!/Double(stats.count-1)
        start=stats.firstIndex(where:{$0["loaded"]==1}) ?? 0
        data=try Data(contentsOf:URL(fileURLWithPath:base+".f32"),options:.alwaysMapped)
        precondition(n>0 && cells>0 && dt>0 && data.count==stats.count*stride*4)
        for (i,row) in stats.enumerated() {
            precondition(abs(row["t"]!-dt*Double(i))<0.00001 && Int(row["count"]!)==n)
        }
    }
    func get(_ seconds:Double)->Record {
        precondition(seconds >= -0.00001 && seconds <= stats.last!["t"]!+0.00001)
        let v=max(0,seconds/dt)
        let a=min(stats.count-1,Int(floor(v+0.00001))), b=min(a+1,stats.count-1)
        let f=saturate(Float(v-Double(a)))
        let A=stats[a], B=stats[b]
        var obs=A
        let tool=A["blade"]==B["blade"] && A["blade"]==1
        let same=A["loaded"]==B["loaded"]
        if f>0 {
            for (name,x) in A where name != "blade" && name != "loaded" {
                if !same {continue}
                if !tool && ["bx","bz","ux","uz","lift"].contains(name) {continue}
                if let y=B[name]{obs[name]=x+(y-x)*Double(f)}
            }
            if tool {
                let a0=atan2(A["uz"]!,A["ux"]!), a1=atan2(B["uz"]!,B["ux"]!)
                let theta=a0+atan2(sin(a1-a0),cos(a1-a0))*Double(f)
                obs["ux"]=cos(theta);obs["uz"]=sin(theta)
            }
        }
        obs["t"]=seconds
        return data.withUnsafeBytes{ (raw:UnsafeRawBufferPointer)->Record in
            let p=raw.bindMemory(to:Float.self)
            let i=a*stride,j=b*stride
            var rows=[V4]();rows.reserveCapacity(n*5)
            func read(_ k:Int)->V4 {V4(p[k],p[k+1],p[k+2],p[k+3])}
            for k in 0..<(n*5){
                let lo=read(i+k*4)
                var val=lo
                if same && f>0 {
                    let hi=read(j+k*4)
                    val=lo+f*(hi-lo)
                    switch k%5{
                    case 0:
                        let d=hi.w-lo.w
                        if abs(d) > .pi {val.w=lo.w+f*atan2(sin(d),cos(d))}
                    case 1: val.z=lo.z;val.w=lo.w
                    case 4: val.w=lo.w
                    default:break
                    }
                }
                rows.append(val)
            }
            var vessel=[V2]();vessel.reserveCapacity(cells)
            for k in 0..<cells{
                let r=n*20+2*k
                let lo=V2(p[i+r],p[i+r+1]),hi=V2(p[j+r],p[j+r+1])
                vessel.append(lo+f*(hi-lo))
            }
            return Record(obs:obs,rows:rows,vessel:vessel)
        }
    }
}
