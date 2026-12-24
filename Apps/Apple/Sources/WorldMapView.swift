import SwiftUI
import UIKit

struct WorldMapView: View {
    @EnvironmentObject private var state: CompanionState
    @State private var showingTravelConfirm = false
    @State private var selectedID: UInt32?
    @State private var image: UIImage?
    @State private var loaded = false
    @State private var mode = "WORLD"
    @State private var query = ""
    @State private var note = ""
    @State private var scale: CGFloat = 1
    @State private var pan = CGSize.zero
    @GestureState private var drag = CGSize.zero
    @GestureState private var pinch: CGFloat = 1
    @State private var limit = 20
    private var profile: MapTextureProfile {
        MapTextureProfile.profile(id: state.selectedMapProfileID, for: state.gameWorld) ?? MapTextureProfile.profiles(for: state.gameWorld)[0]
    }
    private var places: [LiveMapLocation] { state.liveMapLocations.filter { $0.discovered || $0.visible } }
    private var selection: LiveMapLocation? { places.first { $0.id == selectedID } }
    private var noteKey: String { "note_\(state.worldName)_\(selection?.name ?? "")" }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                ScreenHeader(title: "MAP", subtitle: state.worldName + "  /  " + (mode == "LOCAL" ? "LOCAL SNAPSHOT" : profile.label))
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack {
                        Button("WORLD") { mode = "WORLD" }
                        Button("LOCAL") { mode = "LOCAL" }
                        Button("REQUEST LOCAL") { state.requestLocalMapSnapshot(); mode = "LOCAL" }.disabled(!state.isLiveData)
                        Button("CHANGE WORLD") { state.showingSettings = true }
                    }
                }
                if mode == "WORLD" && state.gameWorld == .commonwealth {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack {
                            ForEach(MapTextureProfile.commonwealth) { p in
                                Button(p.label.uppercased()) { state.selectMapProfile(p.id) }
                                    .tint(p.id == profile.id ? PipTheme.pale : PipTheme.amber)
                            }
                        }
                    }
                }
                TwinPanels {
                    viewport
                    HStack {
                        Button("−") { scale = max(1, scale / 1.5) }.disabled(scale <= 1)
                        Button("RESET") { resetView() }
                        Button("+") { scale = min(8, scale * 1.5) }.disabled(scale >= 8)
                    }
                } second: {
                    PipPanel(title: "PLAYER POSITION") {
                        if let pos = state.playerPosition {
                            Text(String(format: "X %.1f  Y %.1f", pos.x, pos.y))
                        } else { Text("No player position available") }
                        HStack {
                            Button("MARK PLAYER") {
                                if let pos = state.playerPosition { state.setCustomMapMarker(x: pos.x, y: pos.y) }
                            }.disabled(!state.isLiveData || !state.hasPlayerPosition)
                            Button("CLEAR MARKER") { state.clearCustomMapMarker() }.disabled(!state.isLiveData)
                        }
                    }
                    register
                }
            }.padding(12)
        }
        .confirmationDialog("Travel to \(selection?.name ?? "this location")?", isPresented: $showingTravelConfirm, titleVisibility: .visible) {
            Button("TRAVEL", role: .destructive) { if let selection { state.fastTravel(to: selection) } }
            Button("CANCEL", role: .cancel) {}
        }
        .onChange(of: scale) { _, value in if value <= 1 { pan = .zero } }
        .onChange(of: mode) { _, _ in resetView() }
        .onChange(of: selectedID) { _, _ in note = UserDefaults.standard.string(forKey: noteKey) ?? "" }
        .task(id: state.worldName + profile.id) {
            resetView()
            loaded = false
            image = nil
            let url = Bundle.main.url(forResource: profile.resourceName, withExtension: profile.fileExtension,
                                      subdirectory: "Maps/\(profile.directoryName)")
            let bytes = await Task.detached(priority: .utility) { url.flatMap { try? Data(contentsOf: $0) } }.value
            guard !Task.isCancelled else { return }
            image = bytes.flatMap { UIImage(data: $0) }
            loaded = true
        }
    }

    private func resetView() { pan = .zero; scale = 1 }

    private var register: some View {
        let matches = places.filter { query.isEmpty || $0.name.localizedCaseInsensitiveContains(query) }
        return PipPanel(title: "LOCATIONS · \(places.count)") {
            Field(title: "SEARCH LOCATIONS", text: $query)
            if places.isEmpty { Text("Discovered locations appear when the game sends them.") }
            if let selection {
                Text(selection.name).bold()
                Field(title: "LOCAL NOTE", text: $note)
                HStack {
                    Button("SAVE NOTE") {
                        UserDefaults.standard.set(note, forKey: noteKey)
                        state.lastActionStatus = "Note saved on this device"
                    }
                    Button("TRAVEL") { showingTravelConfirm = true }
                        .disabled(!selection.discovered || !state.isLiveData)
                }
            }
            ForEach(matches.prefix(limit)) { place in
                Button(place.name + (place.cleared ? "  /  CLEARED" : "")) {
                    selectedID = place.id
                    mode = "WORLD"
                }
            }
            if matches.count > limit { Button("SHOW MORE") { limit += 20 } }
        }
    }

    private var viewport: some View {
        ZStack {
            PipTheme.panel
            Group {
                if mode == "LOCAL" {
                    if let map = state.localMap, let local = makeImage(map) {
                        Image(uiImage: local).resizable().interpolation(.none).scaledToFit()
                            .overlay {
                                if let pos = state.playerPosition, let point = localMapPoint(playerX: pos.x, playerY: pos.y, map: map) {
                                    GeometryReader { geo in
                                        Circle().fill(PipTheme.amber).frame(width: 12, height: 12)
                                            .position(x: point.x * geo.size.width, y: point.y * geo.size.height)
                                    }
                                }
                            }
                    } else { Text("No local map received") }
                } else if let image, let cg = image.cgImage {
                    let transform = profile.transform(imageWidth: Double(cg.width), imageHeight: Double(cg.height))
                    Image(uiImage: image).resizable().scaledToFit().overlay {
                        GeometryReader { geo in
                            ForEach(places) { place in
                                Button { selectedID = place.id } label: {
                                    Circle().fill(place.id == selectedID ? PipTheme.danger : place.cleared ? PipTheme.muted : PipTheme.amber)
                                        .frame(width: 8, height: 8).overlay(Circle().stroke(PipTheme.background, lineWidth: 2))
                                        .padding(5).contentShape(Rectangle())
                                }.buttonStyle(.plain).accessibilityLabel(place.name)
                                    .scaleEffect(1 / scale)
                                    .position(plotPoint(x: place.x, y: place.y, size: geo.size, transform: transform))
                            }
                            if let pos = state.playerPosition {
                                Circle().fill(PipTheme.pale).frame(width: 13, height: 13)
                                    .overlay(Circle().stroke(PipTheme.background, lineWidth: 3))
                                    .scaleEffect(1 / scale)
                                    .position(plotPoint(x: pos.x, y: pos.y, size: geo.size, transform: transform))
                            }
                        }
                    }
                } else { Text(loaded ? "Map unavailable" : "Loading map…") }
            }
            .scaleEffect(min(8, max(1, scale * pinch)))
            .offset(x: pan.width + drag.width, y: pan.height + drag.height)
        }
        .aspectRatio(1, contentMode: .fit).clipped().contentShape(Rectangle())
        .simultaneousGesture(MagnifyGesture().updating($pinch) { value, state, _ in state = value.magnification }
            .onEnded { scale = min(8, max(1, scale * $0.magnification)) })
        .simultaneousGesture(DragGesture().updating($drag) { value, state, _ in
            if scale > 1 { state = value.translation }
        }.onEnded { value in
            if scale > 1 {
                pan.width += value.translation.width
                pan.height += value.translation.height
            }
        })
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
            palette.append(UInt8(index))
            palette.append(UInt8(index * 176 / 255))
            palette.append(UInt8(index * 61 / 255))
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
