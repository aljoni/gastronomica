import Foundation
import AVFoundation
import CoreVideo
// A local offscreen player, with sound suppressed on this AVPlayer instance only.
// AVAssetReader and FFmpeg separately decode the audio at original level.
@main struct NativeRun {
    @MainActor static func main() async throws {
        let file=URL(fileURLWithPath:CommandLine.arguments[1])
        let duration=Double(CommandLine.arguments[2])!
        let item=AVPlayerItem(url:file)
        let output=AVPlayerItemVideoOutput(pixelBufferAttributes:nil)
        item.add(output)
        let player=AVPlayer(playerItem:item)
        player.isMuted=true
        player.actionAtItemEnd = .pause
        let start=Date()
        var last = -1.0, firstPixel = -1.0, lastPixel = -1.0
        var bins=Set<Int>(), count=0, next=0, waits=0
        player.play()
        while Date().timeIntervalSince(start)<duration+48 {
            try await Task.sleep(nanoseconds:83_000_000)
            if item.status == .failed || player.status == .failed {
                throw item.error ?? player.error ?? NSError(domain:"playback",code:1)
            }
            let time=player.currentTime(), t=time.seconds
            if !t.isFinite {continue}
            guard t >= last - 0.01 else {throw NSError(domain:"backwards-clock",code:2)}
            if player.timeControlStatus == .waitingToPlayAtSpecifiedRate && t>0 && t<duration-0.03 {waits+=1}
            last=t
            if output.hasNewPixelBuffer(forItemTime:time) {
                var actual=CMTime.invalid
                if let image=output.copyPixelBuffer(forItemTime:time,itemTimeForDisplay:&actual) {
                    guard CVPixelBufferGetWidth(image)==3840 && CVPixelBufferGetHeight(image)==2160 else {
                        throw NSError(domain:"unexpected-size",code:3)
                    }
                    if count==0{firstPixel=actual.seconds}
                    count+=1;lastPixel=actual.seconds;bins.insert(Int(actual.seconds))
                }
            }
            if t>=Double(next) {
                print(String(format:"%.3f s  %d sampled UHD buffers",t,count))
                fflush(stdout)
                next+=15
            }
            if t>duration-0.001 && player.rate==0 {break}
        }
        let passed=last>duration-0.001 && item.status == .readyToPlay && firstPixel>=0 && firstPixel<1 && lastPixel>=duration-1 && bins.count>=Int(duration)-1
        print(file.lastPathComponent,passed ? "PASS":"FAIL","normal-speed muted AVPlayer, video output sampled")
        print("Start and end of sampled images",firstPixel,lastPixel,"end time",last,"seconds represented",bins.count,"of",Int(duration))
        print("Elapsed seconds",Date().timeIntervalSince(start),"waiting-state observations during playback",waits)
        player.pause()
        if !passed {exit(1)}
    }
}
