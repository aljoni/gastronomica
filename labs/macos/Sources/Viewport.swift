import MetalKit
import SwiftUI

final class Stage:MTKView, MTKViewDelegate {
    weak var studio:Studio?
    private var lastTime=CACurrentMediaTime()
    private var phase:Float=0
    private var dirty=true
    private var failed=false
    var frames=0, presentations=[Double](),gpu=[Double]()
    func attach(_ model:Studio) {
        studio=model
        device=model.renderer.device
        colorPixelFormat=KitchenRenderer.format
        colorspace=CGColorSpace(name:CGColorSpace.sRGB)
        preferredFramesPerSecond=60
        autoResizeDrawable=false
        delegate=self
        model.stage=self
    }
    func invalidateScene() {dirty=true}
    func mtkView(_ view:MTKView,drawableSizeWillChange size:CGSize) {dirty=true}
    override func layout(){super.layout();dirty=true}
    override func viewDidChangeBackingProperties(){super.viewDidChangeBackingProperties();dirty=true}
    func draw(in view:MTKView) {
        guard !failed,let model=studio,bounds.width>8,bounds.height>8 else {return}
        // A request for 60 on a 200 Hz display can quantise down to 50.
        // Prefer a small multiple-of-refresh interval on high-rate panels.
        let rate=(window?.screen?.maximumFramesPerSecond ?? 60)>120 ? 80:60
        if preferredFramesPerSecond != rate { preferredFramesPerSecond=rate }
        let now=CACurrentMediaTime()
        let delta=Float(min(0.1,now-lastTime))
        lastTime=now
        if model.playing { phase+=delta*Float(pow(model.speed,0.19)) }
        guard model.playing || dirty else {return}
        var v=model.view
        v.phase=phase
        let q=v.quality
        let scale=min((window?.backingScaleFactor ?? 1)*CGFloat(KitchenRenderer.scale[q]),
                      CGFloat(KitchenRenderer.maxWidth[q])/bounds.width)
        let size=CGSize(width:(bounds.width*scale).rounded(),height:(bounds.height*scale).rounded())
        if drawableSize != size {drawableSize=size}
        guard let drawable=currentDrawable else {return}
        dirty=false
        do {
            if model.gallery {
                drawable.addPresentedHandler { [weak self] d in
                    let time=d.presentedTime
                    DispatchQueue.main.async {if time>0 {self?.presentations.append(time)}}
                }
            }
            let completion:((Double)->Void)?=model.gallery ? { [weak self] ms in
                DispatchQueue.main.async { self?.gpu.append(ms) }
            }:nil
            _=try model.renderer.encode(drawable.texture,model.s,v,drawable:drawable,callback:completion)
            frames+=1
        } catch {failed=true; model.pause(); model.error=error.localizedDescription}
    }
    // Position deltas also work for input devices that report zero raw motion.
    private var lastDrag:NSPoint?
    override func mouseDown(with event:NSEvent) {
        lastDrag=event.locationInWindow
        if event.clickCount==2 {if let studio {studio.view.orbit=studio.homeView}}
    }
    override func mouseDragged(with event:NSEvent) {
        let p=event.locationInWindow
        if let start=lastDrag {
            studio?.view.orbit.drag(V2(Float(p.x-start.x),Float(start.y-p.y)))
        }
        lastDrag=p
    }
    override func mouseUp(with event:NSEvent) {lastDrag=nil}
    override func magnify(with event:NSEvent){studio?.view.orbit.zoom(Float(event.magnification))}
    override func scrollWheel(with event:NSEvent){
        studio?.view.orbit.zoom(Float(event.scrollingDeltaY)*(event.hasPreciseScrollingDeltas ? 0.005:0.07))
    }
}
struct MetalStation:NSViewRepresentable {
    @ObservedObject var m:Studio
    func makeNSView(context:Context)->Stage {
        let v=Stage(frame:.zero)
        v.attach(m)
        return v
    }
    func updateNSView(_ v:Stage,context:Context) {v.invalidateScene()}
}
