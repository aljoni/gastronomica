import Foundation

// Two independent 48 kHz stereo stems. The released FryingDSP owns all
// thermal grains. Cloth, wet drag, handling and air are artistic Foley.
private struct Noise {
    var bits:UInt32 = 0x4516a734
    mutating func next()->Float{
        bits ^= bits << 13
        bits ^= bits >> 17
        bits ^= bits << 5
        return Float(bits>>8) * (1.0/8388608) - 1
    }
}
private struct Surface {
    var air:Float=0,wood:Float=0,stroke:Float=0,brush:Float=0,dc:Float=0
    mutating func tick(_ x:Float,_ level:SIMD4<Float>,_ rustle:Float)->Float {
        brush += 0.46*(x-brush)
        stroke += 0.116*(x-stroke)
        wood += 0.039*(stroke-wood)
        air += 0.012*(x-air)
        dc += 0.003*(air-dc)
        return level.x*((air-dc)*0.033+(wood-air)*0.009+brush*0.001)
            + level.y*((brush-stroke)*0.012+wood*0.066+(stroke-wood)*0.063)
            + level.z*(wood*0.175+stroke*0.027)
            + level.w*(brush*0.035+stroke*0.083)+rustle*(wood*0.21+brush*0.044)
    }
}
private func send(_ data:[Float],_ out:FileHandle)throws{
    try data.withUnsafeBytes { ptr in
        try out.write(contentsOf:Data(ptr))
    }
}
@main struct Sound {
    static func main() throws {
        let args=CommandLine.arguments
        let contents=try String(contentsOfFile:args[1],encoding:.utf8)
        let frames=contents.split(separator:"\n")
        precondition(frames.count==54000)
        let thermal=FileHandle(forWritingAtPath:args[2])!
        let room=FileHandle(forWritingAtPath:args[3])!
        var pan=FryingDSP(sampleRate:48000),left=Surface(),right=Surface(),random=Noise()
        var l=[Float](repeating:0,count:800),r=l
        var a=[Float](repeating:0,count:1600),b=a
        var envelope=SIMD4<Float>.zero
        var spill:Float=0,touch:Float=0
        var wavering:Float=0
        for (i,line) in frames.enumerated(){
            let f=line.split(separator:",").map{Double($0)!}
            precondition(f.count==14 && Int(f[0])==i && f.allSatisfy{$0.isFinite})
            var state=FryingState(surfaceC:f[2],moisture:f[3],evaporationGPS:f[4],dripGPS:0,
                moltenFatG:f[5],speed:1,volume:f[6],onPan:f[1]==1,running:f[1] != 0,seed:1866601)
            if f[1]==2 {
                state.ovenC=f[7]; state.ovenVaporGPS=f[4]
            }
            if f[1]==3 {
                state.mediumGPS=f[4]; state.filmG=f[5]
            }
            pan.update(state)
            pan.render(left:&l,right:&r,frames:800)
            let env=SIMD4<Float>(Float(f[8]),Float(f[9]),Float(f[10]),Float(f[11]))
            let impulse=Float(f[12])
            spill += impulse
            let chop=Float(f[13])
            for j in 0..<800 {
                envelope += (env-envelope)*0.00087
                spill *= 0.99989
                touch += 0.005*(spill-touch)
                wavering += 0.0013*(random.next()-wavering)
                let common=random.next(), breath=max(0.4,1+wavering*6)
                let strike=chop*Float(j)*0.009*expf(-Float(j)*0.004)
                let active=envelope*SIMD4(1,breath,breath,breath)
                let x=left.tick(0.76*common+0.64*random.next(),active,touch+strike)
                let y=right.tick(0.76*common+0.64*random.next(),active,touch+strike)
                a[2*j]=l[j];a[2*j+1]=r[j];b[2*j]=x;b[2*j+1]=y
            }
            try send(a,thermal);try send(b,room)
        }
        try thermal.close();try room.close()
    }
}
