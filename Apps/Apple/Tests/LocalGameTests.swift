import XCTest
import Darwin
import Network
@testable import FalloutCompanion

/// Both endpoints bind exclusively to loopback on system-assigned ports.
final class LocalGameTests: XCTestCase {
    private enum Failure: Error { case bind, timeout, read }

    private func bindLocal(_ fd: Int32) throws -> UInt16 {
        var address = sockaddr_in()
        address.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        address.sin_family = sa_family_t(AF_INET)
        address.sin_addr.s_addr = inet_addr("127.0.0.1")
        var length = socklen_t(MemoryLayout<sockaddr_in>.size)
        let success = withUnsafeMutablePointer(to: &address) { p in
            p.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                Darwin.bind(fd, $0, length) == 0 && getsockname(fd, $0, &length) == 0
            }
        }
        guard success else { throw Failure.bind }
        return address.sin_port.bigEndian
    }

    private func readable(_ fd: Int32) throws {
        var descriptor = pollfd(fd: fd, events: Int16(POLLIN), revents: 0)
        guard Darwin.poll(&descriptor, 1, 5000) == 1 else { throw Failure.timeout }
    }

    func testAutoDiscoveryAndDelivery() throws {
        let udp = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        let listener = Darwin.socket(AF_INET, SOCK_STREAM, IPPROTO_TCP)
        defer { Darwin.close(udp); Darwin.close(listener) }
        let discoveryPort = try bindLocal(udp)
        let tcpPort = try bindLocal(listener)
        let port = try XCTUnwrap(NWEndpoint.Port(rawValue: tcpPort))
        XCTAssertEqual(Darwin.listen(listener, 1), 0)

        let client = ConnectionService(discoveryPort: discoveryPort, gamePort: port,
                                       targets: { ([0x7F000001], []) })
        let token = UUID()
        let linked = expectation(description: "Used reply source address")
        let updated = expectation(description: "Reassembled game data")
        client.onStateChange = { intent, state, host in
            if intent == token && state == .connected && host == "127.0.0.1" { linked.fulfill() }
        }
        client.onUpdate = { intent, event in
            if intent == token, case .data(let data) = event, data.records.count == 1 { updated.fulfill() }
        }
        client.start(id: token, manual: nil, saved: nil)
        defer { client.disconnect() }

        try readable(udp)
        var bytes = [UInt8](repeating: 0, count: 512)
        var sender = sockaddr_in()
        var length = socklen_t(MemoryLayout<sockaddr_in>.size)
        let n = bytes.withUnsafeMutableBytes { data in
            withUnsafeMutablePointer(to: &sender) { p in
                p.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                    Darwin.recvfrom(udp, data.baseAddress, data.count, 0, $0, &length)
                }
            }
        }
        guard n > 0 else { throw Failure.read }
        XCTAssertTrue(String(decoding: bytes.prefix(n), as: UTF8.self).contains("autodiscover"))
        for response in [#"{"IsBusy":true}"#, #"{"MachineType":"PC","IsBusy":false}"#] {
            let sent = Data(response.utf8).withUnsafeBytes { data in
                withUnsafePointer(to: &sender) { p in
                    p.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                        Darwin.sendto(udp, data.baseAddress, data.count, 0, $0, length)
                    }
                }
            }
            XCTAssertEqual(sent, response.utf8.count)
        }
        try readable(listener)
        let connection = Darwin.accept(listener, nil, nil)
        guard connection >= 0 else { throw Failure.read }
        defer { Darwin.close(connection) }
        let first = Data([2,0,0,0,1,123,125,6,0])
        let last = Data([0,0,3,0,7,0,0,0,1])
        for chunk in [first, last] {
            let sent = chunk.withUnsafeBytes { Darwin.send(connection, $0.baseAddress, $0.count, 0) }
            XCTAssertEqual(sent, chunk.count)
            usleep(30000)
        }
        wait(for: [linked, updated], timeout: 6, enforceOrder: true)
    }
}
