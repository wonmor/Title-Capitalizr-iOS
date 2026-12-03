package com.orchestrsim.titlecase

/**
 * What the title is for. Shapes the title variants and picks a sensible default style guide.
 * Port of TitleCaseKit `WorkType`; [id] = Swift raw value (shared with the fixture: never rename one).
 */
enum class WorkType(val id: String, val displayName: String, val shortName: String) {
    RESEARCH_PAPER("researchPaper", "Research paper", "Paper"),
    ESSAY("essay", "Essay", "Essay"),
    THESIS("thesis", "Thesis or dissertation", "Thesis"),
    BOOK_NONFICTION("bookNonfiction", "Book, non-fiction", "Non-fiction"),
    BOOK_FICTION("bookFiction", "Book, fiction", "Fiction"),
    CHAPTER("chapter", "Chapter or heading", "Heading"),
    BLOG_POST("blogPost", "Blog post", "Blog"),
    NEWS("news", "News article", "News"),
    SPEECH("speech", "Speech or talk", "Speech"),
    POEM("poem", "Poem or song", "Poem"),
    EMAIL("email", "Email subject", "Email");

    /** How a good title of this kind is built (shown in the UI). */
    val shape: String
        get() = when (this) {
            RESEARCH_PAPER -> "Descriptive and specific: the topic, then a colon subtitle naming the method, population or main finding."
            ESSAY -> "Thesis-forward: the argument itself, or a striking phrase followed by a subtitle that states the claim."
            THESIS -> "Formal and precise: the subject, the scope and the approach, usually with a colon subtitle."
            BOOK_NONFICTION -> "A short, memorable main title with a subtitle that promises what the reader will learn."
            BOOK_FICTION -> "Evocative and short: an image, a name or a phrase from the story; no subtitle."
            CHAPTER -> "Short and parallel with its sibling headings; says what the section covers."
            BLOG_POST -> "Clear and searchable: the reader's question or benefit, with the key phrase near the start."
            NEWS -> "An active headline: who did what, in present tense, with a strong verb."
            SPEECH -> "Spoken and memorable: a phrase that works out loud, often with a subtitle for the programme."
            POEM -> "An image or a line from the work; often a single word or short phrase."
            EMAIL -> "Plain and specific: the action or the news, under about 60 characters."
        }

    /** Whether this kind of work usually takes a field or genre. */
    val usesField: Boolean
        get() = this == RESEARCH_PAPER || this == ESSAY || this == THESIS || this == BOOK_NONFICTION

    /** The default style guide for this work type in this field. */
    fun defaultGuide(field: Field = Field.GENERAL): StyleGuide = when (this) {
        RESEARCH_PAPER, THESIS -> field.academicGuide ?: StyleGuide.APA
        ESSAY -> field.academicGuide ?: StyleGuide.MLA
        BOOK_NONFICTION -> if (field == Field.LAW) StyleGuide.BLUEBOOK else StyleGuide.CHICAGO
        BOOK_FICTION, CHAPTER, SPEECH, POEM -> StyleGuide.CHICAGO
        BLOG_POST, NEWS -> StyleGuide.AP
        EMAIL -> StyleGuide.SENTENCE
    }

    companion object {
        fun of(id: String): WorkType? = entries.firstOrNull { it.id == id }
    }
}

/** Subject area, used to pick the academic guide. Port of TitleCaseKit `Field`. */
enum class Field(val id: String, val displayName: String) {
    GENERAL("general", "General"),
    PSYCHOLOGY("psychology", "Psychology"),
    SOCIAL_SCIENCES("socialSciences", "Social sciences"),
    EDUCATION("education", "Education"),
    BUSINESS("business", "Business"),
    HUMANITIES("humanities", "Humanities and literature"),
    HISTORY("history", "History"),
    ENGINEERING("engineering", "Engineering"),
    COMPUTING("computing", "Computer science"),
    MEDICINE("medicine", "Medicine"),
    NURSING("nursing", "Nursing and health"),
    CHEMISTRY("chemistry", "Chemistry"),
    BIOLOGY("biology", "Life sciences"),
    LAW("law", "Law");

    /** The usual guide for papers in this field; null means the work type's own default. */
    val academicGuide: StyleGuide?
        get() = when (this) {
            GENERAL -> null
            PSYCHOLOGY, SOCIAL_SCIENCES, EDUCATION, BUSINESS, NURSING -> StyleGuide.APA
            HUMANITIES -> StyleGuide.MLA
            HISTORY -> StyleGuide.CHICAGO
            ENGINEERING, COMPUTING -> StyleGuide.IEEE
            MEDICINE -> StyleGuide.AMA
            CHEMISTRY -> StyleGuide.ACS
            BIOLOGY -> StyleGuide.VANCOUVER
            LAW -> StyleGuide.BLUEBOOK
        }

    companion object {
        fun of(id: String): Field? = entries.firstOrNull { it.id == id }
    }
}

/** One rule-based title variant, already capitalized by the engine. */
data class TitleVariant(val kind: String, val text: String) {
    val id: String get() = "$kind|$text"
}

/**
 * Deterministic title variants from a draft: a shorter version and templates that fit the work type. Words in
 * [square brackets] are placeholders for the writer to fill in. No language model is involved. Port of
 * TitleCaseKit `TitleVariants` (fixture-tested).
 */
object TitleVariants {

    internal val fillers = listOf(
        "a study of ", "a study on ", "a study into ", "an investigation into ", "an investigation of ",
        "an analysis of ", "an exploration of ", "an examination of ", "a look at ", "an overview of ",
        "some thoughts on ", "thoughts on ", "a brief ", "a short ", "towards ", "toward ",
        "very ", "really ", "basically ", "actually ", "just ",
    )

    /** Trims, collapses runs of spaces and drops a trailing full stop. */
    internal fun normalize(s: String): String {
        val out = StringBuilder()
        var lastSpace = false
        for (c in SwiftText.chars(SwiftText.trimWhitespacesAndNewlines(s))) {
            if (SwiftText.isWhitespace(c)) { if (!lastSpace) out.append(" "); lastSpace = true } else { out.append(c); lastSpace = false }
        }
        var r = out.toString()
        while (SwiftText.hasSuffix(r, ".")) r = SwiftText.dropLast(r)
        return SwiftText.trimWhitespaces(r)
    }

    internal fun dropLeadingArticle(s: String): String {
        val lower = SwiftText.lower(s)
        for (a in listOf("the ", "an ", "a ")) {
            if (SwiftText.hasPrefix(lower, a) && SwiftText.count(s) > SwiftText.count(a)) return SwiftText.dropFirst(s, SwiftText.count(a))
        }
        return s
    }

    /** Removes filler phrases anywhere (whole-word, case-insensitive) and the subtitle. */
    internal fun shorten(main: String): String {
        var s = " $main "
        for (f in fillers) {
            while (true) {
                val i = s.indexOf(" $f", ignoreCase = true)
                if (i < 0) break
                s = s.substring(0, i) + " " + s.substring(i + f.length + 1)
            }
        }
        return normalize(s)
    }

    internal fun templates(type: WorkType): List<Pair<String, String>> = when (type) {
        WorkType.RESEARCH_PAPER -> listOf("Subtitle" to "{main}: a [method] study of [population]",
            "Finding" to "{main}: evidence from [setting]",
            "Question" to "what shapes {main}? [your finding]")
        WorkType.THESIS -> listOf("Subtitle" to "{main}: [approach] and [scope]",
            "Formal" to "toward an understanding of {main}")
        WorkType.ESSAY -> listOf("Thesis" to "{main}: [your claim]",
            "Classic" to "on {main}",
            "Argument" to "why {main} matters")
        WorkType.BOOK_NONFICTION -> listOf("Promise" to "{main}: how [it works] and why it matters",
            "Story" to "the story of {main}")
        WorkType.BOOK_FICTION -> listOf("Definite" to "the {core}",
            "Bare" to "{core}")
        WorkType.CHAPTER -> listOf("Plain" to "understanding {main}",
            "Applied" to "{main} in practice")
        WorkType.BLOG_POST -> listOf("Explainer" to "{main}: what you need to know",
            "List" to "[number] things to know about {main}",
            "Why" to "why {main} matters")
        WorkType.NEWS -> listOf("Headline" to "[who] [does what] on {main}",
            "Explainer" to "{main}: what we know")
        WorkType.SPEECH -> listOf("Call" to "{main}: [a call to action]",
            "Why" to "why {main} matters")
        WorkType.POEM -> listOf("Bare" to "{main}",
            "Classic" to "on {main}")
        WorkType.EMAIL -> listOf("Action" to "[action needed]: {main}",
            "Question" to "quick question about {main}")
    }

    fun make(draft: String, type: WorkType, guide: StyleGuide, dictionary: CustomDictionary = CustomDictionary()): List<TitleVariant> {
        val text = normalize(draft.replace("\n", " "))
        if (text.isEmpty()) return emptyList()
        var main = text
        val colon = text.indexOf(":")
        if (colon >= 0) {
            main = normalize(text.substring(0, colon))
            if (main.isEmpty()) main = text
        }
        val short = shorten(main)
        if (short.isNotEmpty()) main = short
        val core = dropLeadingArticle(main)
        val out = ArrayList<TitleVariant>()
        val seen = mutableSetOf(SwiftText.lower(TitleCaseEngine.apply(text, guide, dictionary)))
        fun add(kind: String, raw: String) {
            val t = TitleCaseEngine.apply(raw, guide, dictionary)
            val key = SwiftText.lower(t)
            if (t.isEmpty() || key in seen) return
            seen += key
            out += TitleVariant(kind, t)
        }
        if (SwiftText.count(main) < SwiftText.count(text)) add("Shorter", main)
        for ((kind, pattern) in templates(type)) {
            add(kind, pattern.replace("{main}", main).replace("{core}", core))
        }
        return out
    }
}
