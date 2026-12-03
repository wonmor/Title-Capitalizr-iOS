import Foundation

/// Where a guide belongs in the style picker.
public enum GuideFamily: String, CaseIterable, Codable, Identifiable, Sendable {
    case academic, journalism, legal, science, generic
    public var id: String { rawValue }
    public var displayName: String {
        switch self {
        case .academic: return "Academic"
        case .journalism: return "Journalism"
        case .legal: return "Legal"
        case .science: return "Science and Medicine"
        case .generic: return "Generic"
        }
    }
}

/// A capitalization style guide.
///
/// The raw values are stored in history, widgets, intents and the Android fixture file: never rename one.
public enum StyleGuide: String, CaseIterable, Codable, Identifiable, Sendable {
    case plain, ap, apa, chicago, mla, bluebook, ama, nyt, wikipedia, sentence
    // 1.7 revamp
    case apaReference, harvard, ieee, acs, nlm, vancouver, startCase, upper, lower

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .plain: return "Title Case"
        case .ap: return "AP"
        case .apa: return "APA 7"
        case .apaReference: return "APA 7 Reference"
        case .chicago: return "Chicago 18"
        case .mla: return "MLA 9"
        case .harvard: return "Harvard"
        case .bluebook: return "Bluebook"
        case .ama: return "AMA 11"
        case .ieee: return "IEEE"
        case .acs: return "ACS"
        case .nlm: return "NLM"
        case .vancouver: return "Vancouver"
        case .nyt: return "New York Times"
        case .wikipedia: return "Wikipedia"
        case .sentence: return "Sentence case"
        case .startCase: return "Start Case"
        case .upper: return "UPPERCASE"
        case .lower: return "lowercase"
        }
    }

    /// Up to 10 characters, for chips.
    public var shortName: String {
        switch self {
        case .plain: return "Title"
        case .ap: return "AP"
        case .apa: return "APA"
        case .apaReference: return "APA ref"
        case .chicago: return "Chicago"
        case .mla: return "MLA"
        case .harvard: return "Harvard"
        case .bluebook: return "Bluebook"
        case .ama: return "AMA"
        case .ieee: return "IEEE"
        case .acs: return "ACS"
        case .nlm: return "NLM"
        case .vancouver: return "Vancouver"
        case .nyt: return "NYT"
        case .wikipedia: return "Wikipedia"
        case .sentence: return "Sentence"
        case .startCase: return "Start"
        case .upper: return "UPPER"
        case .lower: return "lower"
        }
    }

    public var family: GuideFamily {
        switch self {
        case .apa, .apaReference, .mla, .chicago, .harvard: return .academic
        case .ap, .nyt: return .journalism
        case .bluebook: return .legal
        case .ama, .ieee, .acs, .nlm, .vancouver: return .science
        case .plain, .sentence, .wikipedia, .startCase, .upper, .lower: return .generic
        }
    }

    /// Picker order: by family, then the order below.
    public static let pickerOrder: [StyleGuide] = [
        .apa, .apaReference, .mla, .chicago, .harvard,
        .ap, .nyt,
        .bluebook,
        .ama, .ieee, .acs, .nlm, .vancouver,
        .plain, .sentence, .wikipedia, .startCase, .upper, .lower,
    ]

    /// Name used inside explanations ("APA 7 lowercases ...").
    var ruleName: String {
        switch self {
        case .plain: return "Standard title case"
        case .nyt: return "The New York Times"
        case .sentence: return "Sentence case"
        case .wikipedia: return "Wikipedia style"
        case .apaReference: return "APA 7 reference style"
        case .harvard: return "Harvard style"
        case .vancouver: return "Vancouver style"
        case .nlm: return "NLM (Citing Medicine)"
        default: return displayName
        }
    }

    public var summary: String {
        switch self {
        case .plain: return "Capitalizes every word except articles, coordinating conjunctions and prepositions of three letters or fewer."
        case .ap: return "Associated Press: capitalizes words of four or more letters; lowercases articles and conjunctions or prepositions of three letters or fewer."
        case .apa: return "APA 7 title case, for paper titles and headings: capitalizes words of four letters or more and both parts of hyphenated major words; lowercases short articles, conjunctions and prepositions."
        case .apaReference: return "APA 7 sentence case, for article and book titles in a reference list: capitalizes the first word, the first word after a colon and proper nouns."
        case .chicago: return "Chicago Manual of Style headline style: lowercases articles, prepositions of any length, and, but, for, or, nor, and the words to and as."
        case .mla: return "MLA Handbook: lowercases articles, prepositions of any length, coordinating conjunctions and the to of infinitives."
        case .harvard: return "Harvard referencing (Cite Them Right): titles in sentence case, with only the first word and proper nouns capitalized, subtitle included."
        case .bluebook: return "Bluebook rule 8: lowercases articles, conjunctions and prepositions of four or fewer letters unless they begin the title or follow a colon."
        case .ama: return "AMA Manual of Style: lowercases articles, coordinating conjunctions, prepositions of three or fewer letters and the to of infinitives."
        case .ieee: return "IEEE editorial style for paper titles: capitalizes major words and words of four letters or more; lowercases articles, coordinating conjunctions and prepositions of three letters or fewer."
        case .acs: return "ACS Guide to Scholarly Communication: lowercases articles, coordinating conjunctions, prepositions of any length and the to of infinitives."
        case .nlm: return "NLM Citing Medicine: sentence case, with only the first word, proper nouns and acronyms capitalized; the word after a colon stays lowercase."
        case .vancouver: return "Vancouver (ICMJE) references: sentence case like NLM, the first word and proper nouns only."
        case .nyt: return "New York Times headline style: capitalizes every word except a short fixed list (a, and, as, at, but, by, en, for, if, in, of, on, or, the, to, vs., via)."
        case .wikipedia: return "Wikipedia titles and headings: sentence case, with only the first word and proper nouns capitalized."
        case .sentence: return "Capitalizes only the first word, the first word after a colon and proper nouns or acronyms."
        case .startCase: return "Capitalizes the first letter of every word, minor words included; acronyms and brand names keep their spelling."
        case .upper: return "Every letter in capitals."
        case .lower: return "Every letter in lowercase."
        }
    }

    /// Free tier: APA and MLA. Everything else is Pro.
    public var isFree: Bool { self == .apa || self == .mla }
    public var isSentenceStyle: Bool { [.sentence, .wikipedia, .apaReference, .harvard, .vancouver, .nlm].contains(self) }
    public var isPlainTransform: Bool { self == .upper || self == .lower }
    public var isTitleCase: Bool { !isSentenceStyle && !isPlainTransform }
    /// Sentence styles that keep the word after a colon lowercase.
    var lowercasesAfterColon: Bool { [.wikipedia, .harvard, .vancouver, .nlm].contains(self) }
    public static var freeGuides: [StyleGuide] { allCases.filter(\.isFree) }

    /// Notes on where the guide is ambiguous and which choice this engine makes.
    public var ambiguities: [String] { TitleCaseEngine.ambiguityNotes[self] ?? [] }

    /// Case-insensitive search over the names and the family.
    public func matches(_ query: String) -> Bool {
        let q = query.trimmingCharacters(in: .whitespaces).lowercased()
        guard !q.isEmpty else { return true }
        return [displayName, shortName, family.displayName, rawValue, summary].contains { $0.lowercased().contains(q) }
    }
}
