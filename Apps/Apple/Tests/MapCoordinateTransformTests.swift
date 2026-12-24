import XCTest
@testable import FalloutCompanion

final class MapCoordinateTransformTests: XCTestCase {
    private let transform = MapCoordinateTransform.falloutGlobal

    func testNorthWestAnchorMapsToConfiguredImagePixel() {
        let point = transform.normalizedPoint(x: -135_168, y: 102_400)
        XCTAssertEqual(point.x, 138.0 / 4_096.0, accuracy: 0.000001)
        XCTAssertEqual(point.y, 138.0 / 4_093.0, accuracy: 0.000001)
    }

    func testNorthEastAnchorMapsToConfiguredImagePixel() {
        let point = transform.normalizedPoint(x: 114_688, y: 102_400)
        XCTAssertEqual(point.x, 3_958.0 / 4_096.0, accuracy: 0.000001)
        XCTAssertEqual(point.y, 138.0 / 4_093.0, accuracy: 0.000001)
    }

    func testSouthWestAnchorMapsToConfiguredImagePixel() {
        let point = transform.normalizedPoint(x: -135_168, y: -147_456)
        XCTAssertEqual(point.x, 138.0 / 4_096.0, accuracy: 0.000001)
        XCTAssertEqual(point.y, 3_958.0 / 4_093.0, accuracy: 0.000001)
    }

    func testCenterOfWorldMapsToCenterOfMapAnchors() {
        let point = transform.normalizedPoint(x: (-135_168 + 114_688) / 2, y: (102_400 - 147_456) / 2)
        XCTAssertEqual(point.x, 2_048.0 / 4_096.0, accuracy: 0.000001)
        XCTAssertEqual(point.y, 2_048.0 / 4_093.0, accuracy: 0.000001)
    }

    func testMapDimensionsMatchLondonCommunityTexture() {
        XCTAssertEqual(transform.imageWidth, 4_096)
        XCTAssertEqual(transform.imageHeight, 4_093)
    }

    func testCommonwealthProfilesContainAllSixSourceVariants() {
        XCTAssertEqual(MapTextureProfile.commonwealth.map(\.id), [
            "default", "defaultcolor", "greyscale-4k", "threadlevel-4k", "satview", "satview-color"
        ])
    }

    func testSatelliteProfilesKeepTheirDistinctPixelAnchors() {
        for profile in MapTextureProfile.commonwealth.filter({ $0.id.hasPrefix("satview") }) {
            XCTAssertEqual(profile.northWestImage.x, -58)
            XCTAssertEqual(profile.northWestImage.y, 454)
            XCTAssertEqual(profile.northEastImage.x, 3_852)
            XCTAssertEqual(profile.northEastImage.y, 454)
            XCTAssertEqual(profile.southWestImage.x, -58)
            XCTAssertEqual(profile.southWestImage.y, 4_350)
        }
    }

    func testStandardAndFourKProfilesUseTheirOwnPixelAnchors() {
        let standard = MapTextureProfile.profile(id: "default", for: .commonwealth)!
        XCTAssertEqual(standard.northWestImage.x, 69)
        XCTAssertEqual(standard.northEastImage.x, 1_979)
        XCTAssertEqual(standard.southWestImage.y, 1_979)

        let fourK = MapTextureProfile.profile(id: "greyscale-4k", for: .commonwealth)!
        XCTAssertEqual(fourK.northWestImage.x, 138)
        XCTAssertEqual(fourK.northEastImage.x, 3_958)
        XCTAssertEqual(fourK.southWestImage.y, 3_958)
    }

    func testWorldProfilesHaveIndependentDefaults() {
        XCTAssertEqual(MapTextureProfile.defaultProfileID(for: .commonwealth), "default")
        XCTAssertEqual(MapTextureProfile.defaultProfileID(for: .london), "greyscale-4k")
        XCTAssertEqual(MapTextureProfile.profiles(for: .london).count, 1)
        XCTAssertEqual(MapTextureProfile.profiles(for: .commonwealth).count, 6)
    }

    func testSatelliteTransformUsesRuntimeImageDimensions() {
        let profile = MapTextureProfile.profile(id: "satview", for: .commonwealth)!
        let satelliteTransform = profile.transform(imageWidth: 4_096, imageHeight: 4_804)
        let northWest = satelliteTransform.normalizedPoint(x: -135_168, y: 102_400)
        XCTAssertEqual(northWest.x, -58.0 / 4_096.0, accuracy: 0.000001)
        XCTAssertEqual(northWest.y, 454.0 / 4_804.0, accuracy: 0.000001)
    }
}
