import SwiftUI

struct RadioView: View {
    @EnvironmentObject private var state: CompanionState
    var body: some View {
        let stations = state.liveRadioStations
        let active = stations.first(where: \.active)
        ScrollView {
            VStack(spacing: 12) {
                ScreenHeader(title: "RADIO", subtitle: "IN-GAME RADIO CONTROL")
                TwinPanels {
                    PipPanel(title: "TUNER") {
                        Text(active?.frequency ?? "—").font(.system(size: 40, weight: .bold, design: .monospaced))
                        Text(active?.name.uppercased() ?? "NO ACTIVE STATION")
                            .font(.system(size: 16, weight: .bold, design: .monospaced)).foregroundStyle(PipTheme.amber)
                        Text("Audio and volume are controlled by the game.").foregroundStyle(PipTheme.muted)
                    }
                } second: {
                    PipPanel(title: "STATIONS · \(stations.count)") {
                        if stations.isEmpty { Text(state.hasData ? "No stations received" : "Waiting for a game connection") }
                        ForEach(stations) { station in
                            Button { state.toggleLiveRadio(station) } label: {
                                HStack {
                                    Text(station.frequency)
                                    Text(station.name)
                                    Spacer()
                                    Text(station.active ? "ON" : station.inRange ? "TUNE" : "OUT OF RANGE").bold()
                                }.frame(minHeight: 35)
                            }.disabled(!state.isLiveData || !(station.active || station.inRange))
                        }
                    }
                }
            }.padding(12)
        }
    }
}
