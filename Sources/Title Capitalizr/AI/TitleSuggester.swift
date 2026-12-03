//
//  TitleSuggester.swift
//  Title Capitalizr
//
//  Apple Intelligence title suggestions (Foundation Models, on device). From a draft title or a pasted
//  abstract or paragraph, suggests titles in several tones shaped by the kind of work (paper, essay,
//  book, news ...), plus Shorten, Make clearer and Subtitle ideas. The model only proposes wording and
//  names the proper nouns it used; every suggestion is then capitalized by the app's own engine in the
//  chosen style guide, so the model never decides capitalization. Nothing leaves the device.
//

import Foundation
import TitleCaseKit
#if canImport(FoundationModels)
import FoundationModels
#endif

enum SuggestTone: String, CaseIterable, Identifiable, Codable {
    case academic, punchy, seo, newspaper
    var id: String { rawValue }

    var name: String {
        switch self {
        case .academic: return "Academic"
        case .punchy: return "Punchy"
        case .seo: return "Search-friendly"
        case .newspaper: return "Newspaper"
        }
    }

    var systemImage: String {
        switch self {
        case .academic: return "graduationcap"
        case .punchy: return "bolt"
        case .seo: return "magnifyingglass"
        case .newspaper: return "newspaper"
        }
    }

    var instruction: String {
        switch self {
        case .academic: return "precise and descriptive, the way a scholarly title names its subject, scope and method"
        case .punchy: return "short, vivid and memorable, with a strong image or verb"
        case .seo: return "clear and searchable, with the key phrase near the start and under 60 characters"
        case .newspaper: return "an active news headline: who did what, present tense, strong verb"
        }
    }

    /// Tones that suit a kind of work, pre-selected in the picker.
    static func defaults(for w: WorkType) -> [SuggestTone] {
        switch w {
        case .researchPaper, .thesis: return [.academic, .seo]
        case .essay: return [.academic, .punchy]
        case .bookFiction, .poem, .speech: return [.punchy]
        case .bookNonfiction: return [.punchy, .seo]
        case .chapter: return [.academic]
        case .blogPost: return [.seo, .punchy]
        case .news: return [.newspaper, .seo]
        case .email: return [.seo]
        }
    }
}

enum SuggestAction: String, CaseIterable, Identifiable {
    case shorten, clearer, subtitle
    var id: String { rawValue }
    var name: String {
        switch self {
        case .shorten: return "Shorten"
        case .clearer: return "Make clearer"
        case .subtitle: return "Subtitle ideas"
        }
    }
    var systemImage: String {
        switch self {
        case .shorten: return "arrow.down.right.and.arrow.up.left"
        case .clearer: return "eyeglasses"
        case .subtitle: return "text.append"
        }
    }
}

struct TitleSuggestion: Identifiable, Equatable {
    let id = UUID()
    let group: String
    let text: String
    let isAI: Bool
    static func == (a: Self, b: Self) -> Bool { a.group == b.group && a.text == b.text && a.isAI == b.isAI }
}

struct SuggestRequest: Equatable {
    var source: String
    var work: WorkType
    var field: Field
    var audience: String
    var tones: [SuggestTone]
    var guide: StyleGuide
    var dictionary: CustomDictionary

    /// A source of more than about 16 words is treated as an abstract or paragraph, not a draft title.
    var isAbstract: Bool { source.split(whereSeparator: \.isWhitespace).count > 16 }

    var trimmedSource: String {
        let t = source.trimmingCharacters(in: .whitespacesAndNewlines)
        return t.count > 3000 ? String(t.prefix(3000)) : t
    }
}

#if canImport(FoundationModels)
@available(iOS 26, macOS 26, *)
@Generable
struct TitleIdeas {
    @Guide(description: "Two academic titles: precise and descriptive", .count(2))
    var academic: [String]
    @Guide(description: "Two punchy titles: short, vivid, memorable", .count(2))
    var punchy: [String]
    @Guide(description: "Two search-friendly titles: key phrase first, under 60 characters", .count(2))
    var searchFriendly: [String]
    @Guide(description: "Two newspaper headlines: active, present tense, strong verb", .count(2))
    var newspaper: [String]
    @Guide(description: "Every proper noun, brand, acronym, place or person name used in the titles, spelled as normally written")
    var properNouns: [String]
}

@available(iOS 26, macOS 26, *)
@Generable
struct RewrittenTitles {
    @Guide(description: "Three rewritten titles", .count(3))
    var titles: [String]
    @Guide(description: "Every proper noun, brand, acronym, place or person name used, spelled as normally written")
    var properNouns: [String]
}
#endif

@MainActor
final class TitleSuggester: ObservableObject {
    @Published private(set) var running = false
    @Published private(set) var results: [TitleSuggestion] = []
    @Published var problem: String?

    private let availabilityProvider: () -> SmartModelAvailability

    init(availabilityProvider: @escaping () -> SmartModelAvailability = SmartCapitalizer.systemAvailability) {
        self.availabilityProvider = availabilityProvider
    }

    var availability: SmartModelAvailability { availabilityProvider() }

    func clear() { results = []; problem = nil }

    // MARK: Prompt (pure, unit tested)

    nonisolated static func instructions(_ r: SuggestRequest) -> String {
        var s = """
        You are an experienced editor who writes titles. The writer is working on: \(r.work.displayName.lowercased()). \
        A good title of this kind is: \(r.work.shape)
        """
        if r.field != .general { s += " The field is \(r.field.displayName.lowercased())." }
        let aud = r.audience.trimmingCharacters(in: .whitespacesAndNewlines)
        if !aud.isEmpty { s += " The audience is: \(aud)." }
        s += """
         Stay faithful to the writer's subject, facts, names and numbers; never invent findings, statistics or quotes. \
        No clickbait, no emoji, no quotation marks around titles, no trailing full stop. \
        Capitalization does not matter: another tool applies the house style afterwards, so just spell proper nouns normally.
        """
        return s
    }

    nonisolated static func prompt(_ r: SuggestRequest) -> String {
        r.isAbstract
            ? "Suggest titles for this text:\n\n\(r.trimmedSource)"
            : "The draft title is: \(r.trimmedSource)\n\nSuggest better titles for the same work."
    }

    nonisolated static func actionPrompt(_ a: SuggestAction, _ r: SuggestRequest) -> String {
        let t = r.trimmedSource
        switch a {
        case .shorten: return "Shorten this title to the fewest words that keep its meaning (three versions):\n\(t)"
        case .clearer: return "Rewrite this title so a reader instantly knows what the work is about (three versions):\n\(t)"
        case .subtitle: return "Keep this main title and write three subtitles to follow it after a colon. Return each as the full title, main title, colon, subtitle:\n\(t)"
        }
    }

    /// Cleans, capitalizes with the engine (proper nouns the model named become temporary dictionary
    /// entries) and removes duplicates and echoes of the source.
    nonisolated static func finish(_ raw: [(group: String, text: String)], properNouns: [String], request r: SuggestRequest) -> [TitleSuggestion] {
        var dict = r.dictionary
        for n in properNouns {
            let w = n.trimmingCharacters(in: .whitespacesAndNewlines)
            // Single words only: multi-word names are handled word by word.
            for part in w.split(separator: " ").map(String.init) where part.count > 1 && part.first?.isUppercase == true {
                if !dict.words.contains(where: { $0.lowercased() == part.lowercased() }) { dict.words.append(part) }
            }
        }
        var seen: Set<String> = [TitleCaseEngine.apply(r.trimmedSource, guide: r.guide, dictionary: r.dictionary).lowercased()]
        var out: [TitleSuggestion] = []
        for item in raw {
            var t = SmartCapitalizer.clean(item.text)
            while t.hasSuffix(".") { t.removeLast() }
            guard !t.isEmpty, t.count <= 220 else { continue }
            let cased = TitleCaseEngine.apply(t, guide: r.guide, dictionary: dict)
            guard seen.insert(cased.lowercased()).inserted else { continue }
            out.append(TitleSuggestion(group: item.group, text: cased, isAI: true))
        }
        return out
    }

    /// Rule-based variants when Apple Intelligence is off, unsupported or not ready.
    nonisolated static func ruleBased(_ r: SuggestRequest) -> [TitleSuggestion] {
        let draft = r.isAbstract ? (r.trimmedSource.split(separator: ".").first.map(String.init) ?? r.trimmedSource) : r.trimmedSource
        return TitleVariants.make(draft, type: r.work, guide: r.guide, dictionary: r.dictionary)
            .map { TitleSuggestion(group: $0.kind, text: $0.text, isAI: false) }
    }

    // MARK: Run

    func suggest(_ r: SuggestRequest, allowAI: Bool = true) async {
        problem = nil
        guard !r.trimmedSource.isEmpty else { results = []; return }
        guard allowAI, availability.isAvailable else {
            results = Self.ruleBased(r)
            return
        }
        #if DEBUG
        // Screenshot runs: TC_DEMO_AI="Tone|title;Tone|title" stands in for the model's raw wording
        // (simulators never have the model ready). The engine still capitalizes every line.
        if let demo = ProcessInfo.processInfo.environment["TC_DEMO_AI"] {
            let raw = demo.split(separator: ";").compactMap { item -> (group: String, text: String)? in
                let p = item.split(separator: "|", maxSplits: 1).map(String.init)
                return p.count == 2 ? (group: p[0], text: p[1]) : nil
            }
            let nouns = ProcessInfo.processInfo.environment["TC_DEMO_AI_NOUNS"]?.split(separator: ",").map(String.init) ?? []
            results = Self.finish(raw, properNouns: nouns, request: r)
            return
        }
        #endif
        running = true
        defer { running = false }
        #if canImport(FoundationModels)
        if #available(iOS 26, macOS 26, *) {
            do {
                let session = LanguageModelSession(instructions: Self.instructions(r))
                let response = try await session.respond(to: Self.prompt(r), generating: TitleIdeas.self,
                                                         options: GenerationOptions(temperature: 0.8))
                let c = response.content
                var raw: [(String, String)] = []
                let tones = r.tones.isEmpty ? SuggestTone.defaults(for: r.work) : r.tones
                for tone in tones {
                    let list: [String]
                    switch tone {
                    case .academic: list = c.academic
                    case .punchy: list = c.punchy
                    case .seo: list = c.searchFriendly
                    case .newspaper: list = c.newspaper
                    }
                    raw += list.map { (tone.name, $0) }
                }
                results = Self.finish(raw.map { (group: $0.0, text: $0.1) }, properNouns: c.properNouns, request: r)
                if results.isEmpty { problem = "Apple Intelligence didn't return new titles. Try again or add more detail." }
            } catch {
                problem = SmartCapitalizer.describe(error)
                results = Self.ruleBased(r)
            }
            return
        }
        #endif
        results = Self.ruleBased(r)
    }

    func run(_ a: SuggestAction, _ r: SuggestRequest) async {
        problem = nil
        guard !r.trimmedSource.isEmpty else { return }
        guard availability.isAvailable else { problem = availability.message; return }
        running = true
        defer { running = false }
        #if canImport(FoundationModels)
        if #available(iOS 26, macOS 26, *) {
            do {
                let session = LanguageModelSession(instructions: Self.instructions(r))
                let response = try await session.respond(to: Self.actionPrompt(a, r), generating: RewrittenTitles.self,
                                                         options: GenerationOptions(temperature: a == .subtitle ? 0.8 : 0.4))
                results = Self.finish(response.content.titles.map { (group: a.name, text: $0) },
                                      properNouns: response.content.properNouns, request: r)
                if results.isEmpty { problem = "Apple Intelligence had nothing to change." }
            } catch {
                problem = SmartCapitalizer.describe(error)
            }
        }
        #endif
    }
}
