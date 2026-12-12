import XCTest
@testable import AttaBoy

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

    func testMapDimensionsMatchSuppliedCommunityTexture() {
        XCTAssertEqual(transform.imageWidth, 4_096)
        XCTAssertEqual(transform.imageHeight, 4_093)
    }
}
