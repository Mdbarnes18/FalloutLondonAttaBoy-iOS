import XCTest
@testable import FalloutCompanion

final class DiscoveryTests: XCTestCase {
    func testOnlyPrivateWiFiPeersWithinMask() {
        XCTAssertEqual(Discovery.peers(address: 0xC0A80101, mask: 0xFFFFFFFC), [0xC0A80102])
        XCTAssertEqual(Discovery.peers(address: 0x0A000001, mask: 0xFF000000).count, 253)
        XCTAssertTrue(Discovery.peers(address: 0x08080808, mask: 0xFFFFFF00).isEmpty)
        XCTAssertTrue(Discovery.peers(address: 0xAC100004, mask: 0xFFFFFFFF).isEmpty)
    }

    func testDiscoveryJSON() {
        XCTAssertEqual(Discovery.reply(Data("{}".utf8)), .invalid)
        XCTAssertEqual(Discovery.reply(Data(#"{"IsBusy":true}"#.utf8)), .busy)
        XCTAssertEqual(Discovery.reply(Data("{\"MachineType\":\"PC\",\"IsBusy\":false}\0".utf8)), .available)
    }

    func testBundledWorlds() throws {
        XCTAssertEqual(AppTab.allCases.map(\.title), ["STAT","MAP","ITEMS","RADIO","QUESTS","DATA"])
        for world in ["LONDON","COMMONWEALTH"] {
            let url = try XCTUnwrap(Bundle.main.url(forResource: world, withExtension: "txt"))
            let bytes = try XCTUnwrap(Data(base64Encoded: try Data(contentsOf: url), options: .ignoreUnknownCharacters))
            let db = PipboyDatabase()
            _ = db.apply(PipboyPacketDecoder.decode(type: 3, payload: bytes), includeEvents: false)
            XCTAssertEqual(db.value(at: "playerinfo.currhp"), .int32(82))
            XCTAssertEqual(db.value(at: "inventory.weapons[0].text"), .string(world == "LONDON" ? "Service Rifle" : "10mm Pistol"))
            XCTAssertNotNil(db.value(at: "radio[0].text"))
            XCTAssertNotNil(db.value(at: "quests[0].objectives[0].text"))
        }
    }
}
