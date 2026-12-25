// Read a simulator screenshot on the runner. The app must have drawn its
// header, tab bar and page before we accept the capture as test evidence.
import Foundation
import CoreGraphics
import ImageIO

let arguments = CommandLine.arguments
guard arguments.count == 3 else { exit(2) }
let url = URL(fileURLWithPath: arguments[1]) as CFURL
guard let source = CGImageSourceCreateWithURL(url, nil),
      let screen = CGImageSourceCreateImageAtIndex(source, 0, nil),
      let context = CGContext(data: nil, width: screen.width, height: screen.height,
                              bitsPerComponent: 8, bytesPerRow: screen.width * 4,
                              space: CGColorSpaceCreateDeviceRGB(),
                              bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue | CGBitmapInfo.byteOrder32Big.rawValue),
      let bytes = context.data?.assumingMemoryBound(to: UInt8.self) else { exit(2) }
context.draw(screen, in: CGRect(x: 0, y: 0, width: CGFloat(screen.width), height: CGFloat(screen.height)))
context.flush()

// Sample a fixed grid so devices at different resolutions use the same test.
// Requiring amber controls at both ends rejects the centered boot logo.
var top = 0, bottom = 0, content = 0, streets = 0
for row in 0..<128 {
    for column in 0..<128 {
        let offset = 4 * ((row * screen.height / 128) * screen.width + column * screen.width / 128)
        let r = Int(bytes[offset]), g = Int(bytes[offset + 1]), b = Int(bytes[offset + 2])
        let amber = r > 155 && g > 75 && g < 230 && b < 150 && r > b + 65
        if row < 30 && amber { top += 1 }
        if row > 97 && amber { bottom += 1 }
        if row > 32 && row < 95 {
            if amber { content += 1 }
            let low = min(r, g, b)
            if low > 18 && max(r, g, b) - low < 26 { streets += 1 }
        }
    }
}
print("Screen \(arguments[2]) · header/tab bar \(top)/\(bottom) · page \(content) · greyscale \(streets)")
guard top >= 12, bottom >= 12, content >= 20 else { exit(1) }
// The London sample opens the greyscale texture. A loading label, missing
// texture or accidental second STAT screenshot must not count as a map.
if arguments[2] == "map" && streets < 1000 { exit(1) }
