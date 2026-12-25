import Foundation

enum MapPhase: Equatable {
    case ready, loading, dead

    var message: String? {
        switch self {
        case .ready: return nil
        case .loading: return "Loading area…"
        case .dead: return "Waiting for respawn…"
        }
    }
}

/// Track packet boundaries, not render frames. A reload can start and finish
/// between two display updates without ever changing the name of the room.
struct MapContext: Equatable {
    var cell = ""
    var worldspace = ""
    var character = ""
    var localID: UInt32?
    var phase = MapPhase.ready

    init() {}
    init(_ db: PipboyDatabase) {
        func text(_ path: String) -> String {
            db.value(path, as: String.self)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        }
        func number(_ path: String) -> Double? {
            switch db.value(at: path) {
            case .bool(let v): return v ? 1 : 0
            case .int8(let v): return Double(v)
            case .uint8(let v): return Double(v)
            case .int32(let v): return Double(v)
            case .uint32(let v): return Double(v)
            case .float32(let v): return Double(v)
            default: return nil
            }
        }
        func flag(_ key: String) -> Bool { (number("status." + key) ?? 0) != 0 }
        cell = text("map.currcell")
        worldspace = text("map.currworldspace")
        character = text("playerinfo.playername")
        localID = db.nodeID(at: "map.local")
        let zeroHealth = (number("playerinfo.maxhp") ?? 0) > 0 && (number("playerinfo.currhp") ?? 1) <= 0
        if flag("isplayerdead") || zeroHealth { phase = .dead }
        else if flag("isloading") || flag("isdataunavailable") { phase = .loading }
    }
}

struct LocalMapRequest: Equatable {
    let revision: Int
    let retry: Int

    /// Only a visible, live local view should request a missing map.
    static func pending(local: Bool, live: Bool, map: MapReadings, hasTile: Bool, retry: Int) -> Self? {
        guard local, live, map.phase == .ready, !hasTile else { return nil }
        return Self(revision: map.revision, retry: retry)
    }

    // Let the position and the new cell settle first. A missing image must
    // never turn into an unbounded stream of requests during a loading screen.
    static let delaysMS: [UInt64] = [300, 1800, 4000]
}
