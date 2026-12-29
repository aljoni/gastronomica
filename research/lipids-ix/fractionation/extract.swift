// Optional, macOS only. The input stays outside the checkout.
import PDFKit
let document = PDFDocument(url: URL(fileURLWithPath:CommandLine.arguments[1]))!
for n in 0..<document.pageCount { print(document.page(at:n)!.string!) }
