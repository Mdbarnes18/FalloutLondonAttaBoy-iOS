import SwiftUI

struct GameLinkPanel: View {
    @EnvironmentObject private var state: CompanionState
    @State private var address = ""

    var body: some View {
        PipPanel(title: "GAME LINK") {
            Text(state.demoModeEnabled ? "Offline data is read only. Turn off demo to connect." : state.connectionLabel)
            if !state.serverVersion.isEmpty { Text("GAME · \(state.serverVersion) \(state.serverLanguage)") }
            HStack {
                Button("AUTO DISCOVER") { state.discoverGame() }
                Button("DISCONNECT") { state.disconnectGame() }
            }.disabled(state.demoModeEnabled)
            Field(title: "GAME PC IP OR HOSTNAME", text: $address).keyboardType(.URL)
            HStack {
                Button("CONNECT") { state.connectToGame(host: address) }
                    .disabled(state.demoModeEnabled || address.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                if !state.connectionHost.isEmpty {
                    Button("FORGET PC") { state.forgetPC(); address = "" }
                }
            }
            Text("Allow Local Network access, use the same Wi-Fi and enable the companion service in the game.")
                .foregroundStyle(PipTheme.muted)
        }
        .onAppear { address = state.connectionHost }
        .onChange(of: state.connectionHost) { _, host in address = host }
    }
}

struct MedicalPanel: View {
    @EnvironmentObject private var state: CompanionState
    var body: some View {
        PipPanel(title: "AUTODOC") {
            HStack {
                Button("STIMPAK") { state.useStimpak() }.disabled(!state.isLiveData || !state.canStim)
                Button("RADAWAY") { state.useRadAway() }.disabled(!state.isLiveData || !state.canRad)
            }
            Toggle("AUTO-STIMPAK", isOn: Binding(get: { state.autoStimpakEnabled }, set: state.setAutoStimpakEnabled))
            Text("Trigger at \(Int((state.autoStimpakThreshold * 100).rounded()))% HP · Once until health recovers")
                .foregroundStyle(PipTheme.muted)
            Slider(value: Binding(get: { state.autoStimpakThreshold }, set: state.setAutoStimpakThreshold), in: 0.10...0.90, step: 0.05)
        }
    }
}

struct SettingsView: View {
    @EnvironmentObject private var state: CompanionState
    @AppStorage("sound") private var sound = true
    @AppStorage("scanlines") private var scanlines = true
    @AppStorage("haptics") private var haptics = true
    @State private var clearing = false
    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                ScreenHeader(title: "SETTINGS", subtitle: "GAME WORLD & DEVICE")
                TwinPanels {
                    PipPanel(title: "GAME WORLD") {
                        Picker("WORLD", selection: Binding(get: { state.gameWorld }, set: state.selectGameWorld)) {
                            Text("LONDON").tag(GameWorld.london)
                            Text("COMMONWEALTH").tag(GameWorld.commonwealth)
                        }.pickerStyle(.segmented)
                        Toggle("DEMO / SAVED DATA", isOn: Binding(get: { state.demoModeEnabled }, set: state.setDemoModeEnabled))
                        Text("Each world remembers its own PC, map style and offline snapshot.").foregroundStyle(PipTheme.muted)
                    }
                    GameLinkPanel()
                } second: {
                    PipPanel(title: "DISPLAY & FEEDBACK") {
                        Toggle("CRT SCANLINES", isOn: $scanlines)
                        Toggle("INTERFACE AUDIO", isOn: $sound)
                        Toggle("HAPTICS", isOn: $haptics)
                    }
                    MedicalPanel()
                    PipPanel(title: "OFFLINE DATA") {
                        Button("CLEAR SNAPSHOT") { clearing = true }
                            .confirmationDialog("Remove the saved \(state.worldName) snapshot from this device?", isPresented: $clearing, titleVisibility: .visible) {
                                Button("REMOVE", role: .destructive) { state.removeSnapshot() }
                            }
                        Text("Game commands require a live connection and valid game IDs. Check results in the game.").foregroundStyle(PipTheme.muted)
                    }
                }
            }.padding(12)
        }
    }
}

struct StatusView: View {
    @EnvironmentObject private var state: CompanionState
    private func percent(_ n: Double, _ maxValue: Double) -> Int {
        guard maxValue > 0 else { return 0 }
        return Int(min(9999, max(0, n / maxValue * 100)))
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                ScreenHeader(title: "STAT", subtitle: state.map.name.isEmpty ? "PLAYER STATUS" : "PLAYER STATUS  /  " + state.map.name)
                if !state.hasData {
                    TwinPanels {
                        GameLinkPanel()
                    } second: {
                        PipPanel(title: "STANDBY") {
                            Text("Open a save to see your character. Maps are available offline.")
                            HStack {
                                Button("DEMO / SAVED DATA") { state.setDemoModeEnabled(true) }
                                Button("OPEN MAP") { state.selectedTab = .map }
                            }
                        }
                    }
                } else {
                    TwinPanels {
                        vitals
                        special
                        PipPanel(title: "ACTIVE EFFECTS") {
                            if state.activeEffects.isEmpty { Text("No effects reported") }
                            ForEach(Array(state.activeEffects.enumerated()), id: \.offset) { _, effect in Text(effect) }
                        }
                    } second: {
                        LimbConditionPanel(conditions: state.limbConditions)
                        MedicalPanel()
                        PipPanel(title: "PERKS · \(state.livePerks.count)") {
                            if state.livePerks.isEmpty { Text("No perks reported") }
                            ForEach(state.livePerks) { perk in
                                Text("\(perk.name) · \(perk.rank)/\(perk.maxRank)")
                                if !perk.nextRankDescription.isEmpty { Text(perk.nextRankDescription).foregroundStyle(PipTheme.muted) }
                            }
                        }
                    }
                }
            }.padding(12)
        }
    }

    private var vitals: some View {
        PipPanel(title: "VITAL SIGNS") {
            let hp = percent(Double(state.health), Double(state.maxHealth))
            MeterRow(title: "HEALTH · \(state.health)/\(state.maxHealth)", value: hp, color: hp < 30 ? PipTheme.danger : PipTheme.amber)
            MeterRow(title: "ACTION POINTS · \(state.actionPoints)/\(state.maxActionPoints)",
                     value: percent(Double(state.actionPoints), Double(state.maxActionPoints)))
            MeterRow(title: "RADIATION", value: state.radiation, color: state.radiation >= 40 ? PipTheme.danger : PipTheme.amber)
            MeterRow(title: String(format: "CARRY WEIGHT · %.1f/%.1f", state.carriedWeight, state.maxWeight),
                     value: percent(state.carriedWeight, state.maxWeight))
            MeterRow(title: "XP · LEVEL \(state.level)", value: Int(state.xpProgress * 100))
            Text("PERK POINTS \(state.perkPoints)   /   CAPS \(state.caps)").bold().foregroundStyle(PipTheme.amber)
        }
    }

    private var special: some View {
        PipPanel(title: "S.P.E.C.I.A.L.") {
            HStack(spacing: 1) {
                ForEach(Array(SpecialStat.all.enumerated()), id: \.offset) { index, stat in
                    VStack(spacing: 5) {
                        Text(stat.name).font(.system(size: 11, weight: .bold, design: .monospaced)).foregroundStyle(PipTheme.muted)
                        Text(String(state.specialValues[index])).font(.system(size: 20, weight: .bold, design: .monospaced))
                    }.frame(maxWidth: .infinity)
                }
            }
        }
    }
}
