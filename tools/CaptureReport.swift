// Local documentation capture of the actual interactive reports. No user browser session.
import AppKit
import WebKit

guard CommandLine.arguments.count == 4 else {
    fatalError("Usage: swift tools/CaptureReport.swift strip|history INPUT.html OUTPUT.png")
}
let app = NSApplication.shared
let strip = CommandLine.arguments[1] == "strip"
let input = URL(fileURLWithPath:CommandLine.arguments[2])
let output = URL(fileURLWithPath:CommandLine.arguments[3])

final class Capture: NSObject, WKNavigationDelegate {
    func webView(_ page: WKWebView, didFinish navigation: WKNavigation!) {
        // Use the report's own controls to check data binding before capturing the default.
        let exercise = strip ? """
        (() => {
          document.querySelector('[data-go="120"]').click()
          if(document.querySelector("#lift").textContent !== '1.45 mm') return false
          document.querySelector('[data-go="121"]').click()
          document.querySelector('.panel').scrollIntoView()
          return document.querySelector("#lift").textContent === '7.62 mm'
            && document.querySelector("#plot").querySelectorAll("circle").length === 12
        })()
        """ : """
        (() => {
          document.querySelectorAll('nav button')[1].click()
          document.querySelectorAll('nav button')[0].click()
          return document.querySelector('#plot').children.length > 1
            && document.querySelector('#readings').innerText.length > 0
        })()
        """
        page.evaluateJavaScript(exercise) { ok, error in
            guard ok as? Bool == true else { fatalError("Check failed: \(String(describing:error))") }
            DispatchQueue.main.asyncAfter(deadline:.now()+0.5) {
                page.takeSnapshot(with:nil) { img,error in
                    guard let bytes=img?.tiffRepresentation,
                          let png=NSBitmapImageRep(data:bytes)?.representation(using:.png,properties:[:])
                    else { fatalError("Snapshot failed: \(String(describing:error))") }
                    do { try png.write(to:output) } catch { fatalError(error.localizedDescription) }
                    print("Checked controls and captured \(output.lastPathComponent)")
                    exit(0)
                }
            }
        }
    }
}

let delegate = Capture()
let options = WKWebViewConfiguration()
options.websiteDataStore = .nonPersistent()
let page = WKWebView(frame:NSRect(x:0,y:0,width:1120,height:strip ? 950 : 1040),configuration:options)
page.navigationDelegate = delegate
page.loadFileURL(input, allowingReadAccessTo:input)
DispatchQueue.main.asyncAfter(deadline:.now()+35) { exit(3) }
app.run()
