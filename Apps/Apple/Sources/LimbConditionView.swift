import SwiftUI

struct LimbConditionPanel: View {
    let conditions: [String: Int]
    var body: some View {
        PipPanel(title: "LIMB CONDITION") {
            if conditions.isEmpty { Text("No limb data received") }
            ForEach(["HEAD","TORSO","LEFT ARM","RIGHT ARM","LEFT LEG","RIGHT LEG"], id: \.self) { key in
                if let value = conditions[key] {
                    MeterRow(title: key, value: value, color: value < 40 ? PipTheme.danger : PipTheme.amber)
                }
            }
        }
    }
}
