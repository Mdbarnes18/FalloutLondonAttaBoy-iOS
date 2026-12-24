import AVFoundation
import UIKit

@MainActor
final class CompanionAudio {
    static let shared = CompanionAudio()
    private var player: AVAudioPlayer?

    private init() {}

    func play(_ sound: String) {
        if UserDefaults.standard.object(forKey: "haptics") as? Bool != false { UISelectionFeedbackGenerator().selectionChanged() }
        guard UserDefaults.standard.object(forKey: "sound") as? Bool != false else { return }
        guard let url = Bundle.main.url(forResource: sound, withExtension: "wav") else { return }
        do {
            player = try AVAudioPlayer(contentsOf: url)
            player?.prepareToPlay()
            player?.play()
        } catch {
            // Sound is optional feedback; playback failure must never interrupt game actions.
        }
    }
}
