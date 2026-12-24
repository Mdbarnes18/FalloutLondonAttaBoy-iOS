import SwiftUI

extension LiveGameQuest {
    var progress: String {
        if objectives.contains(where: \.failed) { return "FAILED" }
        if !objectives.isEmpty && objectives.allSatisfy(\.completed) { return "COMPLETE" }
        return active ? "ACTIVE" : "AVAILABLE"
    }
}

struct QuestView: View {
    @EnvironmentObject private var state: CompanionState
    @State private var filter = "ALL"
    @State private var query = ""
    var body: some View {
        let matches = state.liveQuests.filter {
            (filter == "ALL" || $0.progress == filter) && (query.isEmpty || $0.title.localizedCaseInsensitiveContains(query))
        }
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 10) {
                ScreenHeader(title: "QUESTS")
                Field(title: "SEARCH QUESTS", text: $query)
                FilterBar(choices: ["ALL","ACTIVE","AVAILABLE","COMPLETE","FAILED"], selection: $filter)
                if matches.isEmpty { Text(state.hasData ? "No matching quests" : "Waiting for quests") }
                ForEach(matches) { quest in
                    PipPanel(title: "\(quest.progress)  /  \(quest.title)") {
                        if !quest.detail.isEmpty { Text(quest.detail) }
                        ForEach(quest.objectives) { goal in
                            Text((goal.completed ? "[+] " : goal.failed ? "[×] " : "[ ] ") + goal.text)
                                .foregroundStyle(PipTheme.muted)
                        }
                        HStack {
                            Button(quest.active ? "UNTRACK" : "TRACK") { state.toggleLiveQuest(quest) }
                                .disabled(!state.isLiveData || quest.formID == nil || quest.instance == nil || quest.type == nil ||
                                          !["ACTIVE","AVAILABLE"].contains(quest.progress))
                            Button("OPEN MAP") { state.selectedTab = .map }
                        }
                    }
                }
            }.padding(12)
        }
    }
}
