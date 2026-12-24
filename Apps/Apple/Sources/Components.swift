import SwiftUI

struct ScreenHeader: View {
    let title: String
    var subtitle: String = ""
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title).font(.system(size: 24, weight: .bold, design: .monospaced))
            if !subtitle.isEmpty { Text(subtitle).foregroundStyle(PipTheme.muted) }
            Rectangle().fill(PipTheme.amber.opacity(0.4)).frame(height: 1)
        }
        .font(.system(size: 12, design: .monospaced))
        .foregroundStyle(PipTheme.amber)
    }
}

struct TwinPanels<First: View, Second: View>: View {
    @Environment(\.horizontalSizeClass) private var size
    @ViewBuilder var first: First
    @ViewBuilder var second: Second
    var body: some View {
        let layout = size == .regular ? AnyLayout(HStackLayout(alignment: .top, spacing: 12))
                                      : AnyLayout(VStackLayout(spacing: 12))
        layout {
            VStack(spacing: 12) { first }.frame(maxWidth: .infinity)
            VStack(spacing: 12) { second }.frame(maxWidth: .infinity)
        }
    }
}

struct PipPanel<Content: View>: View {
    let title: String
    @ViewBuilder var content: Content
    @State private var isExpanded = true

    var body: some View {
        VStack(alignment: .leading, spacing: 9) {
            Button {
                withAnimation(.easeInOut(duration: 0.16)) { isExpanded.toggle() }
                CompanionAudio.shared.play("menu_navigate")
            } label: {
                HStack {
                    Text(title)
                    Spacer()
                    Text(isExpanded ? "−" : "+").font(.system(size: 16, weight: .bold, design: .monospaced))
                }
                .font(.system(size: 13, weight: .bold, design: .monospaced))
                .padding(.horizontal, 10).frame(minHeight: 42)
                .overlay(RoundedRectangle(cornerRadius: 7).stroke(PipTheme.amber.opacity(0.28)))
                .foregroundStyle(PipTheme.amber).contentShape(Rectangle())
            }.buttonStyle(.plain)
            .accessibilityLabel("\(title), \(isExpanded ? "expanded" : "collapsed")")
            if isExpanded { content }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .font(.system(size: 13, design: .monospaced)).foregroundStyle(PipTheme.pale)
        .padding(12)
        .background(PipTheme.panel, in: RoundedRectangle(cornerRadius: 7))
        .overlay(RoundedRectangle(cornerRadius: 7).stroke(PipTheme.amber.opacity(0.26)))
    }
}

struct MeterRow: View {
    let title: String
    let value: Int
    var color: Color = PipTheme.amber
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack { Text(title); Spacer(); Text("\(value)%").monospacedDigit() }
                .font(.system(size: 12, weight: .bold, design: .monospaced))
            GeometryReader { geo in
                Rectangle().fill(PipTheme.background)
                    .overlay(alignment: .leading) {
                        Rectangle().fill(color).frame(width: geo.size.width * CGFloat(min(max(value, 0), 100)) / 100)
                    }
            }.frame(height: 7)
        }
    }
}

struct FilterBar: View {
    let choices: [String]
    @Binding var selection: String
    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(choices, id: \.self) { item in
                    Button(item) { selection = item }
                        .frame(minHeight: 44)
                        .overlay(RoundedRectangle(cornerRadius: 7).stroke(PipTheme.amber.opacity(selection == item ? 1 : 0.18)))
                }
            }.padding(1)
        }
    }
}

struct Field: View {
    let title: String
    @Binding var text: String
    var body: some View {
        TextField(title, text: $text).autocorrectionDisabled().textInputAutocapitalization(.never)
            .font(.system(size: 13, design: .monospaced)).foregroundStyle(PipTheme.pale)
            .padding(10).frame(minHeight: 44)
            .overlay(RoundedRectangle(cornerRadius: 7).stroke(PipTheme.muted.opacity(0.6)))
    }
}
