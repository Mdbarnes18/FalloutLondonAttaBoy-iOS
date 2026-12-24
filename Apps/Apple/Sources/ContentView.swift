import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var state: CompanionState
    @Environment(\.scenePhase) private var phase
    @AppStorage("scanlines") private var scanlines = true
    @State private var bootComplete = false

    var body: some View {
        ZStack {
            PipTheme.background.ignoresSafeArea()
            if bootComplete {
                GeometryReader { geo in
                    let wide = geo.size.width >= 740
                    let compact = geo.size.height < 440
                    VStack(spacing: 0) {
                        HStack(spacing: 8) {
                            Image("CompanionMark").resizable().frame(width: 30, height: 30)
                            Text("FALLOUT COMPANION").font(.system(size: wide ? 19 : 14, weight: .bold, design: .monospaced))
                                .lineLimit(1).minimumScaleFactor(0.75)
                            Spacer(minLength: 2)
                            if wide { Text(state.worldName).foregroundStyle(PipTheme.muted) }
                            Button(state.showingSettings ? "DONE" : "SETTINGS") {
                                state.click()
                                state.showingSettings.toggle()
                            }
                            .accessibilityIdentifier("settings")
                        }.padding(.horizontal, 5).frame(minHeight: 44)
                        HStack {
                            Text("●  " + state.connectionLabel)
                                .foregroundStyle(isError ? PipTheme.danger : state.isLiveData ? PipTheme.amber : PipTheme.muted)
                                .lineLimit(2)
                            Spacer(minLength: 2)
                            Text((wide ? "" : state.worldName + "  /  ") + state.sourceLabel).fixedSize()
                        }
                        .font(.system(size: 11, weight: .bold, design: .monospaced))
                        .padding(8).background(PipTheme.panel)
                        if let status = state.lastActionStatus {
                            Text(status).font(.system(size: 12, design: .monospaced)).lineLimit(2)
                                .padding(6).frame(maxWidth: .infinity, alignment: .leading)
                                .foregroundStyle(PipTheme.pale).onTapGesture { state.lastActionStatus = nil }
                        }
                        destination
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                            .id(state.worldName + (state.demoModeEnabled ? "-demo" : "-live"))
                        HStack(spacing: 3) {
                            ForEach(AppTab.allCases) { tab in
                                let selected = tab == state.selectedTab && !state.showingSettings
                                Button {
                                    state.selectedTab = tab
                                    state.showingSettings = false
                                    CompanionAudio.shared.play("menu_navigate")
                                } label: {
                                    VStack(spacing: 3) {
                                        if !compact {
                                            TabIcon(tab: tab, selected: selected).frame(width: 23, height: 23)
                                        }
                                        Text(tab.title)
                                            .font(.system(size: wide ? 13 : 10, weight: .bold, design: .monospaced))
                                            .lineLimit(1).minimumScaleFactor(0.65)
                                            .foregroundStyle(selected ? PipTheme.pale : PipTheme.muted)
                                        Rectangle().fill(selected ? PipTheme.amber : Color.clear).frame(width: 24, height: 2)
                                    }
                                    .frame(maxWidth: .infinity, minHeight: compact ? 44 : 62)
                                    .background(PipTheme.amber.opacity(selected ? 0.12 : 0))
                                    .overlay(RoundedRectangle(cornerRadius: 7).stroke(PipTheme.amber.opacity(selected ? 1 : 0.28)))
                                    .contentShape(Rectangle())
                                }
                                .buttonStyle(.plain).accessibilityLabel(tab.title)
                                .accessibilityIdentifier("tab-" + tab.rawValue)
                                .accessibilityAddTraits(selected ? .isSelected : [])
                            }
                        }
                    }
                    .font(.system(size: 12, weight: .bold, design: .monospaced))
                    .buttonStyle(.bordered)
                    .padding(5).frame(maxWidth: 1240)
                    .frame(maxWidth: .infinity)
                    .overlay { if scanlines { ScanlineOverlay().allowsHitTesting(false) } }
                }
            } else {
                CompanionBootView { bootComplete = true }
            }
        }
        .preferredColorScheme(.dark)
        .tint(PipTheme.amber)
        .foregroundStyle(PipTheme.amber)
        .onAppear { state.startIfNeeded() }
        .onChange(of: phase) { _, newPhase in if newPhase == .active { state.resumeIfNeeded() } }
    }

    private var isError: Bool {
        if case .failed = state.connectionState { return true }
        return false
    }

    @ViewBuilder private var destination: some View {
        if state.showingSettings { SettingsView() }
        else {
            switch state.selectedTab {
            case .status: StatusView()
            case .map: WorldMapView()
            case .inventory: InventoryView()
            case .radio: RadioView()
            case .quests: QuestView()
            case .data: DataBrowserView()
            }
        }
    }
}

private struct TabIcon: View {
    let tab: AppTab
    let selected: Bool
    var body: some View {
        Canvas { context, size in
            let scale = min(size.width, size.height) / 24
            var path = Path()
            for line in tab.strokes {
                path.move(to: CGPoint(x: line[0] * scale, y: line[1] * scale))
                for i in stride(from: 2, to: line.count, by: 2) {
                    path.addLine(to: CGPoint(x: line[i] * scale, y: line[i+1] * scale))
                }
            }
            context.stroke(path, with: .color(selected ? PipTheme.pale : PipTheme.amber),
                           style: StrokeStyle(lineWidth: scale * 1.85, lineCap: .round, lineJoin: .round))
        }
    }
}

private struct ScanlineOverlay: View {
    var body: some View {
        Canvas { context, size in
            var lines = Path()
            for y in stride(from: 0, to: size.height, by: 4) {
                lines.move(to: CGPoint(x: 0, y: y))
                lines.addLine(to: CGPoint(x: size.width, y: y))
            }
            context.stroke(lines, with: .color(PipTheme.amber.opacity(0.025)), lineWidth: 0.65)
        }
    }
}
