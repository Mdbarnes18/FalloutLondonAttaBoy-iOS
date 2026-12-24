import SwiftUI

struct CompanionBootView: View {
    let onComplete: () -> Void
    var body: some View {
        VStack(spacing: 14) {
            Image("CompanionMark").resizable().scaledToFit().frame(width: 94, height: 94)
            Text("FALLOUT COMPANION").font(.system(size: 24, weight: .bold, design: .monospaced))
            ProgressView().progressViewStyle(.linear).frame(width: 230)
            Text("With thanks to Bethesda and Team FOLON")
                .font(.system(size: 12, design: .monospaced)).foregroundStyle(PipTheme.pale)
                .multilineTextAlignment(.center)
        }
        .padding(12)
        .contentShape(Rectangle()).onTapGesture { onComplete() }
        .task {
            do { try await Task.sleep(for: .milliseconds(2150)); onComplete() } catch {}
        }
    }
}
