import Foundation
struct Cue {
    let id:Int,index:Double
    let source,shot,card:String
    let yaw,pitch,d,x,y,z,bias,aperture:Float
    let a,b:Int
    let mix,alpha,expose,shade,drift,full,top:Float
    init(_ row:Substring){
        let v=row.split(separator:",")
        func f(_ i:Int)->Float{Float(v[i])!}
        id=Int(v[0])!;source=String(v[4]);index=Double(v[5])!;shot=String(v[1])
        yaw=f(7);pitch=f(8);d=f(9);x=f(10);y=f(11);z=f(12);bias=f(13);aperture=f(14)
        a=Int(v[15])!;b=Int(v[16])!;mix=f(17);card=String(v[18])
        alpha=f(19);shade=f(20);drift=f(21);expose=f(22);full=f(23);top=f(24)
    }
}
