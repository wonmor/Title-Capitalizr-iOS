package com.orchestrsim.titlecase

/** Where a guide belongs in the style picker. Port of TitleCaseKit `GuideFamily`. */
enum class GuideFamily(val id: String, val displayName: String) {
    ACADEMIC("academic", "Academic"),
    JOURNALISM("journalism", "Journalism"),
    LEGAL("legal", "Legal"),
    SCIENCE("science", "Science and Medicine"),
    GENERIC("generic", "Generic");

    companion object {
        fun of(id: String): GuideFamily? = entries.firstOrNull { it.id == id }
    }
}

/**
 * A capitalization style guide. Port of TitleCaseKit `StyleGuide`; [id] is the Swift raw value (stored in history and
 * the shared fixture: never rename one). Declaration order = Swift `allCases`.
 */
enum class StyleGuide(val id: String, val displayName: String, val shortName: String) {
    PLAIN("plain", "Title Case", "Title"),
    AP("ap", "AP", "AP"),
    APA("apa", "APA 7", "APA"),
    CHICAGO("chicago", "Chicago 18", "Chicago"),
    MLA("mla", "MLA 9", "MLA"),
    BLUEBOOK("bluebook", "Bluebook", "Bluebook"),
    AMA("ama", "AMA 11", "AMA"),
    NYT("nyt", "New York Times", "NYT"),
    WIKIPEDIA("wikipedia", "Wikipedia", "Wikipedia"),
    SENTENCE("sentence", "Sentence case", "Sentence"),
    // 1.7 revamp
    APA_REFERENCE("apaReference", "APA 7 Reference", "APA ref"),
    HARVARD("harvard", "Harvard", "Harvard"),
    IEEE("ieee", "IEEE", "IEEE"),
    ACS("acs", "ACS", "ACS"),
    NLM("nlm", "NLM", "NLM"),
    VANCOUVER("vancouver", "Vancouver", "Vancouver"),
    START_CASE("startCase", "Start Case", "Start"),
    UPPER("upper", "UPPERCASE", "UPPER"),
    LOWER("lower", "lowercase", "lower");

    val family: GuideFamily
        get() = when (this) {
            APA, APA_REFERENCE, MLA, CHICAGO, HARVARD -> GuideFamily.ACADEMIC
            AP, NYT -> GuideFamily.JOURNALISM
            BLUEBOOK -> GuideFamily.LEGAL
            AMA, IEEE, ACS, NLM, VANCOUVER -> GuideFamily.SCIENCE
            PLAIN, SENTENCE, WIKIPEDIA, START_CASE, UPPER, LOWER -> GuideFamily.GENERIC
        }

    /** Name used inside explanations ("APA 7 lowercases ..."). */
    val ruleName: String
        get() = when (this) {
            PLAIN -> "Standard title case"
            NYT -> "The New York Times"
            SENTENCE -> "Sentence case"
            WIKIPEDIA -> "Wikipedia style"
            APA_REFERENCE -> "APA 7 reference style"
            HARVARD -> "Harvard style"
            VANCOUVER -> "Vancouver style"
            NLM -> "NLM (Citing Medicine)"
            else -> displayName
        }

    val summary: String
        get() = when (this) {
            PLAIN -> "Capitalizes every word except articles, coordinating conjunctions and prepositions of three letters or fewer."
            AP -> "Associated Press: capitalizes words of four or more letters; lowercases articles and conjunctions or prepositions of three letters or fewer."
            APA -> "APA 7 title case, for paper titles and headings: capitalizes words of four letters or more and both parts of hyphenated major words; lowercases short articles, conjunctions and prepositions."
            APA_REFERENCE -> "APA 7 sentence case, for article and book titles in a reference list: capitalizes the first word, the first word after a colon and proper nouns."
            CHICAGO -> "Chicago Manual of Style headline style: lowercases articles, prepositions of any length, and, but, for, or, nor, and the words to and as."
            MLA -> "MLA Handbook: lowercases articles, prepositions of any length, coordinating conjunctions and the to of infinitives."
            HARVARD -> "Harvard referencing (Cite Them Right): titles in sentence case, with only the first word and proper nouns capitalized, subtitle included."
            BLUEBOOK -> "Bluebook rule 8: lowercases articles, conjunctions and prepositions of four or fewer letters unless they begin the title or follow a colon."
            AMA -> "AMA Manual of Style: lowercases articles, coordinating conjunctions, prepositions of three or fewer letters and the to of infinitives."
            IEEE -> "IEEE editorial style for paper titles: capitalizes major words and words of four letters or more; lowercases articles, coordinating conjunctions and prepositions of three letters or fewer."
            ACS -> "ACS Guide to Scholarly Communication: lowercases articles, coordinating conjunctions, prepositions of any length and the to of infinitives."
            NLM -> "NLM Citing Medicine: sentence case, with only the first word, proper nouns and acronyms capitalized; the word after a colon stays lowercase."
            VANCOUVER -> "Vancouver (ICMJE) references: sentence case like NLM, the first word and proper nouns only."
            NYT -> "New York Times headline style: capitalizes every word except a short fixed list (a, and, as, at, but, by, en, for, if, in, of, on, or, the, to, vs., via)."
            WIKIPEDIA -> "Wikipedia titles and headings: sentence case, with only the first word and proper nouns capitalized."
            SENTENCE -> "Capitalizes only the first word, the first word after a colon and proper nouns or acronyms."
            START_CASE -> "Capitalizes the first letter of every word, minor words included; acronyms and brand names keep their spelling."
            UPPER -> "Every letter in capitals."
            LOWER -> "Every letter in lowercase."
        }

    /** Free tier: APA and MLA. Everything else is Pro. */
    val isFree: Boolean get() = this == APA || this == MLA
    val isSentenceStyle: Boolean get() = this in setOf(SENTENCE, WIKIPEDIA, APA_REFERENCE, HARVARD, VANCOUVER, NLM)
    val isPlainTransform: Boolean get() = this == UPPER || this == LOWER
    val isTitleCase: Boolean get() = !isSentenceStyle && !isPlainTransform

    /** Sentence styles that keep the word after a colon lowercase. */
    internal val lowercasesAfterColon: Boolean get() = this in setOf(WIKIPEDIA, HARVARD, VANCOUVER, NLM)

    /** Notes on where the guide is ambiguous and which choice this engine makes. */
    val ambiguities: List<String> get() = TitleCaseEngine.ambiguityNotes[this] ?: emptyList()

    /** Case-insensitive search over the names, the family and the summary. */
    fun matches(query: String): Boolean {
        val q = SwiftText.lower(SwiftText.trimWhitespaces(query))
        if (q.isEmpty()) return true
        return listOf(displayName, shortName, family.displayName, id, summary).any { SwiftText.lower(it).contains(q) }
    }

    companion object {
        /** Picker order: by family, then the order below. */
        val pickerOrder: List<StyleGuide> = listOf(
            APA, APA_REFERENCE, MLA, CHICAGO, HARVARD,
            AP, NYT,
            BLUEBOOK,
            AMA, IEEE, ACS, NLM, VANCOUVER,
            PLAIN, SENTENCE, WIKIPEDIA, START_CASE, UPPER, LOWER,
        )
        val freeGuides: List<StyleGuide> get() = entries.filter { it.isFree }
        fun of(id: String): StyleGuide? = entries.firstOrNull { it.id == id }
    }
}

/** Words whose exact spelling must be kept (brand names, acronyms, proper nouns). Port of `CustomDictionary`. */
data class CustomDictionary(val words: List<String> = emptyList()) {
    /** Case-insensitive lookup of a kept spelling. Handles a trailing possessive ('s). */
    fun spelling(word: String): String? = Lexicon.lookup(word, words)
}

object Lexicon {
    fun lookup(word: String, list: List<String>, excluding: Set<String> = emptySet()): String? {
        if (word.isEmpty()) return null
        val key = SwiftText.lower(word)
        list.firstOrNull { SwiftText.lower(it) == key && it !in excluding }?.let { return it }
        for (suffix in listOf("'s", "’s")) {
            if (!(SwiftText.hasSuffix(key, suffix) && SwiftText.count(key) > SwiftText.count(suffix))) continue
            val stem = SwiftText.dropLast(key, SwiftText.count(suffix))
            val hit = list.firstOrNull { SwiftText.lower(it) == stem && it !in excluding }
            if (hit != null) return hit + SwiftText.suffix(word, SwiftText.count(suffix))
        }
        return null
    }

    /** Built-in acronyms and brand spellings, restored case-insensitively ("nasa" -> "NASA"). */
    val builtIn: List<String> = listOf(
        "NASA", "FBI", "CIA", "USA", "UK", "EU", "UN", "AI", "API", "CEO", "CFO", "CTO", "PhD", "MBA",
        "iOS", "macOS", "iPadOS", "watchOS", "tvOS", "visionOS", "iPhone", "iPad", "iPod", "iCloud", "iMac",
        "YouTube", "LinkedIn", "GitHub", "PayPal", "eBay", "TikTok", "WhatsApp", "ChatGPT", "OpenAI",
        "COVID-19", "DNA", "RNA", "HIV", "AIDS", "NATO", "TV", "PC", "URL", "HTML", "CSS", "JSON", "SQL", "PDF",
        "GPS", "USB", "FAQ", "DIY", "NFL", "NBA", "MLB", "NHL", "BBC", "CNN", "UNESCO", "WHO", "US", "U.S.", "U.K.",
    )

    /** Built-ins that collide with ordinary words ("us", "who"): only kept when typed in capitals. */
    val ambiguousBuiltIn: Set<String> = setOf("US", "WHO", "AIDS")
}
