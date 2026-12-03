//
//  TitleWorkspaceView.swift
//  Title Capitalizr
//
//  The title workspace in the Folio design: a context line (what the title is for, which guide),
//  one paper sheet with the draft above and the capitalized title below in large serif, every word
//  tappable for its rule (footnote card), the full footnote list, spelling and grammar checks and the
//  Apple Intelligence rewrite tools. Wide layouts put the footnotes beside the sheet.
//

import SwiftUI
import TitleCaseKit
import UniformTypeIdentifiers

struct TitleWorkspaceView: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    @ObservedObject var library: LibraryStore
    var wide: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: Folio.Space.l) {
            ContextBar(model: model, store: store)
            if wide {
                SideBySide(minWidth: 820) {
                    HStack(alignment: .top, spacing: Folio.Space.l) {
                        VStack(alignment: .leading, spacing: Folio.Space.l) {
                            PaperSheet(model: model, store: store, library: library, large: true)
                            SuggestTeaser(model: model, store: store)
                            ChecksPanel(model: model)
                        }
                        .frame(minWidth: 440, maxWidth: .infinity)
                        VStack(alignment: .leading, spacing: Folio.Space.l) {
                            WhyPanel(model: model, store: store, library: library)
                            AIPanel(model: model, store: store)
                        }
                        .frame(minWidth: 320, idealWidth: 380, maxWidth: 440)
                    }
                } narrow: {
                    VStack(alignment: .leading, spacing: Folio.Space.l) {
                        PaperSheet(model: model, store: store, library: library, large: true)
                        SuggestTeaser(model: model, store: store)
                        WhyPanel(model: model, store: store, library: library)
                        ChecksPanel(model: model)
                        AIPanel(model: model, store: store)
                    }
                }
            } else {
                PaperSheet(model: model, store: store, library: library, large: false).id("preview")
                SuggestTeaser(model: model, store: store)
                WhyPanel(model: model, store: store, library: library).id("why")
                ChecksPanel(model: model)
                AIPanel(model: model, store: store)
            }
        }
    }
}

// MARK: - Context line: work type, field, style guide

struct ContextBar: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore

    var body: some View {
        VStack(alignment: .leading, spacing: Folio.Space.s) {
            FlowLayout(spacing: 8, lineSpacing: 8) {
                WorkTypeMenu(model: model)
                if model.workType.usesField { FieldMenu(model: model) }
                GuideButton(model: model, store: store)
            }
            if model.guide != model.suggestedGuide {
                HStack(spacing: 6) {
                    Image(systemName: "lightbulb").font(.system(size: 12))
                    Text("\(model.workType.displayName)\(model.workType.usesField && model.field != .general ? " in " + model.field.displayName.lowercased() : "") usually follows \(model.suggestedGuide.displayName).")
                        .font(Folio.Typo.caption)
                    Button(store.isUnlocked(model.suggestedGuide) ? "Use it" : "Use it (Pro)") { model.choose(model.suggestedGuide) }
                        .font(Folio.Typo.font(13, weight: .semibold, relativeTo: .footnote))
                        .buttonStyle(.plain).foregroundStyle(Folio.Palette.blue)
                }
                .foregroundStyle(Folio.Palette.inkSecondary)
            }
        }
    }
}

/// Rounded chip used for the context menus.
struct ContextChip: View {
    let kicker: String
    let value: String
    var systemImage: String
    var locked = false

    var body: some View {
        HStack(spacing: 7) {
            Image(systemName: systemImage).font(.system(size: 13)).foregroundStyle(Folio.Palette.inkSecondary)
            VStack(alignment: .leading, spacing: 0) {
                Text(kicker.uppercased()).font(Folio.Typo.font(9.5, weight: .semibold, relativeTo: .caption2)).tracking(1)
                    .foregroundStyle(Folio.Palette.inkSecondary)
                Text(value).font(Folio.Typo.font(14.5, weight: .semibold, relativeTo: .callout)).foregroundStyle(Folio.Palette.ink)
                    .lineLimit(1)
            }
            if locked { Image(systemName: "lock").font(.system(size: 11)).foregroundStyle(Folio.Palette.redInk) }
            Image(systemName: "chevron.up.chevron.down").font(.system(size: 10, weight: .semibold)).foregroundStyle(Folio.Palette.inkSecondary)
        }
        .padding(.horizontal, 11).padding(.vertical, 6)
        .frame(minHeight: 44)
        .background(Folio.Palette.card, in: RoundedRectangle(cornerRadius: Folio.controlRadius))
        .overlay(RoundedRectangle(cornerRadius: Folio.controlRadius).stroke(Folio.Palette.rule, lineWidth: 1))
        .contentShape(RoundedRectangle(cornerRadius: Folio.controlRadius))
    }
}

struct WorkTypeMenu: View {
    @ObservedObject var model: EditorModel
    var body: some View {
        Menu {
            Picker("Writing", selection: Binding(get: { model.workType }, set: { model.setWork($0) })) {
                ForEach(WorkType.allCases) { w in Label(w.displayName, systemImage: w.systemImage).tag(w) }
            }
            .pickerStyle(.inline)
        } label: {
            ContextChip(kicker: "Writing", value: model.workType.displayName, systemImage: model.workType.systemImage)
        }
        .menuStyle(.button).buttonStyle(.plain)
        .fixedSize()
        .accessibilityLabel("Writing: \(model.workType.displayName)")
        .accessibilityIdentifier("work-type")
    }
}

struct FieldMenu: View {
    @ObservedObject var model: EditorModel
    var body: some View {
        Menu {
            Picker("Field", selection: Binding(get: { model.field }, set: { model.setWork(model.workType, field: $0) })) {
                ForEach(Field.allCases) { f in Text(f.displayName).tag(f) }
            }
            .pickerStyle(.inline)
        } label: {
            ContextChip(kicker: "Field", value: model.field.displayName, systemImage: "books.vertical")
        }
        .menuStyle(.button).buttonStyle(.plain)
        .fixedSize()
        .accessibilityLabel("Field: \(model.field.displayName)")
    }
}

struct GuideButton: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    var body: some View {
        Button { model.showingGuidePicker = true } label: {
            ContextChip(kicker: "Style", value: model.guide.displayName, systemImage: "text.book.closed")
        }
        .buttonStyle(.plain)
        .pointerHover()
        .keyboardShortcut("g", modifiers: [.command, .shift])
        .help("Choose a style guide (Shift Command G)")
        .accessibilityLabel("Style guide: \(model.guide.displayName)")
        .accessibilityIdentifier("guide-button")
        .popover(isPresented: $model.showingGuidePicker) {
            GuidePickerView(model: model, store: store, showsDone: !Platform.isPad && !Platform.isMac)
                .frame(minWidth: 400, idealWidth: 440, minHeight: 640, idealHeight: 760)
                .folioScreen()
                .presentationCompactAdaptation(.sheet)
        }
    }
}

// MARK: - Searchable style picker

struct GuidePickerView: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    @Environment(\.dismiss) private var dismiss
    @State private var query = ""
    var showsDone = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text("Style guide").font(Folio.Typo.title)
                Spacer()
                if showsDone { TagButton(title: "Done", filled: true) { dismiss(); model.showingGuidePicker = false } }
            }
            .padding([.horizontal, .top], Folio.Space.m + 4)
            .padding(.bottom, Folio.Space.s)
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass").foregroundStyle(Folio.Palette.inkSecondary)
                TextField("Search APA, legal, IEEE ...", text: $query).textFieldStyle(.plain).autocorrectionDisabled()
                    .accessibilityIdentifier("guide-search")
            }
            .padding(.horizontal, 12).frame(minHeight: 40)
            .background(Folio.Palette.card).folioBorder(radius: Folio.controlRadius)
            .padding(.horizontal, Folio.Space.m + 4).padding(.bottom, Folio.Space.s)
            ScrollView {
                LazyVStack(alignment: .leading, spacing: Folio.Space.m) {
                    ForEach(GuideFamily.allCases) { fam in
                        let items = StyleGuide.pickerOrder.filter { $0.family == fam && $0.matches(query) }
                        if !items.isEmpty {
                            VStack(alignment: .leading, spacing: 0) {
                                SmallCaps(fam.displayName).padding(.bottom, 6)
                                VStack(spacing: 0) {
                                    ForEach(Array(items.enumerated()), id: \.element) { i, g in
                                        row(g)
                                        if i < items.count - 1 { HRule().padding(.leading, 40) }
                                    }
                                }
                                .background(Folio.Palette.card).folioBorder()
                            }
                        }
                    }
                    if !store.isPro {
                        Text("APA 7 and MLA 9 are free. Every other guide comes with Pro.")
                            .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                    }
                }
                .padding(.horizontal, Folio.Space.m + 4).padding(.bottom, Folio.Space.l)
            }
        }
        .background(Folio.Palette.ground)
    }

    private func row(_ g: StyleGuide) -> some View {
        let selected = g == model.guide
        let locked = !store.isUnlocked(g)
        return Button {
            model.choose(g)
            if !locked { model.showingGuidePicker = false; dismiss() }
        } label: {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "checkmark").font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Folio.Palette.blue).opacity(selected ? 1 : 0).frame(width: 16).padding(.top, 3)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(g.displayName).font(Folio.Typo.serif(17, weight: .semibold, relativeTo: .headline))
                        if g == model.suggestedGuide {
                            Text("USUAL FOR \(model.workType.shortName.uppercased())").font(Folio.Typo.font(9.5, weight: .semibold, relativeTo: .caption2))
                                .tracking(0.8).foregroundStyle(Folio.Palette.blue)
                        }
                    }
                    Text(g.summary).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                        .lineLimit(2).multilineTextAlignment(.leading)
                }
                Spacer(minLength: 4)
                if locked { Image(systemName: "lock").font(.system(size: 12)).foregroundStyle(Folio.Palette.redInk).padding(.top, 3) }
            }
            .padding(.horizontal, 12).padding(.vertical, 10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(selected ? Folio.Palette.groundSoft : Color.clear)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .pointerHover()
        .accessibilityLabel(g.displayName + (locked ? ", Pro" : ""))
        .accessibilityIdentifier("guide-\(g.rawValue)")
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

// MARK: - The paper sheet: draft above, capitalized title below

struct PaperSheet: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    @ObservedObject var library: LibraryStore
    var large: Bool
    @State private var targeted = false
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            // Draft
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    SmallCaps("Draft")
                    Spacer()
                    if model.hasInput {
                        Button { model.input = "" } label: { Image(systemName: "xmark").font(.system(size: 13, weight: .semibold)) }
                            .buttonStyle(.plain).foregroundStyle(Folio.Palette.inkSecondary)
                            .accessibilityLabel("Clear")
                    }
                }
                TextField(Platform.isPad ? "Type, paste or write a title with Apple Pencil" : "Type or paste a title", text: $model.input, axis: .vertical)
                    .textFieldStyle(.plain)
                    .font(Folio.Typo.editor)
                    .lineLimit(1...6)
                    .focused($focused)
                    .autocorrectionDisabled()
                    #if os(iOS)
                    .textInputAutocapitalization(.never)
                    #endif
                    .accessibilityIdentifier("title-input")
            }
            .padding(.horizontal, Folio.Space.l).padding(.top, Folio.Space.m + 2).padding(.bottom, Folio.Space.m)
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
            .onTapGesture { focused = true }

            HRule().padding(.horizontal, Folio.Space.l)

            // Result
            VStack(alignment: .leading, spacing: Folio.Space.s) {
                HStack(alignment: .firstTextBaseline) {
                    SmallCaps(model.guide.displayName, color: Folio.Palette.blue)
                    Spacer()
                    if model.hasInput {
                        Text("Tap a word for its rule").font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                            .lineLimit(1).minimumScaleFactor(0.8)
                    }
                }
                if model.hasInput {
                    ResultWords(model: model, large: large)
                        .draggable(model.output)
                        .accessibilityIdentifier("title-output")
                    if let i = model.selectedWord, i < model.result.words.count {
                        FootnoteCard(word: model.result.words[i], index: i, guide: model.guide) { model.selectedWord = nil }
                            .transition(.opacity)
                    }
                } else {
                    Text("Your capitalized title appears here, word by word, with the rule behind each one.")
                        .font(Folio.Typo.serif(large ? 24 : 20, relativeTo: .title3))
                        .foregroundStyle(Folio.Palette.inkDisabled)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.horizontal, Folio.Space.l).padding(.vertical, Folio.Space.m + 2)
            .frame(maxWidth: .infinity, minHeight: large ? 150 : 110, alignment: .topLeading)

            HRule()
            actions
        }
        .folioSheetCard()
        .overlay {
            if targeted { RoundedRectangle(cornerRadius: Folio.radius).stroke(Folio.Palette.blue, lineWidth: 2) }
        }
        .dropDestination(for: String.self) { items, _ in
            guard let text = items.first else { return false }
            model.receive(text)
            return true
        } isTargeted: { targeted = $0 }
        .animation(.easeOut(duration: 0.15), value: model.selectedWord)
    }

    private var actions: some View {
        HStack(spacing: 0) {
            action(model.flash == "Copied" ? "Copied" : "Copy", model.flash == "Copied" ? "checkmark" : "doc.on.doc", primary: true) { model.copyResult() }
                .keyboardShortcut("c", modifiers: [.command, .shift])
                .help("Copy (Shift Command C)")
            VRule()
            action(model.isFavorite ? "Saved" : "Favourite", model.isFavorite ? "star.fill" : "star") { model.toggleFavorite() }
                .keyboardShortcut("d", modifiers: .command)
                .help("Favourite (Command D)")
            VRule()
            ShareLink(item: model.output) {
                FitLabel(title: "Share", systemImage: "square.and.arrow.up", font: Folio.Typo.button, glyphSize: 15)
                    .padding(.horizontal, 6)
                    .foregroundStyle(model.hasInput ? Folio.Palette.ink : Folio.Palette.inkDisabled)
                    .frame(maxWidth: .infinity, minHeight: Folio.tapTarget)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .disabled(!model.hasInput)
            .pointerHover()
            VRule()
            action("Compare", "rectangle.split.3x1") { model.workspace = .compare }
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private func action(_ title: String, _ glyph: String, primary: Bool = false, run: @escaping () -> Void) -> some View {
        Button(action: run) {
            FitLabel(title: title, systemImage: glyph, font: Folio.Typo.button, glyphSize: 15)
                .foregroundStyle(model.hasInput ? (primary ? Folio.Palette.blue : Folio.Palette.ink) : Folio.Palette.inkDisabled)
                .padding(.horizontal, 6)
                .frame(maxWidth: .infinity, minHeight: Folio.tapTarget, maxHeight: .infinity)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!model.hasInput)
        .pointerHover()
    }
}

/// The capitalized title as tappable words. Each word has a thin rule mark beneath it: ink blue where
/// the guide capitalized it, the secondary ink where it was lowercased, none where the spelling was kept.
struct ResultWords: View {
    @ObservedObject var model: EditorModel
    var large: Bool

    struct Piece: Identifiable { let id: Int; let text: String; let word: Int? }

    static func pieces(_ text: String, wordCount: Int) -> [Piece] {
        var out: [Piece] = []
        var w = 0
        for (i, tok) in text.split(separator: " ", omittingEmptySubsequences: true).enumerated() {
            let hasWord = tok.contains(where: { $0.isLetter || $0.isNumber })
            out.append(Piece(id: i, text: String(tok), word: hasWord && w < wordCount ? w : nil))
            if hasWord { w += 1 }
        }
        return out
    }

    var body: some View {
        FlowLayout(spacing: large ? 9 : 7, lineSpacing: large ? 6 : 4) {
            ForEach(Self.pieces(model.output, wordCount: model.result.words.count)) { p in
                if let w = p.word { word(p.text, w) } else {
                    Text(p.text).font(large ? Folio.Typo.resultLarge : Folio.Typo.result)
                }
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(model.output)
        .contextMenu {
            Button { model.copyResult() } label: { Label("Copy", systemImage: "doc.on.doc") }
        }
    }

    private func word(_ text: String, _ i: Int) -> some View {
        let d = model.result.words[i]
        let selected = model.selectedWord == i
        return Button { model.selectedWord = selected ? nil : i } label: {
            Text(text)
                .font(large ? Folio.Typo.resultLarge : Folio.Typo.result)
                .foregroundStyle(Folio.Palette.ink)
                .padding(.horizontal, 2)
                .background(selected ? Folio.Palette.highlight : Color.clear, in: RoundedRectangle(cornerRadius: 4))
                .overlay(alignment: .bottom) { mark(d.rule).frame(height: 1.5).padding(.horizontal, 2).offset(y: 1) }
        }
        .buttonStyle(.plain)
        .pointerHover()
        .accessibilityLabel("\(text), \(d.rule.label)")
        .accessibilityHint("Shows why this word is written this way")
    }

    private func mark(_ r: CaseRule) -> Color {
        switch r {
        case .minorWord, .sentenceLower, .toInfinitive: return Folio.Palette.inkDisabled
        case .keptCasing, .dictionary, .properNounKept, .number, .url: return Color.clear
        default: return Folio.Palette.blue.opacity(0.55)
        }
    }
}

/// The rule behind one word, set like a footnote.
struct FootnoteCard: View {
    let word: WordDecision
    let index: Int
    let guide: StyleGuide
    var onClose: () -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Text("\(index + 1)").font(Folio.Typo.serif(15, weight: .semibold)).foregroundStyle(Folio.Palette.blue)
                .baselineOffset(4)
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(word.output).font(Folio.Typo.serif(17, weight: .semibold, relativeTo: .headline))
                    Text(word.rule.label.uppercased()).font(Folio.Typo.section).tracking(1.1).foregroundStyle(Folio.Palette.blue)
                }
                Text(word.explanation).font(Folio.Typo.prose).foregroundStyle(Folio.Palette.ink)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
            Button(action: onClose) { Image(systemName: "xmark").font(.system(size: 12, weight: .semibold)) }
                .buttonStyle(.plain).foregroundStyle(Folio.Palette.inkSecondary)
                .accessibilityLabel("Close")
        }
        .padding(12)
        .background(Folio.Palette.highlight.opacity(0.45), in: RoundedRectangle(cornerRadius: 10))
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Suggest teaser

struct SuggestTeaser: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore

    var body: some View {
        Button { model.workspace = .suggest } label: {
            HStack(spacing: 12) {
                Image(systemName: "sparkles").font(.system(size: 20)).foregroundStyle(Folio.Palette.blue)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Suggest better titles").font(Folio.Typo.bodyBold)
                    Text("For a \(model.workType.displayName.lowercased()), from your draft or an abstract. On device.")
                        .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 4)
                Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundStyle(Folio.Palette.inkSecondary)
            }
            .padding(14)
            .background(Folio.Palette.card).folioBorder()
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .pointerHover()
        .accessibilityIdentifier("suggest-teaser")
    }
}

// MARK: - Footnotes: why each word

struct WhyPanel: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    @ObservedObject var library: LibraryStore
    @AppStorage(SettingsKeys.whyPanelEnabled) private var expanded = true

    var body: some View {
        if model.hasInput {
            VStack(alignment: .leading, spacing: Folio.Space.s) {
                Button { withAnimation(.easeOut(duration: 0.15)) { expanded.toggle() } } label: {
                    SectionTitle("Footnotes | why each word") {
                        Image(systemName: expanded ? "chevron.up" : "chevron.down").font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(Folio.Palette.inkSecondary)
                    }
                }
                .buttonStyle(.plain)
                .accessibilityHint(expanded ? "Hides the explanations" : "Shows which rule set each word's case")
                if expanded {
                    VStack(spacing: 0) {
                        let words = model.result.words
                        ForEach(Array(words.enumerated()), id: \.offset) { i, w in
                            row(w, i)
                            if i < words.count - 1 { HRule().padding(.leading, 40) }
                        }
                    }
                    .background(Folio.Palette.card).folioBorder()
                    ForEach(model.result.notes, id: \.self) { note in
                        Label(note, systemImage: "info.circle")
                            .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Text(store.isPro ? "Long-press or right-click a word to keep its spelling in your exceptions dictionary." : "A custom exceptions dictionary for names and acronyms is part of Pro.")
                        .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                }
            }
        }
    }

    private func row(_ w: WordDecision, _ i: Int) -> some View {
        Button { model.selectedWord = i } label: {
            HStack(alignment: .top, spacing: 12) {
                Text("\(i + 1)").font(Folio.Typo.serif(14, weight: .semibold)).foregroundStyle(Folio.Palette.inkSecondary)
                    .frame(width: 20, alignment: .trailing)
                VStack(alignment: .leading, spacing: 3) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text(w.output).font(Folio.Typo.serif(17, weight: .semibold, relativeTo: .headline))
                        Text(w.rule.label.uppercased()).font(Folio.Typo.section).tracking(1)
                            .foregroundStyle(ruleColor(w.rule))
                    }
                    Text(w.explanation)
                        .font(Folio.Typo.caption)
                        .foregroundStyle(Folio.Palette.inkSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 12).padding(.vertical, 10)
            .background(model.selectedWord == i ? Folio.Palette.highlight.opacity(0.45) : Color.clear)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .contextMenu {
            if store.isPro {
                Button { library.addWord(w.original.trimmingCharacters(in: .punctuationCharacters)) } label: {
                    Label("Keep “\(w.original.trimmingCharacters(in: .punctuationCharacters))” as written", systemImage: "character.book.closed")
                }
                Button { library.addWord(w.output.trimmingCharacters(in: .punctuationCharacters)) } label: {
                    Label("Keep “\(w.output.trimmingCharacters(in: .punctuationCharacters))” in the dictionary", systemImage: "character.book.closed.fill")
                }
            } else {
                Button { model.showingPaywall = true } label: { Label("Custom dictionary (Pro)", systemImage: "lock") }
            }
        }
    }

    private func ruleColor(_ r: CaseRule) -> Color {
        switch r {
        case .minorWord, .sentenceLower, .toInfinitive: return Folio.Palette.inkSecondary
        case .keptCasing, .dictionary, .properNounKept, .number, .url: return Folio.Palette.redInk
        default: return Folio.Palette.blue
        }
    }
}

// MARK: - Spelling and grammar

struct ChecksPanel: View {
    @ObservedObject var model: EditorModel
    @State private var issues: [GrammarIssue] = []
    @State private var task: Task<Void, Never>?
    @AppStorage(SettingsKeys.grammarChecksEnabled) private var grammarOn = true
    @AppStorage(SettingsKeys.spellingChecksEnabled) private var spellingOn = true
    private let grammar = GrammarChecker()
    private let spelling = SpellChecker()

    var body: some View {
        Group {
            if model.hasInput, grammarOn || spellingOn {
                VStack(alignment: .leading, spacing: Folio.Space.s) {
                    if issues.isEmpty {
                        Label("No spelling or grammar issues found", systemImage: "checkmark.seal")
                            .font(Folio.Typo.body).foregroundStyle(Folio.Palette.inkSecondary)
                    } else {
                        IssuesView(issues: issues, onFix: { model.input = $0.applying(to: model.input) },
                                   onFixAll: { model.input = issues.applyingAll(to: model.input) })
                    }
                }
            }
        }
        .onAppear { schedule(model.input) }
        .onChange(of: model.input) { _, v in schedule(v) }
    }

    private func schedule(_ text: String) {
        task?.cancel()
        guard !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { issues = []; return }
        task = Task { @MainActor in
            try? await Task.sleep(nanoseconds: 350_000_000)
            guard !Task.isCancelled, text == model.input else { return }
            var found: [GrammarIssue] = []
            if spellingOn { found += spelling.check(text) }
            // The style guide already capitalizes the first word; don't nag about it.
            if grammarOn { found += grammar.check(text).filter { $0.kind != .firstWordCapital } }
            var seen = Set<String>()
            issues = found.sorted { $0.range.location < $1.range.location }.filter { issue in
                let key = "\(issue.range.location)-\(issue.range.length)"
                let dup = issue.kind == .spelling && found.contains { $0.kind != .spelling && NSIntersectionRange($0.range, issue.range).length > 0 }
                return !dup && seen.insert(key).inserted
            }
        }
    }
}

// MARK: - Apple Intelligence (Pro)

struct AIPanel: View {
    @ObservedObject var model: EditorModel
    @ObservedObject var store: ProStore
    @StateObject private var smart = SmartCapitalizer()
    @AppStorage(SettingsKeys.aiFeaturesEnabled) private var aiOn = true
    @AppStorage(SettingsKeys.alternativesEnabled) private var alternativesOn = true

    enum Job: String { case smart = "Smart Capitalize", polish = "Polish headline", grammar = "Fix grammar", ideas = "Suggest titles" }
    @State private var running: Job?
    @State private var suggestion: (job: Job, text: String, note: String)?
    @State private var alternatives: [String] = []
    @State private var problem: String?

    var body: some View {
        if aiOn {
            VStack(alignment: .leading, spacing: Folio.Space.s) {
                SectionTitle("Apple Intelligence | Rewrite") {
                    if !store.isPro { Text("PRO").font(Folio.Typo.section).tracking(1).foregroundStyle(Folio.Palette.redInk) }
                }
                if !store.isPro {
                    HStack(spacing: Folio.Space.m - 4) {
                        GlyphTile(systemImage: "sparkles", fill: Folio.Palette.red, size: 32)
                        Text("Headline polish, grammar fix, Smart Capitalize and title ideas run on your device with Pro.")
                            .font(Folio.Typo.body).fixedSize(horizontal: false, vertical: true)
                    }
                    TagButton(title: "See Pro plans", systemImage: "lock.open", filled: true) { model.showingPaywall = true }
                } else if !smart.availability.isAvailable {
                    Label("Apple Intelligence unavailable: \(smart.availability.message)", systemImage: "sparkles")
                        .font(Folio.Typo.body).foregroundStyle(Folio.Palette.inkSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                        .accessibilityIdentifier("ai-unavailable")
                    Text("The rule-based style guides keep working as usual.")
                        .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
                } else {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: Folio.Space.s)], spacing: Folio.Space.s) {
                        button(.polish, "wand.and.stars", .primary)
                        button(.grammar, "text.badge.checkmark", .secondary)
                        button(.smart, "sparkles", .secondary)
                    }
                    if let problem {
                        Text(problem).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.redInk).fixedSize(horizontal: false, vertical: true)
                    }
                    if let s = suggestion { suggestionCard(s) }
                    if !alternatives.isEmpty { alternativesList }
                }
            }
            .onChange(of: model.input) { _, _ in suggestion = nil; alternatives = []; problem = nil }
            .onChange(of: model.guide) { _, _ in suggestion = nil; alternatives = []; problem = nil }
        }
    }

    private func button(_ job: Job, _ glyph: String, _ kind: BarButton.Kind) -> some View {
        BarButton(title: running == job ? "Working" : job.rawValue, systemImage: glyph, kind: kind) { run(job) }
            .disabled(!model.hasInput || running != nil)
    }

    private func suggestionCard(_ s: (job: Job, text: String, note: String)) -> some View {
        VStack(alignment: .leading, spacing: Folio.Space.s) {
            Text(s.job.rawValue.uppercased()).font(Folio.Typo.section).tracking(1.2)
            Text(s.text).font(Folio.Typo.title).textSelection(.enabled).fixedSize(horizontal: false, vertical: true)
            if !s.note.isEmpty { Text(s.note).font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary).fixedSize(horizontal: false, vertical: true) }
            HStack(spacing: Folio.Space.s) {
                TagButton(title: "Use", systemImage: "arrow.up.left", filled: true) { model.input = s.text; suggestion = nil }
                TagButton(title: "Copy", systemImage: "doc.on.doc") { Platform.copyToClipboard(s.text); model.show("Copied") }
                Spacer()
            }
            Text("Suggested by Apple Intelligence on this device. Check it before you use it.")
                .font(Folio.Typo.caption).foregroundStyle(Folio.Palette.inkSecondary)
        }
        .padding(Folio.Space.m - 4)
        .background(Folio.Palette.groundSoft)
        .folioBorder()
    }

    private var alternativesList: some View {
        VStack(spacing: 0) {
            ForEach(Array(alternatives.enumerated()), id: \.offset) { i, alt in
                HStack(spacing: Folio.Space.s) {
                    Text("\(i + 1)").font(Folio.Typo.serif(17, weight: .semibold)).foregroundStyle(Folio.Palette.inkSecondary).frame(width: 24)
                    Text(alt).font(Folio.Typo.body).textSelection(.enabled).fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 4)
                    TagButton(title: "Use") { model.input = alt }
                }
                .padding(Folio.Space.m - 4)
                if i < alternatives.count - 1 { HRule(thickness: Folio.Rule.thin) }
            }
        }
        .folioBorder()
    }

    private func run(_ job: Job) {
        let text = model.input
        let guide = model.guide
        let dict = model.library.dictionary
        running = job
        problem = nil
        suggestion = nil
        Task { @MainActor in
            defer { running = nil }
            switch job {
            case .smart:
                let r = await smart.capitalize(text, style: guide)
                guard text == model.input else { return }
                if r.usedFallback { problem = "Apple Intelligence couldn't improve this title, so the rule-based result stands." }
                else if r.title == model.output { problem = "Apple Intelligence agrees with the rule-based result." }
                else { suggestion = (job, r.title, "Applied by the on-device model; compare it with the rule-based preview.") }
            case .ideas:
                let r = await smart.suggestAlternatives(for: text, style: guide)
                guard text == model.input else { return }
                alternatives = r.map { TitleCaseEngine.apply($0, guide: guide, dictionary: dict) }
                if r.isEmpty { problem = "Apple Intelligence didn't return any titles. Try again." }
            case .polish, .grammar:
                let outcome = job == .polish
                    ? await smart.polishHeadline(text, style: guide, dictionary: dict)
                    : await smart.fixGrammar(text, style: guide, dictionary: dict)
                guard text == model.input else { return }
                switch outcome {
                case .suggestion(let t, let note): suggestion = (job, t, note)
                case .unchanged: problem = job == .polish ? "Apple Intelligence had nothing to tighten." : "No spelling or grammar fixes needed."
                case .unavailable(let why): problem = "Apple Intelligence unavailable: \(why)"
                case .failed(let why): problem = why
                }
            }
        }
    }
}
