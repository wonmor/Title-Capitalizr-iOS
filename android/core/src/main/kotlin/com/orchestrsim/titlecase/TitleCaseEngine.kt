package com.orchestrsim.titlecase

import com.orchestrsim.titlecase.SwiftText.chars
import com.orchestrsim.titlecase.SwiftText.count
import com.orchestrsim.titlecase.SwiftText.hasPrefix
import com.orchestrsim.titlecase.SwiftText.isAlnum
import com.orchestrsim.titlecase.SwiftText.isLetter
import com.orchestrsim.titlecase.SwiftText.isLowercase
import com.orchestrsim.titlecase.SwiftText.isNumber
import com.orchestrsim.titlecase.SwiftText.isUppercase
import com.orchestrsim.titlecase.SwiftText.isWhitespace
import com.orchestrsim.titlecase.SwiftText.lower
import com.orchestrsim.titlecase.SwiftText.upper

/** Why a word got its case. [id] = Swift raw value. */
enum class CaseRule(val id: String, val label: String) {
    FIRST_WORD("firstWord", "First word"),
    LAST_WORD("lastWord", "Last word"),
    AFTER_COLON("afterColon", "Subtitle start"),
    MAJOR_WORD("majorWord", "Major word"),
    MINOR_WORD("minorWord", "Minor word"),
    LONG_PREPOSITION("longPreposition", "Long word"),
    HYPHEN_FIRST("hyphenFirst", "Compound start"),
    HYPHEN_SECOND("hyphenSecond", "Compound part"),
    KEPT_CASING("keptCasing", "Kept casing"),
    DICTIONARY("dictionary", "Dictionary"),
    PROPER_NOUN_KEPT("properNounKept", "Proper noun"),
    SENTENCE_LOWER("sentenceLower", "Lowercase"),
    NUMBER("number", "Number"),
    URL("url", "Link"),
    VERB_PHRASAL("verbPhrasal", "Phrasal verb"),
    TO_INFINITIVE("toInfinitive", "To"),
    OTHER("other", "Other"),
}

data class WordDecision(val id: Int, val original: String, val output: String, val rule: CaseRule, val explanation: String)

data class CaseResult(val text: String, val words: List<WordDecision>, val guide: StyleGuide, val notes: List<String>)

internal enum class WordClass { ARTICLE, COORD_CONJ, SHORT_CONJ, PREPOSITION }

internal object Words {
    val articles = setOf("a", "an", "the")
    val coordinating = setOf("and", "but", "for", "nor", "or", "so", "yet")
    val prepositions = setOf(
        "aboard", "about", "above", "across", "after", "against", "along", "amid", "among", "around", "as", "at",
        "atop", "before", "behind", "below", "beneath", "beside", "besides", "between", "beyond", "by",
        "concerning", "despite", "down", "during", "except", "for", "from", "in", "inside", "into", "like",
        "near", "of", "off", "on", "onto", "opposite", "out", "outside", "over", "past", "per", "regarding",
        "since", "than", "through", "throughout", "till", "to", "toward", "towards", "under", "underneath",
        "unlike", "until", "unto", "up", "upon", "versus", "via", "vs", "v", "with", "within", "without",
    )
    /** Short subordinating conjunctions that length-based guides lowercase with the coordinating ones. */
    val shortConjunctions = setOf("as", "if", "than", "when", "once", "lest", "till", "that", "though")
    val subordinating = setOf("if", "because", "that", "when", "while", "although", "though", "unless",
        "whether", "whereas", "once", "how", "where", "why", "lest")
    val nytLower = setOf("a", "and", "as", "at", "but", "by", "en", "for", "if", "in", "of", "on", "or", "the", "to", "v", "vs", "via")
    val particles = setOf("in", "on", "up", "off", "out", "down", "over", "back", "around", "away")
    val phrasalVerbs = listOf("log", "sign", "set", "turn", "back", "give", "look", "pick", "shut", "show",
        "take", "break", "check", "hold", "opt", "plug", "follow", "wake", "grow",
        "fill", "figure", "pay", "sum", "wrap", "warm", "cool", "calm", "clean",
        "power", "start", "speed", "slow", "shake", "build", "back")
    val irregularPhrasal = setOf("took", "taken", "gave", "given", "broke", "broken", "held", "shown",
        "grew", "grown", "built", "woke", "woken", "paid")
    val afterParticle = setOf("a", "an", "the", "to", "your", "my", "our", "their", "his", "her", "its",
        "with", "and", "for", "of", "this", "that", "these", "those", "on", "in",
        "at", "from", "or", "now", "today", "again")
    val chicagoPrefixes = setOf("anti", "pre", "post", "re", "non", "co", "semi", "multi", "inter",
        "intra", "pro", "sub", "super", "un", "mid", "mis", "over", "under",
        "ultra", "neo", "pseudo", "quasi", "trans", "counter", "extra", "infra", "micro", "macro")
    val determiners = setOf("the", "a", "an", "my", "your", "our", "their", "his", "her", "its", "this", "that", "these", "those")
    val tens = setOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    val abbreviations = setOf("e.g", "i.e", "etc", "vs", "v", "mr", "mrs", "ms", "dr", "st", "jr", "sr",
        "no", "vol", "fig", "approx", "inc", "ltd", "co", "u.s", "u.k")
    val pronounI = setOf("i", "i'm", "i've", "i'd", "i'll", "i’m", "i’ve", "i’d", "i’ll")

    fun isPhrasalVerb(word: String): Boolean {
        val w = lower(word)
        if (w in irregularPhrasal) return true
        for (v in phrasalVerbs) {
            if (!hasPrefix(w, v)) continue
            val rest = SwiftText.dropFirst(w, count(v))
            val last = SwiftText.last(v) ?: ""
            val endings = listOf("", "s", "es", "ed", "d", "ing", "n", "en", last + "ed", last + "ing")
            if (rest in endings) return true
        }
        return false
    }
}

/** Port of TitleCaseKit `TitleCaseEngine`: same tokens, rules, explanations and notes. */
object TitleCaseEngine {

    fun apply(text: String, guide: StyleGuide, dictionary: CustomDictionary = CustomDictionary()): String =
        convert(text, guide, dictionary).text

    /** Guide policy: is this lowercase word a minor word, and which class/threshold explains it. */
    internal fun minorClass(w: String, g: StyleGuide): WordClass? {
        val art = w in Words.articles
        val prep = w in Words.prepositions
        val co = w in Words.coordinating
        val n = count(w)
        when (g) {
            StyleGuide.PLAIN, StyleGuide.IEEE -> {
                if (art) return WordClass.ARTICLE
                if (co) return WordClass.COORD_CONJ
                if (prep && n <= 3) return WordClass.PREPOSITION
            }
            StyleGuide.AP, StyleGuide.APA -> {
                if (art) return WordClass.ARTICLE
                if (co) return WordClass.COORD_CONJ
                if (w == "as" || w == "if") return WordClass.SHORT_CONJ
                if (prep && n <= 3) return WordClass.PREPOSITION
            }
            StyleGuide.AMA -> {
                if (art) return WordClass.ARTICLE
                if (w in listOf("and", "or", "for", "nor", "but")) return WordClass.COORD_CONJ
                if (prep && n <= 3) return WordClass.PREPOSITION
            }
            StyleGuide.CHICAGO -> {
                if (art) return WordClass.ARTICLE
                if (w in listOf("and", "but", "for", "or", "nor")) return WordClass.COORD_CONJ
                if (prep || w == "to" || w == "as") return WordClass.PREPOSITION
            }
            StyleGuide.MLA, StyleGuide.ACS -> {
                if (art) return WordClass.ARTICLE
                if (co) return WordClass.COORD_CONJ
                if (prep) return WordClass.PREPOSITION
            }
            StyleGuide.BLUEBOOK -> {
                if (art) return WordClass.ARTICLE
                if (co) return WordClass.COORD_CONJ
                if (w in Words.shortConjunctions && n <= 4 && w != "that") return WordClass.SHORT_CONJ
                if (prep && n <= 4) return WordClass.PREPOSITION
            }
            StyleGuide.NYT -> {
                if (w in Words.nytLower) return if (art) WordClass.ARTICLE else if (co) WordClass.COORD_CONJ else WordClass.PREPOSITION
            }
            StyleGuide.SENTENCE, StyleGuide.WIKIPEDIA, StyleGuide.APA_REFERENCE, StyleGuide.HARVARD, StyleGuide.VANCOUVER,
            StyleGuide.NLM, StyleGuide.START_CASE, StyleGuide.UPPER, StyleGuide.LOWER -> return null
        }
        return null
    }

    /** Letters threshold: prepositions/conjunctions longer than this are capitalized (length-based guides). */
    internal fun lengthLimit(g: StyleGuide): Int? = when (g) {
        StyleGuide.PLAIN, StyleGuide.AP, StyleGuide.APA, StyleGuide.AMA, StyleGuide.IEEE -> 3
        StyleGuide.BLUEBOOK -> 4
        else -> null
    }

    internal fun usesPhrasalRule(g: StyleGuide) = g.isTitleCase && g != StyleGuide.BLUEBOOK
    internal fun capitalizesLastWord(g: StyleGuide) = g.isTitleCase && g != StyleGuide.BLUEBOOK

    // ------------------------------------------------------------------ tokens

    internal data class Token(var text: String, val isSpace: Boolean, var prefix: String = "", var core: String = "", var suffix: String = "") {
        val isWord: Boolean get() = !isSpace && core.isNotEmpty()
    }

    internal fun tokenize(s: String): MutableList<Token> {
        val out = ArrayList<Token>()
        val cur = StringBuilder()
        var curSpace: Boolean? = null
        for (c in chars(s)) {
            val sp = isWhitespace(c)
            if (curSpace == null || curSpace == sp) {
                cur.append(c); curSpace = sp
            } else {
                out += Token(cur.toString(), curSpace); cur.setLength(0); cur.append(c); curSpace = sp
            }
        }
        if (curSpace != null) out += Token(cur.toString(), curSpace)
        for (t in out) {
            if (t.isSpace) continue
            val cs = chars(t.text)
            val first = cs.indexOfFirst { isAlnum(it) }
            val last = cs.indexOfLast { isAlnum(it) }
            if (first < 0 || last < 0) continue
            t.prefix = cs.subList(0, first).joinToString("")
            t.core = cs.subList(first, last + 1).joinToString("")
            t.suffix = cs.subList(last + 1, cs.size).joinToString("")
        }
        return out
    }

    /** Uppercases the first letter only (the whole grapheme cluster, so "ß" becomes "SS"). */
    fun capitalize(w: String): String {
        val cs = chars(w)
        val i = cs.indexOfFirst { isLetter(it) }
        if (i < 0) return w
        return cs.subList(0, i).joinToString("") + upper(cs[i]) + cs.subList(i + 1, cs.size).joinToString("")
    }

    fun hasDeliberateCaps(w: String): Boolean {
        val letters = chars(w).filter { isLetter(it) }
        val f = letters.firstOrNull() ?: return false
        return letters.drop(1).any { isUppercase(it) } || (isLowercase(f) && letters.any { isUppercase(it) })
    }

    // ------------------------------------------------------------------ convert

    fun convert(input: String, guide: StyleGuide, dictionary: CustomDictionary = CustomDictionary()): CaseResult {
        val g = guide
        var text = SwiftText.trimWhitespacesAndNewlines(input)
        if (text.isEmpty()) return CaseResult("", emptyList(), g, emptyList())
        val notes = ArrayList<String>()
        val tc = chars(text)
        val allCaps = !g.isPlainTransform && tc.any { isLetter(it) } && tc.none { isLowercase(it) }
        if (allCaps) {
            text = lower(text)
            notes += "The text was all capitals, so it was lowercased first; acronyms the app doesn't know need adding to your dictionary."
        }
        val tokens = tokenize(text)
        val wordIdx = tokens.indices.filter { tokens[it].isWord }
        val firstWord = wordIdx.firstOrNull()
        val lastWord = wordIdx.lastOrNull()
        val decisions = ArrayList<WordDecision>()
        var startsSubtitle = false
        var sawPhrasal = false
        var sawChicagoPrefix = false
        var sawHyphen = false
        var sawAs = false
        var sawBlueLast = false

        for ((n, i) in wordIdx.withIndex()) {
            val tok = tokens[i]
            val prevTokens = if (n == 0) emptyList() else tokens.subList(wordIdx[n - 1], i).toList()
            if (n > 0) startsSubtitle = triggersStart(prevTokens, g, tokens[wordIdx[n - 1]].core)
            if (tok.prefix.contains("—") || tok.prefix.contains("–")) startsSubtitle = true
            val isFirst = i == firstWord
            val isLast = i == lastWord
            val prevCore = if (n > 0) tokens[wordIdx[n - 1]].core else null
            val nextCore = if (n + 1 < wordIdx.size) lower(tokens[wordIdx[n + 1]].core) else null
            val ctx = Context(g, dictionary, isFirst, isLast, startsSubtitle, prevCore, nextCore, tok.text, tok.prefix, tok.suffix)
            val r = caseToken(tok.core, ctx)
            tok.core = r.output
            tok.text = tok.prefix + r.output + tok.suffix
            decisions += WordDecision(n, r.original, r.output, r.rule, r.explanation)
            if (r.rule == CaseRule.VERB_PHRASAL) sawPhrasal = true
            if (r.chicagoPrefix) sawChicagoPrefix = true
            if (r.original.contains("-")) sawHyphen = true
            if (lower(r.original) == "as") sawAs = true
            if (g == StyleGuide.BLUEBOOK && isLast && r.rule == CaseRule.MINOR_WORD) sawBlueLast = true
        }
        val out = tokens.joinToString("") { it.text }

        if (sawPhrasal) notes += "A short word after a verb was read as part of a phrasal verb (like “Log In”) and capitalized; if it is a preposition there, lowercase it."
        if (sawChicagoPrefix) notes += "Chicago lowercases the word after a prefix such as anti- or re-; proper nouns after a prefix (Pre-Columbian) need your dictionary."
        else if (sawHyphen && g == StyleGuide.CHICAGO) notes += "Chicago capitalizes the second part of a compound unless it is a minor word or follows a prefix."
        if (sawAs && (g == StyleGuide.CHICAGO || g == StyleGuide.MLA || g == StyleGuide.APA || g == StyleGuide.AP))
            notes += "“As” can be a preposition, conjunction or adverb; ${g.ruleName} treatment here follows the guide's usual lowercase choice."
        if (sawBlueLast) notes += "Bluebook rule 8 names only the first word and the word after a colon; a short last word stays lowercase."
        if (g.isSentenceStyle) notes += "${g.ruleName} keeps proper nouns capitalized, but the app can't recognise names on its own: add them to your custom dictionary."
        if (g.isTitleCase && wordIdx.any { lower(tokens[it].core) in listOf("since", "until", "before", "after", "till", "like", "than") } &&
            (g == StyleGuide.CHICAGO || g == StyleGuide.MLA)) {
            notes += "Words such as since, until, before and after are lowercased as prepositions; capitalize them where they work as subordinating conjunctions."
        }
        return CaseResult(out, decisions, g, notes)
    }

    internal fun triggersStart(run: List<Token>, g: StyleGuide, previousCore: String): Boolean {
        val joined = run.joinToString("") { if (it.isWord) it.suffix else it.text }
        if (joined.contains("?") || joined.contains("!")) return true
        if (joined.contains(":")) return !g.lowercasesAfterColon
        if (joined.contains("—") || joined.contains("–")) return g.isTitleCase
        if (run.drop(1).any { !it.isSpace && !it.isWord && (it.text == "-" || it.text == "--") }) return g.isTitleCase
        if (!g.isTitleCase && joined.contains(".")) {
            val w = lower(previousCore)
            if (w in Words.abbreviations || (count(w) == 1 && SwiftText.first(w)?.let { isLetter(it) } == true)) return false
            return true
        }
        return false
    }

    internal data class Context(
        val guide: StyleGuide, val dictionary: CustomDictionary,
        val isFirst: Boolean, val isLast: Boolean, val startsSubtitle: Boolean,
        val prevCore: String?, val nextCore: String?,
        val fullToken: String, val prefix: String, val suffix: String,
    )

    internal data class PartResult(val original: String, val output: String, val rule: CaseRule, val explanation: String, val chicagoPrefix: Boolean = false)

    private fun isWebToken(full: String) = full.contains("@") || full.contains("://") || lower(full).startsWith("www.")

    // ------------------------------------------------------------------ per token

    internal fun caseToken(core: String, c: Context): PartResult {
        val g = c.guide
        // Plain transforms touch every letter (UPPERCASE keeps nothing; lowercase keeps web addresses).
        if (g == StyleGuide.UPPER) {
            return PartResult(core, upper(core), CaseRule.OTHER, "UPPERCASE puts every letter in capitals, so “${upper(core)}” is written in capitals.")
        }
        if (g == StyleGuide.LOWER && !isWebToken(c.fullToken)) {
            return PartResult(core, lower(core), CaseRule.SENTENCE_LOWER, "lowercase puts every letter in lowercase, so “${lower(core)}” is lowercase.")
        }
        // Whole-token protections.
        if (isWebToken(c.fullToken)) {
            return PartResult(core, core, CaseRule.URL, "“$core” looks like a web address or email, so it is left as written.")
        }
        protected(core, c, withDot = c.suffix.startsWith("."))?.let { return it }

        // Split into parts on - / — –
        val parts = ArrayList<String>()
        val seps = ArrayList<String>()
        val cur = StringBuilder()
        for (ch in chars(core)) {
            if (ch == "-" || ch == "/" || ch == "—" || ch == "–") { parts += cur.toString(); seps += ch; cur.setLength(0) } else cur.append(ch)
        }
        parts += cur.toString()
        if (parts.size == 1) return casePart(core, c, Position.Single)

        val outs = ArrayList<String>()
        val explanations = ArrayList<String>()
        var rule = CaseRule.OTHER
        var chicagoPrefix = false
        for ((j, p) in parts.withIndex()) {
            val sepBefore = if (j > 0) seps[j - 1] else null
            val firstLower = lower(parts[0])
            val pos: Position = when {
                j == 0 -> if (seps[0] == "-") Position.CompoundFirst else Position.Single
                sepBefore == "—" || sepBefore == "–" -> Position.AfterDash
                sepBefore == "/" -> Position.Single
                else -> Position.CompoundLater(firstLower, j == parts.size - 1)
            }
            // last-word forcing only for the final part, first-word forcing only for the first part
            val pc = Context(
                g, c.dictionary, isFirst = c.isFirst && j == 0, isLast = c.isLast && j == parts.size - 1,
                startsSubtitle = (c.startsSubtitle && j == 0) || pos == Position.AfterDash,
                prevCore = if (j == 0) c.prevCore else parts[j - 1],
                nextCore = if (j == parts.size - 1) c.nextCore else lower(parts[j + 1]),
                fullToken = c.fullToken, prefix = "", suffix = "",
            )
            val r = if (p.isEmpty()) PartResult(p, p, CaseRule.OTHER, "") else casePart(p, pc, pos)
            outs += r.output
            if (r.explanation.isNotEmpty() && r.explanation !in explanations) explanations += r.explanation
            if (r.chicagoPrefix) chicagoPrefix = true
            if (j == 0) rule = r.rule else if (r.rule == CaseRule.HYPHEN_SECOND) rule = CaseRule.HYPHEN_SECOND
        }
        val joined = StringBuilder()
        for ((j, o) in outs.withIndex()) { joined.append(o); if (j < seps.size) joined.append(seps[j]) }
        return PartResult(core, joined.toString(), rule, explanations.joinToString(" "), chicagoPrefix)
    }

    internal sealed class Position {
        object Single : Position()
        object CompoundFirst : Position()
        data class CompoundLater(val first: String, val isLastPart: Boolean) : Position()
        object AfterDash : Position()
    }

    /** Dictionary, known acronyms, digits, dotted words, deliberate capitals. */
    internal fun protected(w: String, c: Context, withDot: Boolean): PartResult? {
        val dict = c.dictionary.spelling(w) ?: (if (withDot) c.dictionary.spelling("$w.")?.let { SwiftText.dropLast(it) } else null)
        if (dict != null) {
            return PartResult(w, dict, CaseRule.DICTIONARY, "“$dict” is in your custom dictionary, so its spelling is kept.")
        }
        val exclude = Lexicon.ambiguousBuiltIn
        val known = Lexicon.lookup(w, Lexicon.builtIn, exclude)
            ?: (if (withDot) Lexicon.lookup("$w.", Lexicon.builtIn, exclude)?.let { SwiftText.dropLast(it) } else null)
        if (known != null) {
            return PartResult(w, known, CaseRule.KEPT_CASING, "“$known” is a known acronym or brand name, so it keeps its usual spelling.")
        }
        val hasSep = w.contains("-") || w.contains("/") || w.contains("—") || w.contains("–")
        if (hasSep) return null
        if (chars(w).any { isNumber(it) }) {
            return PartResult(w, w, CaseRule.NUMBER, "“$w” contains digits, so it is left as written.")
        }
        if (w.contains(".")) {
            return PartResult(w, w, CaseRule.KEPT_CASING, "“$w” is an abbreviation or dotted name, so it is left as written.")
        }
        if (hasDeliberateCaps(w)) {
            return PartResult(w, w, CaseRule.KEPT_CASING, "“$w” is written with deliberate capitals (an acronym or brand), so its casing is kept.")
        }
        return null
    }

    internal fun casePart(w: String, c: Context, position: Position): PartResult {
        val g = c.guide
        val name = g.ruleName
        protected(w, c, withDot = false)?.let { return it }
        val lower = lower(w)
        val C = capitalize(lower)
        fun cap(rule: CaseRule, e: String) = PartResult(w, C, rule, e)
        fun low(rule: CaseRule, e: String) = PartResult(w, lower, rule, e)

        if (lower in Words.pronounI) {
            return cap(CaseRule.PROPER_NOUN_KEPT, "The pronoun “I” is always capitalized.")
        }
        if (g == StyleGuide.START_CASE) {
            return cap(if (c.isFirst) CaseRule.FIRST_WORD else CaseRule.MAJOR_WORD, "Start case capitalizes every word, minor words included, so “$C” is capitalized.")
        }
        // Sentence-style guides.
        if (!g.isTitleCase) {
            if (c.isFirst) return cap(CaseRule.FIRST_WORD, "$name capitalizes the first word, so “$C” is capitalized.")
            if (c.startsSubtitle) return cap(CaseRule.AFTER_COLON, "$name capitalizes the first word of a new sentence or subtitle, so “$C” is capitalized.")
            return low(CaseRule.SENTENCE_LOWER, "$name capitalizes only the first word and proper nouns, so “$lower” is lowercase.")
        }
        // 'n' as in Rock 'n' Roll
        if (lower == "n" && (c.fullToken.contains("'") || c.fullToken.contains("’"))) {
            if (!c.isFirst && !c.isLast) return low(CaseRule.MINOR_WORD, "“'n'” stands for “and”, so it stays lowercase.")
        }
        if (c.isFirst) return cap(CaseRule.FIRST_WORD, "$name always capitalizes the first word, so “$C” is capitalized.")
        if (c.startsSubtitle) return cap(CaseRule.AFTER_COLON, "$name capitalizes the first word of a subtitle or new sentence, so “$C” is capitalized.")
        if (c.isLast && capitalizesLastWord(g)) return cap(CaseRule.LAST_WORD, "$name capitalizes the last word, so “$C” is capitalized.")

        when (position) {
            Position.CompoundFirst ->
                return cap(CaseRule.HYPHEN_FIRST, "$name capitalizes the first part of a hyphenated compound, so “$C” is capitalized.")
            is Position.CompoundLater -> {
                val first = position.first
                if (g == StyleGuide.CHICAGO) {
                    if (first in Words.chicagoPrefixes) {
                        return low(CaseRule.HYPHEN_SECOND, "Chicago lowercases the part after a prefix such as anti- or re-, so “$lower” stays lowercase.").copy(chicagoPrefix = true)
                    }
                    if (first in Words.tens) {
                        return low(CaseRule.HYPHEN_SECOND, "Chicago lowercases the second part of a spelled-out hyphenated number, so “$lower” stays lowercase.")
                    }
                }
                if (minorClass(lower, g) != null || (g.isTitleCase && lower == "to" && g != StyleGuide.NYT && g != StyleGuide.BLUEBOOK)) {
                    return low(CaseRule.HYPHEN_SECOND, "$name keeps minor words lowercase inside a hyphenated compound, so “$lower” stays lowercase.")
                }
                return cap(CaseRule.HYPHEN_SECOND, "$name capitalizes each major part of a hyphenated compound, so “$C” is capitalized.")
            }
            else -> {}
        }

        // Phrasal verb particle.
        val prev = c.prevCore
        if (usesPhrasalRule(g) && lower in Words.particles && prev != null && Words.isPhrasalVerb(prev) &&
            minorClass(lower, g) != null && (c.nextCore?.let { it in Words.afterParticle } ?: true)) {
            return cap(CaseRule.VERB_PHRASAL, "“$C” works as an adverb in the phrasal verb “${capitalize(lower(prev))} $C”, so $name capitalizes it.")
        }

        if (lower in Words.prepositions && lower !in Words.coordinating && lower != "to" && lower != "as" && prev != null) {
            val p = lower(prev)
            if (p in Words.determiners && minorClass(lower, g) != null) {
                return cap(CaseRule.MAJOR_WORD, "“$C” follows “$p”, so it is read as a noun and $name capitalizes it.")
            }
        }
        minorClass(lower, g)?.let { cls ->
            if (lower == "to") return low(CaseRule.TO_INFINITIVE, "$name lowercases “to”, whether it is a preposition or part of an infinitive.")
            return low(CaseRule.MINOR_WORD, minorExplanation(cls, lower, g))
        }
        if ((g == StyleGuide.MLA || g == StyleGuide.ACS) && lower == "to") return low(CaseRule.TO_INFINITIVE, "MLA 9 lowercases “to”, whether it is a preposition or part of an infinitive.")
        val limit = lengthLimit(g)
        if (limit != null && (lower in Words.prepositions || lower in Words.shortConjunctions || lower in Words.coordinating)) {
            val what = if (lower in Words.prepositions) "prepositions" else "conjunctions"
            return cap(CaseRule.LONG_PREPOSITION, "$name capitalizes $what of ${limit + 1} letters or more, so “$C” is capitalized.")
        }
        if (g == StyleGuide.NYT) return cap(CaseRule.MAJOR_WORD, "The New York Times capitalizes every word that isn't on its short lowercase list, so “$C” is capitalized.")
        if ((g == StyleGuide.CHICAGO || g == StyleGuide.MLA || g == StyleGuide.ACS) && lower in Words.subordinating) {
            return cap(CaseRule.MAJOR_WORD, "$name capitalizes subordinating conjunctions, so “$C” is capitalized.")
        }
        if ((g == StyleGuide.CHICAGO || g == StyleGuide.AMA) && (lower == "so" || lower == "yet")) {
            return cap(CaseRule.MAJOR_WORD, "$name lowercases only and, but, for, or and nor among conjunctions, so “$C” is capitalized.")
        }
        return cap(CaseRule.MAJOR_WORD, "$name capitalizes major words such as nouns, verbs, adjectives, adverbs and pronouns, so “$C” is capitalized.")
    }

    internal fun minorExplanation(cls: WordClass, w: String, g: StyleGuide): String {
        val name = g.ruleName
        if (g == StyleGuide.NYT) return "The New York Times keeps “$w” lowercase: it is on the Times list of short words that stay lowercase."
        return when (cls) {
            WordClass.ARTICLE -> "$name lowercases articles (a, an, the) inside a title, so “$w” stays lowercase."
            WordClass.COORD_CONJ -> "$name lowercases coordinating conjunctions such as and, but and or, so “$w” stays lowercase."
            WordClass.SHORT_CONJ -> {
                val n = lengthLimit(g) ?: 3
                "$name lowercases conjunctions of ${if (n == 4) "four" else "three"} letters or fewer, so “$w” stays lowercase."
            }
            WordClass.PREPOSITION -> {
                val n = lengthLimit(g)
                when {
                    n != null -> "$name lowercases prepositions of ${if (n == 4) "four" else "three"} letters or fewer, so “$w” stays lowercase."
                    g == StyleGuide.CHICAGO && w == "as" -> "Chicago lowercases “as” in every use, so it stays lowercase."
                    else -> "$name lowercases prepositions of any length, so “$w” stays lowercase."
                }
            }
        }
    }

    // ------------------------------------------------------------------ ambiguities

    val ambiguityNotes: Map<StyleGuide, List<String>> = mapOf(
        StyleGuide.PLAIN to listOf(
            "Not a published guide: a common default that lowercases articles, coordinating conjunctions and prepositions of three letters or fewer.",
        ),
        StyleGuide.AP to listOf(
            "AP lists prepositions and conjunctions of three letters or fewer as lowercase; short subordinating conjunctions (as, if) are lowercased here too.",
            "Short words used as adverbs in phrasal verbs (Log In, Set Up) are capitalized; the app spots these only after common verbs.",
        ),
        StyleGuide.APA to listOf(
            "APA capitalizes every word of four letters or more; minor words of three letters or fewer stay lowercase, including as and if.",
            "Both parts of a hyphenated major-word compound are capitalized (Self-Report); a short minor part stays lowercase (Up-to-Date).",
        ),
        StyleGuide.CHICAGO to listOf(
            "Chicago lowercases prepositions of any length, but capitalizes them when used as adverbs or adjectives; the app detects only phrasal verbs after common verbs.",
            "Since, until, before and after are lowercased as prepositions even where they act as subordinating conjunctions.",
            "The part after a prefix (anti-, pre-, re-) and the second part of spelled-out numbers (Twenty-first) stay lowercase; proper nouns need the dictionary.",
            "Chicago lowercases only and, but, for, or and nor among conjunctions, so So and Yet are capitalized.",
            "A preposition right after an article or possessive (the Past, the Down Side) is read as a noun and capitalized.",
        ),
        StyleGuide.MLA to listOf(
            "MLA lowercases prepositions of any length; adverbs and particles in phrasal verbs are capitalized only after common verbs the app knows.",
            "As is lowercased as a preposition; capitalize it yourself where it is a subordinating conjunction.",
            "A preposition right after an article or possessive (the Past, the Down Side) is read as a noun and capitalized.",
        ),
        StyleGuide.BLUEBOOK to listOf(
            "Rule 8 names only the first word and the word after a colon, so a short last word (with, for) stays lowercase.",
            "Conjunctions of four or fewer letters include as, if, than and when; that is kept capitalized because it is usually a pronoun in titles.",
        ),
        StyleGuide.AMA to listOf(
            "AMA lowercases only the coordinating conjunctions and, or, for, nor and but, so So and Yet are capitalized.",
            "Prepositions of four letters or more are capitalized (With, From); phrasal-verb particles are capitalized after common verbs.",
        ),
        StyleGuide.NYT to listOf(
            "Times headline style lowercases a fixed list; words like Is, Be, Up, Off, Out and No are always capitalized.",
            "In and On are capitalized when part of a phrasal verb after a common verb.",
        ),
        StyleGuide.WIKIPEDIA to listOf(
            "Wikipedia uses sentence case and lowercases the word after a colon unless it is a proper noun.",
            "Proper nouns can't be detected automatically: add names to your custom dictionary.",
        ),
        StyleGuide.SENTENCE to listOf(
            "Capitalizes the first word of each sentence and the first word after a colon.",
            "Proper nouns can't be detected automatically: add names to your custom dictionary.",
        ),
        StyleGuide.APA_REFERENCE to listOf(
            "APA 7 uses sentence case for the titles of articles, books and reports in the reference list, and title case for the paper's own title and headings (use APA 7 for those).",
            "The first word after a colon or end punctuation is capitalized; proper nouns need your custom dictionary.",
        ),
        StyleGuide.HARVARD to listOf(
            "Harvard has no single publisher; this follows Cite Them Right, which uses sentence case and keeps the subtitle after a colon lowercase.",
            "Some universities' Harvard guides capitalize the word after a colon or use title case for book titles: check your department's guide.",
        ),
        StyleGuide.IEEE to listOf(
            "IEEE's editorial style lowercases articles, coordinating conjunctions and short prepositions; the app treats prepositions of four letters or more (With, From) as capitalized.",
            "IEEE reference lists often use sentence case for article titles: switch to Sentence case for those.",
        ),
        StyleGuide.ACS to listOf(
            "ACS lowercases prepositions of any length (with, between, through); capitalize one yourself where it works as an adverb.",
            "Subordinating conjunctions (when, because, while) are capitalized.",
        ),
        StyleGuide.NLM to listOf(
            "Citing Medicine keeps the first word after a colon lowercase unless it is a proper noun or acronym.",
            "Proper nouns and gene or drug names can't be detected automatically: add them to your custom dictionary.",
        ),
        StyleGuide.VANCOUVER to listOf(
            "Vancouver follows NLM: sentence case, lowercase after a colon, and acronyms kept as written.",
            "Proper nouns can't be detected automatically: add names to your custom dictionary.",
        ),
        StyleGuide.START_CASE to listOf(
            "Not a style guide: every word is capitalized, including a, the, of and and.",
        ),
        StyleGuide.UPPER to listOf(
            "Not a style guide: a plain transform to capitals.",
        ),
        StyleGuide.LOWER to listOf(
            "Not a style guide: a plain transform to lowercase; web addresses and emails are left as written.",
        ),
    )
}
