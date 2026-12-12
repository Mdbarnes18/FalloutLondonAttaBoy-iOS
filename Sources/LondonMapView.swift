import SwiftUI
import UIKit

struct LondonMapView: View {
    @EnvironmentObject private var state: AttaBoyState
    @State private var showingTravelConfirm = false
    @State private var selectedTravelLocation: LiveMapLocation?
    @State private var mapImage: UIImage?
    @State private var loadedMapImageKey = ""

    private var mapImageKey: String { "\(state.gameWorld.rawValue)/\(state.selectedMapProfileID)" }

    private var plottedLocations: [LiveMapLocation] {
        state.liveMapLocations.filter { $0.visible || $0.discovered }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 15) {
                    ScreenHeader(title: state.gameWorld.mapTitle, subtitle: "LIVE GAME WORLD & LOCAL MAP")
                    PipPanel(title: "PLAYER POSITION") {
                        if let position = state.playerPosition {
                            HStack {
                                coordinate("X", value: position.x)
                                coordinate("Y", value: position.y)
                                coordinate("ROT", value: position.rotation)
                            }
                        } else {
                            Text(state.isLiveData ? "PLAYER POSITION NOT PRESENT IN CURRENT DATABASE" : "CONNECT TO THE SELECTED GAME TO READ PLAYER POSITION")
                                .font(.system(size: 9, design: .monospaced)).foregroundStyle(PipTheme.muted)
                        }
                        HStack(spacing: 7) {
                            Button("REQUEST LOCAL MAP") { state.requestLocalMapSnapshot() }
                                .font(.system(size: 8, weight: .black, design: .monospaced))
                                .buttonStyle(.borderedProminent).tint(PipTheme.amber)
                            Button("MARK PLAYER") {
                                if let position = state.playerPosition {
                                    state.setCustomMapMarker(x: position.x, y: position.y)
                                }
                            }
                            .font(.system(size: 8, weight: .bold, design: .monospaced))
                            .buttonStyle(.bordered).tint(PipTheme.amber)
                            .disabled(!state.hasPlayerPosition)
                            Button("CLEAR MARKER") { state.clearCustomMapMarker() }
                                .font(.system(size: 8, weight: .bold, design: .monospaced))
                                .buttonStyle(.bordered).tint(PipTheme.amber)
                        }
                    }

                    PipPanel(title: "LOCAL MAP SNAPSHOT") {
                        if let map = state.localMap, let image = makeImage(map) {
                            VStack(spacing: 8) {
                                GeometryReader { proxy in
                                    ZStack(alignment: .topLeading) {
                                        Image(uiImage: image)
                                            .resizable()
                                            .interpolation(.none)
                                            .frame(width: proxy.size.width, height: proxy.size.height)
                                        if let player = state.playerPosition,
                                           let point = localMapPoint(playerX: player.x, playerY: player.y, map: map) {
                                            ZStack {
                                                Circle().fill(PipTheme.background.opacity(0.85)).frame(width: 24, height: 24)
                                                Image(systemName: "location.north.fill")
                                                    .font(.system(size: 13, weight: .black))
                                                    .foregroundStyle(PipTheme.amber)
                                            }
                                            .position(x: point.x * proxy.size.width, y: point.y * proxy.size.height)
                                            .shadow(color: .black, radius: 3)
                                        }
                                    }
                                }
                                .aspectRatio(CGFloat(map.width) / CGFloat(map.height), contentMode: .fit)
                                Text("\(map.width) × \(map.height) · \(map.pixels.count) PIXELS")
                                    .font(.system(size: 8, design: .monospaced)).foregroundStyle(PipTheme.muted)
                            }
                        } else {
                            Text("NO LOCAL MAP SNAPSHOT RECEIVED. REQUEST ONE WHILE CONNECTED IN-GAME.")
                                .font(.system(size: 9, design: .monospaced)).foregroundStyle(PipTheme.muted)
                        }
                    }

                    PipPanel(title: "OFFLINE WORLD MAP // \(state.gameWorld == .london ? "LONDON" : "COMMONWEALTH")") {
                        let profiles = MapTextureProfile.profiles(for: state.gameWorld)
                        let selectedProfile = MapTextureProfile.profile(id: state.selectedMapProfileID, for: state.gameWorld) ?? profiles[0]
                        VStack(alignment: .leading, spacing: 9) {
                            if profiles.count > 1 {
                                Picker("MAP STYLE", selection: Binding(
                                    get: { state.selectedMapProfileID },
                                    set: { state.selectMapProfile($0) }
                                )) {
                                    ForEach(profiles) { profile in
                                        Text(profile.label).tag(profile.id)
                                    }
                                }
                                .pickerStyle(.menu)
                                .tint(PipTheme.amber)
                            } else {
                                Text(selectedProfile.label.uppercased())
                                    .font(.system(size: 8, weight: .bold, design: .monospaced))
                                    .foregroundStyle(PipTheme.muted)
                            }

                            if let image = mapImage,
                               loadedMapImageKey == mapImageKey,
                               let cgImage = image.cgImage {
                                let transform = selectedProfile.transform(
                                    imageWidth: Double(cgImage.width),
                                    imageHeight: Double(cgImage.height)
                                )
                                GeometryReader { proxy in
                                    ZStack(alignment: .topLeading) {
                                        Image(uiImage: image)
                                            .resizable()
                                            .interpolation(.high)
                                            .frame(width: proxy.size.width, height: proxy.size.height)

                                        ForEach(plottedLocations) { location in
                                            let point = plotPoint(x: location.x, y: location.y, size: proxy.size, transform: transform)
                                            Button {
                                                selectedTravelLocation = location
                                                showingTravelConfirm = true
                                            } label: {
                                                VStack(spacing: 2) {
                                                    Image(systemName: location.cleared ? "checkmark.circle.fill" : "mappin.circle.fill")
                                                        .font(.system(size: 17, weight: .bold))
                                                    Text(location.name.uppercased())
                                                        .font(.system(size: 7, weight: .black, design: .monospaced))
                                                        .lineLimit(1)
                                                        .fixedSize()
                                                }
                                                .foregroundStyle(location.discovered ? PipTheme.pale : PipTheme.amber)
                                                .padding(3)
                                                .background(PipTheme.background.opacity(0.88), in: RoundedRectangle(cornerRadius: 3))
                                            }
                                            .buttonStyle(.plain)
                                            .position(point)
                                        }

                                        if let player = state.playerPosition {
                                            let point = plotPoint(x: player.x, y: player.y, size: proxy.size, transform: transform)
                                            VStack(spacing: 2) {
                                                Image(systemName: "location.north.circle.fill")
                                                    .font(.system(size: 22, weight: .black))
                                                Text("YOU")
                                                    .font(.system(size: 7, weight: .black, design: .monospaced))
                                            }
                                            .foregroundStyle(PipTheme.amber)
                                            .shadow(color: .black, radius: 3)
                                            .position(point)
                                            .allowsHitTesting(false)
                                        }
                                    }
                                    .clipped()
                                }
                                .aspectRatio(CGFloat(cgImage.width) / CGFloat(cgImage.height), contentMode: .fit)
                                Text("\(cgImage.width) × \(cgImage.height) · \(plottedLocations.count) MARKED LOCATIONS")
                                    .font(.system(size: 8, design: .monospaced))
                                    .foregroundStyle(PipTheme.muted)
                            } else {
                                Text(loadedMapImageKey == mapImageKey
                                    ? "MAP TEXTURE NOT FOUND IN THE APP BUNDLE."
                                    : "LOADING OFFLINE MAP TEXTURE…")
                                    .font(.system(size: 9, design: .monospaced))
                                    .foregroundStyle(PipTheme.muted)
                                    .frame(maxWidth: .infinity, minHeight: 150)
                            }
                            Text("WORLD MAP TEXTURE · PLAYER AND DISCOVERED LOCATION MARKERS USE THE SELECTED MAP PROFILE'S CALIBRATION.")
                                .font(.system(size: 8, design: .monospaced))
                                .foregroundStyle(PipTheme.muted)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }

                    if !state.liveMapLocations.isEmpty {
                        PipPanel(title: "GAME LOCATION REGISTER // \(state.liveMapLocations.count)") {
                            ForEach(state.liveMapLocations) { location in
                                HStack(spacing: 8) {
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(location.name.uppercased())
                                            .font(.system(size: 9, weight: .bold, design: .monospaced))
                                            .foregroundStyle(PipTheme.pale)
                                        Text("\(location.visible ? "VISIBLE" : location.discovered ? "DISCOVERED" : "UNDISCOVERED") · \(location.cleared ? "CLEARED" : "NOT CLEARED") · X \(Int(location.x)) Y \(Int(location.y))")
                                            .font(.system(size: 7, design: .monospaced)).foregroundStyle(PipTheme.muted)
                                    }
                                    Spacer()
                                    Button("TRAVEL") {
                                        selectedTravelLocation = location
                                        showingTravelConfirm = true
                                    }
                                    .font(.system(size: 8, weight: .black, design: .monospaced))
                                    .buttonStyle(.bordered).tint(PipTheme.amber)
                                    .disabled(!location.discovered && !location.visible)
                                }.padding(.vertical, 5)
                            }
                        }
                    }

                    if let status = state.lastActionStatus {
                        Text(status).font(.system(size: 8, design: .monospaced)).foregroundStyle(PipTheme.amber)
                    }
                }.padding(16)
            }
            .background(PipTheme.background)
            .toolbar(.hidden, for: .navigationBar)
            .confirmationDialog(
                "Fast travel to \(selectedTravelLocation?.name ?? "this location")?",
                isPresented: $showingTravelConfirm,
                titleVisibility: .visible
            ) {
                Button("FAST TRAVEL", role: .destructive) {
                    if let selectedTravelLocation { state.fastTravel(to: selectedTravelLocation) }
                }
                Button("CANCEL", role: .cancel) { selectedTravelLocation = nil }
            } message: {
                Text("The game will move your character. The request is subject to the game's fast-travel rules.")
            }
            .task(id: mapImageKey) {
                let profiles = MapTextureProfile.profiles(for: state.gameWorld)
                let profile = MapTextureProfile.profile(id: state.selectedMapProfileID, for: state.gameWorld) ?? profiles[0]
                let url = Bundle.main.url(
                    forResource: profile.resourceName,
                    withExtension: profile.fileExtension,
                    subdirectory: "Maps/\(profile.directoryName)"
                )
                mapImage = url.flatMap { UIImage(contentsOfFile: $0.path) }
                loadedMapImageKey = mapImageKey
            }
        }
    }

    private func coordinate(_ title: String, value: Double) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title).font(.system(size: 8, weight: .bold, design: .monospaced)).foregroundStyle(PipTheme.muted)
            Text(String(format: "%.2f", value)).font(.system(size: 12, weight: .bold, design: .monospaced)).foregroundStyle(PipTheme.pale)
        }.frame(maxWidth: .infinity, alignment: .leading)
    }

    private func plotPoint(x: Double, y: Double, size: CGSize, transform: MapCoordinateTransform) -> CGPoint {
        let point = transform.normalizedPoint(x: x, y: y)
        return CGPoint(
            x: point.x * size.width,
            y: point.y * size.height
        )
    }

    private func localMapPoint(playerX: Double, playerY: Double, map: PipboyLocalMapUpdate) -> CGPoint? {
        let nw = SIMD2<Double>(Double(map.northWest.x), Double(map.northWest.y))
        let east = SIMD2<Double>(Double(map.northEast.x) - nw.x, Double(map.northEast.y) - nw.y)
        let south = SIMD2<Double>(Double(map.southWest.x) - nw.x, Double(map.southWest.y) - nw.y)
        let delta = SIMD2<Double>(playerX - nw.x, playerY - nw.y)
        let determinant = east.x * south.y - east.y * south.x
        guard abs(determinant) > 0.000001 else { return nil }
        let u = (delta.x * south.y - delta.y * south.x) / determinant
        let v = (east.x * delta.y - east.y * delta.x) / determinant
        guard u.isFinite, v.isFinite, (0...1).contains(u), (0...1).contains(v) else { return nil }
        return CGPoint(x: CGFloat(u), y: CGFloat(v))
    }

    private func makeImage(_ map: PipboyLocalMapUpdate) -> UIImage? {
        guard map.width > 0, map.height > 0,
              map.width <= 4096, map.height <= 4096,
              map.pixels.count == map.width * map.height,
              let provider = CGDataProvider(data: map.pixels as CFData) else { return nil }
        var palette = [UInt8]()
        palette.reserveCapacity(256 * 3)
        for index in 0..<256 {
            palette.append(UInt8(index / 4))
            palette.append(UInt8(index))
            palette.append(UInt8(index / 2))
        }
        guard let colorSpace = palette.withUnsafeBufferPointer({ buffer in
            CGColorSpace(
                indexedBaseSpace: CGColorSpaceCreateDeviceRGB(),
                last: 255,
                colorTable: buffer.baseAddress!
            )
        }) else { return nil }
        guard let cgImage = CGImage(
            width: map.width, height: map.height,
            bitsPerComponent: 8, bitsPerPixel: 8,
            bytesPerRow: map.width,
            space: colorSpace,
            bitmapInfo: CGBitmapInfo(rawValue: 0),
            provider: provider, decode: nil,
            shouldInterpolate: false, intent: .defaultIntent
        ) else { return nil }
        return UIImage(cgImage: cgImage)
    }
}
