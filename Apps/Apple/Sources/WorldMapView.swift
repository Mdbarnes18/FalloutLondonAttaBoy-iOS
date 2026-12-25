import SwiftUI
import UIKit

struct WorldMapView: View {
    @EnvironmentObject private var state: CompanionState
    @Environment(\.scenePhase) private var scenePhase
    @State private var retry = 0
    @State private var showingTravelConfirm = false
    @State private var selectedID: UInt32?
    @State private var image: UIImage?
    @State private var localImage: UIImage?
    @State private var loaded = false
    @State private var local = false
    @State private var query = ""
    @State private var note = ""
    @State private var scale: CGFloat = 1
    @State private var pan = CGSize.zero
    @State private var focus: CGPoint?
    @GestureState private var drag = CGSize.zero
    @GestureState private var pinch: CGFloat = 1
    @State private var limit = 20
    private var profile: MapTextureProfile {
        MapTextureProfile.profile(id: state.selectedMapProfileID, for: state.gameWorld) ?? MapTextureProfile.profiles(for: state.gameWorld)[0]
    }
    private var player: MapPlayer? { local ? state.map.localPlayer : state.map.worldPlayer }
    private var places: [LiveMapLocation] { local ? state.map.localPins : state.map.worldPins }
    private var selection: LiveMapLocation? { places.first { $0.id == selectedID } }
    private var noteKey: String {
        let layer = local ? "local_\(state.map.cell)_" : ""
        return "note_\(state.worldName)_\(layer)\(selection?.name ?? "")"
    }

    // Never plot world coordinates on an interior tile. If the character has
    // left an old tile, switch to the current live grid while waiting for a new one.
    private var tile: PipboyLocalMapUpdate? { local ? usableLocalTile : nil }
    private var usableLocalTile: PipboyLocalMapUpdate? {
        guard let tile = state.localMap else { return nil }
        if let p = state.map.localPlayer, LocalFrame(tile).project(p.x, p.y) == nil,
           state.map.grid?.project(p.x, p.y) != nil { return nil }
        return tile
    }
    private var transition: String? { state.isLiveData ? state.map.phase.message : nil }
    private var pending: LocalMapRequest? {
        LocalMapRequest.pending(local: local, live: state.isLiveData && scenePhase == .active,
                                map: state.map, hasTile: tile != nil, retry: retry)
    }

    @MainActor private func refreshLocalMap() async {
        guard let request = pending else { return }
        for delay in LocalMapRequest.delaysMS {
            do { try await Task.sleep(nanoseconds: delay * 1_000_000) } catch { return }
            guard !Task.isCancelled, pending == request else { return }
            state.requestLocalMapSnapshot(revision: request.revision)
        }
    }

    private var axes: LocalFrame? { tile.map { LocalFrame($0) } ?? state.map.grid }
    private var texture: UIImage? { local ? (tile == nil ? nil : localImage) : image }
    private var layerTitle: String { local ? (tile == nil ? "LOCAL GRID" : "LOCAL SNAPSHOT") : profile.label }
    private func project(_ x: Double, _ y: Double) -> CGPoint? {
        if local { return axes?.project(x, y) }
        guard let cg = image?.cgImage else { return nil }
        let transform = profile.transform(imageWidth: Double(cg.width), imageHeight: Double(cg.height))
        let point = transform.normalizedPoint(x: x, y: y)
        return (0...1).contains(point.x) && (0...1).contains(point.y) ? point : nil
    }
    private var playerPoint: CGPoint? { player.flatMap { project($0.x, $0.y) } }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                ScreenHeader(title: "MAP", subtitle: state.worldName + "  /  " + layerTitle)
                controls
                if let transition {
                    Text(transition).frame(maxWidth: .infinity, minHeight: 140)
                } else {
                    TwinPanels {
                        viewport
                        HStack {
                            Button("−") { scale = max(1, scale / 1.5) }.disabled(scale <= 1)
                            Button("RESET") { resetView() }
                            Button("+") { scale = min(8, scale * 1.5) }.disabled(scale >= 8)
                            Button("FIND ME") { if let point = playerPoint { center(on: point) } }.disabled(playerPoint == nil)
                        }
                        legend
                    } second: {
                        positionPanel
                        register
                    }
                }
            }.padding(12)
        }
        .confirmationDialog("Travel to \(selection?.name ?? "this location")?", isPresented: $showingTravelConfirm, titleVisibility: .visible) {
            Button("TRAVEL", role: .destructive) { if let selection, !local { state.fastTravel(to: selection) } }
            Button("CANCEL", role: .cancel) {}
        }
        .onChange(of: scale) { _, value in if value <= 1 { resetView() } }
        .onChange(of: local) { _, _ in clearSelection() }
        .onChange(of: state.map.revision) { _, _ in clearSelection() }
        .task(id: pending) { await refreshLocalMap() }
        .onChange(of: query) { _, _ in limit = 20 }
        .onChange(of: selectedID) { _, _ in note = UserDefaults.standard.string(forKey: noteKey) ?? "" }
        .task(id: state.tileRevision) { localImage = state.localMap.flatMap(makeImage) }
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

    private var controls: some View {
        VStack {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack {
                    Button("WORLD") { local = false }.tint(!local ? PipTheme.pale : PipTheme.amber)
                    Button("LOCAL") { local = true }.tint(local ? PipTheme.pale : PipTheme.amber)
                    Button("REQUEST LOCAL") {
                        local = true
                        resetView()
                        if usableLocalTile == nil { retry &+= 1 }
                        else { state.requestLocalMapSnapshot(revision: state.map.revision, manual: true) }
                    }.disabled(!state.isLiveData || transition != nil)
                    Button("CHANGE WORLD") { state.showingSettings = true }
                }
            }
            if !local && state.gameWorld == .commonwealth {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack {
                        ForEach(MapTextureProfile.commonwealth) { p in
                            Button(p.label.uppercased()) { state.selectMapProfile(p.id) }
                                .tint(p.id == profile.id ? PipTheme.pale : PipTheme.amber)
                        }
                    }
                }
            }
        }
    }

    private var positionPanel: some View {
        PipPanel(title: "PLAYER POSITION") {
            if !state.map.name.isEmpty { Text(state.map.name).bold() }
            if !state.map.cell.isEmpty { Text(state.map.cell) }
            if let pos = player {
                Text(String(format: "X %.1f  Y %.1f", pos.x, pos.y)).foregroundStyle(PipTheme.muted)
                if playerPoint == nil && (local || loaded) { Text("Position outside this map") }
            } else { Text("No player position available") }
            if !local {
                HStack {
                    Button("SET PIN HERE") {
                        if let pos = state.map.worldPlayer { state.setCustomMapMarker(x: pos.x, y: pos.y) }
                    }.disabled(!state.isLiveData || player == nil)
                    Button("CLEAR PIN") { state.clearCustomMapMarker() }.disabled(!state.isLiveData)
                }
            } else if tile == nil && axes != nil {
                Text(state.isLiveData ? "The grid shows your position while the game supplies a map. Request Local retries." : "Offline coordinates on a grid.").foregroundStyle(PipTheme.muted)
            }
        }
    }

    private var legend: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                PlayerBeacon(rotation: nil).scaleEffect(0.7)
                Text("YOU")
                ForEach([MapPinKind.place, .nearby, .cleared, .door, .quest, .custom].filter { kind in
                    places.contains { $0.kind == kind }
                }, id: \.rawValue) { kind in
                    MapPinSymbol(kind: kind).frame(width: 20)
                    Text(kind.rawValue)
                }
            }.font(.system(size: 11, weight: .bold, design: .monospaced))
        }
    }

    private func resetView() { pan = .zero; scale = 1; focus = nil }
    private func clearSelection() {
        selectedID = nil
        showingTravelConfirm = false
        note = ""
        query = ""
        limit = 20
        resetView()
    }
    private func center(on point: CGPoint) {
        pan = .zero
        focus = point
        scale = max(scale, 2)
    }

    private var register: some View {
        let matches = places.filter { query.isEmpty || $0.name.localizedCaseInsensitiveContains(query) }
        return PipPanel(title: "LOCATIONS · \(places.count)") {
            Field(title: "SEARCH LOCATIONS", text: $query)
            if !local && !places.contains(where: { $0.discovered }) { Text("No discovered locations reported yet.").foregroundStyle(PipTheme.muted) }
            if local && places.isEmpty { Text("No visible doors or objectives.") }
            if let selection {
                Text(selection.name).bold()
                Text(String(format: "X %.1f  Y %.1f", selection.x, selection.y))
                if project(selection.x, selection.y) == nil { Text("Outside this map") }
                if selection.kind != .custom {
                    Field(title: "LOCAL NOTE", text: $note)
                    HStack {
                        Button("SAVE NOTE") {
                            UserDefaults.standard.set(note, forKey: noteKey)
                            state.lastActionStatus = "Note saved on this device"
                        }
                        if !local && selection.discovered {
                            Button("TRAVEL") { showingTravelConfirm = true }.disabled(!state.isLiveData)
                        }
                    }
                }
            }
            ForEach(matches.prefix(limit)) { place in
                Button(place.name + "  /  " + place.kind.rawValue) {
                    selectedID = place.id
                    if let point = project(place.x, place.y) { center(on: point) }
                }
            }
            if matches.count > limit { Button("SHOW MORE") { limit += 20 } }
        }
    }

    private var viewport: some View {
        ZStack {
            PipTheme.panel
            if let texture {
                mapSurface(texture.size.width / texture.size.height) {
                    Image(uiImage: texture).resizable().interpolation(local ? .none : .high)
                }
            } else if local, let axes {
                mapSurface(axes.aspect) { CoordinateGrid() }
            } else {
                Text(local ? "Waiting for local map coordinates" : loaded ? "Map unavailable" : "Loading map…")
            }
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

    private func mapSurface<Surface: View>(_ ratio: CGFloat, @ViewBuilder surface: () -> Surface) -> some View {
        let base = surface()
        return GeometryReader { geo in
            let w = min(geo.size.width, geo.size.height * ratio)
            let h = min(geo.size.height, geo.size.width / ratio)
            let z = min(8, max(1, scale * pinch))
            let dx = shift(w, z, focus?.x, pan.width + drag.width)
            let dy = shift(h, z, focus?.y, pan.height + drag.height)
            let me = playerPoint
            ZStack {
                base.frame(width: w * z, height: h * z)
                ForEach(places) { spot in
                    if let p = project(spot.x, spot.y) {
                        Button { selectedID = spot.id } label: {
                            MapPinSymbol(kind: spot.kind, selected: spot.id == selectedID,
                                         overlappingPlayer: me.map { hypot(($0.x-p.x)*w*z, ($0.y-p.y)*h*z) < 12 } ?? false)
                                .frame(width: 36, height: 36).contentShape(Rectangle())
                        }.buttonStyle(.plain).accessibilityLabel(spot.name + ", " + spot.kind.rawValue)
                            .position(x: p.x * w * z, y: p.y * h * z)
                    }
                }
                if let me {
                    PlayerBeacon(rotation: player?.rotation)
                        .position(x: me.x * w * z, y: me.y * h * z)
                }
            }
            .frame(width: w * z, height: h * z)
            .position(x: geo.size.width / 2 + dx, y: geo.size.height / 2 + dy)
        }
    }

    private func shift(_ length: CGFloat, _ zoom: CGFloat, _ target: CGFloat?, _ drag: CGFloat) -> CGFloat {
        let bound = length * (zoom - 1) / 2
        let desired = (0.5 - (target ?? 0.5)) * length * zoom + drag
        return min(bound, max(-bound, desired))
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
