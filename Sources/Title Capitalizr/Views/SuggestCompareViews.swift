//
//  SuggestCompareViews.swift
//  Title Capitalizr
//
//  Suggest: Apple Intelligence title suggestions shaped by the kind of work (with rule-based variants
//  when the on-device model isn't available). Compare: one title in several guides side by side, with
//  the words that differ marked.
//

import SwiftUI
import TitleCaseKit

// MARK: - Suggest

struct SuggestView: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    @ObservedObject var library: LibraryStore
    var wide: Bool
    @StateObject private var suggester = TitleSuggester()
    @State private var source = ""
    @State private var tones: Set<SuggestTone> = []
    @State private var remaining = SuggestQuota.remaining()
    @AppStorage(SettingsKeys.aiFeaturesEnabled) private var aiOn = true

    private var aiReady: Bool { aiOn && suggester.availability.isAvailable }

    private var request: SuggestRequest {
        SuggestRequest(source: source, work: model.workType, field: model.field, audience: model.audience,
                       tones: SuggestTone.allCases.filter { tones.contains($0) }, guide: model.guide,
                       dictionary: store.isPro ? library.dictionary : CustomDictionary())
    }

    var body: some View {
        VStack(alignment: .leading, spacing: Folio.Space.l) {
            ContextBar(model: model, store: store)
            if wide {
                SideBySide(minWidth: 820) {
                    HStack(alignment: .top, spacing: Folio.Space.l) {
                        inputSheet.frame(maxWidth: .infinity)
                        resultsColumn.frame(maxWidth: .infinity)
                    }
                } narrow: {
                    VStack(alignment: .leading, spacing: Folio.Space.l) { inputSheet; resultsColumn }
                }
            } else {
                inputSheet
                resultsColumn.id("suggestions")
            }
        }
        .onAppear {
            if let demo = ProcessInfo.processInfo.environment["TC_DEMO_SOURCE"] { source = demo }
            if source.isEmpty { source = model.input }
            if tones.isEmpty { tones = Set(SuggestTone.defaults(for: model.workType)) }
            remaining = SuggestQuota.remaining()
            if ProcessInfo.processInfo.environment["TC_DEMO_SUGGEST"] == "1" {
                Task { @MainActor in
                    try? await Task.sleep(nanoseconds: 500_000_000)
                    await suggester.suggest(request, allowAI: aiReady)
                }
            }
        }
        .onChange(of: model.workType) { _, w in tones = Set(SuggestTone.defaults(for: w)) }
    }

    private var inputSheet: some View {
        VStack(alignment: .leading, spacing: Folio.Space.m) {
            VStack(alignment: .leading, spacing: 6) {
                SmallCaps("Draft title or abstract")
                TextField("Paste a draft title, an abstract or a paragraph", text: $source, axis: .vertical)
                    .textFieldStyle(.plain)
                    .font(Folio.Typo.serif(18, relativeTo: .body))
                    .lineLimit(3...12)
                    .accessibilityIdentifier("suggest-source")
                Text(request.isAbstract ? "Read as an abstract: titles are drawn from what it says." : "Read as a draft title.")
                    .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
            }
            HRule()
            VStack(alignment: .leading, spacing: 6) {
                SmallCaps("Audience (optional)")
                TextField("e.g. undergraduates, clinicians, general readers", text: $model.audience)
                    .textFieldStyle(.plain).font(Folio.Typo.body)
            }
            HRule()
            VStack(alignment: .leading, spacing: 8) {
                SmallCaps("Tone")
                FlowLayout(spacing: 8, lineSpacing: 8) {
                    ForEach(SuggestTone.allCases) { t in toneChip(t) }
                }
            }
            Text(model.workType.shape).font(Folio.Typo.prose).italic().foregroundStyle(Folio.Palette.inkSecondary)
                .fixedSize(horizontal: false, vertical: true)
            BarButton(title: suggester.running ? "Thinking" : (aiReady ? "Suggest titles" : "Suggest variants"),
                      systemImage: "sparkles", kind: .primary) { go(nil) }
                .disabled(source.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || suggester.running)
                .keyboardShortcut(.return, modifiers: [.command, .shift])
                .accessibilityIdentifier("suggest-go")
            if aiReady {
                HStack(spacing: 8) {
                    ForEach(SuggestAction.allCases) { a in
                        TagButton(title: a.name, systemImage: a.systemImage) { go(a) }
                            .disabled(source.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || suggester.running)
                    }
                }
            }
            statusLine
        }
        .padding(Folio.Space.l)
        .folioSheetCard()
    }

    private func toneChip(_ t: SuggestTone) -> some View {
        let on = tones.contains(t)
        return Button { if on { tones.remove(t) } else { tones.insert(t) } } label: {
            Label(t.name, systemImage: t.systemImage)
                .font(Folio.Typo.font(14, weight: on ? .semibold : .regular, relativeTo: .callout))
                .foregroundStyle(on ? Folio.Palette.onAccent : Folio.Palette.ink)
                .padding(.horizontal, 12).frame(minHeight: 36)
                .background(on ? Folio.Palette.blue : Folio.Palette.card, in: RoundedRectangle(cornerRadius: 8))
                .overlay { if !on { RoundedRectangle(cornerRadius: 8).stroke(Folio.Palette.rule, lineWidth: 1) } }
        }
        .buttonStyle(.plain).pointerHover()
        .disabled(!aiReady)
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    @ViewBuilder
    private var statusLine: some View {
        if aiReady {
            Label(store.isPro ? "Apple Intelligence, on this device. Nothing is sent anywhere."
                  : "Apple Intelligence, on this device. \(remaining) of \(SuggestQuota.freePerDay) free suggestions left today.",
                  systemImage: "lock.shield")
                .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
        } else {
            Label(aiOn ? "Rule-based variants: \(suggester.availability.message)" : "Rule-based variants: Apple Intelligence features are off in Settings.",
                  systemImage: "info.circle")
                .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityIdentifier("suggest-fallback")
        }
    }

    private func go(_ action: SuggestAction?) {
        if aiReady, !store.isPro {
            guard SuggestQuota.remaining() > 0 else { model.showingPaywall = true; return }
            SuggestQuota.consume()
            remaining = SuggestQuota.remaining()
        }
        let r = request
        let ai = aiReady
        Task {
            if let action { await suggester.run(action, r) } else { await suggester.suggest(r, allowAI: ai) }
        }
    }

    private var resultsColumn: some View {
        VStack(alignment: .leading, spacing: Folio.Space.s) {
            SectionTitle(suggester.results.first?.isAI == false ? "Rule-based variants" : "Suggestions") {
                if !suggester.results.isEmpty { SmallCaps("\(model.guide.shortName)", color: Folio.Palette.blue) }
            }
            if let p = suggester.problem {
                Text(p).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.redInk).fixedSize(horizontal: false, vertical: true)
            }
            if suggester.results.isEmpty {
                Text(suggester.running ? "Writing titles on this device ..." : "Suggestions appear here, each one already capitalized in \(model.guide.displayName).")
                    .font(Folio.Typo.serif(18, relativeTo: .body)).foregroundStyle(Folio.Palette.inkDisabled)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.vertical, Folio.Space.s)
            } else {
                VStack(spacing: 0) {
                    ForEach(Array(suggester.results.enumerated()), id: \.element.id) { i, s in
                        row(s)
                        if i < suggester.results.count - 1 { HRule() }
                    }
                }
                .background(Folio.Palette.card).folioBorder()
                Text(suggester.results.first?.isAI == true
                     ? "AI suggestions, written by Apple Intelligence on this device and capitalized by Title Capitalizr's own \(model.guide.displayName) rules. Check facts and names before you use one."
                     : "Rule-based variants: templates, no AI. Words in [brackets] are for you to fill in.")
                    .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private func row(_ s: TitleSuggestion) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 6) {
                SmallCaps(s.group, color: Folio.Palette.blue)
                if s.isAI { SmallCaps("AI suggestion") }
            }
            Text(s.text).font(Folio.Typo.serif(20, weight: .semibold, relativeTo: .title3))
                .textSelection(.enabled).fixedSize(horizontal: false, vertical: true)
            HStack(spacing: 8) {
                TagButton(title: "Use", systemImage: "arrow.up.left", filled: true) {
                    model.input = s.text
                    model.workspace = .title
                }
                TagButton(title: "Copy", systemImage: "doc.on.doc") {
                    Platform.copyToClipboard(s.text)
                    library.record(input: source, output: s.text, guide: model.guide)
                    model.show("Copied")
                }
                Spacer(minLength: 0)
            }
        }
        .padding(14)
        .draggable(s.text)
    }
}

// MARK: - Compare

struct CompareView: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    @ObservedObject var library: LibraryStore
    var wide: Bool
    @State private var choosing = false

    private var guides: [StyleGuide] {
        store.isPro ? model.compareGuides : [.apa, .mla]
    }

    var body: some View {
        VStack(alignment: .leading, spacing: Folio.Space.l) {
            VStack(alignment: .leading, spacing: 6) {
                SmallCaps("Title")
                TextField("Type or paste a title to compare", text: $model.input, axis: .vertical)
                    .textFieldStyle(.plain).font(Folio.Typo.editor).lineLimit(1...4)
                    .accessibilityIdentifier("compare-input")
            }
            .padding(Folio.Space.l)
            .folioSheetCard()

            HStack(spacing: 8) {
                SmallCaps("\(guides.count) guides | differences from \(guides.first?.shortName ?? "") in blue")
                Spacer()
                if store.isPro {
                    TagButton(title: "Choose guides", systemImage: "slider.horizontal.3") { choosing = true }
                }
            }

            LazyVGrid(columns: [GridItem(.adaptive(minimum: wide ? 300 : 260), spacing: Folio.Space.m)], spacing: Folio.Space.m) {
                ForEach(guides) { g in card(g) }
            }

            if !store.isPro {
                HStack(spacing: 12) {
                    Image(systemName: "lock").foregroundStyle(Folio.Palette.redInk)
                    Text("Compare APA 7 and MLA 9 for free. Pro compares any of the 19 guides side by side.")
                        .font(Folio.Typo.body).fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                    TagButton(title: "See Pro", systemImage: "lock.open", filled: true) { model.showingPaywall = true }
                }
                .padding(14).background(Folio.Palette.card).folioBorder()
            }
        }
        .sheet(isPresented: $choosing) {
            CompareGuideChooser(model: model).folioScreen().folioSheet()
        }
    }

    private func card(_ g: StyleGuide) -> some View {
        let dict = store.isPro ? library.dictionary : CustomDictionary()
        let base = TitleCaseEngine.apply(model.input, guide: guides.first ?? .apa, dictionary: dict)
        let out = TitleCaseEngine.apply(model.input, guide: g, dictionary: dict)
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                SmallCaps(g.displayName, color: Folio.Palette.blue)
                Spacer()
                SmallCaps(g.family.displayName)
            }
            if out.isEmpty {
                Text("Waiting for a title").font(Folio.Typo.serif(20, relativeTo: .title3)).foregroundStyle(Folio.Palette.inkDisabled)
            } else {
                Text(Self.marked(out, against: base, isBase: g == guides.first))
                    .font(Folio.Typo.serif(21, weight: .semibold, relativeTo: .title3))
                    .textSelection(.enabled).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
            HStack {
                Text(g.summary).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary).lineLimit(2)
                Spacer(minLength: 4)
                Button { Platform.copyToClipboard(out); library.record(input: model.input, output: out, guide: g); model.show("Copied") } label: {
                    Image(systemName: "doc.on.doc")
                }
                .buttonStyle(.plain).foregroundStyle(Folio.Palette.blue).disabled(out.isEmpty)
                .accessibilityLabel("Copy \(g.displayName)")
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, minHeight: 150, alignment: .topLeading)
        .background(Folio.Palette.card).folioBorder()
        .draggable(out)
    }

    /// Words that differ from the first guide's version are set in the accent colour.
    static func marked(_ text: String, against base: String, isBase: Bool) -> AttributedString {
        let a = text.split(separator: " ", omittingEmptySubsequences: false)
        let b = base.split(separator: " ", omittingEmptySubsequences: false)
        var out = AttributedString()
        for (i, w) in a.enumerated() {
            var piece = AttributedString(String(w))
            if !isBase, i >= b.count || b[i] != w { piece.foregroundColor = Folio.Palette.blue }
            out += piece
            if i < a.count - 1 { out += AttributedString(" ") }
        }
        return out
    }
}

struct CompareGuideChooser: View {
    @ObservedObject var model: EditorModel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                ForEach(GuideFamily.allCases) { fam in
                    Section(fam.displayName) {
                        ForEach(StyleGuide.pickerOrder.filter { $0.family == fam }) { g in
                            Button {
                                if let i = model.compareGuides.firstIndex(of: g) {
                                    if model.compareGuides.count > 2 { model.compareGuides.remove(at: i) }
                                } else if model.compareGuides.count < 8 { model.compareGuides.append(g) }
                            } label: {
                                HStack {
                                    Image(systemName: model.compareGuides.contains(g) ? "checkmark.square.fill" : "square")
                                        .foregroundStyle(Folio.Palette.blue)
                                    Text(g.displayName).foregroundStyle(Folio.Palette.ink)
                                    Spacer()
                                }
                            }
                        }
                    }
                }
            }
            .scrollContentBackground(.hidden)
            .background(Folio.Palette.ground)
            .navigationTitle("Compare 2 to 8 guides")
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
        #if os(macOS)
        .frame(minWidth: 380, minHeight: 520)
        #endif
    }
}
