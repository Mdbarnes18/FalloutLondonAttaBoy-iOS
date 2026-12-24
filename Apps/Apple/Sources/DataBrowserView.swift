import SwiftUI
import UniformTypeIdentifiers

private struct DiagnosticTextDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.plainText] }
    var text: String

    init(text: String) { self.text = text }

    init(configuration: ReadConfiguration) throws {
        text = String(decoding: configuration.file.regularFileContents ?? Data(), as: UTF8.self)
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(text.utf8))
    }
}

struct DataBrowserView: View {
    @EnvironmentObject private var state: CompanionState
    @State private var search = ""
    @State private var mode = "DATABASE"
    @State private var category = "ALL"
    @State private var exporting = false
    @State private var document = DiagnosticTextDocument(text: "")

    private var log: Bool { mode == "UPDATE LOG" }
    private func root(_ path: String) -> String {
        String(path.prefix { $0 != "." && $0 != "[" }).uppercased()
    }
    private var rows: [LiveDatabaseEntry] {
        if log {
            return state.dataUpdateLog.enumerated().reversed().compactMap { index, line in
                search.isEmpty || line.localizedCaseInsensitiveContains(search)
                    ? LiveDatabaseEntry(path: String(index), value: line) : nil
            }
        }
        return state.databaseEntries.filter { entry in
            (category == "ALL" || root(entry.path) == category) &&
                (search.isEmpty || entry.path.localizedCaseInsensitiveContains(search) || entry.value.localizedCaseInsensitiveContains(search))
        }
    }

    private func prepare(copy: Bool) {
        let text = log ? state.dataUpdateLog.joined(separator: "\n") : state.diagnosticExportText
        if copy {
            UIPasteboard.general.string = text
            state.lastActionStatus = "Copied to clipboard"
        } else {
            document = DiagnosticTextDocument(text: text)
            exporting = true
        }
    }

    var body: some View {
        let visible = rows
        let empty = log ? state.dataUpdateLog.isEmpty : state.databaseEntries.isEmpty
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 10) {
                ScreenHeader(title: "DATA", subtitle: "\(state.databaseEntries.count) VALUES  /  \(visible.count) MATCHES")
                FilterBar(choices: ["DATABASE", "UPDATE LOG"], selection: $mode)
                HStack {
                    Button("COPY ALL") { prepare(copy: true) }
                    Button("SAVE TXT") { prepare(copy: false) }
                }.disabled(empty)
                Text("Full exports may include private save, character and quest data. Review before sharing.")
                    .foregroundStyle(PipTheme.muted)
                if log {
                    Toggle("RECORD UPDATES", isOn: Binding(get: { state.dataUpdateLoggerEnabled }, set: state.setDataUpdateLoggerEnabled))
                    Button("CLEAR LOG") { state.clearDataUpdateLog() }
                } else {
                    let roots = Set(state.databaseEntries.map { root($0.path) }).sorted()
                    FilterBar(choices: ["ALL"] + roots.filter { $0 != "ALL" }, selection: $category)
                }
                Field(title: "SEARCH PATH OR VALUE", text: $search)
                if visible.isEmpty { Text(log ? "No matching updates" : "No matching values") }
                ForEach(visible) { entry in
                    VStack(alignment: .leading, spacing: 4) {
                        if !log { Text(entry.path).bold().foregroundStyle(PipTheme.amber) }
                        Text(entry.value).foregroundStyle(PipTheme.pale)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(10).background(PipTheme.panel).textSelection(.enabled)
                }
            }.padding(12)
        }
        .fileExporter(isPresented: $exporting, document: document, contentType: .plainText,
                      defaultFilename: "Fallout-Companion-\(state.worldName)-\(log ? "Log" : "Data").txt") { result in
            switch result {
            case .success: state.lastActionStatus = "Saved file"
            case .failure(let error): state.lastActionStatus = error.localizedDescription
            }
        }
    }
}
