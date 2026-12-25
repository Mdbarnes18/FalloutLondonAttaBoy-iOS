import SwiftUI

/// Symbols are drawn above the texture, in screen points, so zooming the map
/// never shrinks the player or the tap area of a location.
struct MapPinSymbol: View {
    let kind: MapPinKind
    var selected = false
    var overlappingPlayer = false
    var body: some View {
        let ink = selected ? PipTheme.danger : PipTheme.amber
        ZStack {
            switch kind {
            case .quest:
                let side: CGFloat = overlappingPlayer ? 32 : 14
                RoundedRectangle(cornerRadius: 1)
                    .stroke(PipTheme.background, lineWidth: 5)
                    .overlay(RoundedRectangle(cornerRadius: 1).stroke(selected ? ink : PipTheme.pale, lineWidth: 2))
                    .frame(width: side, height: side).rotationEffect(.degrees(45))
            case .custom:
                let side: CGFloat = overlappingPlayer ? 36 : 16
                Circle().stroke(PipTheme.background, lineWidth: 4)
                    .overlay(Circle().stroke(ink, style: StrokeStyle(lineWidth: 2, dash: [4, 3])))
                    .frame(width: side, height: side)
            case .door:
                RoundedRectangle(cornerRadius: 1).fill(PipTheme.background)
                    .overlay(RoundedRectangle(cornerRadius: 1).stroke(ink, lineWidth: 2))
                    .frame(width: 12, height: 16)
                Circle().fill(ink).frame(width: 3, height: 3).offset(x: 2)
            case .place, .cleared, .nearby:
                Circle().fill(PipTheme.background).frame(width: 16, height: 16)
                Circle().stroke(ink, lineWidth: 2).frame(width: 10, height: 10)
                if kind == .place { Circle().fill(ink).frame(width: 7, height: 7) }
                if kind == .cleared {
                    Text("✓").bold().font(.system(size: 11)).foregroundStyle(PipTheme.pale)
                }
            }
            if selected { Circle().stroke(PipTheme.danger, lineWidth: 2).frame(width: 26, height: 26) }
        }
    }
}

struct PlayerBeacon: View {
    let rotation: Double?
    var body: some View {
        ZStack {
            Circle().fill(PipTheme.background).frame(width: 31, height: 31)
            Circle().fill(PipTheme.amber).frame(width: 25, height: 25)
            Circle().fill(PipTheme.background).frame(width: 7, height: 7).offset(y: -4)
            Capsule().fill(PipTheme.background).frame(width: 14, height: 7).offset(y: 4.5)
            if let rotation {
                Path { p in
                    p.move(to: CGPoint(x: 7, y: 0))
                    p.addLine(to: CGPoint(x: 14, y: 10))
                    p.addLine(to: CGPoint(x: 0, y: 10))
                    p.closeSubpath()
                }.fill(PipTheme.pale).frame(width: 14, height: 10)
                    .offset(y: -18).rotationEffect(.degrees(rotation))
            }
        }
        .accessibilityElement(children: .ignore).accessibilityLabel("You")
        .allowsHitTesting(false)
    }
}

struct CoordinateGrid: View {
    var body: some View {
        Canvas { context, size in
            for i in 0...12 {
                var lines = Path()
                let x = CGFloat(i) * size.width / 12, y = CGFloat(i) * size.height / 12
                lines.move(to: CGPoint(x: x, y: 0))
                lines.addLine(to: CGPoint(x: x, y: size.height))
                lines.move(to: CGPoint(x: 0, y: y))
                lines.addLine(to: CGPoint(x: size.width, y: y))
                context.stroke(lines, with: .color(PipTheme.amber.opacity(i == 6 ? 0.32 : 0.14)), lineWidth: 1)
            }
        }
    }
}
