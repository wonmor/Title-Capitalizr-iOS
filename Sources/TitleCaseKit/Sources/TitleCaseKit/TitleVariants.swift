import Foundation

/// One rule-based title variant, already capitalized by the engine.
public struct TitleVariant: Equatable, Sendable, Identifiable {
    public let kind: String
    public let text: String
    public var id: String { kind + "|" + text }
    public init(kind: String, text: String) { self.kind = kind; self.text = text }
}

/// Deterministic title variants from a draft: a shorter version and templates that fit the work type.
/// Words in [square brackets] are placeholders for the writer to fill in. No language model is involved;
/// this is the free fallback and the Android helper. Mirrored exactly by the Kotlin port (fixture-tested).
public enum TitleVariants {

    static let fillers: [String] = [
        "a study of ", "a study on ", "a study into ", "an investigation into ", "an investigation of ",
        "an analysis of ", "an exploration of ", "an examination of ", "a look at ", "an overview of ",
        "some thoughts on ", "thoughts on ", "a brief ", "a short ", "towards ", "toward ",
        "very ", "really ", "basically ", "actually ", "just ",
    ]

    /// Trims, collapses runs of spaces and drops a trailing full stop.
    static func normalize(_ s: String) -> String {
        var out = ""
        var lastSpace = false
        for c in s.trimmingCharacters(in: .whitespacesAndNewlines) {
            if c.isWhitespace { if !lastSpace { out.append(" ") }; lastSpace = true } else { out.append(c); lastSpace = false }
        }
        while out.hasSuffix(".") { out.removeLast() }
        return out.trimmingCharacters(in: .whitespaces)
    }

    static func dropLeadingArticle(_ s: String) -> String {
        let lower = s.lowercased()
        for a in ["the ", "an ", "a "] where lower.hasPrefix(a) && s.count > a.count {
            return String(s.dropFirst(a.count))
        }
        return s
    }

    /// Removes filler phrases anywhere (whole-word, case-insensitive) and the subtitle.
    static func shorten(_ main: String) -> String {
        var s = " " + main + " "
        for f in fillers {
            while let r = s.range(of: " " + f, options: .caseInsensitive) {
                s.replaceSubrange(r, with: " ")
            }
        }
        return normalize(s)
    }

    static func templates(_ type: WorkType) -> [(String, String)] {
        switch type {
        case .researchPaper: return [("Subtitle", "{main}: a [method] study of [population]"),
                                     ("Finding", "{main}: evidence from [setting]"),
                                     ("Question", "what shapes {main}? [your finding]")]
        case .thesis: return [("Subtitle", "{main}: [approach] and [scope]"),
                              ("Formal", "toward an understanding of {main}")]
        case .essay: return [("Thesis", "{main}: [your claim]"),
                             ("Classic", "on {main}"),
                             ("Argument", "why {main} matters")]
        case .bookNonfiction: return [("Promise", "{main}: how [it works] and why it matters"),
                                      ("Story", "the story of {main}")]
        case .bookFiction: return [("Definite", "the {core}"),
                                   ("Bare", "{core}")]
        case .chapter: return [("Plain", "understanding {main}"),
                               ("Applied", "{main} in practice")]
        case .blogPost: return [("Explainer", "{main}: what you need to know"),
                                ("List", "[number] things to know about {main}"),
                                ("Why", "why {main} matters")]
        case .news: return [("Headline", "[who] [does what] on {main}"),
                            ("Explainer", "{main}: what we know")]
        case .speech: return [("Call", "{main}: [a call to action]"),
                              ("Why", "why {main} matters")]
        case .poem: return [("Bare", "{main}"),
                            ("Classic", "on {main}")]
        case .email: return [("Action", "[action needed]: {main}"),
                             ("Question", "quick question about {main}")]
        }
    }

    public static func make(_ draft: String, type: WorkType, guide: StyleGuide,
                            dictionary: CustomDictionary = .init()) -> [TitleVariant] {
        let text = normalize(draft.replacingOccurrences(of: "\n", with: " "))
        guard !text.isEmpty else { return [] }
        var main = text
        if let colon = text.range(of: ":") {
            main = normalize(String(text[..<colon.lowerBound]))
            if main.isEmpty { main = text }
        }
        let short = shorten(main)
        if !short.isEmpty { main = short }
        let core = dropLeadingArticle(main)
        var out: [TitleVariant] = []
        var seen: Set<String> = [TitleCaseEngine.apply(text, guide: guide, dictionary: dictionary).lowercased()]
        func add(_ kind: String, _ raw: String) {
            let t = TitleCaseEngine.apply(raw, guide: guide, dictionary: dictionary)
            let key = t.lowercased()
            guard !t.isEmpty, !seen.contains(key) else { return }
            seen.insert(key)
            out.append(TitleVariant(kind: kind, text: t))
        }
        if main.count < text.count { add("Shorter", main) }
        for (kind, pattern) in templates(type) {
            add(kind, pattern.replacingOccurrences(of: "{main}", with: main).replacingOccurrences(of: "{core}", with: core))
        }
        return out
    }
}
