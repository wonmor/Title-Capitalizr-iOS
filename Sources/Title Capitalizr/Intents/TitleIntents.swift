//
//  TitleIntents.swift
//  Title Capitalizr
//
//  Shortcuts and Siri actions (Pro): Capitalize Title, Convert Text and Open in Title Capitalizr.
//

import AppIntents
import Foundation
import TitleCaseKit

enum GuideOption: String, AppEnum {
    case plain, ap, apa, chicago, mla, bluebook, ama, nyt, wikipedia, sentence
    case apaReference, harvard, ieee, acs, nlm, vancouver, startCase, upper, lower

    static var typeDisplayRepresentation: TypeDisplayRepresentation = "Style Guide"
    static var caseDisplayRepresentations: [GuideOption: DisplayRepresentation] = [
        .plain: "Title Case",
        .ap: "AP",
        .apa: "APA 7",
        .chicago: "Chicago",
        .mla: "MLA 9",
        .bluebook: "Bluebook",
        .ama: "AMA",
        .nyt: "New York Times",
        .wikipedia: "Wikipedia",
        .sentence: "Sentence case",
        .apaReference: "APA 7 Reference (sentence case)",
        .harvard: "Harvard",
        .ieee: "IEEE",
        .acs: "ACS",
        .nlm: "NLM",
        .vancouver: "Vancouver",
        .startCase: "Start Case",
        .upper: "UPPERCASE",
        .lower: "lowercase",
    ]

    var guide: StyleGuide { StyleGuide(rawValue: rawValue) ?? .plain }
}

enum ToolOption: String, AppEnum {
    case upper, lower, sentence, capitalizeEach, camel, pascal, snake, kebab, slug, smartPunctuation, straightPunctuation, trimSpaces, removeLineBreaks

    static var typeDisplayRepresentation: TypeDisplayRepresentation = "Text Tool"
    static var caseDisplayRepresentations: [ToolOption: DisplayRepresentation] = [
        .upper: "UPPERCASE",
        .lower: "lowercase",
        .sentence: "Sentence case",
        .capitalizeEach: "Capitalize Each Word",
        .camel: "camelCase",
        .pascal: "PascalCase",
        .snake: "snake_case",
        .kebab: "kebab-case",
        .slug: "URL slug",
        .smartPunctuation: "Smart quotes and dashes",
        .straightPunctuation: "Straight quotes",
        .trimSpaces: "Trim spaces",
        .removeLineBreaks: "Remove line breaks",
    ]

    var tool: TextTool { TextTool(rawValue: rawValue) ?? .upper }
}

struct ProRequiredError: Error, CustomLocalizedStringResourceConvertible {
    var localizedStringResource: LocalizedStringResource {
        "Shortcuts actions are part of Title Capitalizr Pro. Open Title Capitalizr to see the plans."
    }
}

enum IntentGate {
    @MainActor
    static func requirePro() async throws {
        let store = ProStore.shared
        if !store.isPro { await store.refresh() }
        guard store.isPro else { throw ProRequiredError() }
    }
}

struct CapitalizeTitleIntent: AppIntent {
    static var title: LocalizedStringResource = "Capitalize Title"
    static var description = IntentDescription("Converts text to title case or sentence case in the style guide you choose. Each line is converted on its own.")

    @Parameter(title: "Text", inputOptions: String.IntentInputOptions(multiline: true))
    var text: String

    @Parameter(title: "Style Guide", default: .apa)
    var guide: GuideOption

    static var parameterSummary: some ParameterSummary {
        Summary("Capitalize \(\.$text) in \(\.$guide)")
    }

    @MainActor
    func perform() async throws -> some IntentResult & ReturnsValue<String> {
        try await IntentGate.requirePro()
        let dict = LibraryStore.shared.dictionary
        let g = guide.guide
        let out = BatchConverter.convert(text, options: BatchOptions(), transform: { TitleCaseEngine.apply($0, guide: g, dictionary: dict) })
        if !text.contains("\n") { LibraryStore.shared.record(input: text, output: out, guide: g) }
        return .result(value: out)
    }
}

struct ConvertTextIntent: AppIntent {
    static var title: LocalizedStringResource = "Convert Text"
    static var description = IntentDescription("Applies a text tool: UPPERCASE, lowercase, sentence case, camelCase, snake_case, kebab-case, a URL slug, smart quotes, trimmed spaces or joined lines.")

    @Parameter(title: "Text", inputOptions: String.IntentInputOptions(multiline: true))
    var text: String

    @Parameter(title: "Tool", default: .upper)
    var tool: ToolOption

    static var parameterSummary: some ParameterSummary {
        Summary("Convert \(\.$text) to \(\.$tool)")
    }

    @MainActor
    func perform() async throws -> some IntentResult & ReturnsValue<String> {
        try await IntentGate.requirePro()
        return .result(value: tool.tool.apply(text))
    }
}

struct FixHeadingsIntent: AppIntent {
    static var title: LocalizedStringResource = "Fix Document Headings"
    static var description = IntentDescription("Finds the headings in a document (Markdown # headings, numbered headings and short stand-alone lines) and capitalizes only those in the style guide you choose. Body text is left as written.")

    @Parameter(title: "Document", inputOptions: String.IntentInputOptions(multiline: true))
    var text: String

    @Parameter(title: "Style Guide", default: .apa)
    var guide: GuideOption

    static var parameterSummary: some ParameterSummary {
        Summary("Fix the headings in \(\.$text) with \(\.$guide)")
    }

    @MainActor
    func perform() async throws -> some IntentResult & ReturnsValue<String> {
        try await IntentGate.requirePro()
        let dict = LibraryStore.shared.dictionary
        let g = guide.guide
        return .result(value: BatchConverter.convert(text, options: BatchOptions(mode: .headings)) { TitleCaseEngine.apply($0, guide: g, dictionary: dict) })
    }
}

enum WorkOption: String, AppEnum {
    case researchPaper, essay, thesis, bookNonfiction, bookFiction, chapter, blogPost, news, speech, poem, email

    static var typeDisplayRepresentation: TypeDisplayRepresentation = "Kind of Work"
    static var caseDisplayRepresentations: [WorkOption: DisplayRepresentation] = [
        .researchPaper: "Research paper", .essay: "Essay", .thesis: "Thesis or dissertation",
        .bookNonfiction: "Book, non-fiction", .bookFiction: "Book, fiction", .chapter: "Chapter or heading",
        .blogPost: "Blog post", .news: "News article", .speech: "Speech or talk", .poem: "Poem or song", .email: "Email subject",
    ]
    var work: WorkType { WorkType(rawValue: rawValue) ?? .essay }
}

struct SuggestTitlesIntent: AppIntent {
    static var title: LocalizedStringResource = "Suggest Titles"
    static var description = IntentDescription("Suggests titles for a draft title or an abstract with Apple Intelligence on this device (rule-based variants when it isn't available), each capitalized in the style guide you choose.")

    @Parameter(title: "Draft or Abstract", inputOptions: String.IntentInputOptions(multiline: true))
    var text: String

    @Parameter(title: "Kind of Work", default: .researchPaper)
    var work: WorkOption

    @Parameter(title: "Style Guide", default: .apa)
    var guide: GuideOption

    static var parameterSummary: some ParameterSummary {
        Summary("Suggest titles for \(\.$text) as a \(\.$work) in \(\.$guide)")
    }

    @MainActor
    func perform() async throws -> some IntentResult & ReturnsValue<[String]> {
        try await IntentGate.requirePro()
        let r = SuggestRequest(source: text, work: work.work, field: .general, audience: "",
                               tones: SuggestTone.defaults(for: work.work), guide: guide.guide,
                               dictionary: LibraryStore.shared.dictionary)
        let s = TitleSuggester()
        await s.suggest(r, allowAI: UserDefaults.standard.object(forKey: SettingsKeys.aiFeaturesEnabled) as? Bool ?? true)
        return .result(value: s.results.map(\.text))
    }
}

struct OpenInTitleCapitalizrIntent: AppIntent {
    static var title: LocalizedStringResource = "Open in Title Capitalizr"
    static var description = IntentDescription("Opens Title Capitalizr with the text, ready to convert.")
    static var openAppWhenRun = true

    @Parameter(title: "Text", inputOptions: String.IntentInputOptions(multiline: true))
    var text: String

    @MainActor
    func perform() async throws -> some IntentResult {
        SharedVault.update { $0.pendingInput = text }
        LibraryStore.shared.reload()
        return .result()
    }
}

struct TitleCapitalizrShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(intent: CapitalizeTitleIntent(),
                    phrases: ["Capitalize a title with \(.applicationName)", "Title case with \(.applicationName)"],
                    shortTitle: "Capitalize Title", systemImageName: "textformat")
        AppShortcut(intent: ConvertTextIntent(),
                    phrases: ["Convert text with \(.applicationName)"],
                    shortTitle: "Convert Text", systemImageName: "wrench.and.screwdriver")
        AppShortcut(intent: SuggestTitlesIntent(),
                    phrases: ["Suggest titles with \(.applicationName)"],
                    shortTitle: "Suggest Titles", systemImageName: "sparkles")
        AppShortcut(intent: FixHeadingsIntent(),
                    phrases: ["Fix headings with \(.applicationName)"],
                    shortTitle: "Fix Document Headings", systemImageName: "doc.plaintext")
        AppShortcut(intent: OpenInTitleCapitalizrIntent(),
                    phrases: ["Open text in \(.applicationName)"],
                    shortTitle: "Open in Title Capitalizr", systemImageName: "square.and.arrow.down")
    }
}
