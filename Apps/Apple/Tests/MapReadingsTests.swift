import XCTest
@testable import FalloutCompanion

final class MapReadingsTests: XCTestCase {
    @MainActor
    func testBothWorldsAndCardMetadata() async throws {
        for (sample, name) in [("LONDON", "Riley"), ("COMMONWEALTH", "Morgan")] {
            let url = try XCTUnwrap(Bundle.main.url(forResource: sample, withExtension: "txt"))
            let bytes = try XCTUnwrap(Data(base64Encoded: Data(contentsOf: url), options: .ignoreUnknownCharacters))
            let state = CompanionState()
            state.restoreOffline(saved: nil, sample: bytes)
            let readings = state.map
            XCTAssertEqual(readings.name, name)
            XCTAssertEqual(readings.cell, "Market Hall")
            let world = try XCTUnwrap(readings.worldPlayer)
            let local = try XCTUnwrap(readings.localPlayer)
            let grid = try XCTUnwrap(readings.grid)
            XCTAssertEqual(grid.project(local.x, local.y), CGPoint(x: 0.5, y: 0.5))
            XCTAssertNil(grid.project(world.x, world.y))
            XCTAssertEqual(readings.worldPins.map(\.kind), [.place, .nearby, .cleared, .quest, .custom])
            XCTAssertEqual(readings.worldPins.filter(\.discovered).count, 2)
            XCTAssertEqual(readings.worldPins.filter { $0.x == world.x && $0.y == world.y }.count, 2)
            XCTAssertEqual(readings.localPins.map(\.kind), [.door, .quest])
            XCTAssertTrue(readings.localPins.allSatisfy { !$0.discovered })
            XCTAssertEqual(state.liveInventory.count, 8)
            let coat = try XCTUnwrap(state.liveInventory.first { $0.category == .apparel })
            XCTAssertTrue(coat.equipped)
            XCTAssertEqual(coat.weight, 3.5)
            XCTAssertEqual(coat.value, 22)
            XCTAssertEqual(coat.detail, "A sturdy outfit.")
            state.disconnectGame()
            XCTAssertTrue(state.map.name.isEmpty)
            XCTAssertNil(state.map.localPlayer)
            XCTAssertTrue(state.map.worldPins.isEmpty)
        }
    }

    func testPlayerExistsWithoutAnyLocationsAndHiddenPinBecomesDiscovered() {
        let db = PipboyDatabase()
        _ = db.apply(.data(PipboyDataUpdate(records: [
            .object(nodeID: 0, added: [("Map",1)], removed: []),
            .object(nodeID: 1, added: [("World",2)], removed: []),
            .object(nodeID: 2, added: [("Player",3),("Locations",4)], removed: []),
            .object(nodeID: 3, added: [("X",5),("Y",6)], removed: []),
            .value(nodeID: 5, value: .float32(-105)),
            .value(nodeID: 6, value: .float32(42)),
            .array(nodeID: 4, children: [])
        ])))
        XCTAssertEqual(MapReadings(db).worldPlayer?.x, -105)
        XCTAssertNil(MapReadings(db).localPlayer)
        XCTAssertTrue(MapReadings(db).worldPins.isEmpty)
        _ = db.apply(.data(PipboyDataUpdate(records: [
            .object(nodeID: 4, added: [("entry",7)], removed: []),
            .object(nodeID: 7, added: [("X",5),("Y",6),("Discovered",8)], removed: []),
            .value(nodeID: 8, value: .bool(false))
        ])))
        XCTAssertTrue(MapReadings(db).worldPins.isEmpty)
        _ = db.apply(.data(PipboyDataUpdate(records: [.value(nodeID: 8, value: .uint8(1))])))
        XCTAssertEqual(MapReadings(db).worldPins.map(\.id), [7])
    }

    func testRotatedInteriorAndInvalidAxes() {
        let grid = LocalFrame(nw: SIMD2(100,100), ne: SIMD2(100,300), sw: SIMD2(50,100))
        XCTAssertEqual(grid.project(75,150), CGPoint(x: 0.25, y: 0.5))
        XCTAssertNil(grid.project(-20,150))
        XCTAssertNil(LocalFrame(nw: grid.nw, ne: grid.ne, sw: grid.ne).project(100,105))
    }
}
