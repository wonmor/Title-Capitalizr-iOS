import Foundation

/// What the title is for. Shapes the title suggestions and picks a sensible default style guide.
/// Raw values are shared with the Android port and its fixture file: never rename one.
public enum WorkType: String, CaseIterable, Codable, Identifiable, Sendable {
    case researchPaper, essay, thesis, bookNonfiction, bookFiction, chapter, blogPost, news, speech, poem, email

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .researchPaper: return "Research paper"
        case .essay: return "Essay"
        case .thesis: return "Thesis or dissertation"
        case .bookNonfiction: return "Book, non-fiction"
        case .bookFiction: return "Book, fiction"
        case .chapter: return "Chapter or heading"
        case .blogPost: return "Blog post"
        case .news: return "News article"
        case .speech: return "Speech or talk"
        case .poem: return "Poem or song"
        case .email: return "Email subject"
        }
    }

    public var shortName: String {
        switch self {
        case .researchPaper: return "Paper"
        case .essay: return "Essay"
        case .thesis: return "Thesis"
        case .bookNonfiction: return "Non-fiction"
        case .bookFiction: return "Fiction"
        case .chapter: return "Heading"
        case .blogPost: return "Blog"
        case .news: return "News"
        case .speech: return "Speech"
        case .poem: return "Poem"
        case .email: return "Email"
        }
    }

    public var systemImage: String {
        switch self {
        case .researchPaper: return "doc.text.magnifyingglass"
        case .essay: return "text.quote"
        case .thesis: return "graduationcap"
        case .bookNonfiction: return "book.closed"
        case .bookFiction: return "books.vertical"
        case .chapter: return "list.bullet.indent"
        case .blogPost: return "globe"
        case .news: return "newspaper"
        case .speech: return "mic"
        case .poem: return "music.quarternote.3"
        case .email: return "envelope"
        }
    }

    /// How a good title of this kind is built (shown in the UI and given to the on-device model).
    public var shape: String {
        switch self {
        case .researchPaper: return "Descriptive and specific: the topic, then a colon subtitle naming the method, population or main finding."
        case .essay: return "Thesis-forward: the argument itself, or a striking phrase followed by a subtitle that states the claim."
        case .thesis: return "Formal and precise: the subject, the scope and the approach, usually with a colon subtitle."
        case .bookNonfiction: return "A short, memorable main title with a subtitle that promises what the reader will learn."
        case .bookFiction: return "Evocative and short: an image, a name or a phrase from the story; no subtitle."
        case .chapter: return "Short and parallel with its sibling headings; says what the section covers."
        case .blogPost: return "Clear and searchable: the reader's question or benefit, with the key phrase near the start."
        case .news: return "An active headline: who did what, in present tense, with a strong verb."
        case .speech: return "Spoken and memorable: a phrase that works out loud, often with a subtitle for the programme."
        case .poem: return "An image or a line from the work; often a single word or short phrase."
        case .email: return "Plain and specific: the action or the news, under about 60 characters."
        }
    }

    /// Whether this kind of work usually takes a field or genre.
    public var usesField: Bool {
        switch self {
        case .researchPaper, .essay, .thesis, .bookNonfiction: return true
        default: return false
        }
    }

    /// The default style guide for this work type in this field.
    public func defaultGuide(field: Field = .general) -> StyleGuide {
        switch self {
        case .researchPaper, .thesis:
            return field.academicGuide ?? .apa
        case .essay:
            return field.academicGuide ?? .mla
        case .bookNonfiction:
            return field == .law ? .bluebook : .chicago
        case .bookFiction, .chapter, .speech, .poem: return .chicago
        case .blogPost, .news: return .ap
        case .email: return .sentence
        }
    }
}

/// Subject area, used to pick the academic guide and to steer suggestions.
public enum Field: String, CaseIterable, Codable, Identifiable, Sendable {
    case general, psychology, socialSciences, education, business, humanities, history, engineering, computing,
         medicine, nursing, chemistry, biology, law

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .general: return "General"
        case .psychology: return "Psychology"
        case .socialSciences: return "Social sciences"
        case .education: return "Education"
        case .business: return "Business"
        case .humanities: return "Humanities and literature"
        case .history: return "History"
        case .engineering: return "Engineering"
        case .computing: return "Computer science"
        case .medicine: return "Medicine"
        case .nursing: return "Nursing and health"
        case .chemistry: return "Chemistry"
        case .biology: return "Life sciences"
        case .law: return "Law"
        }
    }

    /// The usual guide for papers in this field; nil means the work type's own default.
    public var academicGuide: StyleGuide? {
        switch self {
        case .general: return nil
        case .psychology, .socialSciences, .education, .business, .nursing: return .apa
        case .humanities: return .mla
        case .history: return .chicago
        case .engineering, .computing: return .ieee
        case .medicine: return .ama
        case .chemistry: return .acs
        case .biology: return .vancouver
        case .law: return .bluebook
        }
    }
}
