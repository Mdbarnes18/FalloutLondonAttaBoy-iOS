import CoreGraphics

/// Converts Pip-Boy world coordinates into normalized coordinates on the
/// PyPipboyApp 4K global map. Carda's London map replaces that same texture,
/// so it uses the same map-space anchor points.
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

    static let falloutGlobal = MapCoordinateTransform(
        northWestWorld: .init(x: -135_168, y: 102_400),
        northEastWorld: .init(x: 114_688, y: 102_400),
        southWestWorld: .init(x: -135_168, y: -147_456),
        northWestImage: .init(x: 138, y: 138),
        northEastImage: .init(x: 3_958, y: 138),
        southWestImage: .init(x: 138, y: 3_958),
        imageWidth: 4_096,
        imageHeight: 4_096
    )

    var worldBounds: (minX: Double, maxX: Double, minY: Double, maxY: Double) {
        (
            minX: min(northWestWorld.x, southWestWorld.x),
            maxX: max(northEastWorld.x, southWestWorld.x),
            minY: min(southWestWorld.y, northWestWorld.y),
            maxY: max(southWestWorld.y, northWestWorld.y)
        )
    }

    /// Returns image coordinates normalized to 0...1, including map margins.
    func normalizedPoint(x: Double, y: Double) -> CGPoint {
        let worldWidth = northEastWorld.x - northWestWorld.x
        let worldHeight = southWestWorld.y - northWestWorld.y
        guard worldWidth.isFinite, worldHeight.isFinite,
              abs(worldWidth) > .ulpOfOne, abs(worldHeight) > .ulpOfOne,
              x.isFinite, y.isFinite else {
            return .zero
        }

        let u = (x - northWestWorld.x) / worldWidth
        let v = (y - northWestWorld.y) / worldHeight
        let imageX = northWestImage.x + u * (northEastImage.x - northWestImage.x)
        let imageY = northWestImage.y + v * (southWestImage.y - northWestImage.y)
        return CGPoint(
            x: min(max(imageX / imageWidth, 0), 1),
            y: min(max(imageY / imageHeight, 0), 1)
        )
    }
}
