import CoreGraphics

/// Converts Pip-Boy world coordinates into pixel-aligned coordinates on a
/// bundled global map texture. Image anchors are profile-specific; world
/// anchors are shared by the Fallout 4/Commonwealth global-map coordinate space.
struct MapCoordinateTransform {
    struct WorldPoint {
        let x: Double
        let y: Double
    }

    struct MapPoint {
        let x: Double
        let y: Double
    }

    let northWestWorld: WorldPoint
    let northEastWorld: WorldPoint
    let southWestWorld: WorldPoint
    let northWestImage: MapPoint
    let northEastImage: MapPoint
    let southWestImage: MapPoint
    let imageWidth: Double
    let imageHeight: Double

    static let falloutNorthWest = WorldPoint(x: -135_168, y: 102_400)
    static let falloutNorthEast = WorldPoint(x: 114_688, y: 102_400)
    static let falloutSouthWest = WorldPoint(x: -135_168, y: -147_456)

    static let falloutGlobal = MapCoordinateTransform(
        northWestWorld: falloutNorthWest,
        northEastWorld: falloutNorthEast,
        southWestWorld: falloutSouthWest,
        northWestImage: .init(x: 138, y: 138),
        northEastImage: .init(x: 3_958, y: 138),
        southWestImage: .init(x: 138, y: 3_958),
        imageWidth: 4_096,
        imageHeight: 4_093
    )

    var worldBounds: (minX: Double, maxX: Double, minY: Double, maxY: Double) {
        (
            minX: min(northWestWorld.x, southWestWorld.x),
            maxX: max(northEastWorld.x, southWestWorld.x),
            minY: min(southWestWorld.y, northWestWorld.y),
            maxY: max(southWestWorld.y, northWestWorld.y)
        )
    }

    /// Returns image coordinates normalized to image bounds. Values may fall outside 0...1 when a source profile's anchor lies beyond the image edge.
    func normalizedPoint(x: Double, y: Double) -> CGPoint {
        let worldWidth = northEastWorld.x - northWestWorld.x
        let worldHeight = southWestWorld.y - northWestWorld.y
        guard worldWidth.isFinite, worldHeight.isFinite,
              abs(worldWidth) > .ulpOfOne, abs(worldHeight) > .ulpOfOne,
              imageWidth > 0, imageHeight > 0,
              x.isFinite, y.isFinite else { return .zero }

        let u = (x - northWestWorld.x) / worldWidth
        let v = (y - northWestWorld.y) / worldHeight
        let imageX = northWestImage.x + u * (northEastImage.x - northWestImage.x)
        let imageY = northWestImage.y + v * (southWestImage.y - northWestImage.y)
        // Do not clamp: satellite profile anchors intentionally extend beyond
        // the image edge, and clamping would distort their affine calibration.
        return CGPoint(x: imageX / imageWidth, y: imageY / imageHeight)
    }
}
