import Foundation
import simd

struct Record {
    let obs:[String:Double]
    let rows:[V4]
    var count:Int {rows.count / 6}
    var liquidRecipe:Bool {obs["egg"] == 1}
    func f(_ key:String)->Float { Float(obs[key]!) }
}

/// Every member keeps its initial row identity throughout each run. Never interpolate
/// between experiments. Categorical values use the prior observation until the event.
final class Series {
    let stats:[[String:Double]]
    private let data:Data
    private let count:Int
    private let dt:Double
    private var previous:Record?
    init(_ name:String) throws {
        let base="states/"+name
        let lines=try String(contentsOfFile:base+".csv",encoding:.utf8).split(whereSeparator:{$0.isNewline})
        let keys=lines[0].split(separator:",").map(String.init)
        stats=lines.dropFirst().map { l in
            let nums=l.split(separator:",",omittingEmptySubsequences:false)
            precondition(nums.count==keys.count)
            var d=[String:Double]()
            for (k,x) in zip(keys,nums){ if let n=Double(x) {d[k]=n} }
            return d
        }
        count=Int(stats[0]["count"]!)
        dt=stats[1]["t"]!
        data=try Data(contentsOf:URL(fileURLWithPath:base+".f32"),options:.alwaysMapped)
        precondition(count>0 && dt>0 && data.count==stats.count*96*count)
        for (i,row) in stats.enumerated() {
            precondition(abs(row["t"]!-dt*Double(i))<0.00001 && Int(row["count"]!)==count)
        }
    }
    func get(_ seconds:Double)->Record {
        let t=max(0,min(stats.last!["t"]!,seconds))
        if let p=previous, p.obs["t"]==t{return p}
        let a=min(stats.count-1,Int(floor(t/dt+1e-8))), b=min(a+1,stats.count-1)
        let f=saturate(Float(t/dt-Double(a)))
        let A=stats[a], B=stats[b]
        var obs=A
        if f>0 {
            for (name,x) in A where name != "blade" {
                if let y=B[name] { obs[name]=x+(y-x)*Double(f) }
            }
            let a0=atan2(A["uz"]!,A["ux"]!), a1=atan2(B["uz"]!,B["ux"]!)
            let theta=a0+atan2(sin(a1-a0),cos(a1-a0))*Double(f)
            obs["ux"]=cos(theta);obs["uz"]=sin(theta)
        }
        obs["t"]=t
        let n=count*6
        let v=data.withUnsafeBytes { (p:UnsafeRawBufferPointer)->[V4] in
            let s=p.bindMemory(to:V4.self)
            var v=Array(s[a*n..<(a+1)*n])
            if f>0 {
                for k in 0..<n {
                    let hi=s[b*n+k], lo=v[k]
                    v[k]=lo+f*(hi-lo)
                    switch k%6 {
                    case 1:
                        let d=hi.y-lo.y
                        if abs(d) > .pi {v[k].y=lo.y+f*atan2(sin(d),cos(d))}
                    case 4: v[k].x=lo.x; v[k].y=lo.y
                    case 5: v[k].z=lo.z
                    default: break
                    }
                }
            }
            return v
        }
        let r=Record(obs:obs,rows:v)
        previous=r
        return r
    }
}
