import Foundation

/// A selectable offline global-map texture and its source-defined pixel anchors.
struct MapTextureProfile: Identifiable, Equatable {
    let id: String
    let label: String
    let resourceName: String
    let fileExtension: String
    let directoryName: String
    let colorable: Bool
    let northWestImage: MapCoordinateTransform.MapPoint
    let northEastImage: MapCoordinateTransform.MapPoint
    let southWestImage: MapCoordinateTransform.MapPoint

    func transform(imageWidth: Double, imageHeight: Double) -> MapCoordinateTransform {
        MapCoordinateTransform(
            northWestWorld: MapCoordinateTransform.falloutNorthWest,
            northEastWorld: MapCoordinateTransform.falloutNorthEast,
            southWestWorld: MapCoordinateTransform.falloutSouthWest,
            northWestImage: northWestImage,
            northEastImage: northEastImage,
            southWestImage: southWestImage,
            imageWidth: imageWidth,
            imageHeight: imageHeight
        )
    }

    static let london: [MapTextureProfile] = [
        MapTextureProfile(
            id: "greyscale-4k", label: "Greyscale Map (4K)",
            resourceName: "mapgreyscale-4k", fileExtension: "png",
            directoryName: "London", colorable: true,
            northWestImage: .init(x: 138, y: 138),
            northEastImage: .init(x: 3_958, y: 138),
            southWestImage: .init(x: 138, y: 3_958)
        )
    ]

    static let commonwealth: [MapTextureProfile] = [
        MapTextureProfile(id: "default", label: "Original Map", resourceName: "mapgreyscale", fileExtension: "png", directoryName: "Commonwealth", colorable: true, northWestImage: .init(x: 69, y: 69), northEastImage: .init(x: 1_979, y: 69), southWestImage: .init(x: 69, y: 1_979)),
        MapTextureProfile(id: "defaultcolor", label: "Original Map (Color)", resourceName: "mapcolor", fileExtension: "png", directoryName: "Commonwealth", colorable: false, northWestImage: .init(x: 69, y: 69), northEastImage: .init(x: 1_979, y: 69), southWestImage: .init(x: 69, y: 1_979)),
        MapTextureProfile(id: "greyscale-4k", label: "Greyscale Map (4K)", resourceName: "mapgreyscale-4k", fileExtension: "png", directoryName: "Commonwealth", colorable: true, northWestImage: .init(x: 138, y: 138), northEastImage: .init(x: 3_958, y: 138), southWestImage: .init(x: 138, y: 3_958)),
        MapTextureProfile(id: "threadlevel-4k", label: "Thread-Level Map (4K)", resourceName: "mapthreatlevel-4k", fileExtension: "png", directoryName: "Commonwealth", colorable: false, northWestImage: .init(x: 138, y: 138), northEastImage: .init(x: 3_958, y: 138), southWestImage: .init(x: 138, y: 3_958)),
        MapTextureProfile(id: "satview", label: "Satellite View", resourceName: "satview", fileExtension: "jpg", directoryName: "Commonwealth", colorable: true, northWestImage: .init(x: -58, y: 454), northEastImage: .init(x: 3_852, y: 454), southWestImage: .init(x: -58, y: 4_350)),
        MapTextureProfile(id: "satview-color", label: "Satellite View (Color)", resourceName: "satview-color", fileExtension: "jpg", directoryName: "Commonwealth", colorable: false, northWestImage: .init(x: -58, y: 454), northEastImage: .init(x: 3_852, y: 454), southWestImage: .init(x: -58, y: 4_350))
    ]

    static func profiles(for world: GameWorld) -> [MapTextureProfile] {
        world == .commonwealth ? commonwealth : london
    }

    static func defaultProfileID(for world: GameWorld) -> String {
        world == .commonwealth ? "default" : "greyscale-4k"
    }

    static func profile(id: String, for world: GameWorld) -> MapTextureProfile? {
        profiles(for: world).first { $0.id == id }
    }
}
