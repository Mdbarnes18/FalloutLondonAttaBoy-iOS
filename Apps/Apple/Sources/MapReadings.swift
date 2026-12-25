import Foundation
import CoreGraphics

struct MapPlayer {
    let x: Double
    let y: Double
    let rotation: Double?
}

/// The local bitmap carries its own axes. Before it arrives the game also
/// supplies a live local frame, which is useful for a coordinate grid.
struct LocalFrame {
    let nw: SIMD2<Double>
    let ne: SIMD2<Double>
    let sw: SIMD2<Double>

    init(nw: SIMD2<Double>, ne: SIMD2<Double>, sw: SIMD2<Double>) {
        self.nw = nw
        self.ne = ne
        self.sw = sw
    }

    init(_ tile: PipboyLocalMapUpdate) {
        self.init(nw: SIMD2<Double>(tile.northWest), ne: SIMD2<Double>(tile.northEast), sw: SIMD2<Double>(tile.southWest))
    }

    var aspect: CGFloat {
        let e = ne - nw, s = sw - nw
        return CGFloat(hypot(e.x, e.y) / hypot(s.x, s.y))
    }

    func project(_ x: Double, _ y: Double) -> CGPoint? {
        let e = ne - nw, s = sw - nw, d = SIMD2(x, y) - nw
        let det = e.x * s.y - e.y * s.x
        guard det.isFinite, abs(det) > 1e-6 else { return nil }
        let u = (d.x * s.y - d.y * s.x) / det
        let v = (e.x * d.y - e.y * d.x) / det
        guard (0.0...1.0).contains(u), (0.0...1.0).contains(v) else { return nil }
        return CGPoint(x: u, y: v)
    }
}

enum MapPinKind: String {
    case place = "DISCOVERED", nearby = "VISIBLE", cleared = "CLEARED"
    case quest = "OBJECTIVE", door = "DOOR", custom = "CUSTOM"
}

struct LiveMapLocation: Identifiable {
    let id: UInt32
    let name: String
    let x: Double
    let y: Double
    let kind: MapPinKind
    let discovered: Bool
}

struct MapReadings {
    var name = ""
    var cell = ""
    var revision = 0
    var phase = MapPhase.ready
    var worldPlayer: MapPlayer?
    var localPlayer: MapPlayer?
    var grid: LocalFrame?
    var worldPins: [LiveMapLocation] = []
    var localPins: [LiveMapLocation] = []

    init() {}

    init(_ db: PipboyDatabase) {
        func number(_ value: PipboyValue?) -> Double? {
            switch value {
            case .float32(let n) where n.isFinite && abs(n) < 1e12: return Double(n)
            case .int32(let n): return Double(n)
            case .uint32(let n): return Double(n)
            case .int8(let n): return Double(n)
            case .uint8(let n): return Double(n)
            default: return nil
            }
        }
        func text(_ value: PipboyValue?) -> String {
            if case .string(let s) = value { return s.trimmingCharacters(in: .whitespacesAndNewlines) }
            return ""
        }
        func flag(_ id: UInt32, _ key: String) -> Bool? {
            let value = db.objectValue(atNode: id, key: key)
            if case .bool(let b) = value { return b }
            return number(value).map { $0 != 0 }
        }
        func player(_ layer: String) -> MapPlayer? {
            let path = "map.\(layer).player."
            guard let x = number(db.value(at: path + "x")),
                  let y = number(db.value(at: path + "y")) else { return nil }
            return MapPlayer(x: x, y: y, rotation: number(db.value(at: path + "rotation")))
        }
        func corner(_ code: String) -> SIMD2<Double>? {
            let path = "map.local.extents." + code
            guard let x = number(db.value(at: path + "x")), let y = number(db.value(at: path + "y")) else { return nil }
            return SIMD2(x, y)
        }
        func pins(_ path: String, _ kind: MapPinKind) -> [LiveMapLocation] {
            guard let root = db.nodeID(at: path) else { return [] }
            let children = (db.arrayChildren(at: root) ?? []) + db.objectChildren(atNode: root).values.sorted()
            let ids = kind == .custom ? [root] : children
            return ids.compactMap { id in
                let visible = flag(id, "visible")
                let discovered = kind == .place && flag(id, "discovered") == true
                if kind == .quest {
                    if visible == false { return nil }
                } else if !discovered && visible != true { return nil }
                guard let x = number(db.objectValue(atNode: id, key: "x")),
                      let y = number(db.objectValue(atNode: id, key: "y")) else { return nil }
                var style = kind
                if kind == .place {
                    if !discovered { style = .nearby }
                    else if flag(id, "clearedstatus") == true { style = .cleared }
                }
                let title = text(db.objectValue(atNode: id, key: "name"))
                let fallback = kind == .custom ? "Custom marker" : "\(style.rawValue) \(id)"
                return LiveMapLocation(id: id, name: title.isEmpty ? fallback : title, x: x, y: y,
                                       kind: style, discovered: discovered)
            }
        }
        func layer(_ local: Bool) -> [LiveMapLocation] {
            let path = local ? "map.local." : "map.world."
            let list = pins(path + (local ? "doors" : "locations"), local ? .door : .place)
                + pins(path + "quests", .quest) + pins(path + "custom", .custom)
            var seen = Set<UInt32>()
            return list.filter { seen.insert($0.id).inserted }
        }
        name = db.mapContext.character
        cell = db.mapContext.cell
        revision = db.mapRevision
        phase = db.mapContext.phase
        worldPlayer = player("world")
        localPlayer = player("local")
        worldPins = layer(false)
        localPins = layer(true)
        if let nw = corner("nw"), let ne = corner("ne"), let sw = corner("sw") {
            let axes = LocalFrame(nw: nw, ne: ne, sw: sw)
            if axes.project(nw.x, nw.y) != nil { grid = axes }
        }
    }
}
