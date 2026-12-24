import Foundation
import Network
import Darwin

enum Discovery {
    enum Reply: Equatable { case busy, available, invalid }

    static func reply(_ input: Data) -> Reply {
        let text = String(decoding: input, as: UTF8.self).trimmingCharacters(in: .whitespacesAndNewlines.union(.controlCharacters))
        guard let json = try? JSONSerialization.jsonObject(with: Data(text.utf8)) as? [String: Any] else { return .invalid }
        if json["IsBusy"] as? Bool == true || json["IsBusy"] as? String == "true" { return .busy }
        return json["MachineType"] is String || json["IsBusy"] as? Bool == false ? .available : .invalid
    }

    // The sideloaded app may lack broadcast entitlement. Only send the game's
    // own discovery request on the directly attached private Wi-Fi segment.
    // Use its actual mask, bounded to the local /24 on very large networks.
    static func peers(address: UInt32, mask: UInt32) -> [UInt32] {
        let isPrivate = address >> 24 == 10 || address >> 20 == 0xAC1 || address >> 16 == 0xC0A8
        guard isPrivate, mask != 0 else { return [] }
        let bounded = mask | 0xFFFFFF00
        let network = address & bounded
        let broadcast = network | ~bounded
        guard broadcast - network > 1 else { return [] }
        return ((network + 1)..<broadcast).filter { $0 != address }
    }

    static func targets() -> (broadcasts: [UInt32], peers: [UInt32]) {
        var broadcasts: Set<UInt32> = [.max]
        var hosts = Set<UInt32>()
        var list: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&list) == 0, let head = list else { return ([.max], []) }
        defer { freeifaddrs(head) }
        var item: UnsafeMutablePointer<ifaddrs>? = head
        while let current = item {
            let info = current.pointee
            item = info.ifa_next
            guard let a = info.ifa_addr, let m = info.ifa_netmask, a.pointee.sa_family == AF_INET,
                  String(cString: info.ifa_name).hasPrefix("en"),
                  info.ifa_flags & UInt32(IFF_UP | IFF_BROADCAST) == UInt32(IFF_UP | IFF_BROADCAST) else { continue }
            let address = a.withMemoryRebound(to: sockaddr_in.self, capacity: 1) { $0.pointee.sin_addr.s_addr.bigEndian }
            let mask = m.withMemoryRebound(to: sockaddr_in.self, capacity: 1) { $0.pointee.sin_addr.s_addr.bigEndian }
            if mask != 0 && mask < 0xFFFFFFFE { broadcasts.insert(address | ~mask) }
            hosts.formUnion(peers(address: address, mask: mask))
        }
        return (Array(broadcasts), hosts.sorted())
    }
}

/// All transport state, including retry timers, belongs to this serial queue.
/// Each state event carries the user's connection intent so old packets cannot
/// populate another world's cache after switching worlds or entering demo mode.
final class ConnectionService {
    var onStateChange: ((UUID, ConnectionState, String?) -> Void)?
    var onUpdate: ((UUID, PipboyUpdate) -> Void)?
    private let queue = DispatchQueue(label: "com.coagulantchip.companion.network")
    private var intent = UUID()
    private var attempt = UUID()
    private var connection: NWConnection?
    private var receiveBuffer = Data()
    private var nextRPCID: UInt32 = 1
    private var heartbeat: DispatchSourceTimer?
    private var discoverySource: DispatchSourceRead?
    private var reconnectAttempt = 0
    private var savedHost: String?
    private var manualHost: String?
    private var currentHost: String?
    private var lastReceive = Date()
    private var lastKeepAlive = Date()
    private var accepted = false
    private var live = false
    private let discoveryPort: UInt16
    private let gamePort: NWEndpoint.Port
    private let discoverTargets: () -> (broadcasts: [UInt32], peers: [UInt32])

    init(discoveryPort: UInt16 = 28000, gamePort: NWEndpoint.Port = 27000,
         targets: @escaping () -> (broadcasts: [UInt32], peers: [UInt32]) = Discovery.targets) {
        self.discoveryPort = discoveryPort
        self.gamePort = gamePort
        self.discoverTargets = targets
    }

    func start(id: UUID, manual: String?, saved: String?) {
        queue.async { [weak self] in
            guard let self else { return }
            self.reset()
            self.intent = id
            self.reconnectAttempt = 0
            self.savedHost = saved
            self.manualHost = manual
            self.begin()
        }
    }

    func disconnect() {
        queue.async { [weak self] in self?.reset() }
    }

    private func reset() {
        attempt = UUID()
        discoverySource?.cancel()
        discoverySource = nil
        heartbeat?.cancel()
        heartbeat = nil
        connection?.stateUpdateHandler = nil
        connection?.cancel()
        connection = nil
        receiveBuffer.removeAll(keepingCapacity: false)
        accepted = false
        live = false
        currentHost = nil
    }

    func sendRPC(id: UUID, type: Int, args: [Any]) {
        queue.async { [weak self] in
            guard let self, self.intent == id, self.live, let tcp = self.connection else { return }
            let payload: [String: Any] = ["id": self.nextRPCID, "type": type, "args": args]
            self.nextRPCID &+= 1
            guard JSONSerialization.isValidJSONObject(payload),
                  let data = try? JSONSerialization.data(withJSONObject: payload) else { return }
            self.send(5, data, tcp)
        }
    }

    private func begin() {
        if let manualHost { connect(manualHost) }
        else if let savedHost, !savedHost.isEmpty, reconnectAttempt % 2 == 0 { connect(savedHost) }
        else { discover() }
    }

    private func retry(_ reason: String) {
        reset()
        let token = attempt
        let delay = min(1 << min(reconnectAttempt, 5), 30)
        reconnectAttempt += 1
        onStateChange?(intent, .failed("\(reason) · retry in \(delay)s"), nil)
        queue.asyncAfter(deadline: .now() + .seconds(delay)) { [weak self] in
            guard let self, self.attempt == token else { return }
            self.begin()
        }
    }

    private func discover() {
        onStateChange?(intent, .discovering, nil)
        let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        guard fd >= 0 else { retry("Cannot open discovery socket"); return }
        var enabled: Int32 = 1
        _ = setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &enabled, socklen_t(MemoryLayout<Int32>.size))
        var local = sockaddr_in()
        local.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        local.sin_family = sa_family_t(AF_INET)
        let bound = withUnsafePointer(to: &local) { p in
            p.withMemoryRebound(to: sockaddr.self, capacity: 1) { Darwin.bind(fd, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) }
        }
        guard bound == 0 else { Darwin.close(fd); retry("Cannot bind discovery socket"); return }
        let token = attempt
        let source = DispatchSource.makeReadSource(fileDescriptor: fd, queue: queue)
        var busy = false
        source.setCancelHandler { Darwin.close(fd) }
        source.setEventHandler { [weak self] in
            guard let self, self.attempt == token else { return }
            var from = sockaddr_in()
            var length = socklen_t(MemoryLayout<sockaddr_in>.size)
            var packet = [UInt8](repeating: 0, count: 8192)
            let n = packet.withUnsafeMutableBytes { bytes in
                withUnsafeMutablePointer(to: &from) { p in
                    p.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                        Darwin.recvfrom(fd, bytes.baseAddress, bytes.count, MSG_DONTWAIT, $0, &length)
                    }
                }
            }
            guard n > 0 else { return }
            switch Discovery.reply(Data(packet.prefix(n))) {
            case .busy: busy = true
            case .invalid: break
            case .available:
                var address = from.sin_addr
                var chars = [CChar](repeating: 0, count: Int(INET_ADDRSTRLEN))
                if inet_ntop(AF_INET, &address, &chars, socklen_t(INET_ADDRSTRLEN)) != nil {
                    self.connect(String(cString: chars))
                }
            }
        }
        discoverySource = source
        source.resume()

        let destinations = discoverTargets()
        let port = discoveryPort.bigEndian
        let body = Data(#"{"cmd": "autodiscover"}"#.utf8)
        var sent = false
        func probe(_ address: UInt32) {
            var to = sockaddr_in()
            to.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
            to.sin_family = sa_family_t(AF_INET)
            to.sin_addr.s_addr = address.bigEndian
            to.sin_port = port
            let result = body.withUnsafeBytes { bytes in
                withUnsafePointer(to: &to) { p in
                    p.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                        Darwin.sendto(fd, bytes.baseAddress, bytes.count, MSG_DONTWAIT, $0, socklen_t(MemoryLayout<sockaddr_in>.size))
                    }
                }
            }
            if result == body.count { sent = true }
        }
        destinations.broadcasts.forEach(probe)
        for offset in stride(from: 0, to: destinations.peers.count, by: 12) {
            queue.asyncAfter(deadline: .now() + .milliseconds(260 + (offset / 12) * 95)) { [weak self] in
                guard self?.attempt == token else { return }
                destinations.peers[offset..<min(offset + 12, destinations.peers.count)].forEach(probe)
            }
        }
        queue.asyncAfter(deadline: .now() + 2.6) { [weak self] in
            guard self?.attempt == token else { return }
            destinations.broadcasts.forEach(probe)
        }
        queue.asyncAfter(deadline: .now() + 5) { [weak self] in
            guard let self, self.attempt == token else { return }
            if busy { self.retry("Game busy. Disconnect the other companion") }
            else if !sent { self.retry("Check Local Network access or enter PC IP") }
            else { self.retry("No reply on UDP 28000. Check game or enter PC IP") }
        }
    }

    private func connect(_ host: String) {
        reset()
        currentHost = host
        onStateChange?(intent, .connecting, host)
        let tcp = NWConnection(host: NWEndpoint.Host(host), port: gamePort, using: .tcp)
        connection = tcp
        tcp.stateUpdateHandler = { [weak self, weak tcp] state in
            guard let self, let tcp, self.connection === tcp else { return }
            switch state {
            case .ready:
                self.lastReceive = Date()
                self.lastKeepAlive = Date()
                self.receive(tcp)
                self.startHeartbeat(tcp)
            case .failed(let error): self.retry(error.localizedDescription)
            case .cancelled: self.retry("Game disconnected")
            case .waiting(let error): self.onStateChange?(self.intent, .failed(error.localizedDescription), nil)
            default: break
            }
        }
        tcp.start(queue: queue)
        queue.asyncAfter(deadline: .now() + 8) { [weak self, weak tcp] in
            guard let self, let tcp, self.connection === tcp, !self.accepted else { return }
            self.retry("No game handshake at \(host)")
        }
    }

    private func receive(_ tcp: NWConnection) {
        tcp.receive(minimumIncompleteLength: 1, maximumLength: 65536) { [weak self, weak tcp] chunk, _, done, error in
            guard let self, let tcp, self.connection === tcp else { return }
            if let chunk, !chunk.isEmpty {
                self.lastReceive = Date()
                self.receiveBuffer.append(chunk)
                self.decode(tcp)
            }
            guard self.connection === tcp else { return }
            if done || error != nil { self.retry(error?.localizedDescription ?? "Game disconnected") }
            else { self.receive(tcp) }
        }
    }

    private func decode(_ tcp: NWConnection) {
        var consumed = 0
        defer { if consumed > 0 && connection === tcp { receiveBuffer = Data(receiveBuffer.dropFirst(consumed)) } }
        while receiveBuffer.count - consumed >= 5 {
            let size = receiveBuffer.withUnsafeBytes {
                Int(UInt32(littleEndian: $0.loadUnaligned(fromByteOffset: consumed, as: UInt32.self)))
            }
            guard size <= 16 * 1024 * 1024 else { retry("Invalid packet size"); return }
            let end = consumed + 5 + size
            guard receiveBuffer.count >= end else { return }
            let type = receiveBuffer[consumed + 4]
            let data = receiveBuffer.subdata(in: (consumed + 5)..<end)
            consumed = end
            if type == 0 || Date().timeIntervalSince(lastKeepAlive) >= 2 {
                send(0, Data(), tcp)
                lastKeepAlive = Date()
            }
            if type == 0 { continue }
            let message = PipboyPacketDecoder.decode(type: type, payload: data)
            if case .connectionRefused = message { retry("Game refused connection. Check other companions"); return }
            if !accepted {
                switch message {
                case .connectionAccepted, .data:
                    accepted = true
                    reconnectAttempt = 0
                    savedHost = currentHost
                    onStateChange?(intent, .connected, currentHost)
                default: continue
                }
            }
            if case .data(let batch) = message, !batch.records.isEmpty { live = true }
            onUpdate?(intent, message)
        }
    }

    private func send(_ type: UInt8, _ payload: Data, _ tcp: NWConnection) {
        var size = UInt32(payload.count).littleEndian
        var packet = Data(bytes: &size, count: 4)
        packet.append(type)
        packet.append(payload)
        tcp.send(content: packet, completion: .contentProcessed { [weak self, weak tcp] error in
            guard let self, let tcp, self.connection === tcp, let error else { return }
            self.retry(error.localizedDescription)
        })
    }

    private func startHeartbeat(_ tcp: NWConnection) {
        let timer = DispatchSource.makeTimerSource(queue: queue)
        timer.schedule(deadline: .now() + 5, repeating: 5)
        timer.setEventHandler { [weak self, weak tcp] in
            guard let self, let tcp, self.connection === tcp else { return }
            if Date().timeIntervalSince(self.lastReceive) > 60 { self.retry("Game timed out"); return }
            if Date().timeIntervalSince(self.lastKeepAlive) >= 20 {
                self.send(0, Data(), tcp)
                self.lastKeepAlive = Date()
            }
        }
        heartbeat = timer
        timer.resume()
    }
}
