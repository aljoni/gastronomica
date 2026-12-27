import Foundation
import AVFoundation
import AppKit

/// Decode at exact edit and experimental action points with the system media stack.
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
        precondition(playable && size.width==3840 && size.height==2160 && fps==60 && abs(duration.seconds-120.0)<0.001)
        let image=AVAssetImageGenerator(asset:asset)
        image.requestedTimeToleranceBefore = .zero
        image.requestedTimeToleranceAfter = .zero
        let indices=[0,228,389,390,529,835,1284,1409,1410,1675,1870,2120,2231,2498,2666,2759,2760,2930,3222,3547,3878,4180,4480,4529,4530,4767,5230,5758,6023,6340,6570,6794,7030,7199]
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
