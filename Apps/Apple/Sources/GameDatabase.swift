import Foundation

final class PipboyDatabase {
    final class Node {
        let id: UInt32
        var value: PipboyValue?
        var objectChildren: [String: UInt32] = [:]
        var arrayChildren: [UInt32] = []

        init(id: UInt32) { self.id = id }
    }

    private(set) var nodes: [UInt32: Node] = [:]
    private(set) var rootID: UInt32 = 0
    private(set) var localMap: PipboyLocalMapUpdate?
    private var eventPaths = [UInt32: String]()

    private(set) var mapContext = MapContext()
    private(set) var mapRevision = 0

    private func checkMapContext() {
        let next = MapContext(self)
        guard next != mapContext else { return }
        mapContext = next
        mapRevision &+= 1
        localMap = nil
    }

    func reset() {
        eventPaths.removeAll()
        nodes.removeAll()
        rootID = 0
        mapContext = MapContext()
        mapRevision &+= 1
        localMap = nil
    }

    func snapshotWriter(to url: URL) -> () -> Void {
        let snapshot = Snapshot(
            nodes: nodes.values.map { SnapshotNode(id: $0.id, value: $0.value.map(SnapshotValue.init), objectChildren: $0.objectChildren, arrayChildren: $0.arrayChildren) },
            localMap: localMap.map { SnapshotMap($0) }
        )
        return { try? JSONEncoder().encode(snapshot).write(to: url, options: .atomic) }
    }

    func restoreSnapshot(_ data: Data) -> Bool {
        guard let snapshot = try? JSONDecoder().decode(Snapshot.self, from: data) else { return false }
        reset()
        for saved in snapshot.nodes {
            let n = node(saved.id)
            n.value = saved.value?.value
            n.objectChildren = saved.objectChildren
            n.arrayChildren = saved.arrayChildren
        }
        checkMapContext()
        localMap = snapshot.localMap?.value
        return nodes[0] != nil
    }

    private struct Snapshot: Codable {
        let nodes: [SnapshotNode]
        let localMap: SnapshotMap?
    }
    private struct SnapshotNode: Codable {
        let id: UInt32
        let value: SnapshotValue?
        let objectChildren: [String: UInt32]
        let arrayChildren: [UInt32]
    }
    private struct SnapshotMap: Codable {
        let width: Int
        let height: Int
        let nw: [Float]
        let ne: [Float]
        let sw: [Float]
        let pixels: Data
        init(_ map: PipboyLocalMapUpdate) {
            width = map.width; height = map.height
            nw = [map.northWest.x, map.northWest.y]
            ne = [map.northEast.x, map.northEast.y]
            sw = [map.southWest.x, map.southWest.y]
            pixels = map.pixels
        }
        var value: PipboyLocalMapUpdate {
            PipboyLocalMapUpdate(width: width, height: height,
                northWest: SIMD2(nw.first ?? 0, nw.dropFirst().first ?? 0),
                northEast: SIMD2(ne.first ?? 0, ne.dropFirst().first ?? 0),
                southWest: SIMD2(sw.first ?? 0, sw.dropFirst().first ?? 0),
                pixels: pixels)
        }
    }
    private struct SnapshotValue: Codable {
        let kind: String
        let text: String?
        let number: Double?
        init(_ value: PipboyValue) {
            switch value {
            case .null: kind = "null"; text = nil; number = nil
            case .bool(let v): kind = "bool"; text = v ? "1" : "0"; number = nil
            case .int8(let v): kind = "int8"; text = nil; number = Double(v)
            case .uint8(let v): kind = "uint8"; text = nil; number = Double(v)
            case .int32(let v): kind = "int32"; text = nil; number = Double(v)
            case .uint32(let v): kind = "uint32"; text = nil; number = Double(v)
            case .float32(let v): kind = "float32"; text = nil; number = Double(v)
            case .string(let v): kind = "string"; text = v; number = nil
            }
        }
        var value: PipboyValue {
            switch kind {
            case "bool": return .bool(text == "1")
            case "int8": return .int8(Int8(exactly: number ?? 0) ?? 0)
            case "uint8": return .uint8(UInt8(exactly: number ?? 0) ?? 0)
            case "int32": return .int32(Int32(exactly: number ?? 0) ?? 0)
            case "uint32": return .uint32(UInt32(exactly: number ?? 0) ?? 0)
            case "float32": return .float32(Float(number ?? 0))
            case "string": return .string(text ?? "")
            default: return .null
            }
        }
    }

    func apply(_ update: PipboyUpdate, includeEvents: Bool = true) -> [String] {
        defer { if case .data = update { checkMapContext() } }
        if case .localMap = update, mapContext.phase != .ready { return [] }
        guard includeEvents else {
            switch update {
            case .data(let data):
                for record in data.records { apply(record, includeEvent: false) }
            case .localMap(let map):
                localMap = map
            default:
                break
            }
            return []
        }

        var events: [String] = []
        switch update {
        case .data(let data):
            // Index the graph once per batch. A path search per field freezes
            // the interface on a full save with diagnostics enabled.
            eventPaths = [rootID: "ROOT"]
            indexPaths(rootID, depth: 0)
            for record in data.records { events.append(contentsOf: apply(record, includeEvent: true)) }
            eventPaths.removeAll(keepingCapacity: false)
        case .localMap(let map):
            localMap = map
            events.append("Updated Local Map: \(map.width)x\(map.height)")
        case .commandResponse:
            events.append("Command response received.")
        case .connectionAccepted:
            events.append("Connection handshake received.")
        case .connectionRefused:
            events.append("Connection refused by game.")
        case .unknown(let type, let payload):
            events.append("Unknown packet type \(type) (\(payload.count) bytes)")
        }
        return events
    }

    private func apply(_ record: PipboyRecord, includeEvent: Bool) -> [String] {
        switch record {
        case .value(let id, let value):
            let action = includeEvent ? (nodes[id] == nil ? "New" : "Updated") : ""
            let path = includeEvent ? (pathForNode(id) ?? "node\(id)") : ""
            let n = node(id)
            n.objectChildren = [:]
            n.arrayChildren = []
            n.value = value
            guard includeEvent else { return [] }
            let type: String
            let text: String
            switch value {
            case .null: type = "null"; text = "null"
            case .bool(let v): type = "bool"; text = String(v)
            case .int8(let v): type = "int8"; text = String(v)
            case .uint8(let v): type = "uint8"; text = String(v)
            case .int32(let v): type = "int32"; text = String(v)
            case .uint32(let v): type = "uint32"; text = String(v)
            case .float32(let v): type = "float"; text = String(v)
            case .string(let v):
                type = "string"
                text = v.replacingOccurrences(of: "\n", with: "\\n").replacingOccurrences(of: "\r", with: "\\r")
            }
            return includeEvent ? ["\(action) Record(\(id)): \(path) => \(type)( \(text) )"] : []
        case .array(let id, let children):
            let action = includeEvent ? (nodes[id] == nil ? "New" : "Updated") : ""
            let path = includeEvent ? (pathForNode(id) ?? "node\(id)") : ""
            let n = node(id)
            n.objectChildren = [:]
            n.arrayChildren = children
            if includeEvent {
                for (index, child) in children.enumerated() where child != rootID {
                    eventPaths[child] = "\(path)[\(index)]"
                }
            }
            n.value = nil
            return includeEvent ? ["\(action) Record(\(id)): \(path) => array( \(children.count) children )"] : []
        case .object(let id, let added, let removed):
            let n = node(id)
            let path = includeEvent ? (pathForNode(id) ?? "node\(id)") : ""
            n.arrayChildren = []
            var events: [String] = []
            for childID in removed {
                if includeEvent {
                    let removedPath = pathForNode(childID) ?? "node\(childID)"
                    events.append("Deleted Record(\(childID)): \(removedPath) => removed")
                }
                n.objectChildren = n.objectChildren.filter { $0.value != childID }
            }
            for item in added {
                let action = includeEvent ? (nodes[item.nodeID] == nil ? "New" : "Updated") : ""
                n.objectChildren[item.key] = item.nodeID
                if includeEvent && item.nodeID != rootID {
                    eventPaths[item.nodeID] = id == rootID ? item.key : "\(path).\(item.key)"
                }
                if includeEvent { events.append("\(action) Record(\(item.nodeID)): \(path).\(item.key) => object child") }
            }
            n.value = nil
            if includeEvent { events.append("Updated Record(\(id)): \(path) => object( +\(added.count)/-\(removed.count) )") }
            return events
        }
    }

    private func pathForNode(_ target: UInt32) -> String? { eventPaths[target] }

    private func indexPaths(_ id: UInt32, depth: Int) {
        guard depth < 64, let current = nodes[id], let path = eventPaths[id] else { return }
        for (key, child) in current.objectChildren where eventPaths[child] == nil {
            eventPaths[child] = id == rootID ? key : "\(path).\(key)"
            indexPaths(child, depth: depth + 1)
        }
        for (index, child) in current.arrayChildren.enumerated() where eventPaths[child] == nil {
            eventPaths[child] = "\(path)[\(index)]"
            indexPaths(child, depth: depth + 1)
        }
    }

    func value<T>(_ path: String, as type: T.Type = T.self) -> T? {
        guard let value = value(at: path) else { return nil }
        switch value {
        case .bool(let v): return v as? T
        case .int8(let v): return v as? T
        case .uint8(let v): return v as? T
        case .int32(let v): return v as? T
        case .uint32(let v): return v as? T
        case .float32(let v): return v as? T
        case .string(let v): return v as? T
        case .null: return nil
        }
    }

    func value(at path: String) -> PipboyValue? {
        guard let id = nodeID(at: path) else { return nil }
        return nodes[id]?.value
    }

    func arrayChildren(at nodeID: UInt32) -> [UInt32]? { nodes[nodeID]?.arrayChildren }

    func objectChildren(atNode nodeID: UInt32) -> [String: UInt32] { nodes[nodeID]?.objectChildren ?? [:] }

    func value(atNode nodeID: UInt32) -> PipboyValue? { nodes[nodeID]?.value }

    func objectValue(atNode nodeID: UInt32, key: String) -> PipboyValue? {
        guard let childID = nodes[nodeID]?.objectChildren.first(where: {
            $0.key.caseInsensitiveCompare(key) == .orderedSame
        })?.value else { return nil }
        return nodes[childID]?.value
    }

    func objectNodeID(atNode nodeID: UInt32, key: String) -> UInt32? {
        nodes[nodeID]?.objectChildren.first(where: {
            $0.key.caseInsensitiveCompare(key) == .orderedSame
        })?.value
    }

    func objectChildren(at path: String = "") -> [String: UInt32] {
        let id: UInt32
        if path.isEmpty {
            id = rootID
        } else {
            guard let nodeID = nodeID(at: path) else { return [:] }
            id = nodeID
        }
        return nodes[id]?.objectChildren ?? [:]
    }

    func nodeID(at path: String) -> UInt32? {
        let tokens = path.split(separator: ".").map(String.init)
        guard !tokens.isEmpty else { return rootID }

        var current = rootID
        for token in tokens {
            var key = token
            while let open = key.firstIndex(of: "[") {
                let base = String(key[..<open])
                if !base.isEmpty {
                    guard let child = nodes[current]?.objectChildren.first(where: { $0.key.caseInsensitiveCompare(base) == .orderedSame })?.value else { return nil }
                    current = child
                }
                guard let close = key.firstIndex(of: "]"), close > open,
                      let index = Int(key[key.index(after: open)..<close]),
                      index >= 0,
                      let child = nodes[current]?.arrayChildren[safe: index] else { return nil }
                current = child
                key = String(key[key.index(after: close)...])
            }
            if !key.isEmpty {
                guard let child = nodes[current]?.objectChildren.first(where: { $0.key.caseInsensitiveCompare(key) == .orderedSame })?.value else { return nil }
                current = child
            }
        }
        return current
    }

    func firstObjectPath(in arrayPath: String, where key: String, equals expected: PipboyValue) -> String? {
        guard let arrayID = nodeID(at: arrayPath), let array = nodes[arrayID] else { return nil }
        for (index, childID) in array.arrayChildren.enumerated() {
            guard let child = nodes[childID],
                  let valueID = child.objectChildren[key],
                  let value = nodes[valueID]?.value,
                  value == expected else { continue }
            return "\(arrayPath)[\(index)]"
        }
        return nil
    }

    func flattenedValues(prefix: String = "") -> [String: PipboyValue] {
        var output: [String: PipboyValue] = [:]
        walk(id: rootID, path: prefix, output: &output, activePath: [])
        return output
    }

    private func walk(id: UInt32, path: String, output: inout [String: PipboyValue], activePath: Set<UInt32>) {
        guard activePath.count < 96, !activePath.contains(id), let n = nodes[id] else { return }
        let nextActivePath = activePath.union([id])
        if let value = n.value, !path.isEmpty { output[path] = value }
        for (key, childID) in n.objectChildren {
            let childPath = path.isEmpty ? key : "\(path).\(key)"
            walk(id: childID, path: childPath, output: &output, activePath: nextActivePath)
        }
        for (index, childID) in n.arrayChildren.enumerated() {
            let childPath = path.isEmpty ? "[\(index)]" : "\(path)[\(index)]"
            walk(id: childID, path: childPath, output: &output, activePath: nextActivePath)
        }
    }

    func diagnosticExportText(gameWorld: String, dataSource: String, serverVersion: String, serverLanguage: String) -> String {
        var lines = [
            "FALLOUT COMPANION DIAGNOSTIC DATA EXPORT",
            "Generated: \(ISO8601DateFormatter().string(from: Date()))",
            "Game world: \(gameWorld)",
            "Data source: \(dataSource)",
            "Server version: \(serverVersion.isEmpty ? "unknown" : serverVersion)",
            "Server language: \(serverLanguage.isEmpty ? "unknown" : serverLanguage)",
            "Database nodes: \(nodes.count)",
            "Decoded value paths: \(flattenedValues().count)",
            "Review before sharing: player, inventory, quest and save-specific data may be present.",
            "",
            "DECODED DATABASE TREE",
            "====================="
        ]
        var visited = Set<UInt32>()
        func walk(_ id: UInt32, _ path: String, _ depth: Int) {
            guard let current = nodes[id] else { return }
            let type: String
            let valueText: String
            if let value = current.value {
                switch value {
                case .bool(let value): type = "Bool"; valueText = " = \(value)"
                case .int8(let value): type = "Int8"; valueText = " = \(value)"
                case .uint8(let value): type = "UInt8"; valueText = " = \(value)"
                case .int32(let value): type = "Int32"; valueText = " = \(value)"
                case .uint32(let value): type = "UInt32"; valueText = " = \(value)"
                case .float32(let value): type = "Float32"; valueText = " = \(value)"
                case .string(let value):
                    type = "String"
                    valueText = " = " + value.replacingOccurrences(of: "\n", with: "\\n").replacingOccurrences(of: "\r", with: "\\r")
                case .null: type = "Null"; valueText = " = null"
                }
            } else {
                type = current.arrayChildren.isEmpty ? (current.objectChildren.isEmpty ? "Empty" : "Object") : "Array"
                valueText = ""
            }
            let indent = String(repeating: "  ", count: depth)
            lines.append("\(indent)\(path.isEmpty ? "ROOT" : path) [node=\(id), type=\(type), objectChildren=\(current.objectChildren.count), arrayChildren=\(current.arrayChildren.count)]\(valueText)")
            guard visited.insert(id).inserted else {
                lines.append("\(indent)  [already visited node; traversal stopped]")
                return
            }
            for (key, child) in current.objectChildren.sorted(by: { $0.key < $1.key }) {
                walk(child, path.isEmpty ? key : "\(path).\(key)", depth + 1)
            }
            for (index, child) in current.arrayChildren.enumerated() {
                walk(child, path.isEmpty ? "[\(index)]" : "\(path)[\(index)]", depth + 1)
            }
        }
        walk(rootID, "", 0)
        if let map = localMap {
            lines += [
                "",
                "LOCAL MAP SNAPSHOT",
                "  size = \(map.width) x \(map.height)",
                "  northWest = \(map.northWest.x), \(map.northWest.y)",
                "  northEast = \(map.northEast.x), \(map.northEast.y)",
                "  southWest = \(map.southWest.x), \(map.southWest.y)",
                "  pixels = \(map.pixels.count) bytes"
            ]
        }
        lines += ["", "END OF EXPORT"]
        return lines.joined(separator: "\n")
    }

    private func node(_ id: UInt32) -> Node {
        if let existing = nodes[id] { return existing }
        let created = Node(id: id)
        nodes[id] = created
        return created
    }
}


private extension Array {
    subscript(safe index: Int) -> Element? {
        indices.contains(index) ? self[index] : nil
    }
}
