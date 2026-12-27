import Foundation
import AVFoundation
import AppKit

/// Decode at exact musical edit points with the system media stack.
@main enum PlayerCheck {
    static func main() async throws {
        let args=CommandLine.arguments
        let url=URL(fileURLWithPath:args[1])
        let out=URL(fileURLWithPath:args[2],isDirectory:true)
        try FileManager.default.createDirectory(at:out,withIntermediateDirectories:true)
        let asset=AVURLAsset(url:url,options:[AVURLAssetPreferPreciseDurationAndTimingKey:true])
        let playable=try await asset.load(.isPlayable)
        let duration=try await asset.load(.duration)
        let tracks=try await asset.loadTracks(withMediaType:.video)
        let size=try await tracks[0].load(.naturalSize)
        let fps=try await tracks[0].load(.nominalFrameRate)
        print(url.lastPathComponent,playable,duration.seconds,size,fps)
        precondition(playable && size.width==3840 && size.height==2160 && fps==60 && abs(duration.seconds-204.8)<0.001)
        let image=AVAssetImageGenerator(asset:asset)
        image.requestedTimeToleranceBefore = .zero
        image.requestedTimeToleranceAfter = .zero
        let indices=[0,14,319,611,612,829,1300,1568,1804,2039,2040,2290,2697,2698,2789,3230,3640,4028,4029,4162,4381,4719,4777,5105,5106,5288,5555,5693,5904,6100,6117,6118,6444,6812,6813,6958,7340,7776,8047,8348,8587,8884,9240,9365,9589,9590,9770,9939,9940,10082,10131,10201,10445,10641,10808,10964,10965,11129,11326,11651,11732,12013,12202,12287]
        for f in indices {
            let t=CMTime(value:CMTimeValue(f),timescale:60)
            let result=try await image.image(at:t)
            precondition(abs(result.actualTime.seconds-t.seconds)<0.0001 && result.image.width==3840)
            try autoreleasepool{
                let small=CGContext(data:nil,width:960,height:540,bitsPerComponent:8,bytesPerRow:0,space:CGColorSpace(name:CGColorSpace.sRGB)!,bitmapInfo:CGImageAlphaInfo.noneSkipLast.rawValue)!
                small.interpolationQuality = .high
                small.draw(result.image,in:CGRect(x:0,y:0,width:960,height:540))
                let rep=NSBitmapImageRep(cgImage:small.makeImage()!)
                let data=rep.representation(using:.jpeg,properties:[.compressionFactor:0.94])!
                try data.write(to:out.appendingPathComponent(String(format:"%05d.jpg",f)))
            }
        }
        print("AVFoundation verified \(indices.count) exact presentation times, including first and last frames.")
    }
}
