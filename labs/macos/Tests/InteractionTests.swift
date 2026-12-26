import Foundation

@main struct TestClock {
    static func main() {
        var c=TickClock()
        precondition(c.single()==1 && c.poll(70,ready:true)==0)
        c.play(70)
        precondition(c.single()==0 && c.poll(70.125,ready:true)==0)
        precondition(c.poll(70.25,ready:true)==1)
        c.pause()
        precondition(c.poll(100,ready:true)==0 && c.single()==1)
        for fps in [15,30,60,120] {
            for speed in [1,4,12,32] {
                c.pause(); c.speed=Double(speed); c.play(12)
                var n=0
                for frame in 1...10*fps { n+=c.poll(12+Double(frame)/Double(fps),ready:true) }
                precondition(n==10*speed)
            }
        }
        precondition(c.poll(10000,ready:false)==0 && c.poll(10000,ready:true)==4)
        c.pause(); c.play(10050)
        precondition(c.poll(10050,ready:true)==0)
        var config=SampleSetup("steak")
        config.air=37; config.pan=128; config.h=950
        precondition(config.boundary=="heat 128.0 37.0 950.0")
        precondition(config.create.hasSuffix("28.0 8.0 40 128.0 37.0 950.0 moving"))
        print("Scheduler and controls passed. Pause, step, resume, 16 rates, backpressure, sleep and boundary edits.")
    }
}
