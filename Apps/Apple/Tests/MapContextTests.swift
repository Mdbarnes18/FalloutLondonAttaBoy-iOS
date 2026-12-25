import XCTest
@testable import FalloutCompanion

final class MapContextTests: XCTestCase {
    let db = PipboyDatabase()
    let image = PipboyLocalMapUpdate(width: 2, height: 1, northWest: SIMD2(0, 1),
                                    northEast: SIMD2(2, 1), southWest: SIMD2(0, 0), pixels: Data([1, 2]))

    override func setUp() {
        super.setUp()
        _ = db.apply(.data(PipboyDataUpdate(records: [
            .object(nodeID: 0, added: [("Map",1),("Status",2),("PlayerInfo",3)], removed: []),
            .object(nodeID: 1, added: [("CurrCell",4),("CurrWorldspace",5),("Local",6)], removed: []),
            .object(nodeID: 2, added: [("IsPlayerDead",7),("IsLoading",8),("IsDataUnavailable",9)], removed: []),
            .object(nodeID: 3, added: [("CurrHP",10),("MaxHP",11),("PlayerName",12)], removed: []),
            .value(nodeID: 4, value: .string("Market")),
            .value(nodeID: 5, value: .string("City")),
            .value(nodeID: 10, value: .float32(55)),
            .value(nodeID: 11, value: .float32(60))
        ])))
        _ = db.apply(.localMap(image))
    }

    private func update(_ id: UInt32, _ value: PipboyValue) {
        _ = db.apply(.data(PipboyDataUpdate(records: [.value(nodeID: id, value: value)])), includeEvents: false)
    }

    private func pending(_ local: Bool = true, live: Bool = true) -> LocalMapRequest? {
        LocalMapRequest.pending(local: local, live: live, map: MapReadings(db), hasTile: db.localMap != nil, retry: 0)
    }

    func testChangeAreaAndReplaceSameNamedLocalMap() {
        let initial = db.mapRevision
        update(10, .float32(43))
        XCTAssertEqual(db.mapRevision, initial)
        XCTAssertNotNil(db.localMap)
        XCTAssertNil(pending())
        update(4, .string("Canal"))
        XCTAssertNil(db.localMap)
        XCTAssertNotNil(pending())
        XCTAssertNil(pending(false))
        XCTAssertNil(pending(live: false))
        _ = db.apply(.localMap(image))
        update(5, .string("Coast"))
        XCTAssertNil(db.localMap)
        _ = db.apply(.localMap(image))
        _ = db.apply(.data(PipboyDataUpdate(records: [
            .object(nodeID: 1, added: [("Local",20)], removed: [6])
        ])))
        XCTAssertNil(db.localMap)
        XCTAssertNotNil(pending())
    }

    func testDeathAndReloadInSameCellBetweenFrames() {
        let initial = db.mapRevision
        update(7, .bool(true))
        XCTAssertEqual(db.mapContext.phase, .dead)
        XCTAssertNil(db.localMap)
        XCTAssertNil(pending())
        _ = db.apply(.localMap(image))
        XCTAssertNil(db.localMap)
        update(8, .bool(true))
        update(7, .bool(false))
        XCTAssertEqual(db.mapContext.phase, .loading)
        update(9, .uint8(1))
        update(8, .bool(false))
        XCTAssertNil(pending())
        update(9, .uint8(0))
        XCTAssertEqual(db.mapContext.phase, .ready)
        XCTAssertEqual(db.mapContext.cell, "Market")
        XCTAssertGreaterThan(db.mapRevision, initial)
        XCTAssertEqual(pending()?.revision, db.mapRevision)
        _ = db.apply(.localMap(image))
        XCTAssertNil(pending())
        update(10, .float32(0))
        update(10, .float32(45))
        XCTAssertNotNil(pending())
    }

    func testSwitchCharacterWithoutChangingRooms() {
        update(12, .string("Zoë 王"))
        XCTAssertEqual(MapReadings(db).name, "Zoë 王")
        XCTAssertNotNil(pending())
        _ = db.apply(.localMap(image))
        update(12, .string("Morgan"))
        XCTAssertEqual(MapReadings(db).name, "Morgan")
        XCTAssertNil(db.localMap)
    }
}
