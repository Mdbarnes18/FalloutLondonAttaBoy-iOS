import SwiftUI

@main
struct FalloutCompanionApp: App {
    @StateObject private var appState = CompanionState()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(appState)
                .preferredColorScheme(.dark)
        }
    }
}
