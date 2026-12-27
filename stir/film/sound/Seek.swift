import Foundation
import AVFoundation
import CoreGraphics
import ImageIO
import UniformTypeIdentifiers

// A read-only AVFoundation check for the 60 fps stirring studies, adapted from Fire and Ice.
// The PCM reader runs to EOF, independent of the sparse exact-time video seeks.
struct Failure: LocalizedError {
    let errorDescription: String?
    init(_ description: String) { errorDescription = description }
}
func require(_ condition: Bool, _ description: String) throws {
    if !condition { throw Failure(description) }
}
func ticks(_ t: CMTime, _ scale: Int32) throws -> Int64 {
    try require(t.isNumeric, "Invalid media timestamp")
    return CMTimeConvertScale(t, timescale: scale, method: .roundHalfAwayFromZero).value
}
func fourCC(_ tag: FourCharCode) -> String {
    String(decoding: [24,16,8,0].map{ UInt8(truncatingIfNeeded: tag >> $0) }, as: UTF8.self)
}
struct Level {
    var count = 0
    var left2 = 0.0, right2 = 0.0, diff2 = 0.0, peakL = 0.0, peakR = 0.0
    var atRail = 0
    mutating func add(_ l: Double, _ r: Double) {
        count += 1
        left2 += l*l
        right2 += r*r
        diff2 += (l-r)*(l-r)
        peakL = max(peakL, abs(l))
        peakR = max(peakR, abs(r))
        if abs(l) >= 1 || abs(r) >= 1 { atRail += 1 }
    }
    var rmsL: Double { sqrt(left2 / Double(count)) }
    var rmsR: Double { sqrt(right2 / Double(count)) }
    var diff: Double { sqrt(diff2 / Double(count)) }
    var values: [String: Any] {
        ["frames":count, "rmsL":rmsL, "rmsR":rmsR, "rmsLminusR":diff, "peakL":peakL,
         "peakR":peakR, "framesAtOrAboveFullScale":atRail]
    }
}

let rate = 48000
struct Inspection {
    let count:Int
    let samples:[(Int,String)]
    init(_ edit:String) throws {
        let lines=try String(contentsOfFile:edit, encoding:.utf8).split(whereSeparator:\.isNewline)
        let rows=lines.dropFirst()
        let n=rows.count
        try require(n>=180,"Expected at least 180 frames")
        var marks=[0:"opening-black", 30:"opening-fade", 60:"opening",
                   n-61:"closing", n-31:"closing-fade", n-1:"closing-black"]
        var blade:Int?, distance=Double.infinity
        for (i,line) in rows.enumerated() {
            let f=line.split(separator:",",omittingEmptySubsequences:false)
            guard f.count>=6, let frame=Int(f[0]), frame==i,
                  let start=Int(f[2]), let end=Int(f[3]), start<=i, end>i, end<=n,
                  let tick=Double(f[5]),tick.isFinite
            else { throw Failure("Unexpected edit at frame \(i)") }
            if i==(start+end)/2 || i==start && i>0 {marks[i]=String(f[1])}
            // The main study strokes begin every 4 s or 24 s from t=4 s.
            // Add a sample near the middle of one such stroke, when visible.
            if ["pulse","pair","often"].contains(f[4]) && tick>4 {
                let period:Double=f[4]=="pulse" ? 24:4
                let delta=abs((tick-4).truncatingRemainder(dividingBy:period)-1)
                if delta<0.55 && delta<distance { blade=i;distance=delta }
            }
        }
        if let blade=blade {marks[blade]="stroke-review"}
        count=n
        samples=marks.keys.sorted().map{($0,marks[$0]!)}
    }
}
func audioAudit(_ asset: AVAsset, _ track: AVAssetTrack, _ folder: URL, _ total:Int) throws -> [String: Any] {
    let reader = try AVAssetReader(asset:asset)
    let settings:[String: Any] = [
        AVFormatIDKey:kAudioFormatLinearPCM,
        AVLinearPCMIsFloatKey:true, AVLinearPCMBitDepthKey:32, AVLinearPCMIsBigEndianKey:false,
        AVLinearPCMIsNonInterleaved:false
    ]
    let out = AVAssetReaderTrackOutput(track:track,outputSettings:settings)
    out.alwaysCopiesSampleData = false
    try require(reader.canAdd(out),"Audio track cannot be decoded to PCM")
    reader.add(out)
    try require(reader.startReading(),"Cannot start PCM read: \(String(describing:reader.error))")
    var buffers = 0, maxJump = 0, seen = 0
    var level = Level(), first = Level(), last = Level()
    var windows = Array(repeating:Level(),count:(total+rate-1)/rate)
    var pcm = [Float]()
    while let block = out.copyNextSampleBuffer() {
        try autoreleasepool {
            let count = CMSampleBufferGetNumSamples(block)
            guard count > 0 else { return }
            guard let format = CMSampleBufferGetFormatDescription(block),
                  let desc = CMAudioFormatDescriptionGetStreamBasicDescription(format)?.pointee,
                  let bytes = CMSampleBufferGetDataBuffer(block)
            else { throw Failure("Missing decoded PCM metadata or payload") }
            try require(desc.mFormatID == kAudioFormatLinearPCM && desc.mSampleRate == 48000 &&
                        desc.mChannelsPerFrame == 2 && desc.mBytesPerFrame == 8 &&
                        desc.mFormatFlags & kAudioFormatFlagIsFloat != 0 &&
                        desc.mFormatFlags & kAudioFormatFlagIsNonInterleaved == 0,
                        "Expected interleaved stereo 48 kHz float32 PCM")
            let start = Int(try ticks(CMSampleBufferGetPresentationTimeStamp(block),48000))
            maxJump = max(maxJump,abs(start-seen))
            try require(abs(start-seen) <= 1, "Audio PTS discontinuity at frame \(seen), got \(start)")
            let length = count * 8
            try require(CMBlockBufferGetDataLength(bytes) == length,"Unexpected PCM payload length")
            try require(seen+count <= total, "Audio exceeds expected duration at sample \(seen), packet length \(count)")
            if pcm.count < count*2 { pcm = Array(repeating:0,count:count*2) }
            let code = pcm.withUnsafeMutableBytes {
                CMBlockBufferCopyDataBytes(bytes, atOffset:0, dataLength:length, destination:$0.baseAddress!)
            }
            try require(code==noErr, "PCM copy error \(code)")
            for j in 0..<count {
                let l = Double(pcm[2*j]), r = Double(pcm[2*j+1])
                if !l.isFinite || !r.isFinite { throw Failure("Invalid PCM sample at \(seen+j)") }
                level.add(l,r)
                windows[(seen+j)/rate].add(l,r)
                if seen+j < rate/10 { first.add(l,r) }
                if seen+j >= total-rate/10 { last.add(l,r) }
            }
            buffers += 1
            seen += count
        }
    }
    try require(reader.status == .completed, "Audio reader failed: \(String(describing:reader.error))")
    try require(seen == total, "Received \(seen) PCM frames, expected \(total)")
    try require(level.rmsL>0 && level.rmsR>0 && level.atRail==0,"Silent channel or clipped audio")
    let rows = windows.enumerated().map { s, w in
        "\(s),\(w.count),\(w.rmsL),\(w.rmsR),\(w.diff),\(w.peakL),\(w.peakR),\(w.atRail)"
    }
    let table = "second,sampleFrames,rmsL,rmsR,rmsLminusR,peakL,peakR,framesAtOrAboveFullScale\n"+rows.joined(separator:"\n")+"\n"
    try Data(table.utf8).write(to:folder.appendingPathComponent("levels.csv"),options:.withoutOverwriting)
    print("Audio \(seen) stereo frames, \(buffers) PCM buffers, max PTS offset \(maxJump) sample frames, sample peaks \(level.peakL), \(level.peakR), at rail \(level.atRail)")
    return ["buffers":buffers, "maxPTSOffsetSamples":maxJump, "sampleRateHz":rate, "channels":2,
        "decoded":level.values,"first100ms":first.values,"last100ms":last.values,
        "silentSeconds":windows.indices.filter{windows[$0].peakL==0 && windows[$0].peakR==0},
        "levels":"Linear amplitudes. Sample peaks only. No true-peak or loudness claim."]
}
func saveFrame(_ image: CGImage, _ path: URL) throws -> Double {
    try require(image.width==3840 && image.height==2160,"Unexpected frame dimensions")
    guard let space = CGColorSpace(name:CGColorSpace.sRGB),
          let ctx = CGContext(data:nil, width:960,height:540,bitsPerComponent:8,bytesPerRow:3840,space:space,
                              bitmapInfo:CGImageAlphaInfo.noneSkipLast.rawValue | CGBitmapInfo.byteOrder32Big.rawValue)
    else { throw Failure("Missing RGB drawing surface") }
    ctx.interpolationQuality = .high
    ctx.draw(image,in:CGRect(x:0,y:0,width:960,height:540))
    guard let thumb = ctx.makeImage(), let data = ctx.data?.assumingMemoryBound(to:UInt8.self),
          let jpeg = CGImageDestinationCreateWithURL(path as CFURL, UTType.jpeg.identifier as CFString, 1,nil)
    else { throw Failure("Cannot create JPEG") }
    CGImageDestinationAddImage(jpeg,thumb,[kCGImageDestinationLossyCompressionQuality:0.94] as CFDictionary)
    try require(CGImageDestinationFinalize(jpeg),"JPEG write failed")
    var luma = 0.0
    for i in stride(from:0,to:960*540*4,by:4) {
        luma += 0.2126*Double(data[i]) + 0.7152*Double(data[i+1]) + 0.0722*Double(data[i+2])
    }
    return luma / (960.0*540*255)
}
func seekAudit(_ asset: AVAsset, _ folder: URL, _ edit:Inspection) async throws -> [String:Any] {
    let samples=edit.samples
    let generator = AVAssetImageGenerator(asset:asset)
    generator.requestedTimeToleranceBefore = .zero
    generator.requestedTimeToleranceAfter = .zero
    var table = "frame,cue,actualSeconds,meanEncodedRGBLuma,jpeg\n"
    var y:[Int:Double] = [:]
    for (frame,cue) in samples {
        let t = CMTime(value:Int64(frame),timescale:60)
        let result = try await generator.image(at:t)
        try require(CMTimeCompare(result.actualTime,t)==0, "Wrong time for video frame \(frame)")
        let name = String(format:"%05d.jpg",frame)
        let value = try autoreleasepool { try saveFrame(result.image,folder.appendingPathComponent(name)) }
        y[frame] = value
        table += "\(frame),\(cue),\(result.actualTime.seconds),\(value),\(name)\n"
    }
    try Data(table.utf8).write(to:folder.appendingPathComponent("seeks.csv"),options:.withoutOverwriting)
    let end=edit.count-1
    try require(y[0]! < 0.02 && y[end]! < 0.02, "Fades do not reach near black")
    try require(y[60]! > y[0]!+0.01 && y[end-60]! > y[end]!+0.01,"Inspect fade samples")
    print("Video \(samples.count) exact UHD seeks across the shot list and fades")
    return ["exactVideoSeeks":samples.count,"nearBlackEndpoints":true,"sampledFadeDirectionsPass":true,
        "sampling":"Exact source PTS. JPEGs and relative brightness from 960 × 540 sRGB previews. No full video decode implied."]
}
func audit(_ file:URL, output:URL, edit:Inspection) async throws {
    let total=edit.count*800
    let asset = AVURLAsset(url:file,options:[AVURLAssetPreferPreciseDurationAndTimingKey:true])
    let (playable,duration) = try await asset.load(.isPlayable,.duration)
    let video = try await asset.loadTracks(withMediaType:.video)
    let audio = try await asset.loadTracks(withMediaType:.audio)
    try require(playable && video.count==1 && audio.count==1,"Expected one playable video and one audio track")
    let (size,fps,vr,vd) = try await video[0].load(.naturalSize,.nominalFrameRate,.timeRange,.formatDescriptions)
    let (ar,ad) = try await audio[0].load(.timeRange,.formatDescriptions)
    try require(size.width==3840 && size.height==2160 && fps==60,"Expected UHD at 60 fps")
    for (name,start,end) in [("movie",CMTime.zero,duration),("audio",ar.start,ar.end),("video",vr.start,vr.end)] {
        let s = try ticks(start,48000), e = try ticks(end,48000)
        try require(s==0 && e==total,"Invalid \(name) timing, \(s) to \(e) at 48 kHz")
    }
    guard let v = vd.first, let a = ad.first else { throw Failure("Missing format descriptions") }
    let vtag = fourCC(CMFormatDescriptionGetMediaSubType(v))
    let atag = fourCC(CMFormatDescriptionGetMediaSubType(a))
    print("\(file.lastPathComponent) \(vtag)/\(atag) \(duration.seconds)s \(Int(size.width)) × \(Int(size.height)) \(fps) fps")
    let folder = output.appendingPathComponent(file.lastPathComponent, isDirectory:true)
    try FileManager.default.createDirectory(at:folder,withIntermediateDirectories:false)
    let sound = try audioAudit(asset,audio[0],folder,total)
    let checks = try await seekAudit(asset,folder,edit)
    let report:[String:Any] = ["movie":file.lastPathComponent,"durationSeconds":duration.seconds,
        "videoCodec":vtag, "audioCodec":atag,"width":size.width,"height":size.height,"fps":fps,
        "playable":playable,"pcmAudit":sound,"imageAudit":checks]
    let json = try JSONSerialization.data(withJSONObject:report,options:[.prettyPrinted,.sortedKeys,.withoutEscapingSlashes])
    try json.write(to:folder.appendingPathComponent("summary.json"),options:.withoutOverwriting)
    print("PASS \(file.lastPathComponent)")
}
@main enum NativeQA {
    static func main() async {
        do {
            let args=CommandLine.arguments
            try require(args.count>=4,"Usage: seek EDIT.csv FRESH_OUTPUT_FOLDER INPUT_MOVIE [INPUT_MOVIE ...]")
            let edit=try Inspection(args[1])
            let dir=URL(fileURLWithPath:args[2],isDirectory:true)
            try require(!FileManager.default.fileExists(atPath:dir.path),"Choose a fresh output folder")
            try FileManager.default.createDirectory(at:dir,withIntermediateDirectories:true)
            for name in args.dropFirst(3) {
                try await audit(URL(fileURLWithPath:name),output:dir,edit:edit)
            }
        } catch {
            FileHandle.standardError.write(Data(("FAIL "+error.localizedDescription+"\n").utf8))
            exit(1)
        }
    }
}
