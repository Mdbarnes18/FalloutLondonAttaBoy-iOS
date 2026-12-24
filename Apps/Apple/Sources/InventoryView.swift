import SwiftUI

struct InventoryView: View {
    @EnvironmentObject private var state: CompanionState
    @State private var selection = "ALL"
    @State private var query = ""
    @State private var expanded: String?
    @State private var slot = 1
    @State private var pending: String?
    private var rows: [LiveGameItem] {
        state.liveInventory.filter { item in
            guard query.isEmpty || item.name.localizedCaseInsensitiveContains(query) else { return false }
            switch selection {
            case "ALL": return true
            case "EQUIPPED": return item.equipped
            case "FAVORITES": return item.isFavorited
            case "LEGENDARY": return item.legendary
            case "DOCTOR'S BAG": return item.category == .aid
            default: return item.category.rawValue == selection
            }
        }
    }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 10) {
                let shown = rows
                ScreenHeader(title: "ITEMS", subtitle: String(format: "WEIGHT %.1f/%.1f  ·  %d ITEMS", state.carriedWeight, state.maxWeight, shown.count))
                let equipped = state.liveInventory.filter { $0.equipped && $0.category == .weapons }
                if !equipped.isEmpty { Text("EQUIPPED  " + equipped.map(\.name).joined(separator: ", ")) }
                Field(title: "SEARCH ITEMS", text: $query)
                FilterBar(choices: ItemCategory.allCases.map(\.rawValue) + ["EQUIPPED", "FAVORITES", "LEGENDARY", "DOCTOR'S BAG"],
                          selection: $selection)
                if selection == "DOCTOR'S BAG" { MedicalPanel() }
                if shown.isEmpty { Text(state.hasData ? "No matching items" : "Waiting for inventory data") }
                ForEach(shown) { item in
                    VStack(alignment: .leading, spacing: 8) {
                        Button {
                            expanded = expanded == item.id ? nil : item.id
                        } label: {
                            HStack {
                                Text("\(item.name) ×\(item.count)")
                                if item.equipped { Text("EQ") }
                                if let favorite = item.favoriteSlot { Text("★\(favorite + 1)") }
                                if item.legendary { Text("LEGENDARY") }
                            }.frame(maxWidth: .infinity, minHeight: 33, alignment: .leading)
                        }
                        Text(String(format: "%@ · WT %.1f · VALUE %d", item.category.rawValue, item.weight, item.value))
                            .foregroundStyle(PipTheme.muted)
                        if expanded == item.id { details(item) }
                    }.padding(9).frame(maxWidth: .infinity, alignment: .leading).background(PipTheme.panel)
                }
            }.padding(12)
        }
        .confirmationDialog(pending ?? "Item action", isPresented: Binding(get: { pending != nil }, set: { if !$0 { pending = nil } }),
                            titleVisibility: .visible) {
            if let item = state.liveInventory.first(where: { $0.id == expanded }), state.isLiveData {
                Button("CONFIRM") {
                    switch pending {
                    case "DROP 1": state.dropItem(item)
                    case "FAVORITE": state.favoriteItem(item, slot: slot - 1)
                    default: state.useItem(item)
                    }
                    pending = nil
                }
            }
            Button("CANCEL", role: .cancel) { pending = nil }
        }
    }

    @ViewBuilder private func details(_ item: LiveGameItem) -> some View {
        if let detail = item.detail { Text(detail) }
        if let damage = item.damage { Text("DMG \(damage.formatted())") }
        if let armor = item.armor { Text("ARM \(armor.formatted())") }
        if let rad = item.radiationResistance { Text("RAD \(rad.formatted())") }
        if let energy = item.energyResistance { Text("ENERGY \(energy.formatted())") }
        if state.isLiveData && item.handleID != nil && !item.stackIDs.isEmpty {
            HStack {
                Button("USE / EQUIP") { pending = "USE / EQUIP" }
                Button("DROP 1") { pending = "DROP 1" }
            }
            HStack {
                Stepper("SLOT \(slot)", value: $slot, in: 1...12)
                Button("FAVORITE") { pending = "FAVORITE" }
            }
        } else {
            Text("Read only · live item IDs required").foregroundStyle(PipTheme.muted)
        }
    }
}
